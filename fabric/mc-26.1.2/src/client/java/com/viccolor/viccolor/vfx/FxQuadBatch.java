// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.Arrays;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.ARGB;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Bounded vertex staging for the world passes. Store whole POSITION_TEX_COLOR quads
 * in pages. Sort the entire transparent pass before splitting uploads, so a page boundary
 * never changes the order of intersecting effects. Additive pages can be drained between
 * layers. For dense alpha passes, leave the vertices contiguous and sort only the GPU indices.
 */
final class FxQuadBatch implements FxMesh.Sink {
    static final int LIMIT = 65_536;
    private static final int PAGE_BITS = 11;
    private static final int PAGE_QUADS = 1 << PAGE_BITS;
    // Server + one editor, including a possible separate veil per layer.
    static final int SORT_LIMIT = FxServer.MAX_TOTAL + FxTemplate.MAX_POINTS
            + (FxServer.MAX_INSTANCES + 1) * FxTemplate.MAX_LAYERS;
    private static final int STRIDE = 6;
    private static final int QUAD = 4 * STRIDE;
    private static final int RADIX_BITS = 11;
    private static final int MASK = (1 << RADIX_BITS) - 1;
    private static final boolean LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    private static final boolean REORDER_VERTICES = Boolean.getBoolean("viccolor.indexed.disable");
    private static final int INDEX_THRESHOLD = 8192;
    private ByteBufferBuilder upload;
    private boolean sorted;
    private final int[][] pages = new int[(SORT_LIMIT + PAGE_QUADS - 1) / PAGE_QUADS][];
    private final int[] bins = new int[MASK + 1];
    private final Matrix4f pose;
    private final Vector3f position = new Vector3f();
    private int[] keys = new int[0], order, scratch;
    private int vertices;
    private int[] sortedPage;

    // A logical quad still advances vertices by four. A strip continuation actually
    // stores only its two new vertices. Each page owns up to PAGE_QUADS logical
    // quads even when compressed, so a write can never cross a page boundary.
    private final int[] skippedAtPage = new int[pages.length];
    private int[] firstVertex;
    private boolean packed;
    private int skipped;

    FxQuadBatch(Matrix4f pose) {
        this.pose = pose;
    }

    static boolean supports(VertexFormat format) {
        return format == DefaultVertexFormat.POSITION_TEX_COLOR
                && format.getVertexSize() == STRIDE * Integer.BYTES
                && format.getOffset(VertexFormatElement.POSITION) == 0
                && format.getOffset(VertexFormatElement.UV0) == 12
                && format.getOffset(VertexFormatElement.COLOR) == 20;
    }

    void beginLive(int bound, boolean sorted, boolean capturing) {
        begin(bound, sorted);
        packed = sorted && !capturing && !REORDER_VERTICES && bound >= INDEX_THRESHOLD && bound <= FxServer.MAX_TOTAL;
        if (packed && (firstVertex == null || firstVertex.length < bound))
            firstVertex = new int[Math.min(keys.length, FxServer.MAX_TOTAL)];
    }

    void begin(int bound, boolean sorted) {
        if (bound < 1 || bound > (sorted ? SORT_LIMIT : LIMIT)) throw new IllegalArgumentException("quad bound");
        vertices = 0;
        packed = false;
        skipped = 0;
        this.sorted = sorted;
        if (!sorted || keys.length >= bound) return;
        int capacity = Math.max(256, Integer.highestOneBit(bound - 1) << 1);
        keys = new int[capacity];
        order = new int[capacity];
        scratch = new int[capacity];
    }

    boolean wouldOverflow(int moreQuads) {
        return !sorted && (vertices >>> 2) + moreQuads > LIMIT;
    }

    void clear() {
        if (upload != null) {
            upload.close();
            upload = null;
        }
        Arrays.fill(pages, null);
        sortedPage = firstVertex = null;
        packed = false;
        skipped = vertices = 0;
        keys = order = scratch = new int[0];
    }

    // No quad straddles a page. Resolve the page, pack shared colors and advance the
    // cursor once per primitive. Keep the generic vertex route for arbitrary silk bands.
    private int[] page(int vertex) {
        int i = vertex >>> (PAGE_BITS + 2);
        int[] data = pages[i];
        if (data == null) pages[i] = data = new int[PAGE_QUADS * QUAD];
        return data;
    }

    private int offset(int logical, boolean joined) {
        int local = logical & (4 * PAGE_QUADS - 1);
        if (!packed) return local * STRIDE;
        int page = logical >>> (PAGE_BITS + 2);
        if (local == 0) skippedAtPage[page] = skipped;
        int k = local - (skipped - skippedAtPage[page]);
        if ((logical & 3) == 0) {
            int first = logical - skipped;
            // Negative entries describe a pair, nonnegative entries a complete quad.
            firstVertex[logical >>> 2] = joined ? ~first : first;
            if (joined) skipped += 2;
        }
        return k * STRIDE;
    }

    private void joinedKey(int[] data, int k) {
        int q = vertices >>> 2;
        int pg = q >>> PAGE_BITS;
        // vertex 0 is the previous quad's vertex 1. The last put wrote vertex 2.
        if (k == 0) {
            data = pages[pg-1];
            k = (4 * PAGE_QUADS - (skippedAtPage[pg] - skippedAtPage[pg-1])) * STRIDE;
        }
        key(data, k - (firstVertex[q-1] < 0 ? 2 : 3) * STRIDE, q);
    }

    private static int rgba(int color) {
        int abgr = ARGB.toABGR(color);
        return LITTLE_ENDIAN ? abgr : Integer.reverseBytes(abgr);
    }

    private void put(int[] data, int i, float x, float y, float z, float u, float v, int rgba) {
        pose.transformPosition(x, y, z, position);
        data[i] = Float.floatToRawIntBits(position.x);
        data[i+1] = Float.floatToRawIntBits(position.y);
        data[i+2] = Float.floatToRawIntBits(position.z);
        data[i+3] = Float.floatToRawIntBits(u);
        data[i+4] = Float.floatToRawIntBits(v);
        data[i+5] = rgba;
    }

    @Override public void sprite(float left, float bottom, float right, float top, float z,
                                 float u0, float v0, float u1, float v1, int color) {
        int[] data = page(vertices);
        int k = offset(vertices, false);
        int packed = rgba(color);
        put(data, k, left, bottom, z, u0, v1, packed);
        put(data, k+6, right, bottom, z, u1, v1, packed);
        put(data, k+12, right, top, z, u1, v0, packed);
        if (sorted) key(data, k, vertices >>> 2);
        put(data, k+18, left, top, z, u0, v0, packed);
        vertices += 4;
    }

    @Override public void segment(float ax, float ay, float az, float bx, float by, float bz,
                                  float x0, float y0, float x1, float y1, float u, float v0, float v1, int c0, int c1,
                                  boolean connected) {
        int[] data = page(vertices);
        int k = offset(vertices, connected);
        int b = rgba(c1);
        if (packed && connected) {
            put(data, k, bx - x1, by - y1, bz, u, v0, b);
            put(data, k+6, bx + x1, by + y1, bz, u, v1, b);
            joinedKey(data, k);
            vertices += 4;
            return;
        }
        int a = rgba(c0);
        put(data, k, ax - x0, ay - y0, az, u, v0, a);
        put(data, k+6, bx - x1, by - y1, bz, u, v0, b);
        put(data, k+12, bx + x1, by + y1, bz, u, v1, b);
        if (sorted) key(data, k, vertices >>> 2);
        put(data, k+18, ax + x0, ay + y0, az, u, v1, a);
        vertices += 4;
    }

    // Adjacent silk cells share the previous pair in the same material pass, including
    // the transformed positions, mapped UVs and color. A clip or a new strip breaks the run.
    @Override public void band(FxMesh.Draw d, int i, int tile, float gain, boolean connected) {
        int[] data = page(vertices);
        int k = offset(vertices, connected);
        float u = FxAtlas.u(tile), v = FxAtlas.v(tile);
        boolean halo = tile == FxAtlas.SHEEN;
        if (packed && connected) {
            silk(data, k, d, i-1, u, v, gain, halo);
            silk(data, k+6, d, i, u, v, gain, halo);
            joinedKey(data, k);
            vertices += 4;
            return;
        }
        if (connected) {
            int[] prior = k == 0 ? pages[(vertices >>> (PAGE_BITS + 2)) - 1] : data;
            int before = k == 0 ? prior.length - QUAD : k - QUAD;
            System.arraycopy(prior, before + STRIDE, data, k, STRIDE);
            System.arraycopy(prior, before + STRIDE*2, data, k + STRIDE*3, STRIDE);
        } else {
            silk(data, k, d, i-3, u, v, gain, halo);
            silk(data, k+18, d, i-2, u, v, gain, halo);
        }
        silk(data, k+6, d, i-1, u, v, gain, halo);
        silk(data, k+12, d, i, u, v, gain, halo);
        if (sorted) key(data, k, vertices >>> 2);
        vertices += 4;
    }

    private void silk(int[] data, int offset, FxMesh.Draw d, int i, float u, float v, float gain, boolean halo) {
        put(data, offset, d.x[i], d.y[i], d.z[i], u + FxMesh.DU * (d.frame.index[i] / 65535f),
                v + FxMesh.DV * d.frame.size[i], rgba(d.color(i, gain, halo)));
    }

    @Override public void vertex(float x, float y, float z, float u, float v, int color) {
        int i = vertices++;
        int[] data = page(i);
        int k = offset(i, false);
        put(data, k, x, y, z, u, v, rgba(color));
        if (sorted && (i & 3) == 2) key(data, k - 2 * STRIDE, i >>> 2);
    }

    private void key(int[] data, int first, int q) {
        // The game takes the midpoint of vertices 0 and 2 after the full float transform.
        float cx = .5f * (Float.intBitsToFloat(data[first]) + position.x);
        float cy = .5f * (Float.intBitsToFloat(data[first+1]) + position.y);
        float cz = .5f * (Float.intBitsToFloat(data[first+2]) + position.z);
        float distance = Vector3f.distanceSquared(0, 0, 0, cx, cy, cz);
        keys[q] = Float.floatToIntBits(distance) ^ Integer.MAX_VALUE;
    }

    /** Three stable radix passes retain submission order at equal distances. */
    private int[] sort(int n) {
        int[] src = order, dst = scratch;
        int variation = 0;
        for (int i = 0; i < n; i++) {
            src[i] = i;
            variation |= keys[i] ^ keys[0];
        }
        for (int shift = 0; shift < 31; shift += RADIX_BITS) {
            if (((variation >>> shift) & MASK) == 0) continue;
            Arrays.fill(bins, 0);
            for (int i = 0; i < n; i++) bins[(keys[i] >>> shift) & MASK]++;
            int next = 0;
            for (int b = 0; b < bins.length; b++) {
                int count = bins[b];
                bins[b] = next;
                next += count;
            }
            for (int i = 0; i < n; i++) {
                int j = src[i];
                dst[bins[(keys[j] >>> shift) & MASK]++] = j;
            }
            int[] old = src;
            src = dst;
            dst = old;
        }
        return src;
    }

    void writeTo(IntBuffer target) {
        if (skipped != 0) throw new IllegalStateException("Requires index stream");
        if ((vertices & 3) != 0) throw new IllegalStateException("Incomplete quad");
        int n = vertices >>> 2;
        writeRange(target, sorted ? sort(n) : null, 0, n);
    }

    private void writeRange(IntBuffer target, int[] indices, int first, int end) {
        if (indices == null) {
            for (int q = first; q < end; q += PAGE_QUADS) {
                target.put(pages[q >>> PAGE_BITS], 0, Math.min(PAGE_QUADS, end - q) * QUAD);
            }
            return;
        }
        // Coalesce small indexed transfers into one native copy per page.
        if (sortedPage == null) sortedPage = new int[PAGE_QUADS * QUAD];
        while (first < end) {
            int limit = Math.min(end, first + PAGE_QUADS);
            int length = 0;
            for (; first < limit; first++) {
                int q = indices[first];
                System.arraycopy(pages[q >>> PAGE_BITS], (q & (PAGE_QUADS - 1)) * QUAD, sortedPage, length, QUAD);
                length += QUAD;
            }
            target.put(sortedPage, 0, length);
        }
    }

    void draw(RenderType type, FxRetained retained) {
        if (vertices == 0) return;
        if (upload == null) upload = new ByteBufferBuilder(256 * 1024);
        if ((vertices & 3) != 0) throw new IllegalStateException("Incomplete quad");
        int n = vertices >>> 2;
        int[] indices = sorted ? sort(n) : null;
        // Only stream indices for dense, moving alpha layers. Cached frames retain
        // conventional vertex order, so they need no per-scene index storage.
        if (packed && (skipped > 0 || n >= INDEX_THRESHOLD)) {
            indexed(type, indices, n, retained);
            skipped = vertices = 0;
            return;
        }
        for (int first = 0; first < n; first += LIMIT) {
            submit(type, indices, first, Math.min(n, first + LIMIT), retained);
        }
        vertices = 0;
    }

    static void indexOrder(IntBuffer target, int[] order, int n) {
        for (int i = 0; i < n; i++) {
            int first = order[i] << 2;
            target.put(first).put(first+1).put(first+2).put(first+2).put(first+3).put(first);
        }
    }

    int vertexCount() { return vertices - skipped; }

    void writeIndexed(IntBuffer out, IntBuffer elements) {
        if (!packed || (vertices & 3) != 0) throw new IllegalStateException("Not an indexed mesh");
        int n = vertices >>> 2;
        writeIndexed(out, elements, sort(n), n);
    }

    private void writeIndexed(IntBuffer out, IntBuffer elements, int[] sortedQuads, int n) {
        if (skipped == 0) {
            writeRange(out, null, 0, n);
            indexOrder(elements, sortedQuads, n);
            return;
        }
        for (int pg = 0, q = 0; q < n; pg++, q += PAGE_QUADS) {
            int end = Math.min(n, q + PAGE_QUADS);
            int saved = (end == n ? skipped : skippedAtPage[pg+1]) - skippedAtPage[pg];
            out.put(pages[pg], 0, (4 * (end-q) - saved) * STRIDE);
        }
        for (int i = 0; i < n; i++) {
            int q = sortedQuads[i], a = firstVertex[q];
            if (a < 0) {
                int b = ~a, prev = firstVertex[q-1];
                int p = prev < 0 ? ~prev : prev + 1;
                elements.put(p).put(b).put(b+1).put(b+1).put(p+1).put(p);
            } else {
                elements.put(a).put(a+1).put(a+2).put(a+2).put(a+3).put(a);
            }
        }
    }

    private void indexed(RenderType type, int[] indices, int n, FxRetained retained) {
        int vertexBytes = vertexCount() * STRIDE * Integer.BYTES;
        int indexBytes = n * 6 * Integer.BYTES;
        upload.reserve(vertexBytes + indexBytes);
        try (var data = upload.build()) {
            var raw = data.byteBuffer();
            var vb = raw.slice(0, vertexBytes).order(ByteOrder.nativeOrder());
            var ib = raw.slice(vertexBytes, indexBytes).order(ByteOrder.nativeOrder());
            writeIndexed(vb.asIntBuffer(), ib.asIntBuffer(), indices, n);
            var format = type.format();
            var vertexBuffer = format.uploadImmediateVertexBuffer(vb);
            var indexBuffer = format.uploadImmediateIndexBuffer(ib);
            retained.drawPage(type, vertexBuffer, indexBuffer, VertexFormat.IndexType.INT, n * 6);
        }
    }

    private void submit(RenderType type, int[] indices, int first, int end, FxRetained retained) {
        int count = (end - first) * 4;
        // Exact reservation. The result owns the storage until RenderType finishes the draw.
        upload.reserve(count * STRIDE * Integer.BYTES);
        var data = upload.build();
        MeshData mesh;
        try {
            writeRange(data.byteBuffer().order(ByteOrder.nativeOrder()).asIntBuffer(), indices, first, end);
            retained.capture(type, data.byteBuffer(), count / 4 * 6);
            mesh = new MeshData(data, new MeshData.DrawState(type.format(), count, count / 4 * 6,
                    VertexFormat.Mode.QUADS, VertexFormat.IndexType.least(count)));
        } catch (RuntimeException | Error failure) {
            data.close();
            throw failure;
        }
        // RenderType.draw uploads the data and closes the mesh, including on draw failure.
        type.draw(mesh);
    }
}
