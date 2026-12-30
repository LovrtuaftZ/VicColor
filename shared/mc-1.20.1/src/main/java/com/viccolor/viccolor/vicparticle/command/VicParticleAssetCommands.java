// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleEffectArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vicparticle.VicParticleNetworking;
import com.viccolor.viccolor.vicparticle.VicParticleDispatch;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/** P8 shape / emitter / display 执行与网络广播。 */
public final class VicParticleAssetCommands {

    private VicParticleAssetCommands() {}

    public static int runOrbit(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        return runShapeAsset(ctx, def);
    }

    public static int runShapeAsset(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        VicParticleParticleArgumentType.requireSimple(VicParticleResolvedContext.resolveShape(ctx).particleId());
        VicParticleNetworkMessages.VicParticleShapeSpawnPacket packet =
                switch (def.category()) {
                    case ORBIT -> OrbitAssetCompiler.compile(ctx, def);
                    case EXPLOSION -> ExplosionAssetCompiler.compile(ctx, def);
                    case TRAIL -> TrailAssetCompiler.compile(ctx, def);
                    case PLANE -> PlaneAssetCompiler.compile(ctx, def);
                    case CURVE -> CurveAssetCompiler.compile(ctx, def);
                    default ->
                            throw new IllegalStateException(
                                    "Not a shape asset category: " + def.category());
                };
        VicParticleDispatch.broadcast(
                ctx,
                VicParticleNetworking.SHAPE_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleShapeSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        def.fullSuccessKey(), packet.particleId().toString(), packet.sampleRate()),
                        true);
        return 1;
    }

    public static int runEmitter(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        VicParticleParticleArgumentType.requireSimple(VicParticleResolvedContext.resolveSingle(ctx).particleId());
        VicParticleNetworkMessages.VicParticleSingleSpawnPacket packet =
                EmitterAssetCompiler.compile(ctx, def);
        VicParticleDispatch.broadcast(
                ctx,
                VicParticleNetworking.SINGLE_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleSingleSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () -> Component.translatable(def.fullSuccessKey(), packet.particleId().toString()), true);
        return 1;
    }

    public static int runPointDisplayAsset(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        VicParticleParticleArgumentType.requireSimple(VicParticleResolvedContext.resolveShape(ctx).particleId());
        if (def.category() == VicParticleAssetCategory.MODEL) {
            VicParticleNetworkMessages.VicParticleModelSpawnPacket packet =
                    ModelAssetCompiler.compile(ctx, def);
            VicParticleDispatch.broadcast(
                    ctx,
                    VicParticleNetworking.MODEL_SPAWN,
                    buf -> VicParticleNetworkMessages.VicParticleModelSpawnPacket.encode(packet, buf));
            ctx.getSource()
                    .sendSuccess(
                            () ->
                                    Component.translatable(
                                            def.fullSuccessKey(),
                                            packet.particleId().toString(),
                                            packet.modelFile(),
                                            packet.modelScale()),
                            true);
        } else if (def.category() == VicParticleAssetCategory.POINTCLOUD) {
            VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket packet =
                    PointcloudAssetCompiler.compile(ctx, def);
            VicParticleDispatch.broadcast(
                    ctx,
                    VicParticleNetworking.POINTCLOUD_SPAWN,
                    buf ->
                            VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket.encode(
                                    packet, buf));
            ctx.getSource()
                    .sendSuccess(
                            () ->
                                    Component.translatable(
                                            def.fullSuccessKey(),
                                            packet.particleId().toString(),
                                            packet.pointcloudFile(),
                                            packet.modelScale()),
                            true);
        } else {
            throw new IllegalStateException(
                    "Not a point display asset category: " + def.category());
        }
        return 1;
    }

    public static int runImageAsset(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        VicParticleParticleArgumentType.requireSimple(VicParticleResolvedContext.resolveShape(ctx).particleId());
        if ("sequence".equals(def.id())) {
            VicParticleNetworkMessages.VicParticleSequenceSpawnPacket packet =
                    ImageAssetCompiler.compileSequence(ctx);
            VicParticleDispatch.broadcast(
                    ctx,
                    VicParticleNetworking.SEQUENCE_SPAWN,
                    buf ->
                            VicParticleNetworkMessages.VicParticleSequenceSpawnPacket.encode(
                                    packet, buf));
            ctx.getSource()
                    .sendSuccess(
                            () ->
                                    Component.translatable(
                                            def.fullSuccessKey(),
                                            packet.particleId().toString(),
                                            packet.sequenceId(),
                                            packet.widthBlocks()),
                            true);
            return 1;
        }
        VicParticleNetworkMessages.VicParticleImageSpawnPacket packet =
                ImageAssetCompiler.compile(ctx, def);
        VicParticleDispatch.broadcast(
                ctx,
                VicParticleNetworking.IMAGE_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleImageSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        def.fullSuccessKey(),
                                        packet.particleId().toString(),
                                        packet.imageFile(),
                                        packet.modelScale()),
                        true);
        return 1;
    }

    public static int runHudAsset(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        VicParticleParticleArgumentType.requireSimple(VicParticleResolvedContext.resolveText(ctx).particleId());
        VicParticleNetworkMessages.VicParticleTextSpawnPacket packet = HudAssetCompiler.compile(ctx, def);
        VicParticleDispatch.broadcast(
                ctx,
                VicParticleNetworking.TEXT_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleTextSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        def.fullSuccessKey(),
                                        packet.particleId().toString(),
                                        packet.textContent()),
                        true);
        return 1;
    }

    public static int runEffect(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String effectId = VicParticleEffectArgumentType.getEffect(ctx, "effect");
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveEffect(ctx);
        VicParticleParticleArgumentType.requireSimple(prefix.particleId());
        int maxTicks = VicParticleTimingArgs.resolve(ctx, 0).lifetime();
        VicParticleNetworkMessages.VicParticleEffectSpawnPacket packet =
                new VicParticleNetworkMessages.VicParticleEffectSpawnPacket(
                        effectId,
                        prefix.particleId(),
                        prefix.origin().x,
                        prefix.origin().y,
                        prefix.origin().z,
                        maxTicks);
        VicParticleDispatch.broadcast(
                ctx,
                VicParticleNetworking.EFFECT_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleEffectSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        "commands.viccolor.vicparticle.effect_ok",
                                        effectId,
                                        prefix.particleId().toString()),
                        true);
        return 1;
    }

    public static void sendDeprecatedHint(CommandContext<CommandSourceStack> ctx, String replacement) {
        if (ctx.getNodes().stream().anyMatch(n -> n.getNode().getName().equals("legacy"))) return;
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        "commands.viccolor.vicparticle.deprecated_use_p8",
                                        replacement),
                        false);
    }

    public static void sendDeprecatedHint(CommandContext<CommandSourceStack> ctx) {
        sendDeprecatedHint(ctx, "orbit / emitter");
    }
}
