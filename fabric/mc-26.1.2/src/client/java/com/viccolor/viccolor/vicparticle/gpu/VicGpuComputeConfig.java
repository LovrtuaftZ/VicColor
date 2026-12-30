// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.platform.VicColorPaths;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/** {@code config/viccolor_gpu.properties}：GPU Compute / Phase 6 剔除与间接绘制。 */
public final class VicGpuComputeConfig {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Path CONFIG_PATH =
            VicColorPaths.configDir().getParent().resolve("viccolor_gpu.properties");

    private static boolean enableCompute = true;
    private static boolean enableExprCompile = true;
    private static boolean enableGpuCull = true;
    private static boolean enableIndirectDraw = true;
    private static boolean enableIrisHybrid = false;
    private static boolean enablePerfLogging = true;
    private static boolean debug;
    private static boolean showParticleHud;
    private static boolean enableRefreshInstanced = true;
    private static boolean enableIrisInstanced = false;
    private static boolean enableViewSpaceBillboard = false;
    private static boolean enableTripleBuffer = true;
    private static boolean enableWorkerRenderPack = true;
    /** P3：Sodium 下 opt-in 视锥剔除（矩阵与 instanced draw 同源）。 */
    private static boolean enableFrustumCullSodium = false;
    /** P4-1：公式 GPU sim 跳过全量 SSBO readback；draw 读 GPU，死亡由 CPU lifetime 回收。 */
    private static boolean enableSimZeroReadback = false;
    /** P4-2：compute 读 A 写 B，draw 读 swap 后缓冲；零读回时自动开启。 */
    private static boolean enableSimPingPong = false;
    /** P4 W4-A：clear 后 shrink GPU 峰值缓冲（SSBO / instance VBO / triple-buffer）。 */
    private static boolean enableGpuShrinkOnClear = true;
    /** P4 RenderDoc：ping-pong / 零 readback 审计 + KHR_debug 标记（或 debug=true）。 */
    private static boolean enableSimDebugAudit = false;
    /** P5：Refresh 点云模板 SSBO + compute 变换（替代每帧 CPU packPoints）。 */
    private static boolean enableRefreshGpuTransform = true;
    /** P5：low / balanced / high / ultra；解析后映射 GPU 开关，单项配置可覆盖。 */
    private static String qualityPreset = "balanced";
    private static float irisEmissiveStrength = 2.5f;
    private static int vramBudgetMb = 256;
    /** P5-3：特效级 LOD — 距离 > D₁ 停 draw，> D₂ 停 sim。 */
    private static boolean enableEffectLod = true;
    /** P3-5：发射器 bounds 球 vs 视锥；屏外 SIM_ONLY（仍 sim 直到 D₂）。 */
    private static boolean enableEmitterFrustumCull = true;
    private static double effectLodDrawDistance = 96.0;
    private static double effectLodSimDistance = 160.0;
    private static float effectLodBoundsRadius = 4.0f;
    /** P5-4：Refresh 远距离 stride 抽稀。 */
    private static boolean enableRefreshDecimation = true;
    private static double refreshDecimationDistance = 48.0;
    private static int refreshDecimationStride = 2;
    /** P5-5：大批量静态 script spawn 编译为 Refresh GPU 路径。 */
    private static boolean enableScriptStaticCompile = true;
    /** P6-1：Sodium 下 GPU sim 走 SSBO draw，跳过 tick draw-sync readback。 */
    private static boolean enableGpuDrawSsboSample = true;
    /** P6-3：attribute cull 从 instance VBO 直传 SSBO，跳过 CPU snapshot。 */
    private static boolean enableAttributeCullSsboInput = true;
    /** P6-6：Iris 粒子 pass 内试验 PMB/三重缓冲（默认关）。 */
    private static boolean enableIrisPmbExperimental = false;

    private VicGpuComputeConfig() {}

    public static boolean enableCompute() {
        return enableCompute;
    }

    public static boolean enableExprCompile() {
        return enableCompute && enableExprCompile;
    }

    public static boolean enableGpuCull() {
        return enableCompute && enableGpuCull;
    }

    /**
     * 是否启用视锥剔除（GPU 或 Legacy CPU）。Iris 光影下默认关闭；Sodium 需
     * {@link #enableFrustumCullSodium()} opt-in。
     */
    public static boolean useFrustumCull() {
        if (!enableGpuCull()) {
            return false;
        }
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            return false;
        }
        if (FabricLoader.getInstance().isModLoaded("sodium")) {
            return enableFrustumCullSodium;
        }
        return true;
    }

    /** P3：Sodium 环境下启用 GPU / CPU 视锥剔除（默认 false，验收后改 true）。 */
    public static boolean enableFrustumCullSodium() {
        return enableFrustumCullSodium;
    }

    /** Quad 提取读取 Java 实例，必须让每个模拟 tick 的结果对 CPU 可见。 */
    public static boolean enableSimZeroReadback() {
        return enableCompute && enableSimZeroReadback && !VicGpuRenderRouting.usesQuadState();
    }

    /** P4-2：双 SSBO ping-pong；{@link #enableSimZeroReadback()} 为 true 时强制开启。 */
    public static boolean enableSimPingPong() {
        return enableCompute && (enableSimPingPong || enableSimZeroReadback());
    }

    /**
     * 是否加载并使用 SSBO instanced draw（draw 读 GPU particle SSBO）。
     *
     * <p>P6-1：{@link #enableGpuDrawSsboSample()} 为 true 时在 Sodium 启用 SSBO draw。  
     * Iris 光影须 {@link #enableIrisInstanced()} opt-in（否则 Legacy BufferBuilder）。
     */
    public static boolean useSsboInstancedDraw() {
        if (!enableCompute() || VicGpuRenderRouting.usesQuadState()) {
            return false;
        }
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            return enableGpuDrawSsboSample() && enableIrisInstanced();
        }
        if (enableGpuDrawSsboSample()) {
            return true;
        }
        return !FabricLoader.getInstance().isModLoaded("sodium");
    }

    /**
     * P6-1：本帧 billboard 实际走 SSBO draw + 零读回（非 Legacy / draw-sync）。
     *
     * <p>Iris 且 {@code enable_iris_instanced=false} 时为 false：tick 末 readback 同步 instance 供 Legacy。
     */
    public static boolean useGpuSimSsboDrawPath() {
        if (!enableGpuDrawSsboSample() || !VicGpuSsboInstancedShader.isReady()) {
            return false;
        }
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            return enableIrisInstanced();
        }
        return true;
    }

    public static boolean enableGpuDrawSsboSample() {
        return enableCompute && enableGpuDrawSsboSample && !VicGpuRenderRouting.usesQuadState();
    }

    public static boolean enableAttributeCullSsboInput() {
        return enableGpuCull() && enableAttributeCullSsboInput;
    }

    public static boolean enableIrisPmbExperimental() {
        return enableIrisPmbExperimental;
    }

    /** P4 W4-A：{@code /particlevic clear} 后释放峰值 GPU 缓冲。 */
    public static boolean enableGpuShrinkOnClear() {
        return enableGpuShrinkOnClear;
    }

    /** P4 RenderDoc：记录 binding / readback；{@code debug=true} 时自动开启。 */
    public static boolean enableSimDebugAudit() {
        return debug || enableSimDebugAudit;
    }

    /** P5：Refresh 点云 GPU transform（需 compute + instanced draw）。 */
    public static boolean enableRefreshGpuTransform() {
        return enableCompute && enableRefreshInstanced && enableRefreshGpuTransform;
    }

    public static boolean enableEffectLod() {
        return enableCompute && enableEffectLod;
    }

    public static boolean enableEmitterFrustumCull() {
        return enableEffectLod() && enableEmitterFrustumCull && useFrustumCull();
    }

    public static double effectLodDrawDistance() {
        return effectLodDrawDistance;
    }

    public static double effectLodSimDistance() {
        return effectLodSimDistance;
    }

    public static float effectLodBoundsRadius() {
        return effectLodBoundsRadius;
    }

    public static boolean enableRefreshDecimation() {
        return enableRefreshGpuTransform() && enableRefreshDecimation;
    }

    public static double refreshDecimationDistance() {
        return refreshDecimationDistance;
    }

    public static int refreshDecimationStride() {
        return Math.max(2, refreshDecimationStride);
    }

    /** P5-5：bench12k 类静态 spawn 首帧编译 Refresh，跳过后续 Python tick。 */
    public static boolean enableScriptStaticCompile() {
        return enableScriptStaticCompile;
    }

    public static String qualityPreset() {
        return qualityPreset;
    }

    /** Legacy（BufferBuilder）路径上的 CPU 视锥剔除。 */
    public static boolean enableLegacyCpuCull() {
        return useFrustumCull();
    }

    public static boolean enableIndirectDraw() {
        return enableCompute && enableGpuCull() && enableIndirectDraw && VicGpuGlCapabilities.isIndirectDrawSupported();
    }

    public static boolean enableIrisHybrid() {
        return enableIrisHybrid;
    }

    public static boolean enablePerfLogging() {
        return enablePerfLogging;
    }

    public static boolean debug() {
        return debug;
    }

    /** 始终显示粒子 Debug HUD（无需 F3）。{@code debug=true} 时仍可在 F3 下显示。 */
    public static boolean showParticleHud() {
        return showParticleHud;
    }

    public static boolean enableRefreshInstanced() {
        return enableRefreshInstanced;
    }

    /** Iris 光影：raw GL instancing 暂不可用（P1），true 时仍走 Legacy BufferBuilder。 */
    public static boolean enableIrisInstanced() {
        return enableIrisInstanced;
    }

    /** 无 Iris 时在 VS 内 view-space 展开 billboard（默认 true；Iris 路径始终用 BillboardMat）。 */
    public static boolean enableViewSpaceBillboard() {
        return enableViewSpaceBillboard;
    }

    /** P2：PMB 三重缓冲 + Fence；Iris 下 PMB 本身不可用时会自动回退。 */
    public static boolean enableTripleBuffer() {
        return enableTripleBuffer;
    }

    /** 旧快照既无前一帧坐标，也不包含 tick 结束后增删的实例。Quad 路径按帧读取活动列表。 */
    public static boolean enableWorkerRenderPack() {
        return enableWorkerRenderPack && !VicGpuRenderRouting.usesQuadState();
    }

    /** Iris 光影下粒子 HDR 发光倍率（参考 Nebula EmissiveStrength）。 */
    public static float irisEmissiveStrength() {
        return irisEmissiveStrength;
    }

    public static int vramBudgetMb() {
        return vramBudgetMb;
    }

    public static long vramBudgetBytes() {
        return (long) vramBudgetMb * 1024L * 1024L;
    }

    /** 由显存预算推算的最大粒子槽位数。 */
    public static int maxSlotsFromVramBudget() {
        long bytesPerSlot = VicGpuParticleRecordLayout.RECORD_BYTES + Integer.BYTES + 32L;
        if (enableSimPingPong()) {
            bytesPerSlot += VicGpuParticleRecordLayout.RECORD_BYTES;
        }
        long budgetBytes = (long) vramBudgetMb * 1024L * 1024L;
        int slots = (int) Math.min(65536, Math.max(4096, budgetBytes / bytesPerSlot));
        return slots;
    }

    public static void loadFromDisk() {
        VicGpuGlCapabilities.probe();
        if (!Files.isRegularFile(CONFIG_PATH)) {
            writeDefaultConfig();
        }
        boolean fileEnable = true;
        enableExprCompile = true;
        enableGpuCull = true;
        enableIndirectDraw = true;
        enableIrisHybrid = false;
        enablePerfLogging = true;
        debug = false;
        showParticleHud = false;
        enableRefreshInstanced = true;
        enableIrisInstanced = false;
        enableViewSpaceBillboard = false;
        enableTripleBuffer = true;
        enableWorkerRenderPack = true;
        enableFrustumCullSodium = false;
        enableSimZeroReadback = false;
        enableSimPingPong = false;
        enableGpuDrawSsboSample = true;
        enableAttributeCullSsboInput = true;
        enableIrisPmbExperimental = false;
        enableRefreshGpuTransform = true;
        qualityPreset = "balanced";
        irisEmissiveStrength = 2.5f;
        vramBudgetMb = 256;
        applyQualityPreset(qualityPreset);
        try (InputStream input = Files.newInputStream(CONFIG_PATH)) {
            String text = new String(input.readAllBytes());
            for (String line : text.split("\\R")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int eq = trimmed.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = trimmed.substring(0, eq).trim();
                String value = trimmed.substring(eq + 1).trim();
                switch (key) {
                    case "enable_compute" -> fileEnable = parseBool(value, true);
                    case "enable_expr_compile" -> enableExprCompile = parseBool(value, true);
                    case "enable_gpu_cull" -> enableGpuCull = parseBool(value, true);
                    case "enable_indirect_draw" -> enableIndirectDraw = parseBool(value, true);
                    case "enable_iris_hybrid" -> enableIrisHybrid = parseBool(value, false);
                    case "enable_perf_logging" -> enablePerfLogging = parseBool(value, true);
                    case "enable_refresh_instanced" -> enableRefreshInstanced = parseBool(value, true);
                    case "enable_iris_instanced" -> enableIrisInstanced = parseBool(value, false);
                    case "enable_viewspace_billboard" ->
                            enableViewSpaceBillboard = parseBool(value, false);
                    case "enable_triple_buffer" ->
                            enableTripleBuffer = parseBool(value, true);
                    case "enable_worker_render_pack" ->
                            enableWorkerRenderPack = parseBool(value, true);
                    case "enable_frustum_cull_sodium" ->
                            enableFrustumCullSodium = parseBool(value, false);
                    case "enable_sim_zero_readback" ->
                            enableSimZeroReadback = parseBool(value, false);
                    case "enable_sim_ping_pong" ->
                            enableSimPingPong = parseBool(value, false);
                    case "enable_gpu_shrink_on_clear" ->
                            enableGpuShrinkOnClear = parseBool(value, true);
                    case "enable_sim_debug_audit" ->
                            enableSimDebugAudit = parseBool(value, false);
                    case "enable_refresh_gpu_transform" ->
                            enableRefreshGpuTransform = parseBool(value, true);
                    case "quality_preset" -> applyQualityPreset(value.trim().toLowerCase());
                    case "iris_emissive_strength" ->
                            irisEmissiveStrength = parseFloat(value, 2.5f, 0.5f, 8.0f);
                    case "debug" -> debug = parseBool(value, false);
                    case "show_particle_hud" -> showParticleHud = parseBool(value, false);
                    case "vram_budget_mb" -> vramBudgetMb = parseInt(value, 256, 64, 2048);
                    case "enable_effect_lod" -> enableEffectLod = parseBool(value, true);
                    case "enable_emitter_frustum_cull" ->
                            enableEmitterFrustumCull = parseBool(value, true);
                    case "effect_lod_draw_distance" ->
                            effectLodDrawDistance = parseDouble(value, 96.0, 16.0, 512.0);
                    case "effect_lod_sim_distance" ->
                            effectLodSimDistance = parseDouble(value, 160.0, 32.0, 768.0);
                    case "effect_lod_bounds_radius" ->
                            effectLodBoundsRadius = parseFloat(value, 4.0f, 0.5f, 64.0f);
                    case "enable_refresh_decimation" ->
                            enableRefreshDecimation = parseBool(value, true);
                    case "refresh_decimation_distance" ->
                            refreshDecimationDistance = parseDouble(value, 48.0, 8.0, 256.0);
                    case "refresh_decimation_stride" ->
                            refreshDecimationStride = parseInt(value, 2, 2, 8);
                    case "enable_script_static_compile" ->
                            enableScriptStaticCompile = parseBool(value, true);
                    case "enable_gpu_draw_ssbo_sample" ->
                            enableGpuDrawSsboSample = parseBool(value, true);
                    case "enable_attribute_cull_ssbo_input" ->
                            enableAttributeCullSsboInput = parseBool(value, true);
                    case "enable_iris_pmb_experimental" ->
                            enableIrisPmbExperimental = parseBool(value, false);
                    default -> {}
                }
            }
        } catch (IOException ex) {
            LOGGER.warn("VicColor: failed to read {}, using defaults", CONFIG_PATH.getFileName());
        }
        enableCompute = fileEnable && VicGpuGlCapabilities.isComputeSupported();
        if (enableIrisHybrid && FabricLoader.getInstance().isModLoaded("sodium")) {
            enableIrisHybrid = false;
            LOGGER.info("VicColor GPU config: enable_iris_hybrid ignored (Sodium active)");
        }
        LOGGER.info(
                "VicColor GPU config: compute={} expr={} gpuCull={} frustumCull={} frustumCullSodium={} indirect={} simZeroReadback={} simPingPong={} gpuDrawSsbo={} attrCullSsbo={} refreshGpuTransform={} qualityPreset={} effectLod={} lodDraw={} lodSim={} emitterFrustumCull={} irisHybrid={} refreshInstanced={} irisInstanced={} viewSpaceBillboard={} tripleBuffer={} workerPack={} irisEmissive={} debug={} particleHud={} vramMb={} (gl compute={}, indirect={})",
                enableCompute,
                enableExprCompile,
                enableGpuCull,
                useFrustumCull(),
                enableFrustumCullSodium,
                enableIndirectDraw,
                enableSimZeroReadback(),
                enableSimPingPong(),
                enableGpuDrawSsboSample(),
                enableAttributeCullSsboInput(),
                enableRefreshGpuTransform(),
                qualityPreset,
                enableEffectLod(),
                effectLodDrawDistance,
                effectLodSimDistance,
                enableEmitterFrustumCull(),
                enableIrisHybrid,
                enableRefreshInstanced,
                enableIrisInstanced,
                enableViewSpaceBillboard,
                enableTripleBuffer,
                enableWorkerRenderPack(),
                irisEmissiveStrength,
                debug,
                showParticleHud,
                vramBudgetMb,
                VicGpuGlCapabilities.isComputeSupported(),
                VicGpuGlCapabilities.isIndirectDrawSupported());
    }

    public static void reload() {
        loadFromDisk();
        VicGpuParticleSimPool.applyVramBudget();
    }

    private static void writeDefaultConfig() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(
                    CONFIG_PATH,
                    """
                    # VicColor GPU（Phase 4/5/6）
                    enable_compute=true
                    enable_expr_compile=true
                    # Phase 6：GPU 视锥剔除 + 间接绘制（需 OpenGL 4.3+；Sodium / Iris 光影下自动关闭视锥剔除）
                    enable_gpu_cull=true
                    enable_indirect_draw=true
                    # 光影包下尝试 SSBO instancing（实验性；默认 false 走 Legacy）
                    enable_iris_hybrid=false
                    enable_perf_logging=true
                    # Refresh 点云 GPU instancing（失败自动回退 BufferBuilder）
                    enable_refresh_instanced=true
                    # Iris 光影：FBO 注入 + instancing（实验性；默认 false，失败回退 BufferBuilder）
                    enable_iris_instanced=false
                    # 无 Iris 时 VS 内 view-space billboard（实验性；默认 false，P1-4 待重做）
                    enable_viewspace_billboard=false
                    # P2：PMB 三重缓冲 + Fence（需 OpenGL 4.4+ PMB；Iris 下自动单缓冲回退）
                    enable_triple_buffer=true
                    # 旧绘制后端的 tick 快照开关。26.1.2 Quad 后端固定按帧提取实时实例
                    enable_worker_render_pack=true
                    # P3：Sodium 下 opt-in 视锥剔除（与 instanced draw 矩阵同源；默认 false）
                    enable_frustum_cull_sodium=false
                    # P4 W4-A：clear 后释放 SSBO/instance/triple-buffer 峰值（默认 true）
                    enable_gpu_shrink_on_clear=true
                    # P4 RenderDoc：sim ping-pong / 零 readback 审计 + GL 标记（或 debug=true）
                    enable_sim_debug_audit=false
                    # P5：Refresh 点云 GPU transform（模板 SSBO + compute；默认 true）
                    enable_refresh_gpu_transform=true
                    # P5：质量档 low|balanced|high|ultra（映射 cull/indirect/triple/vram；单项可覆盖）
                    quality_preset=balanced
                    # Iris 光影下粒子 HDR 发光倍率（偏暗可调到 3~4）
                    iris_emissive_strength=2.5
                    # 诊断日志：Refresh/Billboard 渲染计数（一次）
                    debug=false
                    # 屏幕 HUD：始终显示粒子存活/绘制统计（无需 F3）；debug=true 时按 F3 显示
                    show_particle_hud=false
                    # 粒子 SSBO 显存预算（MB），用于动态限制槽位上限
                    vram_budget_mb=256
                    # P5-3：特效级 LOD（距离 > D₁ 停 draw；> D₂ 停 sim）
                    enable_effect_lod=true
                    effect_lod_draw_distance=96
                    effect_lod_sim_distance=160
                    effect_lod_bounds_radius=4.0
                    # P3-5：发射器 bounds 视锥（屏外 SIM_ONLY；需 enable_gpu_cull 且非 Iris）
                    enable_emitter_frustum_cull=true
                    # P5-4：Refresh 远距离 stride 抽稀（近距 full，远距 halve）
                    enable_refresh_decimation=true
                    refresh_decimation_distance=48
                    refresh_decimation_stride=2
                    # P5-5：大批量静态 script（bench12k）编译 Refresh GPU，跳过后续 Python
                    enable_script_static_compile=true
                    # 旧绘制后端的 SSBO 与零读回开关。26.1.2 Quad 后端在每个模拟 tick 结束后读回
                    enable_sim_zero_readback=true
                    enable_sim_ping_pong=true
                    enable_gpu_draw_ssbo_sample=true
                    # P6-3：attribute cull 从 instance VBO 直传（跳过 CPU snapshot）
                    enable_attribute_cull_ssbo_input=true
                    # P6-6：Iris 下试验 PMB（默认关，失败 silent fallback）
                    enable_iris_pmb_experimental=false
                    """);
        } catch (IOException ex) {
            LOGGER.warn("VicColor: failed to write default {}", CONFIG_PATH.getFileName());
        }
    }

    private static boolean parseBool(String value, boolean defaultValue) {
        if ("true".equalsIgnoreCase(value) || "1".equals(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value) || "0".equals(value)) {
            return false;
        }
        return defaultValue;
    }

    private static int parseInt(String value, int defaultValue, int min, int max) {
        try {
            int parsed = Integer.parseInt(value.trim());
            return Math.max(min, Math.min(max, parsed));
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private static double parseDouble(String value, double defaultValue, double min, double max) {
        try {
            double parsed = Double.parseDouble(value.trim());
            return Math.max(min, Math.min(max, parsed));
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private static float parseFloat(String value, float defaultValue, float min, float max) {
        try {
            float parsed = Float.parseFloat(value.trim());
            return Math.max(min, Math.min(max, parsed));
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    /**
     * P5-1：质量档映射 GPU 开关；之后解析到的单项 {@code enable_*} 仍可覆盖。
     */
    static void applyQualityPreset(String preset) {
        if (preset == null || preset.isEmpty()) {
            return;
        }
        qualityPreset = preset;
        switch (preset) {
            case "low" -> {
                enableGpuCull = false;
                enableIndirectDraw = false;
                enableTripleBuffer = false;
                enableFrustumCullSodium = false;
                enableRefreshGpuTransform = false;
                enableEffectLod = false;
                enableRefreshDecimation = false;
                enableScriptStaticCompile = false;
                vramBudgetMb = 128;
            }
            case "high" -> {
                enableGpuCull = true;
                enableIndirectDraw = true;
                enableTripleBuffer = true;
                enableFrustumCullSodium = true;
                enableRefreshGpuTransform = true;
                enableEffectLod = true;
                enableEmitterFrustumCull = true;
                effectLodDrawDistance = 128.0;
                effectLodSimDistance = 192.0;
                enableRefreshDecimation = true;
                refreshDecimationDistance = 64.0;
                refreshDecimationStride = 2;
                enableScriptStaticCompile = true;
                enableSimZeroReadback = true;
                enableSimPingPong = true;
                enableGpuDrawSsboSample = true;
                enableAttributeCullSsboInput = true;
                vramBudgetMb = 384;
            }
            case "ultra" -> {
                enableGpuCull = true;
                enableIndirectDraw = true;
                enableTripleBuffer = true;
                enableFrustumCullSodium = true;
                enableRefreshGpuTransform = true;
                enableEffectLod = true;
                enableEmitterFrustumCull = true;
                effectLodDrawDistance = 160.0;
                effectLodSimDistance = 256.0;
                enableRefreshDecimation = true;
                refreshDecimationDistance = 80.0;
                refreshDecimationStride = 2;
                enableScriptStaticCompile = true;
                enableSimZeroReadback = true;
                enableSimPingPong = true;
                enableGpuDrawSsboSample = true;
                enableAttributeCullSsboInput = true;
                vramBudgetMb = 512;
            }
            default -> {
                qualityPreset = "balanced";
                enableGpuCull = true;
                enableIndirectDraw = true;
                enableTripleBuffer = true;
                enableFrustumCullSodium = false;
                enableRefreshGpuTransform = true;
                enableEffectLod = true;
                enableEmitterFrustumCull = true;
                effectLodDrawDistance = 96.0;
                effectLodSimDistance = 160.0;
                enableRefreshDecimation = true;
                refreshDecimationDistance = 48.0;
                refreshDecimationStride = 2;
                enableScriptStaticCompile = true;
                enableSimZeroReadback = true;
                enableSimPingPong = true;
                enableGpuDrawSsboSample = true;
                enableAttributeCullSsboInput = true;
                vramBudgetMb = 256;
            }
        }
    }
}
