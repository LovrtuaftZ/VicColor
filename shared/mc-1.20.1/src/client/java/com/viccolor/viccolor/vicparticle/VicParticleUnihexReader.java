// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import it.unimi.dsi.fastutil.bytes.ByteList;
import java.io.IOException;
import java.io.InputStream;

/**
 * 读取 Minecraft unifont .hex 文件（逻辑与 {@link net.minecraft.client.gui.font.providers.UnihexProvider} 一致）。
 */
final class VicParticleUnihexReader {

    private VicParticleUnihexReader() {}

    @FunctionalInterface
    interface Output {
        void accept(int codePoint, HexLineData data);
    }

    interface HexLineData {
        int line(int row);

        default int mask() {
            int m = 0;
            for (int j = 0; j < 16; j++) {
                m |= line(j);
            }
            return m;
        }

        default int calculateWidth() {
            int mask = mask();
            if (mask == 0) {
                return pack(0, 31);
            }
            int left = Integer.numberOfLeadingZeros(mask);
            int right = 32 - Integer.numberOfTrailingZeros(mask) - 1;
            return pack(left, right);
        }

        private static int pack(int left, int right) {
            return (left & 255) << 8 | right & 255;
        }
    }

    static void readFromStream(InputStream in, Output output) throws IOException {
        int lineNo = 0;
        ByteList buffer = new ByteArrayList(128);

        while (true) {
            boolean foundColon = copyUntil(in, buffer, ':');
            int hexLen = buffer.size();
            if (hexLen == 0 && !foundColon) {
                return;
            }
            if (!foundColon || (hexLen != 4 && hexLen != 5 && hexLen != 6)) {
                throw new IllegalArgumentException(
                        "Invalid unihex at line " + lineNo + ": expected 4–6 hex digits and ':'");
            }

            int codePoint = 0;
            for (int i = 0; i < hexLen; i++) {
                codePoint = (codePoint << 4) | decodeHex(lineNo, buffer.getByte(i));
            }

            buffer.clear();
            copyUntil(in, buffer, '\n');
            int dataLen = buffer.size();
            HexLineData data =
                    switch (dataLen) {
                        case 32 -> ByteRow.read(lineNo, buffer);
                        case 64 -> ShortRow.read(lineNo, buffer);
                        case 96 -> IntRow.read24(lineNo, buffer);
                        case 128 -> IntRow.read32(lineNo, buffer);
                        default -> throw new IllegalArgumentException(
                                "Invalid unihex bitmap at line " + lineNo + ": length " + dataLen);
                    };

            output.accept(codePoint, data);
            lineNo++;
            buffer.clear();
        }
    }

    static int left(int packed) {
        return (byte) (packed >> 8);
    }

    static int right(int packed) {
        return (byte) packed;
    }

    private static boolean copyUntil(InputStream in, ByteList buffer, int stop) throws IOException {
        while (true) {
            int b = in.read();
            if (b == -1) {
                return false;
            }
            if (b == stop) {
                return true;
            }
            buffer.add((byte) b);
        }
    }

    private static int decodeHex(int lineNo, byte ch) {
        return switch (ch) {
            case '0' -> 0;
            case '1' -> 1;
            case '2' -> 2;
            case '3' -> 3;
            case '4' -> 4;
            case '5' -> 5;
            case '6' -> 6;
            case '7' -> 7;
            case '8' -> 8;
            case '9' -> 9;
            case 'A', 'a' -> 10;
            case 'B', 'b' -> 11;
            case 'C', 'c' -> 12;
            case 'D', 'd' -> 13;
            case 'E', 'e' -> 14;
            case 'F', 'f' -> 15;
            default -> throw new IllegalArgumentException(
                    "Invalid hex at line " + lineNo + ": '" + (char) ch + "'");
        };
    }

    private record ByteRow(byte[] contents) implements HexLineData {
        @Override
        public int line(int row) {
            return contents[row] << 24;
        }

        static ByteRow read(int lineNo, ByteList buffer) {
            byte[] row = new byte[16];
            int i = 0;
            for (int r = 0; r < 16; r++) {
                int hi = decodeHex(lineNo, buffer.getByte(i++));
                int lo = decodeHex(lineNo, buffer.getByte(i++));
                row[r] = (byte) (hi << 4 | lo);
            }
            return new ByteRow(row);
        }
    }

    private record ShortRow(short[] contents) implements HexLineData {
        @Override
        public int line(int row) {
            return contents[row] << 16;
        }

        static ShortRow read(int lineNo, ByteList buffer) {
            short[] row = new short[16];
            int i = 0;
            for (int r = 0; r < 16; r++) {
                int a = decodeHex(lineNo, buffer.getByte(i++));
                int b = decodeHex(lineNo, buffer.getByte(i++));
                int c = decodeHex(lineNo, buffer.getByte(i++));
                int d = decodeHex(lineNo, buffer.getByte(i++));
                row[r] = (short) (a << 12 | b << 8 | c << 4 | d);
            }
            return new ShortRow(row);
        }
    }

    private record IntRow(int[] contents) implements HexLineData {
        static IntRow read24(int lineNo, ByteList buffer) {
            int[] row = new int[16];
            int i = 0;
            int mask = 0;
            for (int r = 0; r < 16; r++) {
                int v = 0;
                for (int n = 0; n < 6; n++) {
                    v = v << 4 | decodeHex(lineNo, buffer.getByte(i++));
                }
                row[r] = v << 8;
                mask |= v;
            }
            return new IntRow(row);
        }

        static IntRow read32(int lineNo, ByteList buffer) {
            int[] row = new int[16];
            int i = 0;
            for (int r = 0; r < 16; r++) {
                int v = 0;
                for (int n = 0; n < 8; n++) {
                    v = v << 4 | decodeHex(lineNo, buffer.getByte(i++));
                }
                row[r] = v;
            }
            return new IntRow(row);
        }

        @Override
        public int line(int row) {
            return contents[row];
        }
    }
}
