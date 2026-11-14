package fr.shoqapik.btemobs.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.shoqapik.btemobs.compat.dungeons.BuiltInConflicts;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Aviso modal de la mejora de Anna cuando el objeto mejorado trae un encantamiento incorporado (Dungeons Gear)
 * incompatible con uno de los que se copian de la base: "Sharpness II y Smite I son incompatibles, elige cuál
 * conservar". Se dibuja encima de la pantalla de crafteo y bloquea el resto mientras está abierto.
 */
@OnlyIn(Dist.CLIENT)
public class BuiltInConflictDialog {

    private static final int PAD = 8;
    private static final int BUTTON_H = 20;
    private static final int GAP = 4;

    private final Font font;
    private final Component title;
    private final List<FormattedCharSequence> body;
    private final Component note;
    private final Button keepEnchanted;
    private final Button keepBuiltIn;
    private final Button cancel;
    private final int x, y, w, h;

    public BuiltInConflictDialog(Font font, int screenW, int screenH, List<BuiltInConflicts.Conflict> conflicts,
                                 IntConsumer onChoice, Runnable onCancel) {
        this.font = font;
        MutableComponent enchanted = names(conflicts, true);
        MutableComponent builtIn = names(conflicts, false);

        this.w = Math.min(280, screenW - 20);
        this.title = Component.translatable("gui.bte_mobs.builtin_conflict.title").withStyle(ChatFormatting.GOLD);
        this.body = font.split(Component.translatable("gui.bte_mobs.builtin_conflict.body",
                enchanted.copy().withStyle(ChatFormatting.AQUA), builtIn.copy().withStyle(ChatFormatting.GOLD)), w - 2 * PAD);
        this.note = Component.translatable("gui.bte_mobs.builtin_conflict.note").withStyle(ChatFormatting.GRAY);

        int textH = 12 + body.size() * 10 + 4 + 10 + 6;
        this.h = PAD + textH + 3 * BUTTON_H + 2 * GAP + PAD;
        this.x = (screenW - w) / 2;
        this.y = Math.max(4, (screenH - h) / 2);

        int bx = x + PAD, bw = w - 2 * PAD, by = y + PAD + textH;
        this.keepEnchanted = new Button(bx, by, bw, BUTTON_H,
                Component.translatable("gui.bte_mobs.builtin_conflict.keep_enchanted", enchanted),
                b -> onChoice.accept(BuiltInConflicts.KEEP_ENCHANTED));
        this.keepBuiltIn = new Button(bx, by + BUTTON_H + GAP, bw, BUTTON_H,
                Component.translatable("gui.bte_mobs.builtin_conflict.keep_builtin", builtIn),
                b -> onChoice.accept(BuiltInConflicts.KEEP_BUILT_IN));
        this.cancel = new Button(bx + bw / 4, by + 2 * (BUTTON_H + GAP), bw / 2, BUTTON_H,
                CommonComponents.GUI_CANCEL, b -> onCancel.run());
    }

    /** "Sharpness II" o "Sharpness II, Power I" (sin repetir), de un lado del conflicto. */
    private static MutableComponent names(List<BuiltInConflicts.Conflict> conflicts, boolean enchantedSide) {
        Map<Object, MutableComponent> unique = new LinkedHashMap<>();
        for (BuiltInConflicts.Conflict c : conflicts) {
            if (enchantedSide) unique.putIfAbsent(c.enchanted(), BuiltInConflicts.name(c.enchanted(), c.level()));
            else unique.putIfAbsent(c.builtIn(), BuiltInConflicts.name(c.builtIn(), c.builtInLevel()));
        }
        MutableComponent out = Component.empty();
        boolean first = true;
        for (MutableComponent name : unique.values()) {
            if (!first) out.append(", ");
            out.append(name);
            first = false;
        }
        return out;
    }

    public void render(PoseStack stack, int mx, int my, float partialTick, int screenW, int screenH) {
        stack.pushPose();
        stack.translate(0, 0, 500);
        GuiComponent.fill(stack, 0, 0, screenW, screenH, 0xA0000000);
        // Marco
        GuiComponent.fill(stack, x - 1, y - 1, x + w + 1, y + h + 1, 0xFF8800CC);
        GuiComponent.fill(stack, x, y, x + w, y + h, 0xF0140A1E);

        int ty = y + PAD;
        GuiComponent.drawCenteredString(stack, font, title, x + w / 2, ty, 0xFFFFFF);
        ty += 12;
        for (FormattedCharSequence line : body) {
            font.drawShadow(stack, line, x + (w - font.width(line)) / 2f, ty, 0xFFFFFF);
            ty += 10;
        }
        ty += 4;
        GuiComponent.drawCenteredString(stack, font, note, x + w / 2, ty, 0xFFFFFF);

        keepEnchanted.render(stack, mx, my, partialTick);
        keepBuiltIn.render(stack, mx, my, partialTick);
        cancel.render(stack, mx, my, partialTick);
        stack.popPose();
    }

    /** Siempre true: mientras está abierto, nada más de la pantalla recibe clics. */
    public boolean mouseClicked(double mx, double my, int button) {
        if (keepEnchanted.mouseClicked(mx, my, button)) return true;
        if (keepBuiltIn.mouseClicked(mx, my, button)) return true;
        cancel.mouseClicked(mx, my, button);
        return true;
    }

    /** Escape cancela; el resto de teclas se bloquea. */
    public boolean keyPressed(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) cancel.onPress();
        return true;
    }
}
