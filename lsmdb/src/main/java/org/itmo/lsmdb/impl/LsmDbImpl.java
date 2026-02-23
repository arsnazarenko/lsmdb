package org.itmo.lsmdb.impl;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.TreeMap;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.LsmDb;
import org.itmo.lsmdb.level.LevelManager;
import org.itmo.lsmdb.memtable.MemTable;
import org.itmo.lsmdb.memtable.MemTableIterator;
import org.itmo.lsmdb.sstable.SsTableEntry;
import org.itmo.lsmdb.sstable.SsTableReader;
import org.itmo.lsmdb.sstable.SsTableWriter;
import org.jspecify.annotations.Nullable;

public final class LsmDbImpl implements LsmDb {

    private final LsmConfig config;
    private final LevelManager levelManager;
    private final Object flushLock = new Object();

    private volatile MemTable memTable;
    private volatile boolean closed = false;

    public LsmDbImpl(LsmConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("config cannot be null");
        }
        this.config = config;
        this.levelManager = new LevelManager(config);
        this.memTable = new MemTable();
    }

    @Override
    public void put(byte[] key, byte[] value) {
        if (closed) {
            throw new IllegalStateException("Database is closed");
        }
        if (key == null || key.length == 0) {
            throw new IllegalArgumentException("key cannot be null or empty");
        }
        if (value == null || value.length == 0) {
            throw new IllegalArgumentException("value cannot be null or empty");
        }

        internalPut(key, value);
    }

    @Override
    public void delete(byte[] key) {
        if (closed) {
            throw new IllegalStateException("Database is closed");
        }
        if (key == null || key.length == 0) {
            throw new IllegalArgumentException("key cannot be null or empty");
        }

        internalPut(key, new byte[0]);
    }

    private void internalPut(byte[] key, byte[] value) {
        memTable.put(key.clone(), value);

        if (memTable.sizeBytes() >= config.memtableSizeBytes()) {
            triggerFlush();
        }
    }

    @Override
    public byte @Nullable [] get(byte[] key) {
        if (closed) {
            throw new IllegalStateException("Database is closed");
        }
        if (key == null || key.length == 0) {
            throw new IllegalArgumentException("key cannot be null or empty");
        }

        byte[] value = memTable.get(key);
        if (value != null) {
            if (value.length == 0) {
                return null;
            }
            return value;
        }

        List<SsTableReader> l0Tables = levelManager.getSsTables(0);
        for (int i = l0Tables.size() - 1; i >= 0; i--) {
            SsTableReader reader = l0Tables.get(i);
            try {
                value = reader.get(key);
                if (value != null) {
                    if (value.length == 0) {
                        return null;
                    }
                    return value;
                }
            } catch (IOException e) {
                throw new RuntimeException("Failed to read from SSTable", e);
            }
        }

        return null;
    }

    @Override
    public void compact() {
        if (closed) {
            throw new IllegalStateException("Database is closed");
        }

        synchronized (flushLock) {
            try {
                List<SsTableReader> allTables = levelManager.getAllSsTables();
                if (allTables.isEmpty()) {
                    return;
                }

                TreeMap<byte[], byte[]> mergedData = new TreeMap<>(
                    (a, b) -> {
                        int minLen = Math.min(a.length, b.length);
                        for (int i = 0; i < minLen; i++) {
                            int cmp = (a[i] & 0xFF) - (b[i] & 0xFF);
                            if (cmp != 0) {
                                return cmp;
                            }
                        }
                        return a.length - b.length;
                    }
                );

                for (SsTableReader reader : allTables) {
                    try {
                        Iterator<SsTableEntry> iterator = reader.iterator();
                        while (iterator.hasNext()) {
                            SsTableEntry entry = iterator.next();
                            byte[] key = entry.key();
                            byte[] value = entry.value();

                            if (entry.isTombstone()) {
                                mergedData.remove(key);
                            } else {
                                mergedData.put(key.clone(), value.clone());
                            }
                        }
                    } catch (IOException e) {
                        throw new RuntimeException("Failed to read SSTable during compaction", e);
                    }
                }

                for (SsTableReader reader : allTables) {
                    try {
                        int level = levelManager.findLevel(reader);
                        if (level >= 0) {
                            levelManager.removeSsTable(level, reader);
                        }
                        java.nio.file.Files.delete(reader.getFilePath());
                        reader.close();
                    } catch (IOException e) {
                        System.err.println("Failed to delete old SSTable: " + e.getMessage());
                    }
                }

                if (!mergedData.isEmpty()) {
                    Path sstPath = levelManager.createSsTablePath(0);

                    try (SsTableWriter writer = SsTableWriter.create(sstPath, config)) {
                        for (java.util.Map.Entry<byte[], byte[]> entry : mergedData.entrySet()) {
                            writer.add(entry.getKey(), entry.getValue());
                        }
                    }

                    SsTableReader newReader = SsTableReader.open(sstPath);
                    levelManager.addSsTable(0, newReader);
                }

            } catch (IOException e) {
                throw new RuntimeException("Compaction failed", e);
            }
        }
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }

        synchronized (flushLock) {
            if (closed) {
                return;
            }

            if (memTable.size() > 0) {
                flushMemTable(memTable);
            }

            levelManager.close();
            closed = true;
        }
    }

    private void triggerFlush() {
        synchronized (flushLock) {
            if (memTable.sizeBytes() < config.memtableSizeBytes()) {
                return;
            }

            MemTable oldMemTable = memTable;
            memTable = new MemTable();

            flushMemTable(oldMemTable);
        }
    }

    private void flushMemTable(MemTable tableToFlush) {
        if (tableToFlush.size() == 0) {
            return;
        }

        try {
            Path sstPath = levelManager.createSsTablePath(0);

            try (SsTableWriter writer = SsTableWriter.create(sstPath, config)) {
                MemTableIterator iterator = tableToFlush.iterator();
                while (iterator.hasNext()) {
                    iterator.next();
                    byte[] key = iterator.key();
                    byte[] value = iterator.value();

                    writer.add(key, value != null ? value : new byte[0]);
                }
            }

            SsTableReader reader = SsTableReader.open(sstPath);
            levelManager.addSsTable(0, reader);

        } catch (IOException e) {
            throw new RuntimeException("Failed to flush memtable to SSTable", e);
        }
    }
}
