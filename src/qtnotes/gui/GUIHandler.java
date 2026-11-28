package qtnotes.gui;/*
 * Copyright (c) 2021 Mohit Saini, Under MIT License. Use is subject to license terms.
 *
 */

import qtnotes.actions.*;
import qtnotes.gui.helper.OptionPane;
import qtnotes.gui.helper.QTMouse;
import qtnotes.gui.helper.StatusBar;
import qtnotes.gui.helper.StrangeKeyAdapter;
import qtnotes.init.InitialValues;
import qtnotes.quicktype.AddedWord;
import qtnotes.quicktype.Quicktype;
import qtnotes.spellcheck.Compression;
import qtnotes.spellcheck.Spellcheck;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.List;
import java.util.Timer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.*;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;

/**
 * qtnotes.gui.GUIHandler class handle the main gui functioning of the MSNotepad, this is the point of
 * distribution of work to other classes.
 */
public class GUIHandler {
    public static final StrangeKeyAdapter keyAdapter = new StrangeKeyAdapter();
    private static JFrame frame;
    private static JScrollPane editorScrollPane, editorScrollPaneOutArea;
    private static JPanel mainPanel;
    private static JTextArea editorTextArea;

    private static JTextPane qtOutArea;
    private static final Timer autoSave = new Timer();
    private static StatusBar statusBar;
    private static final AtomicBoolean isSaved = new AtomicBoolean(true);
    private static final AtomicBoolean isLoadingFile = new AtomicBoolean(false);
    private static final Quicktype quicktype = new Quicktype();

    private static JMenuItem saveAsFile;
    private static JMenuItem fixSpelling;

    private static Style _defaultStyle;
    private static Style _incorrectStyle;
    private static Style _selectedStyle;
    private static Style _selectedIncorrectStyle;
    public static List<String> ignoredUnknownWords;
    public static Map<String, String> autoCorrect;
    private static final Pattern onlyLettersPattern = Pattern.compile("[^A-z]");
    private static final Pattern splitterPattern = Pattern.compile("[\n\t \"'.,?!]");
    private static List<WordXY> incorrectItems = new ArrayList<>();
    private static final WordXY emptyPoint = new WordXY(-1, -1);

    public static byte saveCount = 0;

    /**
     * handle method is help to setup the major components and getting the frame ready to
     * make it visible on the user screen.
     */
    public void handle() {
        frame = new JFrame() {
            @Override
            public void setTitle(String fileName) {
                fileName = fileName + " - ";
                String unSavedMark = isSaved.get() ? "" : "*";
                super.setTitle(unSavedMark + fileName + "MyNotepad");
            }
        };
        InitialValues.readFromFile();
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                //store where you have location
                InitialValues.setFrameHeight(GUIHandler.getFrame().getHeight());
                InitialValues.setFrameWidth(GUIHandler.getFrame().getWidth());
                InitialValues.setFrameX(GUIHandler.getFrame().getX());
                InitialValues.setFrameY(GUIHandler.getFrame().getY());
                //file not saved
                if (GUIHandler.getNotSaved()) {

                    if (InitialValues.getFilePath() != null) {
                        FileMenuActions.saveFile();
                    } else {
                        int value = OptionPane.showOptionPane();
                        if (value == 1) {
                            GUIHandler.getSaveAsMenuItem().doClick();
                        }
                        if (value == 0) {
                            return;
                        }
                    }
                }
                InitialValues.writeToFile();
            }
        });
        frame.setSize(InitialValues.getFrameWidth(), InitialValues.getFrameHeight());

        frame.setLocation(InitialValues.getFrameX(), InitialValues.getFrameY());

        frame.setTitle(InitialValues.getFileName());
        mainPanel = (JPanel) frame.getContentPane();

        initialiseMenu();
        initialiseScrollPane();

        statusBar = new StatusBar();
        mainPanel.setLayout(new BorderLayout());
        var splitPanel =
                new JSplitPane(JSplitPane.VERTICAL_SPLIT, editorScrollPane, editorScrollPaneOutArea);
        splitPanel.setResizeWeight(.5);
        mainPanel.add(splitPanel, BorderLayout.CENTER);
        mainPanel.add(statusBar, BorderLayout.SOUTH);

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);

        TimerTask task = new TimerTask() {
            @Override
            public void run() {
                saveCount--;
                if (saveCount > 0)//this should probably be an option?
                    return;
                if (saveCount < -2) {
                    saveCount = -5;
                    return;
                }
                if (InitialValues.getFilePath() != null && getNotSaved()) {
                    FileMenuActions.saveFile();
                }
            }
        };
        //try to save every two seconds
        autoSave.scheduleAtFixedRate(task, 0, 5000);
    }

    /**
     * initialiseScrollPane method is help to setup the text editor of the MSNotepad.
     */
    private void initialiseScrollPane() {
        StyleContext styleContext = new StyleContext();
        _defaultStyle = styleContext.getStyle(StyleContext.DEFAULT_STYLE);
        _selectedStyle = styleContext.addStyle("ConstantWidth", null);
        StyleConstants.setForeground(_selectedStyle, Color.lightGray);
        StyleConstants.setBold(_selectedStyle, true);
        _incorrectStyle = styleContext.addStyle("ConstantWidth", _selectedStyle);
        StyleConstants.setForeground(_incorrectStyle, new Color(0xf00000));
        _selectedIncorrectStyle = styleContext.addStyle("ConstantWidth", _selectedStyle);
        StyleConstants.setForeground(_selectedIncorrectStyle, new Color(0xF35029));

        editorTextArea = initTextArea();
        qtOutArea = initTextPane();
        qtOutArea.addMouseListener(new QTMouse());
        editorTextArea.addKeyListener(keyAdapter);
        editorScrollPane = new JScrollPane(editorTextArea);
        editorScrollPaneOutArea = new JScrollPane(qtOutArea);
        editorScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
        editorScrollPaneOutArea.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
        editorScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        editorScrollPaneOutArea.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);

        editorScrollPane.setBorder(new LineBorder(Color.WHITE, 0));
        editorScrollPaneOutArea.setBorder(new LineBorder(Color.WHITE, 0));

        if (InitialValues.getFilePath() != null) {
            loadFileToEditor();
        }
    }

    private JTextPane initTextPane() {
        var textArea = createTextArea();
        textArea.setEditable(false);
        setUpTextArea(textArea);

        return textArea;
    }

    private static void setUpTextArea(JTextComponent textArea) {
        textArea.setBackground(Color.darkGray);
        textArea.setForeground(Color.lightGray);
        textArea.addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent focusEvent) {

            }

            @Override
            public void focusLost(FocusEvent focusEvent) {
                saveCount = -5;
                if (InitialValues.getFilePath() != null && getNotSaved()) {
                    FileMenuActions.saveFile();
                }
            }
        });

        Border outside = new MatteBorder(1, 0, 0, 0, mainPanel.getBackground());
        Border inside = new MatteBorder(0, 4, 0, 0, textArea.getBackground());
        textArea.setBorder(new CompoundBorder(outside, inside));

        Font font = InitialValues.getEditorFont();
        textArea.setFont(font);
    }

    private static JTextPane createTextArea() {
        return new JTextPane() {
            @Override
            public void setFont(Font font) {
                super.setFont(setFontOptions(font));
            }
        };
    }
    
    public static Font setFontOptions(Font font) {
        String family = font.getFamily();
        int style = font.getStyle();
        int size = font.getSize();

        int originalPix = InitialValues.getEditorFont().getSize() + 5;
        int zoomPix = (InitialValues.getZoom() * originalPix) / 100 - originalPix;

        return new Font(family, style, size + zoomPix + 5);
    }

    private JTextArea initTextArea() {
        var textArea = new JTextArea() {
            @Override
            public void setFont(Font font) {
                super.setFont(setFontOptions(font));
            }
        };

        setUpTextArea(textArea);
        textArea.setLineWrap(InitialValues.getWrapTheLine());
        textArea.setTabSize(4);

        textArea.getDocument().addDocumentListener(new DocumentListener() {

            @Override
            public void removeUpdate(DocumentEvent e) {
                if (!isLoadingFile.get()) {
                    setIsSaved(false);
                }
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                if (!isLoadingFile.get()) {
                    setIsSaved(false);
                }
            }

            @Override
            public void changedUpdate(DocumentEvent arg0) {
            }
        });
        return textArea;
    }

    public static void recheckSpelling() {
        GUIHandler.spellCheck(true);
        GUIHandler.postQTClean();
    }
    
    public static void autoCorrectRemove(String remove) {
        autoCorrect.remove(remove);
    }

    public static void postQTClean() {
        try {
            var word = getCurrentWord(editorTextArea.getCaretPosition());

            spellCheck(false);
            clearBold(qtOutArea);

            spellPaint(qtOutArea);
            boldCursorText(word);
            setQTHint();
        } catch (BadLocationException ignored) {

        }
    }

    public static void fullTextQT() {
        try {
            qtOutArea.setText("");
            replaceOutSelection(0, 0, 0, editorTextArea.getText().length());

            recheckSpelling();
        } catch (BadLocationException ignored) {

        }
    }

    public static void fullLineQT() {
        try {
            int line = getCurrentLine();
            var offsetOut = getOutCurrentLine(line);
            var allTextAfterOffset = qtOutArea.getText(offsetOut, qtOutArea.getText().length() - offsetOut + 1);
            var editorStartOffset = editorTextArea.getLineStartOffset(line);
            boolean lastLine = !getTextLength(editorStartOffset, editorTextArea.getText().length() - editorStartOffset).contains("\n");
            var lineEndOut = allTextAfterOffset.indexOf("\n");
            if (lineEndOut == -1) {
                lineEndOut = allTextAfterOffset.length() + offsetOut;
            }
            int lineEditorStart = editorTextArea.getLineStartOffset(line);
            int lineEditorEnd = editorTextArea.getLineEndOffset(line) - 1;
            replaceOutSelection(offsetOut,
                    offsetOut + lineEndOut,
                    lineEditorStart,
                    lineEditorEnd - lineEditorStart +(lastLine ? 1 : 0));
            postQTClean();
        } catch (Exception ignored) {
        }
    }

    private static void replaceOutSelection(int offsetOut, int lineEndOut, int offsetEditor, int lengthEditor) throws BadLocationException {
        qtOutArea.select(offsetOut, lineEndOut);
        qtOutArea.setEditable(true);
        qtOutArea.replaceSelection(isWhatWords(editorTextArea.getText(offsetEditor, lengthEditor)));
        qtOutArea.setEditable(false);
    }

    /// get current selected word in the editorQuickOutArea
    private static WordXY getCurrentWord(int positionEditor) throws BadLocationException {
        String outText = qtOutArea.getText();
        if (!outText.contains(" "))
            return emptyPoint;

        //get all cursor data from editorTextArea
        int line = editorTextArea.getLineOfOffset(positionEditor);
        int lineEditorStart = editorTextArea.getLineStartOffset(line);
        int lineEditorEnd = editorTextArea.getLineEndOffset(line);

        int outCurrentLine = getOutCurrentLine(line);

        String lineOfTextEditor = getTextOffset(lineEditorStart, lineEditorEnd);

        String lineBeforeWordEditor = lineOfTextEditor.substring(0, positionEditor - lineEditorStart);
        int wordStartEditor = lineBeforeWordEditor.lastIndexOf(' ') + 1;

        String lineQuicktypedBeforeWord = wordStartEditor == 0 ? "" : isWhatWords(lineBeforeWordEditor.substring(0, wordStartEditor));

        wordStartEditor += lineEditorStart;

        var matcher = StrangeKeyAdapter.spaceOrEnter.matcher(editorTextArea.getText(wordStartEditor, lineEditorEnd - wordStartEditor));
        int endingSpace;
        if (!matcher.find())
            endingSpace = outText.length() - (lineQuicktypedBeforeWord.length() + outCurrentLine);
        else {
            var text = editorTextArea.getText(wordStartEditor, matcher.end() - 1);
            if (!text.isEmpty())
                endingSpace = isWhatWords(editorTextArea.getText(wordStartEditor, matcher.end() - 1)).length();
            else
                endingSpace = 0;
        }
        return new WordXY(lineQuicktypedBeforeWord.length() + outCurrentLine, endingSpace);
    }

    private static int getOutCurrentLine(int line) {
        int outCurrentLine = 0;
        for (int i = 0; i < line; i++) {
            outCurrentLine = qtOutArea.getText().indexOf("\n", outCurrentLine) + 1;
        }
        return outCurrentLine;
    }

    private static void boldCursorText(WordXY currentPoint) {
        try {
            int start = editorTextArea.getSelectionStart();
            int end = editorTextArea.getSelectionEnd();

            if (start != end) {
                if (editorTextArea.getText(Math.max(0,start), 1).equals(" "))
                    start++;
                if (editorTextArea.getText(Math.min(0,end -1), 1).equals(" "))
                    end--;
                if (start == end) return;
                start = getCurrentWord(Math.max(0,start)).x;
                var newWord = getCurrentWord(end - 1);
                end = newWord.x + newWord.y - start;
                makeBold(qtOutArea, start, end);
                return;
            }

            makeBold(qtOutArea, currentPoint.x, currentPoint.y);

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void clearBold(JTextPane outPut) {
        outPut.getStyledDocument().setCharacterAttributes(0, outPut.getText().length(), _defaultStyle, true);
    }

    private static void makeBold(JTextPane outPut, int startingSpace, int endingSpace) {
        var wordIncorrect = false;

        for (var loopWord : incorrectItems) {
            if (startingSpace == loopWord.x && endingSpace == loopWord.y) {
                wordIncorrect = true;
                break;
            }
        }
        if (wordIncorrect){
            outPut.getStyledDocument().setCharacterAttributes(startingSpace, endingSpace, _selectedIncorrectStyle, true);
        } else {
            outPut.getStyledDocument().setCharacterAttributes(startingSpace, endingSpace, _selectedStyle, true);
        }
    }

    private static void spellCheck(boolean checkAnyway) {
        try {
            var editorLength = editorTextArea.getText().length();
            if (editorLength == 0 || (!checkAnyway && editorTextArea.getCaretPosition() == editorLength && !splitterPattern.matcher(editorTextArea.getText(editorLength - 1, 1)).find())) {
                return;
            }
            int currentLine;
            if (checkAnyway) currentLine =0;
            else currentLine = getCurrentLine();
            int outCurrentLineOffSet = getOutCurrentLine(currentLine);
            var allTextAfterOffset = new StringBuilder(qtOutArea.getText(outCurrentLineOffSet, qtOutArea.getText().length() - outCurrentLineOffSet));
            var suggestible = new ArrayList<String>(8);
            var startOffset = editorTextArea.getLineStartOffset(currentLine);
            var editorTextStream = List.of(editorTextArea.getText(editorTextArea.getLineStartOffset(currentLine), editorTextArea.getText().length() - startOffset).split(onlyLettersPattern.pattern()));

            String replaceNumbers = Long.MAX_VALUE + Long.toString(Long.MAX_VALUE);
            replaceNumbers = replaceNumbers.substring(0, 30);
            for (var word : allTextAfterOffset.toString().split("[ \t\n\"'.,?!]")) {
                //skip those too long or short
                if (word.length() < 4 || word.length() >= 30) continue;
                //only letters
                if (!onlyLettersPattern.matcher(word).find()
                        //do the spell check
                        && Spellcheck.isIncorrectlySpelled(word.toLowerCase())
                        //is the word in the editor the same as in the QT
                        && editorTextStream.contains(word)
                        //ignore ignored words
                        && !ignoredUnknownWords.contains(word)) {
                    suggestible.add(word);
                } else {
                    var index = allTextAfterOffset.indexOf(word);
                    //remove all things like prod, which is part of productive so that when
                    allTextAfterOffset.replace(index, word.length() + index, replaceNumbers.substring(0, word.length()));
                }
            }
            incorrectItems.sort(WordXY::compareTo);
            incorrectItems = incorrectItems.stream().filter((wordXY -> wordXY.x < outCurrentLineOffSet)).collect(Collectors.toCollection(ArrayList::new));

            for (var badWord : suggestible) {
                var index = allTextAfterOffset.indexOf(badWord);
                if (index == -1) return;
                allTextAfterOffset.replace(index, badWord.length() + index, replaceNumbers.substring(0, badWord.length()));
                incorrectItems.add(new WordXY(outCurrentLineOffSet + index, badWord.length()));
            }

        } catch (BadLocationException e) {
            throw new RuntimeException(e);
        }
    }

    static final Pattern pattern = Pattern.compile("[^a-z]");
    
    public static void PasteAutoCorrect() {
        var newWord = keyAdapter.undoer.undoAnAction().text.toString().toLowerCase(Locale.ROOT);
        var oldWord = keyAdapter.undoer.undoAnAction().text.toString().toLowerCase(Locale.ROOT);
        keyAdapter.undoer.redoAnAction();
        keyAdapter.undoer.redoAnAction();
        if (pattern.matcher(oldWord).find())
            return;
        if (Spellcheck.weirdCompare(newWord, oldWord, newWord) > 1000){
            return;
        }
        boolean wasIncorrect = false;
        for (var location : incorrectItems){
            try {
                if (editorTextArea.getText(location.x, location.y).equals(oldWord))
                    wasIncorrect = true;
            } catch (BadLocationException e) {
                throw new RuntimeException(e);
            }
        }
        if (!wasIncorrect) return;
        
        autoCorrect.put(oldWord, newWord);
    }
    
    public static void autoCorrectCheck() throws BadLocationException {
        int pos = StrangeKeyAdapter.leftClosestBorder(getCursorLocationOrSelectStart());
        var word = editorTextArea.getText(pos, getCursorLocationOrSelectStart() - pos);
        var found = autoCorrect.get(word.toLowerCase(Locale.ROOT));
        if (found == null) return;
        keyAdapter.undoer.removeTextUndo(pos, word);
        if (Character.isUpperCase(word.charAt(0))){
            found = Character.toUpperCase(found.charAt(0)) + found.substring(1);
        }
        keyAdapter.undoer.addingTextUndo(pos, found);
        editorTextArea.replaceRange(found, pos, getCursorLocationOrSelectStart());
    }

    public static PossibleWord getNextMistake() {
        if (incorrectItems.isEmpty()) return null;
        try {
            var location = getCurrentWord(editorTextArea.getCaretPosition());
            for (var loopWord : incorrectItems) {
                if (location.x == loopWord.x && location.y == loopWord.y) {
                    var word = qtOutArea.getText(loopWord.x, loopWord.y);
                    return new PossibleWord(qtOutArea.getText(loopWord.x, loopWord.y), false, findSpotOnEditor(word, location.x));
                }
            }
            var wordL = incorrectItems.get(0);
            var word = qtOutArea.getText(wordL.x, wordL.y);
            return new PossibleWord(qtOutArea.getText(wordL.x, wordL.y), true, findSpotOnEditor(word, wordL.x));
        } catch (BadLocationException e) {
            throw new RuntimeException(e);
        }
    }

    private static WordXY findSpotOnEditor(String word, int x) {
        var text = editorTextArea.getText();
        var index = text.indexOf(word);
        var finalIndex = text.lastIndexOf(word);
        if (index == finalIndex){
            return new WordXY(index, word.length());
        }
        int counter = 0;
        var textOut = qtOutArea.getText();
        var indexOut = textOut.indexOf(word);
        while (indexOut != x){
            indexOut = textOut.indexOf(word, indexOut + 1);
            counter++;
        }
        for (int i = 0; i < counter; i++) {
            index = text.indexOf(word, index + 1);
        }
        return new WordXY(index, word.length());
    }

    public static void replaceMistake(String replace, WordXY wordXY) {
        incorrectItems.remove(wordXY);
        setSelectedWord(wordXY);

        autoCorrect.put(editorTextArea.getSelectedText().toLowerCase(), replace.toLowerCase(Locale.ROOT));
        InitialValues.setAutoCorrectList(autoCorrect);
        keyAdapter.undoer.removeTextUndo(editorTextArea.getSelectionStart(), editorTextArea.getSelectedText());
        if (Character.isUpperCase(getSelectedText().charAt(0))){
            replace = Character.toUpperCase(replace.charAt(0)) + replace.substring(1);
        }
        keyAdapter.undoer.addingTextUndo(editorTextArea.getSelectionStart(), replace);
        editorTextArea.replaceSelection(replace);
        fullTextQT();
    }

    public static void doAnotherSpellcheck(){
        fixSpelling.doClick();
    }
    
    public static void ignoreQT() throws BadLocationException {
        var selectedText = getSelectedText();
        if (selectedText != null && !selectedText.isEmpty())
        {
            keyAdapter.undoer.removeTextUndo(getCursorLocationOrSelectStart(), selectedText);
            keyAdapter.undoer.addingTextUndo(getCursorLocationOrSelectStart(), "\\<" + selectedText + "\\<");
            editorTextArea.replaceSelection("\\<" + selectedText + "\\<");
            return;
        }
        var lineNr = getCurrentLine();
        var start = editorTextArea.getLineStartOffset(lineNr);
        var end = editorTextArea.getLineEndOffset(lineNr);
        String line = editorTextArea.getText(start, end - start);

        if (line.isEmpty()){
            editorTextArea.insert("\\<\\<",getCursorLocationOrSelectStart());
            keyAdapter.undoer.addingTextUndo(start, "\\<\\<");
            editorTextArea.setCaretPosition(editorTextArea.getCaretPosition() -2);
        } else {
            keyAdapter.undoer.removeTextUndo(getCursorLocationOrSelectStart(), line);
            keyAdapter.undoer.addingTextUndo(getCursorLocationOrSelectStart(), "\\<" + line + "\\<");
            editorTextArea.replaceRange("\\<" + line + "\\<", start, end);
        }
    }

    public static void ignoreWord() {
        try {
            var word = incorrectItems.remove(0);
            var text = getTextWord(word);
            ignoredUnknownWords.add(text);
            recheckSpelling();
        } catch (BadLocationException e) {
            throw new RuntimeException(e);
        }
    }

    public static void addToDictionary() {
        try {
            var word = incorrectItems.remove(0);
            var text = getTextWord(word);
            Compression.add(text.toLowerCase(Locale.ROOT));
            recheckSpelling();
        } catch (BadLocationException e) {
            throw new RuntimeException(e);
        }
    }

    private static void spellPaint(JTextPane outPut) {
        for (var p : incorrectItems) {
            outPut.getStyledDocument().setCharacterAttributes(p.x, p.y, _incorrectStyle, true);
        }
    }

    private static String isWhatWords(String text) {
        return AddedWord.createText(text, quicktype.data, InitialValues.getReplaceQuote(), InitialValues.getException());
    }

    public static void setLocationOfCursor() throws BadLocationException {
        int qtOutPos = GUIHandler.getQtOutAreaNewPosition();
        var text = qtOutArea.getText();
        var lineStart = text.substring(0, qtOutPos).split("\n").length - 1;
        int counter = editorTextArea.getLineStartOffset(lineStart);
        WordXY word;
        do {
            word = getCurrentWord(counter);
            counter++;
        } while (!(word.x <= qtOutPos && word.y + word.x > qtOutPos));
        editorTextArea.setCaretPosition(counter-1);
        editorTextArea.grabFocus();
        postQTClean();
    }

    private static void setQTHint() throws BadLocationException {
        if (statusBar == null || !statusBar.isVisible()) return;

        int line = getCurrentLine();
        var offsetOut = editorTextArea.getLineStartOffset(line);
        var allTextAfterOffset = editorTextArea.getText(offsetOut, editorTextArea.getText().length() - offsetOut + 1);
        var lineEndOut = allTextAfterOffset.indexOf("\n");
        if (lineEndOut == -1) {
            lineEndOut = allTextAfterOffset.length() + offsetOut;
        }
        var oldWords = Arrays.stream(allTextAfterOffset.substring(0,lineEndOut).split(splitterPattern.pattern())).toList();

        for (var word : oldWords) {
            if (word.length() < 4) continue;
            var wrong = AddedWord.exists(word, quicktype.data);
            if (wrong != null){
                var whatAmI = wrong.whatAmI(word);
                if (whatAmI.length() != word.length()) {
                    statusBar.setHintText(wrong.whatAmI(word) + " → " + word);
                    return;
                }
            }
        }
        statusBar.setHintText("");
    }

    public static void doQTHintFix() {
        if (statusBar == null || !statusBar.isVisible() || statusBar.getHintText().isBlank()) return;

        var oldSpot = editorTextArea.getCaretPosition();
        int line = getCurrentLine();
        int offsetOut;
        String allTextAfterOffset;
        try {
            offsetOut = editorTextArea.getLineStartOffset(line);
            allTextAfterOffset = editorTextArea.getText(offsetOut, editorTextArea.getText().length() - offsetOut + 1);
        } catch (BadLocationException e) {
            return;
        }

        var hintText = statusBar.getHintText().split(" ");
        var pat = Pattern.compile("[\n\t \"'.,?!]" + hintText[3]).matcher(allTextAfterOffset);
        pat.find();
        editorTextArea.select(pat.start() + 1 + offsetOut, offsetOut + pat.end());

        keyAdapter.undoer.removeTextUndo(editorTextArea.getSelectionStart(), editorTextArea.getSelectedText());

        keyAdapter.undoer.addingTextUndo(editorTextArea.getSelectionStart(), hintText[1]);

        editorTextArea.replaceSelection(hintText[1]);

        oldSpot -= hintText[3].length() - hintText[1].length();
        editorTextArea.setCaretPosition(oldSpot);

        postQTClean();
    }

    /**
     * loadFileToEditor method is help to load/reload the file,
     * whose name is saved in qtnotes.init.InitialValues class.
     */
    private void loadFileToEditor() {
        setIsLoadingFile(true);
        String path = InitialValues.getFilePath();
        File file = new File(path);
        StringBuilder fileText = new StringBuilder();

        ignoredUnknownWords = new ArrayList<>(List.of(InitialValues.getIgnoreList()));
        autoCorrect = InitialValues.getAutoCorrectList();
        try {
            Scanner fileReader = new Scanner(file);
            while (fileReader.hasNextLine()) {
                fileText.append(fileReader.nextLine()).append("\n");
            }
            fileReader.close();
            setIsSaved(true);
        } catch (IOException ex) {
            InitialValues.setFileName(InitialValues.NEW_FILE);
            InitialValues.setFilePath(null);
            InitialValues.writeToFile();
        }
        if (fileText.length() - 1 > -1)
            editorTextArea.setText(fileText.substring(0, fileText.length() - 1));
        try {
            var numb = InitialValues.getCaretPosition();
            editorTextArea.setCaretPosition(numb);
            editorTextArea.scrollRectToVisible(new Rectangle(0, editorTextArea.getLineStartOffset(editorTextArea.getLineOfOffset(numb)), 1, 1));
        } catch (Exception e) {
            editorTextArea.setCaretPosition(0);
            InitialValues.setCaretPosition(0);
        }
        setIsLoadingFile(false);
        fullTextQT();
    }

    private JMenu makeMenu(String s) {
        var newMenu = new JMenu(s);
        newMenu.setForeground(Color.green);
        return newMenu;
    }

    private JMenuItem makeMenuItem(Action a) {
        var newMenu = new JMenuItem(a);
        newMenu.setForeground(Color.green);
        return newMenu;
    }

    /// init all values and create menus
    private void initialiseMenu() {
        var menuBar = new JMenuBar();
        menuBar.setBorderPainted(false);

        var fileMenu = makeMenu("File");
        var editMenu = makeMenu("Edit");
        var optionsMenu = makeMenu("Program");
        var viewMenu = makeMenu("View");

        menuBar.add(fileMenu);
        menuBar.add(editMenu);
        menuBar.add(optionsMenu);
        menuBar.add(viewMenu);
        frame.setJMenuBar(menuBar);
        JMenuItem newFile = makeMenuItem(new FileMenuActions.NewFileAction());
        JMenuItem openFile = makeMenuItem(new FileMenuActions.OpenFileAction());
        JMenuItem editQuicktype = makeMenuItem(new EditMenuActions.OpenQuickTypeEditAction());
        saveAsFile = makeMenuItem(new FileMenuActions.SaveAsFileAction());
        JMenuItem exportQuicktype = makeMenuItem(new FileMenuActions.exportQuickTypeAction());
        JMenuItem copyQuicktype = makeMenuItem(new FileMenuActions.copyQuickTypeAction());
        JMenuItem exitFile = makeMenuItem(new FileMenuActions.ExitFileAction());
        fixSpelling = makeMenuItem(new EditMenuActions.SuggestAction());
        JMenuItem clearHint = makeMenuItem(new EditMenuActions.ClearHint());
        JMenuItem removeSpelling = makeMenuItem(new EditMenuActions.RemoveSuggestion());
        fileMenu.add(newFile);
        fileMenu.addSeparator();
        fileMenu.add(openFile);
        fileMenu.add(saveAsFile);
        fileMenu.add(openFile);
        fileMenu.add(copyQuicktype);
        fileMenu.add(exportQuicktype);
        fileMenu.addSeparator();
        fileMenu.add(exitFile);

        editMenu.add(editQuicktype);
        editMenu.add(editQuicktype);
        editMenu.add(fixSpelling);
        editMenu.add(clearHint);
        editMenu.add(removeSpelling);

        JCheckBoxMenuItem replaceQuotes = makeCheckBoxMenuItem(new ProgramMenuActions.shouldReplaceQuotes());
        replaceQuotes.setState(InitialValues.getReplaceQuote());
        JCheckBoxMenuItem doExceptions = makeCheckBoxMenuItem(new ProgramMenuActions.shouldDoExceptions());
        doExceptions.setState(InitialValues.getException());
        JCheckBoxMenuItem wordWrapFormat = makeCheckBoxMenuItem(new ProgramMenuActions.WordWrapFormatAction());
        wordWrapFormat.setState(InitialValues.getWrapTheLine());
        JMenuItem fontChangeFormat = makeMenuItem(new ProgramMenuActions.FontChangeFormatAction());
        JMenuItem helpPopup = makeMenuItem(new ProgramMenuActions.HelpPopup());
        JMenuItem markIgnoreQT = makeMenuItem(new ProgramMenuActions.MarkIgnoreQT());
        
        optionsMenu.add(markIgnoreQT);
        optionsMenu.add(fontChangeFormat);
        optionsMenu.add(replaceQuotes);
        optionsMenu.add(doExceptions);
        optionsMenu.add(wordWrapFormat);
        optionsMenu.add(helpPopup);

        JMenu zoomView = makeMenu("Zoom");
        JCheckBoxMenuItem statusBarView = makeCheckBoxMenuItem(new ViewMenuActions.StatusBarViewAction());
        statusBarView.setState(InitialValues.getShowStatusBar());
        viewMenu.add(zoomView);
        viewMenu.add(statusBarView);

        JMenuItem zoomIn = makeMenuItem(new ViewMenuActions.ZoomInAction());
        JMenuItem zoomOut = makeMenuItem(new ViewMenuActions.ZoomOutAction());
        JMenuItem defaultZoom = makeMenuItem(new ViewMenuActions.DefaultZoomAction());
        zoomView.add(zoomIn);
        zoomView.add(zoomOut);
        zoomView.add(defaultZoom);
    }

    private JCheckBoxMenuItem makeCheckBoxMenuItem(Action a) {
        var newMenu = new JCheckBoxMenuItem(a);
        newMenu.setForeground(Color.green);
        return newMenu;
    }

    public static JFrame getFrame() {
        return frame;
    }

    public static JTextArea getEditorTextArea() {
        return editorTextArea;
    }

    public static String getEditorText(){
        return editorTextArea.getText();
    }

    public static String getFullQTExport() {
        fullTextQT();
        return qtOutArea.getText();
    }

    public static String getSelectedQTExport() {
        return qtOutArea.getSelectedText();
    }

    public static JPanel getStatusBar() {
        return statusBar;
    }

    public static JMenuItem getSaveAsMenuItem() {
        return saveAsFile;
    }

    public static boolean getNotSaved() {
        return !isSaved.get();
    }

    public static void setIsSaved(boolean value) {
        isSaved.set(value);
        updateFrameTitle();
    }

    public static void setReplaceQuotes() {
        fullTextQT();
    }

    public static void setIsLoadingFile(boolean value) {
        isLoadingFile.set(value);
    }

    public static void setZoomValue(int value) {
        InitialValues.setZoom(value);
        editorTextArea.setFont(InitialValues.getEditorFont());
        qtOutArea.setFont(InitialValues.getEditorFont());
    }

    public static void updateFrameTitle() {
        frame.setTitle(InitialValues.getFileName());
    }

    public static List<AddedWord> getWordList() {
        return quicktype.getWords();
    }

    public static Quicktype getQuicktype() {
        return quicktype;
    }

    public static int getCurrentLine() {
        try {
            return editorTextArea.getLineOfOffset(editorTextArea.getCaretPosition());
        } catch (BadLocationException e) {
            return -1;
        }
    }

    public static int getEditorTextLength() {
        return editorTextArea.getText().length();
    }

    public static int getCursorLocationOrSelectStart() {
        return editorTextArea.getSelectionStart();
    }

    public static String getSelectedText() {
        return editorTextArea.getSelectedText();
    }

    public static void setSelectedOffset(int offsetStart, int offsetEnd){
        editorTextArea.setCaretPosition(offsetStart);
        editorTextArea.moveCaretPosition(offsetEnd);
    }
    public static void setSelectedLength(int offsetStart, int length){
        editorTextArea.setCaretPosition(offsetStart);
        editorTextArea.moveCaretPosition(offsetStart + length);
    }

    public static void setSelectedOffsetBack(int offsetBack, int offsetEnd){
        editorTextArea.setCaretPosition(offsetEnd);
        editorTextArea.moveCaretPosition(offsetBack);
    }

    public static int getSelectionEnd() {
        return getEditorTextArea().getSelectionEnd();
    }

    public static void setSelectedWord(WordXY wordXY){
        editorTextArea.select(wordXY.x, wordXY.x + wordXY.y);
    }

    public static String getTextLength(int offsetStart, int length) throws BadLocationException {
        return editorTextArea.getText(offsetStart, length);
    }

    public static String getTextOffset(int offsetStart, int offsetEnd) throws BadLocationException {
        return editorTextArea.getText(offsetStart, offsetEnd - offsetStart);
    }

    public static String getTextWord(WordXY wordXY) throws BadLocationException {
        return qtOutArea.getText(wordXY.x, wordXY.y);
    }

    public static int getQtOutAreaNewPosition(){
        return qtOutArea.getCaretPosition();
    }

    public static void setEditorText(String text) {
        editorTextArea.setText(text);
    }

    public static int endOfLine(int line) throws BadLocationException {
        var totalLength = GUIHandler.getEditorTextLength();
        line = Math.min(editorTextArea.getLineCount()-1, line);
        var mount = GUIHandler.getEditorTextArea().getLineEndOffset(line);
        if (mount != totalLength)
            return mount-1;
        else {
            return totalLength;
        }
    }

    public static boolean isLastLine(int offset) {
        try {
            return editorTextArea.getLineOfOffset(offset) == editorTextArea.getLineCount() -1;
        } catch (BadLocationException e) {
            throw new RuntimeException(e);
        }
    }


    public static void clearIgnoredWords() {
        ignoredUnknownWords.clear();
    }
}