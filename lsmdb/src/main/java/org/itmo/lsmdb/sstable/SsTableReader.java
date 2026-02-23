package org.itmo.lsmdb.sstable;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class SsTableReader implements AutoCloseable {

    private static final byte[] MAGIC = "LsMT".getBytes(StandardCharsets.UTF_8);

    private final FileChannel channel;
    private final int indexOffset;
    private final int indexSize;
    private final Path filePath;

    public static String bytesString(byte[] block) {
        var sb = new StringBuilder();
        for (var b : block) {
            sb.append(String.format("0x%02X ", b));
        }
        return sb.toString();
    }

    private SsTableReader(Path path) throws IOException {
        this.channel = FileChannel.open(path, StandardOpenOption.READ);
        this.filePath = path;

        long fileSize = channel.size();
        if (fileSize < 12) {
            throw new IOException("Invalid SSTable file: too small (minimum 12 bytes)");
        }

        byte[] footer = new byte[12];

        ByteBuffer footerBuffer = ByteBuffer.wrap(footer);
        channel.position(fileSize - 12);
        int read = channel.read(footerBuffer);
        if (read != 12) {
            throw new IOException("Failed to read footer");
        }

        ByteBuffer bb = ByteBuffer.wrap(footer);
        this.indexOffset = bb.getInt();
        this.indexSize = bb.getInt();

        byte[] magic = new byte[4];
        bb.get(magic);

        if (!java.util.Arrays.equals(magic, MAGIC)) {
            throw new IOException("Invalid magic number: " + new String(magic, StandardCharsets.UTF_8));
        }

        if (indexOffset < 0 || indexSize < 0) {
            throw new IOException("Invalid index metadata: offset=" + indexOffset + ", size=" + indexSize);
        }

        if (indexOffset + indexSize > fileSize - 12) {
            throw new IOException("Index block extends beyond file boundary");
        }
    }

    public static SsTableReader open(Path path) throws IOException {
        if (path == null) {
            throw new IllegalArgumentException("path cannot be null");
        }
        if (!Files.exists(path)) {
            throw new IOException("File does not exist: " + path);
        }
        return new SsTableReader(path);
    }

    @Override
    public void close() throws IOException {
        channel.close();
    }

    public int getIndexOffset() {
        return indexOffset;
    }

    public int getIndexSize() {
        return indexSize;
    }

    public Path getFilePath() {
        return filePath;
    }

    public Iterator<SsTableEntry> iterator() throws IOException {
        List<Iterator<SsTableEntry>> blockIterators = new ArrayList<>();

        long fileSize = channel.size();
        int dataSize = (int) (fileSize - 12 - indexSize);

        if (dataSize > 0) {
            byte[] indexBlockData = readBlock(indexOffset, indexSize);
            BlockIterator indexIterator = new BlockIterator(indexBlockData);
            indexIterator.seekToFirst();

            while (indexIterator.valid()) {
                int[] blockInfo = decodeIndexEntry(indexIterator.value());
                int blockOffset = blockInfo[0];
                int blockSize = blockInfo[1];

                byte[] blockData = readBlock(blockOffset, blockSize);
                BlockIterator dataIterator = new BlockIterator(blockData);
                dataIterator.seekToFirst();

                blockIterators.add(new BlockToEntryIterator(dataIterator));
                indexIterator.next();
            }
        }

        return new MergeIterator(blockIterators);
    }

    public byte @Nullable [] get(byte[] key) throws IOException {
        if (key == null) {
            throw new IllegalArgumentException("key cannot be null");
        }

        byte[] indexBlockData = readBlock(indexOffset, indexSize);
        BlockIterator indexIterator = new BlockIterator(indexBlockData);

        indexIterator.seekToFirst();
        int[] targetBlockInfo = null;

        while (indexIterator.valid()) {
            byte[] firstKey = indexIterator.key();
            if (BlockIterator.compareKeys(firstKey, key) <= 0) {
                targetBlockInfo = decodeIndexEntry(indexIterator.value());
            } else {
                break;
            }
            indexIterator.next();
        }

        if (targetBlockInfo == null) {
            return null;
        }

        int blockOffset = targetBlockInfo[0];
        int blockSize = targetBlockInfo[1];

        byte[] dataBlock = readBlock(blockOffset, blockSize);
        BlockIterator dataIterator = new BlockIterator(dataBlock);

        dataIterator.seek(key);
        if (!dataIterator.valid()) {
            return null;
        }

        if (BlockIterator.compareKeys(dataIterator.key(), key) == 0) {
            return dataIterator.value();
        }

        return null;
    }

    private byte[] readBlock(int offset, int size) throws IOException {
        if (offset < 0 || size < 0) {
            throw new IllegalArgumentException("Invalid block parameters: offset=" + offset + ", size=" + size);
        }

        byte[] blockData = new byte[size];
        ByteBuffer buffer = ByteBuffer.wrap(blockData);
        channel.position(offset);
        int read = channel.read(buffer);
        if (read != size) {
            throw new IOException("Failed to read block: expected " + size + " bytes, got " + read);
        }
        return blockData;
    }

    private int[] decodeIndexEntry(byte[] value) {
        if (value == null || value.length != 8) {
            throw new IllegalArgumentException("Invalid index entry: expected 8 bytes, got " +
                    (value == null ? "null" : value.length));
        }

        ByteBuffer bb = ByteBuffer.wrap(value);
        int offset = bb.getInt();
        int size = bb.getInt();
        return new int[] { offset, size };
    }
}
