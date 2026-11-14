package fr.shoqapik.btemobs.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import fr.shoqapik.btemobs.BteMobsMod;
import fr.shoqapik.btemobs.button.CustomButton;
import fr.shoqapik.btemobs.capability.QuestStateData;
import fr.shoqapik.btemobs.capability.RecipeCapability;
import fr.shoqapik.btemobs.capability.StatTaskData;
import fr.shoqapik.btemobs.capability.UnlockState;
import fr.shoqapik.btemobs.client.widget.ButtonReward;
import fr.shoqapik.btemobs.client.widget.ButtonTask;
import fr.shoqapik.btemobs.entity.BteNpcType;
import fr.shoqapik.btemobs.packets.QuestActionPacket;
import fr.shoqapik.btemobs.quest.Quest;
import fr.shoqapik.btemobs.quest.RewardData;
import fr.shoqapik.btemobs.quest.TaskData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class QuestScreen extends Screen {

    public static final ResourceLocation DIALOGS_LOCATION = new ResourceLocation(BteMobsMod.MODID, "textures/gui/default.png");
    private static final ResourceLocation GUI_BARS_LOCATION = new ResourceLocation(BteMobsMod.MODID,"textures/gui/bars.png");

    // Medidas de las interfaces extendidas de cada NPC (textures/gui/dialogs/<npc>_tdialogo_extendido.png)
    protected int imageWidth = 265;
    protected int imageHeight = 196;
    /** Alto que tenía la interfaz antigua: el panel crece hacia arriba para que su parte de abajo no se mueva. */
    private static final int OLD_IMAGE_HEIGHT = 168;
    // Desplazamiento vertical de la cabecera (Easy/Overworld, Rewards, Task, items y barras). Positivo = más abajo.
    private static final int HEADER_OFFSET_Y = 0;
    // Columnas Rewards y Task: la etiqueta de cada una se centra en su mitad del panel
    // y los iconos se alinean a la izquierda con el borde izquierdo de la etiqueta.
    // Estos valores mueven la columna entera (etiqueta + iconos + barras). Positivo = más a la derecha.
    private static final int REWARDS_OFFSET_X = 0;
    private static final int TASK_OFFSET_X = 0;
    // Medidas de los elementos de las columnas
    private static final int LABEL_WIDTH = 73;       // ancho de label_rewards.png / label_task.png
    private static final int SLOT_SIZE = 20;         // tamaño del botón de cada item (el item de 16x16 va centrado dentro)
    private static final int REWARD_SPACING = 22;    // distancia entre recompensas
    private static final int TASK_SPACING = 26;      // distancia entre tareas (en fila, como las recompensas)
    // Debajo de cada botón: el contador (0/4) a escala 0.5.
    private static final int TASK_COUNT_OFFSET_Y = 1;   // hueco entre el botón y el contador
    private static final int TASK_COUNT_HEIGHT = 6;     // alto total bajo el botón
    // Separación vertical extra entre las etiquetas Rewards/Task y sus iconos. Positivo = iconos más abajo.
    private static final int REWARDS_ITEMS_GAP_Y = 2;
    private static final int TASK_ITEMS_GAP_Y = 2;
    private static final int TASK_BAR_GAP = 4;       // hueco entre icono y barra
    private static final int TASK_BAR_WIDTH = 58;    // ancho de la barra (115 px de textura a escala 0.5)
    // Desplazamiento propio de las etiquetas Easy/Overworld (independiente de HEADER_OFFSET_Y y de las columnas).
    private static final int LABELS_OFFSET_X = 10;
    private static final int LABELS_OFFSET_Y = 0;
    // Desplazamiento vertical del botón Quest Incomplete/Complete. Positivo = más abajo.
    private static final int QUEST_BUTTON_OFFSET_Y = 8;
    // Desplazamiento horizontal de la descripción de la quest. Positivo = más a la derecha.
    private static final int DESCRIPTION_OFFSET_X = 2;
    // Desplazamiento vertical de la descripción. Negativo = más arriba.
    private static final int DESCRIPTION_OFFSET_Y = -14;
    // Margen entre el final del texto de la descripción y el borde derecho del panel.
    // Menos margen = líneas más largas.
    private static final int DESCRIPTION_RIGHT_MARGIN = 21;
    // ---- Scroll de la descripción ----
    // Alto de cada línea de la descripción.
    private static final int DESCRIPTION_LINE_HEIGHT = 11;
    // Hueco entre el final de la descripción y el botón Misión incompleta. Positivo = la descripción acaba antes.
    private static final int DESCRIPTION_BOTTOM_GAP = 2;
    // Barra de scroll: a la derecha del texto, en el margen. Positivo = más a la derecha.
    private static final int DESCRIPTION_SCROLLBAR_OFFSET_X = 2;
    private static final int DESCRIPTION_SCROLLBAR_WIDTH = 5;
    // Alto mínimo de la parte que se arrastra.
    private static final int DESCRIPTION_SCROLLBAR_MIN_THUMB = 10;
    /** Primera línea visible de la descripción. */
    private int descScroll = 0;
    private int descMaxScroll = 0;
    /** Quest de la que es el scroll guardado; al cambiar de quest vuelve arriba. */
    private ResourceLocation descQuestId = null;
    /** Zona de la descripción (texto + barra) en pantalla, para la rueda del ratón. */
    private int descBoxLeft, descBoxTop, descBoxRight, descBoxBottom;
    /** Barra de scroll en pantalla (alto total y de la parte que se arrastra). */
    private int descBarX, descBarY, descBarHeight, descThumbHeight;
    private boolean draggingDescBar = false;
    protected int leftPos;
    // ---- Colocacion del conjunto lista de quests + panel, centrado en pantalla con cualquier escala ----
    // Antes la lista y el panel colgaban de width/8 y del borde de abajo, asi que se descentraban al cambiar la
    // escala de la interfaz o el tamano de la ventana.
    private static final int QUEST_LIST_WIDTH = 100;
    /** Hueco entre la lista de quests y el panel. */
    private static final int LIST_PANEL_GAP = 12;
    /** La flecha de subir queda encima de la lista. */
    private static final int UP_ARROW_SPACE = 18;
    private static final int ARROW_HEIGHT = 16;
    /** Margen minimo con los bordes de la pantalla. */
    private static final int SCREEN_MARGIN = 2;

    private int layoutWidth() { return QUEST_LIST_WIDTH + LIST_PANEL_GAP + imageWidth; }
    private int layoutHeight() {
        return UP_ARROW_SPACE + Math.max(imageHeight, VISIBLE_QUESTS * QUEST_BUTTON_SPACING + ARROW_HEIGHT);
    }
    /** Borde izquierdo de la lista de quests. */
    private int listLeft() { return Math.max(SCREEN_MARGIN, (this.width - layoutWidth()) / 2); }
    /** Parte de arriba del panel de la quest (y de la primera quest de la lista). */
    private int panelTop() { return Math.max(SCREEN_MARGIN, (this.height - layoutHeight()) / 2) + UP_ARROW_SPACE; }
    private int panelLeft() { return listLeft() + QUEST_LIST_WIDTH + LIST_PANEL_GAP; }
    /** Las flechas de scroll, centradas sobre la lista. */
    private int arrowsLeft() { return listLeft() + (QUEST_LIST_WIDTH - 14) / 2; }

    /** Borde derecho del panel de la quest abierta, o -1 si no hay ninguna (para colocar las guías del tutorial). */
    public int guidePanelRight() {
        return this.currentQuest == null ? -1 : panelLeft() + imageWidth;
    }

    // ---- Distribución dentro de la interfaz extendida (coordenadas relativas a la esquina del panel) ----
    // Zona útil de las texturas: x 10..253, y 8..189; el letrero con el nombre ocupa hasta x≈106, y≈26.
    /** Bordes izquierdo y derecho del contenido (dentro del marco). */
    private static final int CONTENT_LEFT = 16;
    private static final int CONTENT_RIGHT = 248;
    /** Borde derecho de la fila Dificultad / Dimensión (pegada al marco). */
    private static final int HEADER_RIGHT = 232;
    /** Las etiquetas de dificultad y de dimensión encajan por su lado inclinado: la de dimensión empieza 48 px después. */
    private static final int HEADER_LABELS_JOIN = 48;
    /**
     * Fila de Dificultad / Dimensión: arriba a la derecha, sin tocar el marco. Cada interfaz tiene la parte de arriba
     * distinta (la cuerda de Antonio y las nubes de Oriana bajan más), así que se mide por NPC.
     */
    private int headerRowY() {
        if (this.currentQuest == null) return 11;
        return switch (this.currentQuest.getEntityType().name()) {
            case "DRUID" -> 23;
            case "EXPLORER" -> 18;
            default -> 11;
        };
    }
    /** Fila de las etiquetas Rewards / Task: por debajo del letrero del nombre y de la fila de Dificultad / Dimensión. */
    private int columnsLabelY() { return Math.max(32, headerRowY() + 13 + 2); }
    /** Separación entre los iconos (recompensas y tareas) y la descripción. */
    private static final int DESCRIPTION_GAP = 8;
    /** Botón Quest Incomplete/Complete y casilla Track: abajo, dentro del marco. */
    private static final int BOTTOM_ROW_Y = 166;
    private static final int STATE_BUTTON_X = 22;
    private static final int STATE_BUTTON_WIDTH = 150;
    /** Lista de quests de la izquierda: 8 botones, que ocupan el alto del panel (8 x 25 = 200). */
    private static final int VISIBLE_QUESTS = 8;
    private static final int QUEST_BUTTON_SPACING = 25;
    private int rewardsCenterX(int panelX) { return panelX + imageWidth / 4 + REWARDS_OFFSET_X; }
    private int taskCenterX(int panelX) { return panelX + imageWidth * 3 / 4 + TASK_OFFSET_X; }
    /** Recompensas pegadas a la izquierda del panel (dentro del marco). */
    private int rewardsLeftX(int panelX) { return panelX + CONTENT_LEFT + REWARDS_OFFSET_X; }
    /** Tareas pegadas a la derecha: la barra de progreso (lo más ancho de la columna) termina en el borde del contenido. */
    private int taskLeftX(int panelX) { return panelX + CONTENT_RIGHT - (SLOT_SIZE + TASK_BAR_GAP + TASK_BAR_WIDTH) + TASK_OFFSET_X; }
    protected int topPos;
    protected Button up;
    protected Button down;
    protected int scrolledY=0;

    /** Lo más abajo que se puede bajar la lista: la última quest queda en el último botón visible. */
    private int maxScroll() { return Math.max(0, this.quests.size() - VISIBLE_QUESTS); }
    private int entityId;
    private BteNpcType bteNpcType;
    /** Abierta desde el inventario (QuestLogScreen): solo consulta, no se puede reclamar. */
    private boolean readOnly = false;
    @Nullable
    private net.minecraft.client.gui.screens.Screen parent;
    private Map<Quest, QuestStateData> quests;
    private Quest currentQuest =null;
    private List<Button> buttons = new ArrayList<>();
    private List<ButtonReward> slotRewards= new ArrayList<>();
    private List<ButtonTask> slotTask= new ArrayList<>();

    private Button stateQuest;
    /** Casilla "Seguir": muestra la quest en el panel de seguimiento (QuestTracker). */
    private Button trackBox;
    private static final ResourceLocation CHECKBOX = new ResourceLocation("textures/gui/checkbox.png");
    private boolean isComplete;
    private boolean isReclaim;
    private boolean dirty = false;
    public float[][] colors = new float[][]{
            {1.0f,0.0f,0.0f,1.0F},
            {0.0F,1.0F,0.0F,1.0F},   // lista para reclamar
            {0.6F,0.6F,0.6F,1.0F}    // ya reclamada
    };

    /** Texto del botón de estado según la quest seleccionada (claves en los archivos lang). */
    private Component questStateMessage() {
        if (this.isReclaim && canReclaimAgain()) {
            return Component.translatable("gui.bte_mobs.quest.reclaim_again", this.currentQuest.getReclaim().count);
        }
        if (this.isReclaim) return Component.translatable("gui.bte_mobs.quest.completed");
        if (this.readOnly && this.isComplete) return Component.translatable("gui.bte_mobs.quest.claim_at",
                Component.translatable("entity.bte_mobs." + bteNpcType.name().toLowerCase(Locale.ROOT)));
        if (this.isComplete) return Component.translatable("gui.bte_mobs.quest.claim");
        return Component.translatable("gui.bte_mobs.quest.incomplete");
    }
    /** Icono del coste para volver a pedir las recompensas (vacío si no se puede). */
    private ItemStack reclaimCostStack() {
        if (!canReclaimAgain()) return ItemStack.EMPTY;
        ResourceLocation id = ResourceLocation.tryParse(this.currentQuest.getReclaim().itemId);
        if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) return ItemStack.EMPTY;
        return new ItemStack(ForgeRegistries.ITEMS.getValue(id), this.currentQuest.getReclaim().count);
    }

    /** Quest ya reclamada cuyas recompensas se pueden pedir otra vez pagando (no desde el libro de quests). */
    private boolean canReclaimAgain() {
        return !this.readOnly && this.isReclaim && this.currentQuest != null && this.currentQuest.getReclaim() != null;
    }

    public QuestScreen(int entityId, BteNpcType bteNpcType, Map<Quest, QuestStateData> quests) {
        super(Component.literal(bteNpcType.name().toLowerCase(Locale.ROOT)));
        this.entityId = entityId;
        this.bteNpcType = bteNpcType;
        this.quests = quests;

    }

    /** Quest que hay que dejar seleccionada (y a la vista) al abrir la pantalla; ver focusQuest. */
    @Nullable
    private ResourceLocation focusQuestId;

    /**
     * Abre la pantalla con esta quest ya seleccionada y la lista desplazada hasta ella (p. ej. desde una receta
     * bloqueada de EnderEyesGUI). Se selecciona aunque esté bloqueada, para poder ver qué pide.
     */
    public QuestScreen focusQuest(@Nullable ResourceLocation questId) {
        this.focusQuestId = questId;
        return this;
    }

    /** Solo consulta (botón de quests del inventario): mismas quests, pero sin poder reclamarlas. */
    public QuestScreen(BteNpcType bteNpcType, @Nullable net.minecraft.client.gui.screens.Screen parent) {
        this(-1, bteNpcType, new java.util.HashMap<>());
        this.readOnly = true;
        this.parent = parent;
    }

    @Override
    public void onClose() {
        if (this.parent != null) {
            this.minecraft.setScreen(this.parent);
        } else {
            super.onClose();
        }
    }

    @Override
    protected void init() {
        super.init();
        this.buttons.clear();
        this.clearWidgets();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - 80) / 2;

        quests = ((Map<Quest,QuestStateData>)RecipeCapability.get(minecraft.player).quests.get(bteNpcType));
        if (quests == null) quests = new java.util.HashMap<>(); // aún no ha llegado la sincronización del servidor
        List<Map.Entry<Quest, QuestStateData>> sortedQuests = new ArrayList<>(this.quests.entrySet());
        sortedQuests.sort(QUEST_ORDER);
        for (Map.Entry<Quest,QuestStateData> rumor : sortedQuests) {
            String id = rumor.getKey().getPriorityQuest() == Quest.PriorityQuest.MAIN_QUEST ? "background_main.png" : "background.png" ;
            ResourceLocation backgroundTexture = new ResourceLocation(BteMobsMod.MODID, String.format("textures/gui/buttons/%s/%s", bteNpcType.name().toLowerCase(Locale.ROOT),id));

            boolean isUnlock = (rumor.getValue().unlockStates.isEmpty() || rumor.getValue().unlockStates.stream().allMatch(e->e.unlock));

            String translatedTitle = QuestTexts.title(rumor.getKey());

            float[] color = rumor.getValue().isReclaim ? new float[]{0,1.0F,0,1.0F} : new float[]{1.0F,1.0F,1.0f,1.0f};
            CustomButton button = new CustomButton(backgroundTexture, null , 0, 0, 100, 20,color, Component.literal(translatedTitle),List.of(Component.literal(QuestTexts.tooltip(rumor.getKey()))),
                    (p_95981_) -> {
                        if(isUnlock){
                            buttons.forEach(button1 -> ((CustomButton)button1).isSelect = false);
                            this.currentQuest = rumor.getKey();
                            refreshButton();
                            ((CustomButton)p_95981_).isSelect=true;
                        }
                    });

            button.setIsLock(!isUnlock);
            button.deferTooltip = true;
            if (!isUnlock) button.listComponents = QuestTexts.lockedTooltip(rumor.getValue());
            // Lista para completar: chispas doradas sobre el botón
            button.readyGlow = isUnlock && rumor.getValue().isComplete && !rumor.getValue().isReclaim;
            buttons.add(this.addRenderableWidget(button));
        }


        this.up = new ImageButton(arrowsLeft(), panelTop() - UP_ARROW_SPACE,14,16,0,0,0,
                new ResourceLocation(BteMobsMod.MODID,"textures/gui/buttons/explorer/up.png"),14,16,(p)->{
            scrolledY = Math.max(0,scrolledY-1);
            this.layoutButtons();
        });

        this.down = new ImageButton(arrowsLeft(), panelTop() + VISIBLE_QUESTS * QUEST_BUTTON_SPACING,14,16,0,0,0,
                new ResourceLocation(BteMobsMod.MODID,"textures/gui/buttons/explorer/down.png"),14,16,(p)->{
            scrolledY=Math.min(maxScroll(),this.scrolledY+1);
            this.layoutButtons();
        });
        this.stateQuest = this.addRenderableWidget(new Button(panelLeft() + STATE_BUTTON_X, panelTop() + BOTTOM_ROW_Y, STATE_BUTTON_WIDTH, 20,Component.translatable("gui.bte_mobs.quest.incomplete"),(p)->{
            refreshButton();
            if (!this.readOnly && this.isComplete && !this.isReclaim){
                BteMobsMod.sendToServer(new QuestActionPacket(currentQuest,0,minecraft.player.getId()));
                stateQuest.active = false;
                this.dirty = true;
            } else if (canReclaimAgain()) {
                // Pedir otra vez las recompensas (p. ej. otro mapa) pagando el coste
                BteMobsMod.sendToServer(new QuestActionPacket(currentQuest,2,minecraft.player.getId()));
            }
        }){
            @Override
            public void renderButton(PoseStack p_93676_, int p_93677_, int p_93678_, float p_93679_) {
                Minecraft minecraft = Minecraft.getInstance();
                Font font = minecraft.font;
                RenderSystem.setShader(GameRenderer::getPositionTexShader);
                RenderSystem.setShaderTexture(0, WIDGETS_LOCATION);
                int index = isComplete ? 1 : 0 ;
                if (isReclaim){
                    index = canReclaimAgain() ? 1 : 2;
                }
                // El texto se actualiza en cada frame para que siempre coincida con el estado
                this.setMessage(questStateMessage());
                float r = colors[index][0];
                float g = colors[index][1];
                float b = colors[index][2];
                float a = colors[index][3];
                RenderSystem.setShaderColor(r, g, b, a);
                int i = this.getYImage(this.isHoveredOrFocused());
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.enableDepthTest();
                this.blit(p_93676_, this.x, this.y, 0, 46 + i * 20, this.width / 2, this.height);
                this.blit(p_93676_, this.x + this.width / 2, this.y, 200 - this.width / 2, 46 + i * 20, this.width / 2, this.height);
                this.renderBg(p_93676_, minecraft, p_93677_, p_93678_);
                int j = getFGColor();
                ItemStack costIcon = reclaimCostStack();
                if (costIcon.isEmpty()) {
                    drawCenteredString(p_93676_, font, this.getMessage(), this.x + this.width / 2, this.y + (this.height - 8) / 2, j | Mth.ceil(this.alpha * 255.0F) << 24);
                } else {
                    // "Pedir otra vez (1x)" + icono del coste a la derecha; el nombre del coste va en el tooltip
                    drawCenteredString(p_93676_, font, this.getMessage(), this.x + (this.width - 18) / 2, this.y + (this.height - 8) / 2, j | Mth.ceil(this.alpha * 255.0F) << 24);
                    minecraft.getItemRenderer().renderAndDecorateFakeItem(costIcon, this.x + this.width - 20, this.y + 2);
                    if (this.isHovered) {
                        // Partido en varias líneas para que no se salga de la pantalla
                        QuestScreen.this.renderTooltip(p_93676_, font.split(Component.translatable("gui.bte_mobs.quest.reclaim_tooltip",
                                currentQuest.getReclaim().count, costIcon.getHoverName()), 150), p_93677_, p_93678_);
                    }
                }
                // Quest lista para completar (aquí o con el NPC): chispas doradas sobre el botón
                if (isComplete && !isReclaim) ReadyGlow.render(p_93676_, this, this.x, this.y, this.width, this.height);
            }
        });
        this.trackBox = this.addRenderableWidget(new Button(this.stateQuest.x + this.stateQuest.getWidth() + 6, this.stateQuest.y, 20, 20,
                Component.translatable("gui.bte_mobs.tracker.track"), b -> {
            if (currentQuest == null) return;
            fr.shoqapik.btemobs.client.QuestTracker.ToggleResult result = fr.shoqapik.btemobs.client.QuestTracker.toggle(currentQuest);
            if (result == fr.shoqapik.btemobs.client.QuestTracker.ToggleResult.LIMIT && minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.translatable("gui.bte_mobs.tracker.limit",
                        fr.shoqapik.btemobs.client.QuestTracker.max()).withStyle(net.minecraft.ChatFormatting.RED), true);
            }
        }, (button, poseStack, mouseX, mouseY) -> renderTooltip(poseStack,
                Component.translatable("gui.bte_mobs.tracker.track_tooltip",
                        fr.shoqapik.btemobs.client.QuestTracker.count(), fr.shoqapik.btemobs.client.QuestTracker.max()), mouseX, mouseY)) {
            @Override
            public void renderButton(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
                RenderSystem.setShader(GameRenderer::getPositionTexShader);
                RenderSystem.setShaderTexture(0, CHECKBOX);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                boolean tracked = fr.shoqapik.btemobs.client.QuestTracker.isTracked(currentQuest);
                // checkbox.png: u = resaltado (ratón encima), v = marcado
                GuiComponent.blit(poseStack, this.x, this.y, this.isHovered ? 20.0F : 0.0F, tracked ? 20.0F : 0.0F, 20, 20, 64, 64);
                drawString(poseStack, font, this.getMessage(), this.x + 24, this.y + (this.height - 8) / 2, 0xE0E0E0);
                if (this.isHovered) this.renderToolTip(poseStack, mouseX, mouseY);
            }
        });
        this.addRenderableWidget(this.up);
        this.addRenderableWidget(this.down);
        if (this.focusQuestId != null) {
            for (int i = 0; i < sortedQuests.size() && i < buttons.size(); i++) {
                if (!this.focusQuestId.equals(sortedQuests.get(i).getKey().getId())) continue;
                this.currentQuest = sortedQuests.get(i).getKey();
                for (Button b : buttons) ((CustomButton) b).isSelect = false;
                ((CustomButton) buttons.get(i)).isSelect = true;
                // Que quede a la vista, hacia la mitad de la lista (layoutButtons lo ajusta a los límites)
                this.scrolledY = Math.max(0, i - VISIBLE_QUESTS / 2);
                refreshButton();
                break;
            }
            this.focusQuestId = null;
        }
        this.layoutButtons();
        this.stateQuest.visible = false;
        this.trackBox.visible = false;
        if (this.currentQuest!=null){
            this.refreshButton();
        }
        BteMobsMod.sendToServer(new QuestActionPacket(currentQuest,1,minecraft.player.getId()));

    }

    @Override
    public void renderComponentTooltip(PoseStack poseStack, List<? extends FormattedText> tooltips, int mouseX, int mouseY, @Nullable Font font) {
        super.renderComponentTooltip(poseStack,List.of(Component.literal("Lore")), mouseX, mouseY, font);
    }

    public void refreshButton(){
        slotRewards.clear();
        slotTask.clear();
        int i = 0;
        int x = panelLeft();
        int y = panelTop();
        // Las tareas empiezan alineadas con la etiqueta Task; si son muchas (4 o más) y la última se saldría del
        // contenido, la fila entera se desplaza a la izquierda para terminar en el borde derecho.
        List<StatTaskData> taskList = this.quests.get(this.currentQuest).statTaskData;
        int tasksStartX = Math.min(taskLeftX(x), x + CONTENT_RIGHT - SLOT_SIZE - TASK_SPACING * Math.max(0, taskList.size() - 1));
        for (StatTaskData data : taskList){
            ButtonTask buttonReward = new ButtonTask(tasksStartX + TASK_SPACING * i, y + columnsLabelY() + 13 + HEADER_OFFSET_Y + TASK_ITEMS_GAP_Y, SLOT_SIZE, SLOT_SIZE, data, minecraft);
            buttonReward.displayDescription = QuestTexts.task(this.currentQuest, i, data.description);
            slotTask.add(buttonReward);
            i++;
        }
        i = 0;
        int rewardsStartX = rewardsLeftX(x);
        // Una misma receta/tag en varias recompensas (p. ej. blacksmith y blacksmith_upgrade) se muestra una sola vez
        java.util.Set<String> shownRecipes = new java.util.HashSet<>();
        for (RewardData data : this.currentQuest.getRewards()){
            if (data.type == RewardData.Type.UNLOCK_RECIPE && !shownRecipes.add(data.getObjectId())) continue;
            ButtonReward buttonReward = new ButtonReward(rewardsStartX + REWARD_SPACING * i, y + columnsLabelY() + 13 + HEADER_OFFSET_Y + REWARDS_ITEMS_GAP_Y, SLOT_SIZE, SLOT_SIZE, data, minecraft);
            slotRewards.add(buttonReward);
            i++;
        }
        // Un mismo item desbloqueado por varias recompensas de recetas solo se muestra en la última (la de más a la
        // derecha). Si una recompensa se queda sin items, se quita y las demás se recolocan.
        java.util.Set<net.minecraft.world.item.Item> shownLater = new java.util.HashSet<>();
        for (int r = slotRewards.size() - 1; r >= 0; r--) {
            ButtonReward reward = slotRewards.get(r);
            if (!reward.isRecipeReward()) continue;
            boolean hadItems = !reward.getRecipeItems().isEmpty();
            reward.excludeRecipeItems(shownLater);
            if (hadItems && reward.getRecipeItems().isEmpty()) { slotRewards.remove(r); continue; }
            reward.getRecipeItems().forEach(stack -> shownLater.add(stack.getItem()));
        }
        for (int r = 0; r < slotRewards.size(); r++) slotRewards.get(r).x = rewardsStartX + REWARD_SPACING * r;
        if (currentQuest!=null && minecraft.player!=null){
            isComplete = RecipeCapability.get(minecraft.player).getQuestComplete(currentQuest);
            isReclaim = RecipeCapability.get(minecraft.player).getQuestReclaim(currentQuest);
            stateQuest.visible = true;
            stateQuest.active = !readOnly && (!isReclaim || canReclaimAgain());
            trackBox.visible = !isReclaim;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft.player == null || currentQuest == null)
            return;

        Map<Quest, QuestStateData> npcQuests = (Map<Quest, QuestStateData>) RecipeCapability.get(minecraft.player).quests.get(bteNpcType);
        if (npcQuests == null) return;
        QuestStateData state = npcQuests.get(currentQuest);

        if (state == null)
            return;

        boolean newComplete = state.isComplete;
        boolean newReclaim = state.isReclaim;

        if (newComplete != this.isComplete || newReclaim != this.isReclaim) {

            this.isComplete = newComplete;
            this.isReclaim = newReclaim;

            refreshButton();

            this.quests = npcQuests;

            List<Map.Entry<Quest, QuestStateData>> sortedQuests = new ArrayList<>(this.quests.entrySet());
            sortedQuests.sort(QUEST_ORDER);

            buttons.forEach(this::removeWidget);
            buttons.clear();

            for (Map.Entry<Quest, QuestStateData> entry : sortedQuests) {
                String id = entry.getKey().getPriorityQuest() == Quest.PriorityQuest.MAIN_QUEST ? "background_main.png" : "background.png" ;
                ResourceLocation backgroundTexture = new ResourceLocation(BteMobsMod.MODID, String.format("textures/gui/buttons/%s/%s", bteNpcType.name().toLowerCase(Locale.ROOT),id));

                boolean isUnlock = (entry.getValue().unlockStates.isEmpty() || entry.getValue().unlockStates.stream().allMatch(e->e.unlock));

                String translatedTitle = QuestTexts.title(entry.getKey());

                float[] color = entry.getValue().isReclaim ? new float[]{0,1.0F,0,1.0F} : new float[]{1.0F,1.0F,1.0f,1.0f};
                CustomButton button = new CustomButton(backgroundTexture, null , 0, 0, 100, 20,color, Component.literal(translatedTitle),List.of(Component.literal(QuestTexts.tooltip(entry.getKey()))),
                        (p_95981_) -> {
                            if(isUnlock){
                                buttons.forEach(button1 -> ((CustomButton)button1).isSelect = false);
                                this.currentQuest = entry.getKey();
                                refreshButton();
                                ((CustomButton)p_95981_).isSelect=true;
                            }
                        });

                button.setIsLock(!isUnlock);
                button.deferTooltip = true;
                if (!isUnlock) button.listComponents = QuestTexts.lockedTooltip(entry.getValue());
                // Lista para completar: chispas doradas sobre el botón
                button.readyGlow = isUnlock && entry.getValue().isComplete && !entry.getValue().isReclaim;
                if (entry.getValue().isComplete && !entry.getValue().isReclaim){
                    button.isSelect = true;
                }
                buttons.add(this.addRenderableWidget(button));
            }

            layoutButtons();
        }
    }

    /**
     * Orden de la lista: primero por estado (para reclamar, disponibles, bloqueadas, completadas) y, dentro de cada
     * estado, por el campo "order" del JSON de la quest (progresión). A igualdad, por título.
     */
    private final Comparator<Map.Entry<Quest, QuestStateData>> QUEST_ORDER =
            Comparator.<Map.Entry<Quest, QuestStateData>>comparingInt(entry -> getQuestOrder(entry.getValue()))
                    .thenComparingInt(entry -> entry.getKey().getOrder())
                    .thenComparing(entry -> QuestTexts.title(entry.getKey()));

    private int getQuestOrder(QuestStateData state) {
        boolean unlock = state.unlockStates.stream().allMatch((unlockData)->unlockData.unlock);

        if (!state.unlockStates.isEmpty() && !unlock){
            return 1;
        }
        if (state.isComplete && !state.isReclaim) {
            return -1;
        }

        if (!state.isComplete) {
            return 0;
        }
        return 2;
    }
    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        if (this.readOnly) {
            Component header = Component.translatable("gui.bte_mobs.quest_log.npc_title",
                    Component.translatable("entity.bte_mobs." + bteNpcType.name().toLowerCase(Locale.ROOT)));
            drawCenteredString(poseStack, this.font, header, this.width / 2, 8, 0xFFD700);
        }
        if(this.currentQuest !=null){
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, new ResourceLocation(BteMobsMod.MODID, "textures/gui/dialogs/"+this.currentQuest.getEntityType().name().toLowerCase()+"_tdialogo_extendido.png"));

            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();

            int x = panelLeft();
            int y = panelTop();

            GuiComponent.blit(poseStack, x, y, 0, 0, imageWidth, imageHeight, 512, 512);

            String translatedDesc = QuestTexts.description(this.currentQuest);
            String difficulty = currentQuest.getDifficult().name();
            int textWidth = this.font.width(difficulty);
            int left = x + 70 ;
            int top = y + 12 ;
            int right = left + textWidth + 10 ;
            int bottom = top + this.font.lineHeight + 2;
            int descLeft = 12 + DESCRIPTION_OFFSET_X;
            int itemsBottom = y + columnsLabelY() + 13 + HEADER_OFFSET_Y + Math.max(REWARDS_ITEMS_GAP_Y + SLOT_SIZE,
                    TASK_ITEMS_GAP_Y + SLOT_SIZE + (slotTask.isEmpty() ? 0 : TASK_COUNT_HEIGHT));
            int descY = itemsBottom + DESCRIPTION_GAP + DESCRIPTION_OFFSET_Y + 8;
            renderDescription(poseStack, translatedDesc, x + descLeft, descY, imageWidth - descLeft - DESCRIPTION_RIGHT_MARGIN,
                    y + BOTTOM_ROW_Y - DESCRIPTION_BOTTOM_GAP, mouseX, mouseY);
            poseStack.pushPose();
            renderLabel(poseStack, x + HEADER_RIGHT - 77 - HEADER_LABELS_JOIN + LABELS_OFFSET_X, y + headerRowY() + LABELS_OFFSET_Y, new ResourceLocation(BteMobsMod.MODID, "textures/gui/widget/label_dif_"+difficulty.toLowerCase()+".png"), 56);
            poseStack.popPose();

            poseStack.pushPose();
            renderLabel(poseStack, x + HEADER_RIGHT - 77 + LABELS_OFFSET_X, y + headerRowY() + LABELS_OFFSET_Y, new ResourceLocation(BteMobsMod.MODID,"textures/gui/widget/label_world_"+this.currentQuest.getDimension().name().toLowerCase()+".png"), 77);
            poseStack.popPose();
            poseStack.pushPose();

            int left1 = x + 70;
            int top1 = y + 12;
            int right1 = left;
            int bottom1 = top + this.font.lineHeight + 2;
            fill(poseStack, left1, top1, right1, bottom1, 0x4FFF0000);
            poseStack.popPose();
            poseStack.pushPose();
            renderLabel(poseStack, taskLeftX(x), y + columnsLabelY() + HEADER_OFFSET_Y, new ResourceLocation(BteMobsMod.MODID, "textures/gui/widget/label_task.png"));
            for (ButtonTask buttonTask : slotTask){
                buttonTask.render(poseStack,mouseX,mouseY,partialTick);
                // Contador (0/4) centrado debajo del botón, a escala 0.5
                String count = buttonTask.data.count + "/" + buttonTask.data.maxCount;
                poseStack.pushPose();
                poseStack.translate(buttonTask.x + SLOT_SIZE / 2.0F - this.font.width(count) / 4.0F, buttonTask.y + SLOT_SIZE + TASK_COUNT_OFFSET_Y, 0.0D);
                poseStack.scale(0.5F, 0.5F, 0.5F);
                this.font.draw(poseStack, count, 0, 0, 16777215);
                poseStack.popPose();
            }

            poseStack.popPose();
            renderLabel(poseStack, rewardsLeftX(x), y + columnsLabelY() + HEADER_OFFSET_Y, new ResourceLocation(BteMobsMod.MODID, "textures/gui/widget/label_rewards.png"));
            poseStack.popPose();

            renderButton(poseStack, mouseX, mouseY, partialTick);

        }
        super.render(poseStack, mouseX, mouseY, partialTick);
        // Tooltip de las quests bloqueadas de la lista (requisitos para desbloquearlas)
        for (Button b : buttons) {
            if (b instanceof CustomButton cb && cb.visible && cb.isLock() && cb.isMouseOver(mouseX, mouseY)
                    && cb.listComponents != null && !cb.listComponents.isEmpty()) {
                this.renderComponentTooltip(poseStack, cb.listComponents, mouseX, mouseY);
                return;
            }
        }
        // Panel de recetas fijado (si está abierto) y tooltips: al final, para que queden por encima de todo
        if (this.currentQuest != null) {
            net.minecraft.client.gui.components.AbstractWidget pinned = getPinnedAnchor();
            if (pinned != null) {
                RecipePanel panel = layoutRecipePanel(pinned);
                renderRecipePanel(poseStack, panel, mouseX, mouseY);
                int row = panel.rowAt(mouseX, mouseY);
                if (row >= 0) {
                    // A la derecha del panel, a la altura de la fila. Sin desplazar la profundidad:
                    // algunos mods dibujan iconos en el tooltip (armadura, etc.) a una z fija y quedarían tapados.
                    int tipX = panel.x + panel.width() - 8;   // renderTooltip suma +12 a la X
                    int tipY = panel.rowY(row) + 12;           // y resta 12 a la Y
                    ItemStack rowStack = panel.items.get(row);
                    java.util.List<Component> lines = new java.util.ArrayList<>(this.getTooltipFromItem(rowStack));
                    if (panel.done != null) {
                        lines.add(panel.isDone(row)
                                ? Component.translatable("gui.bte_mobs.quest.list_done").withStyle(net.minecraft.ChatFormatting.GREEN)
                                : Component.translatable("gui.bte_mobs.quest.list_pending").withStyle(net.minecraft.ChatFormatting.RED));
                    }
                    if (net.minecraftforge.fml.ModList.get().isLoaded("jei")) {
                        lines.add(Component.translatable("gui.bte_mobs.quest.click_jei").withStyle(net.minecraft.ChatFormatting.GRAY));
                    }
                    this.renderTooltip(poseStack, lines, rowStack.getTooltipImage(), tipX, tipY, rowStack);
                    return;
                }
                if (panel.contains(mouseX, mouseY)) return;
            }
            for (ButtonReward reward : slotRewards) {
                if (reward == pinned) continue; // con el panel abierto no hace falta su tooltip
                if (reward.isMouseOver(mouseX, mouseY)) reward.drawTooltip(poseStack, mouseX, mouseY);
            }
            for (ButtonTask task : slotTask) {
                if (task == pinned) continue;
                if (task.isMouseOver(mouseX, mouseY)) task.drawTooltip(poseStack, mouseX, mouseY);
            }
        }
    }

    // ------------------------------------------------------------------ Panel de recetas de una recompensa

    /** Recompensa cuyo panel de recetas está abierto: índice dentro de slotRewards y quest a la que pertenece. */
    private int pinnedRewardIndex = -1;
    private ResourceLocation pinnedQuestId = null;
    /** true si el panel abierto es el de una tarea (lista de items válidos); false si es el de una recompensa. */
    private boolean pinnedIsTask = false;

    private static final int PANEL_ROW_HEIGHT = 18;
    private static final int PANEL_MAX_ROWS = 8;     // filas por columna antes de abrir otra columna
    private static final int PANEL_PADDING = 4;
    // Con más items que esto, el panel se muestra como cuadrícula de iconos (sin nombres; el nombre sale en el tooltip)
    private static final int PANEL_GRID_THRESHOLD = 16;
    private static final int PANEL_GRID_COLUMNS = 9;
    // Profundidad del panel. Los tooltips (vanilla y de mods) se dibujan a z >= 400,
    // así que el panel (fondo, iconos y texto) se queda por debajo de 400 para que siempre lo tapen.
    private static final int PANEL_Z = 200;

    private ButtonReward getPinnedReward() {
        if (pinnedIsTask) return null;
        if (this.currentQuest == null || pinnedQuestId == null || !pinnedQuestId.equals(this.currentQuest.id)) return null;
        if (pinnedRewardIndex < 0 || pinnedRewardIndex >= slotRewards.size()) return null;
        ButtonReward reward = slotRewards.get(pinnedRewardIndex);
        return reward.hasRecipeList() ? reward : null;
    }

    private ButtonTask getPinnedTask() {
        if (!pinnedIsTask) return null;
        if (this.currentQuest == null || pinnedQuestId == null || !pinnedQuestId.equals(this.currentQuest.id)) return null;
        if (pinnedRewardIndex < 0 || pinnedRewardIndex >= slotTask.size()) return null;
        ButtonTask task = slotTask.get(pinnedRewardIndex);
        return task.hasItemList() ? task : null;
    }

    /** Botón (recompensa o tarea) cuyo panel está abierto, o null. */
    private net.minecraft.client.gui.components.AbstractWidget getPinnedAnchor() {
        ButtonReward r = getPinnedReward();
        return r != null ? r : getPinnedTask();
    }

    private void closeRecipePanel() {
        pinnedRewardIndex = -1;
        pinnedQuestId = null;
        pinnedIsTask = false;
    }

    private static class RecipePanel {
        int x, y, colWidth, rows, cols;
        /** Modo cuadrícula: celdas de 18x18 ordenadas por filas, sin nombres. */
        boolean grid;
        java.util.List<ItemStack> items;
        /** Ids ya hechos (se marcan con ✔); null si el panel no lleva marcas (recompensas). */
        java.util.Set<String> done;
        boolean isDone(int i) {
            if (done == null) return false;
            ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(items.get(i).getItem());
            return id != null && done.contains(id.toString());
        }
        int width() { return cols * colWidth + PANEL_PADDING * 2; }
        int height() { return rows * PANEL_ROW_HEIGHT + PANEL_PADDING * 2; }
        boolean contains(double mx, double my) { return mx >= x && my >= y && mx < x + width() && my < y + height(); }
        int rowX(int i) { return x + PANEL_PADDING + (grid ? (i % cols) : (i / rows)) * colWidth; }
        int rowY(int i) { return y + PANEL_PADDING + (grid ? (i / cols) : (i % rows)) * PANEL_ROW_HEIGHT; }
        int rowAt(double mx, double my) {
            for (int i = 0; i < items.size(); i++) {
                int rx = rowX(i), ry = rowY(i);
                if (mx >= rx && my >= ry && mx < rx + colWidth && my < ry + PANEL_ROW_HEIGHT) return i;
            }
            return -1;
        }
    }

    private RecipePanel layoutRecipePanel(net.minecraft.client.gui.components.AbstractWidget anchor) {
        RecipePanel p = new RecipePanel();
        if (anchor instanceof ButtonTask task) {
            p.items = task.getListItems();
            p.done = task.getDoneIds();
        } else {
            p.items = ((ButtonReward) anchor).getRecipeItems();
        }
        if (p.items.size() > PANEL_GRID_THRESHOLD) {
            p.grid = true;
            p.cols = Math.min(PANEL_GRID_COLUMNS, p.items.size());
            p.rows = (p.items.size() + p.cols - 1) / p.cols;
            p.colWidth = PANEL_ROW_HEIGHT;
        } else {
            p.rows = Math.min(PANEL_MAX_ROWS, p.items.size());
            p.cols = (p.items.size() + PANEL_MAX_ROWS - 1) / PANEL_MAX_ROWS;
            int maxName = 0;
            for (ItemStack st : p.items) maxName = Math.max(maxName, this.font.width(st.getHoverName()));
            p.colWidth = 16 + 4 + maxName + 6 + (p.done != null ? 12 : 0);   // hueco para el ✔
        }
        // Debajo de la recompensa; si no cabe, se desplaza para quedar dentro de la pantalla
        p.x = Mth.clamp(anchor.x, 2, Math.max(2, this.width - p.width() - 2));
        p.y = anchor.y + anchor.getHeight() + 2;
        if (p.y + p.height() > this.height - 2) p.y = Math.max(2, anchor.y - p.height() - 2);
        return p;
    }

    private void renderRecipePanel(PoseStack poseStack, RecipePanel p, int mouseX, int mouseY) {
        int x0 = p.x, y0 = p.y, x1 = p.x + p.width(), y1 = p.y + p.height();
        poseStack.pushPose();
        poseStack.translate(0, 0, PANEL_Z);
        // Mismo estilo que los tooltips de Minecraft
        int bg = 0xF0100010, border1 = 0x505000FF, border2 = 0x5028007F;
        fill(poseStack, x0 + 1, y0, x1 - 1, y1, bg);
        fill(poseStack, x0, y0 + 1, x0 + 1, y1 - 1, bg);
        fill(poseStack, x1 - 1, y0 + 1, x1, y1 - 1, bg);
        fillGradient(poseStack, x0 + 1, y0 + 1, x0 + 2, y1 - 1, border1, border2);
        fillGradient(poseStack, x1 - 2, y0 + 1, x1 - 1, y1 - 1, border1, border2);
        fill(poseStack, x0 + 1, y0 + 1, x1 - 1, y0 + 2, border1);
        fill(poseStack, x0 + 1, y1 - 2, x1 - 1, y1 - 1, border2);

        int hovered = p.rowAt(mouseX, mouseY);
        for (int i = 0; i < p.items.size(); i++) {
            int rx = p.rowX(i), ry = p.rowY(i);
            if (p.grid && p.isDone(i)) fill(poseStack, rx, ry, rx + p.colWidth - 1, ry + PANEL_ROW_HEIGHT - 1, 0x6040C040);   // hecho: fondo verde
            else if (p.grid) fill(poseStack, rx, ry, rx + p.colWidth - 1, ry + PANEL_ROW_HEIGHT - 1, 0x30000000);         // hueco de la celda
            if (i == hovered) fill(poseStack, rx, ry, rx + p.colWidth - (p.grid ? 1 : 2), ry + PANEL_ROW_HEIGHT - (p.grid ? 1 : 0), 0x30FFFFFF);
        }
        poseStack.popPose();

        // Iconos: el ItemRenderer suma ~100-150 a su blitOffset, así que quedan entre el fondo y el texto (< 400)
        net.minecraft.client.renderer.entity.ItemRenderer ir = this.minecraft.getItemRenderer();
        float oldOffset = ir.blitOffset;
        ir.blitOffset = PANEL_Z;
        for (int i = 0; i < p.items.size(); i++) {
            ir.renderAndDecorateItem(p.items.get(i), p.rowX(i) + 1, p.rowY(i) + 1);
        }
        ir.blitOffset = oldOffset;

        // Nombres, por encima de los iconos pero todavía por debajo de cualquier tooltip
        poseStack.pushPose();
        poseStack.translate(0, 0, PANEL_Z + 160);
        for (int i = 0; i < p.items.size() && !p.grid; i++) {
            // En listas de tareas: hechos en verde con ✔, pendientes en gris
            int color = p.done == null ? 0xFFFFFF : (p.isDone(i) ? 0x55FF55 : 0xAAAAAA);
            this.font.drawShadow(poseStack, p.items.get(i).getHoverName(), p.rowX(i) + 20, p.rowY(i) + 5, color);
            if (p.isDone(i)) {
                this.font.drawShadow(poseStack, "\u2714", p.rowX(i) + p.colWidth - 12, p.rowY(i) + 5, 0x55FF55);
            }
        }
        poseStack.popPose();
    }
    public void renderLabel(PoseStack poseStack,int x,int y,ResourceLocation location){
        renderLabel(poseStack, x, y, location, 73);
    }

    public void renderLabel(PoseStack poseStack,int x,int y,ResourceLocation location,int width){
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,location);

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        GuiComponent.blit(poseStack, x , y , 0, 0, width, 13, width, 13);

    }
    public void bar(PoseStack poseStack, StatTaskData statTaskData, int barX, int barY){
        poseStack.pushPose();
        poseStack.translate(barX, barY, 0.0D);
        poseStack.scale(0.5F, 0.5F, 0.5F);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, GUI_BARS_LOCATION);
        float percent = statTaskData.maxCount > 0 ? Math.min(1.0F, (float) statTaskData.count / (float) statTaskData.maxCount) : 0.0F;
        this.drawBar(poseStack, 0, 0, percent);
        poseStack.popPose();
    }
    private void drawBar(PoseStack p_93707_, int p_93708_, int p_93709_, float porcent) {
        this.drawBar(p_93707_, p_93708_, p_93709_, porcent, 115, 0);
        int i = (int)(porcent * 115.0F);
        if (i > 0) {
            this.drawBar(p_93707_, p_93708_, p_93709_, porcent, i, 5);
        }

    }

    private void drawBar(PoseStack p_232470_, int p_232471_, int p_232472_, float porcent, int p_232474_, int p_232475_) {
        this.blit(p_232470_, p_232471_, p_232472_, 0,  + p_232475_, p_232474_, 5);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        this.blit(p_232470_, p_232471_, p_232472_, 0, 80  + p_232475_, p_232474_, 5);
        RenderSystem.disableBlend();

    }
    public Component getComponentForType(StatTaskData data){
        String name = "";
        switch (data.taskType){
            case HUNTER -> {
                if (data.id.startsWith("#")) {
                    name = data.description;
                } else {
                    EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(data.id));
                    name = type != null ? type.getDescription().getString() : data.id;
                }
            }
            case COLLECT -> {
                ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(data.id)));
                name= stack.getHoverName().getString();
            }
        }
        return Component.literal(name+"  " + data.count +"/"+data.maxCount);
    }
    public void renderButton(PoseStack poseStack, int mouseX, int mouseY, float partialTick){
        if (!this.currentQuest.getRewards().isEmpty()){
            for (ButtonReward buttonReward : slotRewards){
                buttonReward.render(poseStack,mouseX,mouseY,partialTick);
            }
        }
    }

    @Override
    protected void renderTooltip(PoseStack p_96566_, ItemStack p_96567_, int p_96568_, int p_96569_) {
        super.renderTooltip(p_96566_, p_96567_, p_96568_, p_96569_);
    }

    @Override
    public boolean isMouseOver(double p_96595_, double p_96596_) {
        return super.isMouseOver(p_96595_, p_96596_);
    }

    private void layoutButtons() {
        int x = listLeft();
        int yStart = panelTop();

        scrolledY = Mth.clamp(scrolledY, 0, maxScroll());
        int visibleStartIndex = scrolledY;
        int visibleEndIndex = Math.min(scrolledY + VISIBLE_QUESTS, quests.size());

        for (int i = 0; i < buttons.size(); i++) {
            Button button = buttons.get(i);
            if (i >= visibleStartIndex && i < visibleEndIndex) {
                int visualIndex = i - visibleStartIndex;
                button.visible = true;
                button.active = true;
                button.y=yStart + visualIndex * QUEST_BUTTON_SPACING;
                button.x=x;
            } else {
                button.visible = false;
                button.active = false;
            }
        }

        this.up.visible = visibleStartIndex > 0;
        this.up.active = visibleStartIndex > 0;

        this.down.visible = visibleEndIndex < quests.size();
        this.down.active = visibleEndIndex < quests.size();
        this.stateQuest.setMessage(questStateMessage());
    }

    /**
     * Pinta la descripción dentro de su cuadro. Cada salto de línea (\n en el lang) empieza un párrafo nuevo y
     * una línea vacía (\n\n) deja un hueco entre párrafos. Si no cabe, sale una barra de scroll a la derecha.
     */
    private void renderDescription(PoseStack poseStack, String text, int left, int top, int width, int bottom, int mouseX, int mouseY) {
        if (!Objects.equals(this.currentQuest.id, this.descQuestId)) {
            this.descQuestId = this.currentQuest.id;
            this.descScroll = 0;
            this.draggingDescBar = false;
        }
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (String paragraph : text.replace("\r", "").split("\n", -1)) {
            if (paragraph.isBlank()) lines.add(FormattedCharSequence.EMPTY);
            else lines.addAll(this.font.split(Component.literal(paragraph), width));
        }
        int visible = Math.max(1, (bottom - top + DESCRIPTION_LINE_HEIGHT - this.font.lineHeight) / DESCRIPTION_LINE_HEIGHT);
        this.descMaxScroll = Math.max(0, lines.size() - visible);
        this.descScroll = Mth.clamp(this.descScroll, 0, this.descMaxScroll);

        this.descBarX = left + width + DESCRIPTION_SCROLLBAR_OFFSET_X;
        this.descBarY = top - 1;
        this.descBarHeight = visible * DESCRIPTION_LINE_HEIGHT - (DESCRIPTION_LINE_HEIGHT - this.font.lineHeight) + 1;
        this.descBoxLeft = left;
        this.descBoxTop = this.descBarY;
        this.descBoxRight = this.descBarX + DESCRIPTION_SCROLLBAR_WIDTH;
        this.descBoxBottom = this.descBarY + this.descBarHeight;

        Matrix4f matrix4f = poseStack.last().pose();
        int lineY = top;
        for (int i = this.descScroll; i < Math.min(lines.size(), this.descScroll + visible); i++) {
            this.font.drawInternal(lines.get(i), left, lineY, 16777215, matrix4f, false);
            lineY += DESCRIPTION_LINE_HEIGHT;
        }

        if (this.descMaxScroll > 0) {
            int barRight = this.descBarX + DESCRIPTION_SCROLLBAR_WIDTH;
            this.descThumbHeight = Math.max(DESCRIPTION_SCROLLBAR_MIN_THUMB, this.descBarHeight * visible / lines.size());
            int thumbY = this.descBarY + (this.descBarHeight - this.descThumbHeight) * this.descScroll / this.descMaxScroll;
            boolean hover = this.draggingDescBar || (mouseX >= this.descBarX && mouseX < barRight
                    && mouseY >= thumbY && mouseY < thumbY + this.descThumbHeight);
            // Fondo de la barra
            fill(poseStack, this.descBarX, this.descBarY, barRight, this.descBarY + this.descBarHeight, 0x66000000);
            // Parte que se arrastra: borde oscuro y relleno claro
            fill(poseStack, this.descBarX, thumbY, barRight, thumbY + this.descThumbHeight, 0xFF2B2B2B);
            fill(poseStack, this.descBarX + 1, thumbY + 1, barRight - 1, thumbY + this.descThumbHeight - 1, hover ? 0xFFFFFFFF : 0xFFC6C6C6);
        }
    }

    private boolean isOverDescription(double mouseX, double mouseY) {
        return this.currentQuest != null && mouseX >= this.descBoxLeft && mouseX < this.descBoxRight
                && mouseY >= this.descBoxTop && mouseY < this.descBoxBottom;
    }

    /** Mueve la descripción para que la parte que se arrastra quede centrada en el ratón. */
    private void dragDescriptionBar(double mouseY) {
        int track = this.descBarHeight - this.descThumbHeight;
        if (track <= 0) return;
        double t = (mouseY - this.descBarY - this.descThumbHeight / 2.0D) / track;
        this.descScroll = Mth.clamp((int) Math.round(t * this.descMaxScroll), 0, this.descMaxScroll);
    }

    public void drawWordWrap(FormattedText text, int x, int y, int width, int color, Font font, PoseStack stack) {
        Matrix4f matrix4f = stack.last().pose();

        for (FormattedCharSequence seq : font.split(text, width)) {
            font.drawInternal(seq, x, y, color, matrix4f, false);
            y += 11;
        }
    }

    @Override
    public boolean mouseClicked(double p_94695_, double p_94696_, int p_94697_) {
        if (p_94697_ == 0 && this.currentQuest != null) {
            net.minecraft.client.gui.components.AbstractWidget pinned = getPinnedAnchor();
            // Clic dentro del panel abierto: si es sobre un item, abre sus recetas en JEI
            if (pinned != null) {
                RecipePanel panel = layoutRecipePanel(pinned);
                if (panel.contains(p_94695_, p_94696_)) {
                    int row = panel.rowAt(p_94695_, p_94696_);
                    if (row >= 0) openInJei(panel.items.get(row));
                    return true;
                }
            }
            // Clic en la barra de scroll de la descripción: empieza a arrastrarla
            if (this.descMaxScroll > 0 && p_94695_ >= this.descBarX && p_94695_ < this.descBarX + DESCRIPTION_SCROLLBAR_WIDTH
                    && p_94696_ >= this.descBarY && p_94696_ < this.descBarY + this.descBarHeight) {
                this.draggingDescBar = true;
                dragDescriptionBar(p_94696_);
                return true;
            }
            // Clic en una recompensa de una sola receta: abre esa receta en JEI
            for (ButtonReward reward : slotRewards) {
                if (!reward.hasRecipeList() && reward.getRecipeItems().size() == 1 && reward.isMouseOver(p_94695_, p_94696_)) {
                    openInJei(reward.getRecipeItems().get(0));
                    return true;
                }
            }
            // Clic en una recompensa de item: abre sus recetas en JEI
            for (ButtonReward reward : slotRewards) {
                if (reward.data.type == fr.shoqapik.btemobs.quest.RewardData.Type.ITEM && !reward.item.isEmpty()
                        && reward.isMouseOver(p_94695_, p_94696_)) {
                    openInJei(reward.item);
                    return true;
                }
            }
            // Clic en una tarea de un solo item: abre sus recetas en JEI
            for (ButtonTask task : slotTask) {
                if (!task.hasItemList() && !task.item.isEmpty() && task.isMouseOver(p_94695_, p_94696_)) {
                    openInJei(task.item);
                    return true;
                }
            }
            // Clic en una recompensa de recetas: abre su panel, o lo cierra si ya estaba abierto
            for (int i = 0; i < slotRewards.size(); i++) {
                ButtonReward reward = slotRewards.get(i);
                if (reward.hasRecipeList() && reward.isMouseOver(p_94695_, p_94696_)) {
                    if (reward == pinned) {
                        closeRecipePanel();
                    } else {
                        pinnedRewardIndex = i;
                        pinnedQuestId = this.currentQuest.id;
                        pinnedIsTask = false;
                    }
                    return true;
                }
            }
            // Clic en una tarea con varios items válidos: abre la lista, o la cierra si ya estaba abierta
            for (int i = 0; i < slotTask.size(); i++) {
                ButtonTask task = slotTask.get(i);
                if (task.hasItemList() && task.isMouseOver(p_94695_, p_94696_)) {
                    if (task == pinned) {
                        closeRecipePanel();
                    } else {
                        pinnedRewardIndex = i;
                        pinnedQuestId = this.currentQuest.id;
                        pinnedIsTask = true;
                    }
                    return true;
                }
            }
            // Clic en cualquier otro sitio: cierra el panel y el clic sigue su curso normal
            if (pinned != null) closeRecipePanel();
        }
        return super.mouseClicked(p_94695_, p_94696_, p_94697_);
    }

    /** Abre las recetas del item en JEI si está instalado. */
    private void openInJei(ItemStack stack) {
        if (net.minecraftforge.fml.ModList.get().isLoaded("jei")) {
            fr.shoqapik.btemobs.integration.JEIPlugin.showRecipesFor(stack);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Esc con el panel de recetas abierto: cierra solo el panel, no la pantalla
        if (keyCode == 256 && getPinnedAnchor() != null) {
            closeRecipePanel();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }


    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingDescBar && button == 0) {
            dragDescriptionBar(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) this.draggingDescBar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double pMouseX, double pMouseY, double pDelta) {
        // Ratón sobre la descripción: la rueda mueve el texto (una línea por paso), no la lista de quests
        if (isOverDescription(pMouseX, pMouseY)) {
            if (this.descMaxScroll > 0) {
                this.descScroll = Mth.clamp(this.descScroll - (int) Math.signum(pDelta), 0, this.descMaxScroll);
            }
            return true;
        }
        if (this.quests.size()>VISIBLE_QUESTS) {
            this.scrolledY = Mth.clamp((int)((double)this.scrolledY - pDelta), 0, maxScroll());
            this.layoutButtons();
        }
        return super.mouseScrolled(pMouseX, pMouseY, pDelta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
