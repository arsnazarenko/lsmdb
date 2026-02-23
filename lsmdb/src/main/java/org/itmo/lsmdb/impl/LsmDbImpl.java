package org.itmo.lsmdb.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.LsmDb;
import org.itmo.lsmdb.level.LevelManager;
import org.itmo.lsmdb.memtable.MemTable;
import org.itmo.lsmdb.memtable.MemTableIterator;
import org.itmo.lsmdb.sstable.SsTableEntry;
import org.itmo.lsmdb.sstable.SsTableReader;
import org.itmo.lsmdb.sstable.SsTableWriter;
import org.itmo.lsmdb.util.Util;
import org.jspecify.annotations.Nullable;

public final class LsmDbImpl implements LsmDb {

    private final LsmConfig config;
    private final LevelManager levelManager;
    private final Object flushLock = new Object();

    private volatile MemTable memTable;
    private volatile boolean closed = false;

    public LsmDbImpl(LsmConfig config) {
        this.config = Objects.requireNonNull(config, "config cannot be null");
        this.levelManager = new LevelManager(config);
        this.memTable = new MemTable();
    }

    private void ensureNotClosed() {
        if (closed) {
            throw new IllegalStateException("Database is closed");
        }
    }

    @Override
    public void put(byte[] key, byte[] value) {
        ensureNotClosed();
        Objects.requireNonNull(key, "key cannot be null");
        if (key.length == 0) {
            throw new IllegalArgumentException("key cannot be empty");
        }
        internalPut(key, value);
    }

    @Override
    public void delete(byte[] key) {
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
        ensureNotClosed();
        Objects.requireNonNull(key);
        if (key.length == 0) {
            throw new IllegalArgumentException("key cannot be empty");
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
        ensureNotClosed();
        synchronized (flushLock) {
            try {
                List<SsTableReader> allTables = levelManager.getAllSsTables();
                if (allTables.isEmpty()) {
                    return;
                }

                TreeMap<byte[], byte[]> mergedData = new TreeMap<>(Util::compareKeys);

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
                        Files.delete(reader.getFilePath());
                        reader.close();
                    } catch (IOException e) {
                        throw new RuntimeException("Failed to delete SSTable during compaction", e);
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
            if (memTable.size() > 0) {
                flushMemTable(memTable);
            }

            levelManager.close();
            closed = true;
        }
    }

    private void triggerFlush() {
        synchronized (flushLock) {
            // if (memTable.sizeBytes() < config.memtableSizeBytes()) {
            // return;
            // }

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
