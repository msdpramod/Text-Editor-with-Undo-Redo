package com.pramod.texteditor.command;

/** The GoF Command pattern: each edit knows how to both apply and reverse itself. */
public interface EditorCommand {

    void execute(TextDocument document);

    void undo(TextDocument document);

    /** Rough size of what this command stores, for comparing history footprint against the Memento approach. */
    long footprint();
}
