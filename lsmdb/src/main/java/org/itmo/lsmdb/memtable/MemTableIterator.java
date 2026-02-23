package org.itmo.lsmdb.memtable;

import java.util.Iterator;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import org.jspecify.annotations.Nullable;

public final class MemTableIterator {

    private final Iterator<Entry<byte[], byte[]>> iterator;
    private @Nullable Entry<byte[], byte[]> current;

    MemTableIterator(Iterator<Entry<byte[], byte[]>> iterator) {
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

    public byte[] value() {
        if (current == null) {
            throw new IllegalStateException("Iterator not positioned");
        }
        return current.getValue();
    }

    public void next() {
        if (!iterator.hasNext()) {
            throw new NoSuchElementException("No more entries");
        }
        current = iterator.next();
    }
}
