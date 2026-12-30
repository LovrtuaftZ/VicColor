// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.registration;

import com.viccolor.viccolor.VicColorFabric;
import com.viccolor.viccolor.block.VicColorBlocks;
import com.viccolor.viccolor.kinetic.KineticFormulaArgumentType;
import com.viccolor.viccolor.preset.VicColorCreativeTabs;
import com.viccolor.viccolor.preset.VicColorItems;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3ArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleEffectArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleFontArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleImageArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleModelArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePointcloudArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePrefixShapeColorBundleArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePrefixSingleColorBundleArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleSequenceArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleShapeColorBundleArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleSingleColorBundleArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextFacingEntityArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleAxisArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleDedicatedStringArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleDrawDurationArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleOptionalDoubleArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleOptionalIntegerArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleOriginArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleParticleArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleFadeDurationArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleLifetimeArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticlePlaneArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleSpinDirectionArgumentType;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.resources.Identifier;

public final class VicColorRegistries {

    private VicColorRegistries() {}

    public static void register() {
        registerArgumentType("kinetic_formula", KineticFormulaArgumentType.class, KineticFormulaArgumentType::formula);
        registerArgumentType(
                "shape_color_bundle",
                VicParticleShapeColorBundleArgumentType.class,
                VicParticleShapeColorBundleArgumentType::shapeBundle);
        registerArgumentType(
                "single_color_bundle",
                VicParticleSingleColorBundleArgumentType.class,
                VicParticleSingleColorBundleArgumentType::singleBundle);
        registerArgumentType(
                "prefix_shape_color",
                VicParticlePrefixShapeColorBundleArgumentType.class,
                VicParticlePrefixShapeColorBundleArgumentType::prefixShapeBundle);
        registerArgumentType(
                "prefix_single_color",
                VicParticlePrefixSingleColorBundleArgumentType.class,
                VicParticlePrefixSingleColorBundleArgumentType::prefixSingleBundle);
        registerArgumentType(
                "draw_duration",
                VicParticleDrawDurationArgumentType.class,
                VicParticleDrawDurationArgumentType::drawDuration);
        registerArgumentType(
                "fade_duration",
                VicParticleFadeDurationArgumentType.class,
                VicParticleFadeDurationArgumentType::fadeDuration);
        registerArgumentType(
                "lifetime",
                VicParticleLifetimeArgumentType.class,
                VicParticleLifetimeArgumentType::lifetime);
        registerArgumentType("text_content", VicParticleTextArgumentType.class, VicParticleTextArgumentType::text);
        registerArgumentType(
                "hud_shortcut_text", VicParticleTextArgumentType.Shortcut.class,
                () -> VicParticleTextArgumentType.Shortcut.INSTANCE);
        registerArgumentType("effect_id", VicParticleEffectArgumentType.class, VicParticleEffectArgumentType::effect);
        registerArgumentType(
                "model_local_vec3", ModelLocalVec3ArgumentType.class, ModelLocalVec3ArgumentType::modelLocalVec3);
        registerArgumentType("text_font", VicParticleFontArgumentType.class, VicParticleFontArgumentType::font);
        registerArgumentType(
                "text_facing_entity",
                VicParticleTextFacingEntityArgumentType.class,
                VicParticleTextFacingEntityArgumentType::facingEntity);
        registerArgumentType("model_file", VicParticleModelArgumentType.class, VicParticleModelArgumentType::modelFile);
        registerArgumentType(
                "pointcloud_file", VicParticlePointcloudArgumentType.class, VicParticlePointcloudArgumentType::pointcloudFile);
        registerArgumentType("image_file", VicParticleImageArgumentType.class, VicParticleImageArgumentType::imageFile);
        registerArgumentType(
                "sequence_id", VicParticleSequenceArgumentType.class, VicParticleSequenceArgumentType::sequenceId);
        registerArgumentType(
                "dedicated_string",
                VicParticleDedicatedStringArgumentType.class,
                VicParticleDedicatedStringArgumentType::stringParam);
        registerArgumentType(
                "prefix_particle",
                VicParticleParticleArgumentType.class,
                VicParticleParticleArgumentType::particle);
        registerArgumentType(
                "prefix_origin",
                VicParticleOriginArgumentType.class,
                VicParticleOriginArgumentType::origin);
        registerArgumentType(
                "optional_double",
                VicParticleOptionalDoubleArgumentType.class,
                VicParticleOptionalDoubleArgumentType::doubleArg);
        registerArgumentType(
                "optional_integer",
                VicParticleOptionalIntegerArgumentType.class,
                VicParticleOptionalIntegerArgumentType::integer);
        registerArgumentType("particle_plane", VicParticlePlaneArgumentType.class, VicParticlePlaneArgumentType::plane);
        registerArgumentType("particle_axis", VicParticleAxisArgumentType.class, VicParticleAxisArgumentType::axis);
        registerArgumentType(
                "particle_spin",
                VicParticleSpinDirectionArgumentType.class,
                VicParticleSpinDirectionArgumentType::spinDirection);

        VicColorBlocks.register();
        VicColorItems.register();
        VicColorCreativeTabs.register();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <A extends com.mojang.brigadier.arguments.ArgumentType<?>> void registerArgumentType(
            String path,
            Class<? extends A> clazz,
            java.util.function.Supplier<? extends A> factory) {
        ArgumentTypeInfo<A, ?> info = (ArgumentTypeInfo<A, ?>) SingletonArgumentInfo.contextFree(factory);
        ArgumentTypeRegistry.registerArgumentType(Identifier.fromNamespaceAndPath(VicColorFabric.MOD_ID, path), clazz, info);
    }
}
