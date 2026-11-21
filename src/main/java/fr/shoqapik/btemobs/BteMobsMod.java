package fr.shoqapik.btemobs;

import fr.shoqapik.btemobs.config.BteMobsClientConfig;
import fr.shoqapik.btemobs.capability.BteCapability;
import fr.shoqapik.btemobs.capability.QuestStateData;
import fr.shoqapik.btemobs.capability.RecipeCapability;
import fr.shoqapik.btemobs.capability.StatTaskData;
import fr.shoqapik.btemobs.client.ModClientEvents;
import fr.shoqapik.btemobs.client.gui.QuestScreen;
import fr.shoqapik.btemobs.compendium.PageCompendium;
import fr.shoqapik.btemobs.entity.*;
import fr.shoqapik.btemobs.menu.BlacksmithRepairMenu;
import fr.shoqapik.btemobs.menu.BteAbstractCraftMenu;
import fr.shoqapik.btemobs.menu.WarlockCraftMenu;
import fr.shoqapik.btemobs.menu.provider.BlacksmithCraftProvider;
import fr.shoqapik.btemobs.menu.provider.WarlockCraftProvider;
import fr.shoqapik.btemobs.packets.*;
import fr.shoqapik.btemobs.recipe.WarlockRecipe;
import fr.shoqapik.btemobs.recipe.api.BteRecipeCategory;
import fr.shoqapik.btemobs.recipe.api.DruidRecipe;
import fr.shoqapik.btemobs.rumors.Rumor;
import fr.shoqapik.btemobs.recipe.api.BteAbstractRecipe;
import fr.shoqapik.btemobs.registry.*;
import fr.shoqapik.btemobs.sound.SoundManager;


import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import net.minecraft.SharedConstants;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.RecipeBookCategories;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.checker.units.qual.C;

import java.util.*;
import java.util.function.Supplier;


@Mod(BteMobsMod.MODID)
public class BteMobsMod {

    public static final String MODID = "bte_mobs";
    public static final Logger LOGGER = LogManager.getLogger();

    private static final String PROTOCOL_VERSION = "2";
    public static final RecipeBookType BLACKSMITH =
            RecipeBookType.create("BLACKSMITH");

    public static Rumor.UnlockLevel unlockLevel = Rumor.UnlockLevel.OVERWORLD;
    public static PageCompendium.UnlockLevel unlockLevel1 = PageCompendium.UnlockLevel.OVERWORLD;
    public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    public BteMobsMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        MinecraftForge.EVENT_BUS.register(this);
        BteMobsBlockEntities.register(bus);
        BteMobsBlocks.register(bus);
        BteMobsContainers.register(bus);
        BteMobsEntities.register(bus);
        BteMobsRecipeSerializers.register(bus);
        BteMobsRecipeTypes.register(bus);
        BteMobsBlocks.ITEMS.register(bus);

        SoundManager.SOUND_EVENTS.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, BteMobsClientConfig.SPEC);
        MinecraftForge.EVENT_BUS.addListener(BteCapability::registerCapabilities);
        INSTANCE.registerMessage(0, ShowDialogPacket.class, ShowDialogPacket::encode, ShowDialogPacket::decode, ShowDialogPacket::handle);
        INSTANCE.registerMessage(1, ActionPacket.class, ActionPacket::encode, ActionPacket::decode, ActionPacket::handle);
        INSTANCE.registerMessage(2, CheckUnlockRecipePacket.class, CheckUnlockRecipePacket::encode, CheckUnlockRecipePacket::decode, CheckUnlockRecipePacket::handle);
        INSTANCE.registerMessage(3, CraftItemPacket.class, CraftItemPacket::encode, CraftItemPacket::decode, CraftItemPacket::handle);
        INSTANCE.registerMessage(4, ToggleCraftButton.class, ToggleCraftButton::encode, ToggleCraftButton::decode, ToggleCraftButton::handle);
        INSTANCE.registerMessage(5, RenameItemPacket.class, RenameItemPacket::encode, RenameItemPacket::decode, RenameItemPacket::handle);

        INSTANCE.registerMessage(6, StartCraftingItemPacket.class, StartCraftingItemPacket::encode, StartCraftingItemPacket::decode, StartCraftingItemPacket::handle);
        INSTANCE.registerMessage(7, BlockUpdatePacket.class, BlockUpdatePacket::encode, BlockUpdatePacket::decode, BlockUpdatePacket::handle);
        INSTANCE.registerMessage(8, PlaceItemRecipePacket.class, PlaceItemRecipePacket::encode, PlaceItemRecipePacket::decode, PlaceItemRecipePacket::handle);
        INSTANCE.registerMessage(9, SyncPacket.class, SyncPacket::encode, SyncPacket::decode, SyncPacket::handle);
        INSTANCE.registerMessage(10, PartItemPacket.class, PartItemPacket::encode, PartItemPacket::decode, PartItemPacket::handle);
        INSTANCE.registerMessage(11, DirectionPacket.class, DirectionPacket::encode, DirectionPacket::decode, DirectionPacket::handle);
        INSTANCE.registerMessage(12, PlaceGhostRecipePacket.class, PlaceGhostRecipePacket::encode, PlaceGhostRecipePacket::decode, PlaceGhostRecipePacket::handle);
        INSTANCE.registerMessage(13, LastClickedRecipeUpdatePacket.class, LastClickedRecipeUpdatePacket::encode, LastClickedRecipeUpdatePacket::decode, LastClickedRecipeUpdatePacket::handle);
        INSTANCE.registerMessage(14,SyncUnlockLevelPacket.class,SyncUnlockLevelPacket::encode,SyncUnlockLevelPacket::decode,SyncUnlockLevelPacket::handle);
        INSTANCE.registerMessage(15,SyncRecipeManager.class,SyncRecipeManager::encode,SyncRecipeManager::decode,SyncRecipeManager::handle);
        INSTANCE.registerMessage(16,QuestActionPacket.class,QuestActionPacket::encode,QuestActionPacket::decode,QuestActionPacket::handle);
        INSTANCE.registerMessage(17,fr.shoqapik.btemobs.packets.SyncQuestsPacket.class,fr.shoqapik.btemobs.packets.SyncQuestsPacket::encode,fr.shoqapik.btemobs.packets.SyncQuestsPacket::decode,fr.shoqapik.btemobs.packets.SyncQuestsPacket::handle);
        INSTANCE.registerMessage(18,fr.shoqapik.btemobs.packets.QuestReadyPacket.class,fr.shoqapik.btemobs.packets.QuestReadyPacket::encode,fr.shoqapik.btemobs.packets.QuestReadyPacket::decode,fr.shoqapik.btemobs.packets.QuestReadyPacket::handle);
        INSTANCE.registerMessage(19,fr.shoqapik.btemobs.packets.WelcomePacket.class,fr.shoqapik.btemobs.packets.WelcomePacket::encode,fr.shoqapik.btemobs.packets.WelcomePacket::decode,fr.shoqapik.btemobs.packets.WelcomePacket::handle);
        INSTANCE.registerMessage(20,fr.shoqapik.btemobs.packets.WelcomeStepPacket.class,fr.shoqapik.btemobs.packets.WelcomeStepPacket::encode,fr.shoqapik.btemobs.packets.WelcomeStepPacket::decode,fr.shoqapik.btemobs.packets.WelcomeStepPacket::handle);
        INSTANCE.registerMessage(21,fr.shoqapik.btemobs.packets.WelcomeSkipPacket.class,fr.shoqapik.btemobs.packets.WelcomeSkipPacket::encode,fr.shoqapik.btemobs.packets.WelcomeSkipPacket::decode,fr.shoqapik.btemobs.packets.WelcomeSkipPacket::handle);
        INSTANCE.registerMessage(22,fr.shoqapik.btemobs.packets.WelcomeIntroSeenPacket.class,fr.shoqapik.btemobs.packets.WelcomeIntroSeenPacket::encode,fr.shoqapik.btemobs.packets.WelcomeIntroSeenPacket::decode,fr.shoqapik.btemobs.packets.WelcomeIntroSeenPacket::handle);
        INSTANCE.registerMessage(24,fr.shoqapik.btemobs.packets.WelcomeHintsPacket.class,fr.shoqapik.btemobs.packets.WelcomeHintsPacket::encode,fr.shoqapik.btemobs.packets.WelcomeHintsPacket::decode,fr.shoqapik.btemobs.packets.WelcomeHintsPacket::handle);
        INSTANCE.registerMessage(25,fr.shoqapik.btemobs.packets.WelcomeTourPacket.class,fr.shoqapik.btemobs.packets.WelcomeTourPacket::encode,fr.shoqapik.btemobs.packets.WelcomeTourPacket::decode,fr.shoqapik.btemobs.packets.WelcomeTourPacket::handle);
    }
    @OnlyIn(Dist.CLIENT)
    public static List<EnchantType> getEnchantType (Player player){
        List<EnchantType> types = new ArrayList<>();
        List<WarlockRecipe> recipes = getWarlockRecipe(player);
        for (Enchantment enchantment : ForgeRegistries.ENCHANTMENTS.getValues()){
            if(recipes.stream().anyMatch(warlockRecipe -> warlockRecipe.getEnchantment()==enchantment)){
                types.add(new EnchantType(Component.translatable(enchantment.getDescriptionId()),enchantment));
            }
        }
        return types;
    }

    public static <MSG> void sendToClient(MSG message, ServerPlayer player) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static <MSG> void sendToServer(MSG message) {
        INSTANCE.sendToServer(message);
    }

    public static <MSG> void sendToAllTracking(MSG message, LivingEntity entity) {
        INSTANCE.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }


    public static void handleActionPacket(ActionPacket msg, Supplier<NetworkEvent.Context> ctx) {

        if(msg.actionType.equals("open_craft")) {
            BteAbstractEntity bteAbstractEntity = (BteAbstractEntity) ctx.get().getSender().getLevel().getEntity(msg.entityId);
            if(bteAbstractEntity == null) return;
            switch (bteAbstractEntity.getNpcType()) {
                case BLACKSMITH -> {
                    NetworkHooks.openScreen(ctx.get().getSender(), new BlacksmithCraftProvider(msg.entityId));
                    handleUnlockRecipePacket(new CheckUnlockRecipePacket(), ctx);
                }
                case WARLOCK -> NetworkHooks.openScreen(ctx.get().getSender(), new WarlockCraftProvider(msg.entityId));
                case EXPLORER -> {
                    ((ExplorerEntity)bteAbstractEntity).openCraftGui(ctx.get().getSender());
                }
                case DRUID -> ((DruidEntity)bteAbstractEntity).openCraftGui(ctx.get().getSender());
            }
        }

        if(msg.actionType.equals("Discard")){
            Npc5Entity bteAbstractEntity = (Npc5Entity) ctx.get().getSender().getLevel().getEntity(msg.entityId);
            if(bteAbstractEntity == null) return;
            bteAbstractEntity.discardTime = 40;
            ctx.get().getSender().level.broadcastEntityEvent(bteAbstractEntity,(byte) 4);
        }
        if(msg.actionType.equals("open_repair")) {
            NetworkHooks.openScreen(ctx.get().getSender(), new SimpleMenuProvider((id, inventory, player) -> {
                Entity entity = ctx.get().getSender().getLevel().getEntity(msg.entityId);
                return new BlacksmithRepairMenu(id, inventory);
            }, Component.literal("Repair")));
        }

        if(msg.actionType.equals("potion")){
            BteAbstractEntity bteAbstractEntity = (BteAbstractEntity) ctx.get().getSender().getLevel().getEntity(msg.entityId);
            if(bteAbstractEntity instanceof WarlockEntity warlockEntity){
                warlockEntity.openPotionGui(ctx.get().getSender());
            }
        }
        if (msg.actionType.equals("upgrade")){
            // Bloqueada hasta completar la quest que la desbloquea (recompensa UNLOCK_OPTION_DIALOG "warlock:upgrade")
            RecipeCapability<?> actionCap = RecipeCapability.get(ctx.get().getSender());
            if (actionCap != null && !actionCap.isUnlockAction("warlock:upgrade")) return;
            BteAbstractEntity bteAbstractEntity = (BteAbstractEntity) ctx.get().getSender().getLevel().getEntity(msg.entityId);
            if(bteAbstractEntity instanceof WarlockEntity warlockEntity){
                warlockEntity.openUpgradeGui(ctx.get().getSender());
            }
        }
        if (msg.actionType.equals("remove")){
            BteAbstractEntity bteAbstractEntity = (BteAbstractEntity) ctx.get().getSender().getLevel().getEntity(msg.entityId);
            if(bteAbstractEntity instanceof WarlockEntity warlockEntity){
                warlockEntity.openRemoveGui(ctx.get().getSender());
            }
        }

    }

    public static IDrawable getPartialDrawable(IGuiHelper guiHelper, ResourceLocation textures) {
        int textureWidth = 512;
        int textureHeight = 512;

        IDrawableBuilder builder = guiHelper.drawableBuilder(textures,152, 0, 176, 83);
        builder.setTextureSize(textureWidth, textureHeight);
        return builder.build();
    }

    public static void handleUnlockRecipePacket(CheckUnlockRecipePacket msg, Supplier<NetworkEvent.Context> ctx) {
        List<Recipe<?>> recipes = new ArrayList<>();
        // Las tareas COLLECT ya no se recalculan en cada cambio de inventario: en cooperativo el estado es compartido y
        // alternaría entre los inventarios de los jugadores. Se recalculan al abrir la ventana de quests y al reclamar.

        checkStateRecipe(ctx.get().getSender(), BteMobsRecipeTypes.DRUID_RECIPE_TYPE.get(),new ArrayList<>());
        checkStateRecipe(ctx.get().getSender(), BteMobsRecipeTypes.WARLOCK_POTION_RECIPE.get(),new ArrayList<>());
        checkStateRecipe(ctx.get().getSender(), BteMobsRecipeTypes.EXPLORER_RECIPE_TYPE.get(),new ArrayList<>());

        List<Recipe<?>> list = new ArrayList<>(getServer().getRecipeManager().getAllRecipesFor(BteMobsRecipeTypes.BLACKSMITH_RECIPE.get()));
        list.addAll(ServerLifecycleHooks.getCurrentServer().getRecipeManager().getAllRecipesFor(BteMobsRecipeTypes.BLACKSMITH_UPGRADE_RECIPE.get()));

        // Recetas que heredan el bloqueo de una quest ya reclamada (mundos de antes de este cambio): se desbloquean ya
        fr.shoqapik.btemobs.capability.RecipeCapability<?> unlockCap = fr.shoqapik.btemobs.capability.RecipeCapability.get(ctx.get().getSender());
        if (unlockCap != null) {
            java.util.Map<ResourceLocation, fr.shoqapik.btemobs.quest.Quest> inherited = fr.shoqapik.btemobs.quest.QuestRecipeLocks.inheritedLocks(
                    getServer().getRecipeManager(), fr.shoqapik.btemobs.quest.QuestManager.getQuests());
            for (java.util.Map.Entry<ResourceLocation, fr.shoqapik.btemobs.quest.Quest> e : inherited.entrySet()) {
                if (ctx.get().getSender().getRecipeBook().contains(e.getKey())) continue;
                fr.shoqapik.btemobs.capability.QuestStateData st = unlockCap.findState(e.getValue().getId());
                if (st != null && st.isReclaim) getServer().getRecipeManager().byKey(e.getKey()).ifPresent(recipes::add);
            }
        }

        for(Recipe<?> recipe : list) {
            if(ctx.get().getSender().getRecipeBook().contains(recipe.getId())) continue;
            // Las recetas que son recompensa de una quest solo se desbloquean completándola
            if(fr.shoqapik.btemobs.quest.QuestRecipeLocks.isQuestLocked(recipe)) continue;
            if(recipe.getIngredients().stream().map(Ingredient::getItems).anyMatch(e->{
                for (ItemStack stack : e) {
                    if (ctx.get().getSender().getInventory().contains(stack)) {
                        return true;
                    }
                }
                return false;
            })){
                recipes.add(recipe);
            }
        }

        // Cooperativo: la receta se desbloquea para todos los jugadores
        RecipeSharing.unlockForEveryone(recipes);
    }

    public static <C extends Container,T extends Recipe<C>> void checkStateRecipe(ServerPlayer player,RecipeType<T> type,List<Recipe<?>> recipes){
        List<T> recipes2  = getServer().getRecipeManager().getAllRecipesFor(type);
        for (T recipe : recipes2){
            // Ya desbloqueada en el mundo: todos los jugadores la tienen (se reparte al desbloquear y al conectarse)
            if(ServerData.get().isUnlock(recipe)) continue;
            // Las recetas que son recompensa de una quest solo se desbloquean completándola
            if(fr.shoqapik.btemobs.quest.QuestRecipeLocks.isQuestLocked(recipe)) continue;
            if(recipe.getIngredients().stream().map(Ingredient::getItems).anyMatch(e->{
                for (ItemStack stack : e) {
                    if (player.getInventory().contains(stack)) {
                        return true;
                    }
                }
                return false;
            })){
                recipes.add(recipe);
            }
        }
        // Cooperativo: la receta se desbloquea para todos los jugadores
        RecipeSharing.unlockForEveryone(recipes);
    }

    public static void addRecipe(Player player,RecipeType<?> type, List<Recipe<?>> list){
        RecipeCapability cap = RecipeCapability.get(player);

        if(cap!=null){
            cap.addRecipesForType(type,list);
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static<C extends Container,T extends Recipe<C>> List<T> getListRecipe (RecipeType<T> type, Player player){
        List<T> list = new ArrayList<>();
        RecipeCapability<T> cap = RecipeCapability.get(player);
        if(cap!=null){
            if (cap.getRecipeManager().containsKey(type)) {
                list.addAll(cap.getRecipesForType(type));
            }
        }
        return list;
    }

    @OnlyIn(Dist.CLIENT)
    public static List<WarlockRecipe> getWarlockRecipe(Player player){
        return getListRecipe(BteMobsRecipeTypes.WARLOCK_RECIPE.get(),player);
    }



    public static void handleCraftItemPacket(CraftItemPacket msg, Supplier<NetworkEvent.Context> ctx){
        if(ctx.get().getSender().containerMenu instanceof BteAbstractCraftMenu){
            BteAbstractCraftMenu menu = (BteAbstractCraftMenu) ctx.get().getSender().containerMenu;
            Optional<? extends Recipe<?>> recipe = Optional.empty();
            if(msg.recipe != null) recipe = ctx.get().getSender().getServer().getRecipeManager().byKey(msg.recipe);
            menu.craftItemServer(ctx.get().getSender(), recipe, msg.skipAnimation, msg.builtInChoice);
        }
    }

    public static void handleRenameItemPacket(RenameItemPacket msg, Supplier<NetworkEvent.Context> ctx){
        AbstractContainerMenu $$2 = ctx.get().getSender().containerMenu;
        if ($$2 instanceof BlacksmithRepairMenu repairMenu) {
            if (!repairMenu.stillValid(ctx.get().getSender())) {
                LOGGER.debug("Player {} interacted with invalid menu {}", ctx.get().getSender(), repairMenu);
                return;
            }

            String s = SharedConstants.filterText(msg.getName());
            if (s.length() <= 50) {
                repairMenu.setItemName(s);
            }
        }
    }

    public static void handleLastClickedRecipeUpdatePacket(LastClickedRecipeUpdatePacket msg, Supplier<NetworkEvent.Context> ctx) {
        AbstractContainerMenu menu = ctx.get().getSender().containerMenu;
        if (menu instanceof WarlockCraftMenu warlockMenu) {
            if (!warlockMenu.stillValid(ctx.get().getSender())) {
                LOGGER.debug("Player {} interacted with invalid menu {}", ((NetworkEvent.Context) ctx.get()).getSender(), warlockMenu);
                return;
            }

            Optional<? extends Recipe<?>> recipe = Optional.empty();
            if (msg.recipe != null) recipe = ctx.get().getSender().getServer().getRecipeManager().byKey(msg.recipe);

            warlockMenu.clickedRecipe = recipe;
        }
    }

    public static MinecraftServer getServer() {
        return ServerLifecycleHooks.getCurrentServer();
    }


}
