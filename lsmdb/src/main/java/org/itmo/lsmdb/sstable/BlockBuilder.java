package org.itmo.lsmdb.sstable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import org.itmo.lsmdb.util.VarintUtil;
import org.jspecify.annotations.Nullable;

public final class BlockBuilder {

    private final ByteArrayOutputStream buffer;
    private final List<Integer> restarts;
    private final int restartInterval;
    private int counter;
    private byte @Nullable [] lastKey;
    private boolean finished;

    public BlockBuilder(int restartInterval) {
        if (restartInterval < 1) {
            throw new IllegalArgumentException("restartInterval must be >= 1");
        }
        this.buffer = new ByteArrayOutputStream();
        this.restarts = new ArrayList<>();
        this.restartInterval = restartInterval;
        this.counter = 0;
        this.lastKey = null;
        this.finished = false;
    }

    public void add(byte[] key, byte[] value) {
        if (finished) {
            throw new IllegalStateException("BlockBuilder already finished");
        }
        if (key == null) {
            throw new IllegalArgumentException("key cannot be null");
        }
        if (value == null) {
            throw new IllegalArgumentException("value cannot be null");
        }

        int shared;
        if (counter == 0 || counter >= restartInterval) {
            shared = 0;
            restarts.add(buffer.size());
            counter = 0;
        } else if (lastKey != null) {
            shared = countCommonPrefix(lastKey, key);
        } else {
            shared = 0;
        }

        int nonShared = key.length - shared;

        try {
            writeVarint(shared);
            writeVarint(nonShared);
            writeVarint(value.length);
            buffer.write(key, shared, nonShared);
            buffer.write(value);
        } catch (IOException e) {
            throw new RuntimeException("Unexpected IOException", e);
        }

        lastKey = key.clone();
        counter++;
    }

    public byte[] finish() {
        if (finished) {
            throw new IllegalStateException("BlockBuilder already finished");
        }
        finished = true;

        try {
            for (int restart : restarts) {
                writeUint32(restart);
            }
            writeUint32(restarts.size());
        } catch (IOException e) {
            throw new RuntimeException("Unexpected IOException", e);
        }

        return buffer.toByteArray();
    }

    public int currentSizeEstimate() {
        if (finished) {
            return buffer.size();
        }
        int size = buffer.size();
        size += restarts.size() * 4;
        size += 4; // num_restarts
        return size;
    }

    public void reset() {
        buffer.reset();
        restarts.clear();
        counter = 0;
        lastKey = null;
        finished = false;
    }

    private void writeVarint(int value) throws IOException {
        byte[] temp = new byte[5];
        int written = VarintUtil.encodeVarint32(value, temp, 0);
        buffer.write(temp, 0, written);
    }

    private void writeUint32(int value) throws IOException {
        byte[] bytes = ByteBuffer.allocate(4).putInt(value).array();
        buffer.write(bytes);
    }

    private int countCommonPrefix(byte[] a, byte[] b) {
        int minLen = Math.min(a.length, b.length);
        int count = 0;
        while (count < minLen && a[count] == b[count]) {
            count++;
        }
        return count;
    }
}
