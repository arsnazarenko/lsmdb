package org.itmo.lsmdb.level;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.sstable.SsTableReader;
import org.jspecify.annotations.Nullable;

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
        loadExistingSSTables();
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

    public List<SsTableReader> getAllSsTables() {
        List<SsTableReader> allTables = new ArrayList<>();
        for (CopyOnWriteArrayList<SsTableReader> level : levels) {
            allTables.addAll(level);
        }
        return allTables;
    }

    public void clearLevel(int level) {
        if (level < 0 || level >= config.numLevels()) {
            throw new IllegalArgumentException("Invalid level: " + level);
        }
        levels.get(level).clear();
    }

    public void clearAllLevels() {
        for (CopyOnWriteArrayList<SsTableReader> level : levels) {
            level.clear();
        }
    }

    public void removeSsTable(int level, SsTableReader reader) {
        if (level < 0 || level >= config.numLevels()) {
            throw new IllegalArgumentException("Invalid level: " + level);
        }
        levels.get(level).remove(reader);
    }

    public int findLevel(SsTableReader reader) {
        for (int i = 0; i < levels.size(); i++) {
            if (levels.get(i).contains(reader)) {
                return i;
            }
        }
        return -1;
    }

    public Path getSsTablePath(SsTableReader reader) {
        return reader.getFilePath();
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

    int @Nullable [] parseSsTableFilename(String filename) {
        if (filename == null || filename.length() < 15) {
            return null;
        }

        if (!filename.endsWith(".sst")) {
            return null;
        }

        String baseName = filename.substring(0, filename.length() - 4);
        int underscoreIndex = baseName.lastIndexOf('_');
        if (underscoreIndex == -1 || underscoreIndex != 6) {
            return null;
        }

        String levelStr = baseName.substring(0, 6);
        String idStr = baseName.substring(7);

        if (levelStr.length() != 6 || idStr.length() != 6) {
            return null;
        }

        try {
            int level = Integer.parseInt(levelStr);
            int fileId = Integer.parseInt(idStr);
            return new int[] { level, fileId };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void loadExistingSSTables() {
        try {
            if (!Files.exists(config.dataDir())) {
                return;
            }

            try (Stream<Path> paths = Files.list(config.dataDir())) {
                List<Path> sstFiles = new ArrayList<>();

                paths.filter(p -> p.toString().endsWith(".sst"))
                      .sorted()
                      .forEach(sstFiles::add);

                int maxFileId = 0;

                for (Path file : sstFiles) {
                    String filename = file.getFileName().toString();
                    int[] parsed = parseSsTableFilename(filename);

                    if (parsed != null) {
                        int level = parsed[0];
                        int fileId = parsed[1];

                        if (level >= 0 && level < config.numLevels()) {
                            try {
                                SsTableReader reader = SsTableReader.open(file);
                                levels.get(level).add(reader);

                                if (fileId > maxFileId) {
                                    maxFileId = fileId;
                                }
                            } catch (IOException e) {
                                System.err.println("Failed to load SSTable: " + file + " - " + e.getMessage());
                            }
                        }
                    }
                }

                fileIdGenerator.set(maxFileId);
            }
        } catch (IOException e) {
            System.err.println("Failed to list SSTable directory: " + e.getMessage());
        }
    }
}
