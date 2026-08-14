package com.pramod.texteditor;

import com.pramod.texteditor.core.CommandBasedEditor;
import com.pramod.texteditor.core.MementoBasedEditor;
import com.pramod.texteditor.core.UndoableEditor;
import com.pramod.texteditor.exception.*;
import com.pramod.texteditor.session.TypingSession;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class TextEditorTest {

    private List<UndoableEditor> bothImplementations() {
        return List.of(new CommandBasedEditor(), new MementoBasedEditor());
    }

    // ---------- Shared behavior, tested against both implementations ----------

    @Test
    void shouldInsertAndDelete() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            editor.insert(5, " World");
            assertEquals("Hello World", editor.text());
            editor.delete(5, 11);
            assertEquals("Hello", editor.text());
        }
    }

    @Test
    void undoShouldReverseTheLastEdit() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            editor.insert(5, " World");
            editor.undo();
            assertEquals("Hello", editor.text());
        }
    }

    @Test
    void redoShouldReapplyAnUndoneEdit() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            editor.undo();
            editor.redo();
            assertEquals("Hello", editor.text());
        }
    }

    @Test
    void newEditAfterUndoShouldClearRedoHistory() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            editor.insert(5, " World");
            editor.undo();
            editor.insert(5, "!");
            assertFalse(editor.canRedo());
            assertThrows(NothingToRedoException.class, editor::redo);
        }
    }

    @Test
    void undoShouldRestoreCursorPosition() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            int cursorAfterFirst = editor.cursor();
            editor.insert(5, " World");
            editor.undo();
            assertEquals(cursorAfterFirst, editor.cursor());
        }
    }

    @Test
    void shouldThrowWhenUndoingWithEmptyHistory() {
        for (UndoableEditor editor : bothImplementations()) {
            assertThrows(NothingToUndoException.class, editor::undo);
        }
    }

    @Test
    void shouldThrowWhenRedoingWithEmptyHistory() {
        for (UndoableEditor editor : bothImplementations()) {
            assertThrows(NothingToRedoException.class, editor::redo);
        }
    }

    @Test
    void shouldRejectOutOfBoundsInsertPosition() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "abc");
            assertThrows(InvalidPositionException.class, () -> editor.insert(100, "x"));
        }
    }

    @Test
    void shouldRejectInvalidDeleteRange() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "abc");
            assertThrows(InvalidRangeException.class, () -> editor.delete(2, 1));
            assertThrows(InvalidRangeException.class, () -> editor.delete(0, 100));
        }
    }

    // ---------- Coalescing / batched typing ----------

    @Test
    void coalescedTypingShouldUndoAsOneStep() {
        for (UndoableEditor editor : bothImplementations()) {
            TypingSession session = new TypingSession(editor);
            for (char c : "hello".toCharArray()) {
                session.typeCharacter(c);
            }
            assertEquals("hello", editor.text());
            editor.undo();
            assertEquals("", editor.text());
            assertFalse(editor.canUndo());
        }
    }

    @Test
    void nonConsecutiveInsertsShouldNotCoalesce() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insertCoalescing(0, "a");
            editor.insertCoalescing(0, "b"); // NOT a continuation - "a" is now at position 0, this isn't at position 1
            editor.undo();
            // only the second insert should be undone
            assertTrue(editor.canUndo());
        }
    }

    // ---------- replace() and the reverse-order undo correctness proof ----------

    @Test
    void replaceShouldBeAtomicAndUndoInOneStep() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "hello world");
            editor.replace(0, 5, "HI");
            assertEquals("HI world", editor.text());

            editor.undo();
            assertEquals("hello world", editor.text(), "reverse-order undo must fully restore the original text");
        }
    }

    @Test
    void replaceUndoRedoRoundTripShouldBeStable() {
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "hello world");
            editor.replace(0, 5, "HI");
            editor.undo();
            editor.redo();
            assertEquals("HI world", editor.text());
        }
    }

    // ---------- Command vs Memento: the flagship footprint comparison ----------

    @Test
    void commandBasedShouldHaveDramaticallySmallerHistoryFootprintThanMemento() {
        UndoableEditor commandEditor = new CommandBasedEditor();
        UndoableEditor mementoEditor = new MementoBasedEditor();
        String largeChunk = "x".repeat(10_000);

        for (UndoableEditor editor : List.of(commandEditor, mementoEditor)) {
            editor.insert(0, largeChunk);
            for (int i = 0; i < 10; i++) {
                editor.insert(editor.text().length(), "y");
            }
        }

        assertEquals(commandEditor.text(), mementoEditor.text()); // same result...
        assertEquals(10_010, commandEditor.historySize());        // ...dramatically different footprint
        assertEquals(100_045, mementoEditor.historySize());
        assertTrue(commandEditor.historySize() < mementoEditor.historySize() / 5);
    }

    // ---------- Concurrency ----------

    @Test
    void shouldNotCorruptStateUnderConcurrentReadsWhileWriting() throws Exception {
        UndoableEditor editor = new CommandBasedEditor();
        editor.insert(0, "seed");

        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            List<Future<?>> futures = new java.util.ArrayList<>();
            futures.add(executor.submit(() -> {
                startSignal.await();
                for (int i = 0; i < 100; i++) {
                    editor.insert(editor.text().length(), "x");
                }
                return null;
            }));
            for (int i = 0; i < 9; i++) {
                futures.add(executor.submit(() -> {
                    startSignal.await();
                    for (int j = 0; j < 100; j++) {
                        editor.text();
                        editor.cursor();
                        editor.historySize();
                    }
                    return null;
                }));
            }
            startSignal.countDown();
            for (Future<?> f : futures) {
                f.get();
            }

            assertEquals(104, editor.text().length()); // "seed" (4) + 100 x's
        } finally {
            executor.shutdownNow();
        }
    }
}
