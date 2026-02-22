package org.itmo.lsmdb.memtable;

import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;

public final class MemTable {

    private final ConcurrentSkipListMap<byte[], Object> map;
    private final AtomicLong sizeBytes;

    public MemTable() {
        this.map = new ConcurrentSkipListMap<>(this::compareKeys);
        this.sizeBytes = new AtomicLong(0);
    }

    public void put(byte[] key, byte @Nullable [] value) {
        if (key == null) {
            throw new IllegalArgumentException("key cannot be null");
        }

        Object actualValue = (value != null) ? value.clone() : Tombstone.INSTANCE;
        Object oldValue = map.put(key.clone(), actualValue);
        updateSize(key, value, oldValue);
    }

    public byte @Nullable [] get(byte[] key) {
        if (key == null) {
            throw new IllegalArgumentException("key cannot be null");
        }
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        if (value == Tombstone.INSTANCE) {
            return null;
        }
        return ((byte[]) value).clone();
    }

    public void delete(byte[] key) {
        put(key, null);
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

    private void updateSize(byte[] key, byte @Nullable [] value, Object oldValue) {
        long delta = key.length;
        if (value != null) {
            delta += value.length;
        }
        if (oldValue != null && oldValue != Tombstone.INSTANCE) {
            delta -= key.length;
            delta -= ((byte[]) oldValue).length;
        } else if (oldValue != null) {
            delta -= key.length;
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
