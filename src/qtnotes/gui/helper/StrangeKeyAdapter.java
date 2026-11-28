package qtnotes.gui.helper;

import qtnotes.actions.UndoAction;
import qtnotes.actions.UndoActionType;
import qtnotes.actions.Undoer;
import qtnotes.gui.GUIHandler;

import javax.swing.text.*;
import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

enum ACTION {
    NOTHING, FULL_QT, LINE_QT, POST_TEXT
}

public class StrangeKeyAdapter extends KeyAdapter {

    private static ACTION actionToDo = ACTION.NOTHING;
    public static final Pattern spaceOrEnter = Pattern.compile("[ \n]");
    public Undoer undoer = new Undoer();

    @Override
    public void keyReleased(KeyEvent e) {
        switch (actionToDo) {
            case FULL_QT -> GUIHandler.fullTextQT();
            case LINE_QT -> GUIHandler.fullLineQT();
            case POST_TEXT -> GUIHandler.postQTClean();
        }
        actionToDo = ACTION.NOTHING;
    }

    @Override
    public void keyPressed(KeyEvent e) {
        GUIHandler.saveCount = 2;
        int charCode = e.getKeyCode();
        if (ignoreKeys(charCode)) {
            return;
        }
        if (needAutoCorrect(charCode)){
            try {
                GUIHandler.autoCorrectCheck();
            } catch (BadLocationException ex) {
                throw new RuntimeException(ex);
            }
        }
        if (charCode == KeyEvent.VK_ENTER) {
            if (e.isShiftDown()) {
                removeModifiers(e);
            }
            var selected = GUIHandler.getSelectedText();
            var location = GUIHandler.getCursorLocationOrSelectStart();
            if (selected != null) {
                undoer.removeTextUndo(location, selected);
            }
            undoer.addingTextUndo(location, "\n");
            actionToDo = ACTION.FULL_QT;
            return;
        }

        if (DoMovement(e, charCode)) {
            actionToDo = ACTION.POST_TEXT;
            return;
        }

        if (doDelete(e, charCode) || doBackspace(e, charCode)) {
            return;
        }

        if (doCuts(e, charCode)) return;

        if (undoRedo(e, charCode)) return;

        if (specialSearch(e)) return;

        var selected = GUIHandler.getSelectedText();

        if (charCode == KeyEvent.VK_TAB && (e.isShiftDown() || selected != null)) {
            removeTab(e.isShiftDown(), true);
            e.consume();
            return;
        }
        if (selected != null) {
            undoer.removeTextUndo(GUIHandler.getCursorLocationOrSelectStart(), selected);
            undoer.addingTextUndo(GUIHandler.getCursorLocationOrSelectStart(), "" + e.getKeyChar());
            actionToDo = ACTION.FULL_QT;
            return;
        }
        actionToDo = ACTION.LINE_QT;
        undoer.addingTextUndo(GUIHandler.getCursorLocationOrSelectStart(), "" + e.getKeyChar());
    }

    private boolean needAutoCorrect(int charCode) {
        return charCode == KeyEvent.VK_ENTER || 
                charCode == KeyEvent.VK_SPACE;
    }

    private boolean specialSearch(KeyEvent e) {
        var keyCode = e.getKeyChar();
        if (keyCode != '.' &&
                keyCode != ',' &&
                keyCode != '\'' &&
                keyCode != '\"' &&
                keyCode != '!' &&
                keyCode != '?'
        ) return false;
        if (e.isControlDown()) {
            specialSearch(e, true);
            return true;
        }
        else if (e.isAltDown()){
            specialSearch(e, false);
            return true;
        }
        return false;
    }

    private static void specialSearch(KeyEvent e, boolean goingDown) {
        var selected = GUIHandler.getSelectedText();
        String value = "" + e.getKeyChar();
        if (e.getKeyCode() == KeyEvent.VK_PERIOD || e.getKeyCode() == KeyEvent.VK_COMMA){
            value = "-" + value;
        }
        int index;
        try {
            if (goingDown)
            index = selected != null ? selected.lastIndexOf(value) : 
                    GUIHandler.getTextOffset(0, Math.max(GUIHandler.getCursorLocationOrSelectStart() - 1, 0)).lastIndexOf(value);
            else {
                var length =GUIHandler.getEditorText().length();
                index = selected != null ? selected.indexOf(value) :
                        GUIHandler.getTextOffset(Math.min(GUIHandler.getCursorLocationOrSelectStart() + 1, length), length).indexOf(value);
            }
        } catch (BadLocationException ex) {
            throw new RuntimeException(ex);
        }
        if (index != -1)
            GUIHandler.getEditorTextArea().setCaretPosition(index + (goingDown ? 0 : GUIHandler.getCursorLocationOrSelectStart() + 1) + value.length());
    }

    private boolean undoRedo(KeyEvent e, int charCode) {
        if (!e.isControlDown()) return false;
        if (charCode == KeyEvent.VK_Y) {
            e.consume();
            var thing = undoer.redoAnAction();
            if (thing == null) return true;
            if (thing.isTab()) {
                doTabUndo(thing, true);
            } else {
                var text = thing.text.toString();
                if (thing.actionType != UndoActionType.ADD) {
                    removeFromUndo(thing, text);
                } else {
                    reAddFromUndo(text, thing);
                }
                correctEdit(text);
            }
            return true;
        }
        if (charCode == KeyEvent.VK_Z) {
            e.consume();
            var thing = undoer.undoAnAction();
            if (thing == null) return true;
            if (thing.isTab()) {
                doTabUndo(thing, false);
            } else {
                var text = thing.text.toString();
                if (thing.actionType == UndoActionType.ADD) {
                    removeFromUndo(thing, text);
                } else {
                    reAddFromUndo(text, thing);
                }
                correctEdit(text);
            }
            return true;
        }
        return false;
    }

    private static void reAddFromUndo(String text, UndoAction thing) {
        var length = GUIHandler.getEditorText().length();
        GUIHandler.getEditorTextArea().insert(text, Math.min(thing.location, length));
        if (thing.text.length() > 1) {
            GUIHandler.setSelectedOffset(thing.location, thing.location + text.length());
        } else {
            GUIHandler.getEditorTextArea().setCaretPosition(thing.location + 1);
        }
    }

    private static void removeFromUndo(UndoAction thing, String text) {
        GUIHandler.getEditorTextArea().replaceRange("", thing.location, thing.location + text.length());
        GUIHandler.getEditorTextArea().setCaretPosition(thing.location);
    }

    private void doTabUndo(UndoAction thing, boolean redoing) {
        var ints = Undoer.getTabLines(thing);
        try {
            int lineNumQuickStart = GUIHandler.getEditorTextArea().getLineStartOffset(Integer.parseInt(ints[0]));
            int lineNumQuickEnd = (GUIHandler.getEditorTextArea().getLineEndOffset(Integer.parseInt(ints[1])));
            if (GUIHandler.getTextOffset(lineNumQuickStart, lineNumQuickEnd).endsWith("\n"))
                lineNumQuickEnd--;
            GUIHandler.setSelectedOffset(
                    lineNumQuickStart,
                    lineNumQuickEnd);
            var simulateShiftIsDown = redoing == (thing.actionType == UndoActionType.DELETE);

            var offsets = Undoer.getTabOffset(thing);
            var oldEnd = Integer.parseInt(offsets[1]);
            var oldStart = Integer.parseInt(offsets[0]);
            boolean startAtLine = offsets[2].equals("1");
            removeTab(simulateShiftIsDown, false);
            if (!redoing && thing.actionType == UndoActionType.DELETE)
                for (int i = 2; i < ints.length; i++) {
                    try {
                        GUIHandler.getEditorTextArea().setCaretPosition(
                                GUIHandler.getEditorTextArea().getLineStartOffset(Integer.parseInt(ints[i])));
                        removeTab(true, false);
                    } catch (BadLocationException ex) {
                        throw new RuntimeException(ex);
                    }
                }
            actionToDo = ACTION.FULL_QT;

            if (oldEnd <= GUIHandler.getEditorText().length())
                lineNumQuickEnd = GUIHandler.getEditorTextArea().getLineOfOffset(oldEnd);
            else {
                lineNumQuickEnd = GUIHandler.getEditorTextArea().getLineCount() - 1;
            }
            lineNumQuickStart = GUIHandler.getEditorTextArea().getLineOfOffset(oldStart);
            int mount = lineNumQuickEnd - lineNumQuickStart + 1 + (ints.length - 2);
            //if you come in on redo
            if (redoing) {
                if (thing.actionType == UndoActionType.DELETE) {
                    oldStart -= mount;
                    if (lineNumQuickEnd != lineNumQuickStart)
                        oldEnd += mount;
                    else
                        oldEnd -= mount;
                    GUIHandler.setSelectedOffset(Math.max(0, oldStart), Math.min(GUIHandler.getEditorText().length(), oldEnd));
                    //where you shifted
                } else {
                    //where you didnt shift
                    if (startAtLine)
                        oldStart--;
                    oldEnd += mount;
                    GUIHandler.setSelectedOffset(Math.max(0, oldStart), Math.min(GUIHandler.getEditorText().length(), oldEnd));
                }
            }
            //if you come in on undo
            else {
                if (thing.actionType == UndoActionType.DELETE) {
                    if (lineNumQuickEnd != lineNumQuickStart)
                        oldEnd += mount;
                }
                GUIHandler.setSelectedOffset(Math.max(0, oldStart), Math.min(GUIHandler.getEditorText().length(), oldEnd));
            }
        } catch (BadLocationException ex) {
            throw new RuntimeException(ex);
        }
    }

    private boolean doCuts(KeyEvent e, int charCode) {
        if (e.isAltDown()){
            if (charCode == KeyEvent.VK_V) {
                pasteIntoEdit(true);
                actionToDo = ACTION.FULL_QT;
                return true;
            }
        }
        if (!e.isControlDown()) return false;
        if (charCode == KeyEvent.VK_V) {
            pasteIntoEdit(false);
            actionToDo = ACTION.FULL_QT;
            GUIHandler.PasteAutoCorrect();
            return true;
        } else if (charCode == KeyEvent.VK_X) {
            CopyIntoEdit(true);
            actionToDo = ACTION.FULL_QT;
            return true;
        } else if (charCode == KeyEvent.VK_C) {
            CopyIntoEdit(false);
            return true;
        }
        return false;
    }

    void pasteIntoEdit(boolean withIgnore) {
        Clipboard cb = Toolkit.getDefaultToolkit().getSystemClipboard();
        try {
            String text;
            var trans = cb.getContents(null);
            if (trans.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                text = (String) trans.getTransferData(DataFlavor.stringFlavor);
                var selected = GUIHandler.getSelectedText();
                var resetSelect = GUIHandler.getCursorLocationOrSelectStart();
                if (selected != null) {
                    undoer.removeTextUndo(GUIHandler.getCursorLocationOrSelectStart(), selected);
                    GUIHandler.getEditorTextArea().replaceRange("", GUIHandler.getEditorTextArea().getSelectionStart(), GUIHandler.getEditorTextArea().getSelectionEnd());
                }
                if (withIgnore)
                    text = "\\<" + text.replace("\n", "\\<\n\\<") + "\\<";
                undoer.addingTextUndo(GUIHandler.getCursorLocationOrSelectStart(), text);
                GUIHandler.getEditorTextArea().insert(text, resetSelect);
                GUIHandler.setSelectedLength(resetSelect, text.length());
            }

        } catch (IOException | UnsupportedFlavorException ex) {
            throw new RuntimeException(ex);
        }
    }

    void CopyIntoEdit(boolean cut) {
        var selected = GUIHandler.getSelectedText();
        if (selected == null) {
            int lineStart, lineEnd;
            try {
                int line = GUIHandler.getCurrentLine();
                lineStart = GUIHandler.getEditorTextArea().getLineStartOffset(line);
                lineEnd = GUIHandler.getEditorTextArea().getLineEndOffset(line);
            } catch (BadLocationException e) {
                throw new RuntimeException(e);
            }
            GUIHandler.setSelectedOffset(lineStart, lineEnd);
            selected = GUIHandler.getEditorTextArea().getSelectedText();
            if (selected == null || selected.isEmpty()) return;
        }
        if (cut) {
            undoer.removeTextUndo(GUIHandler.getCursorLocationOrSelectStart(), selected);
            GUIHandler.getEditorTextArea().replaceRange("", GUIHandler.getCursorLocationOrSelectStart(), GUIHandler.getEditorTextArea().getSelectionEnd());
            GUIHandler.getEditorTextArea().setCaretPosition(GUIHandler.getCursorLocationOrSelectStart());
        }
        Clipboard cb = Toolkit.getDefaultToolkit().getSystemClipboard();

        StringSelection data = new StringSelection(selected);
        cb.setContents(data, null);
    }

    private static boolean DoMovement(KeyEvent e, int charCode) {
        if (KeyEvent.VK_PAGE_DOWN == charCode || KeyEvent.VK_PAGE_UP == charCode) return true;
        if (charCode == KeyEvent.VK_HOME) {
            homeOrEnd(e, true);
            return true;
        } else if (charCode == KeyEvent.VK_END) {
            homeOrEnd(e, false);
            return true;
        }
        int next = getNextCtrlMovement(charCode);
        if (next == -1) return false;
        if (e.isAltDown()) {
            int from = GUIHandler.getEditorTextArea().getSelectionStart();
            if (charCode == KeyEvent.VK_RIGHT) {
                from = (rightClosestBorder(from));
                next = GUIHandler.getEditorTextArea().getSelectionEnd();
            } else {
                next = (leftClosestBorder(GUIHandler.getEditorTextArea().getSelectionEnd()));
            }
            if (from != next) {
                setSelection(from, next);
            }
            e.consume();
            return true;
        }
        if (!e.isControlDown()) {
            return true;
        }
        if (e.isShiftDown()) {
            int from = GUIHandler.getEditorTextArea().getSelectionStart();
            setSelection(from, next);
        } else {
            GUIHandler.getEditorTextArea().setCaretPosition(next);
        }
        e.consume();
        return true;
    }

    private static void setSelection(int from, int next) {
        if (from < next) {
            GUIHandler.setSelectedOffset(from, next);
        } else {
            GUIHandler.setSelectedOffsetBack(next, GUIHandler.getEditorTextArea().getSelectionEnd());
        }
    }

    private static void homeOrEnd(KeyEvent e, boolean home) {
        if (e.isControlDown()) {
            if (e.isShiftDown()) {
                if (home) {
                    GUIHandler.setSelectedOffsetBack(
                            0,
                            GUIHandler.getEditorTextArea().getSelectionEnd());
                } else {
                    GUIHandler.setSelectedOffset(
                            GUIHandler.getCursorLocationOrSelectStart(),
                            GUIHandler.getEditorTextLength());
                }
            } else {
                GUIHandler.getEditorTextArea().setCaretPosition(home ? 0 : GUIHandler.getEditorTextLength());
            }
        } else {
            int line, linePoint;
            try {
                line = GUIHandler.getEditorTextArea().getLineOfOffset(home ? GUIHandler.getCursorLocationOrSelectStart() : GUIHandler.getEditorTextArea().getSelectionEnd());
                if (home)
                    linePoint = GUIHandler.getEditorTextArea().getLineStartOffset(line);
                else {
                    linePoint = GUIHandler.endOfLine(line);
                }
            } catch (BadLocationException ex) {
                throw new RuntimeException(ex);
            }
            if (e.isShiftDown()) {
                if (home) {
                    GUIHandler.setSelectedOffsetBack(linePoint,
                            GUIHandler.getEditorTextArea().getSelectionEnd());
                } else {
                    GUIHandler.setSelectedOffset(GUIHandler.getCursorLocationOrSelectStart(),
                            linePoint);
                }
            } else {
                GUIHandler.getEditorTextArea().setCaretPosition(linePoint);
            }
        }
        e.consume();
    }

    private boolean doBackspace(KeyEvent e, int charCode) {
        if (charCode == KeyEvent.VK_BACK_SPACE) {
            e.consume();
            removeFunction(e, false);
            return true;
        }
        return false;
    }

    private static void correctEdit(String selectedText) {
        if (selectedText.contains("\n")) {
            actionToDo = ACTION.FULL_QT;
        } else {
            actionToDo = ACTION.LINE_QT;
        }
    }

    private boolean doDelete(KeyEvent e, int charCode) {
        if (charCode == KeyEvent.VK_DELETE) {
            e.consume();
            removeFunction(e, true);
            return true;
        }
        return false;
    }

    private void removeFunction(KeyEvent e, boolean isDelete) {
        var selectedText = GUIHandler.getSelectedText();
        if (selectedText != null) {
            if (e.isShiftDown() && isDelete) {
                deleteLines(undoer);
                actionToDo = ACTION.FULL_QT;
            } else {
                GUIHandler.getEditorTextArea().replaceSelection("");
                undoer.removeTextUndo(GUIHandler.getCursorLocationOrSelectStart(), selectedText);
                correctEdit(selectedText);
                GUIHandler.getEditorTextArea().setCaretPosition(GUIHandler.getCursorLocationOrSelectStart());
            }
        } else if (e.isShiftDown() && isDelete) {
            var line = deleteLine();
            if (line.isEmpty()) return;
            undoer.removeTextUndo(GUIHandler.getCursorLocationOrSelectStart(), line);
            actionToDo = ACTION.FULL_QT;
        } else if (!e.isControlDown()) {
            try {
                var start = GUIHandler.getCursorLocationOrSelectStart();
                if (isDelete) {
                    if (GUIHandler.getEditorTextLength() == GUIHandler.getCursorLocationOrSelectStart()) {
                        return;
                    }
                } else {
                    if (0 == start) {
                        return;
                    }
                    start--;
                    GUIHandler.getEditorTextArea().setCaretPosition(start);
                }
                var character = GUIHandler.getTextLength(start, 1);
                correctEdit(character);
                GUIHandler.getEditorTextArea().replaceRange("", start, start + 1);
                undoer.removeTextUndo(start, character);

            } catch (BadLocationException ex) {
                throw new RuntimeException(ex);
            }
        } else {
            int to = GUIHandler.getCursorLocationOrSelectStart();
            int from;
            if (isDelete) {
                from = to;
                to = rightClosestBorder(to);
//                to = Math.max(0, to-1);
            } else {
                from = leftClosestBorder(to + 1);
            }
            GUIHandler.setSelectedOffset(from, to);
            var text = GUIHandler.getSelectedText();
            if (text != null) {
                correctEdit(text);
                undoer.removeTextUndo(from, text);
                GUIHandler.getEditorTextArea().replaceSelection("");
                GUIHandler.getEditorTextArea().setCaretPosition(from);
            }
        }
    }

    private static void removeModifiers(KeyEvent e) {
        //noinspection deprecation
        e.setModifiers(0);
    }

    private static int getNextCtrlMovement(int charCode) {
        int next = -1;
        if (charCode == KeyEvent.VK_LEFT) {
            next = (leftClosestBorder(GUIHandler.getCursorLocationOrSelectStart()));
        } else if (charCode == KeyEvent.VK_RIGHT) {
            next = (rightClosestBorder(GUIHandler.getEditorTextArea().getSelectionEnd()));
        } else if (charCode == KeyEvent.VK_UP) {
            next = (getPreviousEnterIndex());
        } else if (charCode == KeyEvent.VK_DOWN) {
            next = (getNextEnterIndex());
        }
        return next;
    }

    static int getPreviousEnterIndex() {
        var caretPosition = Math.max(0, GUIHandler.getCurrentLine() - 1);
        try {
            return GUIHandler.getEditorTextArea().getLineStartOffset(caretPosition);
        } catch (BadLocationException e) {
            return 0;
        }
    }

    static int getNextEnterIndex() {
        var currentLine = GUIHandler.getCurrentLine() + 1;
        try {
            return GUIHandler.endOfLine(currentLine);
        } catch (BadLocationException e) {
            return GUIHandler.getEditorTextLength();
        }
    }

    public static int leftClosestBorder(int caretPosition) {
        try {
            Matcher matcher = spaceOrEnter.matcher(GUIHandler.getTextLength(0, caretPosition - 1).stripTrailing());
            int lastIndex = -1;
            while (matcher.find()) {
                lastIndex = matcher.start();
            }
            return lastIndex + 1;
        } catch (BadLocationException e) {
            return 0;
        }
    }

    static int rightClosestBorder(int caretPosition) {
        try {
            var thingo = GUIHandler.getTextLength(caretPosition, GUIHandler.getEditorTextLength() - caretPosition);
            var bingo = thingo.stripLeading();
            var calc = thingo.length() - bingo.length();
            Matcher matcher = spaceOrEnter.matcher(bingo.stripLeading());
            int lastIndex = -1;
            if (matcher.find()) {
                if (matcher.group().startsWith(" "))
                    calc += 1;
                lastIndex = matcher.start() + calc;
            }
            if (lastIndex == -1) {
                return GUIHandler.getEditorTextLength();
            }
            return caretPosition + lastIndex;
        } catch (BadLocationException e) {
            return GUIHandler.getEditorTextLength();
        }
    }

    static boolean ignoreKeys(int charTyped) {
        return charTyped == KeyEvent.VK_SHIFT || charTyped == KeyEvent.VK_CONTROL ||
                charTyped == KeyEvent.VK_ALT || charTyped == KeyEvent.VK_META ||
                charTyped == KeyEvent.VK_CAPS_LOCK || charTyped == KeyEvent.VK_ALT_GRAPH;
    }

    static String deleteLine() {
        int lineStart, lineEnd;
        try {
            int line = GUIHandler.getCurrentLine();
            lineStart = GUIHandler.getEditorTextArea().getLineStartOffset(line);
            lineEnd = GUIHandler.getEditorTextArea().getLineEndOffset(line);
        } catch (BadLocationException e) {
            throw new RuntimeException(e);
        }
        GUIHandler.setSelectedOffset(lineStart, lineEnd);
        var selected = GUIHandler.getSelectedText();
        if (selected == null) return "";
        if (!selected.endsWith("\n") && lineStart > 0) {
            GUIHandler.setSelectedOffset(--lineStart, lineEnd);
            selected = GUIHandler.getSelectedText();
        }

        GUIHandler.getEditorTextArea().replaceRange("", GUIHandler.getCursorLocationOrSelectStart(), GUIHandler.getSelectionEnd());
        GUIHandler.getEditorTextArea().setCaretPosition(lineStart);
        return selected;
    }

    static void deleteLines(Undoer undoer) {
        int lineOffsetStart, lineOffsetEnd;
        try {
            var carrotStart = GUIHandler.getCursorLocationOrSelectStart();
            var carrotEnd = GUIHandler.getEditorTextArea().getSelectionEnd();
            var selected = GUIHandler.getSelectedText();
            GUIHandler.getEditorTextArea().setCaretPosition(carrotStart);
            int lineStartX = GUIHandler.getCurrentLine();
            GUIHandler.getEditorTextArea().setCaretPosition(carrotEnd);
            int lineEndX = GUIHandler.getCurrentLine();
            lineOffsetStart = GUIHandler.getEditorTextArea().getLineStartOffset(lineStartX);
            lineOffsetEnd = GUIHandler.getEditorTextArea().getLineEndOffset(lineEndX);

            if (lineOffsetStart != 0 && GUIHandler.isLastLine(lineOffsetEnd) ) {
                lineOffsetStart--;
            }

            GUIHandler.setSelectedOffset(lineOffsetStart, lineOffsetEnd);
            selected = GUIHandler.getSelectedText();
            undoer.removeTextUndo(lineOffsetStart, selected);
            GUIHandler.getEditorTextArea().replaceSelection("");
            GUIHandler.getEditorTextArea().setCaretPosition(lineOffsetStart);
        } catch (BadLocationException e) {
            throw new RuntimeException(e);
        }
    }

    void removeTab(boolean shiftDown, boolean ableToUndo) {
        try {
            boolean anyTabs = !shiftDown;
            var lineNumQuickEnd = GUIHandler.getEditorTextArea().getLineOfOffset(GUIHandler.getEditorTextArea().getSelectionEnd());
            var lineNumQuickStart = GUIHandler.getEditorTextArea().getLineOfOffset(GUIHandler.getEditorTextArea().getSelectionStart());
            var oldStart = GUIHandler.getCursorLocationOrSelectStart();
            var oldEnd = GUIHandler.getEditorTextArea().getSelectionEnd();
            var calc = GUIHandler.getEditorTextArea().getLineStartOffset(lineNumQuickStart);
            boolean startAtLine = GUIHandler.getTextOffset(calc, Math.max(oldEnd - 1, calc)).replace("\t", "").isEmpty();

            ArrayList<String> skips = new ArrayList<>();
            for (int i = lineNumQuickStart; i <= lineNumQuickEnd; i++) {
                int index = GUIHandler.getEditorTextArea().getLineStartOffset(i);
                if (shiftDown) {
                    if (GUIHandler.getTextLength(index, 1).equals("\t")) {
                        GUIHandler.setEditorText(GUIHandler.getTextLength(0, index) +
                                GUIHandler.getTextLength(index + 1, GUIHandler.getEditorTextLength() - index - 1));
                        anyTabs = true;
                    } else {
                        skips.add("" + i);
                    }
                } else {
                    GUIHandler.getEditorTextArea().insert("\t", index);
                }
            }
            if (!anyTabs) return;
            if (ableToUndo) {
                undoer.addTabLines(lineNumQuickStart, lineNumQuickEnd, !shiftDown, skips.toArray(new String[0]), oldStart, oldEnd, startAtLine);
                int mount = lineNumQuickEnd - lineNumQuickStart + 1 - skips.size();
                if (!shiftDown) {
                    if (startAtLine)
                        oldStart--;
                    oldEnd += mount;
                } else {
                    oldStart -= mount;
                    if (lineNumQuickEnd != lineNumQuickStart)
                        oldEnd += mount;
                    else
                        oldEnd -= mount;
                }
                GUIHandler.setSelectedOffset(Math.max(0, oldStart), Math.min(GUIHandler.getEditorText().length(), oldEnd));
            }
            if (lineNumQuickEnd == lineNumQuickStart) {
                actionToDo = ACTION.LINE_QT;
            } else {
                actionToDo = ACTION.FULL_QT;
            }
        } catch (BadLocationException ignored) {

        }
    }
}
