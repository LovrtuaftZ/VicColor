// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.VicColorFabricClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ClientLevelMixin {
    // Fabric's level event skips null. The network DISCONNECT callback can run on Netty,
    // and Minecraft.disconnect drops queued work before it detaches the level.
    @Inject(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V",
            at = @At("RETURN"), require = 1)
    private void viccolor$levelChanged(ClientLevel level, boolean stopSounds, CallbackInfo ci) {
        VicColorFabricClient.onLevelChanged(level != null);
    }
}
