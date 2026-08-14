package com.pramod.texteditor.core;

import com.pramod.texteditor.exception.InvalidPositionException;
import com.pramod.texteditor.exception.InvalidRangeException;
import com.pramod.texteditor.exception.NothingToRedoException;
import com.pramod.texteditor.exception.NothingToUndoException;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Same locking reasoning as {@link CommandBasedEditor}: protects the
 * atomicity of a single logical edit's field updates, not physical
 * exclusivity.
 *
 * <p>The other side of the Command-vs-Memento trade-off, beyond raw
 * memory: {@link #replace} here needs no special handling at all - it's
 * just one snapshot before, one content swap. Compare that to
 * {@code CommandBasedEditor.replace}, which needed a
 * {@code CompositeCommand} and a hand-verified argument for why undoing
 * in reverse order is a correctness requirement. Memento trades memory
 * efficiency for genuinely lower implementation risk on compound
 * operations - there's no way to get the "undo order" wrong here,
 * because there's no per-step order to get wrong.
 */
public final class MementoBasedEditor implements UndoableEditor {

    private String content = "";
    private int cursor = 0;

    private final Deque<DocumentSnapshot> undoStack = new ArrayDeque<>();
    private final Deque<DocumentSnapshot> redoStack = new ArrayDeque<>();

    /** -1 means no coalescing run is currently active. */
    private int coalescingRunStart = -1;

    @Override
    public synchronized void insert(int position, String text) {
        validatePosition(position);
        coalescingRunStart = -1;
        undoStack.push(new DocumentSnapshot(content, cursor));
        applyInsert(position, text);
        redoStack.clear();
    }

    @Override
    public synchronized void insertCoalescing(int position, String text) {
        validatePosition(position);
        if (coalescingRunStart == -1 || position != cursor) {
            undoStack.push(new DocumentSnapshot(content, cursor));
            coalescingRunStart = position;
        }
        applyInsert(position, text);
        redoStack.clear();
    }

    @Override
    public synchronized void delete(int start, int end) {
        validateRange(start, end);
        coalescingRunStart = -1;
        undoStack.push(new DocumentSnapshot(content, cursor));
        content = content.substring(0, start) + content.substring(end);
        cursor = start;
        redoStack.clear();
    }

    @Override
    public synchronized void replace(int start, int end, String newText) {
        validateRange(start, end);
        coalescingRunStart = -1;
        undoStack.push(new DocumentSnapshot(content, cursor));
        content = content.substring(0, start) + newText + content.substring(end);
        cursor = start + newText.length();
        redoStack.clear();
    }

    @Override
    public synchronized void undo() {
        if (undoStack.isEmpty()) {
            throw new NothingToUndoException("Nothing to undo");
        }
        coalescingRunStart = -1;
        DocumentSnapshot previous = undoStack.pop();
        redoStack.push(new DocumentSnapshot(content, cursor));
        content = previous.content();
        cursor = previous.cursor();
    }

    @Override
    public synchronized void redo() {
        if (redoStack.isEmpty()) {
            throw new NothingToRedoException("Nothing to redo");
        }
        coalescingRunStart = -1;
        DocumentSnapshot next = redoStack.pop();
        undoStack.push(new DocumentSnapshot(content, cursor));
        content = next.content();
        cursor = next.cursor();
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
        return content;
    }

    @Override
    public synchronized int cursor() {
        return cursor;
    }

    @Override
    public synchronized long historySize() {
        long total = 0;
        for (DocumentSnapshot snapshot : undoStack) {
            total += snapshot.content().length();
        }
        for (DocumentSnapshot snapshot : redoStack) {
            total += snapshot.content().length();
        }
        return total;
    }

    private void applyInsert(int position, String text) {
        content = content.substring(0, position) + text + content.substring(position);
        cursor = position + text.length();
    }

    private void validatePosition(int position) {
        if (position < 0 || position > content.length()) {
            throw new InvalidPositionException("position " + position + " is out of bounds for length " + content.length());
        }
    }

    private void validateRange(int start, int end) {
        if (start < 0 || end > content.length() || start > end) {
            throw new InvalidRangeException("invalid range [" + start + "," + end + ") for length " + content.length());
        }
    }
}
