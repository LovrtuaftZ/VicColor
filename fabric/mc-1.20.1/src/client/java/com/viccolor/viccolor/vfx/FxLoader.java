package com.viccolor.viccolor.vfx;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.viccolor.viccolor.scriptengine.ScriptEngineClientSetup;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

final class FxLoader {
    private FxLoader() {}

    static void register() {
        for (int v = 1; v <= 4; v++) {
            int format = v;
            ClientPlayNetworking.registerGlobalReceiver(FxPayload.channel(v), (client, handler, buf, sender) -> {
                var msg = FxPayload.decode(format, buf);
                client.execute(() -> {
                    if (client.getConnection() == handler) FxPayload.deliver(msg);
                });
            });
        }
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
                dispatcher.register(ClientCommandManager.literal("vicpreview")
                        .executes(ctx -> FxPreviewCommands.open(""))
                        .then(ClientCommandManager.argument("template", StringArgumentType.greedyString())
                                .suggests(FxSuggestions::preview)
                                .executes(ctx -> FxPreviewCommands.open(StringArgumentType.getString(ctx,"template"))))));
        ClientTickEvents.END_CLIENT_TICK.register(FxPreviewCommands::tick);
    }

    static void releaseParticles(boolean leaving) {
        VicParticleManager.clearAll();
        if (leaving) ScriptEngineClientSetup.disconnect();
    }
}
