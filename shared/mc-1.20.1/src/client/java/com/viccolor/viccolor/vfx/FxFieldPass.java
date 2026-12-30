// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import java.util.Arrays;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;

import static org.lwjgl.opengl.GL32C.*;

/** Draw 256 billboards per instance using the same std140 layout and seeds as the authoring build. */
final class FxFieldPass {
    static final int BYTES = 11 * 16;
    private static final int TILE = 256;
    private static final boolean SOFTWARE = Boolean.getBoolean("viccolor.field.software");
    private static int program, vao, indices, projectionBuffer, fieldBuffer;
    private static boolean failed;

    private Block[] blocks = new Block[8], batch = new Block[0];
    private int active;
    int points, draws;

    void begin() { active = points = draws = 0; }

    static boolean available() {
        if (SOFTWARE || failed || !RenderSystem.isOnRenderThread() || !GL.getCapabilities().OpenGL32) return false;
        if (program != 0) return true;
        int old = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            program = FxGl.link("field");
            glUniformBlockBinding(program, glGetUniformBlockIndex(program, "Projection"), 0);
            glUniformBlockBinding(program, glGetUniformBlockIndex(program, "Field"), 1);
            vao = glGenVertexArrays();
            indices = glGenBuffers();
            projectionBuffer = glGenBuffers();
            fieldBuffer = glGenBuffers();
            glBindVertexArray(vao);
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indices);
            var data = stack.mallocShort(6 * TILE);
            for (int i = 0; i < TILE * 4; i += 4) {
                data.put((short)i).put((short)(i+1)).put((short)(i+2))
                    .put((short)i).put((short)(i+2)).put((short)(i+3));
            }
            glBufferData(GL_ELEMENT_ARRAY_BUFFER, data.flip(), GL_STATIC_DRAW);
            return true;
        } catch (RuntimeException ex) {
            disable(ex);
            return false;
        } finally {
            glBindVertexArray(old);
        }
    }

    void add(FxField f, FxScene.Layer layer, double x, double y, double z, Matrix3f view, float pixel) {
        if (active == blocks.length) blocks = Arrays.copyOf(blocks, active * 2);
        if (blocks[active] == null) blocks[active] = new Block();
        blocks[active++].set(f, layer, x, y, z, view, pixel, layer.facing);
    }

    void draw(Matrix4f projection) {
        if (active == 0) return;
        if (batch.length != active) batch = new Block[active];
        System.arraycopy(blocks, 0, batch, 0, active);
        FxFieldBudget.constrain(batch, FxFieldBudget.limit);
        submit(batch, projection);
    }

    void submit(Block[] data, Matrix4f projection) {
        if (data.length == 0 || !available()) return;
        int previous = glGetInteger(GL_UNIFORM_BUFFER_BINDING);
        var p = new Binding(0);
        var b = new Binding(1);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var bytes = stack.malloc(BYTES);
            glUseProgram(program);
            glBindVertexArray(vao);
            glBlendFuncSeparate(GL_ONE, GL_ONE, GL_ZERO, GL_ONE);
            glBindBufferBase(GL_UNIFORM_BUFFER, 0, projectionBuffer);
            glBufferData(GL_UNIFORM_BUFFER, projection.get(stack.mallocFloat(16)), GL_STREAM_DRAW);
            glBindBufferBase(GL_UNIFORM_BUFFER, 1, fieldBuffer);
            for (Block block : data) {
                int n = block.visible;
                if (n <= 0) continue;
                block.write(bytes.clear());
                glBufferData(GL_UNIFORM_BUFFER, bytes.flip(), GL_STREAM_DRAW);
                glDrawElementsInstanced(GL_TRIANGLES, 6 * Math.min(TILE,n), GL_UNSIGNED_SHORT, 0L, (n+TILE-1)/TILE);
                points += n;
                draws++;
            }
        } catch (RuntimeException e) {
            disable(e);
        } finally {
            b.restore();
            p.restore();
            glBindBuffer(GL_UNIFORM_BUFFER, previous);
        }
    }

    private record Binding(int index, int id, long offset, long length) {
        Binding(int n) {
            this(n, glGetIntegeri(GL_UNIFORM_BUFFER_BINDING,n), glGetInteger64i(GL_UNIFORM_BUFFER_START,n),
                    glGetInteger64i(GL_UNIFORM_BUFFER_SIZE,n));
        }
        void restore() {
            if (id != 0 && length > 0) glBindBufferRange(GL_UNIFORM_BUFFER,index,id,offset,length);
            else glBindBufferBase(GL_UNIFORM_BUFFER,index,id);
        }
    }

    private static void disable(RuntimeException e) {
        LogUtils.getLogger().warn("VicColor field shader unavailable, using bounded software samples", e);
        failed = true;
    }

    void clear() {
        RenderSystem.assertOnRenderThread();
        if (program != 0) glDeleteProgram(program);
        if (indices != 0) glDeleteBuffers(indices);
        if (vao != 0) glDeleteVertexArrays(vao);
        if (projectionBuffer != 0) glDeleteBuffers(projectionBuffer);
        if (fieldBuffer != 0) glDeleteBuffers(fieldBuffer);
        vao = indices = program = fieldBuffer = projectionBuffer = 0;
        failed = false;
        begin();
    }

    static final class Block {
        final Matrix4f placement = new Matrix4f();
        int mode, seed, visible, stride, color, accent, aura, surface;
        float arms, turns, spin, flow, noise, size, pixel, intensity, glow, spread, limit;

        void set(FxField f, FxScene.Layer layer, double ax, double ay, double az, Matrix3f m, float pixel, boolean facing) {
            FxPose p = f.pose;
            double x = p.x(0,0,0), y = p.y(0,0,0), z = p.z(0,0,0);
            for (int i = 0; i < 4; i++) {
                double u = i == 0 ? f.radius : 0, v = i == 1 ? f.radius : 0, d = i == 2 ? f.depth : 0;
                double a = f.plane.equals("yz") ? d : u;
                double b = f.plane.equals("yz") ? u : f.plane.equals("xz") ? d : v;
                double c = f.plane.equals("xy") || f.plane.equals("view") ? d : v;
                double dx = i == 3 ? x : p.x(a,b,c)-x;
                double dy = i == 3 ? y : p.y(a,b,c)-y;
                double dz = i == 3 ? z : p.z(a,b,c)-z;
                double vx = facing ? dx : m.m00*dx + m.m10*dy + m.m20*dz;
                double vy = facing ? dy : m.m01*dx + m.m11*dy + m.m21*dz;
                double vz = facing ? dz : m.m02*dx + m.m12*dy + m.m22*dz;
                if (i == 3) { vx += ax; vy += ay; vz += az; }
                placement.set(i,0,(float) vx).set(i,1,(float) vy).set(i,2,(float) vz).set(i,3,i == 3 ? 1 : 0);
            }
            mode = f.shape; seed = f.seed; visible = f.visible; stride = f.stride;
            arms = f.arms; turns = (float) f.turns; spin = (float) f.spin; flow = (float) f.flow;
            noise = (float) f.noise; size = (float) f.size; this.pixel = pixel;
            double spacing = f.radius * f.scale / (f.size * Math.sqrt(f.count));
            intensity = (float) (f.alpha * Math.min(1, Math.max(.025, 1.25 * Math.pow(spacing, 1.65))));
            // At low resolution the rasterizer expands tiny stars to cover a pixel.
            // Compensate dense unresolved regions for this extra additive coverage.
            double pitch = f.radius * f.scale / Math.sqrt(f.count);
            double footprint = Math.abs(az) * pixel;
            if (footprint > pitch) intensity *= (float) Math.sqrt(Math.max(.0625, pitch / footprint));
            color = f.color; accent = f.accent; aura = layer.aura; surface = layer.surface;
            glow = (float) Math.min(6, layer.glow * f.gain); spread = layer.spread;
            // Limit overdraw when an observer flies inside a million-point performance.
            limit = (float) Math.min(20, Math.max(2.6, Math.sqrt(5_000_000.0 / f.count)));
        }


        private static void rgba(ByteBuffer b, int c) {
            b.putFloat((c >>> 16 & 255)/255f).putFloat((c >>> 8 & 255)/255f)
             .putFloat((c & 255)/255f).putFloat((c >>> 24)/255f);
        }

        void write(ByteBuffer data) {
            for (int c = 0; c < 4; c++) {
                for (int r = 0; r < 4; r++) data.putFloat(placement.get(c,r));
            }
            data.putInt(mode).putInt(seed).putInt(visible).putInt(stride);
            data.putFloat(arms).putFloat(turns).putFloat(spin).putFloat(flow);
            data.putFloat(noise).putFloat(size).putFloat(pixel).putFloat(intensity);
            rgba(data, color);
            rgba(data, accent);
            rgba(data, aura);
            data.putFloat(glow).putFloat(spread).putFloat(surface).putFloat(limit);
        }
    }
}
