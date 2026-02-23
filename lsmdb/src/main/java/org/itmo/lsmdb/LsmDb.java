package org.itmo.lsmdb;

import java.io.IOException;
import org.jspecify.annotations.Nullable;

public interface LsmDb extends AutoCloseable {

    void put(byte[] key, byte[] value);

    void delete(byte[] key);

    byte @Nullable [] get(byte[] key);

    void compact();

    @Override
    void close() throws IOException;
}
