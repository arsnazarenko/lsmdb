package org.itmo.lsmdb;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

class LsmConfigTest {

    @Test
    void testDefaultConfig() {
        LsmConfig config = LsmConfig.builder().build();
        assertEquals(64 * 1024 * 1024, config.memtableSizeBytes());
        assertEquals(4 * 1024, config.blockSizeBytes());
        assertEquals(16, config.blockRestartInterval());
        assertEquals(7, config.numLevels());
        assertEquals(4, config.level0MaxFiles());
        assertEquals(10, config.levelMultiplier());
        assertEquals(Paths.get("./data"), config.dataDir());
    }

    @Test
    void testCustomConfig() {
        LsmConfig config = LsmConfig.builder()
            .memtableSizeBytes(32 * 1024 * 1024)
            .blockSizeBytes(8 * 1024)
            .blockRestartInterval(8)
            .dataDir(Paths.get("./custom_data"))
            .numLevels(5)
            .level0MaxFiles(8)
            .levelMultiplier(20)
            .build();

        assertEquals(32 * 1024 * 1024, config.memtableSizeBytes());
        assertEquals(8 * 1024, config.blockSizeBytes());
        assertEquals(8, config.blockRestartInterval());
        assertEquals(5, config.numLevels());
        assertEquals(8, config.level0MaxFiles());
        assertEquals(20, config.levelMultiplier());
        assertEquals(Paths.get("./custom_data"), config.dataDir());
    }

    @Test
    void testDataDirFromString() {
        LsmConfig config = LsmConfig.builder().dataDir("/tmp/data").build();
        assertEquals(Paths.get("/tmp/data"), config.dataDir());
    }

    @Test
    void testInvalidMemtableSize() {
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().memtableSizeBytes(0).build();
        });
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().memtableSizeBytes(-1).build();
        });
    }

    @Test
    void testInvalidBlockSize() {
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().blockSizeBytes(0).build();
        });
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().blockSizeBytes(-1).build();
        });
    }

    @Test
    void testInvalidRestartInterval() {
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().blockRestartInterval(0).build();
        });
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().blockRestartInterval(-1).build();
        });
    }

    @Test
    void testInvalidNumLevels() {
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().numLevels(0).build();
        });
    }

    @Test
    void testInvalidLevel0MaxFiles() {
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().level0MaxFiles(0).build();
        });
    }

    @Test
    void testInvalidLevelMultiplier() {
        assertThrows(IllegalArgumentException.class, () -> {
            LsmConfig.builder().levelMultiplier(1).build();
        });
    }

    @Test
    void testNullDataDir() {
        assertThrows(NullPointerException.class, () -> {
            LsmConfig.builder().dataDir((Path) null).build();
        });
        assertThrows(NullPointerException.class, () -> {
            LsmConfig.builder().dataDir((String) null).build();
        });
    }

    @Test
    void testBuilderReuse() {
        LsmConfig.Builder builder = LsmConfig.builder()
            .memtableSizeBytes(100 * 1024 * 1024);

        LsmConfig config1 = builder.build();
        assertEquals(100 * 1024 * 1024, config1.memtableSizeBytes());

        builder.blockSizeBytes(8 * 1024);
        LsmConfig config2 = builder.build();
        assertEquals(100 * 1024 * 1024, config2.memtableSizeBytes());
        assertEquals(8 * 1024, config2.blockSizeBytes());
    }
}
