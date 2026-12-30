// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.viccolor.viccolor.VicColorMod;
import com.viccolor.viccolor.block.DecorativeEndGatewayItem;
import com.viccolor.viccolor.block.DecorativeEndGatewaySolidItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class VicColorItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, VicColorMod.MOD_ID);

    public static final RegistryObject<Item> PRESET_PARTICLE_ITEM =
            ITEMS.register("preset_particle", () -> new VicColorPresetItem(new Item.Properties().stacksTo(64)));

    public static final RegistryObject<Item> DECORATIVE_END_GATEWAY_ITEM =
            ITEMS.register("decorative_end_gateway", DecorativeEndGatewayItem::new);

    public static final RegistryObject<Item> DECORATIVE_END_GATEWAY_SOLID_ITEM =
            ITEMS.register("decorative_end_gateway_solid", DecorativeEndGatewaySolidItem::new);

    private VicColorItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
