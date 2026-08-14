package com.pramod.texteditor.command;

import java.util.ArrayList;
import java.util.List;

/**
 * Groups several commands into one atomic undo unit - e.g. a "replace"
 * operation, which is really a delete followed by an insert but must
 * undo as a single step.
 *
 * <p>{@link #undo} runs sub-commands in REVERSE order, and this is a
 * genuine correctness requirement, not a style preference. Consider
 * replace(0, 5, "HI") on "hello world": execute order is
 * [DeleteCommand(0,5), InsertCommand(0,"HI")], producing "HI world".
 * Undoing in the SAME (forward) order would first try to undo the
 * DeleteCommand - re-inserting "hello" at position 0 - while "HI" is
 * still sitting there, producing the corrupted "helloHI world" instead
 * of restoring "hello world". Undoing in reverse - first removing "HI"
 * (restoring " world"), then re-inserting "hello" (restoring
 * "hello world") - is the only order that's actually correct.
 */
public final class CompositeCommand implements EditorCommand {

    private final List<EditorCommand> commands = new ArrayList<>();

    public void add(EditorCommand command) {
        commands.add(command);
    }

    @Override
    public void execute(TextDocument document) {
        for (EditorCommand command : commands) {
            command.execute(document);
        }
    }

    @Override
    public void undo(TextDocument document) {
        for (int i = commands.size() - 1; i >= 0; i--) {
            commands.get(i).undo(document);
        }
    }

    @Override
    public long footprint() {
        long total = 0;
        for (EditorCommand command : commands) {
            total += command.footprint();
        }
        return total;
    }
}
