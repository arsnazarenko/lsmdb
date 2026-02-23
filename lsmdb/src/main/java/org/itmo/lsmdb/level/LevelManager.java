package org.itmo.lsmdb.level;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.sstable.SsTableReader;

public final class LevelManager {

    private final LsmConfig config;
    private final AtomicInteger fileIdGenerator;
    private final List<CopyOnWriteArrayList<SsTableReader>> levels;

    public LevelManager(LsmConfig config) {
        Objects.requireNonNull(config, "config cannot be null");
        this.config = config;
        this.fileIdGenerator = new AtomicInteger(0);
        this.levels = new ArrayList<>();

        for (int i = 0; i < config.numLevels(); i++) {
            levels.add(new CopyOnWriteArrayList<>());
        }

        try {
            ensureDataDirExists();
            loadExistingSSTables();
        } catch (IOException e) {
            throw new RuntimeException("Error while open db directory", e);
        }
    }

    private void validateLevel(int level) {
        if (level < 0 || level >= config.numLevels()) {
            throw new IllegalArgumentException("Invalid level: " + level);
        }
    }

    public Path createSsTablePath(int level) {
        validateLevel(level);
        int fileId = fileIdGenerator.incrementAndGet();
        String filename = String.format("%06d_%06d.sst", level, fileId);
        return config.dataDir().resolve(filename);
    }

    public void addSsTable(int level, SsTableReader reader) {
        validateLevel(level);
        levels.get(level).add(reader);
    }

    public List<SsTableReader> getSsTables(int level) {
        validateLevel(level);
        return Collections.unmodifiableList(levels.get(level));
    }

    public int getLevelSize(int level) {
        validateLevel(level);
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
        validateLevel(level);
        levels.get(level).clear();
    }

    public void clearAllLevels() {
        for (CopyOnWriteArrayList<SsTableReader> level : levels) {
            level.clear();
        }
    }

    public void removeSsTable(int level, SsTableReader reader) {
        validateLevel(level);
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
        IOException closeException = null;

        for (List<SsTableReader> levelReaders : levels) {
            for (SsTableReader reader : levelReaders) {
                try {
                    reader.close();
                } catch (IOException e) {
                    if (closeException == null) {
                        closeException = e;
                    }
                }
            }
        }

        if (closeException != null) {
            throw closeException;
        }
    }

    private void ensureDataDirExists() throws IOException {
        Files.createDirectories(config.dataDir());
    }

    int[] parseSsTableFilename(String filename) {
        if (filename.length() < 15) {
            throw new IllegalStateException("invalid sst filename len");
        }

        if (!filename.endsWith(".sst")) {
            throw new IllegalStateException("invalid sst file filename");
        }

        String baseName = filename.substring(0, filename.length() - 4);
        int underscoreIndex = baseName.lastIndexOf('_');
        if (underscoreIndex == -1 || underscoreIndex != 6) {
            throw new IllegalStateException("invalid sst file filename");
        }

        String levelStr = baseName.substring(0, 6);
        String idStr = baseName.substring(7);

        if (levelStr.length() != 6 || idStr.length() != 6) {
            throw new IllegalStateException("invalid sst file filename");
        }

        try {
            int level = Integer.parseInt(levelStr);
            int fileId = Integer.parseInt(idStr);
            return new int[] { level, fileId };
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Parse sst file level and fileId error", e);
        }
    }

    private void loadExistingSSTables() throws IOException {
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

                int level = parsed[0];
                int fileId = parsed[1];

                if (level >= 0 && level < config.numLevels()) {
                    SsTableReader reader = SsTableReader.open(file);
                    levels.get(level).add(reader);

                    if (fileId > maxFileId) {
                        maxFileId = fileId;
                    }
                }
            }
            fileIdGenerator.set(maxFileId);
        }
    }
}
