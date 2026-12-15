package qtnotes.spellcheck;

import java.util.ArrayList;

public class DataCollect {
    public ArrayList<byte[]> data;
    public final byte[] previous; 
    public final byte[] current;

    public DataCollect(byte wordlength) {
        this.previous = new byte[wordlength + 1];
        this.current = new byte[wordlength + 1];
    }
}
