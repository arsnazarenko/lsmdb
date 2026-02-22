package org.itmo.lsmdb.memtable;

final class Tombstone {
    static final Tombstone INSTANCE = new Tombstone();

    private Tombstone() {
    }
}
