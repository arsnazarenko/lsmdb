package org.itmo.lsmdb.level;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.sstable.SsTableReader;

public final class LevelManager {

    private final LsmConfig config;
    private final AtomicInteger fileIdGenerator;
    private final List<CopyOnWriteArrayList<SsTableReader>> levels;

    public LevelManager(LsmConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("config cannot be null");
        }
        this.config = config;
        this.fileIdGenerator = new AtomicInteger(0);
        this.levels = new ArrayList<>();

        for (int i = 0; i < config.numLevels(); i++) {
            levels.add(new CopyOnWriteArrayList<>());
        }

        ensureDataDirExists();
    }

    public Path createSsTablePath(int level) {
        if (level < 0 || level >= config.numLevels()) {
            throw new IllegalArgumentException("Invalid level: " + level);
        }

        int fileId = fileIdGenerator.incrementAndGet();
        String filename = String.format("%06d_%06d.sst", level, fileId);
        return config.dataDir().resolve(filename);
    }

    public void addSsTable(int level, SsTableReader reader) {
        if (level < 0 || level >= config.numLevels()) {
            throw new IllegalArgumentException("Invalid level: " + level);
        }
        if (reader == null) {
            throw new IllegalArgumentException("reader cannot be null");
        }

        levels.get(level).add(reader);
    }

    public List<SsTableReader> getSsTables(int level) {
        if (level < 0 || level >= config.numLevels()) {
            throw new IllegalArgumentException("Invalid level: " + level);
        }

        return Collections.unmodifiableList(levels.get(level));
    }

    public int getLevelSize(int level) {
        if (level < 0 || level >= config.numLevels()) {
            throw new IllegalArgumentException("Invalid level: " + level);
        }

        return levels.get(level).size();
    }

    public void close() throws IOException {
        IOException firstException = null;

        for (List<SsTableReader> levelReaders : levels) {
            for (SsTableReader reader : levelReaders) {
                try {
                    reader.close();
                } catch (IOException e) {
                    if (firstException == null) {
                        firstException = e;
                    }
                }
            }
        }

        if (firstException != null) {
            throw firstException;
        }
    }

    private void ensureDataDirExists() {
        try {
            Files.createDirectories(config.dataDir());
        } catch (IOException e) {
            throw new RuntimeException("Failed to create data directory: " + config.dataDir(), e);
        }
    }
}
