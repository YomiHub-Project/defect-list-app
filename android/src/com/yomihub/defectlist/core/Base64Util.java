package com.yomihub.defectlist.core;

import java.util.Arrays;

/**
 * Pure Java RFC 4648 Base64 encoder/decoder compatible with Android API 23+
 * and desktop JVM 8+. Does not depend on java.util.Base64 or android.util.Base64.
 */
public final class Base64Util {

    private static final char[] ENCODE_TABLE = (
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    ).toCharArray();

    private static final int[] DECODE_TABLE = new int[128];

    static {
        Arrays.fill(DECODE_TABLE, -1);
        for (int i = 0; i < ENCODE_TABLE.length; i++) {
            DECODE_TABLE[ENCODE_TABLE[i]] = i;
        }
    }

    private Base64Util() {
    }

    public static String encode(byte[] data) {
        if (data == null) {
            throw new IllegalArgumentException("Dữ liệu Base64 không được null");
        }
        int len = data.length;
        if (len == 0) {
            return "";
        }
        int outLen = ((len + 2) / 3) * 4;
        char[] out = new char[outLen];
        int i = 0;
        int o = 0;
        while (i < len) {
            int b0 = data[i++] & 0xFF;
            boolean hasB1 = i < len;
            int b1 = hasB1 ? (data[i++] & 0xFF) : 0;
            boolean hasB2 = i < len;
            int b2 = hasB2 ? (data[i++] & 0xFF) : 0;

            int triple = (b0 << 16) | (b1 << 8) | b2;
            out[o++] = ENCODE_TABLE[(triple >>> 18) & 0x3F];
            out[o++] = ENCODE_TABLE[(triple >>> 12) & 0x3F];
            out[o++] = hasB1 ? ENCODE_TABLE[(triple >>> 6) & 0x3F] : '=';
            out[o++] = hasB2 ? ENCODE_TABLE[triple & 0x3F] : '=';
        }
        return new String(out);
    }

    public static byte[] decode(String b64) {
        if (b64 == null) {
            throw new IllegalArgumentException("Chuỗi Base64 không được null");
        }
        int rawLen = b64.length();
        char[] clean = new char[rawLen];
        int cleanLen = 0;
        for (int i = 0; i < rawLen; i++) {
            char c = b64.charAt(i);
            if (c == '\r' || c == '\n' || c == ' ' || c == '\t') {
                continue;
            }
            if (c != '=' && (c >= 128 || DECODE_TABLE[c] < 0)) {
                throw new IllegalArgumentException("Ký tự Base64 không hợp lệ tại vị trí " + i);
            }
            clean[cleanLen++] = c;
        }
        if (cleanLen == 0) {
            return new byte[0];
        }
        if ((cleanLen & 3) != 0) {
            throw new IllegalArgumentException("Độ dài Base64 không hợp lệ");
        }

        int pad = 0;
        if (clean[cleanLen - 1] == '=') {
            pad++;
            if (clean[cleanLen - 2] == '=') {
                pad++;
            }
        }
        // Padding '=' is only allowed at the very end.
        for (int i = 0; i < cleanLen - pad; i++) {
            if (clean[i] == '=') {
                throw new IllegalArgumentException("Dấu đệm '=' nằm sai vị trí trong Base64");
            }
        }

        int outLen = (cleanLen / 4) * 3 - pad;
        byte[] out = new byte[outLen];
        int o = 0;
        for (int i = 0; i < cleanLen; i += 4) {
            int c0 = DECODE_TABLE[clean[i]];
            int c1 = DECODE_TABLE[clean[i + 1]];
            boolean p2 = clean[i + 2] == '=';
            boolean p3 = clean[i + 3] == '=';
            int c2 = p2 ? 0 : DECODE_TABLE[clean[i + 2]];
            int c3 = p3 ? 0 : DECODE_TABLE[clean[i + 3]];

            int triple = (c0 << 18) | (c1 << 12) | (c2 << 6) | c3;
            out[o++] = (byte) ((triple >>> 16) & 0xFF);
            if (!p2) {
                out[o++] = (byte) ((triple >>> 8) & 0xFF);
            }
            if (!p3) {
                out[o++] = (byte) (triple & 0xFF);
            }
        }
        return out;
    }

    /** Encodes a whole file, a block at a time. */
    public static void encode(java.io.File file, java.io.Writer out) throws java.io.IOException {
        java.io.InputStream in = new java.io.FileInputStream(file);
        try {
            byte[] buf = new byte[3 * 8192];
            int n = 0;
            while (true) {
                int r = in.read(buf, n, buf.length - n);
                if (r > 0) {
                    n += r;
                }
                if (r < 0 || n == buf.length) {
                    out.write(encode(n == buf.length ? buf : java.util.Arrays.copyOf(buf, n)));
                    n = 0;
                }
                if (r < 0) {
                    return;
                }
            }
        } finally {
            in.close();
        }
    }
}
