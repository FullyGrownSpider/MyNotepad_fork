package qtnotes.spellcheck;

import java.io.IOException;
import java.util.*;

public final class Spellcheck {
    static Byte[] bytes = new Byte[]{19, 26, 6, 22, 3, 11};
    static Byte[] bytesVowels = new Byte[]{1, 5, 9, 25, 15, 21, 2, 4};
    
    private static final ArrayList<Byte> letters = new ArrayList<>(List.of(bytes));
    private static final ArrayList<Byte> vowels = new ArrayList<>(List.of(bytesVowels));
    public static boolean isIncorrectlySpelled(String word) {
        try {
            return Compression.find(word) <= -1;
        } catch (IOException e) {
            return true;
        }
    }

    public static List<String> optimizedSearch(String word) {
        var wordChunk = WordChunk.wordToWordChunk(word);
        var wordChunkL = (byte) word.length();
        byte maxDif = (byte) (wordChunkL/2);
        byte maxSize = (byte) Math.max(1, wordChunkL-4);

        try {
            return Compression.searchAlgo((DataCollect x) -> wagnerFischer(wordChunk, x, wordChunkL, maxDif, maxSize), wordChunkL)
                    .sorted((a, b) -> moreNormalCompare(wordChunk, a, b, wordChunkL)).map(WordChunk::wordChunkToWord).limit(15).toList();
        } catch (Exception ignored){
            return null;
        }
    }

    public static byte wagnerFischer(ArrayList<byte[]> word, DataCollect dataCollect, byte wordLength, byte maxDif, byte sizeMax) {
        var other = dataCollect.data;
        byte otherLength = WordChunk.wordLength(other);

        byte sizeFound = (byte) (otherLength - wordLength);
        if (sizeFound > sizeMax || sizeFound < -(sizeMax/2)){
            return 100;
        }
        byte[] previous = dataCollect.previous;
        byte[] current = dataCollect.current;
        if (wordLength > otherLength) {
            ArrayList<byte[]> tempWord = word;
            word = other;
            other = tempWord;

            byte tempLength = wordLength;
            wordLength = otherLength;
            otherLength = tempLength;
            current = new byte[wordLength + 1];
            previous = new byte[wordLength + 1];
        }

        for (byte j = 0; j <= wordLength; j++) {
            previous[j] = j;
        }

        byte curMin = 0;
        for (byte i = 1; i <= otherLength; i++) {
            current[0] = i;

            curMin = maxDif;
            for (int j = 1; j <= wordLength; j++) {
                boolean same = WordChunk.letterCompare(
                        other.get((i - 1) /
                                WordChunk.clusterSize),
                        word.get((j - 1) / WordChunk.clusterSize),
                        (byte) ((i - 1) % WordChunk.clusterSize),
                        (byte) ((j - 1) % WordChunk.clusterSize)
                );

                current[j] = (byte) Math.min(
                        Math.min(previous[j] + 1, current[j - 1] + 1),
                        previous[j - 1] + (same ? 0 : 1)
                );
                if (curMin > current[j])
                    curMin = current[j];
            }
            if (curMin == maxDif)
                return 120;
            byte[] temp = previous;
            previous = current;
            current = temp;
        }

        return curMin;
    }
    
    public static int moreNormalCompare(ArrayList<byte[]> word, ArrayList<byte[]> a, ArrayList<byte[]> b, byte wordLength){
        var aL = WordChunk.wordLength(a);
        var bL = WordChunk.wordLength(b);
        //step 1 check the length (the closer it is to the word length the better, otherwise bigger is better
//        int calc = (Math.abs(wordLength - aL) - Math.abs(wordLength- bL)) * 10;
        int calc = 0;
        //step 2 go from the front to the back, every letter the same is worth less points
        calc -= fromRankCount(word, a, wordLength, aL);
        calc += fromRankCount(word, b, wordLength, bL);
        //step 3 step 2 starting from the last
        calc -= toRankCount(word, a, wordLength, aL);
        calc += toRankCount(word, b, wordLength, bL);

        calc -= totalCompare(word, a, wordLength, aL);
        calc += totalCompare(word, b, wordLength, bL);
        return calc;
    }
    
    private static int totalCompare(ArrayList<byte[]> word, ArrayList<byte[]> a, byte wordLength, byte aL){
        int calc = 0;
        List<Byte> lettersWord = new ArrayList<>(wordLength);
        List<Byte> lettersA = new ArrayList<>(aL);
        for (byte i = 0; i < wordLength; i++) {
            lettersWord.add(WordChunk.getLetter(word, i));
        }
        for (byte i = 0; i < aL; i++) {
            lettersA.add(WordChunk.getLetter(a, i));
        }
        for (var letter : lettersWord){
            if (lettersA.remove(letter))
                calc += 200;
        }
        calc -= Math.abs(wordLength-aL)*600;
        return calc;
    }

    private static int fromRankCount(ArrayList<byte[]> word, ArrayList<byte[]> a, byte wordLength, byte aL) {
        int calc = 0;
        byte min = (byte)Math.min(aL, wordLength);
        for (byte i = 0; i < min; i++) {
            var letter = (byte) (i%WordChunk.clusterSize);
            var div = Math.floorDiv(i, WordChunk.clusterSize);
            if (WordChunk.letterCompare(word, a,
                    letter,
                    letter)) {
                calc += 1000/(i+1);
            } else {
                if (vowels.contains(WordChunk.getLetter(word, letter))
                        && vowels.contains(WordChunk.getLetter(a, letter))) {
                    calc += 500/(i+1);
                }  else {
                    var index = letters.indexOf(WordChunk.getLetter(word, letter));
                    var otherIndex = letters.indexOf(WordChunk.getLetter(word, letter));
                    if ((index != -1)
                            && (index % 2 == 1 ? otherIndex -1 == index : otherIndex +1 == index)) {
                        calc += 400/(i+1);
                    }
                    else
                        break;
                }
            } 
        }
        return calc;
    }
    private static int toRankCount(ArrayList<byte[]> word, ArrayList<byte[]> a, byte wordLength, byte aL) {
        int calc = 0;
        for (byte i = 0; i < (byte) (Math.min(aL, wordLength)); i++) {
            var first = (byte) ((wordLength - i - 1) % WordChunk.clusterSize);
            var second = (byte) ((aL - i - 1) % WordChunk.clusterSize);
            var firstWord = word.get((wordLength - i - 1)/WordChunk.clusterSize);
            var secondWord = a.get((aL-i - 1)/WordChunk.clusterSize);
            if (WordChunk.letterCompare(firstWord,
                    secondWord,
                    first,
                    second)) {
                calc += 500/(i+1);
            } else {
                if (vowels.contains(WordChunk.getLetter(firstWord, first))
                        && vowels.contains(WordChunk.getLetter(secondWord, second))) {
                    calc += 250/(i+1);
                } else {
                    var index = letters.indexOf(WordChunk.getLetter(firstWord, first));
                    var otherIndex = letters.indexOf(WordChunk.getLetter(firstWord, first));
                    if ((index != -1)
                            && (index % 2 == 1 ? otherIndex -1 == index : otherIndex +1 == index)) {
                        calc += 400/(i+1);
                    }
                    else
                        break;
                }
            }
        }
        return calc;
    }

    public static int weirdCompare(String word, String a, String b){
        //step 1 check the length (the closer it is to the word length the better, otherwise bigger is better
        int calc = (Math.abs(word.length() - a.length()) - Math.abs(word.length() - b.length())) * 10;
        //step 2 do the weird checking of letters that are also in there
        var wa = new StringBuilder(a);
        var wb = new StringBuilder(b);
        for (int i = 0; i < word.length(); i++) {
            var chari = "" + word.charAt(i);
            var indexB = wb.indexOf(chari);
            var indexA = wa.indexOf(chari);
            if (indexB != -1) {
                wb.deleteCharAt(indexB);
                if (indexA == -1) {
                    calc += 100;
                }
            } if (indexA != -1) {
                wa.deleteCharAt(indexA);
                if (indexB == -1) {
                    calc -= 100;
                }
            }
        }
        //step 3 check last and first letter
        calc += a.charAt(0) != word.charAt(0) ? 500 : -500;
        calc += b.charAt(0) != word.charAt(0) ? -500 : 500;
        calc += a.charAt(a.length()-1) != word.charAt(word.length()-1) ? 500 : -500;
        calc += b.charAt(b.length()-1) != word.charAt(word.length()-1) ? -500 : 500;
        return calc;
    }
}
