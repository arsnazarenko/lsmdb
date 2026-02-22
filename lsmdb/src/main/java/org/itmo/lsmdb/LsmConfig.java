package org.itmo.lsmdb;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

public final class LsmConfig {

    private final int memtableSizeBytes;
    private final int blockSizeBytes;
    private final int blockRestartInterval;
    private final Path dataDir;
    private final int numLevels;
    private final int level0MaxFiles;
    private final int levelMultiplier;

    private LsmConfig(Builder builder) {
        this.memtableSizeBytes = builder.memtableSizeBytes;
        this.blockSizeBytes = builder.blockSizeBytes;
        this.blockRestartInterval = builder.blockRestartInterval;
        this.dataDir = builder.dataDir;
        this.numLevels = builder.numLevels;
        this.level0MaxFiles = builder.level0MaxFiles;
        this.levelMultiplier = builder.levelMultiplier;
    }

    public int memtableSizeBytes() {
        return memtableSizeBytes;
    }

    public int blockSizeBytes() {
        return blockSizeBytes;
    }

    public int blockRestartInterval() {
        return blockRestartInterval;
    }

    public Path dataDir() {
        return dataDir;
    }

    public int numLevels() {
        return numLevels;
    }

    public int level0MaxFiles() {
        return level0MaxFiles;
    }

    public int levelMultiplier() {
        return levelMultiplier;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private static final int DEFAULT_MEMTABLE_SIZE_BYTES = 64 * 1024 * 1024; // 64MB
        private static final int DEFAULT_BLOCK_SIZE_BYTES = 4 * 1024; // 4KB
        private static final int DEFAULT_BLOCK_RESTART_INTERVAL = 16;
        private static final int DEFAULT_NUM_LEVELS = 7;
        private static final int DEFAULT_LEVEL_0_MAX_FILES = 4;
        private static final int DEFAULT_LEVEL_MULTIPLIER = 10;

        private int memtableSizeBytes = DEFAULT_MEMTABLE_SIZE_BYTES;
        private int blockSizeBytes = DEFAULT_BLOCK_SIZE_BYTES;
        private int blockRestartInterval = DEFAULT_BLOCK_RESTART_INTERVAL;
        private Path dataDir = Paths.get("./data");
        private int numLevels = DEFAULT_NUM_LEVELS;
        private int level0MaxFiles = DEFAULT_LEVEL_0_MAX_FILES;
        private int levelMultiplier = DEFAULT_LEVEL_MULTIPLIER;

        public Builder memtableSizeBytes(int memtableSizeBytes) {
            if (memtableSizeBytes <= 0) {
                throw new IllegalArgumentException("memtableSizeBytes must be positive");
            }
            this.memtableSizeBytes = memtableSizeBytes;
            return this;
        }

        public Builder blockSizeBytes(int blockSizeBytes) {
            if (blockSizeBytes <= 0) {
                throw new IllegalArgumentException("blockSizeBytes must be positive");
            }
            this.blockSizeBytes = blockSizeBytes;
            return this;
        }

        public Builder blockRestartInterval(int blockRestartInterval) {
            if (blockRestartInterval < 1) {
                throw new IllegalArgumentException("blockRestartInterval must be >= 1");
            }
            this.blockRestartInterval = blockRestartInterval;
            return this;
        }

        public Builder dataDir(Path dataDir) {
            this.dataDir = Objects.requireNonNull(dataDir);
            return this;
        }

        public Builder dataDir(String dataDir) {
            this.dataDir = Paths.get(Objects.requireNonNull(dataDir));
            return this;
        }

        public Builder numLevels(int numLevels) {
            if (numLevels < 1) {
                throw new IllegalArgumentException("numLevels must be >= 1");
            }
            this.numLevels = numLevels;
            return this;
        }

        public Builder level0MaxFiles(int level0MaxFiles) {
            if (level0MaxFiles < 1) {
                throw new IllegalArgumentException("level0MaxFiles must be >= 1");
            }
            this.level0MaxFiles = level0MaxFiles;
            return this;
        }

        public Builder levelMultiplier(int levelMultiplier) {
            if (levelMultiplier < 2) {
                throw new IllegalArgumentException("levelMultiplier must be >= 2");
            }
            this.levelMultiplier = levelMultiplier;
            return this;
        }

        public LsmConfig build() {
            return new LsmConfig(this);
        }
    }
}
