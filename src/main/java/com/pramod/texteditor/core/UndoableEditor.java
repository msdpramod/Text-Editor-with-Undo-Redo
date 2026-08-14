package com.pramod.texteditor.core;

/**
 * Two implementations, correctness-equivalent (same final text and
 * cursor after the same sequence of operations) but with a genuine
 * complexity trade-off, similar in spirit to the sibling Autocomplete
 * project's Naive/Optimized split: {@link CommandBasedEditor} stores
 * only each edit's own footprint, {@link MementoBasedEditor} stores a
 * full document snapshot per undo step. See the design notes for the
 * concrete, measured difference.
 */
public interface UndoableEditor {

    void insert(int position, String text);

    /** Like {@link #insert}, but merges with the immediately preceding insert if it's a direct continuation (e.g. the next typed character), so a burst of typing becomes one undo step. */
    void insertCoalescing(int position, String text);

    void delete(int start, int end);

    /** Atomic delete-then-insert - undoes as a single step, not two. */
    void replace(int start, int end, String newText);

    void undo();

    void redo();

    boolean canUndo();

    boolean canRedo();

    String text();

    int cursor();

    /** Rough total footprint of everything currently held in the undo/redo history, for comparing the two implementations. */
    long historySize();
}
