package fr.shoqapik.btemobs.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Servidor -> cliente: avisos del Lobby que el jugador ya ha visto (bits de WelcomeHandler.Step). Se manda al entrar al
 * mundo, también con el tutorial terminado: los avisos salen la primera vez que llega a cada sitio.
 */
public class WelcomeHintsPacket {
    public final int seen;

    public WelcomeHintsPacket(int seen) {
        this.seen = seen;
    }

    public static void encode(WelcomeHintsPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.seen);
    }

    public static WelcomeHintsPacket decode(FriendlyByteBuf buf) {
        return new WelcomeHintsPacket(buf.readInt());
    }

    public static void handle(WelcomeHintsPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> fr.shoqapik.btemobs.client.WelcomeClient.setHintsSeen(msg.seen)));
        ctx.get().setPacketHandled(true);
    }
}
