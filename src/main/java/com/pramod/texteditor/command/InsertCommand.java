package com.pramod.texteditor.command;

public final class InsertCommand implements EditorCommand {

    private final int position;
    private final StringBuilder text = new StringBuilder();
    private int cursorBeforeExecute;

    public InsertCommand(int position, String initialText) {
        this.position = position;
        this.text.append(initialText);
    }

    /** True if a further insert at {@code atPosition} would be a direct continuation of this one (e.g. the next typed character). */
    public boolean canCoalesce(int atPosition) {
        return atPosition == position + text.length();
    }

    /** Extends this command with more text, applying it to the document immediately - used for coalesced typing. */
    public void appendText(String more, TextDocument document) {
        document.insertAt(position + text.length(), more);
        text.append(more);
        document.setCursor(position + text.length());
    }

    @Override
    public void execute(TextDocument document) {
        cursorBeforeExecute = document.cursor();
        document.insertAt(position, text.toString());
        document.setCursor(position + text.length());
    }

    @Override
    public void undo(TextDocument document) {
        document.deleteRange(position, position + text.length());
        document.setCursor(cursorBeforeExecute);
    }

    @Override
    public long footprint() {
        return text.length();
    }
}
