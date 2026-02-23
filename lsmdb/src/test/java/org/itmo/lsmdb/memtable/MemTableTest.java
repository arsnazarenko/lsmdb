package org.itmo.lsmdb.memtable;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class MemTableTest {

    @Test
    void testPutAndGet() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), val("1"));
        memTable.put(key("b"), val("2"));

        assertArrayEquals(val("1"), memTable.get(key("a")));
        assertArrayEquals(val("2"), memTable.get(key("b")));
    }

    @Test
    void testPutOverwrites() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), val("1"));
        memTable.put(key("a"), val("2"));

        assertArrayEquals(val("2"), memTable.get(key("a")));
        assertEquals(1, memTable.size());
    }

    @Test
    void testGetNotFound() {
        MemTable memTable = new MemTable();
        assertNull(memTable.get(key("nonexistent")));
    }

    @Test
    void testDelete() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), val("1"));
        memTable.put(key("b"), val("2"));

        memTable.put(key("a"), new byte[0]);

        byte[] value = memTable.get(key("a"));
        assertNotNull(value);
        assertEquals(0, value.length);
        assertArrayEquals(val("2"), memTable.get(key("b")));
        assertEquals(2, memTable.size());
    }

    @Test
    void testDeleteNonExistent() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), new byte[0]);

        byte[] value = memTable.get(key("a"));
        assertNotNull(value);
        assertEquals(0, value.length);
        assertEquals(1, memTable.size());
        assertEquals(1, memTable.sizeBytes());
    }

    @Test
    void testSize() {
        MemTable memTable = new MemTable();
        assertEquals(0, memTable.size());

        memTable.put(key("a"), val("1"));
        assertEquals(1, memTable.size());

        memTable.put(key("b"), val("2"));
        assertEquals(2, memTable.size());

        memTable.put(key("a"), val("3"));
        assertEquals(2, memTable.size());
    }

    @Test
    void testSizeBytes() {
        MemTable memTable = new MemTable();
        assertEquals(0, memTable.sizeBytes());

        memTable.put(key("a"), val("1"));
        assertEquals(2, memTable.sizeBytes());

        memTable.put(key("b"), val("22"));
        assertEquals(5, memTable.sizeBytes());

        memTable.put(key("a"), val("333"));
        assertEquals(7, memTable.sizeBytes());
    }

    @Test
    void testIterator() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), val("1"));
        memTable.put(key("b"), val("2"));
        memTable.put(key("c"), val("3"));

        MemTableIterator iter = memTable.iterator();

        assertTrue(iter.hasNext());
        iter.next();
        assertArrayEquals(key("a"), iter.key());
        assertArrayEquals(val("1"), iter.value());

        assertTrue(iter.hasNext());
        iter.next();
        assertArrayEquals(key("b"), iter.key());
        assertArrayEquals(val("2"), iter.value());

        assertTrue(iter.hasNext());
        iter.next();
        assertArrayEquals(key("c"), iter.key());
        assertArrayEquals(val("3"), iter.value());

        assertFalse(iter.hasNext());
    }

    @Test
    void testIteratorSortedOrder() {
        MemTable memTable = new MemTable();
        memTable.put(key("c"), val("3"));
        memTable.put(key("a"), val("1"));
        memTable.put(key("b"), val("2"));

        MemTableIterator iter = memTable.iterator();

        iter.next();
        assertArrayEquals(key("a"), iter.key());

        iter.next();
        assertArrayEquals(key("b"), iter.key());

        iter.next();
        assertArrayEquals(key("c"), iter.key());
    }

    @Test
    void testIteratorWithDeletes() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), val("1"));
        memTable.put(key("b"), val("2"));
        memTable.put(key("a"), new byte[0]);

        MemTableIterator iter = memTable.iterator();

        assertTrue(iter.hasNext());
        iter.next();
        assertArrayEquals(key("a"), iter.key());
        assertEquals(0, iter.value().length);

        assertTrue(iter.hasNext());
        iter.next();
        assertArrayEquals(key("b"), iter.key());
        assertArrayEquals(val("2"), iter.value());
    }

    @Test
    void testIteratorNextWithoutHasNext() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), val("1"));

        MemTableIterator iter = memTable.iterator();
        iter.next();

        assertThrows(NoSuchElementException.class, iter::next);
    }

    @Test
    void testIteratorKeyBeforeNext() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), val("1"));

        MemTableIterator iter = memTable.iterator();

        assertThrows(IllegalStateException.class, iter::key);
        assertThrows(IllegalStateException.class, iter::value);
    }

    @Test
    void testBinaryKeys() {
        MemTable memTable = new MemTable();
        byte[] key1 = { 0x00, 0x01, 0x02, (byte) 0xFF };
        byte[] val1 = { 0x10, 0x20, 0x30 };
        byte[] key2 = { 0x00, 0x01, 0x02, (byte) 0xFE };
        byte[] val2 = { 0x40, 0x50, 0x60 };

        memTable.put(key1, val1);
        memTable.put(key2, val2);

        assertArrayEquals(val1, memTable.get(key1));
        assertArrayEquals(val2, memTable.get(key2));

        MemTableIterator iter = memTable.iterator();
        iter.next();
        assertArrayEquals(key2, iter.key());
        assertArrayEquals(val2, iter.value());

        iter.next();
        assertArrayEquals(key1, iter.key());
        assertArrayEquals(val1, iter.value());
    }

    @Test
    void testEmptyValues() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), new byte[0]);

        assertArrayEquals(new byte[0], memTable.get(key("a")));
    }

    @Test
    void testEmptyKeys() {
        MemTable memTable = new MemTable();
        memTable.put(new byte[0], val("value"));

        assertArrayEquals(val("value"), memTable.get(new byte[0]));
    }

    @Test
    void testNullKey() {
        MemTable memTable = new MemTable();
        assertThrows(IllegalArgumentException.class, () -> {
            memTable.put(null, val("1"));
        });
        assertThrows(IllegalArgumentException.class, () -> {
            memTable.get(null);
        });
    }

    @Test
    void testLargeData() {
        MemTable memTable = new MemTable();
        byte[] largeKey = new byte[1000];
        byte[] largeValue = new byte[10000];
        Arrays.fill(largeKey, (byte) 0x01);
        Arrays.fill(largeValue, (byte) 0x02);

        memTable.put(largeKey, largeValue);

        assertArrayEquals(largeValue, memTable.get(largeKey));
        assertEquals(11000, memTable.sizeBytes());
    }

    @Test
    void testMultipleOverwrites() {
        MemTable memTable = new MemTable();
        memTable.put(key("a"), val("1"));
        memTable.put(key("a"), val("22"));
        memTable.put(key("a"), val("333"));
        memTable.put(key("a"), val("4444"));

        assertArrayEquals(val("4444"), memTable.get(key("a")));
        assertEquals(1, memTable.size());
    }

    private byte[] key(String s) {
        return s.getBytes();
    }

    private byte[] val(String s) {
        return s.getBytes();
    }
}
