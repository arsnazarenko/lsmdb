package org.itmo.lsmdb.memtable;

import java.util.Objects;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;
import org.itmo.lsmdb.util.Util;
import org.jspecify.annotations.Nullable;

public final class MemTable {

    private final ConcurrentSkipListMap<byte[], byte[]> map;
    private final AtomicLong sizeBytes;

    public MemTable() {
        this.map = new ConcurrentSkipListMap<>(Util::compareKeys);
        this.sizeBytes = new AtomicLong(0);
    }

    public void put(byte[] key, byte[] value) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(value, "value cannot be null");

        byte[] oldValue = map.put(key.clone(), value.clone());
        updateSize(key, value, oldValue);
    }

    public byte @Nullable [] get(byte[] key) {
        Objects.requireNonNull(key, "key cannot be null");
        byte[] value = map.get(key);
        if (value == null) {
            return null;
        }
        return value.clone();
    }

    public int size() {
        return map.size();
    }

    public long sizeBytes() {
        return sizeBytes.get();
    }

    public MemTableIterator iterator() {
        return new MemTableIterator(map.entrySet().iterator());
    }

    private void updateSize(byte[] key, byte[] value, byte[] oldValue) {
        long delta = (long) key.length + value.length - (oldValue == null ? 0 : key.length + oldValue.length);
        sizeBytes.addAndGet(delta);
    }
}
