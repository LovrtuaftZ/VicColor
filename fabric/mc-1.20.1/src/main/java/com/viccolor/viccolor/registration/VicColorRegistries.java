// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.registration;

import com.viccolor.viccolor.VicColorFabric;
import com.viccolor.viccolor.block.VicColorBlocks;
import com.viccolor.viccolor.preset.VicColorCreativeTabs;
import com.viccolor.viccolor.preset.VicColorItems;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.resources.ResourceLocation;

public final class VicColorRegistries {

    private VicColorRegistries() {}

    public static void register() {
        VicColorArguments.register(VicColorRegistries::registerArgumentType);
        VicColorBlocks.register();
        VicColorItems.register();
        VicColorCreativeTabs.register();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <A extends com.mojang.brigadier.arguments.ArgumentType<?>> void registerArgumentType(
            String path,
            Class<A> clazz,
            java.util.function.Supplier<A> factory) {
        ArgumentTypeInfo<A, ?> info = (ArgumentTypeInfo<A, ?>) SingletonArgumentInfo.contextFree(factory);
        ArgumentTypeRegistry.registerArgumentType(new ResourceLocation(VicColorFabric.MOD_ID, path), clazz, info);
    }
}
