package test;

import org.junit.Assert;
import org.junit.Test;
import qtnotes.spellcheck.Compression;
import qtnotes.spellcheck.DataCollect;
import qtnotes.spellcheck.Spellcheck;
import qtnotes.spellcheck.WordChunk;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

//this class is for
//rebuilding the files
//
public class TestSpellCheck {
    String fileLocation = "/home/arthurk/Documents/MyTyper/words.txt";
    String fileLocation4 = "/home/arthurk/Documents/MyTyper/Words.dat";
    String testWord = "reconize";//avalible, beatiful, probly, apperently,tipical
                    //beautiful recognize

    @Test
    public void createSuggestions() throws InterruptedException {
        Compression.path = fileLocation4;
        var start = System.currentTimeMillis();

        var x = Spellcheck.optimizedSearch(testWord);
        Assert.assertNotNull(x);
        System.out.println("found: " + x.size());
        System.out.println(System.currentTimeMillis() - start);

        var y = 0;
    }

    @Test
    public void createWagNumb() throws InterruptedException {
        Compression.path = fileLocation4;
        var start = System.currentTimeMillis();

        var testWord = "probly";
        var data =new DataCollect((byte) testWord.length());
        data.data = WordChunk.wordToWordChunk("probably");
        var x = Spellcheck.wagnerFischer(
                WordChunk.wordToWordChunk(testWord),
                data,
                (byte)testWord.length(), (byte) 3, (byte)4);
        System.out.println("steps: " + x);
        System.out.println(System.currentTimeMillis() - start);

        var y = 0;
    }

    @Test
    public void bitByte() {
        for (int i = 0; i < 8; i++) {
            var b = new BitSet();
            for (int ii = 0; ii < i; ii++) {
                b.set(ii);
            }
            System.out.println(Arrays.toString(b.toByteArray()) + " - " + padRightZeros( padRightZeros("", i, "1"), 8, "0"));
        }
        for (int i = 0; i < 8; i++) {
            var b = new BitSet();
            for (int ii = 0; ii < i; ii++) {
                b.set(ii);
            }
            b.set(7);
            System.out.println(Arrays.toString(b.toByteArray()) + " - " + padRightZeros( padRightZeros("", i, "1"), 7, "0") + "1");
        }
        Assert.assertTrue(true);
    }
    
    @Test
    public void wagTest(){

        Map<String, String> map = Stream.of(new String[][] {
                {"heirachy", "hierarchy"}, {"sacraligous", "sacrilegious"},{"sharcucherie", "charcuterie"},{"airinaceous", "erinaceous"},{"repitore", "repertoire"},{"comraderie", "camaraderie"},{"zenofobia", "xenophobia"},{"sicofant", "sycophant"},{"azma", "asthma"},{"caccao", "cocoa"},{"ackwiesce", "acquiesce"},{"apocrifall", "apocryphal"},{"jonra", "genre"},{"froght", "fraught"},{"entroproneur", "entrepreneur"},{"burocracy", "bureaucracy"},{"baloney", "bologna"},{"faro", "pharaoh"},{"chirsurist", "chiaroscurist"},{"flegmatic", "phlegmatic"},{"idiosinkratic", "idiosyncratic"},{"diaframe", "diaphragm"},{"gowche", "gauche"},{"polturgist", "poltergeist"},{"revalee", "reveille"},{"parafernalia", "paraphernalia"},{"lazee-fare", "laissez-faire"},{"hiroglifics", "hieroglyphics"},{"sfinx", "sphinx"},{"quire", "choir"},{"obleek", "oblique"},{"terradactyl", "pterodactyl"},{"debree", "debris"},{"shurbert", "sherbet"},{"invay", "inveigh"},{"gilotine", "guillotine"},{"indite", "indict"},{"spazmatic", "spasmodic"},{"gorilla", "guerrilla"},{"chipolte", "chipotle"},{"zyphr", "zephyr"},{"cattyclism", "cataclysm"},{"picturesc", "picturesque"},{"demagog", "demagogue"},{"jalapano", "jalapeño"},{"annadote", "anecdote"},{"defibulator", "defibrillator"},{"catakerous", "cantankerous"},{"skitzafrenia", "schizophrenia"},{"fetuchini", "fettuccine"},{"furlow", "furlough"},{"aforism", "aphorism"},{"archipellio", "archipelago"},{"fractus", "fractious"},{"newance", "nuance"},{"apopaliptic", "apocalyptic"},{"sudonym", "pseudonym"},{"aggadize", "aggrandize"},{"numonia", "pneumonia"},{"diafanus", "diaphanous"},{"ostrasice", "ostracize"},{"catchetorie", "cacciatore"},{"cacofany", "cacophony"},{"expachiate", "expatiate"}
        }).collect(Collectors.toMap(data -> data[0], data -> data[1]));

        var start = System.currentTimeMillis();
        for (var x : map.entrySet()){
            var one = x.getKey();
            var two = x.getValue();
            byte size = WordChunk.wordLength(WordChunk.wordToWordChunk(one));

            var data =new DataCollect((byte) testWord.length());
            data.data = WordChunk.wordToWordChunk("probably");
            System.out.println(
            Spellcheck.wagnerFischer(
                    WordChunk.wordToWordChunk(one),
                    data,
                    size, (byte) (size / 1.2), (byte) (size/1.5))
//            ;
                    + "  -> " + one + "  " + two);
        }
        System.out.println(System.currentTimeMillis() - start);
    }


    @Test
    public void bitByteMini() {

        var b = new BitSet();
        for (int ii = 0; ii < 32; ii++) {
            b.set(ii);
        }
        for (int i = 1; i < 8; i++) {
            Assert.assertTrue(WordChunk.getBit(b.toByteArray(), (byte) i));
            Assert.assertFalse(WordChunk.getBit(new byte[]{0,0,0}, (byte) i));
//            System.out.println(WordChunk.get(b.toByteArray(), (byte) i));
//            System.out.println(WordChunk.get(new byte[]{0,0,0}, (byte) i));
        }
        Assert.assertTrue(WordChunk.needNextCluster(b.toByteArray()));
        Assert.assertTrue(WordChunk.needPreviousCluster(b.toByteArray()));
        Assert.assertFalse(WordChunk.needPreviousCluster(new byte[]{0,0,0,0}));
        Assert.assertFalse(WordChunk.needNextCluster(new byte[]{0,0,0,0}));
        
//        var bex = b.toByteArray();
//        WordChunk.blank(bex, (byte)5);
//        System.out.println(Arrays.toString(bex));
        
//        System.out.println(WordChunk.getLetter(bex, (byte)3));
    }

    public String padRightZeros(String inputString, int length, String car) {
        if (inputString.length() >= length) {
            return inputString;
        }
        StringBuilder sb = new StringBuilder();
        while (sb.length() < length - inputString.length()) {
            sb.append(car);
        }
        sb.reverse();
        sb.insert(0, inputString);

        
        return sb.toString();
    }
    
    @Test
    public void showFile() throws IOException {
        Path outPath = Path.of(fileLocation4);
        var lines = convertBytesToList(Files.readAllBytes(outPath));
        var box = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            var nax = WordChunk.wordChunkToWord(new ArrayList<byte[]>(Collections.singleton(lines.get(i))));
            box.append(nax);
            BitSet line = BitSet.valueOf(lines.get(i));
            if (!line.get(31)){
                System.out.println(box);
                box = new StringBuilder();
            }

            
        }
    }

    private static ArrayList<byte[]> convertBytesToList(byte[] bytes) {
        int offset = 000;
        int max = 1000;
        final ArrayList<byte[]> list = new ArrayList<>(1000);
        for (int i = offset; i < (max + offset) * 4; i+= 4){
            byte[] vytes = {
                    bytes[i],
                    bytes[i+1],
                    bytes[i+2],
                    bytes[i+3]
            };
            list.add(vytes);
        }
        return list;
    }

    @Test
    public void removeCheck() throws IOException {
        Compression.path = fileLocation4;
        fixNextBinaryFile();
        var testWord = "home";
        var oldLoc = Compression.find(testWord);
        Assert.assertTrue(oldLoc > -1);
        Compression.remove(testWord);
        oldLoc = Compression.find(testWord);
        Assert.assertTrue(oldLoc < -1);
        fixNextBinaryFile();
    }

    @Test
    public void moreNormalCheck() throws IOException {
        var x = Spellcheck.moreNormalCompare(
                WordChunk.wordToWordChunk("reconize"),
                WordChunk.wordToWordChunk("recognize"),
                WordChunk.wordToWordChunk("recondite"), (byte) 6);
        System.out.println(x);
    }
    @Test
    public void findNextInListCheck() throws IOException, InterruptedException {
        Compression.path = fileLocation4;
        var otherList = new ArrayList<ArrayList<byte[]>>();
        var list = new String[]{"a","b","k","l","m","n","o","p","q"};
        for (String s : list) {
            otherList.add(WordChunk.wordToWordChunk(s));
        }
        DataCollect dataCollect = new DataCollect((byte) (testWord + testWord).length());
        var anses = new ArrayList<Byte>();
        for (var it : otherList) {
            dataCollect.data = it;
            anses.add(Compression.findNextInList(WordChunk.wordToWordChunk(testWord + testWord),dataCollect));
        }
        System.out.println(anses);

    }
    @Test
    public void addCheck() throws IOException, InterruptedException {
        Compression.path = fileLocation4;
        fixNextBinaryFile();
        var length = Files.readAllBytes(Path.of(fileLocation4)).length;
        Assert.assertTrue(0 > Compression.find(testWord + testWord));
        Compression.add(testWord + testWord);
        Assert.assertTrue(Compression.find(testWord + testWord) > -1);
        Compression.remove(testWord + testWord);
        Assert.assertEquals(length, Files.readAllBytes(Path.of(fileLocation4)).length);
    }

    @Test
    public void searchTest() throws IOException {
//        var start = System.currentTimeMillis();
        Compression.path = fileLocation4;
        var found = Compression.find("home");
//        System.out.println(System.currentTimeMillis() - start);
        Assert.assertTrue(found > -1);
    }

    @Test
    public void searchTest2() throws IOException {
//        var start = System.currentTimeMillis();
        Compression.path = fileLocation4;
        var found = Compression.find("adamhopbhbl");
//        System.out.println(System.currentTimeMillis() - start);
        Assert.assertTrue(found == -1);
    }

    @Test
    public void fixNextBinaryFile() throws IOException {
        Path path = Paths.get(fileLocation);
        Path outPath = Path.of(fileLocation4);
        List<String> lines = Files.readAllLines(path);
        lines.sort(String::compareTo);
        lines = lines.stream().filter(x -> x.length() > 3).toList();
        Files.writeString(path, String.join("\n", lines));
        var list = lines.stream()
                .filter(e -> e.length() > 3 && e.length() < Compression.maxSize)
                .map(WordChunk::wordToWordChunk)
                .sorted(WordChunk::compare)
                .toList();

        Files.deleteIfExists(outPath);
        Files.createFile(outPath);
        for (var in : list) {
            for (var inIn : in)
                Files.write(outPath, inIn, StandardOpenOption.APPEND);
        }
    }

    @Test
    public void readTest() throws IOException {
        var x = Files.readAllBytes(Path.of(fileLocation4));
        for (int i = 0; i < 500; i += 4) {
            var list = new byte[4];
            list[0] = x[i];
            list[1] = x[1+ i];
            list[2] = x[2+ i];
            list[3] = x[3 + i];
            System.out.println(WordChunk.wordChunkToWord(new ArrayList<>(Collections.singleton(list))) + " " + WordChunk.needNextCluster(list) + " " + WordChunk.needPreviousCluster(list));
        }
    }

    @Test
    public void readTestTwo() throws IOException {
        var arst = new BitSet();
//        arst.set(31);
        arst.set(30);
        var arf = arst.toByteArray();
        var press = WordChunk.wordToWordChunk(testWord);
        var press1 = WordChunk.wordToWordChunk("bbbbbbbbbbbbb");
        var press2 = WordChunk.wordToWordChunk("zzzzzzzzzzzzz");
        var press3 = WordChunk.wordToWordChunk("aahing");

        var dePress = WordChunk.wordChunkToWord(new ArrayList<>(Collections.singleton(press.get(0))));
        var goLeft = WordChunk.needPreviousCluster(press.get(1));
        var goRight = WordChunk.needNextCluster(press.get(1));
        BitSet readBits;
        var z = 0;
    }

    @Test
    public void checkCompression() throws IOException {
        Compression.path = fileLocation4;
        Path outPath = Path.of(fileLocation);
        var lines = Files.readAllLines(outPath);
        List<String> fail = new ArrayList<>(5000);
        for (var word : lines) {
            if (word.length() < 4 || word.length() > 28 || Compression.find(word) > -1) continue;
            fail.add(word);
        }

        Assert.assertTrue(fail.isEmpty());
    }

    @Test
    public void createLetters() throws InterruptedException {
        //a == 1
        char[] chars = new char[]{'s', 'z', 'f', 'v', 'a', 'e', 'i', 'y', 'o', 'u'};
        var list = new StringBuilder("'");
        for (var c : chars)
            list.append(WordChunk.wordToWordChunk(Character.toString(c)).get(0)[0]).append("', '");

        System.out.println(list);
        var y = 0;
    }

}