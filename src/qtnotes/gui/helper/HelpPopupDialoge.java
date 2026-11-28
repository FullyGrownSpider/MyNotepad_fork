package qtnotes.gui.helper;

import javax.swing.*;
import java.awt.*;

public class HelpPopupDialoge extends ADialog {

    public HelpPopupDialoge(JFrame frame) {
        super(frame, "Shortcuts", false);
        this.getContentPane().setLayout(new BorderLayout());
        var daLabel =new JTextArea();
        daLabel.setEditable(false);

        String buf = createLine("ctrl + L", "Run a spellcheck") +
                createLine("ctrl + K", "Auto replace QT-able text with a QT") +
                createLine("alt + V", "Paste with no QT markers") +
                createLine("alt + .", "Surround with no QT markers") +

                "---" +
                createLine("ctrl + F", "Open font dialog") +
                createLine("ctrl + E", "Open QT editing dialog") +
                createLine("ctrl + shift + N", "Create new file") +
                createLine("ctrl + shift + S", "Save QT file as") +
                createLine("ctrl + O", "Open a file") +
                createLine("ctrl + P", "Copy QT output to Clipboard") +
                createLine("ctrl + shift + P", "Export QT output to a file") +
                "---" +
                " using ALT and the arrows will deselect that ";
        
        daLabel.setText(buf);
        
        this.getContentPane().add(BorderLayout.CENTER, daLabel);

//        setUndecorated(true);

        pack();
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        setVisible(true);

    }
    
    String createLine(String keys, String action) {
        return " With " + keys + "\t ➡ \t" + action + " \n";
    }
}
