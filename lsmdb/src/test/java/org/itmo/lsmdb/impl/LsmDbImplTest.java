package org.itmo.lsmdb.impl;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.LsmDb;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LsmDbImplTest {

    @Test
    void constructorWithNullConfigThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new LsmDbImpl(null));
    }

    @Test
    void putAndGetSingleKeyValuePair(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());

            byte[] value = db.get("key1".getBytes());
            assertNotNull(value);
            assertArrayEquals("value1".getBytes(), value);
        }
    }

    @Test
    void putMultipleKeyValuePairs(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            db.put("key2".getBytes(), "value2".getBytes());
            db.put("key3".getBytes(), "value3".getBytes());

            assertArrayEquals("value1".getBytes(), db.get("key1".getBytes()));
            assertArrayEquals("value2".getBytes(), db.get("key2".getBytes()));
            assertArrayEquals("value3".getBytes(), db.get("key3".getBytes()));
        }
    }

    @Test
    void getNonExistingKeyReturnsNull(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());

            assertNull(db.get("nonexistent".getBytes()));
        }
    }

    @Test
    void deleteKey(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            assertNotNull(db.get("key1".getBytes()));

            db.delete("key1".getBytes());
            assertNull(db.get("key1".getBytes()));
        }
    }

    @Test
    void putWithNullKeyThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            assertThrows(IllegalArgumentException.class, () -> db.put(null, "value".getBytes()));
        }
    }

    @Test
    void getWithNullKeyThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            assertThrows(IllegalArgumentException.class, () -> db.get(null));
        }
    }

    @Test
    void deleteWithNullKeyThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            assertThrows(IllegalArgumentException.class, () -> db.delete(null));
        }
    }

    @Test
    void operationsAfterCloseThrowException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        LsmDb db = new LsmDbImpl(config);
        db.put("key1".getBytes(), "value1".getBytes());
        db.close();

        assertThrows(IllegalStateException.class, () -> db.put("key2".getBytes(), "value2".getBytes()));
        assertThrows(IllegalStateException.class, () -> db.get("key1".getBytes()));
    }

    @Test
    void putWithNullValueThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            assertThrows(IllegalArgumentException.class, () -> db.put("key1".getBytes(), null));
        }
    }

    @Test
    void putWithEmptyKeyThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            assertThrows(IllegalArgumentException.class, () -> db.put(new byte[0], "value".getBytes()));
        }
    }

    @Test
    void putWithEmptyValueThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            assertThrows(IllegalArgumentException.class, () -> db.put("key1".getBytes(), new byte[0]));
        }
    }

    @Test
    void getWithEmptyKeyThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            assertThrows(IllegalArgumentException.class, () -> db.get(new byte[0]));
        }
    }

    @Test
    void deleteWithEmptyKeyThrowsException(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            assertThrows(IllegalArgumentException.class, () -> db.delete(new byte[0]));
        }
    }

    @Test
    void updateExistingKey(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            assertArrayEquals("value1".getBytes(), db.get("key1".getBytes()));

            db.put("key1".getBytes(), "value2".getBytes());
            assertArrayEquals("value2".getBytes(), db.get("key1".getBytes()));
        }
    }

    @Test
    void binaryKeysAndValues(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        try (LsmDb db = new LsmDbImpl(config)) {
            byte[] key1 = new byte[] { 0x00, 0x01, 0x02 };
            byte[] key2 = new byte[] { 0x00, 0x01, 0x03 };
            byte[] value1 = new byte[] { (byte) 0xFF, (byte) 0xFE };
            byte[] value2 = new byte[] { (byte) 0xDE, (byte) 0xAD, (byte) 0xBE, (byte) 0xEF };

            db.put(key1, value1);
            db.put(key2, value2);

            assertArrayEquals(value1, db.get(key1));
            assertArrayEquals(value2, db.get(key2));
        }
    }

    @Test
    void flushTriggeredWhenMemTableFull(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(1024)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            for (int i = 0; i < 100; i++) {
                String key = "key" + i;
                String value = "value" + i;
                db.put(key.getBytes(), value.getBytes());
            }

            for (int i = 0; i < 100; i++) {
                String key = "key" + i;
                String expectedValue = "value" + i;
                byte[] value = db.get(key.getBytes());
                assertNotNull(value, "Key " + key + " should exist");
                assertArrayEquals(expectedValue.getBytes(), value, "Value for key " + key);
            }
        }
    }

    @Test
    void dataAvailableAfterFlushInSameInstance(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(100)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            db.put("key2".getBytes(), "value2".getBytes());
            db.put("key3".getBytes(), "value3".getBytes());

            assertArrayEquals("value1".getBytes(), db.get("key1".getBytes()));
            assertArrayEquals("value2".getBytes(), db.get("key2".getBytes()));
            assertArrayEquals("value3".getBytes(), db.get("key3".getBytes()));
        }
    }

    @Test
    void dataPersistsAfterClose(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(100)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            db.put("key2".getBytes(), "value2".getBytes());
        }

        try (LsmDb db = new LsmDbImpl(config)) {
            assertArrayEquals("value1".getBytes(), db.get("key1".getBytes()));
            assertArrayEquals("value2".getBytes(), db.get("key2".getBytes()));
        }
    }

    @Test
    void tombstonesPersistAfterClose(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(100)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            db.put("key2".getBytes(), "value2".getBytes());
            db.delete("key2".getBytes());

            assertArrayEquals("value1".getBytes(), db.get("key1".getBytes()));
            assertNull(db.get("key2".getBytes()));
        }

        try (LsmDb db = new LsmDbImpl(config)) {
            assertArrayEquals("value1".getBytes(), db.get("key1".getBytes()));
            assertNull(db.get("key2".getBytes()));
        }
    }

    @Test
    void MultipleDataBlocksAllValuesExists(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            for (int i = 0; i < 100000; i++) {
                db.put(String.format("key%d", i).getBytes(), String.format("value%d", i).getBytes());
            }
            // detele some keys
            for (int i = 1000; i < 100000; i += 1000) {
                db.delete(String.format("key%d", i).getBytes());
            }
        }

        try (LsmDb db = new LsmDbImpl(config)) {

            for (int i = 0; i < 100000; i++) {
                if (i != 0 && i % 1000 == 0) {
                    assertNull(db.get(String.format("key%d", i).getBytes()));
                } else {
                    var value = db.get(String.format("key%d", i).getBytes());
                    assertArrayEquals(value, String.format("value%d", i).getBytes());
                }
            }
        }
    }

    @Test
    void compactOnEmptyDatabaseDoesNothing(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(100)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.compact();
        }
    }

    @Test
    void compactRemovesTombstones(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(100)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            db.put("key2".getBytes(), "value2".getBytes());
            db.delete("key1".getBytes());
        }

        try (LsmDb db = new LsmDbImpl(config)) {
            assertNotNull(db.get("key2".getBytes()));
            assertNull(db.get("key1".getBytes()));

            db.compact();

            assertNotNull(db.get("key2".getBytes()));
            assertNull(db.get("key1".getBytes()));
        }
    }

    @Test
    void compactRemovesOldVersions(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(100)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            db.put("key1".getBytes(), "value2".getBytes());
            db.put("key1".getBytes(), "value3".getBytes());
        }

        try (LsmDb db = new LsmDbImpl(config)) {
            assertArrayEquals("value3".getBytes(), db.get("key1".getBytes()));

            db.compact();

            assertArrayEquals("value3".getBytes(), db.get("key1".getBytes()));
        }
    }

    @Test
    void compactMergesMultipleSstFiles(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(50)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            for (int i = 0; i < 10; i++) {
                db.put(("key" + i).getBytes(), ("value" + i).getBytes());
            }
        }

        try (LsmDb db = new LsmDbImpl(config)) {
            for (int i = 0; i < 10; i++) {
                assertArrayEquals(("value" + i).getBytes(), db.get(("key" + i).getBytes()));
            }

            db.compact();

            for (int i = 0; i < 10; i++) {
                assertArrayEquals(("value" + i).getBytes(), db.get(("key" + i).getBytes()));
            }
        }
    }

    @Test
    void compactThrowsExceptionWhenClosed(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder().dataDir(tempDir).build();

        LsmDb db = new LsmDbImpl(config);
        db.close();

        assertThrows(IllegalStateException.class, () -> db.compact());
    }

    @Test
    void compactWithTombstoneAndOldVersion(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(100)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            db.put("key1".getBytes(), "value2".getBytes());
            db.delete("key1".getBytes());
        }

        try (LsmDb db = new LsmDbImpl(config)) {
            assertNull(db.get("key1".getBytes()));

            db.compact();

            assertNull(db.get("key1".getBytes()));
        }
    }

    @Test
    void compactDataPersistsAfterCompact(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .memtableSizeBytes(100)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("key1".getBytes(), "value1".getBytes());
            db.put("key2".getBytes(), "value2".getBytes());
        }

        try (LsmDb db = new LsmDbImpl(config)) {
            db.compact();
        }

        try (LsmDb db = new LsmDbImpl(config)) {
            assertArrayEquals("value1".getBytes(), db.get("key1".getBytes()));
            assertArrayEquals("value2".getBytes(), db.get("key2".getBytes()));
        }
    }

    @Test
    void MultipleDataBlocksAllValuesExistsAfterCompact(@TempDir Path tempDir) throws IOException {
        LsmConfig config = LsmConfig.builder()
                .dataDir(tempDir)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            for (int i = 0; i < 100000; i++) {
                db.put(String.format("key%d", i).getBytes(), String.format("value%d", i).getBytes());
            }
            // detele some keys
            for (int i = 1000; i < 100000; i += 1000) {
                db.delete(String.format("key%d", i).getBytes());
            }

            db.compact();
        }

        try (LsmDb db = new LsmDbImpl(config)) {

            for (int i = 0; i < 100000; i++) {
                if (i != 0 && i % 1000 == 0) {
                    assertNull(db.get(String.format("key%d", i).getBytes()));
                } else {
                    var value = db.get(String.format("key%d", i).getBytes());
                    assertArrayEquals(value, String.format("value%d", i).getBytes());
                }
            }
        }
    }
}
