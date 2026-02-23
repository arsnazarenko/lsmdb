package org.itmo.lsmdb.sstable;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.util.Util;
import org.jspecify.annotations.Nullable;

public final class SsTableWriter implements AutoCloseable {

    private static final byte[] MAGIC = "lsmd".getBytes(StandardCharsets.UTF_8);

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
        Objects.requireNonNull(path, "path cannot be null");
        Objects.requireNonNull(config, "config cannot be null");

        OutputStream output = Files.newOutputStream(path);
        return new SsTableWriter(output, config.blockSizeBytes(), config.blockRestartInterval());
    }

    public void add(byte[] key, byte[] value) throws IOException {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(value, "value cannot be null");

        if (lastKey != null && Util.compareKeys(lastKey, key) >= 0) {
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
        return ByteBuffer.allocate(8).putInt(offset).putInt(size).array();
    }
}
