package org.itmo.lsmdb.util;

public final class Util {
    private Util() {
    }

    public static int encodeVarint32(int value, byte[] output, int offset) {
        int written = 0;
        while (true) {
            if ((value & ~0x7F) == 0) {
                output[offset + written] = (byte) value;
                written++;
                break;
            } else {
                output[offset + written] = (byte) ((value & 0x7F) | 0x80);
                written++;
                value >>>= 7;
            }
        }
        return written;
    }

    public static int varintLength(int value) {
        if (value >>> 7 == 0)
            return 1;
        if (value >>> 14 == 0)
            return 2;
        if (value >>> 21 == 0)
            return 3;
        if (value >>> 28 == 0)
            return 4;
        return 5;

    }

    public static int decodeVarint32(byte[] input, int offset) {
        int result = 0;
        int shift = 0;
        int idx = offset;

        while (idx < input.length) {
            byte b = input[idx];
            result |= ((int) b & 0x7F) << shift;
            shift += 7;
            if ((b & 0x80) == 0) {
                break;
            }
            idx++;
        }

        return result;
    }

    public static int[] decodeVarint32WithLength(byte[] input, int offset) {
        int result = 0;
        int shift = 0;
        int idx = offset;

        while (idx < input.length) {
            byte b = input[idx];
            result |= ((int) b & 0x7F) << shift;
            shift += 7;
            if ((b & 0x80) == 0) {
                idx++;
                break;
            }
            idx++;
        }

        return new int[] { result, idx - offset };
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

}
