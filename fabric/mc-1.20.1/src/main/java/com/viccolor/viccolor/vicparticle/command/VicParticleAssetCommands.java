package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.viccolor.viccolor.vicparticle.VicParticleEffectArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vicparticle.VicParticleNetworking;
import io.netty.buffer.Unpooled;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** P8 shape / emitter / display 执行与网络广播。 */
public final class VicParticleAssetCommands {

    private static final DynamicCommandExceptionType UNKNOWN_PARTICLE =
            new DynamicCommandExceptionType(
                    id -> Component.literal("Unknown particle type: " + id));
    private static final SimpleCommandExceptionType NOT_SIMPLE =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.not_simple"));

    private VicParticleAssetCommands() {}

    public static int runOrbit(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        return runShapeAsset(ctx, def);
    }

    public static int runShapeAsset(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        requireSimpleParticle(ctx, VicParticleResolvedContext.resolveShape(ctx).particleId());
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
        broadcast(
                ctx,
                VicParticleNetworking.SHAPE_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleShapeSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        def.fullSuccessKey(), packet.particleId(), packet.sampleRate()),
                        true);
        return 1;
    }

    public static int runEmitter(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        requireSimpleParticle(ctx, VicParticleResolvedContext.resolveSingle(ctx).particleId());
        VicParticleNetworkMessages.VicParticleSingleSpawnPacket packet =
                EmitterAssetCompiler.compile(ctx, def);
        broadcast(
                ctx,
                VicParticleNetworking.SINGLE_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleSingleSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () -> Component.translatable(def.fullSuccessKey(), packet.particleId()), true);
        return 1;
    }

    public static int runPointDisplayAsset(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        requireSimpleParticle(ctx, VicParticleResolvedContext.resolveShape(ctx).particleId());
        if (def.category() == VicParticleAssetCategory.MODEL) {
            VicParticleNetworkMessages.VicParticleModelSpawnPacket packet =
                    ModelAssetCompiler.compile(ctx, def);
            broadcast(
                    ctx,
                    VicParticleNetworking.MODEL_SPAWN,
                    buf -> VicParticleNetworkMessages.VicParticleModelSpawnPacket.encode(packet, buf));
            ctx.getSource()
                    .sendSuccess(
                            () ->
                                    Component.translatable(
                                            def.fullSuccessKey(),
                                            packet.particleId(),
                                            packet.modelFile(),
                                            packet.modelScale()),
                            true);
        } else if (def.category() == VicParticleAssetCategory.POINTCLOUD) {
            VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket packet =
                    PointcloudAssetCompiler.compile(ctx, def);
            broadcast(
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
                                            packet.particleId(),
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
        requireSimpleParticle(ctx, VicParticleResolvedContext.resolveShape(ctx).particleId());
        VicParticleNetworkMessages.VicParticleImageSpawnPacket packet =
                ImageAssetCompiler.compile(ctx, def);
        broadcast(
                ctx,
                VicParticleNetworking.IMAGE_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleImageSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        def.fullSuccessKey(),
                                        packet.particleId(),
                                        packet.imageFile(),
                                        packet.modelScale()),
                        true);
        return 1;
    }

    public static int runHudAsset(CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        requireSimpleParticle(ctx, VicParticleResolvedContext.resolveText(ctx).particleId());
        VicParticleNetworkMessages.VicParticleTextSpawnPacket packet = HudAssetCompiler.compile(ctx, def);
        broadcast(
                ctx,
                VicParticleNetworking.TEXT_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleTextSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        def.fullSuccessKey(),
                                        packet.particleId(),
                                        packet.textContent()),
                        true);
        return 1;
    }

    public static int runEffect(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String effectId = VicParticleEffectArgumentType.getEffect(ctx, "effect");
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveEffect(ctx);
        requireSimpleParticle(ctx, prefix.particleId());
        int maxTicks = VicParticleTimingArgs.resolve(ctx, 0).lifetime();
        VicParticleNetworkMessages.VicParticleEffectSpawnPacket packet =
                new VicParticleNetworkMessages.VicParticleEffectSpawnPacket(
                        effectId,
                        prefix.particleId(),
                        prefix.origin().x,
                        prefix.origin().y,
                        prefix.origin().z,
                        maxTicks);
        broadcast(
                ctx,
                VicParticleNetworking.EFFECT_SPAWN,
                buf -> VicParticleNetworkMessages.VicParticleEffectSpawnPacket.encode(packet, buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        "commands.viccolor.vicparticle.effect_ok",
                                        effectId,
                                        prefix.particleId()),
                        true);
        return 1;
    }

    public static void sendDeprecatedHint(CommandContext<CommandSourceStack> ctx, String replacement) {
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

    private static SimpleParticleType requireSimpleParticle(
            CommandContext<CommandSourceStack> ctx, ResourceLocation id) throws CommandSyntaxException {
        if (!BuiltInRegistries.PARTICLE_TYPE.containsKey(id)) {
            throw UNKNOWN_PARTICLE.create(id);
        }
        if (!(BuiltInRegistries.PARTICLE_TYPE.get(id) instanceof SimpleParticleType simple)) {
            throw NOT_SIMPLE.create();
        }
        return simple;
    }

    static void broadcast(
            CommandContext<CommandSourceStack> ctx, int type, Consumer<FriendlyByteBuf> encoder) {
        FriendlyByteBuf payload = new FriendlyByteBuf(Unpooled.buffer());
        encoder.accept(payload);
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player != null) {
            VicParticleNetworking.sendToAllPlayers(player, type, payload);
        } else {
            VicParticleNetworking.sendToAllPlayers(ctx.getSource().getServer(), type, payload);
        }
    }
}
