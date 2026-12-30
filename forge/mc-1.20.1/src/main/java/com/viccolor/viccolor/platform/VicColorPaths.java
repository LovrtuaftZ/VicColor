// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.platform;

import java.nio.file.Path;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

public final class VicColorPaths {
    private VicColorPaths() {}

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("viccolor");
    }

    public static boolean loaded(String id) {
        return ModList.get().isLoaded(id);
    }

    public static java.util.Optional<Path> resources(String path) {
        return java.util.Optional.ofNullable(ModList.get().getModFileById("viccolor"))
                .map(mod -> mod.getFile().findResource(path));
    }
}
