package com.pramod.texteditor.command;

import com.pramod.texteditor.exception.InvalidPositionException;
import com.pramod.texteditor.exception.InvalidRangeException;

/** The GoF Command pattern's "receiver" - the object commands actually operate on. */
public final class TextDocument {

    private final StringBuilder content = new StringBuilder();
    private int cursorPosition = 0;

    public void insertAt(int position, String text) {
        if (position < 0 || position > content.length()) {
            throw new InvalidPositionException("position " + position + " is out of bounds for length " + content.length());
        }
        content.insert(position, text);
    }

    public void deleteRange(int start, int end) {
        if (start < 0 || end > content.length() || start > end) {
            throw new InvalidRangeException("invalid range [" + start + "," + end + ") for length " + content.length());
        }
        content.delete(start, end);
    }

    public String substring(int start, int end) {
        if (start < 0 || end > content.length() || start > end) {
            throw new InvalidRangeException("invalid range [" + start + "," + end + ") for length " + content.length());
        }
        return content.substring(start, end);
    }

    public String text() {
        return content.toString();
    }

    public int length() {
        return content.length();
    }

    public void setCursor(int position) {
        this.cursorPosition = position;
    }

    public int cursor() {
        return cursorPosition;
    }
}
