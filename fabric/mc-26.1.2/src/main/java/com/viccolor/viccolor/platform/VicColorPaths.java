package com.viccolor.viccolor.platform;

import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class VicColorPaths {

    private VicColorPaths() {}

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("viccolor");
    }
}
