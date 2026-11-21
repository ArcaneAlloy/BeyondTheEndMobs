package fr.shoqapik.btemobs.quest;

import fr.shoqapik.btemobs.BteMobsMod;
import fr.shoqapik.btemobs.entity.BteAbstractEntity;
import fr.shoqapik.btemobs.entity.BteNpcType;
import fr.shoqapik.btemobs.packets.WelcomePacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Bienvenida al entrar por primera vez en un mundo.
 *
 * 1. El cliente muestra dos títulos en el centro de la pantalla: esto es The Forgotten Realm, donde viven los 4 NPCs que
 *    ayudarán en la aventura, y el objetivo es conseguir los 24 Ojos de Ender.
 * 2. Pasos del inventario (ver ORDER): abrir el menú de Ojos de Ender y después el libro de quests.
 * 3. Recorrido (ver isTourStep): el servidor lleva al jugador a cada sitio (delante de Anna, Noah, Antonio y Oriana, la
 *    planta de las salas, el Summoning Altar, el Crafting Terminal, el Jumbo Furnace, el Dimensional Storage, la
 *    waystone, el teletransportador a la Home Zone, el ascensor y el Overworld Portal) y el cliente explica cada uno
 *    con una tarjeta. Los de solo tarjeta cuentan al pasarla; la waystone cuenta al activarla, el teletransportador al
 *    llegar a la Home Zone (si no lo usa, se le lleva), la vuelta con el botón de Teletransporte al llegar al Lobby, el
 *    ascensor al bajar a la Portal Room y el Overworld Portal al llegar al Overworld, donde termina el tutorial.
 * 4. El resto (mochila, y los sitios del Lobby si se salta el tutorial) no es un paso: sale un aviso la primera vez que
 *    el jugador llega a cada sitio (ver HINTS), también con el tutorial terminado.
 *
 * Los títulos se repiten en cada entrada hasta que se pasan.
 * El estado se guarda por jugador en sus datos persistentes (se mantiene al morir).
 */
@Mod.EventBusSubscriber(modid = BteMobsMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WelcomeHandler {

    private WelcomeHandler() {}

    private static final String TAG = "bte_mobs_welcome";
    private static final String SHOWN = "shown";
    private static final String TALKED = "talked";
    private static final String DONE = "done";
    /** Ya ha pasado los títulos de bienvenida (no vuelven a salir al entrar al mundo). */
    private static final String INTRO = "intro_seen";

    /** Bloque del paso del Obelisco de Experiencia. */
    public static final ResourceLocation OBELISK_ID = new ResourceLocation("experienceobelisk", "experience_obelisk");

    /**
     * Pasos del recorrido. El bit de cada paso es su posición en el enum (no cambiar el orden de las constantes, se
     * guarda en los datos del jugador); el orden en que hay que hacerlos es ORDER.
     */
    public enum Step {
        BLACKSMITH(BteNpcType.BLACKSMITH),
        EXPLORER(BteNpcType.EXPLORER),
        WARLOCK(BteNpcType.WARLOCK),
        DRUID(BteNpcType.DRUID),
        /** Abrir el Obelisco de Experiencia que hay junto a Noah. */
        OBELISK(null),
        /** Abrir el menú de Ojos de Ender con su botón del inventario (lo detecta el cliente). */
        ENDER_EYES(null),
        /** Abrir el libro de quests con su botón del inventario (lo detecta el cliente). */
        QUEST_LOG(null),
        /** Usar el botón "Teleport to The Forgotten Realm" del inventario (Forgotten Tome Menu). */
        TELEPORT(null),
        /** Activar la waystone del Lobby (la que queda delante al llegar con el teletransporte). */
        WAYSTONE(null),
        /** Ir a su Home Zone (la zona de construcción, en x≈5000 del Lobby). */
        HOME_ZONE(null),
        /** Volver al Lobby desde la Home Zone con el botón de teletransporte. */
        HOME_RETURN(null),
        /** Abrir el Crafting Terminal de la Storage Room (Tom's Simple Storage). */
        STORAGE(null),
        /** Abrir el Jumbo Furnace que hay a la derecha del Crafting Terminal. */
        FURNACE(null),
        /** Abrir el Dimensional Storage (Dimensional Storage Actuator de Occultism) con clic derecho. */
        DIM_STORAGE(null),
        /** Abrir el Dimensional Storage con su botón del inventario (lo detecta el cliente). */
        DIM_STORAGE_BUTTON(null),
        /** Entrar en la sala del Summoning Altar (lo detecta el cliente: se acerca al altar). */
        ALTAR(null),
        /** Ir al ascensor del Lobby (planta de arriba). */
        ELEVATOR(null),
        /** Bajar con el ascensor a la segunda planta: la Portal Room. */
        PORTAL_ROOM(null),
        /** Bajar a la tercera planta: el portal Beyond The End. */
        BTE_PORTAL(null),
        /** Dentro del menú de Ojos de Ender: abrir la dimensión del Twilight Forest (lo detecta el cliente). */
        EE_DIMENSION(null),
        /** Dentro del menú de Ojos de Ender: abrir uno de los Ojos (lo detecta el cliente). */
        EE_EYE(null),
        /** Dentro del menú de Ojos de Ender: abrir uno de los menús de recetas (lo detecta el cliente). */
        EE_RECIPES(null),
        /** Abrir el menú para cambiar el nombre de la waystone (mano vacía + Shift + clic derecho; lo detecta el cliente). */
        WAYSTONE_RENAME(null),
        /** Abrir el Matrix Storage desde el menú de Ojos de Ender (tiers del Dimensional Storage; lo detecta el cliente). */
        MATRIX(null),
        /** Hablar con el Noah de la Portal Room (NPC5). */
        PORTAL_NOAH(BteNpcType.NPC5),
        /** Volver a subir con el ascensor a la Portal Room (piso 2) después de ver el portal Beyond The End. */
        BACK_TO_PORTAL_ROOM(null),
        /** Mochila de Backpacked: equiparla en la casilla "Back" de Curios (se salta sola si ya la lleva). */
        BACKPACK_EQUIP(null),
        /** Abrir la mochila (botón del inventario del addon btebackpackbutton, o su tecla). */
        BACKPACK_OPEN(null),
        /** Abrir "Customize" dentro de la mochila (skins de la mochila). */
        BACKPACK_SKINS(null),
        /** Llegar a la Storage Room (antes de abrir el Crafting Terminal); lo detecta el cliente por cercanía. */
        STORAGE_ROOM(null),
        /** Recorrido: la planta de las 4 salas (Summoning Altar, Storage Room, waystone y ascensor). */
        LOWER_FLOOR(null),
        /** Recorrido: delante del Overworld Portal de la Portal Room; cuenta al llegar al Overworld (último paso). */
        OVERWORLD_PORTAL(null);

        /** NPC del paso, o null si no es hablar con un NPC. */
        public final BteNpcType npc;

        Step(BteNpcType npc) {
            this.npc = npc;
        }

        public int bit() {
            return 1 << ordinal();
        }
    }

    /**
     * Orden del tutorial: el menú de Ojos de Ender y el libro de quests (desde el inventario), y el recorrido con
     * teletransportes: Anna, Noah, el Obelisco de Experiencia (junto a Noah), Antonio, Oriana, la planta de las salas, Summoning Altar, Crafting Terminal, Jumbo
     * Furnace, Dimensional Storage, waystone, teletransportador, Home Zone y ascensor (hasta la Portal Room).
     * Los demás pasos del enum ya no están en el orden: se guardan por compatibilidad con los datos de los jugadores, y
     * algunos se usan como avisos (HINTS).
     */
    public static final Step[] ORDER = {Step.ENDER_EYES, Step.QUEST_LOG,
            Step.BLACKSMITH, Step.WARLOCK, Step.OBELISK, Step.EXPLORER, Step.DRUID,
            Step.LOWER_FLOOR, Step.ALTAR, Step.STORAGE, Step.FURNACE, Step.DIM_STORAGE,
            Step.WAYSTONE, Step.HOME_ZONE, Step.HOME_RETURN, Step.ELEVATOR, Step.OVERWORLD_PORTAL};

    /** Pasos del recorrido: el servidor lleva al jugador a su sitio (ver tourArrive) y el cliente lo explica. */
    public static boolean isTourStep(Step step) {
        return isTourCardStep(step) || step == Step.WAYSTONE || step == Step.HOME_ZONE || step == Step.HOME_RETURN
                || step == Step.ELEVATOR || step == Step.OVERWORLD_PORTAL;
    }

    /** Pasos del recorrido que son solo una explicación: cuentan cuando el cliente termina de mostrar su tarjeta. */
    public static boolean isTourCardStep(Step step) {
        return step == Step.BLACKSMITH || step == Step.WARLOCK || step == Step.EXPLORER || step == Step.DRUID
                || step == Step.OBELISK || step == Step.LOWER_FLOOR || step == Step.ALTAR || step == Step.STORAGE || step == Step.FURNACE
                || step == Step.DIM_STORAGE;
    }

    /**
     * Avisos del Lobby: no son pasos del tutorial. Cada uno sale una sola vez, la primera vez que el jugador llega a ese
     * sitio (lo detecta el cliente y avisa con WelcomeStepPacket). Se guardan en HINTS_TAG con el bit de su paso.
     * HOME_ZONE: entrar en la Home Zone. BACKPACK_EQUIP: tener una mochila sin ponérsela. BACKPACK_SKINS: abrir la
     * mochila. ALTAR: entrar en la sala del Summoning Altar. ELEVATOR: subirse al ascensor de arriba. PORTAL_ROOM: bajar a
     * la Portal Room.
     */
    public static final Step[] HINTS = {Step.HOME_ZONE, Step.BACKPACK_EQUIP, Step.BACKPACK_SKINS, Step.ALTAR,
            Step.ELEVATOR, Step.PORTAL_ROOM};
    public static final int ALL_HINTS;
    private static final String HINTS_TAG = "hints";

    public static boolean isHint(Step step) {
        for (Step hint : HINTS) if (hint == step) return true;
        return false;
    }

    /**
     * Ascensor del Lobby (bloques de ascensor, p. ej. "Orange Elevator"): tres plantas, la de arriba (y≈112), la
     * Portal Room (y≈80) y la del portal Beyond The End (y≈53).
     */
    public static boolean isElevator(ResourceLocation id) {
        return id != null && (id.getNamespace().startsWith("elevator") || id.getPath().contains("elevator"));
    }

    /** Sala del ascensor de la planta de arriba del Lobby (el recorrido lleva al jugador encima). */
    public static final net.minecraft.core.BlockPos ELEVATOR_TOP = new net.minecraft.core.BlockPos(0, 112, -38);

    /** Planta del ascensor en la que está el jugador (0 arriba, 1 Portal Room, 2 portal), o -1 si no está sobre él. */
    public static int elevatorFloor(ServerPlayer player) {
        net.minecraft.core.BlockPos below = new net.minecraft.core.BlockPos(player.getX(), player.getY() - 0.2D, player.getZ());
        if (!isElevator(ForgeRegistries.BLOCKS.getKey(player.level.getBlockState(below).getBlock()))) return -1;
        double y = player.getY();
        return y >= 100 ? 0 : y >= 67 ? 1 : 2;
    }

    /** Summoning Altar (mod summoningrituals: el normal o el indestructible del Lobby). */
    public static boolean isAltar(ResourceLocation id) {
        return id != null && id.getNamespace().equals("summoningrituals") && id.getPath().contains("altar");
    }

    /** Dimensional Storage Actuator (Occultism) de la Storage Room. */
    public static final ResourceLocation DIM_STORAGE_ID = new ResourceLocation("occultism", "storage_controller");

    /** Bloques del Jumbo Furnace (multibloque de 3x3x3, todos del mod jumbofurnace). */
    public static boolean isJumboFurnace(ResourceLocation id) {
        return id != null && id.getNamespace().equals("jumbofurnace") && id.getPath().startsWith("jumbo_furnace");
    }

    /** Teletransportador a la Home Zone (Simple Teleporters), junto a la waystone del Lobby. */
    public static final ResourceLocation HOME_TELEPORTER_ID = new ResourceLocation("teleporters", "teleporter");

    /** Crafting Terminal de la Storage Room. */
    public static final ResourceLocation CRAFTING_TERMINAL_ID = new ResourceLocation("toms_storage", "ts.crafting_terminal");
    /** La Home Zone empieza en x≈5000 del Lobby (chunks 300-320); todo lo que esté más allá de x=4800 cuenta. */
    public static final double HOME_ZONE_MIN_X = 4800.0D;

    /**
     * Hablar con Anna, Antonio, Noah u Oriana: el paso cuenta cuando el jugador ve la guía del NPC (botón de su
     * diálogo) o confirma que se la salta. Lo avisa el cliente.
     */
    public static boolean isGuideStep(Step step) {
        return step == Step.BLACKSMITH || step == Step.EXPLORER || step == Step.WARLOCK || step == Step.DRUID;
    }

    /** Pasos que detecta el cliente (pantallas que solo existen en el cliente) y avisa con WelcomeStepPacket. */
    public static boolean isClientStep(Step step) {
        return isGuideStep(step) || isTourCardStep(step) || step == Step.ENDER_EYES || step == Step.EE_DIMENSION || step == Step.EE_EYE || step == Step.EE_RECIPES
                || step == Step.QUEST_LOG || step == Step.DIM_STORAGE_BUTTON || step == Step.ALTAR
                || step == Step.WAYSTONE_RENAME || step == Step.MATRIX
                || step == Step.BACKPACK_OPEN || step == Step.BACKPACK_SKINS || step == Step.STORAGE_ROOM;
    }

    /**
     * El cliente avisa de que ha abierto la pantalla de un paso (solo cuenta si es el que toca), o de que ya ha mostrado
     * un aviso del Lobby (se guarda para que no vuelva a salir).
     */
    public static void completeFromClient(ServerPlayer player, Step step) {
        if (step == null) return;
        // El Summoning Altar, la Home Zone y el ascensor son avisos y también paradas del recorrido: si es el paso que
        // toca, es el paso (los avisos no salen durante el tutorial)
        if (isHint(step) && currentStep(player) != step) {
            CompoundTag tag = data(player);
            tag.putInt(HINTS_TAG, tag.getInt(HINTS_TAG) | step.bit());
            return;
        }
        if (step == Step.WAYSTONE) {
            // Ya ha visto la tarjeta de la waystone: desde ahora cuenta en cuanto la active (o ya, si estaba activa)
            if (currentStep(player) != Step.WAYSTONE) return;
            WAYSTONE_ARMED.add(player.getUUID());
            if (QuestTriggers.hasActiveWaystoneIn(player, LOBBY)) complete(player, s -> s == Step.WAYSTONE);
            return;
        }
        if (step == Step.HOME_ZONE) {
            // No ha usado el teletransportador: se le lleva a su Home Zone
            if (currentStep(player) != Step.HOME_ZONE) return;
            if (!inHomeZone(player)) teleportHome(player);
            complete(player, s -> s == Step.HOME_ZONE);
            return;
        }
        if (!isClientStep(step)) return;
        complete(player, current -> current == step);
    }
    public static final int ALL;
    static {
        int all = 0;
        for (Step step : ORDER) all |= step.bit();
        ALL = all;
        int hints = 0;
        for (Step step : HINTS) hints |= step.bit();
        ALL_HINTS = hints;
    }

    /**
     * Avisos del Lobby ya vistos. La primera vez (mundos de antes de los avisos): si ya había terminado o saltado el
     * tutorial antiguo, que recorría todo el Lobby, se dan todos por vistos; si estaba a mitad, los de los sitios por los
     * que ya había pasado.
     */
    private static int hints(CompoundTag tag) {
        if (!tag.contains(HINTS_TAG)) {
            int seen = 0;
            if (tag.getBoolean(DONE)) {
                seen = ALL_HINTS;
            } else {
                int talked = tag.getInt(TALKED);
                if ((talked & (Step.HOME_ZONE.bit() | Step.HOME_RETURN.bit())) != 0) seen |= Step.HOME_ZONE.bit();
                if ((talked & (Step.BACKPACK_EQUIP.bit() | Step.BACKPACK_OPEN.bit())) != 0) seen |= Step.BACKPACK_EQUIP.bit();
                if ((talked & Step.BACKPACK_SKINS.bit()) != 0) seen |= Step.BACKPACK_SKINS.bit();
                if ((talked & Step.ALTAR.bit()) != 0) seen |= Step.ALTAR.bit();
                if ((talked & Step.ELEVATOR.bit()) != 0) seen |= Step.ELEVATOR.bit();
                if ((talked & (Step.PORTAL_ROOM.bit() | Step.BTE_PORTAL.bit())) != 0) seen |= Step.PORTAL_ROOM.bit();
            }
            tag.putInt(HINTS_TAG, seen);
        }
        return tag.getInt(HINTS_TAG);
    }

    /** Paso que toca ahora (el primero de ORDER sin hacer), o null si ya están todos. */
    public static Step current(int done) {
        for (Step step : ORDER) if ((done & step.bit()) == 0) return step;
        return null;
    }

    private static CompoundTag data(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag tag = persisted.getCompound(TAG);
        persisted.put(TAG, tag);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return tag;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag tag = data(player);
        // Avisos del Lobby: se mandan siempre, también con el tutorial terminado
        BteMobsMod.sendToClient(new fr.shoqapik.btemobs.packets.WelcomeHintsPacket(hints(tag)), player);
        if (tag.getBoolean(DONE)) return;
        tag.putBoolean(SHOWN, true);
        // Los títulos de bienvenida salen una sola vez: hasta que el jugador los pasa (el cliente avisa al acabar).
        // Si sale del mundo a mitad, vuelven a salir. Después, al entrar solo se restaura el paso que toca.
        int talked = tag.getInt(TALKED);
        // Si se han quitado pasos del orden (dimensiones, Noah de la Portal Room) puede que ya lo tenga todo hecho
        if (talked != 0 && current(talked) == null) {
            tag.putBoolean(DONE, true);
            return;
        }
        boolean intro = talked == 0 && !tag.getBoolean(INTRO);
        BteMobsMod.sendToClient(new WelcomePacket(intro, talked, false), player);
    }

    /** Hablar con un NPC del Lobby cuenta para el objetivo (se mira antes de que el NPC procese el clic). */
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getTarget() instanceof BteAbstractEntity npc)) return;
        // Los NPCs con guía no cuentan al hablar: cuentan al ver (o saltar) su guía desde el diálogo
        complete(player, step -> step.npc != null && step.npc == npc.getNpcType() && !isGuideStep(step));
    }

    /**
     * Abrir (clic derecho) el Obelisco de Experiencia cuenta para su paso (ya no está en el orden). El Crafting
     * Terminal, el Jumbo Furnace y el Dimensional Storage ya no cuentan al abrirlos: en el recorrido son solo una
     * explicación y cuentan al pasar su tarjeta.
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(player.level.getBlockState(event.getPos()).getBlock());
        // El Obelisco ahora es una parada del recorrido: cuenta al pasar su tarjeta, no al abrirlo
        if (OBELISK_ID.equals(id)) complete(player, step -> step == Step.OBELISK && !isTourStep(step));
    }

    /** Paso que toca ahora al jugador (null si ha terminado). */
    private static Step currentStep(ServerPlayer player) {
        CompoundTag tag = data(player);
        return tag.getBoolean(DONE) ? null : current(tag.getInt(TALKED));
    }

    /** Completa el paso que toca si cumple la condición (solo cuenta en orden). */
    private static void complete(ServerPlayer player, java.util.function.Predicate<Step> matches) {
        CompoundTag tag = data(player);
        if (tag.getBoolean(DONE)) return;
        int done = tag.getInt(TALKED);
        Step step = current(done);
        if (step == null || !matches.test(step)) return;
        done |= step.bit();
        tag.putInt(TALKED, done);
        tag.putBoolean(INTRO, true);
        boolean finished = current(done) == null;
        if (finished) {
            tag.putBoolean(DONE, true);
            WAYSTONE_ARMED.remove(player.getUUID());
            // El recorrido ya ha pasado por la Home Zone, el Summoning Altar, el ascensor y la Portal Room: sus avisos
            // no tienen que volver a salir
            // Tampoco el de la mochila: ya la lleva puesta desde el principio (la del Starter Kit)
            int seen = hints(tag) | Step.HOME_ZONE.bit() | Step.ALTAR.bit() | Step.ELEVATOR.bit() | Step.PORTAL_ROOM.bit()
                    | Step.BACKPACK_EQUIP.bit();
            tag.putInt(HINTS_TAG, seen);
            BteMobsMod.sendToClient(new fr.shoqapik.btemobs.packets.WelcomeHintsPacket(seen), player);
        }
        BteMobsMod.sendToClient(new WelcomePacket(false, done, finished), player);
    }

    // ------------------------------------------------------------------ Pasos del teletransporte y de la waystone

    /** Punto de llegada del botón "Teleport to The Forgotten Realm" (Forgotten Tome Menu). */
    private static final ResourceLocation LOBBY_ID = new ResourceLocation("ender_journey", "the_forgotten_realm");
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> LOBBY =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.Registry.DIMENSION_REGISTRY, LOBBY_ID);
    private static final double TP_X = 0.0D, TP_Y = 116.0D, TP_Z = 0.0D;
    /** Distancia al punto de llegada para darlo por bueno, y salto mínimo entre dos ticks para que sea un teletransporte. */
    private static final double ARRIVAL_RADIUS_SQR = 3.0D * 3.0D;
    private static final double MIN_JUMP_SQR = 6.0D * 6.0D;
    private static final java.util.Map<java.util.UUID, net.minecraft.world.phys.Vec3> LAST_POS = new java.util.HashMap<>();

    /**
     * El botón teletransporta al jugador al punto de llegada del Lobby (0 116 0). No hay evento para eso, así que
     * mientras toque este paso se mira cada tick si el jugador ha "saltado" de golpe hasta ese punto.
     */
    @SubscribeEvent
    public static void onWelcomePlayerTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        net.minecraft.world.phys.Vec3 pos = player.position();
        net.minecraft.world.phys.Vec3 last = LAST_POS.put(player.getUUID(), pos);
        // Pasos por posición (waystone del Lobby, ascensor, Home Zone): se miran cada medio segundo
        if (player.tickCount % 10 == 0) {
            CompoundTag tag = data(player);
            Step step = tag.getBoolean(DONE) ? null : current(tag.getInt(TALKED));
            // Jugador nuevo: la mochila del Starter Kit se le pone en la espalda (ranura de Curios)
            if (!tag.getBoolean(DONE)) autoEquipBackpack(player, tag);
            boolean inLobby = player.level.dimension().location().equals(LOBBY_ID);
            if (step == Step.OVERWORLD_PORTAL) {
                // Ha atravesado el Overworld Portal: empieza la aventura y termina el tutorial
                if (player.level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
                    complete(player, s -> s == Step.OVERWORLD_PORTAL);
                }
            } else if (step == Step.WAYSTONE) {
                // Solo después de ver su tarjeta (si ya estaba activa, no se salta la explicación)
                if (WAYSTONE_ARMED.contains(player.getUUID()) && QuestTriggers.hasActiveWaystoneIn(player, LOBBY)) {
                    complete(player, s -> s == Step.WAYSTONE);
                }
            } else if (step == Step.ELEVATOR && inLobby && elevatorFloor(player) >= 1) {
                // Recorrido: ha bajado con el ascensor a la Portal Room (o más abajo)
                complete(player, s -> s == Step.ELEVATOR);
            } else if (step == Step.PORTAL_ROOM && inLobby && elevatorFloor(player) == 1) {
                complete(player, s -> s == Step.PORTAL_ROOM);
            } else if (step == Step.BTE_PORTAL && inLobby && elevatorFloor(player) == 2) {
                complete(player, s -> s == Step.BTE_PORTAL);
            } else if (step == Step.BACK_TO_PORTAL_ROOM && inLobby && elevatorFloor(player) == 1) {
                complete(player, s -> s == Step.BACK_TO_PORTAL_ROOM);
            } else if (step == Step.BACKPACK_EQUIP || step == Step.BACKPACK_OPEN || step == Step.BACKPACK_SKINS) {
                tickBackpack(player, tag, step);
            } else if (step == Step.HOME_ZONE && inHomeZone(player)) {
                // Ya está en su Home Zone
                complete(player, s -> s == Step.HOME_ZONE);
            }
        }
        if (last == null || last.distanceToSqr(pos) < MIN_JUMP_SQR) return;
        if (!player.level.dimension().location().equals(LOBBY_ID)) return;
        if (pos.distanceToSqr(TP_X, TP_Y, TP_Z) > ARRIVAL_RADIUS_SQR) return;
        // Teletransporte al Lobby: primero para aprenderlo, y después para volver de la Home Zone
        complete(player, step -> step == Step.TELEPORT || step == Step.HOME_RETURN);
    }

    /** Si llega al Lobby desde otra dimensión con el botón, también cuenta. */
    @SubscribeEvent
    public static void onWelcomeChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!event.getTo().location().equals(LOBBY_ID)) return;
        if (player.position().distanceToSqr(TP_X, TP_Y, TP_Z) > ARRIVAL_RADIUS_SQR) return;
        complete(player, step -> step == Step.TELEPORT || step == Step.HOME_RETURN);
    }

    // ------------------------------------------------------------------ Mochila (Backpacked)

    /** La mochila del kit inicial ya se ha equipado sola (una sola vez: si después se la quita, no se vuelve a poner). */
    private static final String BACKPACK_EQUIPPED = "backpack_equipped";
    private static java.lang.reflect.Method setBackpackStack;
    private static final ResourceLocation BACKPACK_ID = new ResourceLocation("backpacked", "backpack");
    private static java.lang.reflect.Method getBackpackStack;
    private static boolean backpackLookedUp = false;

    /**
     * Mochila equipada (Backpacked.getBackpackStack, por reflexión: no hay dependencia del mod).
     * null si Backpacked no está o su API ha cambiado.
     */
    private static net.minecraft.world.item.ItemStack equippedBackpack(ServerPlayer player) {
        if (!backpackLookedUp) {
            backpackLookedUp = true;
            try {
                if (net.minecraftforge.fml.ModList.get().isLoaded("backpacked")) {
                    Class<?> backpacked = Class.forName("com.mrcrayfish.backpacked.Backpacked");
                    getBackpackStack = backpacked.getMethod("getBackpackStack", Player.class);
                    setBackpackStack = backpacked.getMethod("setBackpackStack", Player.class,
                            net.minecraft.world.item.ItemStack.class);
                }
            } catch (Throwable ignored) {
                getBackpackStack = null;
                setBackpackStack = null;
            }
        }
        if (getBackpackStack == null) return null;
        try {
            Object stack = getBackpackStack.invoke(null, player);
            return stack instanceof net.minecraft.world.item.ItemStack s ? s : net.minecraft.world.item.ItemStack.EMPTY;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * El Starter Kit da la mochila en el inventario (no sabe usar ranuras de Curios). Mientras el jugador no ha
     * terminado el tutorial, la primera mochila que tenga en el inventario se le pone en la espalda, si no lleva
     * ninguna. Solo una vez por jugador.
     */
    private static void autoEquipBackpack(ServerPlayer player, CompoundTag tag) {
        if (tag.getBoolean(BACKPACK_EQUIPPED)) return;
        net.minecraft.world.item.ItemStack worn = equippedBackpack(player);
        if (worn == null) return;
        if (!worn.isEmpty()) {
            tag.putBoolean(BACKPACK_EQUIPPED, true);
            return;
        }
        net.minecraft.world.item.Item item = ForgeRegistries.ITEMS.getValue(BACKPACK_ID);
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            net.minecraft.world.item.ItemStack stack = inv.getItem(i);
            if (stack.isEmpty() || stack.getItem() != item) continue;
            net.minecraft.world.item.ItemStack one = stack.copy();
            one.setCount(1);
            if (!wearBackpack(player, one)) return;
            stack.shrink(1);
            inv.setChanged();
            tag.putBoolean(BACKPACK_EQUIPPED, true);
            return;
        }
    }

    /** Pone la mochila en la espalda (Backpacked usa la ranura "back" de Curios si está Curios). */
    private static boolean wearBackpack(ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
        net.minecraft.world.item.ItemStack worn = equippedBackpack(player);
        if (setBackpackStack == null || worn == null || !worn.isEmpty()) return false;
        try {
            Object ok = setBackpackStack.invoke(null, player, stack);
            if (!(ok instanceof Boolean b) || !b) return false;
            net.minecraft.world.item.ItemStack now = equippedBackpack(player);
            return now != null && !now.isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Pasos de la mochila (ya no están en ORDER: se quedan por si se vuelven a usar). Sin Backpacked se dan por hechos. Equiparla cuenta en cuanto la lleva puesta (si ya la
     * llevaba, el paso se salta solo). La mochila la da el Starter Kit.
     */
    private static void tickBackpack(ServerPlayer player, CompoundTag tag, Step step) {
        net.minecraft.world.item.ItemStack worn = equippedBackpack(player);
        if (worn == null) {
            complete(player, s -> s == step);
            return;
        }
        if (step != Step.BACKPACK_EQUIP) return;
        if (!worn.isEmpty()) complete(player, s -> s == Step.BACKPACK_EQUIP);
    }

    /** Al reaparecer tras morir no cuenta como teletransporte. */
    @SubscribeEvent
    public static void onWelcomeRespawn(PlayerEvent.PlayerRespawnEvent event) {
        LAST_POS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onWelcomeLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_POS.remove(event.getEntity().getUUID());
        WAYSTONE_ARMED.remove(event.getEntity().getUUID());
    }

    // ------------------------------------------------------------------ Recorrido (teletransportes)

    /** Jugadores que ya han visto la tarjeta de la waystone: su paso cuenta en cuanto la activen. */
    private static final java.util.Set<java.util.UUID> WAYSTONE_ARMED = new java.util.HashSet<>();

    /** Teletransportador a la Home Zone del Lobby (Simple Teleporters), y a dónde lleva si no se puede leer su cristal. */
    private static final net.minecraft.core.BlockPos HOME_TELEPORTER = new net.minecraft.core.BlockPos(-33, 111, -4);
    private static final double HOME_X = 5000.5D, HOME_Y = 1.0D, HOME_Z = 0.5D;
    private static final float HOME_YAW = 52.84F;

    /**
     * Posición de los NPCs en el Lobby, por si el NPC no está cargado al llegar a su paso (su entidad se busca siempre
     * primero, por si se ha movido).
     */
    private static final java.util.Map<BteNpcType, net.minecraft.world.phys.Vec3> NPC_HOME = java.util.Map.of(
            BteNpcType.BLACKSMITH, new net.minecraft.world.phys.Vec3(62.5D, 134.0D, 0.5D),
            BteNpcType.WARLOCK, new net.minecraft.world.phys.Vec3(-62.5D, 134.0D, 0.5D),
            BteNpcType.EXPLORER, new net.minecraft.world.phys.Vec3(3.5D, 133.0D, -69.5D),
            BteNpcType.DRUID, new net.minecraft.world.phys.Vec3(-2.5D, 129.0D, 53.5D));

    /** Sitio al que se lleva al jugador: posición de los pies y hacia dónde mira. */
    private record Stop(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {}

    public static boolean inHomeZone(ServerPlayer player) {
        return player.level.dimension().location().equals(LOBBY_ID) && player.getX() > HOME_ZONE_MIN_X;
    }

    /**
     * El cliente va a explicar este paso del recorrido: se lleva al jugador a su sitio. Solo si es el paso que toca
     * (al volver a entrar al mundo a mitad del recorrido, se le vuelve a llevar).
     */
    public static void tourArrive(ServerPlayer player, Step step, int stage) {
        if (step == null || !isTourStep(step) || currentStep(player) != step) return;
        Stop stop = stopFor(player, step, stage);
        if (stop == null) return;
        player.stopRiding();
        player.teleportTo(stop.level(), stop.x(), stop.y(), stop.z(), stop.yaw(), stop.pitch());
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.fallDistance = 0.0F;
        // No cuenta como el teletransporte del botón del inventario
        LAST_POS.put(player.getUUID(), player.position());
    }

    /**
     * Sitio de cada paso del recorrido. Las salas: donde se queda el jugador y lo que tiene que tener delante (el
     * Summoning Altar, el Crafting Terminal...). Los NPCs: delante de ellos, mirándoles. La Home Zone: donde esté.
     */
    private static Stop stopFor(ServerPlayer player, Step step, int stage) {
        net.minecraft.server.level.ServerLevel lobby = player.server.getLevel(LOBBY);
        if (lobby == null) return null;
        return switch (step) {
            case BLACKSMITH, WARLOCK, EXPLORER, DRUID -> npcStop(lobby, player, step.npc);
            // Planta de las salas: en el centro, mirando hacia el Summoning Altar (la primera que se visita)
            // Obelisco de Experiencia, junto a Noah
            case OBELISK -> roomStop(lobby, -63, 136, 7, -62.5D, 137.5D, 9.5D);
            case LOWER_FLOOR -> roomStop(lobby, 0, 116, 0, 33.5D, 116.6D, 0.5D);
            case ALTAR -> roomStop(lobby, 31, 114, 0, 33.5D, 115.5D, 0.5D);
            case STORAGE -> roomStop(lobby, 0, 112, 30, 0.5D, 113.5D, 32.5D);
            case FURNACE -> roomStop(lobby, -7, 112, 29, -11.5D, 113.5D, 29.5D);
            case DIM_STORAGE -> roomStop(lobby, 4, 112, 29, 8.5D, 113.5D, 29.5D);
            case WAYSTONE -> roomStop(lobby, -33, 111, 1, -32.5D, 112.0D, 4.5D);
            case HOME_ZONE -> roomStop(lobby, -33, 111, -2, -32.5D, 111.3D, -3.5D);
            // Encima del ascensor, mirando hacia el Lobby
            case ELEVATOR -> roomStop(lobby, 0, 112, -33, 0.5D, 110.0D, -20.5D);
            // Primero en la entrada de la Portal Room (al bajar del ascensor), mirando hacia la sala; después delante
            // del Overworld Portal, mirándolo
            case OVERWORLD_PORTAL -> stage == 0
                    ? roomStop(lobby, 0, 80, -28, 0.5D, 81.6D, 10.0D)
                    : roomStop(lobby, 0, 87, 30, 0.5D, 89.0D, 32.5D);
            default -> null;
        };
    }

    /** En (x, y, z) o lo más cerca posible en vertical (por si el suelo es una losa), mirando a (lx, ly, lz). */
    private static Stop roomStop(net.minecraft.server.level.ServerLevel level, int x, int y, int z, double lx, double ly, double lz) {
        Double feet = null;
        for (int dy : new int[]{0, 1, -1, 2, -2, 3}) {
            feet = floorAt(level, new net.minecraft.core.BlockPos(x, y + dy, z));
            if (feet != null) break;
        }
        double fy = feet != null ? feet : y;
        return looking(level, x + 0.5D, fy, z + 0.5D, lx, ly, lz);
    }

    /**
     * Delante del NPC, a unos 3 bloques y mirándole: primero por el lado que da al centro del Lobby (donde está su
     * mostrador), después por el resto. Tiene que haber suelo, sitio para el jugador y que se le vea.
     */
    private static Stop npcStop(net.minecraft.server.level.ServerLevel level, ServerPlayer player, BteNpcType type) {
        net.minecraft.world.phys.Vec3 npc = null;
        double best = Double.MAX_VALUE;
        net.minecraft.world.phys.Vec3 home = NPC_HOME.get(type);
        for (net.minecraft.world.entity.Entity entity : level.getAllEntities()) {
            if (!(entity instanceof BteAbstractEntity e) || e.getNpcType() != type || !e.isAlive()) continue;
            double d = home != null ? e.position().distanceToSqr(home) : 0.0D;
            if (d < best) {
                best = d;
                npc = e.position();
            }
        }
        if (npc == null) npc = home;
        if (npc == null) return null;
        double eyeY = npc.y + 1.6D;
        // Direcciones: hacia el centro del Lobby, y después las demás alrededor
        double base = Math.atan2(-npc.z, -npc.x);
        double[] turns = {0, 1, -1, 2, -2, 3, -3, 4};
        double[] distances = {3.0D, 2.5D, 3.5D, 2.0D, 4.0D};
        Stop fallback = null;
        for (double turn : turns) {
            double angle = base + turn * Math.PI / 4.0D;
            for (double dist : distances) {
                double cx = npc.x + Math.cos(angle) * dist, cz = npc.z + Math.sin(angle) * dist;
                int bx = net.minecraft.util.Mth.floor(cx), bz = net.minecraft.util.Mth.floor(cz);
                for (int dy = 2; dy >= -4; dy--) {
                    Double feet = floorAt(level, new net.minecraft.core.BlockPos(bx, net.minecraft.util.Mth.floor(npc.y) + dy, bz));
                    if (feet == null) continue;
                    Stop stop = looking(level, bx + 0.5D, feet, bz + 0.5D, npc.x, eyeY, npc.z);
                    if (fallback == null) fallback = stop;
                    net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(bx + 0.5D, feet + 1.62D, bz + 0.5D);
                    net.minecraft.world.phys.Vec3 to = new net.minecraft.world.phys.Vec3(npc.x, eyeY, npc.z);
                    net.minecraft.world.phys.HitResult hit = level.clip(new net.minecraft.world.level.ClipContext(eye, to,
                            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return stop;
                    break;
                }
            }
        }
        return fallback != null ? fallback : looking(level, npc.x, npc.y, npc.z + 2.0D, npc.x, eyeY, npc.z);
    }

    /**
     * Altura de los pies si el jugador cabe con los pies en ese bloque: el bloque y el de encima sin colisión, y suelo
     * debajo (se usa la parte de arriba de su forma: una losa deja los pies a media altura). null si no cabe.
     */
    private static Double floorAt(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos feet) {
        if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) return null;
        if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) return null;
        net.minecraft.core.BlockPos below = feet.below();
        net.minecraft.world.phys.shapes.VoxelShape shape = level.getBlockState(below).getCollisionShape(level, below);
        if (shape.isEmpty()) return null;
        return below.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
    }

    /** Parada en (x, y, z) mirando hacia (lx, ly, lz) desde los ojos del jugador. */
    private static Stop looking(net.minecraft.server.level.ServerLevel level, double x, double y, double z, double lx, double ly, double lz) {
        double dx = lx - x, dy = ly - (y + 1.62D), dz = lz - z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (net.minecraft.util.Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float pitch = (float) (-(net.minecraft.util.Mth.atan2(dy, h) * (180.0D / Math.PI)));
        return new Stop(level, x, y, z, net.minecraft.util.Mth.wrapDegrees(yaw), pitch);
    }

    /**
     * Lleva al jugador a su Home Zone como el teletransportador del Lobby: al destino de su cristal (Simple Teleporters
     * guarda dim, x, y, z y direction en el cristal), o a la Home Zone de siempre si no se puede leer.
     */
    private static void teleportHome(ServerPlayer player) {
        net.minecraft.server.level.ServerLevel lobby = player.server.getLevel(LOBBY);
        if (lobby == null) return;
        net.minecraft.server.level.ServerLevel level = lobby;
        double x = HOME_X, y = HOME_Y, z = HOME_Z;
        float yaw = HOME_YAW;
        try {
            net.minecraft.world.level.block.entity.BlockEntity be = lobby.getBlockEntity(HOME_TELEPORTER);
            if (be != null) {
                net.minecraft.nbt.ListTag items = be.saveWithoutMetadata().getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND);
                if (!items.isEmpty()) {
                    CompoundTag crystal = items.getCompound(0).getCompound("tag");
                    if (crystal.contains("x") && crystal.contains("dim")) {
                        net.minecraft.server.level.ServerLevel target = player.server.getLevel(net.minecraft.resources.ResourceKey.create(
                                net.minecraft.core.Registry.DIMENSION_REGISTRY, new ResourceLocation(crystal.getString("dim"))));
                        if (target != null) {
                            level = target;
                            x = crystal.getInt("x") + 0.5D;
                            y = crystal.getInt("y");
                            z = crystal.getInt("z") + 0.5D;
                            yaw = crystal.getFloat("direction");
                        }
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Se usa la Home Zone de siempre
        }
        player.stopRiding();
        player.teleportTo(level, x, y, z, yaw, 0.0F);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_POS.put(player.getUUID(), player.position());
    }

    /** El cliente ha terminado de mostrar los títulos de bienvenida. */
    public static void introSeen(ServerPlayer player) {
        data(player).putBoolean(INTRO, true);
    }

    /** El jugador ha saltado el tutorial (manteniendo la tecla): se da por terminado y no vuelve a salir. */
    public static void skip(ServerPlayer player) {
        CompoundTag tag = data(player);
        tag.putBoolean(SHOWN, true);
        tag.putInt(TALKED, ALL);
        tag.putBoolean(DONE, true);
        // Quien salta el tutorial ya conoce el Lobby: tampoco le salen los avisos
        tag.putInt(HINTS_TAG, ALL_HINTS);
        BteMobsMod.sendToClient(new fr.shoqapik.btemobs.packets.WelcomeHintsPacket(ALL_HINTS), player);
    }

    /** Debug: vuelve a empezar la bienvenida del jugador (títulos incluidos). */
    public static void reset(ServerPlayer player) {
        CompoundTag tag = data(player);
        tag.putBoolean(SHOWN, true);
        tag.putInt(TALKED, 0);
        tag.putBoolean(DONE, false);
        tag.putBoolean(INTRO, false);
        tag.putInt(HINTS_TAG, 0);
        WAYSTONE_ARMED.remove(player.getUUID());
        BteMobsMod.sendToClient(new fr.shoqapik.btemobs.packets.WelcomeHintsPacket(0), player);
        BteMobsMod.sendToClient(new WelcomePacket(true, 0, false), player);
    }
}
