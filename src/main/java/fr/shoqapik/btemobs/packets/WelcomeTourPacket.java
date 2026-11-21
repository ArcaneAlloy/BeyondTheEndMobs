package fr.shoqapik.btemobs.packets;

import fr.shoqapik.btemobs.quest.WelcomeHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Cliente -> servidor: el cliente va a explicar un paso del recorrido del tutorial; el servidor lleva al jugador a su
 * sitio (delante del NPC, de la sala...). Solo si es el paso que toca. stage: parte del paso, para los que tienen
 * más de un sitio (el Overworld Portal: primero la entrada de la Portal Room y después el portal).
 */
public class WelcomeTourPacket {
    public final WelcomeHandler.Step step;
    public final int stage;

    public WelcomeTourPacket(WelcomeHandler.Step step, int stage) {
        this.step = step;
        this.stage = stage;
    }

    public static void encode(WelcomeTourPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.step);
        buf.writeVarInt(msg.stage);
    }

    public static WelcomeTourPacket decode(FriendlyByteBuf buf) {
        return new WelcomeTourPacket(buf.readEnum(WelcomeHandler.Step.class), buf.readVarInt());
    }

    public static void handle(WelcomeTourPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (player != null) WelcomeHandler.tourArrive(player, msg.step, msg.stage);
        });
        ctx.get().setPacketHandled(true);
    }
}
