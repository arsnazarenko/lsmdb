package org.itmo.lsmdb.level;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.sstable.SsTableWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LevelManagerTest {

    @Test
    void constructorWithNullConfigThrowsException() {
        assertThrows(RuntimeException.class, () -> new LevelManager(null));
    }

    @Test
    void loadFromEmptyDirectory(@TempDir Path tempDir) {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        LevelManager levelManager = new LevelManager(config);

        assertEquals(0, levelManager.getLevelSize(0));
        assertTrue(levelManager.getSsTables(0).isEmpty());
    }

    @Test
    void loadSingleSsTableInL0(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        Path sstFile = tempDir.resolve("000000_000001.sst");
        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
            writer.add("key2".getBytes(), "value2".getBytes());
        }

        LevelManager levelManager = new LevelManager(config);

        assertEquals(1, levelManager.getLevelSize(0));
        assertEquals(0, levelManager.getLevelSize(1));

        byte[] value = levelManager.getSsTables(0).get(0).get("key1".getBytes());
        assertArrayEquals("value1".getBytes(), value);
    }

    @Test
    void loadMultipleSsTables(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (SsTableWriter writer = SsTableWriter.create(tempDir.resolve("000000_000001.sst"), config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
        }
        try (SsTableWriter writer = SsTableWriter.create(tempDir.resolve("000000_000002.sst"), config)) {
            writer.add("key2".getBytes(), "value2".getBytes());
        }
        try (SsTableWriter writer = SsTableWriter.create(tempDir.resolve("000000_000003.sst"), config)) {
            writer.add("key3".getBytes(), "value3".getBytes());
        }

        LevelManager levelManager = new LevelManager(config);

        assertEquals(3, levelManager.getLevelSize(0));
        assertArrayEquals("value1".getBytes(), levelManager.getSsTables(0).get(0).get("key1".getBytes()));
        assertArrayEquals("value2".getBytes(), levelManager.getSsTables(0).get(1).get("key2".getBytes()));
        assertArrayEquals("value3".getBytes(), levelManager.getSsTables(0).get(2).get("key3".getBytes()));
    }

    @Test
    void ignoreInvalidFiles(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        Files.writeString(tempDir.resolve("invalid.txt"), "not an sst file");
        Files.writeString(tempDir.resolve("wrong.dat"), "also not an sst file");
        try (SsTableWriter writer = SsTableWriter.create(tempDir.resolve("000000_000001.sst"), config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
        }

        LevelManager levelManager = new LevelManager(config);

        assertEquals(1, levelManager.getLevelSize(0));
    }

    @Test
    void fileIdGeneratorUpdated(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        Path sstFile = tempDir.resolve("000000_000005.sst");
        try (SsTableWriter writer = SsTableWriter.create(sstFile, config)) {
            writer.add("key1".getBytes(), "value1".getBytes());
        }

        LevelManager levelManager = new LevelManager(config);

        Path newSstPath = levelManager.createSsTablePath(0);
        String filename = newSstPath.getFileName().toString();

        assertTrue(filename.endsWith(".sst"));
        int[] parsed = levelManager.parseSsTableFilename(filename);
        assertNotNull(parsed);
        assertEquals(0, parsed[0]);
        assertTrue(parsed[1] > 5);
    }

    @Test
    void loadFromMultipleLevels(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        Path l0File = tempDir.resolve("000000_000001.sst");
        Path l1File = tempDir.resolve("000001_000001.sst");

        try (SsTableWriter writer = SsTableWriter.create(l0File, config)) {
            writer.add("l0key".getBytes(), "l0value".getBytes());
        }
        try (SsTableWriter writer = SsTableWriter.create(l1File, config)) {
            writer.add("l1key".getBytes(), "l1value".getBytes());
        }

        LevelManager levelManager = new LevelManager(config);

        assertEquals(1, levelManager.getLevelSize(0));
        assertEquals(1, levelManager.getLevelSize(1));
        assertArrayEquals("l0value".getBytes(), levelManager.getSsTables(0).get(0).get("l0key".getBytes()));
        assertArrayEquals("l1value".getBytes(), levelManager.getSsTables(1).get(0).get("l1key".getBytes()));
    }

    void assertParseSsTableFilenameResult(int[] expected, String filename) {
        LevelManager levelManager = new LevelManager(LsmConfig.builder().dataDir(Path.of(".")).build());
        int[] result = levelManager.parseSsTableFilename(filename);
        assertNotNull(result, "Expected non-null for filename: " + filename);
        assertEquals(expected[0], result[0], "Level mismatch for filename: " + filename);
        assertEquals(expected[1], result[1], "FileId mismatch for filename: " + filename);
    }

    void parseSsTableFilename(String filename) {
        LevelManager levelManager = new LevelManager(LsmConfig.builder().dataDir(Path.of(".")).build());
        levelManager.parseSsTableFilename(filename);
    }

    @Test
    void testParseSsTableFilenameValid() {
        assertParseSsTableFilenameResult(new int[] { 0, 1 }, "000000_000001.sst");
        assertParseSsTableFilenameResult(new int[] { 3, 999 }, "000003_000999.sst");
        assertParseSsTableFilenameResult(new int[] { 6, 123456 }, "000006_123456.sst");
    }

    @Test
    void testParseSsTableFilenameException() {
        assertThrows(IllegalStateException.class, () -> parseSsTableFilename("too_short"));
        assertThrows(IllegalStateException.class, () -> parseSsTableFilename("no_suffix"));
        assertThrows(IllegalStateException.class, () -> parseSsTableFilename("wrong_format.txt"));
        assertThrows(IllegalStateException.class, () -> parseSsTableFilename("000000-000001.sst"));
        assertThrows(IllegalStateException.class, () -> parseSsTableFilename("00000_000001.sst"));
        assertThrows(IllegalStateException.class, () -> parseSsTableFilename("000000_000001.dat"));
    }
}
