package qtnotes.actions;/*
 * Copyright (c) 2021 Mohit Saini, Under MIT License. Use is subject to license terms.
 *
 */


import qtnotes.gui.GUIHandler;
import qtnotes.gui.helper.OptionPane;
import qtnotes.init.InitialValues;

import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.FileWriter;
import java.util.Scanner;

import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import javax.swing.JFileChooser;

import static java.awt.event.InputEvent.CTRL_DOWN_MASK;
import static java.awt.event.InputEvent.SHIFT_DOWN_MASK;

public class FileMenuActions {

    public static class NewFileAction extends AbstractAction {
        public NewFileAction() {
            super();
            putValue(AbstractAction.NAME, "New File");
            putValue(MNEMONIC_KEY, KeyEvent.VK_N);
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_N, CTRL_DOWN_MASK + SHIFT_DOWN_MASK));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            if (GUIHandler.getNotSaved()) {
                if (InitialValues.getFilePath() != null) {
                    FileMenuActions.saveFile();
                } else {
                    int value = OptionPane.showOptionPane();
                    if (value == 1) {
                        GUIHandler.getSaveAsMenuItem().doClick();
                    } else if (value == 0) {
                        return;
                    }
                }
            }
            GUIHandler.setIsLoadingFile(true);

            GUIHandler.clearIgnoredWords();
            InitialValues.setFileName(InitialValues.NEW_FILE);
            InitialValues.setFilePath(null);
            GUIHandler.ignoredUnknownWords.clear();
            GUIHandler.setIsSaved(true);
            GUIHandler.setEditorText("");
            GUIHandler.setIsLoadingFile(false);
        }
    }

    public static class OpenFileAction extends AbstractAction {
        public OpenFileAction() {
            super();
            putValue(AbstractAction.NAME, "Open");
            putValue(MNEMONIC_KEY, KeyEvent.VK_O);
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            JFileChooser fileChooser = new JFileChooser();
            int value = fileChooser.showOpenDialog(GUIHandler.getFrame());
            if (value == JFileChooser.APPROVE_OPTION) {
                GUIHandler.setIsLoadingFile(true);
                File file = fileChooser.getSelectedFile();
                String filePath = fileChooser.getSelectedFile().getAbsolutePath();
                String fileName = fileChooser.getSelectedFile().getName();
                InitialValues.setFileName(fileName);
                GUIHandler.ignoredUnknownWords.clear();
                InitialValues.setFilePath(filePath);
                GUIHandler.clearIgnoredWords();

                StringBuilder fileText = new StringBuilder();
                try {
                    Scanner read = new Scanner(file);
                    while (read.hasNextLine()) {
                        fileText.append(read.nextLine()).append("\n");
                    }
                    read.close();
                    GUIHandler.setIsSaved(true);
                } catch (Exception ignored) {
                }
                GUIHandler.setEditorText(fileText.substring(0, fileText.length() - 1));
                GUIHandler.setIsLoadingFile(false);
                GUIHandler.fullTextQT();
            }
        }
    }

    public static class SaveAsFileAction extends AbstractAction {
        public SaveAsFileAction() {
            super();
            putValue(AbstractAction.NAME, "Save As");
            putValue(MNEMONIC_KEY, KeyEvent.VK_A);
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            JFileChooser fileChooser = new JFileChooser();
            int value = fileChooser.showSaveDialog(GUIHandler.getFrame());
            if (value == JFileChooser.APPROVE_OPTION) {
                String filePath = fileChooser.getSelectedFile().getAbsolutePath();
                String fileName = fileChooser.getSelectedFile().getName();
                InitialValues.setFileName(fileName);
                InitialValues.setFilePath(filePath);

                saveFile();
                GUIHandler.updateFrameTitle();
            }
        }
    }

    public static void saveFile() {
        File file = new File(InitialValues.getFilePath());

        try {
            FileWriter writer = new FileWriter(file);
            writer.write(GUIHandler.getEditorText());
            writer.close();
            GUIHandler.setIsSaved(true);
        } catch (Exception ignored) {

        }
        GUIHandler.updateFrameTitle();
    }

    public static class ExitFileAction extends AbstractAction {
        public ExitFileAction() {
            super();
            putValue(AbstractAction.NAME, "Kill");
            putValue(MNEMONIC_KEY, KeyEvent.VK_Q);
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_Q, CTRL_DOWN_MASK));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            System.exit(0);
        }
    }

    public static class exportQuickTypeAction extends AbstractAction {
        public exportQuickTypeAction() {
            super();
            putValue(AbstractAction.NAME, "Export Quicktype");
            putValue(MNEMONIC_KEY, KeyEvent.VK_P);
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_P, SHIFT_DOWN_MASK | CTRL_DOWN_MASK));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            JFileChooser fileChooser = new JFileChooser();
            int value = fileChooser.showSaveDialog(GUIHandler.getFrame());
            if (value == JFileChooser.APPROVE_OPTION) {
                String filePath = fileChooser.getSelectedFile().getAbsolutePath();
                File file = new File(filePath);
                try {
                    FileWriter writer = new FileWriter(file);
                    writer.write(GUIHandler.getFullQTExport());
                    writer.close();
                    GUIHandler.setIsSaved(true);
                } catch (Exception ignored) {

                }
                GUIHandler.updateFrameTitle();
            }
        }
    }

    public static class copyQuickTypeAction extends AbstractAction {
        public copyQuickTypeAction() {
            super();
            putValue(AbstractAction.NAME, "Copy Quicktype");
            putValue(MNEMONIC_KEY, KeyEvent.VK_P);
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_P, CTRL_DOWN_MASK));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            Clipboard cb = Toolkit.getDefaultToolkit().getSystemClipboard();
            var export = new StringSelection(GUIHandler.getFullQTExport());
            cb.setContents(export, export);
            try {
                Thread.sleep(10);
            } catch (Exception ignored) {
            }

        }
    }
}

