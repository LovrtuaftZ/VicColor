// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.registration;

import com.viccolor.viccolor.kinetic.KineticFormulaArgumentType;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3ArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleEffectArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleFontArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleImageArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleSequenceArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleModelArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePointcloudArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePrefixShapeColorBundleArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePrefixSingleColorBundleArgumentType;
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
import com.mojang.brigadier.arguments.ArgumentType;
import java.util.function.Supplier;

/** One ordered list of wire identifiers. Both loaders send these with the command tree. */
public final class VicColorArguments {
    private VicColorArguments() {}

    public interface Registrar {
        <A extends ArgumentType<?>> void register(String path, Class<A> type, Supplier<A> factory);
    }

    public static void register(Registrar types) {
        types.register("sequence_id", VicParticleSequenceArgumentType.class, VicParticleSequenceArgumentType::sequenceId);
        types.register("kinetic_formula", KineticFormulaArgumentType.class, KineticFormulaArgumentType::formula);
        types.register(
                "shape_color_bundle",
                VicParticleShapeColorBundleArgumentType.class,
                VicParticleShapeColorBundleArgumentType::shapeBundle);
        types.register(
                "single_color_bundle",
                VicParticleSingleColorBundleArgumentType.class,
                VicParticleSingleColorBundleArgumentType::singleBundle);
        types.register(
                "prefix_shape_color",
                VicParticlePrefixShapeColorBundleArgumentType.class,
                VicParticlePrefixShapeColorBundleArgumentType::prefixShapeBundle);
        types.register(
                "prefix_single_color",
                VicParticlePrefixSingleColorBundleArgumentType.class,
                VicParticlePrefixSingleColorBundleArgumentType::prefixSingleBundle);
        types.register(
                "draw_duration",
                VicParticleDrawDurationArgumentType.class,
                VicParticleDrawDurationArgumentType::drawDuration);
        types.register(
                "fade_duration",
                VicParticleFadeDurationArgumentType.class,
                VicParticleFadeDurationArgumentType::fadeDuration);
        types.register(
                "lifetime",
                VicParticleLifetimeArgumentType.class,
                VicParticleLifetimeArgumentType::lifetime);
        types.register("text_content", VicParticleTextArgumentType.class, VicParticleTextArgumentType::text);
        types.register(
                "hud_shortcut_text", VicParticleTextArgumentType.Shortcut.class,
                () -> VicParticleTextArgumentType.Shortcut.INSTANCE);
        types.register("effect_id", VicParticleEffectArgumentType.class, VicParticleEffectArgumentType::effect);
        types.register(
                "model_local_vec3", ModelLocalVec3ArgumentType.class, ModelLocalVec3ArgumentType::modelLocalVec3);
        types.register("text_font", VicParticleFontArgumentType.class, VicParticleFontArgumentType::font);
        types.register(
                "text_facing_entity",
                VicParticleTextFacingEntityArgumentType.class,
                VicParticleTextFacingEntityArgumentType::facingEntity);
        types.register("model_file", VicParticleModelArgumentType.class, VicParticleModelArgumentType::modelFile);
        types.register(
                "pointcloud_file", VicParticlePointcloudArgumentType.class, VicParticlePointcloudArgumentType::pointcloudFile);
        types.register("image_file", VicParticleImageArgumentType.class, VicParticleImageArgumentType::imageFile);
        types.register(
                "dedicated_string",
                VicParticleDedicatedStringArgumentType.class,
                VicParticleDedicatedStringArgumentType::stringParam);
        types.register(
                "prefix_particle",
                VicParticleParticleArgumentType.class,
                VicParticleParticleArgumentType::particle);
        types.register(
                "prefix_origin",
                VicParticleOriginArgumentType.class,
                VicParticleOriginArgumentType::origin);
        types.register(
                "optional_double",
                VicParticleOptionalDoubleArgumentType.class,
                VicParticleOptionalDoubleArgumentType::doubleArg);
        types.register(
                "optional_integer",
                VicParticleOptionalIntegerArgumentType.class,
                VicParticleOptionalIntegerArgumentType::integer);
        types.register("particle_plane", VicParticlePlaneArgumentType.class, VicParticlePlaneArgumentType::plane);
        types.register("particle_axis", VicParticleAxisArgumentType.class, VicParticleAxisArgumentType::axis);
        types.register(
                "particle_spin",
                VicParticleSpinDirectionArgumentType.class,
                VicParticleSpinDirectionArgumentType::spinDirection);
    }
}
