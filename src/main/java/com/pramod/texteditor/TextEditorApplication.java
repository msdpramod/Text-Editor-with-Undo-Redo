package com.pramod.texteditor;

import com.pramod.texteditor.core.CommandBasedEditor;
import com.pramod.texteditor.core.MementoBasedEditor;
import com.pramod.texteditor.core.UndoableEditor;
import com.pramod.texteditor.session.TypingSession;

import java.util.List;

/**
 * Run with: java -cp out com.pramod.texteditor.TextEditorApplication
 */
public final class TextEditorApplication {

    public static void main(String[] args) {
        System.out.println("--- Basic insert/delete/undo/redo ---");
        UndoableEditor editor = new CommandBasedEditor();
        editor.insert(0, "Hello");
        editor.insert(5, " World");
        System.out.println("After two inserts: \"" + editor.text() + "\"");
        editor.undo();
        System.out.println("After one undo: \"" + editor.text() + "\"");
        editor.redo();
        System.out.println("After redo: \"" + editor.text() + "\"");

        System.out.println("\n--- New edit after undo clears the redo stack ---");
        editor.undo();
        editor.insert(5, "!");
        System.out.println("Text: \"" + editor.text() + "\", canRedo: " + editor.canRedo());

        System.out.println("\n--- Character-by-character typing coalesces into ONE undo step ---");
        UndoableEditor typed = new CommandBasedEditor();
        TypingSession session = new TypingSession(typed);
        for (char c : "hello".toCharArray()) {
            session.typeCharacter(c);
        }
        System.out.println("After typing \"hello\" one character at a time: \"" + typed.text() + "\"");
        typed.undo();
        System.out.println("After ONE undo: \"" + typed.text() + "\" (removes the whole word, not just the last letter)");

        System.out.println("\n--- replace() is atomic and correctly undoes as one step, in reverse order ---");
        UndoableEditor replaceDemo = new CommandBasedEditor();
        replaceDemo.insert(0, "hello world");
        replaceDemo.replace(0, 5, "HI");
        System.out.println("After replace(0,5,\"HI\"): \"" + replaceDemo.text() + "\"");
        replaceDemo.undo();
        System.out.println("After undo: \"" + replaceDemo.text() + "\" (fully restored, not corrupted)");

        System.out.println("\n--- Command vs Memento: same results, very different history footprint ---");
        UndoableEditor commandEditor = new CommandBasedEditor();
        UndoableEditor mementoEditor = new MementoBasedEditor();
        String largeChunk = "x".repeat(10_000);
        for (UndoableEditor e : List.of(commandEditor, mementoEditor)) {
            e.insert(0, largeChunk);
            for (int i = 0; i < 10; i++) {
                e.insert(e.text().length(), "y");
            }
        }
        System.out.println("Same final text length: command=" + commandEditor.text().length()
                + ", memento=" + mementoEditor.text().length());
        System.out.println("Command-based history footprint: " + commandEditor.historySize());
        System.out.println("Memento-based history footprint: " + mementoEditor.historySize());
    }
}
