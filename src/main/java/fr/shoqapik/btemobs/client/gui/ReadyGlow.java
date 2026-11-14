package fr.shoqapik.btemobs.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Chispas doradas sobre un botón de quest que ya se puede completar: nacen por el borde, suben flotando, parpadean y se
 * desvanecen, y el borde del botón late en dorado. Se dibuja con la propia GUI (no son partículas del mundo) y va por
 * tiempo real, así que se ve igual a cualquier FPS. Llamar al final del renderButton del botón.
 */
public final class ReadyGlow {

    /** Colores (RGB) de las chispas: oro, amarillo claro y casi blanco. */
    private static final int[] COLORS = {0xFFD23F, 0xFFF0A0, 0xFFFFE8, 0xFFB627};
    /** Chispas por segundo y por cada 100 px de perímetro. */
    private static final float SPAWN_RATE = 9f;
    private static final int MAX_SPARKS = 40;

    private static final class Spark {
        float x, y, vx, vy, age, life, phase;
        int color;
        boolean big;
    }

    private static final class State {
        final List<Spark> sparks = new ArrayList<>();
        final RandomSource random = RandomSource.create();
        long last;
        float spawn;
    }

    /** Estado de cada botón (se libera solo cuando el botón desaparece). */
    private static final Map<Object, State> STATES = new WeakHashMap<>();

    private ReadyGlow() {}

    public static void render(PoseStack stack, Object button, int x, int y, int w, int h) {
        State s = STATES.computeIfAbsent(button, k -> new State());
        long now = Util.getMillis();
        // Si el botón no se ha dibujado en un rato (lista desplazada, otra quest...), se retoma sin "ráfaga"
        float dt = s.last == 0 || now - s.last > 250 ? 0f : (now - s.last) / 1000f;
        s.last = now;

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        // Borde que late en dorado
        float t = now / 1000f;
        int borderAlpha = (int) (90 + 80 * Mth.sin(t * 4.0f));
        int border = (borderAlpha << 24) | 0xFFD23F;
        GuiComponent.fill(stack, x - 1, y - 1, x + w + 1, y, border);
        GuiComponent.fill(stack, x - 1, y + h, x + w + 1, y + h + 1, border);
        GuiComponent.fill(stack, x - 1, y, x, y + h, border);
        GuiComponent.fill(stack, x + w, y, x + w + 1, y + h, border);

        // Nuevas chispas, repartidas por el perímetro
        s.spawn += dt * SPAWN_RATE * (2 * (w + h)) / 100f;
        while (s.spawn >= 1f) {
            s.spawn -= 1f;
            if (s.sparks.size() < MAX_SPARKS) s.sparks.add(spawn(s.random, w, h));
        }

        Iterator<Spark> it = s.sparks.iterator();
        while (it.hasNext()) {
            Spark p = it.next();
            p.age += dt;
            if (p.age >= p.life) { it.remove(); continue; }
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy *= 1f - 0.6f * dt;   // frena un poco al subir

            float k = p.age / p.life;
            float alpha = k < 0.15f ? k / 0.15f : (k > 0.6f ? (1f - k) / 0.4f : 1f);
            alpha *= 0.65f + 0.35f * Mth.sin(p.age * 18f + p.phase);   // parpadeo
            int a = Mth.clamp((int) (alpha * 255), 0, 255);
            if (a < 8) continue;

            stack.pushPose();
            stack.translate(x + p.x, y + p.y, 0);
            int core = (a << 24) | p.color;
            GuiComponent.fill(stack, 0, 0, 1, 1, core);
            if (p.big) {
                // Estrellita: brazos más tenues alrededor del centro
                int arm = ((a * 3 / 5) << 24) | p.color;
                GuiComponent.fill(stack, -1, 0, 0, 1, arm);
                GuiComponent.fill(stack, 1, 0, 2, 1, arm);
                GuiComponent.fill(stack, 0, -1, 1, 0, arm);
                GuiComponent.fill(stack, 0, 1, 1, 2, arm);
            }
            stack.popPose();
        }
    }

    /** Chispa nueva en un punto del borde: sobre todo por arriba, también por los lados y algo por abajo. */
    private static Spark spawn(RandomSource r, int w, int h) {
        Spark p = new Spark();
        float side = r.nextFloat();
        if (side < 0.5f) {             // arriba
            p.x = r.nextFloat() * w; p.y = 0;
        } else if (side < 0.7f) {      // izquierda
            p.x = 0; p.y = r.nextFloat() * h;
        } else if (side < 0.9f) {      // derecha
            p.x = w; p.y = r.nextFloat() * h;
        } else {                       // abajo
            p.x = r.nextFloat() * w; p.y = h;
        }
        p.vx = (r.nextFloat() - 0.5f) * 8f;
        p.vy = -(6f + r.nextFloat() * 12f);
        p.life = 0.7f + r.nextFloat() * 0.9f;
        p.phase = r.nextFloat() * Mth.TWO_PI;
        p.color = COLORS[r.nextInt(COLORS.length)];
        p.big = r.nextFloat() < 0.3f;
        return p;
    }
}
