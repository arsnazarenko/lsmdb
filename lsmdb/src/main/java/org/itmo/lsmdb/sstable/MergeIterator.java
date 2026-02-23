package org.itmo.lsmdb.sstable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import org.itmo.lsmdb.util.Util;

public final class MergeIterator implements Iterator<SsTableEntry> {

    private final List<Iterator<SsTableEntry>> iterators;
    private SsTableEntry current;
    private int currentIndex;

    public MergeIterator(List<Iterator<SsTableEntry>> iterators) {
        this.iterators = new ArrayList<>(iterators);
        this.current = null;
        this.currentIndex = -1;
        findNext();
    }

    @Override
    public boolean hasNext() {
        return current != null;
    }

    @Override
    public SsTableEntry next() {
        if (current == null) {
            throw new NoSuchElementException();
        }
        SsTableEntry result = current;
        findNext();
        return result;
    }

    private void findNext() {
        current = null;
        currentIndex = -1;

        for (int i = 0; i < iterators.size(); i++) {
            Iterator<SsTableEntry> it = iterators.get(i);
            if (it.hasNext()) {
                SsTableEntry entry = it.next();
                if (current == null || Util.compareKeys(entry.key(), current.key()) < 0) {
                    current = entry;
                    currentIndex = i;
                }
            }
        }
    }
}
