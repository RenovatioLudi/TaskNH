package gtnhqol.tasknh.forge;

import gtnhqol.tasknh.client.TaskClient;
import gtnhqol.tasknh.net.Net;
import gtnhqol.tasknh.server.TaskServer;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ICustomPacket;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.event.EventNetworkChannel;
import org.apache.commons.lang3.tuple.Pair;

/** The channel on Forge 1.20.1. Either side may lack it; nothing is sent to a side that does. */
final class ForgeNet {

    private static final EventNetworkChannel CHANNEL =
            NetworkRegistry.newEventChannel(Net.CHANNEL, () -> "1", v -> true, v -> true);

    private ForgeNet() {
    }

    static void register() {
        CHANNEL.addListener((NetworkEvent.ClientCustomPayloadEvent event) -> {
            NetworkEvent.Context context = event.getSource().get();
            context.setPacketHandled(true);
            ServerPlayer player = context.getSender();
            if (player == null) return;
            byte[] data = event.getPayload().readByteArray(); // read now: the buffer is released after this call
            context.enqueueWork(() -> TaskServer.receive(player, data));
        });
        CHANNEL.addListener((NetworkEvent.ServerCustomPayloadEvent event) -> {
            NetworkEvent.Context context = event.getSource().get();
            context.setPacketHandled(true);
            byte[] data = event.getPayload().readByteArray();
            context.enqueueWork(() -> TaskClient.receive(data));
        });
        Net.toClient = (player, data) -> {
            if (CHANNEL.isRemotePresent(player.connection.connection)) {
                player.connection.send(build(NetworkDirection.PLAY_TO_CLIENT, data));
            }
        };
    }

    private static Packet<?> build(NetworkDirection direction, byte[] data) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeByteArray(data);
        ICustomPacket<Packet<?>> packet = direction.buildPacket(Pair.of(buf, 0), Net.CHANNEL);
        return packet.getThis();
    }

    // ---- client side (only called on the client) ----

    static void sendToServer(byte[] data) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) connection.send(build(NetworkDirection.PLAY_TO_SERVER, data));
    }

    static boolean serverHasChannel() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection != null && CHANNEL.isRemotePresent(connection.getConnection());
    }
}
