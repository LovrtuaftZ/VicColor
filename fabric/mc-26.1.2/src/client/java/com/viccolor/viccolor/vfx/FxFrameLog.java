// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;

/**
 * Optional bounded client diagnostics. Recording does not log commands, projects, positions
 * or player data. Render-thread hooks allocate no objects per frame and do no file I/O.
 */
public final class FxFrameLog {
    private static final int LIMIT = 60_000;
    private static final int WIDTH = 18;
    private static final int LOADING = 12;
    private static FxFrameLog current;
    private static volatile boolean writing;
    private final int[] rows;
    private final long opened, duration;
    private long start, render, renderEnd, present, presentNs, world, stage;
    private long waitStart, maxWait;
    private boolean loadingAtStart;
    private int n;
    private int fields, draws, culled, quads, reused;

    FxFrameLog(int seconds, long opened) {
        this.rows = new int[LIMIT * WIDTH];
        this.duration = seconds * 1_000_000_000L;
        this.opened = opened;
    }

    static int start(FabricClientCommandSource source, int seconds) {
        if (current != null || writing) { source.sendError(msg("profile.busy")); return 0; }
        current = new FxFrameLog(seconds, System.nanoTime());
        source.sendFeedback(msg("profile.start",seconds));
        return 1;
    }
    static int stop(FabricClientCommandSource source) {
        if (current == null) { source.sendError(msg("profile.off")); return 0; }
        finish();
        return 1;
    }

    public static void begin() {
        FxFrameLog s = current;
        if (s == null) return;
        s.beginFrame(System.nanoTime(), Minecraft.getInstance().getOverlay() instanceof LoadingOverlay);
    }

    void beginFrame(long now, boolean loading) {
        start = now;
        loadingAtStart = loading;
        fields = draws = culled = quads = reused = 0;
        render = renderEnd = present = world = stage = 0;
        waitStart = 0;
        maxWait = presentNs = -1;
    }

    public static void render(boolean begin) {
        FxFrameLog s = current;
        if (s == null) return;
        if (begin) s.render = System.nanoTime();
        else s.renderEnd = System.nanoTime();
    }

    public static void present(boolean begin) {
        FxFrameLog s = current;
        if (s == null) return;
        if (begin) s.present = System.nanoTime();
        else if (s.present != 0) s.presentNs = System.nanoTime()-s.present;
    }

    public static void fence(boolean begin) {
        FxFrameLog s = current;
        if (s == null) return;
        if (begin) s.waitStart = System.nanoTime();
        else if (s.waitStart != 0) s.maxWait = Math.max(s.maxWait,System.nanoTime()-s.waitStart);
    }

    static long timer() { return current == null ? 0 : System.nanoTime(); }
    static void add(long since, boolean inWorld) {
        if (since == 0 || current == null) return;
        long elapsed = System.nanoTime()-since;
        if (inWorld) current.world += elapsed;
        else current.stage += elapsed;
    }

    static void workload(int fields, int draws, int culled, int quads, int reused) {
        FxFrameLog s = current;
        if (s == null) return;
        s.fields += fields;
        s.draws += draws;
        s.culled += culled;
        s.quads += quads;
        s.reused += reused;
    }

    public static void end() {
        FxFrameLog s = current;
        if (s == null || s.start == 0) return;
        long end = System.nanoTime();
        Minecraft mc = Minecraft.getInstance();
        s.record(end, FxClient.worldCount(), FxClient.preview() != null || mc.screen instanceof FxShowScreen, mc.isWindowActive(),
                mc.getOverlay() instanceof LoadingOverlay);
        if (end-s.opened >= s.duration || s.n == LIMIT) finish();
    }

    private static int micros(long ns) { return ns < 0 ? -1 : (int)Math.min(Integer.MAX_VALUE,ns/1000); }

    void record(long end, int scenes, boolean editor, boolean focused, boolean loadingAtEnd) {
        int i = n++ * WIDTH;
        rows[i++] = micros(start - opened);
        rows[i++] = micros(end - start);
        rows[i++] = render == 0 ? -1 : micros(render-start);
        rows[i++] = renderEnd == 0 || render == 0 ? -1 : micros(renderEnd-render);
        rows[i++] = renderEnd == 0 ? -1 : micros(end-renderEnd);
        rows[i++] = micros(presentNs);
        rows[i++] = micros(maxWait);
        rows[i++] = micros(world);
        rows[i++] = micros(stage);
        rows[i++] = scenes;
        rows[i++] = editor ? 1 : 0;
        rows[i++] = focused ? 1 : 0;
        // Keep both edges of a reload, including the frame that clears the overlay.
        rows[i++] = loadingAtStart || loadingAtEnd ? 1 : 0;
        rows[i++] = fields;
        rows[i++] = draws;
        rows[i++] = culled;
        rows[i++] = quads;
        rows[i] = reused;
    }

    static void finish() {
        FxFrameLog log = current;
        current = null;
        if (log == null) return;
        Minecraft client = Minecraft.getInstance();
        writing = true;
        Thread.ofPlatform().name("viccolor-frames").daemon(false).start(() -> {
            try {
                var logs = FabricLoader.getInstance().getGameDir().resolve("logs");
                Files.createDirectories(logs);
                Path path = Files.createTempFile(logs,"viccolor-frames-",".tsv");
                Summary result = log.save(path);
                LogUtils.getLogger().info("VicColor frame report {} {}", path.getFileName(), result);
                client.execute(() -> {
                    if (client.player == null) return;
                    var summary = msg("profile.done",result.frames,ms(result.p95),ms(result.p99),
                            ms(result.max),result.longFrames,path.getFileName().toString());
                    if (result.loadingFrames > 0) {
                        summary.append(" ").append(msg("profile.loading", result.loadingFrames,
                                result.loadingLongFrames, result.loadingFrames == result.frames
                                        ? "—" : ms(result.maxWithoutLoading) + " ms"));
                    }
                    client.gui.getChat().addClientSystemMessage(summary);
                });
            } catch (IOException | RuntimeException ex) {
                LogUtils.getLogger().warn("Failed to write VicColor frame report",ex);
                client.execute(() -> { if (client.player != null) client.gui.getChat().addClientSystemMessage(msg("profile.error")); });
            } finally { writing = false; }
        });
    }

    record Summary(int frames, int p95, int p99, int max, int longFrames,
                   int loadingFrames, int loadingLongFrames, int maxWithoutLoading) {}

    private static String ms(int us) { return String.format(Locale.ROOT,"%.2f", us/1000.0); }

    Summary save(Path path) throws IOException {
        int[] elapsed = new int[n];
        int slow = 0, loading = 0, loadingSlow = 0, otherMax = 0;
        try (var out = Files.newBufferedWriter(path)) {
            out.write("since_us\tframe_us\tbefore_render_us\trender_us\tafter_render_us\tpresent_us\tmax_gl_wait_us\tfx_world_us\tfx_stage_us\tworld_count\teditor\tfocused\tloading\tfx_field_points\tfx_field_draws\tfx_culled\tfx_quads\tfx_reused\n");
            for (int i=0; i<n; i++) {
                elapsed[i] = rows[i*WIDTH+1];
                if (elapsed[i] > 16667) slow++;
                if (rows[i * WIDTH + LOADING] != 0) {
                    loading++;
                    if (elapsed[i] > 16667) loadingSlow++;
                } else {
                    otherMax = Math.max(otherMax,elapsed[i]);
                }
                for (int j=0; j<WIDTH; j++) {
                    if (j>0) out.write('\t');
                    out.write(Integer.toString(rows[i*WIDTH+j]));
                }
                out.write('\n');
            }
        }
        if (n == 0) return new Summary(0,0,0,0,0,0,0,0);
        Arrays.sort(elapsed);
        return new Summary(n,elapsed[(95*n-1)/100],elapsed[(99*n-1)/100],elapsed[n-1],slow,
                loading,loadingSlow,otherMax);
    }
}
