package org.itmo.lsmdb.memtable;

import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;

public final class MemTable {

    private final ConcurrentSkipListMap<byte[], byte[]> map;
    private final AtomicLong sizeBytes;

    public MemTable() {
        this.map = new ConcurrentSkipListMap<>(this::compareKeys);
        this.sizeBytes = new AtomicLong(0);
    }

    public void put(byte[] key, byte[] value) {
        if (key == null) {
            throw new IllegalArgumentException("key cannot be null");
        }
        if (value == null) {
            throw new IllegalArgumentException("value cannot be null");
        }

        byte[] oldValue = map.put(key.clone(), value.clone());
        updateSize(key, value, oldValue);
    }

    public byte @Nullable [] get(byte[] key) {
        if (key == null) {
            throw new IllegalArgumentException("key cannot be null");
        }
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
        long delta = (long) key.length + value.length;
        if (oldValue != null) {
            delta -= key.length;
            delta -= oldValue.length;
        }
        sizeBytes.addAndGet(delta);
    }

    private int compareKeys(byte[] a, byte[] b) {
        int minLen = Math.min(a.length, b.length);
        for (int i = 0; i < minLen; i++) {
            int cmp = (a[i] & 0xFF) - (b[i] & 0xFF);
            if (cmp != 0) {
                return cmp;
            }
        }
        return a.length - b.length;
    }
}
