package org.itmo.lsmdb.sstable;

import java.util.Iterator;

public final class BlockToEntryIterator implements Iterator<SsTableEntry> {

    private final BlockIterator blockIterator;

    public BlockToEntryIterator(BlockIterator blockIterator) {
        this.blockIterator = blockIterator;
    }

    @Override
    public boolean hasNext() {
        return blockIterator.valid();
    }

    @Override
    public SsTableEntry next() {
        SsTableEntry entry = new SsTableEntry(
            blockIterator.key(),
            blockIterator.value()
        );
        blockIterator.next();
        return entry;
    }
}
