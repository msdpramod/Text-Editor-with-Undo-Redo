# Text Editor with Undo/Redo — LLD Implementation

A complete, thread-safe text editor with two correctness-equivalent
undo/redo implementations — the Command pattern and the Memento
pattern — a hand-verified proof of why compound undo must run in
reverse order, and command-coalescing so a burst of typing undoes as
one step.

## Problem Statement

Design and implement a **text editor** supporting insert, delete, and
replace operations, each individually undoable and redoable, with
realistic behavior around what counts as "one" undo step and what
happens to redo history once a new edit is made.

### Functional Requirements

1. **Editing**
   - Insert text at a position, delete a range, and replace a range
     with new text — replace must undo as a *single* step, not as a
     separate delete followed by a separate insert.
   - Every edit updates the cursor position to just after the edit;
     undoing an edit restores the cursor to wherever it was
     immediately before that edit.

2. **Undo/redo**
   - Undo reverses the most recent edit; redo re-applies the most
     recently undone edit.
   - Making a *new* edit after one or more undos must discard the
     now-unreachable redo history — you can't redo something after
     you've branched off with a different edit.
   - Undoing or redoing with nothing available to undo/redo must fail
     clearly, not silently no-op.

3. **Batched typing**
   - Typing a burst of individual characters (as a live UI would send
     them, one at a time) must still show each character immediately
     in the document, but undo as *one* step for the whole burst —
     not one undo step per keystroke.
   - A non-consecutive edit (the cursor moved somewhere else) must end
     the current batch rather than silently merging into it.

4. **Two implementation strategies**
   - One storing only what each edit itself changed.
   - One storing a full document snapshot before each edit.
   - Both must produce **identical** final text and cursor state for
     the same sequence of operations — the interesting difference
     between them must be complexity and implementation risk, not
     correctness.

### Non-Functional Requirements

- **Thread safety**: concurrent access (e.g. a UI thread editing while
  a background thread reads for autosave) must not corrupt state.
- **Validation**: out-of-bounds positions and invalid ranges must be
  rejected with a clear, custom exception — including from *every*
  code path that touches document bounds, not just the obvious one
  (see design notes for a bug this exact gap caused).

### Out of Scope (for this implementation)

- Real-time collaborative multi-user editing (operational transforms
  or CRDTs) — this editor's locking exists for internal consistency,
  not to give concurrent edits from multiple users a meaningful merged
  result; that's a genuinely different, much harder problem.
- Rich text/formatting — this is a plain-text buffer.
- Persisting undo history across a restart.
- A time-based (rather than position-based) batching heuristic for
  typing bursts — coalescing here is purely "is this insert a direct
  continuation of the previous one," not "did enough time pass."

## Structure

```
src/main/java/com/pramod/texteditor/
├── TextEditorApplication.java        # runnable demo (has a main method)
│
├── exception/                        # custom runtime exceptions
│   ├── InvalidPositionException.java, InvalidRangeException.java
│   └── NothingToUndoException.java, NothingToRedoException.java
│
├── command/                           # the Command pattern
│   ├── TextDocument.java              # the receiver
│   ├── EditorCommand.java             # execute/undo contract
│   ├── InsertCommand.java, DeleteCommand.java
│   └── CompositeCommand.java          # groups sub-commands into one atomic undo unit
│
├── core/                              # the shared contract + two independent strategies
│   ├── UndoableEditor.java
│   ├── CommandBasedEditor.java        # O(edit size) history
│   ├── MementoBasedEditor.java        # O(document size) history
│   └── DocumentSnapshot.java          # the Memento object
│
└── session/
    └── TypingSession.java             # thin wrapper driving character-by-character typing

src/test/java/com/pramod/texteditor/
├── TextEditorTest.java                # JUnit 5 suite
└── ManualVerification.java            # plain-assertion runner (no JUnit needed)
```

## Flow of Implementation

```
├── TextDocument.java                                             # the Command pattern's receiver
├── EditorCommand.java, InsertCommand.java, DeleteCommand.java,
│   CompositeCommand.java                                         # each edit as a reversible object
├── UndoableEditor.java                                           # the shared contract
├── CommandBasedEditor.java, MementoBasedEditor.java,
│   DocumentSnapshot.java                                         # two independent strategies
├── InvalidPositionException.java, InvalidRangeException.java,
│   NothingToUndoException.java, NothingToRedoException.java
├── TypingSession.java                                            # drives character-by-character typing
└── TextEditorApplication.java                                    # runnable demo (has a main method)
```

## Design notes (things an interviewer will probe)

- **Command and Memento, both explicitly implemented and directly
  compared, not just one chosen and the other described.** This
  continues the series' practice of naming GoF patterns explicitly
  (Composite in the File System project, State in the Vending Machine,
  Decorator in the Cache project) - here, two patterns solve the exact
  same problem with a genuine, *measured* trade-off, not just a
  narrative claim: after inserting a 10,000-character chunk followed by
  ten single-character inserts, `CommandBasedEditor`'s history holds
  10,010 characters of footprint (each edit's own size) while
  `MementoBasedEditor`'s holds 100,045 (a near-full-document snapshot
  before each of the eleven edits) - both numbers hand-computed before
  the code was run, and asserted exactly in
  `commandBasedShouldHaveDramaticallySmallerHistoryFootprintThanMemento`.
- **The trade-off cuts a second way beyond memory: implementation
  risk for compound operations.** `CommandBasedEditor.replace()` needs
  a `CompositeCommand` whose `undo()` must run sub-commands in
  *reverse* order - and this is a genuine correctness requirement, not
  a style choice, verified by hand-tracing `replace(0, 5, "HI")` on
  `"hello world"` both ways: reverse order correctly restores
  `"hello world"`, while forward order would try to re-insert `"hello"`
  into the document *before* removing `"HI"`, producing the corrupted
  `"helloHI world"`. `MementoBasedEditor.replace()` has no such
  concern at all - it's one snapshot, one content swap, with no
  per-step ordering to get wrong. Memento is safer to implement
  correctly for compound operations; Command is far cheaper in memory.
  Neither is strictly better - which one to reach for depends on which
  cost matters more for a given editor's typical documents and edit
  patterns.
- **A real bug was found and fixed while building this**, worth
  documenting honestly: `TextDocument.deleteRange()` validated its
  range, but `TextDocument.substring()` didn't - and `DeleteCommand
  .execute()` calls `substring()` *first* (to capture the deleted text
  for undo) before calling `deleteRange()`. An invalid range therefore
  crashed with a raw JDK `StringIndexOutOfBoundsException` instead of
  this project's documented `InvalidRangeException`, discovered the
  moment the `shouldRejectInvalidDeleteRange` test actually ran rather
  than by inspection. The fix - validating in `substring()` too - is a
  small reminder that a receiver object's invariant needs to be
  enforced at *every* entry point that can violate it, not just the
  one path a developer happens to think of first while writing the
  happy path.
- **Coalescing keeps live document updates immediate while still
  producing one undo step per burst**, rather than the simpler-but-
  worse alternative of buffering keystrokes client-side and only
  committing them to the document on flush (which would mean the
  document doesn't reflect what's been typed until the batch ends - not
  how a real editor behaves). `InsertCommand` supports being extended
  in place (`appendText`) precisely so each keystroke can apply to the
  document immediately while still growing the *same* undo entry.

## Run the demo (no external dependencies)

```bash
javac -d out $(find src/main/java -name "*.java")
java -cp out com.pramod.texteditor.TextEditorApplication
```

## Run the tests (requires Maven + internet access to Maven Central)

```bash
mvn test
```

## Run the demo via Maven

```bash
mvn compile exec:java
```
