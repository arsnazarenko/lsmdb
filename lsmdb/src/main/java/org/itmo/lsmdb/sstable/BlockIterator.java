package org.itmo.lsmdb.sstable;

import java.nio.ByteBuffer;
import java.util.Arrays;
import org.itmo.lsmdb.util.VarintUtil;

public final class BlockIterator {

    private final byte[] data;
    private final int dataEnd;
    private final int[] restarts;
    private final int numRestarts;

    private int current;
    private byte[] key;
    private byte[] value;
    private boolean valid;

    public BlockIterator(byte[] data) {
        if (data == null || data.length < 4) {
            throw new IllegalArgumentException("Invalid block data");
        }

        this.data = data;

        ByteBuffer bb = ByteBuffer.wrap(data, data.length - 4, 4);
        this.numRestarts = bb.getInt();

        int restartArrayOffset = data.length - 4 - (numRestarts * 4);
        if (restartArrayOffset < 0) {
            throw new IllegalArgumentException("Invalid block data: restart array offset negative");
        }

        this.dataEnd = restartArrayOffset;
        this.restarts = new int[numRestarts];

        for (int i = 0; i < numRestarts; i++) {
            this.restarts[i] = ByteBuffer.wrap(data, restartArrayOffset + i * 4, 4).getInt();
            if (this.restarts[i] >= dataEnd || this.restarts[i] < 0) {
                throw new IllegalArgumentException("Invalid restart point");
            }
        }

        this.current = 0;
        this.key = new byte[0];
        this.value = new byte[0];
        this.valid = false;
    }

    public void seekToFirst() {
        if (dataEnd == 0) {
            valid = false;
            return;
        }
        current = 0;
        parseEntry();
    }

    public void seekToLast() {
        if (dataEnd == 0) {
            valid = false;
            return;
        }

        current = restarts[numRestarts - 1];
        parseEntry();

        while (valid) {
            byte[] savedKey = key;
            byte[] savedValue = value;
            if (!nextInternal()) {
                key = savedKey;
                value = savedValue;
                valid = true;
                return;
            }
        }
    }

    public void seek(byte[] target) {
        if (target == null) {
            throw new IllegalArgumentException("target cannot be null");
        }

        if (dataEnd == 0) {
            valid = false;
            return;
        }

        if (numRestarts == 0) {
            current = 0;
            parseEntry();
            while (valid && compareKeys(key, target) < 0) {
                if (!nextInternal()) {
                    break;
                }
            }
            return;
        }

        int left = 0;
        int right = numRestarts - 1;

        while (left < right) {
            int mid = (left + right + 1) / 2;
            int offset = restarts[mid];
            byte[] midKey = decodeKeyAt(offset);

            if (compareKeys(midKey, target) < 0) {
                left = mid;
            } else {
                right = mid - 1;
            }
        }

        current = restarts[left];
        parseEntry();

        while (valid && compareKeys(key, target) < 0) {
            nextInternal();
        }
    }

    public boolean next() {
        if (!valid) {
            return false;
        }
        return nextInternal();
    }

    public boolean prev() {
        return false;
    }

    public boolean valid() {
        return valid;
    }

    public byte[] key() {
        if (!valid) {
            throw new IllegalStateException("Iterator not valid");
        }
        return key;
    }

    public byte[] value() {
        if (!valid) {
            throw new IllegalStateException("Iterator not valid");
        }
        return value;
    }

    private boolean nextInternal() {
        int pos = current;

        int shared = VarintUtil.decodeVarint32(data, pos);
        pos += VarintUtil.varintLength(shared);

        int nonShared = VarintUtil.decodeVarint32(data, pos);
        pos += VarintUtil.varintLength(nonShared);

        int valueLen = VarintUtil.decodeVarint32(data, pos);
        pos += VarintUtil.varintLength(valueLen);

        current = pos + nonShared + valueLen;

        if (current >= dataEnd) {
            valid = false;
            return false;
        }

        parseEntry();
        return valid;
    }

    private void parseEntry() {
        if (current >= dataEnd) {
            valid = false;
            return;
        }

        int pos = current;

        int shared = VarintUtil.decodeVarint32(data, pos);
        pos += VarintUtil.varintLength(shared);

        int nonShared = VarintUtil.decodeVarint32(data, pos);
        pos += VarintUtil.varintLength(nonShared);

        int valueLen = VarintUtil.decodeVarint32(data, pos);
        pos += VarintUtil.varintLength(valueLen);

        int keyStart = pos;
        int valueStart = keyStart + nonShared;

        if (valueStart + valueLen > dataEnd) {
            valid = false;
            return;
        }

        byte[] newKey;
        if (shared > 0) {
            newKey = new byte[shared + nonShared];
            System.arraycopy(key, 0, newKey, 0, shared);
            System.arraycopy(data, keyStart, newKey, shared, nonShared);
        } else {
            newKey = Arrays.copyOfRange(data, keyStart, keyStart + nonShared);
        }

        value = Arrays.copyOfRange(data, valueStart, valueStart + valueLen);
        key = newKey;
        valid = true;
    }

    private byte[] decodeKeyAt(int offset) {
        int pos = offset;

        int shared = VarintUtil.decodeVarint32(data, pos);
        pos += VarintUtil.varintLength(shared);

        int nonShared = VarintUtil.decodeVarint32(data, pos);
        pos += VarintUtil.varintLength(nonShared);

        int valueLen = VarintUtil.decodeVarint32(data, pos);

        int keyStart = pos + VarintUtil.varintLength(valueLen);
        return Arrays.copyOfRange(data, keyStart, keyStart + nonShared);
    }

    public static int compareKeys(byte[] a, byte[] b) {
        int minLen = Math.min(a.length, b.length);
        for (int i = 0; i < minLen; i++) {
            int cmp = (a[i] & 0xFF) - (b[i] & 0xFF);
            if (cmp != 0) {
                return cmp;
            }
        }
        return a.length - b.length;
    }

    // for debug only
    @Override
    public String toString() {
        return "BlockIterator [data=" + Arrays.toString(data) + ", dataEnd=" + dataEnd + ", restarts="
                + Arrays.toString(restarts) + ", numRestarts=" + numRestarts + ", current=" + current + ", key="
                + Arrays.toString(key) + ", value=" + Arrays.toString(value) + ", valid=" + valid + ", next()=" + next()
                + "]";
    }
}
