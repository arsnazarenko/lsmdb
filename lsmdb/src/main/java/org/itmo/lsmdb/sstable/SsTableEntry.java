package org.itmo.lsmdb.sstable;

import java.util.Objects;

public final class SsTableEntry {

    private final byte[] key;
    private final byte[] value;

    public SsTableEntry(byte[] key, byte[] value) {
        this.key = Objects.requireNonNull(key);
        this.value = Objects.requireNonNull(value);
    }

    public byte[] key() {
        return key;
    }

    public byte[] value() {
        return value;
    }

    public boolean isTombstone() {
        return value.length == 0;
    }
}
