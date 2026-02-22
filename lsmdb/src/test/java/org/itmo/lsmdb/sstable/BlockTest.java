package org.itmo.lsmdb.sstable;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class BlockTest {

    @Test
    void testBlockBuilderBasicAdd() {
        BlockBuilder builder = new BlockBuilder(16);
        builder.add(key("a"), val("1"));
        builder.add(key("b"), val("2"));
        builder.add(key("c"), val("3"));

        byte[] block = builder.finish();
        assertNotNull(block);
        assertTrue(block.length > 0);
    }

    @Test
    void testBlockIteratorBasicIteration() {
        BlockBuilder builder = new BlockBuilder(16);
        builder.add(key("apple"), val("1"));
        builder.add(key("bottom"), val("2"));
        builder.add(key("cherry"), val("3"));
        builder.add(key("dendy"), val("4"));
        builder.add(key("firefox"), val("5"));

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertEquals("apple", new String(iter.key()));
        assertEquals("1", new String(iter.value()));

        iter.next();
        assertEquals("bottom", new String(iter.key()));
        assertEquals("2", new String(iter.value()));

        iter.next();
        assertEquals("cherry", new String(iter.key()));
        assertEquals("3", new String(iter.value()));

        iter.next();
        assertEquals("dendy", new String(iter.key()));
        assertEquals("4", new String(iter.value()));

        iter.next();
        assertEquals("firefox", new String(iter.key()));
        assertEquals("5", new String(iter.value()));

        assertFalse(iter.next());

    }

    @Test
    void testPrefixCompression() {
        BlockBuilder builder = new BlockBuilder(16);
        builder.add(key("apple"), val("1"));
        builder.add(key("apples"), val("2"));
        builder.add(key("application"), val("3"));
        builder.add(key("banana"), val("4"));

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertEquals("apple", new String(iter.key()));
        assertEquals("1", new String(iter.value()));

        iter.next();
        assertEquals("apples", new String(iter.key()));
        assertEquals("2", new String(iter.value()));

        iter.next();
        assertEquals("application", new String(iter.key()));
        assertEquals("3", new String(iter.value()));

        iter.next();
        assertEquals("banana", new String(iter.key()));
        assertEquals("4", new String(iter.value()));
    }

    @Test
    void testRestartPoints() {
        BlockBuilder builder = new BlockBuilder(2);
        builder.add(key("a"), val("1"));
        builder.add(key("b"), val("2"));
        builder.add(key("c"), val("3"));
        builder.add(key("d"), val("4"));

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertEquals("a", new String(iter.key()));

        iter.next();
        assertEquals("b", new String(iter.key()));

        iter.next();
        assertEquals("c", new String(iter.key()));

        iter.next();
        assertEquals("d", new String(iter.key()));
    }

    @Test
    void testSeek() {
        BlockBuilder builder = new BlockBuilder(16);
        builder.add(key("apple"), val("1"));
        builder.add(key("banana"), val("2"));
        builder.add(key("cherry"), val("3"));
        builder.add(key("date"), val("4"));
        builder.add(key("elder"), val("5"));

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seek(key("banana"));
        assertTrue(iter.valid());
        assertEquals("banana", new String(iter.key()));

        iter.seek(key("cherry"));
        assertEquals("cherry", new String(iter.key()));

        iter.seek(key("blue"));
        assertEquals("cherry", new String(iter.key()));

        iter.seek(key("zzz"));
        assertFalse(iter.valid());

        iter.seek(key("aaa"));
        assertTrue(iter.valid());
        assertEquals("apple", new String(iter.key()));
    }

    @Test
    void testSeekToLast() {
        BlockBuilder builder = new BlockBuilder(16);
        builder.add(key("a"), val("1"));
        builder.add(key("b"), val("2"));
        builder.add(key("c"), val("3"));

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToLast();
        assertTrue(iter.valid());
        assertEquals("c", new String(iter.key()));
        assertEquals("3", new String(iter.value()));
    }

    @Test
    void testLargeValues() {
        BlockBuilder builder = new BlockBuilder(16);
        byte[] largeValue = new byte[1000];
        Arrays.fill(largeValue, (byte) 0x42);

        builder.add(key("large"), largeValue);
        builder.add(key("small"), val("tiny"));

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertArrayEquals(largeValue, iter.value());

        iter.next();
        assertEquals("tiny", new String(iter.value()));
    }

    @Test
    void testEmptyBlock() {
        BlockBuilder builder = new BlockBuilder(16);
        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertFalse(iter.valid());
    }

    @Test
    void testSingleEntry() {
        BlockBuilder builder = new BlockBuilder(16);
        builder.add(key("only"), val("one"));

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertTrue(iter.valid());
        assertEquals("only", new String(iter.key()));

        assertFalse(iter.next());
    }

    @Test
    void testCurrentSizeEstimate() {
        BlockBuilder builder = new BlockBuilder(16);
        int initialEstimate = builder.currentSizeEstimate();

        builder.add(key("a"), val("1"));
        int estimate1 = builder.currentSizeEstimate();
        assertTrue(estimate1 > initialEstimate);

        builder.add(key("b"), val("2"));
        int estimate2 = builder.currentSizeEstimate();
        assertTrue(estimate2 > estimate1);

        byte[] block = builder.finish();
        int finalEstimate = builder.currentSizeEstimate();
        assertEquals(block.length, finalEstimate,
                "Block size " + block.length + " != estimate " + finalEstimate);
    }

    @Test
    void testBlockBuilderReset() {
        BlockBuilder builder = new BlockBuilder(16);
        builder.add(key("a"), val("1"));
        builder.add(key("b"), val("2"));

        int _ = builder.currentSizeEstimate();
        builder.reset();

        assertEquals(4, builder.currentSizeEstimate());
        builder.add(key("c"), val("3"));
        byte[] block = builder.finish();

        BlockIterator iter = new BlockIterator(block);
        iter.seekToFirst();
        assertEquals("c", new String(iter.key()));
    }

    @Test
    void testRestartIntervalOfOne() {
        BlockBuilder builder = new BlockBuilder(1);
        builder.add(key("a"), val("1"));
        builder.add(key("b"), val("2"));
        builder.add(key("c"), val("3"));

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertTrue(iter.valid());

        while (iter.valid()) {
            iter.next();
        }
    }

    @Test
    void testInvalidBlockBuilderUsage() {
        BlockBuilder builder = new BlockBuilder(16);

        assertThrows(IllegalArgumentException.class, () -> {
            new BlockBuilder(0);
        });

        assertThrows(IllegalArgumentException.class, () -> {
            new BlockBuilder(-1);
        });

        assertThrows(IllegalArgumentException.class, () -> {
            builder.add(null, val("1"));
        });

        assertThrows(IllegalArgumentException.class, () -> {
            builder.add(key("a"), null);
        });

        builder.finish();
        assertThrows(IllegalStateException.class, () -> {
            builder.add(key("a"), val("1"));
        });

        assertThrows(IllegalStateException.class, () -> {
            builder.finish();
        });
    }

    @Test
    void testBinaryKeys() {
        BlockBuilder builder = new BlockBuilder(16);
        byte[] key1 = { 0x00, 0x01, 0x02, (byte) 0xFF };
        byte[] val1 = { 0x10, 0x20, 0x30 };
        byte[] key2 = { 0x00, 0x01, 0x02, (byte) 0xFE };
        byte[] val2 = { 0x40, 0x50, 0x60 };

        builder.add(key2, val2);
        builder.add(key1, val1);

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertArrayEquals(key2, iter.key());
        assertArrayEquals(val2, iter.value());

        iter.next();
        assertArrayEquals(key1, iter.key());
        assertArrayEquals(val1, iter.value());
    }

    @Test
    void testZeroLengthKeysAndValues() {
        BlockBuilder builder = new BlockBuilder(16);
        builder.add(new byte[0], val("empty_key"));
        builder.add(key("empty_val"), new byte[0]);
        builder.add(new byte[0], new byte[0]);

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        assertEquals(0, iter.key().length);
        assertEquals("empty_key", new String(iter.value()));

        iter.next();
        assertEquals("empty_val", new String(iter.key()));
        assertEquals(0, iter.value().length);

        iter.next();
        assertEquals(0, iter.key().length);
        assertEquals(0, iter.value().length);
    }

    @Test
    void testLargeBlockWithManyEntries() {
        BlockBuilder builder = new BlockBuilder(16);
        int numEntries = 1000;

        for (int i = 0; i < numEntries; i++) {
            builder.add(key("key_" + i), val("value_" + i));
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        int count = 0;
        iter.seekToFirst();
        while (iter.valid()) {
            String expectedKey = "key_" + count;
            String expectedValue = "value_" + count;
            assertEquals(expectedKey, new String(iter.key()));
            assertEquals(expectedValue, new String(iter.value()));
            count++;
            iter.next();
        }
        assertEquals(numEntries, count);
    }

    @Test
    void testKeysWithNoCommonPrefix() {
        BlockBuilder builder = new BlockBuilder(16);
        String[] keys = { "apple", "zebra", "banana", "cherry", "delta" };
        String[] values = { "1", "2", "3", "4", "5" };

        for (int i = 0; i < keys.length; i++) {
            builder.add(key(keys[i]), val(values[i]));
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        int count = 0;
        while (iter.valid()) {
            assertEquals(keys[count], new String(iter.key()));
            assertEquals(values[count], new String(iter.value()));
            count++;
            iter.next();
        }
        assertEquals(keys.length, count);
    }

    @Test
    void testKeysWithLongCommonPrefix() {
        BlockBuilder builder = new BlockBuilder(16);
        String prefix = "very_long_common_prefix_";
        String[] suffixes = { "a", "ab", "abc", "abcd", "abcde" };

        for (String suffix : suffixes) {
            builder.add(key(prefix + suffix), val("value_" + suffix));
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        int count = 0;
        iter.seekToFirst();
        while (iter.valid()) {
            String expectedKey = prefix + suffixes[count];
            String expectedValue = "value_" + suffixes[count];
            assertEquals(expectedKey, new String(iter.key()));
            assertEquals(expectedValue, new String(iter.value()));
            count++;
            iter.next();
        }
        assertEquals(suffixes.length, count);
    }

    @Test
    void testLargeKeysAndValues() {
        BlockBuilder builder = new BlockBuilder(16);
        int numEntries = 100;
        byte[] largeKey = new byte[1024];
        byte[] largeValue = new byte[1024];

        for (int i = 0; i < numEntries; i++) {
            Arrays.fill(largeKey, (byte) (i % 256));
            Arrays.fill(largeValue, (byte) ((i + 128) % 256));
            builder.add(largeKey.clone(), largeValue.clone());
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        int count = 0;
        iter.seekToFirst();
        while (iter.valid()) {
            Arrays.fill(largeKey, (byte) (count % 256));
            Arrays.fill(largeValue, (byte) ((count + 128) % 256));
            assertArrayEquals(largeKey, iter.key());
            assertArrayEquals(largeValue, iter.value());
            count++;
            iter.next();
        }
        assertEquals(numEntries, count);
    }

    @Test
    void testBinaryKeysWithVariousPatterns() {
        BlockBuilder builder = new BlockBuilder(16);
        int numEntries = 200;

        for (int i = 0; i < numEntries; i++) {
            byte[] key = new byte[8];
            byte[] value = new byte[4];
            for (int j = 0; j < key.length; j++) {
                key[j] = (byte) ((i >> (j * 4)) & 0xFF);
            }
            for (int j = 0; j < value.length; j++) {
                value[j] = (byte) ((i >> (j * 8)) & 0xFF);
            }
            builder.add(key, value);
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        int count = 0;
        iter.seekToFirst();
        while (iter.valid()) {
            byte[] expectedKey = new byte[8];
            byte[] expectedValue = new byte[4];
            for (int j = 0; j < expectedKey.length; j++) {
                expectedKey[j] = (byte) ((count >> (j * 4)) & 0xFF);
            }
            for (int j = 0; j < expectedValue.length; j++) {
                expectedValue[j] = (byte) ((count >> (j * 8)) & 0xFF);
            }
            assertArrayEquals(expectedKey, iter.key());
            assertArrayEquals(expectedValue, iter.value());
            count++;
            iter.next();
        }
        assertEquals(numEntries, count);
    }

    @Test
    void testBlockWithManyRestarts() {
        BlockBuilder builder = new BlockBuilder(1);
        int numEntries = 100;

        for (int i = 0; i < numEntries; i++) {
            builder.add(key("key_" + i), val("val_" + i));
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        int count = 0;
        iter.seekToFirst();
        while (iter.valid()) {
            String expectedKey = "key_" + count;
            String expectedValue = "val_" + count;
            assertEquals(expectedKey, new String(iter.key()));
            assertEquals(expectedValue, new String(iter.value()));
            count++;
            iter.next();
        }
        assertEquals(numEntries, count);
    }

    @Test
    void testSequentialNumericKeys() {
        BlockBuilder builder = new BlockBuilder(16);
        int numEntries = 500;

        for (int i = 0; i < numEntries; i++) {
            builder.add(key(String.format("%05d", i)), val(i + ""));
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        int count = 0;
        iter.seekToFirst();
        while (iter.valid()) {
            String expectedKey = String.format("%05d", count);
            String expectedValue = count + "";
            assertEquals(expectedKey, new String(iter.key()));
            assertEquals(expectedValue, new String(iter.value()));
            count++;
            iter.next();
        }
        assertEquals(numEntries, count);
    }

    @Test
    void testRandomKeys() {
        BlockBuilder builder = new BlockBuilder(16);
        java.util.Map<String, String> testData = new java.util.HashMap<>();

        java.util.Random random = new java.util.Random(42);
        for (int i = 0; i < 300; i++) {
            String key = "key_" + i + "_" + random.nextInt(10000);
            String value = "val_" + random.nextInt(1000);
            testData.put(key, value);
        }

        for (java.util.Map.Entry<String, String> entry : testData.entrySet()) {
            builder.add(key(entry.getKey()), val(entry.getValue()));
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seekToFirst();
        int count = 0;
        while (iter.valid()) {
            String keyStr = new String(iter.key());
            String valueStr = new String(iter.value());
            assertTrue(testData.containsKey(keyStr));
            assertEquals(testData.get(keyStr), valueStr);
            testData.remove(keyStr);
            count++;
            iter.next();
        }
        assertEquals(testData.size() + count, count, "Expected " + count + " entries");
        assertTrue(testData.isEmpty(), "Some keys were not found in iteration");
    }

    @Test
    void testSeekInLargeBlock() {
        BlockBuilder builder = new BlockBuilder(16);
        int numEntries = 500;

        for (int i = 0; i < numEntries; i++) {
            builder.add(key(String.format("%05d", i)), val("val_" + i));
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        iter.seek(key("00123"));
        assertEquals("00123", new String(iter.key()));

        iter.seek(key("00456"));
        assertEquals("00456", new String(iter.key()));

        iter.seek(key("00001"));
        assertEquals("00001", new String(iter.key()));

        iter.seek(key("00499"));
        assertEquals("00499", new String(iter.key()));

        iter.seek(key("00600"));
        assertFalse(iter.valid());
    }

    @Test
    void testRestartPointsWithInterval4() {
        BlockBuilder builder = new BlockBuilder(4);
        int numEntries = 20;

        for (int i = 0; i < numEntries; i++) {
            builder.add(key("key_" + i), val("val_" + i));
        }

        byte[] block = builder.finish();
        BlockIterator iter = new BlockIterator(block);

        int count = 0;
        iter.seekToFirst();
        while (iter.valid()) {
            assertEquals("key_" + count, new String(iter.key()));
            assertEquals("val_" + count, new String(iter.value()));
            count++;
            iter.next();
        }
        assertEquals(numEntries, count);
    }

    private byte[] key(String s) {
        return s.getBytes();
    }

    private byte[] val(String s) {
        return s.getBytes();
    }
}
