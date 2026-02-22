package org.itmo.lsmdb.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class VarintUtilTest {

    @Test
    void testEncodeDecodeZero() {
        byte[] output = new byte[5];
        int written = VarintUtil.encodeVarint32(0, output, 0);
        assertEquals(1, written);
        assertEquals(0, output[0]);
        assertEquals(0, VarintUtil.decodeVarint32(output, 0));
    }

    @Test
    void testEncodeDecodeSingleByte() {
        byte[] output = new byte[5];
        int written = VarintUtil.encodeVarint32(127, output, 0);
        assertEquals(1, written);
        assertEquals((byte) 127, output[0]);
        assertEquals(127, VarintUtil.decodeVarint32(output, 0));
    }

    @Test
    void testEncodeDecodeTwoBytes() {
        byte[] output = new byte[5];
        int written = VarintUtil.encodeVarint32(128, output, 0);
        assertEquals(2, written);
        assertEquals((byte) 0x80, output[0]);
        assertEquals((byte) 1, output[1]);
        assertEquals(128, VarintUtil.decodeVarint32(output, 0));
    }

    @Test
    void testEncodeDecode16383() {
        byte[] output = new byte[5];
        int written = VarintUtil.encodeVarint32(16383, output, 0);
        assertEquals(2, written);
        assertEquals(16383, VarintUtil.decodeVarint32(output, 0));
    }

    @Test
    void testEncodeDecode16384() {
        byte[] output = new byte[5];
        int written = VarintUtil.encodeVarint32(16384, output, 0);
        assertEquals(3, written);
        assertEquals(16384, VarintUtil.decodeVarint32(output, 0));
    }

    @Test
    void testEncodeDecodeMaxValue() {
        byte[] output = new byte[5];
        int written = VarintUtil.encodeVarint32(Integer.MAX_VALUE, output, 0);
        assertEquals(5, written);
        assertEquals(Integer.MAX_VALUE, VarintUtil.decodeVarint32(output, 0));
    }

    @Test
    void testDecodeWithLength() {
        byte[] output = new byte[5];
        VarintUtil.encodeVarint32(300, output, 0);
        int[] result = VarintUtil.decodeVarint32WithLength(output, 0);
        assertEquals(300, result[0]);
        assertEquals(2, result[1]);
    }

    @Test
    void testVarintLength() {
        assertEquals(1, VarintUtil.varintLength(0));
        assertEquals(1, VarintUtil.varintLength(127));
        assertEquals(2, VarintUtil.varintLength(128));
        assertEquals(2, VarintUtil.varintLength(16383));
        assertEquals(3, VarintUtil.varintLength(16384));
        assertEquals(5, VarintUtil.varintLength(Integer.MAX_VALUE));
    }

    @Test
    void testEncodingWithExpectedBytes() {
        byte[] output = new byte[20];

        int written = VarintUtil.encodeVarint32(0, output, 0);
        assertEquals(1, written);
        assertEquals(0, output[0]);

        written = VarintUtil.encodeVarint32(1, output, 0);
        assertEquals(1, written);
        assertEquals(1, output[0]);

        written = VarintUtil.encodeVarint32(127, output, 0);
        assertEquals(1, written);
        assertEquals(127, output[0]);

        written = VarintUtil.encodeVarint32(128, output, 0);
        assertEquals(2, written);
        assertEquals((byte) 0x80, output[0]);
        assertEquals(1, output[1]);

        written = VarintUtil.encodeVarint32(300, output, 0);
        assertEquals(2, written);
        assertEquals((byte) 0xAC, output[0]);
        assertEquals(2, output[1]);

        written = VarintUtil.encodeVarint32(16383, output, 0);
        assertEquals(2, written);
        assertEquals((byte) 0xFF, output[0]);
        assertEquals((byte) 0x7F, output[1]);

        written = VarintUtil.encodeVarint32(16384, output, 0);
        assertEquals(3, written);
        assertEquals((byte) 0x80, output[0]);
        assertEquals((byte) 0x80, output[1]);
        assertEquals(1, output[2]);
    }

    @Test
    void testDecodingWithExpectedValue() {
        byte[] input = new byte[5];

        input[0] = 0;
        assertEquals(0, VarintUtil.decodeVarint32(input, 0));

        input[0] = 1;
        assertEquals(1, VarintUtil.decodeVarint32(input, 0));

        input[0] = 127;
        assertEquals(127, VarintUtil.decodeVarint32(input, 0));

        input[0] = (byte) 0x80;
        input[1] = 1;
        assertEquals(128, VarintUtil.decodeVarint32(input, 0));

        input[0] = (byte) 0xAC;
        input[1] = 2;
        assertEquals(300, VarintUtil.decodeVarint32(input, 0));

        input[0] = (byte) 0xFF;
        input[1] = (byte) 0x7F;
        assertEquals(16383, VarintUtil.decodeVarint32(input, 0));

        input[0] = (byte) 0x80;
        input[1] = (byte) 0x80;
        input[2] = 1;
        assertEquals(16384, VarintUtil.decodeVarint32(input, 0));
    }

    @Test
    void testEncodeDecodeMultipleValues() {
        byte[] output = new byte[20];
        int[] values = { 0, 10, 127, 128, 255, 1000, 10000, 65535, Integer.MAX_VALUE };
        int offset = 0;

        for (int value : values) {
            int written = VarintUtil.encodeVarint32(value, output, offset);
            offset += written;
        }

        offset = 0;
        for (int expected : values) {
            int[] result = VarintUtil.decodeVarint32WithLength(output, offset);
            assertEquals(expected, result[0]);
            offset += result[1];
        }
    }
}
