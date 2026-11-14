package fr.shoqapik.btemobs.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.shoqapik.btemobs.BteMobsMod;
import fr.shoqapik.btemobs.client.widget.BteRecipeBookComponent;
import fr.shoqapik.btemobs.menu.BteAbstractCraftMenu;
import fr.shoqapik.btemobs.menu.container.BteAbstractCraftContainer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeButton;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public abstract class BteAbstractCraftScreen<T extends BteAbstractCraftMenu> extends AbstractContainerScreen<T> implements RecipeUpdateListener, JeiExtraAreas {
    protected final BteRecipeBookComponent recipeBookComponent = new BteRecipeBookComponent();
    protected Button craftButton;
    protected boolean widthTooNarrow;

    public EditBox searchBox;
    private String previousSearch = "";
    /** Aviso de encantamiento incorporado incompatible (mejora de Anna), mientras está abierto. */
    private BuiltInConflictDialog conflictDialog = null;


    public BteAbstractCraftScreen(T containerMenu, Inventory inventory, Component component) {
        super(containerMenu, inventory, component);
    }

    public abstract ResourceLocation getTexture();

    /**
     * Si devuelve true, el NPC no reproduce la animacion de crafteo y el
     * resultado aparece directamente sobre su bloque de trabajo.
     */
    protected boolean shouldSkipCraftAnimation() {
        return false;
    }

    protected void init() {
        super.init();
        this.widthTooNarrow = this.width < 379;

        this.recipeBookComponent.init(this.width, this.height, this.minecraft, this.widthTooNarrow, this.menu);
        this.recipeBookComponent.setVisible(true);
        this.recipeBookComponent.parentScreen = this;
        this.leftPos = this.recipeBookComponent.updateScreenPosition(this.width, this.imageWidth);


        String prevValue = this.searchBox != null ? this.searchBox.getValue() : "";
        this.searchBox = new EditBox(this.minecraft.font, 0, 0, 80, 14,
                Component.translatable("itemGroup.search"));
        this.searchBox.setMaxLength(50);
        this.searchBox.setBordered(false);
        this.searchBox.setVisible(true);
        this.searchBox.setTextColor(0xFFFFFF);
        this.searchBox.setValue(prevValue);
        this.addWidget(this.searchBox);
        // Sincronizar posicion con el box interno inmediatamente
        syncSearchBoxPosition();

        this.craftButton = this.addRenderableWidget(new Button(this.leftPos + 134, (this.height / 2 - this.imageHeight / 2) + 68, 35, 14, Component.literal("Craft"), new Button.OnPress() {
            @Override
            public void onPress(Button button) {
                // Usar la ultima receta clickada en el libro si disponible
                // Si no, enviar null y dejar que el servidor elija la receta correcta
                Recipe<?> recipe = BteAbstractCraftScreen.this.recipeBookComponent.recipeBookPage.getLastClickedRecipe();
                boolean skip = BteAbstractCraftScreen.this.shouldSkipCraftAnimation();
                // Si el objeto mejorado trae un encantamiento incorporado incompatible con uno de la base, el
                // jugador elige antes cuál conservar (BuiltInConflicts)
                java.util.List<fr.shoqapik.btemobs.compat.dungeons.BuiltInConflicts.Conflict> conflicts = conflictsFor(recipe);
                if (!conflicts.isEmpty()) {
                    conflictDialog = new BuiltInConflictDialog(BteAbstractCraftScreen.this.font,
                            BteAbstractCraftScreen.this.width, BteAbstractCraftScreen.this.height, conflicts,
                            choice -> {
                                conflictDialog = null;
                                BteAbstractCraftScreen.this.menu.craftItemClient(recipe, skip, choice);
                                BteAbstractCraftScreen.this.craftButton.active = false;
                            },
                            () -> conflictDialog = null);
                    return;
                }
                BteAbstractCraftScreen.this.menu.craftItemClient(recipe, skip);
                BteAbstractCraftScreen.this.craftButton.active = false;
            }
        }));
        this.craftButton.active = false;
        this.addWidget(this.recipeBookComponent);
        this.setInitialFocus(this.recipeBookComponent);
    }

    protected boolean isConflictDialogOpen() {
        return this.conflictDialog != null;
    }

    /** Conflictos de encantamientos incorporados del objeto que va a salir (lo calcula igual que el servidor). */
    private java.util.List<fr.shoqapik.btemobs.compat.dungeons.BuiltInConflicts.Conflict> conflictsFor(Recipe<?> clicked) {
        try {
            Recipe<?> recipe = this.menu.resolveRecipe(this.minecraft.level, clicked);
            if (recipe == null) return java.util.List.of();
            return fr.shoqapik.btemobs.compat.dungeons.BuiltInConflicts.find(this.menu.assembleResult(recipe));
        } catch (Exception e) {
            return java.util.List.of();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.conflictDialog != null) return this.conflictDialog.keyPressed(keyCode);
        if (this.searchBox.isFocused()) {
            if (this.searchBox.keyPressed(keyCode, scanCode, modifiers)) return true;
            // Bloquear E para que no cierre el menu mientras se escribe
            return true;
        }
        if (this.recipeBookComponent.keyPressed(keyCode, scanCode, modifiers)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.searchBox.isFocused()) {
            if (this.searchBox.charTyped(codePoint, modifiers)) return true;
        }
        if (this.recipeBookComponent.charTyped(codePoint, modifiers)) return true;
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.recipeBookComponent.tick();
        this.searchBox.tick();

        // Sincronizar nuestro searchBox con el interno del RecipeBookComponent
        // para que el filtrado de recetas funcione
        String current = this.searchBox.getValue();
        if (!current.equals(previousSearch)) {
            previousSearch = current;
            syncSearchToRecipeBook(current);
        }
    }

    /**
     * Escribe el texto de busqueda en el EditBox interno del RecipeBookComponent
     * via reflexion, para que el filtrado de recetas funcione correctamente.
     */
    private void syncSearchToRecipeBook(String text) {
        EditBox internalBox = BteRecipeBookComponent.getInternalBox(this.recipeBookComponent);
        if (internalBox != null) {
            // Usar espacio cuando vacio para que suppressVanillaHint en BteRecipeBookComponent
            // no resetee el valor y el filtrado funcione (RecipeBookComponent usa trim())
            internalBox.setValue(text.isEmpty() ? " " : text);
        }
    }

    @Override
    public void render(PoseStack pPoseStack, int pMouseX, int pMouseY, float pPartialTick) {
        // Mantener la posicion del searchBox sincronizada con el panel del libro
        syncSearchBoxPosition();
        this.recipeBookComponent.setVisible(true);
        this.renderBackground(pPoseStack);
        if (this.recipeBookComponent.isVisible() && this.widthTooNarrow) {
            this.renderBg(pPoseStack, pPartialTick, pMouseX, pMouseY);
            this.recipeBookComponent.render(pPoseStack, pMouseX, pMouseY, pPartialTick);
        } else {
            this.recipeBookComponent.render(pPoseStack, pMouseX, pMouseY, pPartialTick);
            super.render(pPoseStack, pMouseX, pMouseY, pPartialTick);
            this.recipeBookComponent.renderGhostRecipe(pPoseStack, this.leftPos, this.topPos, false, pPartialTick);
        }

        // El hint y texto se dibujan dentro de BteRecipeBookComponent.render()
        // en la misma capa Z (translate 0,0,100) que el panel del libro

        if (this.conflictDialog != null) {
            this.conflictDialog.render(pPoseStack, pMouseX, pMouseY, pPartialTick, this.width, this.height);
            return;
        }
        this.renderTooltip(pPoseStack, pMouseX, pMouseY);
        this.recipeBookComponent.renderTooltip(pPoseStack, this.leftPos, this.topPos, pMouseX, pMouseY);
    }

    protected void renderBg(PoseStack pPoseStack, float pPartialTick, int pX, int pY) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, getTexture());
        int i = this.leftPos;
        int j = (this.height - this.imageHeight) / 2;
        this.blit(pPoseStack, i, j, 0, 0, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderLabels(PoseStack p_97808_, int p_97809_, int p_97810_) {}

    @Override
    protected boolean isHovering(int pX, int pY, int pWidth, int pHeight, double pMouseX, double pMouseY) {
        return (!this.widthTooNarrow || !this.recipeBookComponent.isVisible()) && super.isHovering(pX, pY, pWidth, pHeight, pMouseX, pMouseY);
    }

    @Override
    public boolean mouseClicked(double pMouseX, double pMouseY, int pButton) {
        if (this.conflictDialog != null) return this.conflictDialog.mouseClicked(pMouseX, pMouseY, pButton);
        // Clic sobre un ingrediente de previsualizacion: abre sus recetas en JEI
        if (GhostJeiLink.click(this, this.recipeBookComponent.getGhostRecipe(), this.leftPos, this.topPos, pMouseX, pMouseY, pButton)) return true;
        if (this.searchBox.mouseClicked(pMouseX, pMouseY, pButton)) {
            this.setFocused(this.searchBox);
            return true;
        }
        if (this.recipeBookComponent.mouseClicked(pMouseX, pMouseY, pButton)) return true;
        if (craftButton.mouseClicked(pMouseX, pMouseY, pButton)) return true;
        return super.mouseClicked(pMouseX, pMouseY, pButton);
    }

    @Override
    protected boolean hasClickedOutside(double pMouseX, double pMouseY, int pGuiLeft, int pGuiTop, int pMouseButton) {
        boolean flag = pMouseX < (double)pGuiLeft || pMouseY < (double)pGuiTop || pMouseX >= (double)(pGuiLeft + this.imageWidth) || pMouseY >= (double)(pGuiTop + this.imageHeight);
        return this.recipeBookComponent.hasClickedOutside(pMouseX, pMouseY, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, pMouseButton) && flag;
    }

    @Override
    protected void slotClicked(Slot pSlot, int pSlotId, int pMouseButton, ClickType pType) {
        super.slotClicked(pSlot, pSlotId, pMouseButton, pType);
        this.recipeBookComponent.slotClicked(pSlot);
    }

    @Override
    public void recipesUpdated() {
        this.recipeBookComponent.recipesUpdated();
    }

    @Override
    public void removed() {
        this.recipeBookComponent.removed();
        super.removed();
    }

    @Override
    public RecipeBookComponent getRecipeBookComponent() {
        return this.recipeBookComponent;
    }

    public void setCraftButtonActive(boolean active) {
        this.craftButton.active = active;
    }

    /**
     * Lee el campo xOffset de RecipeBookComponent via reflexion.
     * Este es el mismo valor que usa el vanilla para posicionar el panel del libro,
     * asi que usarlo garantiza que nuestro searchBox queda alineado en cualquier resolucion.
     */
    /**
     * Copia la posicion x,y del searchBox interno del RecipeBookComponent al nuestro.
     * El box interno tiene las coordenadas correctas para cualquier resolucion
     * porque vanilla las calcula en init(). Nosotros simplemente las usamos.
     */
    private void syncSearchBoxPosition() {
        if (this.searchBox == null) return;
        net.minecraft.client.gui.components.EditBox internalBox =
            BteRecipeBookComponent.getInternalBox(this.recipeBookComponent);
        // +2: donde se dibujaba antes el texto a mano, para que no cambie de sitio
        if (internalBox != null && internalBox.x > -10000) {
            this.searchBox.x = internalBox.x + 2;
            this.searchBox.y = internalBox.y + 2;
        } else if (internalBox == null) {
            // Fallback: misma formula que ExplorerTableScreen
            this.searchBox.x = (this.width - 147) / 2 - 86 + 28;
            this.searchBox.y = (this.height - 166) / 2 + 14;
        }
    }

    /**
     * Panel del recipe book y sus pestanas, a la izquierda del imageWidth: JEI no debe dibujar encima (antes los
     * favoritos de JEI tapaban las pestanas). Misma posicion que RecipeBookComponent: el panel mide 147x166 y las
     * pestanas salen 30 px a su izquierda.
     */
    @Override
    public java.util.List<net.minecraft.client.renderer.Rect2i> getJeiExtraAreas() {
        int xOffset = this.widthTooNarrow ? 0 : 86;
        int panelX = (this.width - 147) / 2 - xOffset;
        int panelY = (this.height - 166) / 2;
        return java.util.List.of(
                // Pestanas estrechadas (RecipeBookTabButtonMixin): empiezan SHRINK px mas a la derecha
                new net.minecraft.client.renderer.Rect2i(panelX - 30 + fr.shoqapik.btemobs.client.widget.CategoryButton.SHRINK, panelY,
                        147 + 30 - fr.shoqapik.btemobs.client.widget.CategoryButton.SHRINK, 166),
                new net.minecraft.client.renderer.Rect2i(this.leftPos, this.topPos, this.imageWidth, this.imageHeight));
    }
}
