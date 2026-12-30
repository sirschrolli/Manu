package io.github.sirschrolli.kingdomsatwar.client.sound;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Mitschrift für die Hörproben (nur in den Vorführungen {@code klang…}): was wann wo klang und wohin der Spieler sah. Im normalen Spiel aus. */
public final class Trace {
    public static final boolean ON = System.getProperty("kingdomsatwar.showcase", "").contains("klang");

    private Trace() {}

    /** Ein Laut beginnt. */
    public static void sound(String name, Vec3 at, float loud, float dull) {
        if (ON) {
            write("+ %d %s %.1f %.1f %.1f %.2f %.2f", System.currentTimeMillis(), name, at.x, at.y, at.z, loud, dull);
        }
    }

    /** Etwas zieht vorbei und ist gerade hier. */
    public static void flies(int id, String name, Vec3 at) {
        if (ON) {
            write("~ %d %s %.1f %.1f %.1f %d", System.currentTimeMillis(), name, at.x, at.y, at.z, id);
        }
    }

    /** Etwas rauscht ständig von dort (Wasserfall, Brandung, Lava). */
    public static void steady(String name, Vec3 at, float loud) {
        if (ON) {
            write("o %d %s %.1f %.1f %.1f %.2f", System.currentTimeMillis(), name, at.x, at.y, at.z, loud);
        }
    }

    /** Wo der Spieler steht und wohin er sieht. */
    public static void look(Minecraft minecraft) {
        if (ON && minecraft.player != null) {
            Vec3 ear = Hearing.ear(minecraft);
            write("b %d %.1f %.1f %.1f %.1f", System.currentTimeMillis(), ear.x, ear.y, ear.z, minecraft.player.getYRot());
        }
    }

    /** Eine Aufnahme beginnt bei dieser Sekunde des Bandes. */
    public static void mark(String name, double tape) {
        if (ON) {
            write("von %d %s %.3f", System.currentTimeMillis(), name, tape);
        }
    }

    private static void write(String form, Object... values) {
        KingdomsAtWar.LOGGER.info("[SPUR] {}", String.format(Locale.ROOT, form, values));
    }
}
