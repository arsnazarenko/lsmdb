package org.itmo.lsmdb.sstable;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.itmo.lsmdb.LsmConfig;
import org.jspecify.annotations.Nullable;

public final class SsTableWriter implements AutoCloseable {

    private static final byte[] MAGIC = "LsMT".getBytes(StandardCharsets.UTF_8);

    private final DataOutputStream output;
    private final int blockSizeBytes;

    private final BlockBuilder currentBlock;
    private final BlockBuilder indexBlock;

    private int currentBlockOffset = 0;
    private byte @Nullable [] lastKey = null;
    private int currentBlockEntries = 0;

    private SsTableWriter(OutputStream output, int blockSizeBytes, int blockRestartInterval) {
        this.output = new DataOutputStream(output);
        this.blockSizeBytes = blockSizeBytes;
        this.currentBlock = new BlockBuilder(blockRestartInterval);
        this.indexBlock = new BlockBuilder(1);
    }

    public static SsTableWriter create(Path path, LsmConfig config) throws IOException {
        if (path == null) {
            throw new IllegalArgumentException("path cannot be null");
        }
        if (config == null) {
            throw new IllegalArgumentException("config cannot be null");
        }

        OutputStream output = Files.newOutputStream(path);
        return new SsTableWriter(output, config.blockSizeBytes(), config.blockRestartInterval());
    }

    public void add(byte[] key, byte[] value) throws IOException {
        if (key == null) {
            throw new IllegalArgumentException("key cannot be null");
        }
        if (value == null) {
            throw new IllegalArgumentException("value cannot be null");
        }
        if (lastKey != null && BlockIterator.compareKeys(lastKey, key) >= 0) {
            throw new IllegalArgumentException("keys must be added in sorted order");
        }

        currentBlock.add(key, value);
        currentBlockEntries++;

        if (currentBlock.currentSizeEstimate() >= blockSizeBytes) {
            flushCurrentBlock();
        }

        lastKey = key.clone();
    }

    @Override
    public void close() throws IOException {
        try {
            if (currentBlockEntries > 0) {
                flushCurrentBlock();
            }

            byte[] indexBlockData = indexBlock.finish();
            int indexOffset = currentBlockOffset;
            int indexSize = indexBlockData.length;

            output.write(indexBlockData);

            output.writeInt(indexOffset);
            output.writeInt(indexSize);
            output.write(MAGIC);
            output.flush();
        } finally {
            output.close();
        }
    }

    private void flushCurrentBlock() throws IOException {
        byte[] blockData = currentBlock.finish();

        byte[] firstKey = getFirstKey(blockData);
        indexBlock.add(firstKey, encodeIndexEntry(currentBlockOffset, blockData.length));

        output.write(blockData);
        output.flush();
        currentBlockOffset += blockData.length;

        currentBlock.reset();
        currentBlockEntries = 0;
    }

    private byte[] getFirstKey(byte[] blockData) {
        if (blockData == null || blockData.length == 0) {
            throw new IllegalStateException("Block has no entries");
        }
        BlockIterator iterator = new BlockIterator(blockData);
        iterator.seekToFirst();
        if (!iterator.valid()) {
            throw new IllegalStateException("Block has no entries");
        }
        return iterator.key();
    }

    private byte[] encodeIndexEntry(int offset, int size) {
        byte[] entry = new byte[8];
        entry[0] = (byte) (offset >> 24);
        entry[1] = (byte) (offset >> 16);
        entry[2] = (byte) (offset >> 8);
        entry[3] = (byte) offset;
        entry[4] = (byte) (size >> 24);
        entry[5] = (byte) (size >> 16);
        entry[6] = (byte) (size >> 8);
        entry[7] = (byte) size;
        return entry;
    }
}
