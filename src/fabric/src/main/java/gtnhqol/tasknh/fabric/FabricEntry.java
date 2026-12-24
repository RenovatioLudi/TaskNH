package gtnhqol.tasknh.fabric;

import gtnhqol.tasknh.net.Net;
import gtnhqol.tasknh.server.ServerConfig;
import gtnhqol.tasknh.server.TaskCommand;
import gtnhqol.tasknh.server.TaskServer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
//#if >=1.21.1
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//#else
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
//#endif
import net.fabricmc.loader.api.FabricLoader;

/** The entry point on both sides: the channel and the server half. A side without the mod is sent nothing. */
public final class FabricEntry implements ModInitializer {

    @Override
    public void onInitialize() {
        ServerConfig.load(FabricLoader.getInstance().getConfigDir());

        //#if >=26.1.2
        PayloadTypeRegistry.serverboundPlay().register(Net.Msg.TYPE, Net.Msg.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Net.Msg.TYPE, Net.Msg.CODEC);
        //#elif >=1.21.1
        PayloadTypeRegistry.playC2S().register(Net.Msg.TYPE, Net.Msg.CODEC);
        PayloadTypeRegistry.playS2C().register(Net.Msg.TYPE, Net.Msg.CODEC);
        //#endif

        //#if >=1.21.1
        ServerPlayNetworking.registerGlobalReceiver(Net.Msg.TYPE,
                (payload, context) -> TaskServer.receive(context.player(), payload.data()));
        Net.toClient = (player, data) -> {
            if (ServerPlayNetworking.canSend(player, Net.Msg.TYPE)) ServerPlayNetworking.send(player, new Net.Msg(data));
        };
        //#else
        ServerPlayNetworking.registerGlobalReceiver(Net.CHANNEL, (server, player, handler, buf, sender) -> {
            byte[] data = buf.readByteArray(); // read now: the buffer is released after this call
            server.execute(() -> TaskServer.receive(player, data));
        });
        Net.toClient = (player, data) -> {
            if (!ServerPlayNetworking.canSend(player, Net.CHANNEL)) return;
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeByteArray(data);
            ServerPlayNetworking.send(player, Net.CHANNEL, buf);
        };
        //#endif

        ServerTickEvents.END_SERVER_TICK.register(TaskServer::tick);
        // Fabric fires this on the network thread
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                server.execute(() -> TaskServer.leave(handler.getPlayer())));
        ServerLifecycleEvents.SERVER_STOPPING.register(TaskServer::stopping);
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                TaskCommand.register(dispatcher));
    }
}
