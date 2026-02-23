package org.itmo.lsmdb.sstable;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.itmo.lsmdb.LsmConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SsTableReaderTest {

    @Test
    void openWithNullPathThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> SsTableReader.open(null));
    }

    @Test
    void openNonExistentFileThrowsException(@TempDir Path tempDir) {
        Path nonExistent = tempDir.resolve("nonexistent.sst");

        assertThrows(IOException.class, () -> SsTableReader.open(nonExistent));
    }

    @Test
    void openFileTooSmallThrowsException(@TempDir Path tempDir) throws IOException {
        Path smallFile = tempDir.resolve("small.sst");
        Files.write(smallFile, new byte[] { 1, 2, 3 });

        assertThrows(IOException.class, () -> SsTableReader.open(smallFile));
    }

    @Test
    void openFileWithInvalidMagicThrowsException(@TempDir Path tempDir) throws IOException {
        Path invalidFile = tempDir.resolve("invalid.sst");
        byte[] data = new byte[12];
        data[8] = 'X';
        data[9] = 'Y';
        data[10] = 'Z';
        data[11] = 'W';
        Files.write(invalidFile, data);

        IOException exception = assertThrows(IOException.class, () -> SsTableReader.open(invalidFile));
        assertTrue(exception.getMessage().contains("Invalid magic number"));
    }

    @Test
    void openValidFile(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            assertTrue(reader.getIndexOffset() >= 0);
            assertTrue(reader.getIndexSize() > 0);
        }
    }

    @Test
    void getWithNullKeyThrowsException(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            assertThrows(IllegalArgumentException.class, () -> reader.get(null));
        }
    }

    @Test
    void getExistingKey(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
            writer.add("key2".getBytes(), "value2".getBytes());
            writer.add("key3".getBytes(), "value3".getBytes());
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            byte[] value = reader.get("key2".getBytes());
            assertNotNull(value);
            assertArrayEquals("value2".getBytes(), value);
        }
    }

    @Test
    void getNonExistingKey(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
            writer.add("key3".getBytes(), "value3".getBytes());
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            byte[] value = reader.get("key2".getBytes());
            assertNull(value);
        }
    }

    @Test
    void getFirstKey(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add("aaa".getBytes(), "first".getBytes());
            writer.add("bbb".getBytes(), "middle".getBytes());
            writer.add("ccc".getBytes(), "last".getBytes());
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            byte[] value = reader.get("aaa".getBytes());
            assertNotNull(value);
            assertArrayEquals("first".getBytes(), value);
        }
    }

    @Test
    void getLastKey(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add("aaa".getBytes(), "first".getBytes());
            writer.add("bbb".getBytes(), "middle".getBytes());
            writer.add("ccc".getBytes(), "last".getBytes());
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            byte[] value = reader.get("ccc".getBytes());
            assertNotNull(value);
            assertArrayEquals("last".getBytes(), value);
        }
    }

    @Test
    void getFromMultiBlockFile(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .blockSizeBytes(128)
                .build();

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            for (int i = 0; i < 100; i++) {
                String key = String.format("key%03d", i);
                String value = "value" + i;
                writer.add(key.getBytes(), value.getBytes());
            }
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            for (int i = 0; i < 100; i++) {
                String key = String.format("key%03d", i);
                String expectedValue = "value" + i;

                byte[] value = reader.get(key.getBytes());
                assertNotNull(value, "Key " + key + " should exist");
                assertArrayEquals(expectedValue.getBytes(), value, "Value for key " + key);
            }

            assertNull(reader.get("key999".getBytes()));
        }
    }

    @Test
    void getBinaryKeys(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        byte[] key1 = new byte[] { 0x00, 0x01, 0x02 };
        byte[] key2 = new byte[] { 0x00, 0x01, 0x03 };
        byte[] value1 = new byte[] { (byte) 0xFF, (byte) 0xFE };
        byte[] value2 = new byte[] { (byte) 0xDE, (byte) 0xAD };

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add(key1, value1);
            writer.add(key2, value2);
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            byte[] result1 = reader.get(key1);
            assertNotNull(result1);
            assertArrayEquals(value1, result1);

            byte[] result2 = reader.get(key2);
            assertNotNull(result2);
            assertArrayEquals(value2, result2);
        }
    }

    @Test
    void getEmptyKeyAndValue(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("test.sst");
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add(new byte[0], new byte[0]);
            writer.add("key".getBytes(), "value".getBytes());
        }

        try (SsTableReader reader = SsTableReader.open(sstFile)) {
            byte[] value = reader.get(new byte[0]);
            assertNotNull(value);
            assertArrayEquals(new byte[0], value);
        }
    }
}
