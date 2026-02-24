package org.itmo.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Random;

import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.LsmDb;
import org.itmo.lsmdb.impl.LsmDbImpl;

public final class DbDataGenerator {
    public static void main(String[] args) throws IOException {
        Random rand = new Random();
        var buf = new byte[256];
        var lsmDir = Paths.get("/tmp/lsmdb");
        if (!Files.exists(lsmDir)) {
            Files.createDirectory(lsmDir);

        }
        LsmConfig config = LsmConfig.builder()
                .dataDir(lsmDir)
                .build();

        try (LsmDb db = new LsmDbImpl(config)) {
            for (int i = 0; i < 1000000; i++) {
                rand.nextBytes(buf);
                db.put(String.format("run_key%d", i).getBytes(),
                        String.format("run_value%d_%s_%s", i, Instant.now(), new String(buf)).getBytes());
            }
            // detele some keys
            for (int i = 50000; i < 100000; i += i) {
                db.delete(String.format("run_key%d", i).getBytes());
            }
        }
    }
}
