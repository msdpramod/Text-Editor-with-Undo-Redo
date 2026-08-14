package com.pramod.texteditor.session;

import com.pramod.texteditor.core.UndoableEditor;

/**
 * Deliberately thin - all the real batching logic lives in each
 * {@code UndoableEditor} implementation (where it has to, since it
 * affects undo-stack structure), not here. This just uses the editor's
 * own current cursor position for each typed character.
 */
public final class TypingSession {

    private final UndoableEditor editor;

    public TypingSession(UndoableEditor editor) {
        this.editor = editor;
    }

    public void typeCharacter(char c) {
        editor.insertCoalescing(editor.cursor(), String.valueOf(c));
    }
}
