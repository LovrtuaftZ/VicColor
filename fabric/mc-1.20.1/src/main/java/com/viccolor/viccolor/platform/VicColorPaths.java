package com.viccolor.viccolor.platform;

import java.nio.file.Path;

import net.fabricmc.loader.api.FabricLoader;

public final class VicColorPaths {

    private VicColorPaths() {}

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("viccolor");
    }

    public static boolean loaded(String id) {
        return FabricLoader.getInstance().isModLoaded(id);
    }

    public static java.util.Optional<Path> resources(String path) {
        return FabricLoader.getInstance().getModContainer("viccolor").flatMap(mod -> mod.findPath(path));
    }
}
