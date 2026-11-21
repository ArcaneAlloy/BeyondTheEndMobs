package fr.shoqapik.btemobs.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.shoqapik.btemobs.BteMobsMod;
import fr.shoqapik.btemobs.client.gui.QuestLogScreen;
import fr.shoqapik.btemobs.packets.WelcomeStepPacket;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.phys.Vec3;
import fr.shoqapik.btemobs.client.gui.QuestReadyToast;
import fr.shoqapik.btemobs.entity.BteNpcType;
import fr.shoqapik.btemobs.packets.WelcomePacket;
import fr.shoqapik.btemobs.quest.WelcomeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Cliente de la bienvenida (ver WelcomeHandler): títulos en el centro de la pantalla, "!" sobre los NPCs con los que
 * aún no se ha hablado y el objetivo "Habla con los habitantes del Lobby" en el panel de seguimiento.
 */
public final class WelcomeClient {

    private WelcomeClient() {}

    /** Ojo del botón de Ender Eyes GUI (el del inventario), para el aviso final. */
    /** Icono del botón "Teleport to The Forgotten Realm" (Forgotten Tome Menu), sin el fondo del botón. */
    private static final ResourceLocation FORGOTTEN_REALM_ICON =
            new ResourceLocation(BteMobsMod.MODID, "textures/gui/quest_log/forgotten_realm.png");
    private static final ResourceLocation ENDER_EYES_ICON =
            new ResourceLocation(BteMobsMod.MODID, "textures/gui/quest_log/ender_eyes.png");

    /** Títulos de la bienvenida: gui.bte_mobs.welcome.<clave>.title / .subtitle */
    private static final String[] INTRO_CARDS = {"1", "2"};
    /** Título que explica el Obelisco de Experiencia (al llegar a ese paso). */
    private static final String[] OBELISK_CARDS = {"obelisk"};
    /** Título que explica el botón "Teleport to The Forgotten Realm". */
    private static final String[] TELEPORT_CARDS = {"teleport"};
    /** Título que explica las waystones. */
    private static final String[] WAYSTONE_CARDS = {"waystone"};
    /**
     * Guías ilustradas que salen al terminar de hablar con cada NPC, antes de mandarle al siguiente.
     * Cada tarjeta lleva encima la imagen textures/gui/guide/<clave>.png (ancho y alto del PNG en CARD_IMAGES).
     */
    private static final String[] ANNA_GUIDE = {"anna_1", "anna_2", "anna_3", "anna_4", "anna_5", "anna_6", "anna_7"};
    private static final String[] ANTONIO_GUIDE = {"antonio_1", "antonio_4", "antonio_5", "antonio_6"};
    private static final String[] NOAH_GUIDE = {"noah_1", "noah_2", "noah_3", "noah_4",
            "noah_5", "noah_6", "noah_7", "noah_10", "noah_8", "noah_9"};
    private static final String[] ORIANA_GUIDE = {"oriana_1", "oriana_2", "oriana_3", "oriana_4", "oriana_5", "oriana_6"};
    /**
     * Guías cortas: las que salen durante el tutorial (lo imprescindible para empezar). Las completas se siguen viendo
     * después con el botón de guía del diálogo de cada NPC.
     */
    private static final String[] ANNA_TUTORIAL = {"anna_1", "anna_t2", "anna_t3"};
    private static final String[] ANTONIO_TUTORIAL = {"antonio_1", "antonio_t2"};
    private static final String[] NOAH_TUTORIAL = {"noah_1", "noah_t2", "obelisk"};
    private static final String[] ORIANA_TUTORIAL = {"oriana_1", "oriana_t2"};
    /** Tarjetas de las guías cortas que usan la imagen de otra tarjeta (textures/gui/guide/<imagen>.png). */
    private static final java.util.Map<String, String> CARD_IMAGE_OF = java.util.Map.of(
            "anna_t2", "anna_4",
            "anna_t3", "anna_7",
            "antonio_t2", "antonio_4",
            "noah_t2", "noah_5",
            "oriana_t2", "oriana_5",
            // Recorrido: la tarjeta de cada NPC lleva su retrato
            "tour_anna", "anna_1",
            "tour_noah", "noah_1",
            "tour_antonio", "antonio_1",
            "tour_oriana", "oriana_1");

    /** Tarjetas de cada parada del recorrido (WelcomeHandler.isTourStep). */
    private static String[] tourCards(WelcomeHandler.Step step) {
        return switch (step) {
            case BLACKSMITH -> new String[]{"tour_anna"};
            case WARLOCK -> new String[]{"tour_noah"};
            case OBELISK -> new String[]{"tour_obelisk"};
            case EXPLORER -> new String[]{"tour_antonio"};
            case DRUID -> new String[]{"tour_oriana"};
            case LOWER_FLOOR -> new String[]{"tour_lower_floor"};
            case ALTAR -> new String[]{"tour_altar"};
            case STORAGE -> new String[]{"tour_storage"};
            case FURNACE -> new String[]{"tour_furnace"};
            case DIM_STORAGE -> new String[]{"tour_dim_storage"};
            case WAYSTONE -> new String[]{"tour_waystone"};
            case HOME_ZONE -> new String[]{"tour_teleporter"};
            case HOME_RETURN -> new String[]{"tour_home_zone"};
            case ELEVATOR -> new String[]{"tour_elevator"};
            // Después, al pasarla, sale la del portal (ver onTourCardsDone)
            case OVERWORLD_PORTAL -> new String[]{"tour_portal_room"};
            default -> new String[0];
        };
    }

    /** Tarjeta del final del tutorial (al llegar al Overworld por su portal). */
    private static final String[] FINAL_CARDS = {"all_set"};
    /** Ticks antes de la tarjeta de cada parada (tras el teletransporte, para que se carguen los chunks). */
    private static final int TOUR_DELAY = 20;
    /** Parada cuyas tarjetas se están mostrando: al pasarlas, el paso cuenta (o empieza su acción). */
    private static WelcomeHandler.Step tourCardsStep = null;
    /** Parada a la que volver si el jugador abre la guía completa de un NPC en mitad de su tarjeta. */
    private static WelcomeHandler.Step resumeTour = null;
    /** Teletransportador: ticks que se le dejan para usarlo él antes de llevarle a la Home Zone (-1 = no cuenta). */
    private static int homeWait = -1;
    private static final int HOME_WAIT_TICKS = 200;

    /** Imagen de una tarjeta (la suya o la de otra tarjeta). */
    private static String cardImage(String card) {
        return CARD_IMAGE_OF.getOrDefault(card, card);
    }
    private static final java.util.Map<String, int[]> CARD_IMAGES = java.util.Map.ofEntries(
            java.util.Map.entry("anna_1", new int[]{224, 224}),
            java.util.Map.entry("anna_2", new int[]{640, 128}),
            java.util.Map.entry("anna_3", new int[]{640, 157}),
            java.util.Map.entry("anna_4", new int[]{480, 454}),
            java.util.Map.entry("anna_5", new int[]{560, 408}),
            java.util.Map.entry("anna_6", new int[]{640, 328}),
            java.util.Map.entry("anna_7", new int[]{480, 453}),
            java.util.Map.entry("antonio_1", new int[]{224, 224}),
            java.util.Map.entry("antonio_4", new int[]{640, 339}),
            java.util.Map.entry("antonio_5", new int[]{640, 320}),
            java.util.Map.entry("antonio_6", new int[]{453, 493}),
            java.util.Map.entry("noah_1", new int[]{224, 224}),
            java.util.Map.entry("noah_2", new int[]{560, 290}),
            java.util.Map.entry("noah_3", new int[]{640, 152}),
            java.util.Map.entry("noah_4", new int[]{640, 320}),
            java.util.Map.entry("noah_5", new int[]{640, 368}),
            java.util.Map.entry("noah_6", new int[]{597, 372}),
            java.util.Map.entry("noah_7", new int[]{640, 209}),
            java.util.Map.entry("noah_8", new int[]{640, 321}),
            java.util.Map.entry("noah_9", new int[]{640, 313}),
            java.util.Map.entry("noah_10", new int[]{640, 229}),
            java.util.Map.entry("oriana_1", new int[]{224, 224}),
            java.util.Map.entry("oriana_2", new int[]{640, 309}),
            java.util.Map.entry("oriana_3", new int[]{640, 322}),
            java.util.Map.entry("oriana_4", new int[]{480, 546}),
            java.util.Map.entry("oriana_5", new int[]{640, 297}),
            java.util.Map.entry("oriana_6", new int[]{640, 323}));
    /** Al acabar la guía del NPC se anuncia el paso siguiente (aviso y "!"). */
    private static boolean announceAfterCards = false;
    /** Al acabar los títulos del último paso sale el aviso de tutorial terminado. */
    private static boolean doneAfterCards = false;
    /** Se están mostrando los títulos de bienvenida: al acabar se avisa al servidor para que no vuelvan a salir. */
    private static boolean introSequence = false;
    /** Al recordar el paso actual (volver a entrar al mundo) solo sale el aviso, sin títulos. */
    private static boolean suppressCards = false;
    /** Títulos que se están mostrando, ticks de espera antes del primero y si ocultan el objetivo ("!") mientras salen. */
    private static String[] cards = INTRO_CARDS;
    private static int cardsDelay = 50;
    private static boolean cardsHideTarget = true;
    /** Ticks antes del primer título (tras cargar el mundo), y duración de cada uno. */
    private static final int START_DELAY = 50;
    private static final int FADE_IN = 12, FADE_OUT = 10, GAP = 6;
    /** Ticks mínimos que se ve un título antes de poder pasarlo (evita saltarlo sin querer). */
    private static final int MIN_STAY = 20;
    /** Título que se está mostrando, fase (0 espera inicial, 1 aparece, 2 espera la tecla, 3 desaparece) y ticks en ella. */
    private static int cardIndex = 0, cardPhase = 0, phaseTick = 0;

    /**
     * Los títulos se pasan con el clic de atacar (clic izquierdo por defecto; Enter abre el chat en el modpack).
     * Mientras se ve un título ese clic no ataca ni rompe bloques. Clics pendientes de procesar en el tick.
     */
    private static boolean continueClicked = false;

    /** Tecla para saltar el tutorial manteniéndola (Retroceso por defecto). */
    public static final net.minecraft.client.KeyMapping SKIP_KEY = new net.minecraft.client.KeyMapping(
            "key.bte_mobs.welcome_skip", net.minecraftforge.client.settings.KeyConflictContext.IN_GAME,
            com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE, "key.categories.bte_mobs");
    /** Ticks que hay que mantener la tecla para saltar el tutorial, y los que lleva. */
    private static final int SKIP_HOLD_TICKS = 60;
    private static int skipHeld = 0;

    /** Objetivo activo (hasta hablar con los 4). */
    private static boolean active = false;
    /** Pasos ya hechos (bits de WelcomeHandler.Step). */
    private static int talked = 0;
    /** Ticks de la secuencia de títulos (-1 = no hay títulos pendientes). */
    private static int introTick = -1;

    /**
     * Paso completado a la espera de mostrarse: el aviso "Siguiente" (o el final) sale
     * cuando el jugador termina de hablar con el NPC (al cerrar su diálogo), no al hacer clic.
     */
    private static boolean revealPending = false;
    private static int pendingTalked = 0;
    private static boolean pendingDone = false;
    /** Se ha abierto alguna pantalla (el diálogo del NPC) desde que se completó el paso. */
    private static boolean sawScreen = false;
    private static int revealWait = 0;
    /** Si el NPC no abre ningún diálogo en este tiempo, el paso se muestra igualmente. */
    private static final int REVEAL_TIMEOUT = 40;

    public static void handle(WelcomePacket msg) {
        boolean advanced = active && !msg.intro && (msg.talked & ~talked) != 0;
        if (advanced && isTourBits(msg.talked & ~talked)) {
            // Recorrido: la parada siguiente sale ya (con su teletransporte), sin esperar a que se cierren pantallas
            talked = msg.talked;
            revealPending = false;
            tourCardsStep = null;
            homeWait = -1;
            if (msg.done) {
                // Última parada (Portal Room): sus tarjetas y, al pasarlas, el aviso final
                active = false;
                stepHint = null;
                cardPrefix = null;
                startCards(FINAL_CARDS, 10, false);
                doneAfterCards = true;
            } else {
                announceNext(Minecraft.getInstance());
            }
            return;
        }
        // Pasos dentro del menú de Ojos de Ender: se siguen sin cerrarlo (la guía sale encima del propio menú)
        if (advanced && !msg.done && isInGuiStep(WelcomeHandler.current(msg.talked))) {
            talked = msg.talked;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 0.7F));
            return;
        }
        if (advanced || (active && msg.done)) {
            // Se guarda y se muestra al cerrar el diálogo con el NPC (ver tickReveal)
            revealPending = true;
            pendingTalked = msg.talked;
            pendingDone = msg.done;
            // Paso de NPC: lo completa el cliente al terminar (o saltar) su guía, ya sin el diálogo abierto, así que
            // el siguiente paso se anuncia en cuanto no haya ninguna pantalla
            sawScreen = isGuideStep(msg.talked & ~talked);
            revealWait = 0;
            return;
        }
        talked = msg.talked;
        if (msg.done) {
            showDone();
            return;
        }
        active = true;
        revealPending = false;
        if (msg.intro) {
            startCards(INTRO_CARDS, START_DELAY, true);
            introSequence = true;
        } else {
            announceNext(Minecraft.getInstance(), false);
        }
    }

    /** ¿Alguno de estos pasos es una parada del recorrido? */
    private static boolean isTourBits(int bits) {
        for (WelcomeHandler.Step step : WelcomeHandler.Step.values()) {
            if ((bits & step.bit()) != 0 && WelcomeHandler.isTourStep(step)) return true;
        }
        return false;
    }

    /**
     * Parada del recorrido: el servidor lleva al jugador a su sitio (teleport = false si ya está allí) y sale su tarjeta.
     * Las tarjetas salen siempre, también al volver a entrar al mundo: los pasos de solo tarjeta cuentan al pasarlas.
     */
    private static void startTourStop(Minecraft mc, WelcomeHandler.Step step, boolean teleport) {
        tourStage = 0;
        if (teleport) BteMobsMod.sendToServer(new fr.shoqapik.btemobs.packets.WelcomeTourPacket(step, 0));
        Component sneak = mc.options.keyShift.getTranslatedKeyMessage();
        Component use = mc.options.keyUse.getTranslatedKeyMessage();
        // Pasos con algo que hacer después de la tarjeta: su aviso arriba (sale al pasar la tarjeta)
        if (step == WelcomeHandler.Step.WAYSTONE) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("waystones", "waystone"));
            addStepToast(step, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.waystone"),
                    item != null && item != Items.AIR ? new ItemStack(item) : new ItemStack(Items.LODESTONE)));
            CARD_ARGS.put("tour_waystone", new Object[]{use, sneak, use});
        } else if (step == WelcomeHandler.Step.HOME_ZONE) {
            addStepToast(step, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.teleporter"),
                    Component.translatable("toast.bte_mobs.welcome_next.teleporter.desc", sneak),
                    teleporterIcon()));
            CARD_ARGS.put("tour_teleporter", new Object[]{sneak});
        } else if (step == WelcomeHandler.Step.ELEVATOR) {
            addStepToast(step, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.elevator_down", sneak),
                    Component.translatable("toast.bte_mobs.welcome_next.portal_room"),
                    new ItemStack(Items.ENDER_PEARL)));
            CARD_ARGS.put("tour_elevator", new Object[]{sneak, mc.options.keyJump.getTranslatedKeyMessage()});
        } else if (step == WelcomeHandler.Step.OVERWORLD_PORTAL) {
            addStepToast(step, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.overworld_portal"),
                    new ItemStack(Items.GRASS_BLOCK)));
        } else if (step == WelcomeHandler.Step.HOME_RETURN) {
            // Tiene que volver él con el botón de Teletransporte del inventario (así aprende a usarlo)
            Component key = mc.options.keyInventory.getTranslatedKeyMessage();
            addStepToast(step, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.ender_eyes", key),
                    Component.translatable("toast.bte_mobs.welcome_next.teleport"),
                    FORGOTTEN_REALM_ICON));
            CARD_ARGS.put("tour_home_zone", new Object[]{key});
        }
        tourCardsStep = step;
        homeWait = -1;
        cardPrefix = null;
        boolean suppressed = suppressCards;
        suppressCards = false;
        startCards(tourCards(step), TOUR_DELAY, false);
        suppressCards = suppressed;
        if (teleport && step != WelcomeHandler.Step.HOME_RETURN) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.6F));
        }
    }

    /** Parte de la parada actual (el Overworld Portal tiene dos: la entrada de la Portal Room y el portal). */
    private static int tourStage = 0;

    /** Ha pasado la tarjeta de una parada: los de solo tarjeta cuentan; los demás empiezan su acción. */
    private static void onTourCardsDone(WelcomeHandler.Step step) {
        if (!active || revealPending || WelcomeHandler.current(talked) != step) return;
        if (step == WelcomeHandler.Step.OVERWORLD_PORTAL && tourStage == 0) {
            // Después de la Portal Room, al Overworld Portal
            tourStage = 1;
            BteMobsMod.sendToServer(new fr.shoqapik.btemobs.packets.WelcomeTourPacket(step, 1));
            tourCardsStep = step;
            boolean suppressed = suppressCards;
            suppressCards = false;
            startCards(new String[]{"tour_overworld_portal"}, TOUR_DELAY, false);
            suppressCards = suppressed;
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.6F));
            return;
        }
        if (WelcomeHandler.isTourCardStep(step) || step == WelcomeHandler.Step.WAYSTONE) {
            // La waystone: desde ahora cuenta en cuanto la active
            BteMobsMod.sendToServer(new WelcomeStepPacket(step));
        } else if (step == WelcomeHandler.Step.HOME_ZONE) {
            // Unos segundos para que use él el teletransportador; si no, se le lleva
            homeWait = HOME_WAIT_TICKS;
        }
    }

    /** Teletransportador: si no lo ha usado a tiempo, se avisa al servidor para que le lleve a su Home Zone. */
    private static void tickHomeWait(Minecraft mc) {
        if (homeWait < 0) return;
        if (!active || revealPending || WelcomeHandler.current(talked) != WelcomeHandler.Step.HOME_ZONE) {
            homeWait = -1;
            return;
        }
        if (mc.player == null || mc.screen != null || mc.isPaused()) return;
        if (--homeWait <= 0) {
            homeWait = -1;
            BteMobsMod.sendToServer(new WelcomeStepPacket(WelcomeHandler.Step.HOME_ZONE));
        }
    }

    /** Argumentos de los subtítulos por título (p. ej. las teclas del ascensor). */
    private static final java.util.Map<String, Object[]> CARD_ARGS = new java.util.HashMap<>();
    /** Títulos del paso recién completado: salen delante de los del paso siguiente. */
    private static String[] cardPrefix = null;

    private static void startCards(String[] keys, int delay, boolean hideTarget) {
        if (suppressCards) return;
        if (cardPrefix != null) {
            String[] all = new String[cardPrefix.length + keys.length];
            System.arraycopy(cardPrefix, 0, all, 0, cardPrefix.length);
            System.arraycopy(keys, 0, all, cardPrefix.length, keys.length);
            keys = all;
            delay = Math.min(delay, 10);
            cardPrefix = null;
        }
        if (keys.length == 0) return;
        cards = keys;
        cardsDelay = delay;
        cardsHideTarget = hideTarget;
        introTick = 0;
        cardIndex = 0;
        cardPhase = 0;
        phaseTick = 0;
    }

    // ------------------------------------------------------------------ Avisos del Lobby (la primera vez en cada sitio)

    /** Avisos ya vistos (bits de WelcomeHandler.Step, ver WelcomeHandler.HINTS); -1 = aún no lo ha mandado el servidor. */
    private static int hintsSeen = -1;
    /** Aviso pendiente de mostrar al cerrar la pantalla (la mochila se explica al cerrarla). */
    private static WelcomeHandler.Step hintQueued = null;

    public static void setHintsSeen(int seen) {
        hintsSeen = seen;
        hintQueued = null;
    }

    private static boolean hintPending(WelcomeHandler.Step step) {
        return hintsSeen >= 0 && (hintsSeen & step.bit()) == 0;
    }

    /** Muestra el aviso (títulos en el centro) y avisa al servidor para que no vuelva a salir. */
    private static void showHint(Minecraft mc, WelcomeHandler.Step step) {
        hintsSeen |= step.bit();
        BteMobsMod.sendToServer(new WelcomeStepPacket(step));
        String[] keys;
        switch (step) {
            case HOME_ZONE -> keys = new String[]{"home_zone_info", "home_return"};
            case BACKPACK_EQUIP -> {
                CARD_ARGS.put("backpack_equip", new Object[]{mc.options.keyUse.getTranslatedKeyMessage()});
                CARD_ARGS.put("backpack_open", new Object[]{backpackKey()});
                keys = new String[]{"backpack_equip", "backpack_open"};
            }
            case BACKPACK_SKINS -> keys = new String[]{"backpack_skins_info"};
            case ALTAR -> keys = new String[]{"altar", "altar_apples"};
            case ELEVATOR -> {
                CARD_ARGS.put("elevator", new Object[]{mc.options.keyShift.getTranslatedKeyMessage(),
                        mc.options.keyJump.getTranslatedKeyMessage()});
                keys = new String[]{"elevator"};
            }
            case PORTAL_ROOM -> keys = new String[]{"portal_room", "bte_portal"};
            default -> keys = new String[0];
        }
        cardPrefix = null;
        startCards(keys, 10, false);
    }

    /**
     * Cada medio segundo mira si el jugador ha llegado a un sitio con aviso pendiente. Nunca encima de otros títulos, de
     * una guía o mientras se espera a anunciar un paso del tutorial.
     */
    private static void tickHints(Minecraft mc) {
        if (hintsSeen < 0 || (hintsSeen & WelcomeHandler.ALL_HINTS) == WelcomeHandler.ALL_HINTS) return;
        if (mc.player == null || mc.level == null || mc.screen != null || mc.player.tickCount % 10 != 0) return;
        if (introTick >= 0 || guideNpc != null || revealPending) return;
        // Durante el tutorial no: el recorrido ya explica cada sitio (al terminarlo, el servidor los da por vistos)
        if (active) return;
        if (hintQueued != null) {
            WelcomeHandler.Step step = hintQueued;
            hintQueued = null;
            if (hintPending(step)) showHint(mc, step);
            return;
        }
        boolean inLobby = mc.level.dimension().location().equals(LOBBY_ID);
        Vec3 pos = mc.player.position();
        if (inLobby && hintPending(WelcomeHandler.Step.HOME_ZONE) && pos.x > WelcomeHandler.HOME_ZONE_MIN_X) {
            showHint(mc, WelcomeHandler.Step.HOME_ZONE);
            return;
        }
        if (inLobby && (hintPending(WelcomeHandler.Step.ELEVATOR) || hintPending(WelcomeHandler.Step.PORTAL_ROOM))) {
            BlockPos below = new BlockPos(pos.x, pos.y - 0.2D, pos.z);
            if (WelcomeHandler.isElevator(blockId(mc.level, below))) {
                if (pos.y >= 100 && hintPending(WelcomeHandler.Step.ELEVATOR)) {
                    showHint(mc, WelcomeHandler.Step.ELEVATOR);
                    return;
                }
                if (pos.y >= 67 && pos.y < 100 && hintPending(WelcomeHandler.Step.PORTAL_ROOM)) {
                    showHint(mc, WelcomeHandler.Step.PORTAL_ROOM);
                    return;
                }
            }
        }
        if (hintPending(WelcomeHandler.Step.ALTAR)) {
            BlockPos altar = findNearestBlockEntity(mc.level, mc.level.getGameTime(), ALTAR_KEY, WelcomeHandler::isAltar);
            if (altar != null && pos.distanceToSqr(altar.getX() + 0.5D, altar.getY(), altar.getZ() + 0.5D) <= ALTAR_ROOM_RADIUS_SQR) {
                showHint(mc, WelcomeHandler.Step.ALTAR);
                return;
            }
        }
        if (hintPending(WelcomeHandler.Step.BACKPACK_EQUIP) && hasBackpackInInventory(mc)) {
            showHint(mc, WelcomeHandler.Step.BACKPACK_EQUIP);
        }
    }

    /** ¿Lleva una mochila de Backpacked en el inventario (sin ponérsela)? */
    private static boolean hasBackpackInInventory(Minecraft mc) {
        Item backpack = ForgeRegistries.ITEMS.getValue(new ResourceLocation("backpacked", "backpack"));
        if (backpack == null || backpack == Items.AIR) return false;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            if (mc.player.getInventory().getItem(i).is(backpack)) return true;
        }
        return false;
    }

    private static void tickReveal(Minecraft mc) {
        if (!revealPending || mc.player == null) return;
        if (mc.screen != null) {
            sawScreen = true;
            return;
        }
        if (!sawScreen && ++revealWait < REVEAL_TIMEOUT) return;
        revealPending = false;
        int justDone = pendingTalked & ~talked;
        talked = pendingTalked;
        // Títulos que explican el sitio al que acaba de llegar (salen antes que los del paso siguiente)
        cardPrefix = completionCards(justDone);
        if (pendingDone) {
            if (cardPrefix != null) {
                // Último paso: primero sus títulos (el portal Beyond The End y "Todo listo") y al pasarlos, el aviso final
                active = false;
                startCards(new String[0], 0, false);
                doneAfterCards = true;
                return;
            }
            showDone();
            return;
        }
        // La guía del NPC ya se ha visto (o saltado) desde el botón de su diálogo: se manda al siguiente
        announceNext(mc);
    }

    // ------------------------------------------------------------------ Posición de los NPCs lejanos

    // ------------------------------------------------------------------ Guías de los NPCs (botón de su diálogo)

    /** NPC cuya guía se está mostrando (null si no hay), y si es la del paso del tutorial que toca. */
    private static BteNpcType guideNpc = null;
    private static boolean guideForTutorial = false;

    /** Tarjetas de la guía ilustrada de un NPC, o null si no tiene. */
    public static String[] guideFor(BteNpcType npc) {
        if (npc == null) return null;
        return switch (npc) {
            case BLACKSMITH -> ANNA_GUIDE;
            case EXPLORER -> ANTONIO_GUIDE;
            case WARLOCK -> NOAH_GUIDE;
            case DRUID -> ORIANA_GUIDE;
            default -> null;
        };
    }

    /** Guía corta del NPC (la del tutorial). */
    private static String[] tutorialGuideFor(BteNpcType npc) {
        return switch (npc) {
            case BLACKSMITH -> ANNA_TUTORIAL;
            case EXPLORER -> ANTONIO_TUTORIAL;
            case WARLOCK -> NOAH_TUTORIAL;
            case DRUID -> ORIANA_TUTORIAL;
            default -> guideFor(npc);
        };
    }

    public static boolean hasGuide(BteNpcType npc) {
        return guideFor(npc) != null;
    }

    /** ¿Alguno de estos pasos es hablar con un NPC que tiene guía? */
    private static boolean isGuideStep(int bits) {
        for (WelcomeHandler.Step step : WelcomeHandler.Step.values()) {
            if ((bits & step.bit()) != 0 && step.npc != null && hasGuide(step.npc)) return true;
        }
        return false;
    }

    /**
     * El paso del tutorial que toca es ver la guía de este NPC. Ya no lo es nunca: en el recorrido cada NPC se presenta
     * con una tarjeta y su guía completa se ve, como siempre, con el botón de su diálogo (sin marcarlo ni pedir
     * confirmación para salir).
     */
    public static boolean guidePending(BteNpcType npc) {
        return false;
    }

    /** Nombre completo del NPC para los textos de su guía (p. ej. "Anna Warhammer"). */
    public static Component guideName(BteNpcType npc) {
        return Component.translatable("gui.bte_mobs.tutorial.npc." + npc.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Muestra la guía del NPC (botón de su diálogo). Se puede volver a ver en cualquier momento. */
    public static void openGuide(BteNpcType npc) {
        String[] guide = guideFor(npc);
        if (guide == null) return;
        guideForTutorial = guidePending(npc);
        // Durante el tutorial, la versión corta; la completa se ve después desde el mismo botón
        if (guideForTutorial) guide = tutorialGuideFor(npc);
        // Si estaba la tarjeta de una parada del recorrido, vuelve a salir al acabar la guía
        if (tourCardsStep != null) {
            resumeTour = tourCardsStep;
            tourCardsStep = null;
        }
        guideNpc = npc;
        cardPrefix = null;
        announceAfterCards = false;
        startCards(guide, 10, true);
    }

    /** Fin de la guía: si era la del paso del tutorial, el paso cuenta y sale el siguiente (hablar con otro NPC...). */
    private static void finishGuide() {
        BteNpcType npc = guideNpc;
        boolean tutorial = guideForTutorial;
        guideNpc = null;
        guideForTutorial = false;
        if (npc != null && tutorial) completeGuideStep(npc);
        resumeTourCards();
    }

    /** Corta la guía que se esté mostrando. */
    private static void stopGuide() {
        if (guideNpc == null) return;
        guideNpc = null;
        guideForTutorial = false;
        introTick = -1;
        cardPhase = 0;
        resumeTourCards();
    }

    /** Vuelve a mostrar la tarjeta de la parada del recorrido que había antes de abrir la guía (sin teletransporte). */
    private static void resumeTourCards() {
        WelcomeHandler.Step step = resumeTour;
        resumeTour = null;
        if (step != null && active && !revealPending && WelcomeHandler.current(talked) == step) {
            startTourStop(Minecraft.getInstance(), step, false);
        }
    }

    /** Avisa al servidor de que el paso de este NPC está hecho (guía vista o saltada). */
    private static void completeGuideStep(BteNpcType npc) {
        if (!guidePending(npc)) return;
        BteMobsMod.sendToServer(new WelcomeStepPacket(WelcomeHandler.current(talked)));
    }

    /** ¿Se está mostrando la guía del paso del tutorial? (salir de ella pide confirmación) */
    static boolean tutorialGuideRunning() {
        return introRunning() && guideNpc != null && guideForTutorial && guidePending(guideNpc);
    }

    /**
     * Ventana "¿Seguro que quieres saltarte el tutorial de ...?". Sí: el paso cuenta como hecho y sale el siguiente.
     * No: vuelve a donde estaba (el diálogo del NPC, o la guía si se estaba viendo).
     */
    public static Screen skipGuideScreen(BteNpcType npc, Screen back) {
        Minecraft mc = Minecraft.getInstance();
        return new net.minecraft.client.gui.screens.ConfirmScreen(skip -> {
            if (skip) {
                stopGuide();
                completeGuideStep(npc);
                mc.setScreen(null);
            } else {
                mc.setScreen(back);
            }
        }, Component.translatable("gui.bte_mobs.tutorial.skip.title", guideName(npc)),
                Component.translatable("gui.bte_mobs.tutorial.skip.message"),
                Component.translatable("gui.bte_mobs.tutorial.skip.yes"),
                Component.translatable("gui.bte_mobs.tutorial.skip.no"));
    }

    /** Aviso del paso siguiente (toast y sus títulos); el "!" sale solo con el objetivo actual. */
    private static void announceNext(Minecraft mc) {
        announceNext(mc, true);
    }

    /**
     * Aviso del paso siguiente. Se queda fijo arriba a la derecha hasta que el jugador completa ese paso.
     * Sin títulos (withCards = false) se usa al volver a entrar al mundo, para recordar a dónde ir.
     */
    private static void announceNext(Minecraft mc, boolean withCards) {
        suppressCards = !withCards;
        try {
            announceNextStep(mc);
        } finally {
            suppressCards = false;
        }
    }

    /** El aviso se queda mientras ese paso siga siendo el actual (y el tutorial esté activo). */
    private static void addStepToast(WelcomeHandler.Step step, QuestReadyToast toast) {
        // No va a la esquina de los avisos (taparía el minimapa): se dibuja arriba en el centro (drawStepHint)
        stepHint = toast;
        stepHintStep = step;
        // Entra (con su sonido) cuando ya no quedan títulos por mostrar: primero el texto del centro, luego el aviso
        stepHintSince = -1L;
    }

    /** Aviso del paso actual, fijo arriba en el centro de la pantalla hasta que se completa el paso. */
    private static QuestReadyToast stepHint = null;
    private static WelcomeHandler.Step stepHintStep = null;
    private static long stepHintSince = 0L;

    private static void drawStepHint(PoseStack poseStack, int screenWidth) {
        if (stepHint == null) return;
        if (!active || revealPending || WelcomeHandler.current(talked) != stepHintStep) {
            stepHint = null;
            return;
        }
        // Mientras haya títulos (en pantalla o a punto de salir) no se ve; al acabar entra deslizándose
        if (introTick >= 0) {
            stepHintSince = -1L;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (stepHintSince < 0) {
            stepHintSince = net.minecraft.Util.getMillis();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_IN, 1.0F, 1.0F));
        }
        long time = net.minecraft.Util.getMillis() - stepHintSince;
        float slide = Mth.clamp(time / 300.0F, 0.0F, 1.0F);
        int w = stepHint.width(), h = stepHint.height();
        float x = (screenWidth - w) / 2.0F, y = -h + (h + 4) * slide;
        // Como hace ToastComponent: solo se mueve la matriz de vista del modelo, que afecta a todo (fondo, texto e
        // iconos de objeto). Si además se moviera poseStack, el fondo y el texto se desplazarían el doble.
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.translate(x, y, 0);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        stepHint.render(poseStack, mc.getToasts(), time);
        modelView.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    private static void announceNextStep(Minecraft mc) {
        WelcomeHandler.Step next = WelcomeHandler.current(talked);
        if (next == null) return;
        if (WelcomeHandler.isTourStep(next)) {
            // Recorrido: se le lleva al sitio y sale su tarjeta
            startTourStop(mc, next, true);
            return;
        }
        if (next.npc != null) {
            addStepToast(next, QuestReadyToast.withFace(
                    Component.translatable(talked == 0 ? "toast.bte_mobs.welcome_first" : "toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.desc", npcName(next.npc)),
                    next.npc));
        } else if (next == WelcomeHandler.Step.OBELISK) {
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.obelisk"),
                    obeliskIcon()));
            // Explicación breve en el centro de la pantalla
            startCards(OBELISK_CARDS, 10, false);
        } else if (next == WelcomeHandler.Step.ENDER_EYES) {
            Component key = mc.options.keyInventory.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.ender_eyes", key),
                    Component.translatable("toast.bte_mobs.welcome_next.ender_eyes.desc"),
                    ENDER_EYES_ICON));
        } else if (next == WelcomeHandler.Step.TELEPORT) {
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.teleport"),
                    FORGOTTEN_REALM_ICON));
            // Explicación breve en el centro de la pantalla
            startCards(TELEPORT_CARDS, 10, false);
        } else if (next == WelcomeHandler.Step.WAYSTONE) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("waystones", "waystone"));
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.waystone"),
                    item != null && item != Items.AIR ? new ItemStack(item) : new ItemStack(Items.LODESTONE)));
            // Cambiar el nombre ya no es un paso aparte: se explica justo después
            CARD_ARGS.put("waystone_rename", new Object[]{mc.options.keyShift.getTranslatedKeyMessage(),
                    mc.options.keyUse.getTranslatedKeyMessage()});
            startCards(new String[]{WAYSTONE_CARDS[0], "waystone_rename"}, 30, false);
        } else if (next == WelcomeHandler.Step.WAYSTONE_RENAME) {
            Component sneak = mc.options.keyShift.getTranslatedKeyMessage();
            Component use = mc.options.keyUse.getTranslatedKeyMessage();
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("waystones", "waystone"));
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.waystone_rename"),
                    Component.translatable("toast.bte_mobs.welcome_next.waystone_rename.desc", sneak, use),
                    item != null && item != Items.AIR ? new ItemStack(item) : new ItemStack(Items.NAME_TAG)));
            CARD_ARGS.put("waystone_rename", new Object[]{sneak, use});
            startCards(new String[]{"waystone_rename"}, 10, false);
        } else if (next == WelcomeHandler.Step.MATRIX) {
            Component key = mc.options.keyInventory.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.ender_eyes", key),
                    Component.translatable("toast.bte_mobs.welcome_next.matrix"),
                    ENDER_EYES_ICON));
        } else if (next == WelcomeHandler.Step.BACKPACK_EQUIP) {
            // Basta con la mochila en la mano y clic derecho: se equipa sola en la casilla Back
            Component use = mc.options.keyUse.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.backpack_equip"),
                    backpackIcon()));
            CARD_ARGS.put("backpack_equip", new Object[]{use});
            startCards(new String[]{"backpack_equip"}, 10, false);
        } else if (next == WelcomeHandler.Step.BACKPACK_OPEN) {
            Component key = mc.options.keyInventory.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.ender_eyes", key),
                    Component.translatable("toast.bte_mobs.welcome_next.backpack_open"),
                    backpackIcon()));
            CARD_ARGS.put("backpack_open", new Object[]{backpackKey()});
            startCards(new String[]{"backpack_open"}, 10, false);
        } else if (next == WelcomeHandler.Step.HOME_ZONE) {
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.home_zone"),
                    teleporterIcon()));
            startCards(new String[]{"home_zone"}, 30, false);
        } else if (next == WelcomeHandler.Step.HOME_RETURN) {
            // Ya está en su Home Zone: se le explica qué es y cómo volver
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.home_return"),
                    FORGOTTEN_REALM_ICON));
            startCards(new String[]{"home_zone_info", "home_return"}, 10, false);
        } else if (next == WelcomeHandler.Step.STORAGE_ROOM) {
            // Primero tiene que ir a la sala
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.storage_room"),
                    new ItemStack(Items.CHEST)));
        } else if (next == WelcomeHandler.Step.STORAGE) {
            Item terminal = ForgeRegistries.ITEMS.getValue(WelcomeHandler.CRAFTING_TERMINAL_ID);
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.storage"),
                    terminal != null && terminal != Items.AIR ? new ItemStack(terminal) : new ItemStack(Items.CHEST)));
        } else if (next == WelcomeHandler.Step.FURNACE) {
            Item furnace = ForgeRegistries.ITEMS.getValue(new ResourceLocation("jumbofurnace", "jumbo_furnace"));
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.furnace"),
                    furnace != null && furnace != Items.AIR ? new ItemStack(furnace) : new ItemStack(Items.FURNACE)));
            startCards(new String[]{"furnace"}, 10, false);
        } else if (next == WelcomeHandler.Step.DIM_STORAGE) {
            Item actuator = ForgeRegistries.ITEMS.getValue(WelcomeHandler.DIM_STORAGE_ID);
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.dim_storage"),
                    actuator != null && actuator != Items.AIR ? new ItemStack(actuator) : new ItemStack(Items.ENDER_CHEST)));
            startCards(new String[]{"dim_storage"}, 10, false);
        } else if (next == WelcomeHandler.Step.DIM_STORAGE_BUTTON) {
            Component key = mc.options.keyInventory.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.ender_eyes", key),
                    Component.translatable("toast.bte_mobs.welcome_next.dim_storage_button"),
                    new ItemStack(Items.ENDER_CHEST)));
            startCards(new String[]{"dim_storage_button"}, 10, false);
        } else if (next == WelcomeHandler.Step.ALTAR) {
            Item altar = ForgeRegistries.ITEMS.getValue(new ResourceLocation("summoningrituals", "altar"));
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.altar"),
                    altar != null && altar != Items.AIR ? new ItemStack(altar) : new ItemStack(Items.ENCHANTING_TABLE)));
        } else if (next == WelcomeHandler.Step.ELEVATOR) {
            // Cómo se usa el ascensor, con las teclas que tenga asignadas
            Component down = mc.options.keyShift.getTranslatedKeyMessage();
            Component up = mc.options.keyJump.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.elevator"),
                    new ItemStack(Items.ENDER_PEARL)));
            CARD_ARGS.put("elevator", new Object[]{down, up});
            startCards(new String[]{"elevator"}, 10, false);
        } else if (next == WelcomeHandler.Step.PORTAL_ROOM) {
            Component down = mc.options.keyShift.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.elevator_down", down),
                    Component.translatable("toast.bte_mobs.welcome_next.portal_room"),
                    new ItemStack(Items.ENDER_PEARL)));
        } else if (next == WelcomeHandler.Step.BACK_TO_PORTAL_ROOM) {
            // Desde el portal Beyond The End: volver a subir a la Portal Room
            Component up = mc.options.keyJump.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.portal_noah", up),
                    Component.translatable("toast.bte_mobs.welcome_next.back_portal_room"),
                    new ItemStack(Items.ENDER_PEARL)));
        } else if (next == WelcomeHandler.Step.PORTAL_NOAH) {
            // Última: hablar con el Noah de la Portal Room
            addStepToast(next, QuestReadyToast.withFace(
                    Component.translatable("toast.bte_mobs.welcome_next"),
                    Component.translatable("toast.bte_mobs.welcome_next.portal_noah.desc"),
                    BteNpcType.NPC5));
        } else if (next == WelcomeHandler.Step.BTE_PORTAL) {
            Component down = mc.options.keyShift.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.elevator_down", down),
                    Component.translatable("toast.bte_mobs.welcome_next.bte_portal"),
                    new ItemStack(Items.END_PORTAL_FRAME)));
        } else if (next == WelcomeHandler.Step.QUEST_LOG) {
            // Hay que volver a abrir el inventario
            Component key = mc.options.keyInventory.getTranslatedKeyMessage();
            addStepToast(next, new QuestReadyToast(
                    Component.translatable("toast.bte_mobs.welcome_next.ender_eyes", key),
                    Component.translatable("toast.bte_mobs.welcome_next.quest_log"),
                    QuestLogButton.ICON));
        }
        // Si el paso siguiente no tenía títulos propios, salen solo los del paso completado
        startCards(new String[0], 0, false);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 0.7F));
    }

    /** Títulos al completar un paso (explican el sitio al que se acaba de llegar), o null. */
    private static String[] completionCards(int justDone) {
        if ((justDone & WelcomeHandler.Step.STORAGE_ROOM.bit()) != 0) return new String[]{"storage"};
        if ((justDone & WelcomeHandler.Step.BACKPACK_SKINS.bit()) != 0) return new String[]{"backpack_skins_info"};
        if ((justDone & WelcomeHandler.Step.PORTAL_ROOM.bit()) != 0) return new String[]{"portal_room", "bte_portal", "all_set"};
        if ((justDone & WelcomeHandler.Step.PORTAL_NOAH.bit()) != 0) return new String[]{"bte_portal", "all_set"};
        return null;
    }

    /** Icono del teletransportador de Simple Teleporters (el que lleva a la Home Zone). */
    private static ItemStack teleporterIcon() {
        Item item = ForgeRegistries.ITEMS.getValue(WelcomeHandler.HOME_TELEPORTER_ID);
        return item != null && item != Items.AIR ? new ItemStack(item) : new ItemStack(Items.GRASS_BLOCK);
    }

    /** Icono de la mochila de Backpacked (o un cofre si no está el mod). */
    private static ItemStack backpackIcon() {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("backpacked", "backpack"));
        return item != null && item != Items.AIR ? new ItemStack(item) : new ItemStack(Items.CHEST);
    }

    /** Tecla de Backpacked para abrir la mochila ("key.backpack"), para nombrarla en el texto. */
    private static Component backpackKey() {
        for (net.minecraft.client.KeyMapping key : Minecraft.getInstance().options.keyMappings) {
            if ("key.backpack".equals(key.getName())) return key.getTranslatedKeyMessage();
        }
        return Component.literal("B");
    }

    /** Icono del Obelisco de Experiencia: el bloque del mod no se ve bien en pequeño, así que una botella de experiencia. */
    private static ItemStack obeliskIcon() {
        return new ItemStack(Items.EXPERIENCE_BOTTLE);
    }

    /** Salta el tutorial: se avisa al servidor (lo da por terminado) y se quita todo lo de la bienvenida. */
    private static void skipTutorial(Minecraft mc) {
        BteMobsMod.sendToServer(new fr.shoqapik.btemobs.packets.WelcomeSkipPacket());
        active = false;
        introTick = -1;
        revealPending = false;
        cardPrefix = null;
        announceAfterCards = false;
        doneAfterCards = false;
        introSequence = false;
        guideNpc = null;
        guideForTutorial = false;
        tourCardsStep = null;
        resumeTour = null;
        homeWait = -1;
        stepHint = null;
        mc.player.displayClientMessage(Component.empty(), true);
        mc.getToasts().addToast(new QuestReadyToast(
                Component.translatable("toast.bte_mobs.welcome_skipped"),
                Component.translatable("toast.bte_mobs.welcome_skipped.desc"),
                ENDER_EYES_ICON));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.2F, 0.6F));
    }

    private static void showDone() {
        active = false;
        // No se cortan los títulos que estén saliendo (p. ej. la explicación del Summoning Altar)
        Minecraft mc = Minecraft.getInstance();
        Component key = mc.options.keyInventory.getTranslatedKeyMessage();
        mc.getToasts().addToast(new QuestReadyToast(
                Component.translatable("toast.bte_mobs.welcome_done", key),
                Component.translatable("toast.bte_mobs.welcome_done.desc"),
                ENDER_EYES_ICON));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.2F, 0.6F));
    }

    /** Pantalla y botón del inventario de Ender Eyes GUI (por nombre: no hay dependencia del mod). */
    private static final String ENDER_EYES_SCREEN = "eu.asangarin.endereyesgui.client.screen.EnderEyesScreen";
    private static final String ENDER_EYES_BUTTON = "eu.asangarin.endereyesgui.client.screen.widget.EnderEyeInventoryButton";
    /** Pantalla del Dimensional Storage (mod occbutton) y posición de su botón respecto al inventario (StorageButtonOverlay). */
    private static final String DIM_STORAGE_SCREEN = "fr.shoqapik.occbutton.client.OccButtonStorageGui";
    private static final int DIM_STORAGE_BTN_X = -24, DIM_STORAGE_BTN_Y = 82, DIM_STORAGE_BTN_SIZE = 20;

    /** Pantallas de Backpacked, de Curios y botón de la mochila del addon btebackpackbutton (por nombre). */
    private static final String BACKPACK_SCREEN = "com.mrcrayfish.backpacked.client.gui.screen.inventory.BackpackScreen";
    private static final String BACKPACK_CUSTOMISE_SCREEN = "com.mrcrayfish.backpacked.client.gui.screen.CustomiseBackpackScreen";
    private static final String CURIOS_SCREEN = "top.theillusivec4.curios.client.gui.CuriosScreen";
    private static final String BACKPACK_BUTTON = "com.arcanealloy.btebackpackbutton.client.BackpackInventoryButton";

    /** Botón "Teleport to The Forgotten Realm" de Forgotten Tome Menu (por reflexión: no hay dependencia del mod). */
    private static java.lang.reflect.Field tomeButtonField;
    private static boolean tomeButtonLookedUp = false;

    private static Object forgottenTomeButton() {
        if (!tomeButtonLookedUp) {
            tomeButtonLookedUp = true;
            try {
                tomeButtonField = Class.forName("com.binaris.forgotten_tome_menu.ForgottenButtonHandler").getField("bookButton");
            } catch (ReflectiveOperationException | LinkageError e) {
                tomeButtonField = null;
            }
        }
        if (tomeButtonField == null) return null;
        try {
            return tomeButtonField.get(null);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ Menú de Ojos de Ender (Ender Eyes GUI, por reflexión)

    /** Botones de los menús de recetas del menú de Ojos de Ender. */
    /** Los 4 menús de recetas en el orden de la fila de abajo: clave del texto y botón que lo abre. */
    private static final String[] EE_RECIPE_MENUS = {"ee_recipes_nature", "ee_recipes_enchanting", "ee_recipes_blacksmith", "ee_recipes_potions"};
    private static final String[] EE_RECIPE_MENU_BUTTONS = {"NatureButton", "EnchantmentBookButton", "BlacksmithButton", "PotionButton"};
    /** Menús de recetas que ya ha abierto en el paso de las recetas (hay que entrar en los 4). */
    private static final java.util.Set<String> EE_RECIPES_SEEN = new java.util.HashSet<>();

    /** Siguiente menú de recetas que le falta por abrir (índice), o -1 si ya los ha visto todos. */
    private static int nextRecipeMenu() {
        for (int i = 0; i < EE_RECIPE_MENUS.length; i++) if (!EE_RECIPES_SEEN.contains(EE_RECIPE_MENUS[i])) return i;
        return -1;
    }

    private static final java.util.Set<String> EE_RECIPE_BUTTONS = java.util.Set.of(
            "NatureButton", "EnchantmentBookButton", "BlacksmithButton", "PotionButton");
    private static final String EE_MATRIX_SCREEN = "eu.asangarin.endereyesgui.client.screen.MatrixStorageScreen";
    private static final String EE_INSPECT_SCREEN = "eu.asangarin.endereyesgui.client.screen.EnderEyeInspectScreen";
    private static final String EE_SCREEN_PACKAGE = "eu.asangarin.endereyesgui.client.screen.";
    /** drawEeMenuGuide: explicar las tres zonas del menú a la vez. */
    private static final int EE_ALL_BLOCKS = -2;
    private static java.lang.reflect.Field inspectEyeField;

    /** Ojo o dimensión que muestra la pantalla de detalle de Ender Eyes GUI (o null si no es esa pantalla). */
    private static Object inspectedEyeObject(Screen screen) {
        if (screen == null || !EE_INSPECT_SCREEN.equals(screen.getClass().getName())) return null;
        try {
            if (inspectEyeField == null) {
                inspectEyeField = screen.getClass().getDeclaredField("eye");
                inspectEyeField.setAccessible(true);
            }
            return inspectEyeField.get(screen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Nombre (enum) del ojo o dimensión que muestra la pantalla de detalle, p. ej. "TWILIGHT_FOREST". */
    private static String inspectedEye(Screen screen) {
        Object eye = inspectedEyeObject(screen);
        return eye instanceof Enum<?> e ? e.name() : null;
    }

    /** Menús de recetas de Ender Eyes GUI (herrería, encantamientos, pociones, Druida y Explorador). */
    private static boolean isEeRecipesScreen(Screen screen) {
        if (screen == null) return false;
        String name = screen.getClass().getName();
        return name.startsWith(EE_SCREEN_PACKAGE) && name.endsWith("RecipesScreen");
    }

    private static Component npcName(BteNpcType npc) {
        return Component.translatable("entity.bte_mobs." + npc.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Paso que toca ahora (null si no hay objetivo o aún se ven los títulos de entrada). */
    public static WelcomeHandler.Step currentTarget() {
        if (!active || (introRunning() && cardsHideTarget)) return null;
        return WelcomeHandler.current(talked);
    }

    private static boolean isInGuiStep(WelcomeHandler.Step step) {
        return step == WelcomeHandler.Step.EE_DIMENSION || step == WelcomeHandler.Step.EE_EYE
                || step == WelcomeHandler.Step.EE_RECIPES || step == WelcomeHandler.Step.BACKPACK_SKINS;
    }

    /** ¿Hay un título en pantalla (apareciendo, esperando o desapareciendo)? */
    private static boolean cardVisible() {
        return introTick >= 0 && cardPhase != 0;
    }

    /** true mientras se muestran títulos. */
    private static boolean introRunning() {
        return introTick >= 0;
    }

    /** "!" sobre este NPC: es el que toca. */
    public static boolean pending(BteNpcType type) {
        WelcomeHandler.Step step = currentTarget();
        return type != null && step != null && step.npc == type;
    }

    /** ¿Hay algo marcado por la bienvenida? */
    public static boolean anyPending() {
        return currentTarget() != null;
    }

    /** ¿Se muestra el objetivo en el panel de seguimiento? */
    public static boolean objectiveVisible() {
        // El tutorial ya no se muestra como misión seguida a la izquierda (lo guían el aviso de arriba y el "!")
        return false;
    }

    public static int doneCount() {
        return Integer.bitCount(talked & WelcomeHandler.ALL);
    }

    public static boolean isDone(WelcomeHandler.Step step) {
        return (talked & step.bit()) != 0;
    }

    private static final ResourceLocation LOBBY_ID = new ResourceLocation("ender_journey", "the_forgotten_realm");

    /** Block entity más cercana al jugador con ese id de bloque (chunks cargados a su alrededor), cacheada. */
    private static final java.util.Map<ResourceLocation, BlockPos> NEAREST_CACHE = new java.util.HashMap<>();
    private static final java.util.Map<ResourceLocation, Long> NEAREST_TIME = new java.util.HashMap<>();

    private static BlockPos findNearestBlockEntity(ClientLevel level, long gameTime, ResourceLocation id) {
        return findNearestBlockEntity(level, gameTime, id, id::equals);
    }

    private static BlockPos findNearestBlockEntity(ClientLevel level, long gameTime, ResourceLocation id,
                                                   java.util.function.Predicate<ResourceLocation> matches) {
        BlockPos cached = NEAREST_CACHE.get(id);
        if (cached != null && matches.test(blockId(level, cached))) return cached;
        if (gameTime - NEAREST_TIME.getOrDefault(id, -1000L) < 40) return null;
        NEAREST_TIME.put(id, gameTime);
        NEAREST_CACHE.remove(id);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        BlockPos center = mc.player.blockPosition();
        int pcx = center.getX() >> 4, pcz = center.getZ() >> 4, r = 5;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int cx = pcx - r; cx <= pcx + r; cx++) {
            for (int cz = pcz - r; cz <= pcz + r; cz++) {
                net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
                if (chunk == null) continue;
                for (BlockPos pos : chunk.getBlockEntities().keySet()) {
                    if (!matches.test(blockId(level, pos))) continue;
                    double d = pos.distSqr(center);
                    if (d < bestDist) {
                        bestDist = d;
                        best = pos.immutable();
                    }
                }
            }
        }
        if (best != null) NEAREST_CACHE.put(id, best);
        return best;
    }

    private static ResourceLocation blockId(ClientLevel level, BlockPos pos) {
        return ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock());
    }

    /** Clave de caché para el Summoning Altar (hay varios ids de altar). */
    private static final ResourceLocation ALTAR_KEY = new ResourceLocation("summoningrituals", "altar");
    /** Distancia al altar a la que se considera que ha entrado en su sala. */
    private static final double ALTAR_ROOM_RADIUS_SQR = 6.0D * 6.0D;

    // ------------------------------------------------------------------ Eventos (bus de Forge)

    @Mod.EventBusSubscriber(modid = BteMobsMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class WelcomeForgeEvents {
        private WelcomeForgeEvents() {}

        @SubscribeEvent
        public static void onWelcomeClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            tickReveal(mc);
            tickSkip(mc);
            tickHints(mc);
            tickHomeWait(mc);
            if (introTick < 0) return;
            // Se espera a que el mundo esté cargado y no haya pantallas abiertas (carga, menú de pausa...)
            if (mc.player == null || mc.level == null || mc.screen != null || mc.isPaused()) {
                continueClicked = false; // no se pasan títulos que no se ven
                return;
            }
            introTick++;
            phaseTick++;
            boolean pressed = continueClicked;
            continueClicked = false;
            switch (cardPhase) {
                case 0 -> { // espera inicial
                    if (phaseTick >= cardsDelay) nextPhase(mc, 1);
                }
                case 1 -> { // aparece
                    if (phaseTick >= FADE_IN) nextPhase(mc, 2);
                }
                case 2 -> { // se queda hasta que pulse la tecla de continuar
                    if (pressed && phaseTick >= MIN_STAY) {
                        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 0.4F));
                        nextPhase(mc, 3);
                    }
                }
                default -> { // desaparece
                    if (phaseTick >= FADE_OUT + GAP) {
                        cardIndex++;
                        if (cardIndex >= cards.length) {
                            introTick = -1;
                            // Tras los títulos de entrada sale el primer paso
                            if (introSequence) {
                                introSequence = false;
                                BteMobsMod.sendToServer(new fr.shoqapik.btemobs.packets.WelcomeIntroSeenPacket());
                                // Primer paso (Anna): su aviso arriba, igual que los de los otros NPCs
                                if (active) announceNext(mc, false);
                            }
                            if (guideNpc != null) {
                                // Fin de la guía de un NPC (botón de su diálogo)
                                finishGuide();
                            } else if (tourCardsStep != null) {
                                // Fin de la tarjeta de una parada del recorrido
                                WelcomeHandler.Step step = tourCardsStep;
                                tourCardsStep = null;
                                onTourCardsDone(step);
                            } else if (announceAfterCards) {
                                // Fin de la guía del NPC: ahora sí se le manda al siguiente
                                announceAfterCards = false;
                                if (active) announceNext(mc);
                            } else if (doneAfterCards) {
                                doneAfterCards = false;
                                showDone();
                            } else if (cardsHideTarget) {
                                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 0.6F));
                            }
                        } else {
                            nextPhase(mc, 1);
                        }
                    }
                }
            }
        }

        private static void nextPhase(Minecraft mc, int phase) {
            cardPhase = phase;
            phaseTick = 0;
            if (phase == 1) {
                float pitch = cardIndex == cards.length - 1 ? 1.2F : 0.9F;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, pitch, 1.0F));
            }
        }

        /** Clic de atacar mientras se ve un título: pasa al siguiente (si ya se puede) y no ataca ni rompe bloques. */
        @SubscribeEvent
        public static void onWelcomeMouse(net.minecraftforge.client.event.InputEvent.MouseButton.Pre event) {
            if (!cardVisible()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null || !mc.options.keyAttack.matchesMouse(event.getButton())) return;
            if (event.getAction() == org.lwjgl.glfw.GLFW.GLFW_PRESS) continueClicked = true;
            event.setCanceled(true);
        }

        /** Si el clic de atacar está en una tecla del teclado, también sirve. */
        @SubscribeEvent
        public static void onWelcomeKey(net.minecraftforge.client.event.InputEvent.Key event) {
            if (!cardVisible()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null || event.getAction() != org.lwjgl.glfw.GLFW.GLFW_PRESS) return;
            if (mc.options.keyAttack.matches(event.getKey(), event.getScanCode())) continueClicked = true;
        }

        /** Mantener la tecla de saltar (Retroceso) unos segundos salta todo el tutorial. */
        private static void tickSkip(Minecraft mc) {
            if (!active || mc.player == null || mc.screen != null) {
                skipHeld = 0;
                return;
            }
            if (!SKIP_KEY.isDown()) {
                if (skipHeld > 0) mc.player.displayClientMessage(Component.empty(), true);
                skipHeld = 0;
                return;
            }
            skipHeld++;
            int percent = Math.min(100, skipHeld * 100 / SKIP_HOLD_TICKS);
            mc.player.displayClientMessage(Component.translatable("gui.bte_mobs.welcome.skipping", percent)
                    .withStyle(net.minecraft.ChatFormatting.GRAY), true);
            if (skipHeld >= SKIP_HOLD_TICKS) {
                skipHeld = 0;
                skipTutorial(mc);
            }
        }

        /** Abrir con su botón el menú de Ojos de Ender o el libro de quests (pasos que solo ve el cliente). */
        @SubscribeEvent
        public static void onWelcomeScreenOpening(ScreenEvent.Opening event) {
            // Esc mientras se ve la guía de un NPC (no al perder el foco la ventana): la salta.
            // Si es la del paso del tutorial se pregunta antes; si solo la estaba volviendo a ver, se corta sin más.
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.PauseScreen && event.getCurrentScreen() == null
                    && guideNpc != null && introRunning() && com.mojang.blaze3d.platform.InputConstants.isKeyDown(
                    Minecraft.getInstance().getWindow().getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE)) {
                if (tutorialGuideRunning()) {
                    event.setNewScreen(skipGuideScreen(guideNpc, null));
                } else {
                    stopGuide();
                    Minecraft mc = Minecraft.getInstance();
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 0.4F));
                    event.setCanceled(true);
                    // Minecraft#pauseGame pausa todos los sonidos (la música) justo después de abrir el menú de pausa,
                    // aunque lo cancelemos; sin menú no hay nada que los reanude, así que se reanudan aquí.
                    mc.tell(() -> {
                        if (mc.screen == null || !mc.screen.isPauseScreen()) mc.getSoundManager().resume();
                    });
                }
                return;
            }
            if (event.getNewScreen() != null && BACKPACK_SCREEN.equals(event.getNewScreen().getClass().getName())
                    && hintPending(WelcomeHandler.Step.BACKPACK_SKINS)) {
                hintQueued = WelcomeHandler.Step.BACKPACK_SKINS;
            }
            WelcomeHandler.Step target = currentTarget();
            if (target == null || !WelcomeHandler.isClientStep(target) || revealPending) return;
            Screen screen = event.getNewScreen();
            if (screen == null) return;
            boolean matches = switch (target) {
                case ENDER_EYES -> ENDER_EYES_SCREEN.equals(screen.getClass().getName());
                case EE_DIMENSION -> "TWILIGHT_FOREST".equals(inspectedEye(screen));
                case EE_EYE -> {
                    Object eye = inspectedEyeObject(screen);
                    yield eye != null && eye.getClass().getSimpleName().equals("EnderEye");
                }
                case EE_RECIPES -> {
                    String menu = isEeRecipesScreen(screen) ? eeRecipesBanner(screen) : null;
                    if (menu != null) EE_RECIPES_SEEN.add(menu);
                    yield menu != null && nextRecipeMenu() < 0;
                }
                case MATRIX -> EE_MATRIX_SCREEN.equals(screen.getClass().getName());
                // Menú de ajustes de la waystone (cambiar el nombre): mano vacía + Shift + clic derecho
                case WAYSTONE_RENAME -> screen.getClass().getName().startsWith("net.blay09.mods.waystones")
                        && screen.getClass().getSimpleName().contains("Settings");
                case QUEST_LOG -> screen instanceof QuestLogScreen;
                // La mochila (desde el botón del inventario o con su tecla) y su pantalla "Customize"
                case BACKPACK_OPEN -> BACKPACK_SCREEN.equals(screen.getClass().getName());
                case BACKPACK_SKINS -> BACKPACK_CUSTOMISE_SCREEN.equals(screen.getClass().getName());
                // Solo desde el botón del inventario (con clic derecho en el bloque se abre la misma pantalla)
                case DIM_STORAGE_BUTTON -> DIM_STORAGE_SCREEN.equals(screen.getClass().getName())
                        && event.getCurrentScreen() instanceof InventoryScreen;
                default -> false;
            };
            if (matches) BteMobsMod.sendToServer(new WelcomeStepPacket(target));
        }

        /**
         * Guía dentro de los menús (menú de Ojos de Ender y sus pantallas, libro de quests): un panel a la izquierda con
         * la explicación y lo que hay que hacer, y un marco dorado en el botón que toca.
         */
        @SubscribeEvent
        public static void onWelcomeGuiBanner(ScreenEvent.Render.Post event) {
            WelcomeHandler.Step target = currentTarget();
            if (target == null) return;
            Screen screen = event.getScreen();
            String name = screen.getClass().getName();
            String banner = null, action = null;
            /** Menú de Ojos de Ender: bloque que lleva la acción (0 dimensiones, 1 ojos, 2 recetas); -1 = no es ese menú. */
            int eeBlock = -1;
            java.util.function.Predicate<AbstractWidget> highlightWidget = null;
            int w = screen.width, h = screen.height;
            boolean recipesDone = EE_RECIPES_SEEN.size() >= EE_RECIPE_MENUS.length
                    && (target == WelcomeHandler.Step.EE_RECIPES || target == WelcomeHandler.Step.QUEST_LOG);
            if (target == WelcomeHandler.Step.ENDER_EYES && name.startsWith(EE_SCREEN_PACKAGE)) {
                // Paso del menú de Ojos de Ender: puede mirar lo que quiera; cada pantalla explica lo que muestra y Esc
                // (desde el menú principal) sigue con el tutorial
                drawEnderEyesTour(event.getPoseStack(), screen);
                return;
            }
            if (ENDER_EYES_SCREEN.equals(name) && recipesDone) {
                // Ya ha visto los 4 menús de recetas: solo queda cerrar el menú
                banner = "ee_done";
                action = "close";
            } else if (ENDER_EYES_SCREEN.equals(name)) {
                switch (target) {
                    case EE_DIMENSION -> {
                        banner = "ee_menu";
                        eeBlock = 0;
                        action = "ee_dimension";
                        // Botón de la dimensión del Twilight Forest (fila de arriba, segunda posición)
                        highlightWidget = wd -> wd.x == w / 2 + (13 * -4 - 1) - 13 && wd.y == h / 2 + 13 * -8 - 13;
                    }
                    case ENDER_EYES, EE_EYE -> {
                        banner = "ee_menu";
                        eeBlock = 1;
                        action = "ee_eye";
                        AbstractWidget first = firstEye(screen, h / 2 + 13 * -8 - 13);
                        highlightWidget = wd -> wd == first;
                    }
                    case EE_RECIPES -> {
                        banner = "ee_menu";
                        eeBlock = 2;
                        action = "ee_recipes";
                        int next = nextRecipeMenu();
                        String nextButton = next >= 0 ? EE_RECIPE_MENU_BUTTONS[next] : null;
                        highlightWidget = wd -> wd.getClass().getSimpleName().equals(nextButton);
                    }
                    case MATRIX -> {
                        // Solo su propio texto, junto al botón del Matrix Storage
                        banner = "matrix_menu";
                        eeBlock = 3;
                        action = "matrix";
                        highlightWidget = wd -> wd.getClass().getSimpleName().equals("MatrixStorageButton");
                    }
                    default -> { }
                }
            } else if (EE_INSPECT_SCREEN.equals(name)) {
                if (target == WelcomeHandler.Step.EE_EYE) {
                    banner = "ee_dimension_info";
                    action = "ee_back_eye";
                } else if (target == WelcomeHandler.Step.EE_RECIPES) {
                    banner = "ee_eye_info";
                    action = "ee_back_recipes";
                }
            } else if (EE_MATRIX_SCREEN.equals(name) && target == WelcomeHandler.Step.MATRIX) {
                // El panel morado ocupa el centro (300 de ancho como mucho): el texto va en el hueco de la izquierda
                drawInLeftGap(event.getPoseStack(), screen, Math.min(300, w - 32), "matrix_info", "close");
                return;
            } else if (isEeRecipesScreen(screen) && target == WelcomeHandler.Step.EE_RECIPES) {
                // Cada menú de recetas tiene su explicación, dentro del panel morado de la derecha
                String key = eeRecipesBanner(screen);
                if (key != null) {
                    drawInRecipePanel(event.getPoseStack(), screen, key, nextRecipeMenu() < 0 ? "close" : "ee_recipes_back_next");
                    return;
                }
                banner = "ee_recipes_info";
                action = "close";
            } else if (target == WelcomeHandler.Step.BACKPACK_OPEN && screen instanceof InventoryScreen) {
                banner = "backpack_open";
                action = "backpack_button";
            } else if (target == WelcomeHandler.Step.BACKPACK_SKINS && BACKPACK_SCREEN.equals(name)) {
                banner = "backpack_menu";
                action = "backpack_customise";
                // El primer botón pequeño de arriba es "Customize" (el segundo, las opciones)
                AbstractWidget customise = firstWidget(screen, "MiniButton");
                highlightWidget = wd -> wd == customise;
            } else if (target == WelcomeHandler.Step.QUEST_LOG && screen instanceof fr.shoqapik.btemobs.client.gui.QuestScreen qs) {
                // Quests de un NPC: a la derecha, centrado en vertical; con una quest abierta, en el hueco a su derecha
                int panelRight = qs.guidePanelRight();
                drawInRightGap(event.getPoseStack(), screen, panelRight < 0 ? screen.width / 2 : panelRight + 4,
                        "quest_log_info", "close");
                return;
            } else if (target == WelcomeHandler.Step.QUEST_LOG && screen instanceof QuestLogScreen) {
                banner = "quest_log_info";
                action = "close";
            }
            if (banner == null) return;
            if (highlightWidget != null) {
                for (GuiEventListener child : screen.children()) {
                    if (child instanceof AbstractWidget widget && widget.visible && highlightWidget.test(widget)
                            && !hitsTooltip(screen, event.getMouseX(), event.getMouseY(), widget.x, widget.y, widget.getWidth(), widget.getHeight())) {
                        highlight(event.getPoseStack(), event.getPartialTick(), widget.x, widget.y, widget.getWidth(), widget.getHeight());
                    }
                }
            }
            if (eeBlock == 3) {
                drawNextToWidget(event.getPoseStack(), screen, firstWidget(screen, "MatrixStorageButton"), banner, action);
                return;
            }
            if (eeBlock >= 0) {
                drawEeMenuGuide(event.getPoseStack(), screen, eeBlock, action);
                return;
            }
            // En los menús de recetas y en los de quests va abajo a la derecha (a la izquierda tapa sus listas)
            boolean questScreen = screen instanceof QuestLogScreen || screen instanceof fr.shoqapik.btemobs.client.gui.QuestScreen;
            // La lista de NPCs (botón de quests del inventario) tiene sitio libre a la izquierda; la de quests de un NPC no
            boolean bottomRight = isEeRecipesScreen(screen) || screen instanceof fr.shoqapik.btemobs.client.gui.QuestScreen;
            drawBanner(event.getPoseStack(), screen, banner, action, bottomRight, questScreen ? 180 : 220);
        }

        /** ¿Está el ratón encima de algún botón (y por tanto puede verse su tooltip)? */
        private static boolean mouseOverWidget(Screen screen, double mouseX, double mouseY) {
            for (GuiEventListener child : screen.children()) {
                if (child instanceof AbstractWidget wd && wd.visible && wd.isMouseOver(mouseX, mouseY)) return true;
            }
            return false;
        }

        /** Primer widget de la pantalla con ese nombre de clase (en el orden en que se añadieron). */
        private static AbstractWidget firstWidget(Screen screen, String simpleName) {
            for (GuiEventListener child : screen.children()) {
                if (child instanceof AbstractWidget wd && wd.getClass().getSimpleName().equals(simpleName)) return wd;
            }
            return null;
        }

        /** Primer Ojo de Ender del menú (el de más arriba a la izquierda, debajo de la fila de dimensiones). */
        private static AbstractWidget firstEye(Screen screen, int dimensionRowY) {
            AbstractWidget best = null;
            for (GuiEventListener child : screen.children()) {
                if (!(child instanceof AbstractWidget wd) || !wd.getClass().getSimpleName().equals("EnderEyeButton")) continue;
                if (wd.y <= dimensionRowY) continue;
                if (best == null || wd.y < best.y || (wd.y == best.y && wd.x < best.x)) best = wd;
            }
            return best;
        }

        /**
         * Panel de guía: título, explicación y la acción que toca. Se coloca donde no tape ningún botón: primero en el
         * sitio preferido (a la izquierda, o abajo a la derecha) y si choca, en las otras esquinas y laterales.
         */
        private static void drawBanner(PoseStack pose, Screen screen, String banner, String action,
                                       boolean bottomRight, int maxWidth) {
            int screenWidth = screen.width, screenHeight = screen.height;
            int room = bottomRight ? screenWidth / 2 - 40 : screenWidth / 2 - 150;
            float scale = room >= 160 ? 1.0F : 0.75F;
            int width = (int) (Math.max(96, Math.min(maxWidth, room)) / scale);
            Component title = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".title");
            Component text = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".text");
            Component todo = action == null ? null : Component.translatable("gui.bte_mobs.welcome.banner.action." + action);
            int height = panelHeight(width, text, todo);
            int pw = (int) ((width + 8) * scale), ph = (int) ((height + 4) * scale);
            int[][] spots = {
                    bottomRight ? new int[]{screenWidth - pw - 8, screenHeight - ph - 10} : new int[]{6, (screenHeight - ph) / 2},
                    {6, (screenHeight - ph) / 2},
                    {6, 6},
                    {6, screenHeight - ph - 6},
                    {screenWidth - pw - 6, (screenHeight - ph) / 2},
                    {screenWidth - pw - 6, 6},
                    {screenWidth - pw - 6, screenHeight - ph - 6}};
            int[] best = spots[0];
            for (int[] spot : spots) {
                if (!coversWidget(screen, spot[0], spot[1], pw, ph)) {
                    best = spot;
                    break;
                }
            }
            drawPanel(pose, best[0] + (int) (4 * scale), Math.max(6, best[1] + (int) (4 * scale)), width, scale, title, text, todo, 0, 0);
        }

        /** Alto (sin escalar) de un panel de ese ancho. */
        private static int panelHeight(int width, Component text, Component todo) {
            Font font = Minecraft.getInstance().font;
            int lines = 1 + font.split(text, width).size() + (todo == null ? 0 : font.split(todo, width).size());
            return lines * 10 + 10;
        }

        /**
         * Dibuja un panel en (x, y) ya escalado. arrow: 0 sin flecha, 1 flecha a la derecha (apunta a lo que hay a su
         * derecha), -1 a la izquierda; arrowY es la altura de la flecha en pantalla.
         */
        private static void drawPanel(PoseStack pose, int x, int y, int width, float scale, Component title, Component text,
                                      Component todo, int arrow, int arrowY) {
            Font font = Minecraft.getInstance().font;
            List<FormattedCharSequence> lines = font.split(text, width);
            List<FormattedCharSequence> todoLines = todo == null ? List.of()
                    : font.split(todo.copy().withStyle(net.minecraft.ChatFormatting.YELLOW), width);
            int height = panelHeight(width, text, todo);
            pose.pushPose();
            pose.translate(x, y, 500);
            pose.scale(scale, scale, 1.0F);
            GuiComponent.fill(pose, -4, -4, width + 4, height, 0xD0100010);
            GuiComponent.fill(pose, -4, -4, width + 4, -3, 0xFFFFD700);
            GuiComponent.fill(pose, -4, height - 1, width + 4, height, 0xFFFFD700);
            int ty = 0;
            font.drawShadow(pose, title, 0, ty, 0xFFD700);
            ty += 12;
            for (FormattedCharSequence line : lines) {
                font.drawShadow(pose, line, 0, ty, 0xFFFFFF);
                ty += 10;
            }
            ty += 2;
            for (FormattedCharSequence line : todoLines) {
                font.drawShadow(pose, line, 0, ty, 0xFFFF55);
                ty += 10;
            }
            pose.popPose();
            if (arrow != 0) {
                // Flecha que sale del panel hacia los botones que explica
                Minecraft mc = Minecraft.getInstance();
                float time = (mc.level != null ? mc.level.getGameTime() : 0) + mc.getFrameTime();
                int bob = (int) (2 * (0.5F + 0.5F * Mth.sin(time * 0.25F)));
                pose.pushPose();
                pose.translate(0, 0, 500);
                float ax = arrow > 0 ? x + (width + 4) * scale + 2 + bob : x - 4 * scale - 9 - bob;
                font.drawShadow(pose, arrow > 0 ? "▶" : "◀", ax, arrowY - 4, 0xFFD700);
                pose.popPose();
            }
        }

        /** Texto del tutorial según el menú de recetas (null = el genérico). */
        private static String eeRecipesBanner(Screen screen) {
            String simple = screen.getClass().getSimpleName();
            switch (simple) {
                case "NatureRecipesScreen", "ExplorerDruidRecipesScreen" -> { return "ee_recipes_nature"; }
                case "BlacksmithRecipesScreen" -> { return "ee_recipes_blacksmith"; }
                case "EnchantmentRecipesScreen" -> {
                    // La misma pantalla sirve para encantamientos y para las pociones del Brujo
                    try {
                        java.lang.reflect.Field f = screen.getClass().getDeclaredField("openPotions");
                        f.setAccessible(true);
                        return f.getBoolean(screen) ? "ee_recipes_potions" : "ee_recipes_enchanting";
                    } catch (Throwable t) {
                        return "ee_recipes_enchanting";
                    }
                }
                default -> { return null; }
            }
        }

        /**
         * Panel pequeño centrado en la parte de abajo del panel morado de la derecha de los menús de recetas
         * (en todos: x = ancho/2 + 8, ancho = ancho - ancho/2 - 24, de y = 22 hasta 28 px antes del borde de abajo).
         */
        private static void drawInRecipePanel(PoseStack pose, Screen screen, String banner, String action) {
            int w = screen.width, h = screen.height;
            int listW = (int) (w * 0.5F);
            int px = listW + 8, pw = w - listW - 24, bottom = h - 28;
            float scale = pw >= 260 ? 0.75F : 0.5F;
            int panelW = Math.min(pw - 16, 300);
            int width = (int) (panelW / scale) - 8;
            Component title = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".title");
            Component text = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".text");
            Component todo = Component.translatable("gui.bte_mobs.welcome.banner.action." + action);
            int ph = (int) ((panelHeight(width, text, todo) + 4) * scale);
            int x = px + (pw - (int) ((width + 8) * scale)) / 2 + (int) (4 * scale);
            int y = bottom - ph - 6 + (int) (4 * scale);
            drawPanel(pose, x, y, width, scale, title, text, todo, 0, 0);
        }

        /**
         * Panel en el hueco libre a la izquierda de un panel centrado de ese ancho, reducido para que quepa.
         * Si no hay hueco suficiente, va abajo a la derecha como el resto.
         */
        private static void drawInLeftGap(PoseStack pose, Screen screen, int centerWidth, String banner, String action) {
            int w = screen.width, h = screen.height;
            int room = (w - centerWidth) / 2 - 12;
            if (room < 70) {
                drawBanner(pose, screen, banner, action, true, 180);
                return;
            }
            float scale = room >= 150 ? 1.0F : (room >= 105 ? 0.75F : 0.5F);
            int width = (int) (Math.min(room, 180) / scale) - 8;
            Component title = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".title");
            Component text = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".text");
            Component todo = Component.translatable("gui.bte_mobs.welcome.banner.action." + action);
            int ph = (int) ((panelHeight(width, text, todo) + 4) * scale);
            int x = 6 + (int) (4 * scale);
            int y = Math.max(6, (h - ph) / 2) + (int) (4 * scale);
            drawPanel(pose, x, y, width, scale, title, text, todo, 0, 0);
        }

        /**
         * Panel en el hueco libre a la derecha de leftEdge, pegado al borde derecho y centrado en vertical, reducido
         * para que quepa. Si no hay hueco suficiente, va abajo a la derecha como el resto.
         */
        private static void drawInRightGap(PoseStack pose, Screen screen, int leftEdge, String banner, String action) {
            int w = screen.width, h = screen.height;
            int room = w - leftEdge - 10;
            if (room < 60) {
                drawBanner(pose, screen, banner, action, true, 180);
                return;
            }
            float scale = room >= 150 ? 1.0F : (room >= 100 ? 0.75F : 0.5F);
            int width = (int) (Math.min(room, 180) / scale) - 8;
            Component title = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".title");
            Component text = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".text");
            Component todo = Component.translatable("gui.bte_mobs.welcome.banner.action." + action);
            int pw = (int) ((width + 8) * scale);
            int ph = (int) ((panelHeight(width, text, todo) + 4) * scale);
            int x = w - pw - 6 + (int) (4 * scale);
            int y = Math.max(6, (h - ph) / 2) + (int) (4 * scale);
            drawPanel(pose, x, y, width, scale, title, text, todo, 0, 0);
        }

        /** ¿Taparía ese rectángulo algún botón visible de la pantalla? */
        private static boolean coversWidget(Screen screen, int x, int y, int w, int h) {
            for (GuiEventListener child : screen.children()) {
                if (!(child instanceof AbstractWidget wd) || !wd.visible) continue;
                if (x < wd.x + wd.getWidth() + 2 && x + w > wd.x - 2 && y < wd.y + wd.getHeight() + 2 && y + h > wd.y - 2) return true;
            }
            return false;
        }

        /**
         * Menú de Ojos de Ender: tres bloques pequeños, cada uno junto a la fila de botones que explica (dimensiones
         * arriba a la izquierda, Ojos de Ender a la derecha, recetas abajo a la izquierda), con una flecha hacia ella.
         * La acción que toca va en su bloque. Ninguno tapa botones.
         */
        private static void drawEeMenuGuide(PoseStack pose, Screen screen, int actionBlock, String action) {
            boolean all = actionBlock == EE_ALL_BLOCKS;
            int w = screen.width, h = screen.height;
            int dimRowY = h / 2 + 13 * -8 - 13;
            int[] dims = null, eyes = null, recipes = null; // minX, minY, maxX, maxY
            int eyeH = 26;
            for (GuiEventListener child : screen.children()) {
                if (!(child instanceof AbstractWidget wd) || !wd.visible) continue;
                String simple = wd.getClass().getSimpleName();
                int[] box = {wd.x, wd.y, wd.x + wd.getWidth(), wd.y + wd.getHeight()};
                if (simple.equals("EnderEyeButton") && wd.y > dimRowY) {
                    eyes = union(eyes, box);
                    eyeH = wd.getHeight();
                }
                else if (EE_RECIPE_BUTTONS.contains(simple) || simple.equals("MatrixStorageButton")) recipes = union(recipes, box);
                else if (wd.y == dimRowY) dims = union(dims, box);
            }
            int leftLimit = Integer.MAX_VALUE;
            for (int[] g : new int[][]{dims, eyes, recipes}) if (g != null) leftLimit = Math.min(leftLimit, g[0]);
            if (leftLimit == Integer.MAX_VALUE) leftLimit = w / 2 - 130;
            String[] keys = {"ee_dims", "ee_eyes", "ee_recipes_row"};
            int[][] groups = {dims, eyes, recipes};
            // Con todas las zonas a la vez, cada panel empieza debajo del anterior (no se tapan)
            int lastBottom = 0;
            for (int i = 0; i < 3; i++) {
                int[] g = groups[i];
                // Solo se explica la fila del paso actual (Ojos de Ender, y después las recetas), o todas
                if (g == null || (!all && i != actionBlock)) continue;
                boolean right = false;
                int left = right ? g[2] + 16 : 6;
                int room = right ? w - 6 - left : leftLimit - 16 - left;
                if (room < 50) continue;
                float scale = room >= 150 ? 1.0F : 0.75F;
                int width = (int) (Math.min(room, 170) / scale) - 8;
                Component title = Component.translatable("gui.bte_mobs.welcome.banner." + keys[i] + ".title");
                Component text = Component.translatable("gui.bte_mobs.welcome.banner." + keys[i] + ".text");
                Component todo = i == actionBlock && action != null
                        ? ("ee_recipes".equals(action)
                            ? Component.translatable("gui.bte_mobs.welcome.banner.action.ee_recipes_progress", EE_RECIPES_SEEN.size(), EE_RECIPE_MENUS.length)
                            : Component.translatable("gui.bte_mobs.welcome.banner.action." + action)) : null;
                int ph = (int) ((panelHeight(width, text, todo) + 4) * scale);
                // Los Ojos de Ender: junto a la primera fila (la del ojo resaltado), o en medio de todos ellos
                int centerY = i == 1 && !all ? g[1] + eyeH / 2 : (g[1] + g[3]) / 2;
                int top = Mth.clamp(centerY - ph / 2, 6, Math.max(6, h - ph - 6));
                if (all) {
                    top = Math.max(top, lastBottom + 4);
                    centerY = Mth.clamp(centerY, top + 4, top + ph - 4);
                    lastBottom = top + ph;
                }
                int x = right ? w - 6 - (int) ((width + 4) * scale) : left + (int) (4 * scale);
                drawPanel(pose, x, top + (int) (4 * scale), width, scale, title, text, todo, right ? -1 : 1, centerY);
            }
        }

        /** Panel pequeño a la derecha de un botón (o a la izquierda si no cabe), con una flecha hacia él. */
        private static void drawNextToWidget(PoseStack pose, Screen screen, AbstractWidget target, String banner, String action) {
            if (target == null) {
                drawBanner(pose, screen, banner, action, false, 200);
                return;
            }
            int w = screen.width, h = screen.height;
            Component title = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".title");
            Component text = Component.translatable("gui.bte_mobs.welcome.banner." + banner + ".text");
            Component todo = Component.translatable("gui.bte_mobs.welcome.banner.action." + action);
            int roomRight = w - 6 - (target.x + target.getWidth() + 16);
            int roomLeft = target.x - 16 - 6;
            // A la derecha si cabe (aunque sea más pequeño): a la izquierda taparía el resto de botones
            boolean right = roomRight >= 60 || roomRight >= roomLeft;
            int room = right ? roomRight : roomLeft;
            float scale = room >= 150 ? 1.0F : (room >= 100 ? 0.75F : 0.5F);
            int width = (int) (Math.min(Math.max(room, 60), 170) / scale) - 8;
            int ph = (int) ((panelHeight(width, text, todo) + 4) * scale);
            int centerY = target.y + target.getHeight() / 2;
            int top = Mth.clamp(centerY - ph / 2, 6, Math.max(6, h - ph - 6));
            int x = right ? target.x + target.getWidth() + 16 + (int) (4 * scale)
                    : target.x - 16 - (int) ((width + 4) * scale);
            drawPanel(pose, x, top + (int) (4 * scale), width, scale, title, text, todo, right ? -1 : 1, centerY);
        }

        private static int[] union(int[] a, int[] b) {
            if (a == null) return b;
            return new int[]{Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[2], b[2]), Math.max(a[3], b[3])};
        }

        /**
         * ¿Taparía el marco de ese botón el tooltip que se está viendo? El tooltip sale junto al ratón (a su derecha),
         * así que solo se ocultan los marcos que caen en esa zona; el resto sigue visible.
         */
        private static boolean hitsTooltip(Screen screen, double mouseX, double mouseY, int x, int y, int w, int h) {
            if (!mouseOverWidget(screen, mouseX, mouseY)) return false;
            double zx0 = mouseX + 4, zx1 = mouseX + 230, zy0 = mouseY - 26, zy1 = mouseY + 46;
            // Marco (2 px) y flecha (a la izquierda, unos 12 px)
            return x - 14 < zx1 && x + w + 2 > zx0 && y - 2 < zy1 && y + h + 2 > zy0;
        }

        /** Marco dorado que late alrededor del botón del inventario que hay que pulsar. */
        @SubscribeEvent
        public static void onWelcomeScreenRender(ScreenEvent.Render.Post event) {
            WelcomeHandler.Step target = currentTarget();
            if (target == null || revealPending) return;
            boolean teleportStep = target == WelcomeHandler.Step.TELEPORT || target == WelcomeHandler.Step.HOME_RETURN;
            if (!WelcomeHandler.isClientStep(target) && !teleportStep) return;
            if (!(event.getScreen() instanceof InventoryScreen screen)) return;
            // Menú de Ojos de Ender: para qué sirve cada botón de la izquierda (sin tener que abrirlos); Quests: el suyo
            if (target == WelcomeHandler.Step.ENDER_EYES) drawInventoryLabels(event.getPoseStack(), screen, null);
            else if (target == WelcomeHandler.Step.QUEST_LOG) drawInventoryLabels(event.getPoseStack(), screen, "quests");
            else if (target == WelcomeHandler.Step.HOME_RETURN) drawInventoryLabels(event.getPoseStack(), screen, "teleport");
            Object tomeButton = teleportStep ? forgottenTomeButton() : null;
            if (target == WelcomeHandler.Step.DIM_STORAGE_BUTTON) {
                // El botón del Dimensional Storage lo dibuja su mod encima del inventario (no es un widget)
                int bx = screen.getGuiLeft() + DIM_STORAGE_BTN_X, by = screen.getGuiTop() + DIM_STORAGE_BTN_Y;
                double mx = event.getMouseX(), my = event.getMouseY();
                if (mx >= bx && mx < bx + DIM_STORAGE_BTN_SIZE && my >= by && my < by + DIM_STORAGE_BTN_SIZE) return;
                highlight(event.getPoseStack(), event.getPartialTick(), screen.getGuiLeft() + DIM_STORAGE_BTN_X,
                        screen.getGuiTop() + DIM_STORAGE_BTN_Y, DIM_STORAGE_BTN_SIZE, DIM_STORAGE_BTN_SIZE);
                return;
            }
            for (GuiEventListener child : screen.children()) {
                if (!(child instanceof AbstractWidget widget) || !widget.visible) continue;
                String name = widget.getClass().getName();
                boolean isTarget = switch (target) {
                    case ENDER_EYES, MATRIX -> name.equals(ENDER_EYES_BUTTON);
                    case QUEST_LOG -> name.startsWith(QuestLogButton.class.getName());
                    // Botón de la mochila del addon
                    case BACKPACK_OPEN -> name.startsWith(BACKPACK_BUTTON);
                    case TELEPORT, HOME_RETURN -> tomeButton != null && widget == tomeButton;
                    default -> false;
                };
                if (!isTarget) continue;
                if (hitsTooltip(screen, event.getMouseX(), event.getMouseY(), widget.x, widget.y, widget.getWidth(), widget.getHeight())) break;
                highlight(event.getPoseStack(), event.getPartialTick(), widget.x, widget.y, widget.getWidth(), widget.getHeight());
                break;
            }
        }

        /**
         * Etiquetas junto a los botones de la izquierda del inventario (Ojos de Ender, Quests, mochila, Dimensional
         * Storage y teletransporte): nombre y para qué sirve. only: solo la de ese botón (null = todas).
         */
        private static void drawInventoryLabels(PoseStack pose, InventoryScreen screen, String only) {
            boolean all = only == null;
            Object tome = forgottenTomeButton();
            for (GuiEventListener child : screen.children()) {
                if (!(child instanceof AbstractWidget widget) || !widget.visible) continue;
                String name = widget.getClass().getName();
                String key = name.equals(ENDER_EYES_BUTTON) ? "ender_eyes"
                        : name.startsWith(QuestLogButton.class.getName()) ? "quests"
                        : name.startsWith(BACKPACK_BUTTON) ? "backpack"
                        : tome != null && widget == tome ? "teleport" : null;
                if (key == null || (!all && !key.equals(only))) continue;
                drawButtonLabel(pose, screen, key, widget.x, widget.y, widget.getWidth(), widget.getHeight());
            }
            // El botón del Dimensional Storage lo dibuja su mod (no es un widget): en su sitio de siempre
            if (all && net.minecraftforge.fml.ModList.get().isLoaded("occbutton")) {
                drawButtonLabel(pose, screen, "dim_storage", screen.getGuiLeft() + DIM_STORAGE_BTN_X,
                        screen.getGuiTop() + DIM_STORAGE_BTN_Y, DIM_STORAGE_BTN_SIZE, DIM_STORAGE_BTN_SIZE);
            }
        }

        /**
         * Etiqueta de un botón: a su izquierda (deja sitio para la flecha del marco dorado), o a su derecha si a la
         * izquierda no cabe. Nombre en dorado y para qué sirve, en dos líneas como mucho.
         */
        private static void drawButtonLabel(PoseStack pose, Screen screen, String key, int bx, int by, int bw, int bh) {
            Font font = Minecraft.getInstance().font;
            Component text = Component.translatable("gui.bte_mobs.welcome.inv." + key + ".name")
                    .withStyle(net.minecraft.ChatFormatting.GOLD)
                    .append(Component.literal(" "))
                    .append(Component.translatable("gui.bte_mobs.welcome.inv." + key + ".text")
                            .withStyle(net.minecraft.ChatFormatting.WHITE));
            int roomLeft = bx - 16 - 4, roomRight = screen.width - (bx + bw + 6) - 4;
            boolean left = roomLeft >= 50 || roomLeft >= roomRight;
            int room = left ? roomLeft : roomRight;
            if (room < 30) return;
            // El tamaño más grande con el que el texto quepa en dos líneas (si ni así cabe, el más pequeño y todas
            // las líneas que hagan falta: nunca se corta el texto)
            float scale = 0.5F;
            List<FormattedCharSequence> lines = null;
            for (float s : new float[]{1.0F, 0.75F, 0.5F}) {
                if (s > 0.5F && room < (s == 1.0F ? 120 : 80)) continue;
                scale = s;
                lines = font.split(text, (int) (Math.min(room, 160) / s) - 6);
                if (lines.size() <= 2) break;
            }
            int textW = 0;
            for (FormattedCharSequence line : lines) textW = Math.max(textW, font.width(line));
            int h = lines.size() * 10 - 1;
            float pw = (textW + 6) * scale, ph = (h + 6) * scale;
            float x = left ? bx - 16 - pw : bx + bw + 6;
            float y = by + bh / 2.0F - ph / 2.0F;
            pose.pushPose();
            pose.translate(x, y, 450);
            pose.scale(scale, scale, 1.0F);
            GuiComponent.fill(pose, 0, 0, textW + 6, h + 6, 0xD0100010);
            GuiComponent.fill(pose, left ? textW + 5 : 0, 0, left ? textW + 6 : 1, h + 6, 0xFFFFD700);
            int ty = 3;
            for (FormattedCharSequence line : lines) {
                font.drawShadow(pose, line, 3, ty, 0xFFFFFF);
                ty += 10;
            }
            pose.popPose();
        }

        /** Texto que late, centrado en horizontal, en el hueco libre de abajo (o de arriba) de la pantalla. */
        private static void drawEscHint(PoseStack pose, Screen screen, Component text) {
            Minecraft mc = Minecraft.getInstance();
            Font font = mc.font;
            int top = screen.height, bottom = 0;
            for (GuiEventListener child : screen.children()) {
                if (!(child instanceof AbstractWidget wd) || !wd.visible) continue;
                top = Math.min(top, wd.y);
                bottom = Math.max(bottom, wd.y + wd.getHeight());
            }
            int w = font.width(text), h = 9;
            int y;
            if (screen.height - bottom >= h + 6) y = bottom + (screen.height - bottom - h) / 2;
            else if (top >= h + 6) y = (top - h) / 2;
            else y = screen.height - h - 3;
            float time = (mc.level != null ? mc.level.getGameTime() : 0) + mc.getFrameTime();
            int alpha = (int) (170 + 85 * (0.5F + 0.5F * Mth.sin(time * 0.2F)));
            int x = (screen.width - w) / 2;
            pose.pushPose();
            pose.translate(0, 0, 500);
            GuiComponent.fill(pose, x - 4, y - 3, x + w + 4, y + h + 2, 0xD0100010);
            font.drawShadow(pose, text, x, y, (alpha << 24) | 0xFFD700);
            pose.popPose();
        }

        /**
         * Paso del menú de Ojos de Ender: en el menú, una explicación junto a cada zona de botones (dimensiones, Ojos de
         * Ender y recetas) y "Esc para continuar"; en cada pantalla que abra desde él, lo que muestra.
         */
        private static void drawEnderEyesTour(PoseStack pose, Screen screen) {
            String name = screen.getClass().getName();
            if (ENDER_EYES_SCREEN.equals(name)) {
                drawEeMenuGuide(pose, screen, EE_ALL_BLOCKS, null);
                drawEscHint(pose, screen, Component.translatable("gui.bte_mobs.welcome.banner.ee_esc"));
            } else if (EE_INSPECT_SCREEN.equals(name)) {
                Object eye = inspectedEyeObject(screen);
                boolean isEye = eye != null && eye.getClass().getSimpleName().equals("EnderEye");
                drawBanner(pose, screen, isEye ? "ee_eye_info" : "ee_dimension_info", "ee_back", false, 220);
            } else if (EE_MATRIX_SCREEN.equals(name)) {
                drawInLeftGap(pose, screen, Math.min(300, screen.width - 32), "matrix_info", "ee_back");
            } else if (isEeRecipesScreen(screen)) {
                String key = eeRecipesBanner(screen);
                drawInRecipePanel(pose, screen, key != null ? key : "ee_recipes_info", "ee_back");
            }
        }

        /** Marco dorado que late alrededor de un botón, con una flecha a su izquierda. */
        public static void highlight(PoseStack pose, float partialTick, int x, int y, int w, int h) {
            Minecraft mc = Minecraft.getInstance();
            float time = (mc.level != null ? mc.level.getGameTime() : 0) + partialTick;
            float pulse = 0.5F + 0.5F * Mth.sin(time * 0.25F);
            int alpha = (int) (140 + 115 * pulse);
            int color = (alpha << 24) | 0xFFD700;
            int x0 = x - 2, y0 = y - 2, x1 = x + w + 2, y1 = y + h + 2;
            pose.pushPose();
            pose.translate(0, 0, 400);
            GuiComponent.fill(pose, x0, y0, x1, y0 + 1, color);
            GuiComponent.fill(pose, x0, y1 - 1, x1, y1, color);
            GuiComponent.fill(pose, x0, y0 + 1, x0 + 1, y1 - 1, color);
            GuiComponent.fill(pose, x1 - 1, y0 + 1, x1, y1 - 1, color);
            mc.font.drawShadow(pose, "▶", x0 - 9 - (int) (2 * pulse), y + (h - 8) / 2.0F, 0xFFD700);
            pose.popPose();
        }

        @SubscribeEvent
        public static void onWelcomeLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            active = false;
            talked = 0;
            introTick = -1;
            cardPhase = 0;
            revealPending = false;
            cardPrefix = null;
            introSequence = false;
            announceAfterCards = false;
            doneAfterCards = false;
            guideNpc = null;
            guideForTutorial = false;
            tourCardsStep = null;
            resumeTour = null;
            homeWait = -1;
            NEAREST_CACHE.clear();
            EE_RECIPES_SEEN.clear();
            hintsSeen = -1;
            hintQueued = null;
            stepHint = null;
            Minecraft.getInstance().getToasts().clear();
        }
    }

    // ------------------------------------------------------------------ Registro (bus del mod)

    @Mod.EventBusSubscriber(modid = BteMobsMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class WelcomeModEvents {
        private WelcomeModEvents() {}

        @SubscribeEvent
        public static void onRegisterWelcomeOverlay(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("welcome_titles", WelcomeClient::render);
        }

        @SubscribeEvent
        public static void onRegisterWelcomeKeys(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
            event.register(SKIP_KEY);
        }
    }

    // ------------------------------------------------------------------ Títulos

    private static void render(ForgeGui gui, PoseStack poseStack, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.screen != null) return;
        drawStepHint(poseStack, screenWidth);
        if (introTick < 0) return;
        if (cardPhase == 0 || cardIndex >= cards.length) return;
        float pt = phaseTick + (mc.isPaused() ? 0 : partialTick);
        float alpha = switch (cardPhase) {
            case 1 -> pt / FADE_IN;
            case 2 -> 1.0F;
            default -> 1.0F - pt / FADE_OUT;
        };
        alpha = Mth.clamp(alpha, 0.0F, 1.0F);
        if (alpha <= 0.02F) return;
        int a = Math.max(4, (int) (alpha * 255)) << 24; // con menos de 4 de alfa el texto se dibuja opaco
        int card = cardIndex;

        Font font = mc.font;
        Component title = Component.translatable("gui.bte_mobs.welcome." + cards[card] + ".title");
        Component subtitle = Component.translatable("gui.bte_mobs.welcome." + cards[card] + ".subtitle",
                CARD_ARGS.getOrDefault(cards[card], new Object[0]));

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // ---- Medidas (en coordenadas "virtuales"; luego todo se escala si no cabe por encima de la barra de vida)
        String imageKey = cardImage(cards[card]);
        int[] image = CARD_IMAGES.get(imageKey);
        // Columna central: los lados quedan libres (minimapa, efectos, avisos de la esquina...)
        int colW = Math.min(screenWidth - 40, Math.max(200, (int) (screenWidth * 0.6F)));
        float titleScale = Math.min(image != null ? 2.0F : 3.0F, colW / (float) Math.max(1, font.width(title)));
        titleScale = Math.max(1.0F, titleScale);
        float subScale = image != null ? 1.0F : 1.25F;
        List<FormattedCharSequence> lines = font.split(subtitle, (int) (colW / subScale));
        int titleH = (int) (font.lineHeight * titleScale);
        int subH = (int) (lines.size() * (font.lineHeight + 1) * subScale);
        int dw = 0, dh = 0;
        if (image != null) {
            float s = Math.min(Math.min(colW, 300) / (float) image[0], 140.0F / image[1]);
            dw = Math.round(image[0] * s);
            dh = Math.round(image[1] * s);
        }
        int imageBlock = image != null ? dh + 12 : 0;            // imagen + hueco hasta el título
        int hintsH = 14 + 9 + (active || guideNpc != null ? 12 : 0); // "continuar" (+ "saltar")
        int contentH = imageBlock + titleH + 8 + subH + hintsH;

        // Zona libre: desde arriba hasta encima de la vida, la armadura, la comida y la barra rápida
        int bottomReserve = 64;
        int availTop = 6, availBottom = screenHeight - bottomReserve;
        int avail = Math.max(40, availBottom - availTop);
        float fit = Math.min(1.0F, avail / (float) contentH);
        // Centrado en la zona libre, un poco por encima del centro como antes
        float startY = availTop + Math.max(0.0F, (avail - contentH * fit) * 0.42F);
        float cx = screenWidth / 2.0F;
        poseStack.pushPose();
        poseStack.translate(cx, startY, 0);
        poseStack.scale(fit, fit, 1.0F);
        poseStack.translate(-cx, 0, 0);
        // A partir de aquí y = 0 es la parte de arriba del bloque

        int y0 = 0;
        if (image != null) {
            // Imagen centrada encima del título, con marco dorado; entra con un pequeño zoom
            int top = y0;
            int left = (screenWidth - dw) / 2;
            float zoom = cardPhase == 1 ? 0.92F + 0.08F * alpha : 1.0F;
            poseStack.pushPose();
            poseStack.translate(cx, top + dh / 2.0F, 0);
            poseStack.scale(zoom, zoom, 1.0F);
            poseStack.translate(-cx, -(top + dh / 2.0F), 0);
            int frameA = (int) (alpha * 0xB0) << 24;
            GuiComponent.fill(poseStack, left - 4, top - 4, left + dw + 4, top + dh + 4, frameA);
            int border = Math.max(4, (int) (alpha * 255)) << 24 | 0xC9A227;
            GuiComponent.fill(poseStack, left - 4, top - 4, left + dw + 4, top - 3, border);
            GuiComponent.fill(poseStack, left - 4, top + dh + 3, left + dw + 4, top + dh + 4, border);
            GuiComponent.fill(poseStack, left - 4, top - 3, left - 3, top + dh + 3, border);
            GuiComponent.fill(poseStack, left + dw + 3, top - 3, left + dw + 4, top + dh + 3, border);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, new ResourceLocation(BteMobsMod.MODID, "textures/gui/guide/" + imageKey + ".png"));
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
            GuiComponent.blit(poseStack, left, top, dw, dh, 0, 0, image[0], image[1], image[0], image[1]);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }

        // Título grande
        int centerY = imageBlock + titleH;
        poseStack.pushPose();
        poseStack.translate(cx, centerY, 0);
        poseStack.scale(titleScale, titleScale, 1.0F);
        font.drawShadow(poseStack, title, -font.width(title) / 2.0F, -font.lineHeight, 0xFFD700 | a);
        poseStack.popPose();

        // Subtítulo partido en líneas para que nunca se salga de la pantalla
        poseStack.pushPose();
        poseStack.translate(cx, centerY + 8, 0);
        poseStack.scale(subScale, subScale, 1.0F);
        int y = 0;
        for (FormattedCharSequence line : lines) {
            font.drawShadow(poseStack, line, -font.width(line) / 2.0F, y, 0xFFFFFF | a);
            y += font.lineHeight + 1;
        }
        poseStack.popPose();

        // Debajo: tecla para continuar (late suavemente cuando ya se puede pulsar) y cómo saltar el tutorial
        int hintY = centerY + 8 + subH + 14;
        boolean ready = cardPhase == 2 && phaseTick >= MIN_STAY;
        float blink = ready ? 0.6F + 0.4F * (0.5F + 0.5F * Mth.sin((mc.player.tickCount + partialTick) * 0.2F)) : 0.35F;
        int ha = Math.max(4, (int) (alpha * blink * 255)) << 24;
        Component cont = Component.translatable("gui.bte_mobs.welcome.continue", mc.options.keyAttack.getTranslatedKeyMessage());
        font.drawShadow(poseStack, cont, (screenWidth - font.width(cont)) / 2.0F, hintY, 0xFFD700 | ha);
        if (guideNpc != null) {
            // Guía de un NPC (también al volver a verla): Esc la salta
            int sa = Math.max(4, (int) (alpha * 0.75F * 255)) << 24;
            Component skip = Component.translatable("gui.bte_mobs.tutorial.skip_hint", Component.literal("Esc"), guideName(guideNpc));
            font.drawShadow(poseStack, skip, (screenWidth - font.width(skip)) / 2.0F, hintY + 12, 0xCCCCCC | sa);
        } else if (active) {
            int sa = Math.max(4, (int) (alpha * 0.6F * 255)) << 24;
            Component skip = Component.translatable("gui.bte_mobs.welcome.skip_hint", SKIP_KEY.getTranslatedKeyMessage());
            font.drawShadow(poseStack, skip, (screenWidth - font.width(skip)) / 2.0F, hintY + 12, 0xAAAAAA | sa);
        }
        poseStack.popPose();
        RenderSystem.disableBlend();
    }
}
