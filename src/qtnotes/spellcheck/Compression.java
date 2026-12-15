package qtnotes.spellcheck;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

public final class Compression {

    public static final byte maxSize = 6 * 8;

    public static String path;

    public static void add(String value) {
        try {
            var searchValue = WordChunk.wordToWordChunk(value);
            if (searchAlgo(searchValue) > -1) return;
            var found = searchAlgo((x) -> findNextInList(searchValue, x), WordChunk.wordLength(searchValue)).min(WordChunk::compare);
            if (found.isEmpty()){
                //this can only happen if there are no words that go BEFORE this word (so its like ZZZ or something)
                var pathUsed = Path.of(path);
                for (var x : searchValue)
                    Files.write(pathUsed, x, StandardOpenOption.APPEND);
                return;
            }
            var start = searchAlgo(found.get()) * WordChunk.byteInByteArray;
            var pathUsed = Path.of(path);
            var text = Files.readAllBytes(pathUsed);

            var firstHalf = Arrays.copyOfRange(text, 0, start);
            var secondHalf = Arrays.copyOfRange(text, start, text.length);

            Files.write(pathUsed, firstHalf);
            for (var x : searchValue)
                Files.write(pathUsed, x, StandardOpenOption.APPEND);
            Files.write(pathUsed, secondHalf, StandardOpenOption.APPEND);
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException(e);
        }
    }
    
    public static byte findNextInList(ArrayList<byte[]> word, DataCollect dataCollect){
        if (dataCollect.current[0]== 1) return 100;
        if (WordChunk.compare(word, dataCollect.data) < 0){
//            System.out.println(WordChunk.getLetter(dataCollect.data.get(0), (byte) 0));
            dataCollect.current[0]= 1;
            return WordChunk.getLetter(dataCollect.data.get(0), (byte) 0);
        }
        return 120;
    }

    public static void remove(String value) {
        try {
            var searchValue = WordChunk.wordToWordChunk(value.toLowerCase(Locale.ROOT));
            var start = find(value) * WordChunk.byteInByteArray;
            var pathUsed = Path.of(path);
            var text = Files.readAllBytes(pathUsed);

            if (start < 0)
                return;

            var firstHalf = Arrays.copyOfRange(text, 0, start);
            var secondHalf = Arrays.copyOfRange(text, start + searchValue.size() * WordChunk.byteInByteArray, text.length);

            Files.write(pathUsed, firstHalf);
            Files.write(pathUsed, secondHalf, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }

    private static int searchAlgo(ArrayList<byte[]> searchValue) throws IOException {
        int bottom = 0;
        RandomAccessFile raf = new RandomAccessFile(path, "r");
        ArrayList<byte[]> bytes = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) {
            bytes.add(new byte[searchValue.get(0).length]);
        }
        int top = Math.toIntExact((raf.length() - 1) / WordChunk.byteInByteArray);
        var bytesOut = new ArrayList<byte[]>(WordChunk.byteInByteArray);
        int middle = bottom;
        while (bottom <= top) {
            middle = (bottom + top) / 2;
            raf.seek((long) middle * WordChunk.byteInByteArray); // jump to this line in the file
            raf.read(bytes.get(0)); // read the line from the file
            bytesOut.add(bytes.get(0));

            byte mountDown = 1;
            byte counter = 1;
            while (WordChunk.needPreviousCluster(bytesOut.get(0))) {
                var seek = middle * WordChunk.byteInByteArray - (WordChunk.byteInByteArray * mountDown);
                raf.seek(seek);
                raf.read(bytes.get(counter));
                bytesOut.add(0, bytes.get(counter));
                mountDown++;
                counter++;
            }
            byte mountUp = getMountUp(bytesOut, middle, raf, bytes, counter);
//            System.out.println(Compression.textFromLetterCompressCluster(bytesOut));
            byte comparison = WordChunk.compare(bytesOut, searchValue);

            bytesOut.clear();

            if (comparison < 0) {
                // line comes before searchValue
                bottom = middle + mountUp;
                middle = bottom - 1;
            } else if (comparison == 0) {
                raf.close();
                return middle;
            } else {
                // line comes after searchValue
                top = middle - mountDown;
                middle = top + 1;
            }
        }
        raf.close();
        if (middle == 0)
            return -1;
        return -middle;
    }

    public static Stream<ArrayList<byte[]>> searchAlgo(Function<DataCollect, Byte> compare, byte wordlength) throws IOException, InterruptedException {
        RandomAccessFile raf = new RandomAccessFile(path, "r");
        
        SearchThread.compare = compare;

        var top = Math.toIntExact((raf.length() - 1) / WordChunk.byteInByteArray); //800,000 -> 200,000
        raf.close();
        byte threadAmount = 8;

        List<Thread> threads = new ArrayList<>();
        List<SearchThread> runs = new ArrayList<>();
        int topTop = top/threadAmount;
        int i;
        for (i = 0; i < threadAmount - 1; i++) {
            var data = new DataCollect(wordlength);
            var firstFinder = new SearchThread(data, topTop * i, topTop * (i+1), new RandomAccessFile(path, "r"));
            var first = new Thread(firstFinder);
            threads.add(first);
            runs.add(firstFinder);
            first.start();
        }
        var firstFinder = new SearchThread(new DataCollect(wordlength), topTop * (threadAmount - 1), top, new RandomAccessFile(path, "r"));
        var first = new Thread(firstFinder);
        first.start();

        first.join();
        Map<ArrayList<byte[]>, Byte> sugs = new HashMap<>(firstFinder.getValue());
        
        for (i = 0; i < threads.size(); i++) {
            threads.get(i).join();
            sugs.putAll(runs.get(i).getValue());
        }
        
        return sugs.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey);
    }

    public static int find(String value) throws IOException {
        var searchValue = WordChunk.wordToWordChunk(value);
        return searchAlgo(searchValue);
    }

    private static byte getMountUp(ArrayList<byte[]> bytesOut, int middle, RandomAccessFile raf, ArrayList<byte[]> bytes, byte counter) throws IOException {
        byte mountUp = 1;
        while (WordChunk.needNextCluster(bytesOut.get(bytesOut.size() - 1))) {
            var seek = middle * WordChunk.byteInByteArray + (WordChunk.byteInByteArray * mountUp);
            raf.seek(seek);
            raf.read(bytes.get(counter));
            bytesOut.add(bytes.get(counter));
            mountUp++;
            counter++;
        }
        return mountUp;
    }
}

