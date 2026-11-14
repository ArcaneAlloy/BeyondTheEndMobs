package fr.shoqapik.btemobs.menu;

import fr.shoqapik.btemobs.BteMobsMod;
import fr.shoqapik.btemobs.entity.BteAbstractEntity;
import fr.shoqapik.btemobs.menu.container.BteAbstractCraftContainer;
import fr.shoqapik.btemobs.packets.ActionPacket;
import fr.shoqapik.btemobs.packets.CraftItemPacket;
import fr.shoqapik.btemobs.packets.ToggleCraftButton;
import fr.shoqapik.btemobs.recipe.api.BteAbstractRecipe;
import net.minecraft.network.protocol.game.ClientboundPlaceGhostRecipePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.UpgradeRecipe;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public abstract class BteAbstractCraftMenu extends RecipeBookMenu<BteAbstractCraftContainer> {

    protected final Player player;
    protected final BteAbstractCraftContainer craftSlots;
    public Recipe<?> selectedRecipe = null;
    protected final int entityId;

    public BteAbstractCraftMenu(MenuType<?> menuType, int id, Inventory inventory, int entityId, int width, int height) {
        this(menuType, id, inventory, entityId, width, height, width * height);
    }

    public BteAbstractCraftMenu(MenuType<?> menuType, int id, Inventory inventory, int entityId, int width, int height, int size) {
        super(menuType, id);
        this.player = inventory.player;
        this.entityId = entityId;
        this.craftSlots = new BteAbstractCraftContainer(this, width, height, size);
        this.initCraftingSlot();
        for(int k = 0; k < 3; ++k) {
            for(int i1 = 0; i1 < 9; ++i1) {
                this.addSlot(new Slot(inventory, i1 + k * 9 + 9, 8 + i1 * 18, 84 + k * 18));
            }
        }

        for(int l = 0; l < 9; ++l) {
            this.addSlot(new Slot(inventory, l, 8 + l * 18, 142));
        }

        this.addSlotListener(new ContainerListener() {
            @Override
            public void slotChanged(AbstractContainerMenu containerMenu, int slotIndex, ItemStack itemStack) {
                if(!player.level.isClientSide) {
                    BteAbstractEntity entity = (BteAbstractEntity) player.level.getEntity(entityId);
                    if(entity.isWorkBlockEmpty()) {
                        ServerPlayer serverPlayer = (ServerPlayer) player;
                        List<Recipe<?>> list = new ArrayList<>();
                        for(RecipeType recipeType : getRecipeTypes()) {
                            list.addAll(serverPlayer.getServer().getRecipeManager().getRecipesFor(recipeType, craftSlots, serverPlayer.getLevel()));
                        }
                        BteMobsMod.sendToClient(new ToggleCraftButton(!list.isEmpty()), serverPlayer);
                    }
                }
            }

            @Override
            public void dataChanged(AbstractContainerMenu containerMenu, int slotIndex, int itemStack) {}
        });
    }

    public void initCraftingSlot(){

    }

    public abstract List<RecipeType<? extends BteAbstractRecipe>> getRecipeTypes();

    @Override
    public ItemStack quickMoveStack(Player player, int i) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p_38874_) {
        return true;
    }

    @Override
    public void removed(Player pPlayer) {
        super.removed(pPlayer);
        this.clearContainer(pPlayer, this.craftSlots);
    }

    @Override
    public void fillCraftSlotsStackedContents(StackedContents pItemHelper) {
        this.craftSlots.fillStackedContents(pItemHelper);
    }

    @Override
    public void clearCraftingContent() {
        this.craftSlots.clearContent();
    }

    @Override
    public boolean recipeMatches(Recipe<? super BteAbstractCraftContainer> pRecipe) {
        return pRecipe.matches(this.craftSlots, this.player.level);
    }

    @Override
    public int getResultSlotIndex() {
        return -1;
    }

    @Override
    public int getGridWidth() {
        return this.craftSlots.getWidth();
    }

    @Override
    public int getGridHeight() {
        return this.craftSlots.getHeight();
    }

    @Override
    public int getSize() {
        return 6;
    }

    @Override
    public abstract @NotNull RecipeBookType getRecipeBookType();

    @Override
    public boolean shouldMoveToInventory(int pSlotIndex) {
        return pSlotIndex != this.getResultSlotIndex();
    }

    @Override
    public void handlePlacement(boolean placeAll, Recipe<?> recipe, ServerPlayer player) {

        for(int i = 0; i < this.craftSlots.getContainerSize(); i++) {
            ItemStack stack = this.craftSlots.getItem(i);
            if(!stack.isEmpty()) {
                player.getInventory().add(stack.copy());
                this.craftSlots.setItem(i,ItemStack.EMPTY);
            }
        }

        if(recipe != null && player.getRecipeBook().contains(recipe)) {
            if(recipe instanceof BteAbstractRecipe) {
                BteAbstractRecipe bteRecipe = (BteAbstractRecipe) recipe;
                if (bteRecipe.hasItems(player)) {
                    int index = 0;
                    for (Ingredient ingredient : recipe.getIngredients()) {
                        ItemStack minecraftItem = null;

                        for (ItemStack itemStack : ingredient.getItems()) {
                            if (player.getInventory().countItem(itemStack.getItem()) >= itemStack.getCount()) {
                                minecraftItem = itemStack;
                                break;
                            }
                        }

                        if (minecraftItem == null) continue;

                        int removed = 0;
                        for (ItemStack stack : player.getInventory().items) {
                            if (stack.getItem() == minecraftItem.getItem()) {
                                if (removed < minecraftItem.getCount()) {
                                    int toRemove = minecraftItem.getCount() - removed;
                                    if (toRemove > stack.getCount()) toRemove = stack.getCount();
                                    if(minecraftItem.getCount() <= stack.getCount()) {
                                        int count = minecraftItem.getCount();
                                        minecraftItem = stack.copy();
                                        minecraftItem.setCount(count);
                                    }
                                    stack.shrink(toRemove);
                                    removed += toRemove;
                                }
                            }
                        }

                        this.craftSlots.setItem(index, minecraftItem.copy());
                        //this.getSlot(index).set(minecraftItem.copy());
                        index++;
                    }
                } else {
                    player.connection.send(new ClientboundPlaceGhostRecipePacket(this.containerId, recipe));
                }
            }else {
                super.handlePlacement(placeAll, recipe, player);
            }
        }
    }

    public boolean hasRequirementsForCraft(Recipe<?> recipe) {
        return true;
    }

    public ItemStack assembleResult(Recipe recipe) {
        return recipe.assemble(this.craftSlots);
    }

    public void placeResult(Recipe<?> recipe, ItemStack result, boolean skipAnimation) {
        BteAbstractEntity entity = (BteAbstractEntity) player.level.getEntity(entityId);
        if(entity != null) {
            // Modo sin animacion: el resultado va directo al bloque de trabajo.
            // Si no es posible (sin bloque de trabajo, ocupado, etc.) se usa
            // el flujo normal con animacion.
            if(skipAnimation && entity.placeCraftItemInstantly(result)) {
                return;
            }
            entity.setCraftItem(result);
            entity.setCrafting(true);
            BteMobsMod.INSTANCE.send(PacketDistributor.TRACKING_CHUNK.with(() -> player.level.getChunkAt(player.getOnPos())), new ActionPacket(entityId, "start_crafting"));
        }
    }

    public List<Recipe> getCraftableRecipes(ServerPlayer player) {
        List<BteAbstractRecipe> validRecipes = new ArrayList<>();

        for (RecipeType<? extends BteAbstractRecipe> recipeType : getRecipeTypes()) {
            List<? extends Recipe<?>> recipes =
                    player.getServer().getRecipeManager().getRecipesFor(recipeType, craftSlots, player.getLevel());

            for (Recipe<?> recipe : recipes) {
                if (recipe instanceof BteAbstractRecipe bteRecipe) {
                    if (bteRecipe.matches(craftSlots, player.getLevel())) {
                        validRecipes.add(bteRecipe);
                    }
                }
            }
        }

        validRecipes.sort((a, b) -> Integer.compare(getRecipeWeight(b), getRecipeWeight(a)));
        return new ArrayList<>(validRecipes);
    }

    public void craftItemClient(Recipe<?> recipe, boolean skipAnimation) {
        craftItemClient(recipe, skipAnimation, fr.shoqapik.btemobs.compat.dungeons.BuiltInConflicts.NO_CHOICE);
    }

    /** builtInChoice: qué conservar si el resultado trae un encantamiento incorporado incompatible (BuiltInConflicts). */
    public void craftItemClient(Recipe<?> recipe, boolean skipAnimation, int builtInChoice) {
        BteMobsMod.sendToServer(new CraftItemPacket(recipe, skipAnimation, builtInChoice));
    }

    /**
     * La receta que usará el servidor al craftear (misma regla que craftItemServer): la clicada en el libro si
     * coincide con las casillas; si no, la de más peso de las que coinciden. Para saber en el cliente qué va a salir.
     */
    public Recipe<?> resolveRecipe(net.minecraft.world.level.Level level, Recipe<?> clicked) {
        if (clicked instanceof BteAbstractRecipe bte && bte.matches(craftSlots, level)) return clicked;
        List<BteAbstractRecipe> valid = new ArrayList<>();
        for (RecipeType<? extends BteAbstractRecipe> recipeType : getRecipeTypes()) {
            for (Object recipe : level.getRecipeManager().getRecipesFor((RecipeType) recipeType, craftSlots, level)) {
                if (recipe instanceof BteAbstractRecipe bte && bte.matches(craftSlots, level)) valid.add(bte);
            }
        }
        valid.sort((a, b) -> Integer.compare(getRecipeWeight(b), getRecipeWeight(a)));
        return valid.isEmpty() ? null : valid.get(0);
    }
    private int getRecipeWeight(BteAbstractRecipe recipe) {
        int total = 0;

        for (Ingredient ingredient : recipe.getIngredients()) {
            int max = 0;

            for (ItemStack stack : ingredient.getItems()) {
                max = Math.max(max, stack.getCount());
            }

            total += max;
        }

        return total;
    }
    public void craftItemServer(ServerPlayer serverPlayer, Optional<? extends Recipe<?>> clickedRecipe, boolean skipAnimation) {
        craftItemServer(serverPlayer, clickedRecipe, skipAnimation, fr.shoqapik.btemobs.compat.dungeons.BuiltInConflicts.NO_CHOICE);
    }

    public void craftItemServer(ServerPlayer serverPlayer, Optional<? extends Recipe<?>> clickedRecipe, boolean skipAnimation, int builtInChoice) {
        // Usar la receta enviada por el cliente (por ID), pero SOLO si coincide
        // con lo que hay realmente en los craftSlots en este momento. El cliente
        // manda la ultima receta "clickada" en el libro de recetas, que puede
        // quedar desincronizada de lo que hay fisicamente en los slots (por eso
        // aparecia el bug: ingredientes de Claymore -> resultado Pantalones de
        // Hierro, porque esa era la receta cacheada por el libro).
        // assemble() en BteAbstractRecipe siempre devuelve result.copy() sin
        // comprobar el inventario, asi que esta validacion es imprescindible
        // antes de fiarnos de la receta que llega del cliente.
        Recipe recipe = null;

        // La Herrera ya esta trabajando o tiene en el bloque un objeto sin
        // recoger: no se craftea. El boton solo se activa con el bloque vacio,
        // pero otro jugador podia tener la ventana abierta de antes y su
        // crafteo sobrescribia o hacia perder el objeto. Los ingredientes se
        // quedan en las casillas y vuelven al cerrar la ventana.
        BteAbstractEntity npc = (BteAbstractEntity) serverPlayer.level.getEntity(this.entityId);
        if (npc == null || !npc.isWorkBlockEmpty()) return;

        if (clickedRecipe.isPresent()) {
            Recipe<?> candidate = clickedRecipe.get();
            boolean matchesSlots = candidate instanceof BteAbstractRecipe bteCandidate
                    && bteCandidate.matches(craftSlots, serverPlayer.getLevel());

            if (matchesSlots) {
                // La receta coincide con el contenido real: la usamos tal cual.
                // Con las casillas vacias ya no se confia en el cliente: daba
                // el objeto sin gastar nada (los ingredientes siempre llegan a
                // las casillas antes que este paquete).
                recipe = candidate;
            }
            // Si los slots NO estan vacios pero la receta del cliente NO
            // coincide con lo que hay en ellos, la ignoramos: es justo el caso
            // del bug (receta cacheada/obsoleta del libro de recetas) y
            // recalculamos abajo a partir del contenido real de los slots.
        }

        if (recipe == null) {
            // Sin receta valida: recalcular a partir del contenido real de
            // los craftSlots.
            List<Recipe> list = getCraftableRecipes(serverPlayer);
            if (!list.isEmpty()) recipe = list.get(0);
        }

        if (recipe != null) {
            if(!hasRequirementsForCraft(recipe)) return;
            // No validamos hasItems(inventario) aqui: handlePlacement ya movio
            // los ingredientes a craftSlots antes de que llegara este packet.
            ItemStack crafted = assembleResult(recipe);
            // Mejora con un encantamiento incompatible con uno incorporado del resultado (Dungeons Gear): se aplica
            // lo que eligió el jugador; sin elección no se craftea (el cliente pregunta antes de enviar).
            crafted = fr.shoqapik.btemobs.compat.dungeons.BuiltInConflicts.resolve(crafted, builtInChoice);
            if (crafted == null) return;
            ItemStack craftedCopy = crafted.copy();
            placeResult(recipe, crafted, skipAnimation);
            // Tareas de quest CRAFT_UNIQUE (p. ej. craftear 15 Artifacts distintos)
            fr.shoqapik.btemobs.quest.QuestTriggers.onItemCrafted(serverPlayer, craftedCopy);
            // Tareas BLACKSMITH_CRAFT (craftear o mejorar en la interfaz de Anna)
            if (this instanceof BlacksmithCraftMenu) {
                fr.shoqapik.btemobs.quest.QuestTriggers.onBlacksmithCraft(serverPlayer, craftedCopy);
            }
            for(int i = 0; i < this.craftSlots.getContainerSize(); ++i) {
                Inventory inventory = serverPlayer.getInventory();
                if (inventory.player instanceof ServerPlayer) {
                    this.craftSlots.removeItem(i, this.craftSlots.getItem(i).getCount());
                }
            }
            this.player.closeContainer();
        }
    }
}