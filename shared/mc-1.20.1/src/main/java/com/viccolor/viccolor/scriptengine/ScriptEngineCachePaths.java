// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.viccolor.viccolor.platform.VicColorPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** GraalVM 引擎编译缓存目录：{@code config/viccolor/script_cache/}。 */
public final class ScriptEngineCachePaths {

    private ScriptEngineCachePaths() {}

    public static Path engineCacheDirectory() {
        return VicColorPaths.configDir().resolve("script_cache");
    }

    public static void ensureEngineCacheDirectory() throws IOException {
        Files.createDirectories(engineCacheDirectory());
    }
}
