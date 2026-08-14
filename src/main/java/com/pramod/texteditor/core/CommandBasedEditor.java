package com.pramod.texteditor.core;

import com.pramod.texteditor.command.*;
import com.pramod.texteditor.exception.NothingToRedoException;
import com.pramod.texteditor.exception.NothingToUndoException;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * {@code synchronized} here protects the atomicity of "mutate the
 * document AND update the undo/redo stacks together" - a different
 * reason than the Vending Machine/ATM projects' coarse lock (which
 * modeled genuine physical exclusivity). This editor isn't designed
 * for concurrent multi-user editing (that's a genuinely different,
 * much harder problem - operational transforms or CRDTs, well out of
 * this project's scope); the lock exists purely so a single logical
 * edit's several field updates can't be observed half-done.
 */
public final class CommandBasedEditor implements UndoableEditor {

    private final TextDocument document = new TextDocument();
    private final Deque<EditorCommand> undoStack = new ArrayDeque<>();
    private final Deque<EditorCommand> redoStack = new ArrayDeque<>();

    @Override
    public synchronized void insert(int position, String text) {
        EditorCommand command = new InsertCommand(position, text);
        command.execute(document);
        recordAndClearRedo(command);
    }

    @Override
    public synchronized void insertCoalescing(int position, String text) {
        if (!undoStack.isEmpty() && undoStack.peek() instanceof InsertCommand last && last.canCoalesce(position)) {
            last.appendText(text, document);
            redoStack.clear();
            return;
        }
        insert(position, text);
    }

    @Override
    public synchronized void delete(int start, int end) {
        EditorCommand command = new DeleteCommand(start, end);
        command.execute(document);
        recordAndClearRedo(command);
    }

    @Override
    public synchronized void replace(int start, int end, String newText) {
        CompositeCommand composite = new CompositeCommand();
        composite.add(new DeleteCommand(start, end));
        composite.add(new InsertCommand(start, newText));
        composite.execute(document);
        recordAndClearRedo(composite);
    }

    @Override
    public synchronized void undo() {
        if (undoStack.isEmpty()) {
            throw new NothingToUndoException("Nothing to undo");
        }
        EditorCommand command = undoStack.pop();
        command.undo(document);
        redoStack.push(command);
    }

    @Override
    public synchronized void redo() {
        if (redoStack.isEmpty()) {
            throw new NothingToRedoException("Nothing to redo");
        }
        EditorCommand command = redoStack.pop();
        command.execute(document);
        undoStack.push(command);
    }

    @Override
    public synchronized boolean canUndo() {
        return !undoStack.isEmpty();
    }

    @Override
    public synchronized boolean canRedo() {
        return !redoStack.isEmpty();
    }

    @Override
    public synchronized String text() {
        return document.text();
    }

    @Override
    public synchronized int cursor() {
        return document.cursor();
    }

    @Override
    public synchronized long historySize() {
        long total = 0;
        for (EditorCommand command : undoStack) {
            total += command.footprint();
        }
        for (EditorCommand command : redoStack) {
            total += command.footprint();
        }
        return total;
    }

    private void recordAndClearRedo(EditorCommand command) {
        undoStack.push(command);
        redoStack.clear();
    }
}
