package com.pramod.texteditor.command;

public final class DeleteCommand implements EditorCommand {

    private final int start;
    private final int end;
    private String deletedText;
    private int cursorBeforeExecute;

    public DeleteCommand(int start, int end) {
        this.start = start;
        this.end = end;
    }

    @Override
    public void execute(TextDocument document) {
        cursorBeforeExecute = document.cursor();
        deletedText = document.substring(start, end);
        document.deleteRange(start, end);
        document.setCursor(start);
    }

    @Override
    public void undo(TextDocument document) {
        document.insertAt(start, deletedText);
        document.setCursor(cursorBeforeExecute);
    }

    @Override
    public long footprint() {
        return deletedText == null ? 0 : deletedText.length();
    }
}
