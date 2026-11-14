package fr.shoqapik.btemobs.compat.dungeons;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.fml.ModList;

import java.util.List;

/**
 * Conflictos entre los encantamientos de un objeto y sus encantamientos incorporados de Dungeons Gear (los naranjas,
 * "Built-in Enchantments" de Dungeons Libraries).
 * <p>
 * Al mejorar un arma con Anna, el resultado copia los encantamientos de la base. Si el resultado trae de serie un
 * encantamiento incorporado incompatible con alguno de ellos (Katana con Sharpness → Dark Katana con Smite I
 * incorporado), el jugador elige cuál conservar antes de craftear:
 * <ul>
 *   <li>KEEP_ENCHANTED: se conserva el encantado y el incorporado queda anulado en ese objeto (lista en su NBT,
 *   que también llega al cliente; ver BuiltInEnchantmentsSuppressMixin).</li>
 *   <li>KEEP_BUILT_IN: se conserva el incorporado y se quita el encantado.</li>
 * </ul>
 * Sin Dungeons Libraries no hay incorporados y todo esto no hace nada.
 */
public final class BuiltInConflicts {

    public static final int NO_CHOICE = 0;
    public static final int KEEP_ENCHANTED = 1;
    public static final int KEEP_BUILT_IN = 2;

    /** Lista (en el NBT del objeto) de los incorporados anulados por el jugador. */
    public static final String SUPPRESSED_TAG = "BteSuppressedBuiltIn";

    /** Un encantamiento del objeto incompatible con uno incorporado. */
    public record Conflict(Enchantment enchanted, int level, Enchantment builtIn, int builtInLevel) {}

    private static Boolean loaded = null;

    private BuiltInConflicts() {}

    private static boolean dungeonsLibraries() {
        if (loaded == null) loaded = ModList.get() != null && ModList.get().isLoaded("dungeons_libraries");
        return loaded;
    }

    public static List<Conflict> find(ItemStack stack) {
        if (stack.isEmpty() || !dungeonsLibraries()) return List.of();
        return BuiltInConflictsDungeons.find(stack);
    }

    /**
     * El objeto con la elección aplicada, el mismo si no hay conflicto, o null si hay conflicto y no se ha elegido
     * (entonces no se craftea).
     */
    public static ItemStack resolve(ItemStack stack, int choice) {
        List<Conflict> conflicts = find(stack);
        if (conflicts.isEmpty()) return stack;
        if (choice == KEEP_ENCHANTED) return BuiltInConflictsDungeons.keepEnchanted(stack, conflicts);
        if (choice == KEEP_BUILT_IN) return BuiltInConflictsDungeons.keepBuiltIn(stack, conflicts);
        return null;
    }

    /** "Sharpness II" (sin nivel si el encantamiento solo tiene uno). */
    public static MutableComponent name(Enchantment enchantment, int level) {
        MutableComponent name = Component.translatable(enchantment.getDescriptionId());
        if (level != 1 || enchantment.getMaxLevel() != 1) {
            name.append(" ").append(Component.translatable("enchantment.level." + level));
        }
        return name;
    }
}
