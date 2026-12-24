package gtnhqol.tasknh.net;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gtnhqol.tasknh.TaskNH;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.server.level.ServerPlayer;
//#if <=1.20.1
import net.minecraft.resources.ResourceLocation;
//#elif <=1.21.1
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
//#endif

/**
 * The one optional channel, {@code tasknh:msg}, both ways. A message is a JSON object with a "t" field naming it,
 * gzipped. A side without the mod is never sent one, so it can still connect.
 */
public final class Net {

    /** Far above any real task list, and a bound on what one message may expand to. */
    private static final int MAX_BYTES = 8 * 1024 * 1024;

    //#if <=1.20.1
    public static final ResourceLocation CHANNEL = new ResourceLocation(TaskNH.MODID, "msg");
    //#else
    public record Msg(byte[] data) implements CustomPacketPayload {
        public static final Type<Msg> TYPE = new Type<>(msgId());
        public static final StreamCodec<RegistryFriendlyByteBuf, Msg> CODEC =
                StreamCodec.of((buf, m) -> buf.writeByteArray(m.data()), buf -> new Msg(buf.readByteArray()));

        @Override
        public Type<Msg> type() {
            return TYPE;
        }
    }
    //#endif

    //#if 1.21.1
    private static ResourceLocation msgId() {
        return ResourceLocation.fromNamespaceAndPath(TaskNH.MODID, "msg");
    }
    //#elif >1.21.1
    private static Identifier msgId() {
        return Identifier.fromNamespaceAndPath(TaskNH.MODID, "msg");
    }
    //#endif

    /** Sends to a player whose client has the mod; set by the loader module. */
    public static BiConsumer<ServerPlayer, byte[]> toClient = (player, data) -> {
    };
    /** Sends to the server; set by the client loader module. */
    public static Consumer<byte[]> toServer = data -> {
    };
    /** Whether the server the client is on has the mod; set by the client loader module. */
    public static BooleanSupplier serverHasMod = () -> false;

    private Net() {
    }

    public static JsonObject message(String type) {
        JsonObject o = new JsonObject();
        o.addProperty("t", type);
        return o;
    }

    public static void send(ServerPlayer player, JsonObject message) {
        toClient.accept(player, encode(message));
    }

    public static void send(JsonObject message) {
        toServer.accept(encode(message));
    }

    public static byte[] encode(JsonObject message) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(bytes)) {
            out.write(message.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return bytes.toByteArray();
    }

    /** The message, or null when the bytes are not one. */
    public static JsonObject decode(byte[] data) {
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(data))) {
            byte[] bytes = in.readNBytes(MAX_BYTES);
            return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            TaskNH.LOGGER.warn("tasknh: unreadable message", e);
            return null;
        }
    }
}
