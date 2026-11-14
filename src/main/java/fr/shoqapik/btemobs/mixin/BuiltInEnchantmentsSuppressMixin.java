package fr.shoqapik.btemobs.mixin;

import com.infamous.dungeons_libraries.capabilities.builtinenchants.BuiltInEnchantments;
import fr.shoqapik.btemobs.compat.dungeons.BuiltInConflictsDungeons;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dungeons Libraries 1.19.2-3.0.12: todo lo que lee los encantamientos incorporados (nivel en combate,
 * EnchantmentHelperMixin; tooltip naranja, DescriptionHelper; proyectiles; Dungeons Gear) pasa por
 * BuiltInEnchantmentsHelper.getBuiltInEnchantmentsCapability. A la salida se quitan los que el jugador anuló al elegir
 * conservar su encantamiento en la mejora de Anna (ver BuiltInConflicts). La lista va en el NBT del objeto, que llega
 * al cliente; el capability no se sincroniza, por eso no basta con quitarlos en el servidor.
 *
 * Verificado por desensamblado de dungeons_libraries-1.19.2-3.0.12-beta-all.jar.
 */
@Pseudo
@Mixin(targets = "com.infamous.dungeons_libraries.capabilities.builtinenchants.BuiltInEnchantmentsHelper", remap = false)
public abstract class BuiltInEnchantmentsSuppressMixin {

    @Inject(method = "getBuiltInEnchantmentsCapability", at = @At("RETURN"), remap = false)
    private static void bte_mobs$suppress(ItemStack stack, CallbackInfoReturnable<BuiltInEnchantments> cir) {
        BuiltInConflictsDungeons.suppress(stack, cir.getReturnValue());
    }
}
