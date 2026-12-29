package com.viccolor.viccolor.platform;

import java.nio.file.Path;
import net.minecraftforge.fml.loading.FMLPaths;

public final class VicColorPaths {
    private VicColorPaths() {}

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("viccolor");
    }
}
