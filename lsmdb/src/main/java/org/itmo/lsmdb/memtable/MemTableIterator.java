package org.itmo.lsmdb.memtable;

import java.util.Iterator;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import org.jspecify.annotations.Nullable;

public final class MemTableIterator {

    private final Iterator<Entry<byte[], Object>> iterator;
    private @Nullable Entry<byte[], Object> current;

    MemTableIterator(Iterator<Entry<byte[], Object>> iterator) {
        this.iterator = iterator;
        this.current = null;
    }

    public boolean hasNext() {
        return iterator.hasNext();
    }

    public byte[] key() {
        if (current == null) {
            throw new IllegalStateException("Iterator not positioned");
        }
        return current.getKey();
    }

    public byte @Nullable [] value() {
        if (current == null) {
            throw new IllegalStateException("Iterator not positioned");
        }
        Object value = current.getValue();
        if (value == Tombstone.INSTANCE) {
            return null;
        }
        return (byte[]) value;
    }

    public void next() {
        if (!iterator.hasNext()) {
            throw new NoSuchElementException("No more entries");
        }
        current = iterator.next();
    }
}
