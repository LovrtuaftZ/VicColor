// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.SplittableRandom;
import org.joml.Matrix4f;
import org.junit.Test;
import static org.junit.Assert.*;

public class FxQuadBatchTest {
    @Test public void colorAndLightMatchGameVerticesAcrossPageBoundariesAndAfterReuse() {
        Matrix4f pose = new Matrix4f();
        FxQuadBatch batch = new FxQuadBatch(pose);
        for (int n : new int[]{0, 1, 5, 2047, 2048, 2049, 11, 4096, FxQuadBatch.LIMIT, 3}) {
            pose.rotationXYZ(n * .022f, n * -.061f, .35f);
            compare(batch, pose, n, false, true);
            compare(batch, pose, n, false, false);
        }
        for (int count : new int[] {65535, 65537, FxQuadBatch.SORT_LIMIT}) {
            compare(batch, pose, count, false, true);
        }
        batch.clear();
        compare(batch, pose.identity(), 4099, true, true);
    }

    @Test public void specializedPrimitivesMatchTheGenericSinkAcrossPages() {
        var pose = new Matrix4f().rotationXYZ(.51f, -.28f, 1.75f);
        var direct = new FxQuadBatch(pose);
        var generic = new FxQuadBatch(pose);
        FxMesh.Sink reference = generic::vertex;
        int n = 16388;
        for (boolean sorted : new boolean[]{true, false}) {
            direct.begin(n, sorted);
            generic.begin(n, sorted);
            for (int i = 0; i < n; i++) {
                for (FxMesh.Sink out : new FxMesh.Sink[]{reference,direct}) {
                    if (i % 3 == 0) out.sprite(-i, i, i, i+1, 5, .1f, .2f, .3f, .4f, 0x341254ff+i);
                    else if (i % 3 == 1) out.segment(1, 2, -i, 3, -i, -10, .23f, -4, 3, -.07f,
                            .8f, .5f, .82f, i * 324334, -i * 672, false);
                    else for (int j=0; j<4; j++) out.vertex(i, j, j-i, .73f, .26f, i*j);
                }
            }
            var a = IntBuffer.allocate(24*n);
            var b = IntBuffer.allocate(24*n);
            direct.writeTo(a);
            generic.writeTo(b);
            assertEquals(a.position(), b.position());
            assertArrayEquals(b.array(), a.array());
        }
        direct.clear();
        generic.clear();
    }

    @Test public void adjacentSilkCellsCarryBothEdgesAcrossPagesWithIdenticalBytes() {
        var pose = new Matrix4f().rotationXYZ(.17f, .51f, -1.2f);
        var batch = new FxQuadBatch(pose);
        var vertices = new FxQuadBatch(pose);
        FxMesh.Sink reference = vertices::vertex;
        var d = new FxMesh.Draw();
        int n = 4901, points = 2 * n + 2;
        d.frame = new FxFrame(points);
        d.x = new float[points]; d.y = new float[points]; d.z = new float[points];
        d.surface = 1; d.aura = 0xd45670af;
        for (int j = 0; j < points; j++) {
            d.x[j] = (float) Math.sin(j); d.y[j] = j % 7; d.z[j] = -j * .1f;
            d.frame.alpha[j] = (j % 41) / 40f;
            d.frame.color[j] = 0xff245260 * (j+1);
            d.frame.size[j] = (j % 5) * .2f;
            d.frame.index[j] = j * 7;
        }
        for (boolean sorted : new boolean[]{true, false}) {
            int tile = sorted ? FxAtlas.FABRIC + 1 : FxAtlas.SHEEN;
            batch.begin(n, sorted);
            vertices.begin(n, sorted);
            for (int i = 3; i < points; i += 2) {
                boolean joined = i > 3 && i % 51 != 0;
                reference.band(d, i, tile, .82f, joined);
                batch.band(d, i, tile, .82f, joined);
            }
            var expected = IntBuffer.allocate(24*n);
            var actual = IntBuffer.allocate(24*n);
            vertices.writeTo(expected);
            batch.writeTo(actual);
            assertEquals(24*n, actual.position());
            assertArrayEquals(expected.array(), actual.array());
        }
    }

    @Test public void joinedStripsKeepEverySortedTriangleAndCornerAcrossPages() {
        Matrix4f pose = new Matrix4f().rotationXYZ(.3f, -.61f, .4f);
        FxQuadBatch reference = new FxQuadBatch(pose);
        FxQuadBatch dense = new FxQuadBatch(pose);
        FxMesh.Sink plain = reference::vertex;
        var d = new FxMesh.Draw();
        d.frame = new FxFrame(12);
        d.x = new float[12]; d.y = new float[12]; d.z = new float[12];
        d.frame.alpha[0] = .4f;
        d.surface = 1; d.aura = 0xf9403241;
        for (int j = 0; j < 12; j++) {
            d.x[j] = (float) Math.cos(j); d.y[j] = -j; d.z[j] = .7f*j;
            d.frame.alpha[j] = j * .051f;
            d.frame.color[j] = 0xff72701a * (j+1);
            d.frame.size[j] = (j % 5) * .2f;
            d.frame.index[j] = j * 700;
        }
        FxMesh.Sink[] sinks = {plain, dense};
        for (int n : new int[]{8192, 8193, 29734, 131072}) {
            reference.begin(n, true);
            dense.beginLive(n, true, false);
            int joined = 0;
            for (int i = 0; i < n; i++) {
                // Cross pages with both a continued ribbon and a continued band. Mix in
                // individual sprites and the 4-vertex route used by the aperture veil.
                int kind = i % 17;
                float a = (i%211) * .03f, b = ((i+1)%211) * .03f;
                if (kind >= 1 && kind <= 7 || kind >= 9 && kind <= 12) joined++;
                for (var sink : sinks) {
                    if (kind < 8) sink.segment(a, 4, -a, b, 4, -b, -.1f, .2f, -.1f, .2f,
                            .7f, .2f, .6f, ~i, ~(i+1), kind > 0);
                    else if (kind < 13)
                        sink.band(d, (kind-8)*2+3, FxAtlas.FABRIC+1, .67f, kind > 8);
                    else if (kind == 13) {
                        for (int j=0; j<4; j++) sink.vertex(.6f*j, -b, j-13, .15f, .74f, i * 43);
                    } else sink.sprite(a, 1, b, 2, -3, .6f, .15f, .3f, .8f, i * 45683);
                }
            }
            int expectedVertices = 4*n - 2*joined;
            assertEquals(expectedVertices, dense.vertexCount());
            IntBuffer expected = IntBuffer.allocate(24*n);
            IntBuffer mesh = IntBuffer.allocate(6*expectedVertices);
            IntBuffer indices = IntBuffer.allocate(6*n);
            dense.writeIndexed(mesh, indices);
            assertFalse(indices.hasRemaining());
            assertFalse(mesh.hasRemaining());
            reference.writeTo(expected);
            int[] tri = {0,1,2,2,3,0};
            for (int i = 0; i < 6*n; i++) {
                int offset = ((i / 6) * 4 + tri[i % 6]) * 6;
                int v = indices.get(i) * 6;
                for (int k=0; k<6; k++) assertEquals(expected.get(offset+k), mesh.get(v+k));
            }
        }
        dense.beginLive(10000, true, true);
        dense.band(d, 3, FxAtlas.FABRIC, 1, false);
        dense.band(d, 5, FxAtlas.FABRIC, 1, true);
        assertEquals(8, dense.vertexCount());
        dense.writeTo(IntBuffer.allocate(48));
    }

    @Test public void indexedUploadKeepsGameTriangleWindingAndFullWidthIndices() {
        int[] order = {65_536, 2, 1, 0, 131_071, 52};
        var indices = IntBuffer.allocate(5 * 6);
        FxQuadBatch.indexOrder(indices, order, 5);
        assertEquals(30, indices.position());
        indices.flip();
        for (int i = 0; i < 5; i++) {
            for (int vertex : new int[]{0, 1, 2, 2, 3, 0}) assertEquals(4 * order[i] + vertex, indices.get());
        }
    }

    @Test public void glassLookUpMatchesAllChannelValuesIncludingTheAlphaByte() {
        for (int i = 0; i < 256; i++) {
            int c = ((i*229) << 24) | (i << 16) | ((255-i) << 8) | ((i*17) & 255);
            assertEquals(FxFrame.mix(c, c | 0xffffff, .43), FxMesh.glass(c));
        }
    }

    @Test public void onlyAcceptsTheWorldPipelinesExactLayout() {
        assertTrue(FxQuadBatch.supports(DefaultVertexFormat.POSITION_TEX_COLOR));
        assertFalse(FxQuadBatch.supports(DefaultVertexFormat.POSITION_COLOR));
        assertFalse(FxQuadBatch.supports(DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP));
    }

    @Test public void incompleteQuadsAndInvalidReservationsFailWithoutSubmitting() {
        FxQuadBatch batch = new FxQuadBatch(new Matrix4f());
        assertThrows(IllegalArgumentException.class, () -> batch.begin(0, true));
        assertThrows(IllegalArgumentException.class, () -> batch.begin(FxQuadBatch.LIMIT + 1, false));
        assertThrows(IllegalArgumentException.class, () -> batch.begin(FxQuadBatch.SORT_LIMIT + 1, true));
        batch.begin(FxQuadBatch.LIMIT, false);
        assertFalse(batch.wouldOverflow(FxQuadBatch.LIMIT));
        for (int i = 0; i < 4; i++) batch.vertex(1, 2, 3, 0, 0, 0);
        assertTrue(batch.wouldOverflow(FxQuadBatch.LIMIT));
        batch.begin(1, true);
        batch.vertex(0, 0, 1, .25f, .25f, -1);
        IntBuffer out = IntBuffer.allocate(24);
        assertThrows(IllegalStateException.class, () -> batch.writeTo(out));
        assertEquals(0, out.position());
    }

    private static void compare(FxQuadBatch batch, Matrix4f pose, int n, boolean tiesOnly, boolean sorted) {
        SplittableRandom rng = new SplittableRandom(109_903L + n);
        Capture before = new Capture(n);
        CompactVectorArray centers = new CompactVectorArray(n);
        batch.begin(Math.max(1, n), sorted);
        for (int i = 0; i < n; i++) {
            // Some different colors intentionally occupy identical space. Others have a skew
            // fourth vertex so using the average of all four would change the sort.
            boolean tie = tiesOnly || i % 7 == 0;
            float x = tie ? 4 : (float) rng.nextDouble(-100, 100);
            float y = tie ? 3 : (float) rng.nextDouble(-100, 100);
            float z = tie ? -12 : (float) rng.nextDouble(-500, -.01);
            for (int k = 0; k < 4; k++) {
                float px = x + (k == 0 || k == 3 ? -.25f : .25f);
                float py = y + (k < 2 ? -.25f : .25f);
                float pz = k == 3 ? z + i % 11 : z;
                float u = k * .25f, v = i * .0625f;
                int color = rng.nextInt();
                before.addVertex(pose, px, py, pz).setUv(u, v).setColor(color);
                batch.vertex(px, py, pz, u, v, color);
            }
            centers.set(i, before.center(i, 0), before.center(i, 1), before.center(i, 2));
        }
        int[] order = VertexSorting.DISTANCE_TO_ORIGIN.sort(centers);
        IntBuffer after = IntBuffer.allocate(n * 24);
        batch.writeTo(after);
        assertEquals(before.offset, after.position());
        for (int i = 0; i < n; i++) {
            int a = 24 * (sorted ? order[i] : i), b = 24 * i;
            if (!Arrays.equals(before.data, a, a + 24, after.array(), b, b + 24)) {
                fail("Changed vertex, UV, color or order at quad " + i + " of " + n);
            }
        }
    }

    private static final class Capture implements VertexConsumer {
        private final int[] data;
        private int offset;
        Capture(int n) { data = new int[n * 24]; }
        float center(int quad, int channel) {
            int i = 24 * quad + channel;
            return (Float.intBitsToFloat(data[i]) + Float.intBitsToFloat(data[i + 12])) / 2;
        }
        @Override public VertexConsumer addVertex(float x, float y, float z) {
            data[offset++] = Float.floatToRawIntBits(x);
            data[offset++] = Float.floatToRawIntBits(y);
            data[offset++] = Float.floatToRawIntBits(z);
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) {
            data[offset++] = Float.floatToRawIntBits(u);
            data[offset++] = Float.floatToRawIntBits(v);
            return this;
        }
        @Override public VertexConsumer setColor(int argb) {
            int rgba = (argb << 8) | (argb >>> 24);
            data[offset++] = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN ? Integer.reverseBytes(rgba) : rgba;
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { throw new AssertionError(); }
        @Override public VertexConsumer setUv1(int u, int v) { throw new AssertionError(); }
        @Override public VertexConsumer setUv2(int u, int v) { throw new AssertionError(); }
        @Override public VertexConsumer setNormal(float x, float y, float z) { throw new AssertionError(); }
        @Override public VertexConsumer setLineWidth(float width) { throw new AssertionError(); }
    }
}
