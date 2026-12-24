package gtnhqol.tasknh.neoforge;

import gtnhqol.tasknh.TaskNH;
import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.net.Net;
import gtnhqol.tasknh.server.ServerConfig;
import gtnhqol.tasknh.server.TaskCommand;
import gtnhqol.tasknh.server.TaskServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The entry point on both sides: the channel and the server half. The channel is optional on either side. */
@Mod(TaskNH.MODID)
public final class NeoForgeEntry {

    public NeoForgeEntry(IEventBus modBus) {
        ServerConfig.load(FMLPaths.CONFIGDIR.get());
        Net.toClient = (player, data) -> {
            //#if >=26.1.2
            if (player.connection.hasChannel(Net.Msg.TYPE)) {
            //#else
            if (player.connection.hasChannel(Net.Msg.TYPE.id())) {
            //#endif
                PacketDistributor.sendToPlayer(player, new Net.Msg(data));
            }
        };
        modBus.addListener(NeoForgeEntry::registerPayloads);

        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> TaskServer.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) TaskServer.leave(player);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> TaskServer.stopping(e.getServer()));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> TaskCommand.register(e.getDispatcher()));
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        //#if >=26.1.2
        // from 26.1 a bidirectional payload names its server handler and its client handler
        event.registrar("1").optional().playBidirectional(Net.Msg.TYPE, Net.Msg.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) TaskServer.receive(player, payload.data());
                },
                (payload, context) -> TaskClient.receive(payload.data()));
        //#else
        event.registrar("1").optional().playBidirectional(Net.Msg.TYPE, Net.Msg.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                TaskServer.receive(player, payload.data());
            } else {
                TaskClient.receive(payload.data());
            }
        });
        //#endif
    }
}
