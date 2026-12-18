package qtnotes.spellcheck;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public class SearchThread implements Runnable {
    public RandomAccessFile raf;
    public static Function<DataCollect, Byte> compare;

    private final DataCollect data;
    private final Map<ArrayList<byte[]>, Byte> sugs;
    private final int top;
    private int bottom;

    public SearchThread(DataCollect data, int bottom, int top, RandomAccessFile raf) {
        this.data = data;
        this.top = top;
        this.bottom = bottom;
        this.raf = raf;
        sugs = new HashMap<>();
    }

    @Override
    public void run() {
        ArrayList<byte[]> bytes = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) {
            bytes.add(new byte[WordChunk.create().length]);
        }
        var bytesOut = new ArrayList<byte[]>(WordChunk.byteInByteArray);
        try {

        while (bottom <= top) {
                read(bytes, (byte)0);
                bytesOut.add(bytes.get(0));

                byte counter = 1;
                while (WordChunk.needNextCluster(bytesOut.get(counter - 1))) {
                    bottom++;
                    read(bytes, counter);
                    bytesOut.add(bytes.get(counter));
                    counter++;
                }
                bottom++;
                data.data = bytesOut;
                byte comparison = compare.apply(data);

                if (comparison < 99)
                    sugs.put(WordChunk.copy(bytesOut), comparison);
                bytesOut.clear();
           
        }
        raf.close();
        
        } catch (IOException | InterruptedException e){
            throw new RuntimeException(e);
        }
    }

    private void read(ArrayList<byte[]> bytes, byte counter) throws IOException, InterruptedException {
        var seek = bottom * WordChunk.byteInByteArray;
        raf.seek(seek);
        raf.read(bytes.get(counter));
    }

    public Map<ArrayList<byte[]>, Byte> getValue() {
        return sugs;
    }
}
