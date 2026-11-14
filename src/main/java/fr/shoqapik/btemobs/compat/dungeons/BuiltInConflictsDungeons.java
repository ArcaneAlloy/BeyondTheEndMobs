package fr.shoqapik.btemobs.compat.dungeons;

import com.infamous.dungeons_libraries.capabilities.builtinenchants.BuiltInEnchantments;
import com.infamous.dungeons_libraries.capabilities.builtinenchants.BuiltInEnchantmentsHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parte de BuiltInConflicts que usa Dungeons Libraries: solo se carga si el mod está. */
public final class BuiltInConflictsDungeons {

    private BuiltInConflictsDungeons() {}

    static List<BuiltInConflicts.Conflict> find(ItemStack stack) {
        BuiltInEnchantments cap = BuiltInEnchantmentsHelper.getBuiltInEnchantmentsCapability(stack);
        if (cap == null || !cap.hasBuiltInEnchantment()) return List.of();
        // Encantamientos del NBT del objeto (los incorporados no están ahí)
        Map<Enchantment, Integer> enchanted = EnchantmentHelper.deserializeEnchantments(stack.getEnchantmentTags());
        if (enchanted.isEmpty()) return List.of();
        List<BuiltInConflicts.Conflict> conflicts = new ArrayList<>();
        for (EnchantmentInstance builtIn : cap.getAllBuiltInEnchantmentInstances()) {
            for (Map.Entry<Enchantment, Integer> e : enchanted.entrySet()) {
                Enchantment ench = e.getKey();
                if (ench != builtIn.enchantment && !ench.isCompatibleWith(builtIn.enchantment)) {
                    conflicts.add(new BuiltInConflicts.Conflict(ench, e.getValue(), builtIn.enchantment, builtIn.level));
                }
            }
        }
        return conflicts;
    }

    /** Conserva los encantados: los incorporados en conflicto quedan anulados en este objeto. */
    static ItemStack keepEnchanted(ItemStack stack, List<BuiltInConflicts.Conflict> conflicts) {
        ItemStack result = stack.copy();
        CompoundTag tag = result.getOrCreateTag();
        ListTag list = tag.getList(BuiltInConflicts.SUPPRESSED_TAG, Tag.TAG_STRING);
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < list.size(); i++) ids.add(list.getString(i));
        for (BuiltInConflicts.Conflict c : conflicts) {
            ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey(c.builtIn());
            if (id != null && ids.add(id.toString())) list.add(StringTag.valueOf(id.toString()));
        }
        tag.put(BuiltInConflicts.SUPPRESSED_TAG, list);
        return result;
    }

    /** Conserva los incorporados: se quitan los encantamientos en conflicto. */
    static ItemStack keepBuiltIn(ItemStack stack, List<BuiltInConflicts.Conflict> conflicts) {
        ItemStack result = stack.copy();
        Map<Enchantment, Integer> enchanted = EnchantmentHelper.deserializeEnchantments(result.getEnchantmentTags());
        for (BuiltInConflicts.Conflict c : conflicts) enchanted.remove(c.enchanted());
        EnchantmentHelper.setEnchantments(enchanted, result);
        return result;
    }

    /**
     * Quita del capability los incorporados que el jugador anuló en este objeto (lista SUPPRESSED_TAG del NBT). Lo
     * llama BuiltInEnchantmentsSuppressMixin cada vez que Dungeons Libraries consulta los incorporados: efecto en
     * combate, tooltip naranja y proyectiles, en servidor y en cliente (el NBT sí se sincroniza; el capability no).
     */
    static void applySuppression(ItemStack stack, BuiltInEnchantments cap) {
        CompoundTag tag = stack.getTag();
        if (cap == null || tag == null || !tag.contains(BuiltInConflicts.SUPPRESSED_TAG, Tag.TAG_LIST)) return;
        ListTag list = tag.getList(BuiltInConflicts.SUPPRESSED_TAG, Tag.TAG_STRING);
        if (list.isEmpty() || !cap.hasBuiltInEnchantment()) return;
        List<ResourceLocation> sources = new ArrayList<>(cap.getAllBuiltInEnchantmentInstancesPerSource().keySet());
        for (int i = 0; i < list.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(list.getString(i));
            Enchantment ench = id == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(id);
            if (ench == null || !cap.hasBuiltInEnchantment(ench)) continue;
            for (ResourceLocation source : sources) cap.removeBuiltInEnchantment(source, ench);
        }
    }

    /** Entrada pública para el mixin (que no está en este paquete). */
    public static void suppress(ItemStack stack, BuiltInEnchantments cap) {
        applySuppression(stack, cap);
    }
}
