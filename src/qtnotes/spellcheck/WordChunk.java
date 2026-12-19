package qtnotes.spellcheck;

import java.util.ArrayList;
import java.util.List;

public class WordChunk {
    public static final byte shiftMount = 96;
    public static final byte charPerChar = 5;
    public static final byte byteInByteArray = 4;
    public static final byte clusterSize = 6;
    public static boolean getBit(byte[] chunk, byte i){
        return (chunk[i/8] & 1<<(i % 8)) != 0;
    }
    
    public static byte getLetter(byte[] chunk, byte letter){
        byte result = 0;
        letter = (byte)(letter*charPerChar);
        for (byte i = 0; i < charPerChar; i++) {
            if (getBit(chunk, (byte)(letter + i))){
                result = (byte)(result | (1<<i));
            }
        }
        return result;
    }
    
    public static byte getLetter(List<byte[]> chunk, byte letter){
        var loc = letter/clusterSize;
        byte letterStart = (byte)((letter%WordChunk.clusterSize)*charPerChar);
        byte result = 0;
        for (byte i = 0; i < charPerChar; i++) {
            if (getBit(chunk.get(loc), (byte) (letterStart+i))){
                result = (byte)(result | (1<<i));
            }
        }
        return result;
    }

    public static byte wordLength (List<byte[]> chunk){
        return (byte) ((chunk.size() - 1) * clusterSize
                        + WordChunk.length(chunk.get(chunk.size() - 1)));
    }
    
    public static boolean needNextCluster(byte[] in) {
        return in[3] < 0;
    }

    public static boolean needPreviousCluster(byte[] in) {
        return getBit(in, (byte) 30);
    }
    
    public static void setBit(byte[] chunk, byte i){
        chunk[i/8] = (byte) (chunk[i/8] | 1<<(i % 8));
    }

    public static byte[] create() {
        return new byte[] {0,0,0,0};
    }

    public static boolean letterCompare(byte[] chunk, byte[] other, byte toCheckChunk, byte toCheckOther){
        toCheckChunk = (byte) (toCheckChunk*charPerChar);
        toCheckOther = (byte) (toCheckOther*charPerChar);
        for (byte i = 0; i < charPerChar; i++) {
            if (getBit(chunk, (byte) (toCheckChunk + i)) != getBit(other, (byte) (toCheckOther + i))) return false;
        }
        return true;
    }

    public static boolean letterCompare(List<byte[]> chunk, List<byte[]> other, byte toCheckChunk, byte toCheckOther){
        var toCheckChunkO = (byte)((toCheckChunk%WordChunk.clusterSize)*charPerChar);
        var toCheckOtherO = (byte)((toCheckOther%WordChunk.clusterSize)*charPerChar);
        var toCheckChunkW = toCheckChunk/clusterSize;
        var toCheckOtherW = toCheckOther/clusterSize;
        for (byte i = 0; i < charPerChar; i++) {
            if (getBit(chunk.get(toCheckChunkW), (byte) (toCheckChunkO + i)) !=
                    getBit(other.get(toCheckOtherW), (byte) (toCheckOtherO + i))) return false;
        }
        return true;
    }

    private static byte length(byte[] chunk){
        byte l = 1;
        while (getLetter(chunk, l) > 0){
            if (l == 5) return clusterSize;//4 == cs-1
            l++;
        }
        return l;
    }
    
    public static void blank(byte[] chunk, byte letter){
        letter = (byte)(letter*charPerChar);
        for (byte i = 0; i < charPerChar; i++) {
            chunk[(letter+i)/8] = (byte) (chunk[(letter+i)/8] & ~1<<((letter+i) % 8));
        }
    }
    
    public static byte compare(ArrayList<byte[]> lineB, ArrayList<byte[]> searchB) {
        for (byte i = 0; i < searchB.size(); i++) {
            byte counter = 0;
            while (getBit(searchB.get(i), counter) == getBit(lineB.get(i), counter) && counter < 30){
                counter++;
            }
            if (counter < 30){
                return (getBit(searchB.get(i), counter) ? (byte)-1 : 1);
            }
            var bitBot = getBit(lineB.get(i), (byte)31);
            if (bitBot != getBit(searchB.get(i), (byte)31))
                return (byte) (bitBot ? 1 : -1);
        }
        return 0;
    }

    public static ArrayList<byte[]> copy(ArrayList<byte[]> bytesOut) {
        ArrayList<byte[]> copy = new ArrayList<>(bytesOut.size());
        for (int i = 0; i < bytesOut.size(); i++) {
            copy.add(create());
            var x = copy.get(i);
            var y = bytesOut.get(i);
            x[0] = y[0];
            x[1] = y[1];
            x[2] = y[2];
            x[3] = y[3];
        }
        return copy;
    }
    public static String wordChunkToWord(ArrayList<byte[]> fullWord) {
        StringBuilder out = new StringBuilder();
        for (var inB : fullWord) {
            //get 4 bites
            for (byte i = 0; i < clusterSize; i++) {
                int calc = 0;
                for (byte ii = 0; ii < charPerChar; ii++) {
                    if (WordChunk.getBit(inB, (byte)(i * charPerChar + ii))) {
                        calc += 1 << (ii);
                    }
                }
                if (calc == 0)
                    continue;
                out.append(indexAf(calc + shiftMount));
            }
        }
        return out.toString();
    }
    private static int indexAf(char[] listArray, int i) {
        return switch ("" + listArray[i] + listArray[i + 1]) {
            case "th" -> 123;
            case "he" -> 124;
            case "in" -> 125;
            case "ten" -> 126;
            case "nt" -> 127;
            default -> 0;
        };
    }

    private static String indexAf(int i) {
        return switch (i) {
            case 123 -> "th";
            case 124 -> "he";
            case 125 -> "in";
            case 126 -> "ten";
            case 127 -> "nt";
            default -> Character.toString(i);
        };
    }
    public static ArrayList<byte[]> wordToWordChunk(String line) {
        //should have been done before but we programming defensively now
        var list = new ArrayList<byte[]>(4);
        var myBits = WordChunk.create();
        byte counter = 0;
        byte letters = 0;
        byte totalCounter = 0;
        var listArray = line.toCharArray();
        for (int i = 0; i < listArray.length; i++) {
            totalCounter++;
            int calc = listArray[i];
            if (i != listArray.length - 1) {
                var tempCalc = indexAf(listArray, i);
                if (tempCalc != 0) {
                    calc = tempCalc;
                    i++;
                    totalCounter++;
                }
            }
            byte next = (byte) (calc - shiftMount);
            for (byte ii = 0; ii < charPerChar; ii++) {
                if ( ((next >> (ii)) % 2) == 1)
                    WordChunk.setBit(myBits, counter);
                counter++;
            }
            if (letters == clusterSize - 1) {
                if (!list.isEmpty())
                    WordChunk.setBit(myBits, (byte)30);
                if (totalCounter < line.length())
                    WordChunk.setBit(myBits, (byte)31);
                list.add(myBits);
                myBits = WordChunk.create();
                letters = counter = 0;
            } else
                letters++;
        }
        if (myBits[0] != 0) {
            if (!list.isEmpty())
                WordChunk.setBit(myBits, (byte)30);
            list.add(myBits);
        }
        return list;
    }
}
