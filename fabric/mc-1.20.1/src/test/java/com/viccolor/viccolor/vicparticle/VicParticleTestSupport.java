// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.viccolor.viccolor.vicparticle.command.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.Bootstrap;
import org.junit.BeforeClass;

/** The shared parser needs the vanilla particle registry. Bootstrap it here under
 * Loom. Forge requires its transformed event bus, so its registry is exercised in game. */
public abstract class VicParticleTestSupport {
    protected static final CommandDispatcher<CommandSourceStack> COMMANDS = new CommandDispatcher<>();
    protected static CommandSourceStack source;

    @BeforeClass
    public static synchronized void bootstrapMinecraft() {
        if (source != null) return;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        source = new CommandSourceStack(
                net.minecraft.commands.CommandSource.NULL, net.minecraft.world.phys.Vec3.ZERO,
                net.minecraft.world.phys.Vec2.ZERO, null, 4, "Author",
                net.minecraft.network.chat.Component.literal("Author"), null, null);
        VicParticleCommands.register(COMMANDS);
    }

    protected static CommandContext<CommandSourceStack> parse(String tail) {
        String input = "particlevic " + tail;
        var result = COMMANDS.parse(input, source);
        var context = result.getContext().build(input);
        assertFalse(input + " at " + result.getReader().getCursor(), result.getReader().canRead());
        assertNotNull(input, context.getCommand());
        return context;
    }

    protected static String fullExample(VicParticleAssetSubStyleDef style, String timing) {
        List<String> args = new ArrayList<>(List.of(style.category().id(), style.id(), "minecraft:end_rod",
                style.kind() == VicParticleAssetKind.TEXT ? "~ ~ ~" : "~ ~1 ~"));
        for (var p : style.dedicatedParams()) {
            if (early(p)) args.add(p.defaultSuggestion());
        }
        args.add(timing);
        for (var p : style.dedicatedParams()) {
            if (!early(p)) args.add(p.defaultSuggestion());
        }
        return String.join(" ", args);
    }

    private static boolean early(VicParticleDedicatedParamDef p) {
        return p.earlyTextInPrefix() || p.earlyFontInPrefix() || p.earlyFacingInPrefix();
    }

    protected static Record compile(VicParticleAssetSubStyleDef style, CommandContext<CommandSourceStack> ctx)
            throws Exception {
        return switch (style.category()) {
            case ORBIT -> OrbitAssetCompiler.compile(ctx, style);
            case EXPLOSION -> ExplosionAssetCompiler.compile(ctx, style);
            case CURVE -> CurveAssetCompiler.compile(ctx, style);
            case PLANE -> PlaneAssetCompiler.compile(ctx, style);
            case TRAIL -> TrailAssetCompiler.compile(ctx, style);
            case EMITTER -> EmitterAssetCompiler.compile(ctx, style);
            case POINTCLOUD -> PointcloudAssetCompiler.compile(ctx, style);
            case MODEL -> ModelAssetCompiler.compile(ctx, style);
            case IMAGE -> style.id().equals("sequence") ? ImageAssetCompiler.compileSequence(ctx) : ImageAssetCompiler.compile(ctx, style);
            case HUD -> HudAssetCompiler.compile(ctx, style);
            default -> throw new AssertionError(style);
        };
    }
}
