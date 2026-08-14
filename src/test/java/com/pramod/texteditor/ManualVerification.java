package com.pramod.texteditor;

import com.pramod.texteditor.core.CommandBasedEditor;
import com.pramod.texteditor.core.MementoBasedEditor;
import com.pramod.texteditor.core.UndoableEditor;
import com.pramod.texteditor.exception.*;
import com.pramod.texteditor.session.TypingSession;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ManualVerification {

    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) throws Exception {
        shouldInsertAndDelete();
        undoShouldReverseTheLastEdit();
        redoShouldReapplyAnUndoneEdit();
        newEditAfterUndoShouldClearRedoHistory();
        undoShouldRestoreCursorPosition();
        shouldThrowWhenUndoingWithEmptyHistory();
        shouldThrowWhenRedoingWithEmptyHistory();
        shouldRejectOutOfBoundsInsertPosition();
        shouldRejectInvalidDeleteRange();
        coalescedTypingShouldUndoAsOneStep();
        nonConsecutiveInsertsShouldNotCoalesce();
        replaceShouldBeAtomicAndUndoInOneStep();
        replaceUndoRedoRoundTripShouldBeStable();
        commandBasedShouldHaveDramaticallySmallerHistoryFootprintThanMemento();
        shouldNotCorruptStateUnderConcurrentReadsWhileWriting();

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static void check(String name, boolean condition) {
        if (condition) { passed++; System.out.println("PASS  " + name); }
        else { failed++; System.out.println("FAIL  " + name); }
    }

    static List<UndoableEditor> bothImplementations() {
        return List.of(new CommandBasedEditor(), new MementoBasedEditor());
    }

    static void shouldInsertAndDelete() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            editor.insert(5, " World");
            ok &= "Hello World".equals(editor.text());
            editor.delete(5, 11);
            ok &= "Hello".equals(editor.text());
        }
        check("shouldInsertAndDelete", ok);
    }

    static void undoShouldReverseTheLastEdit() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            editor.insert(5, " World");
            editor.undo();
            ok &= "Hello".equals(editor.text());
        }
        check("undoShouldReverseTheLastEdit", ok);
    }

    static void redoShouldReapplyAnUndoneEdit() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            editor.undo();
            editor.redo();
            ok &= "Hello".equals(editor.text());
        }
        check("redoShouldReapplyAnUndoneEdit", ok);
    }

    static void newEditAfterUndoShouldClearRedoHistory() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            editor.insert(5, " World");
            editor.undo();
            editor.insert(5, "!");
            ok &= !editor.canRedo();
            boolean threw = false;
            try { editor.redo(); } catch (NothingToRedoException e) { threw = true; }
            ok &= threw;
        }
        check("newEditAfterUndoShouldClearRedoHistory", ok);
    }

    static void undoShouldRestoreCursorPosition() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "Hello");
            int cursorAfterFirst = editor.cursor();
            editor.insert(5, " World");
            editor.undo();
            ok &= cursorAfterFirst == editor.cursor();
        }
        check("undoShouldRestoreCursorPosition", ok);
    }

    static void shouldThrowWhenUndoingWithEmptyHistory() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            boolean threw = false;
            try { editor.undo(); } catch (NothingToUndoException e) { threw = true; }
            ok &= threw;
        }
        check("shouldThrowWhenUndoingWithEmptyHistory", ok);
    }

    static void shouldThrowWhenRedoingWithEmptyHistory() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            boolean threw = false;
            try { editor.redo(); } catch (NothingToRedoException e) { threw = true; }
            ok &= threw;
        }
        check("shouldThrowWhenRedoingWithEmptyHistory", ok);
    }

    static void shouldRejectOutOfBoundsInsertPosition() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "abc");
            boolean threw = false;
            try { editor.insert(100, "x"); } catch (InvalidPositionException e) { threw = true; }
            ok &= threw;
        }
        check("shouldRejectOutOfBoundsInsertPosition", ok);
    }

    static void shouldRejectInvalidDeleteRange() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "abc");
            boolean t1 = false, t2 = false;
            try { editor.delete(2, 1); } catch (InvalidRangeException e) { t1 = true; }
            try { editor.delete(0, 100); } catch (InvalidRangeException e) { t2 = true; }
            ok &= t1 && t2;
        }
        check("shouldRejectInvalidDeleteRange", ok);
    }

    static void coalescedTypingShouldUndoAsOneStep() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            TypingSession session = new TypingSession(editor);
            for (char c : "hello".toCharArray()) {
                session.typeCharacter(c);
            }
            ok &= "hello".equals(editor.text());
            editor.undo();
            ok &= "".equals(editor.text());
            ok &= !editor.canUndo();
        }
        check("coalescedTypingShouldUndoAsOneStep", ok);
    }

    static void nonConsecutiveInsertsShouldNotCoalesce() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insertCoalescing(0, "a");
            editor.insertCoalescing(0, "b");
            editor.undo();
            ok &= editor.canUndo();
        }
        check("nonConsecutiveInsertsShouldNotCoalesce", ok);
    }

    static void replaceShouldBeAtomicAndUndoInOneStep() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "hello world");
            editor.replace(0, 5, "HI");
            ok &= "HI world".equals(editor.text());
            editor.undo();
            ok &= "hello world".equals(editor.text());
        }
        check("replaceShouldBeAtomicAndUndoInOneStep", ok);
    }

    static void replaceUndoRedoRoundTripShouldBeStable() {
        boolean ok = true;
        for (UndoableEditor editor : bothImplementations()) {
            editor.insert(0, "hello world");
            editor.replace(0, 5, "HI");
            editor.undo();
            editor.redo();
            ok &= "HI world".equals(editor.text());
        }
        check("replaceUndoRedoRoundTripShouldBeStable", ok);
    }

    static void commandBasedShouldHaveDramaticallySmallerHistoryFootprintThanMemento() {
        UndoableEditor commandEditor = new CommandBasedEditor();
        UndoableEditor mementoEditor = new MementoBasedEditor();
        String largeChunk = "x".repeat(10_000);

        for (UndoableEditor editor : List.of(commandEditor, mementoEditor)) {
            editor.insert(0, largeChunk);
            for (int i = 0; i < 10; i++) {
                editor.insert(editor.text().length(), "y");
            }
        }

        boolean ok = commandEditor.text().equals(mementoEditor.text())
                && commandEditor.historySize() == 10_010
                && mementoEditor.historySize() == 100_045
                && commandEditor.historySize() < mementoEditor.historySize() / 5;
        check("commandBasedShouldHaveDramaticallySmallerHistoryFootprintThanMemento", ok);
    }

    static void shouldNotCorruptStateUnderConcurrentReadsWhileWriting() throws Exception {
        UndoableEditor editor = new CommandBasedEditor();
        editor.insert(0, "seed");

        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            List<Future<?>> futures = new ArrayList<>();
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

            check("shouldNotCorruptStateUnderConcurrentReadsWhileWriting", editor.text().length() == 104);
        } finally {
            executor.shutdownNow();
        }
    }
}
