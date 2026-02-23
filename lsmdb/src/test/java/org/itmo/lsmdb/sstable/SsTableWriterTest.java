package org.itmo.lsmdb.sstable;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import org.itmo.lsmdb.LsmConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SsTableWriterTest {

    @Test
    void createWriterWithNullPathThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        assertThrows(IllegalArgumentException.class, () -> SsTableWriter.create(null, config));
    }

    @Test
    void createWriterWithNullConfigThrowsException(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");

        assertThrows(IllegalArgumentException.class, () -> SsTableWriter.create(path, null));
    }

    @Test
    void addSingleKeyValuePair(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
        }

        assertTrue(Files.exists(path));
        assertTrue(Files.size(path) > 0);
    }

    @Test
    void addMultipleKeyValuePairs(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
            writer.add("key2".getBytes(), "value2".getBytes());
            writer.add("key3".getBytes(), "value3".getBytes());
        }

        assertTrue(Files.exists(path));
        long fileSize = Files.size(path);
        assertTrue(fileSize > 0);
    }

    @Test
    void addWithNullKeyThrowsException(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            assertThrows(IllegalArgumentException.class, () -> writer.add(null, "value".getBytes()));
        }
    }

    @Test
    void addWithNullValueThrowsException(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            assertThrows(IllegalArgumentException.class, () -> writer.add("key".getBytes(), null));
        }
    }

    @Test
    void addUnsortedKeysThrowsException(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add("key2".getBytes(), "value2".getBytes());
            assertThrows(IllegalArgumentException.class, () -> writer.add("key1".getBytes(), "value1".getBytes()));
        }
    }

    @Test
    void addDuplicateKeysThrowsException(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
            assertThrows(IllegalArgumentException.class, () -> writer.add("key1".getBytes(), "value2".getBytes()));
        }
    }

    @Test
    void closeWritesFooter(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
        }

        byte[] fileContent = Files.readAllBytes(path);
        assertTrue(fileContent.length > 12);

        byte[] magic = new byte[4];
        System.arraycopy(fileContent, fileContent.length - 4, magic, 0, 4);
        assertEquals("LsMT", new String(magic));
    }

    @Test
    void addBinaryKeys(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        byte[] key1 = new byte[] { 0x00, 0x01, 0x02 };
        byte[] key2 = new byte[] { 0x00, 0x01, 0x03 };
        byte[] value1 = new byte[] { (byte) 0xFF, (byte) 0xFE };

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add(key1, value1);
            writer.add(key2, value1);
        }

        assertTrue(Files.exists(path));
        assertTrue(Files.size(path) > 0);
    }

    @Test
    void addEmptyKey(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add(new byte[0], "value".getBytes());
        }

        assertTrue(Files.exists(path));
    }

    @Test
    void addEmptyValue(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add("key".getBytes(), new byte[0]);
        }

        assertTrue(Files.exists(path));
    }

    @Test
    void flushesBlockWhenSizeExceedsLimit(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .blockSizeBytes(128)
                .blockRestartInterval(16)
                .build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            byte[] value = new byte[50];
            for (int i = 0; i < 10; i++) {
                writer.add(("key" + i).getBytes(), value);
            }
        }

        assertTrue(Files.exists(path));
        long fileSize = Files.size(path);
        assertTrue(fileSize > 0);
    }

    @Test
    void handlesLargeKeysAndValues(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        byte[] largeKey = new byte[1024];
        byte[] largeValue = new byte[2048];
        for (int i = 0; i < largeKey.length; i++) {
            largeKey[i] = (byte) (i % 256);
        }
        for (int i = 0; i < largeValue.length; i++) {
            largeValue[i] = (byte) (i % 256);
        }

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add(largeKey, largeValue);
        }

        assertTrue(Files.exists(path));
    }

    @Test
    void createsEmptySSTableWhenNoEntries(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter _ = SsTableWriter.create(path, config)) {
        }

        byte[] fileContent = Files.readAllBytes(path);
        assertTrue(fileContent.length >= 12);

        byte[] magic = new byte[4];
        System.arraycopy(fileContent, fileContent.length - 4, magic, 0, 4);
        assertEquals("LsMT", new String(magic));
    }

    @Test
    void writesIndexBlockInFooter(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(path, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
        }

        byte[] fileContent = Files.readAllBytes(path);
        assertTrue(fileContent.length >= 12);

        ByteBuffer bb = ByteBuffer.wrap(fileContent, fileContent.length - 12, 12);
        int indexOffset = bb.getInt();
        int indexSize = bb.getInt();
        byte[] magic = new byte[4];
        bb.get(magic);

        assertTrue(indexOffset >= 0);
        assertTrue(indexSize > 0);
        assertEquals("LsMT", new String(magic));
    }
}
