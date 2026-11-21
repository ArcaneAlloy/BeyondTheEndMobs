package fr.shoqapik.btemobs.packets;

import fr.shoqapik.btemobs.quest.WelcomeHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Cliente -> servidor: el cliente va a explicar un paso del recorrido del tutorial; el servidor lleva al jugador a su
 * sitio (delante del NPC, de la sala...). Solo si es el paso que toca.
 */
public class WelcomeTourPacket {
    public final WelcomeHandler.Step step;

    public WelcomeTourPacket(WelcomeHandler.Step step) {
        this.step = step;
    }

    public static void encode(WelcomeTourPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.step);
    }

    public static WelcomeTourPacket decode(FriendlyByteBuf buf) {
        return new WelcomeTourPacket(buf.readEnum(WelcomeHandler.Step.class));
    }

    public static void handle(WelcomeTourPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (player != null) WelcomeHandler.tourArrive(player, msg.step);
        });
        ctx.get().setPacketHandled(true);
    }
}
