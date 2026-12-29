package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** {@code config/viccolor_gpu.properties}：GPU Compute / Phase 6 剔除与间接绘制。 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuComputeConfig {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Path CONFIG_PATH =
            FMLPaths.CONFIGDIR.get().resolve("viccolor_gpu.properties");

    private static boolean enableCompute = true;
    private static boolean enableExprCompile = true;
    private static boolean enableGpuCull = true;
    private static boolean enableIndirectDraw = true;
    private static boolean enableIrisHybrid = false;
    private static boolean enablePerfLogging = true;
    private static int vramBudgetMb = 256;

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
     * Legacy（Iris 回退）路径上的 CPU 视锥剔除。光影包下矩阵空间不同，必须关闭。
     */
    public static boolean enableLegacyCpuCull() {
        return enableGpuCull() && !VicGpuShaderPackCompat.isShaderPackInUse();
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

    public static int vramBudgetMb() {
        return vramBudgetMb;
    }

    /** 由显存预算推算的最大粒子槽位数。 */
    public static int maxSlotsFromVramBudget() {
        long bytesPerSlot = VicGpuParticleRecordLayout.RECORD_BYTES + Integer.BYTES + 32L;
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
        vramBudgetMb = 256;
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
                    case "vram_budget_mb" -> vramBudgetMb = parseInt(value, 256, 64, 2048);
                    default -> {}
                }
            }
        } catch (IOException ex) {
            LOGGER.warn("VicColor: failed to read {}, using defaults", CONFIG_PATH, ex);
        }
        enableCompute = fileEnable && VicGpuGlCapabilities.isComputeSupported();
        LOGGER.info(
                "VicColor GPU config: compute={} expr={} gpuCull={} indirect={} irisHybrid={} vramMb={} (gl compute={}, indirect={})",
                enableCompute,
                enableExprCompile,
                enableGpuCull,
                enableIndirectDraw,
                enableIrisHybrid,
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
                    # Phase 6：GPU 视锥剔除 + 间接绘制（需 OpenGL 4.3+；Iris Legacy 路径自动关闭 CPU 剔除）
                    enable_gpu_cull=true
                    enable_indirect_draw=true
                    # 光影包下尝试 SSBO instancing（实验性；默认 false 走 Legacy）
                    enable_iris_hybrid=false
                    enable_perf_logging=true
                    # 粒子 SSBO 显存预算（MB），用于动态限制槽位上限
                    vram_budget_mb=256
                    """);
        } catch (IOException ex) {
            LOGGER.warn("VicColor: failed to write default {}", CONFIG_PATH, ex);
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
}
