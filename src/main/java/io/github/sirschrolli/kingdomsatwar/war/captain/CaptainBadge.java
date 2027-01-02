package io.github.sirschrolli.kingdomsatwar.war.captain;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/**
 * Was alle Zuschauer von einem Hauptmann mit Namen wissen (Teil 10): Name, Beiname, Rang, Narben, Waffe. Reist als kurze Zeile mit dem Lebewesen
 * ({@code Name;f|m;Eigenart;Stufe;Narben;Waffe;Gesicht}).
 *
 * @param scars Bits: {@link #SCARS}
 * @param face  daraus würfelt das Spiel Gesicht, Haar und Bart (immer dieselben)
 */
public record CaptainBadge(String name, boolean female, Quirk quirk, int level, int scars, CaptainKit kit, int face) {
    /** Die Narben in der Reihenfolge ihrer Bits (Stücke des Kleiderschranks der Leute). */
    public static final String[] SCARS = {"scar_cheek", "scar_brow", "scar_nose", "scar_burn", "scar_eye"};
    /** Höchste Stufe. */
    public static final int TOP = 10;

    private static final Map<String, CaptainBadge> KNOWN = new ConcurrentHashMap<>();

    public String write() {
        return this.name + ";" + (this.female ? "f" : "m") + ";" + this.quirk.id() + ";" + this.level + ";" + this.scars + ";" + this.kit.id() + ";" + this.face;
    }

    public static @Nullable CaptainBadge read(String line) {
        if (line.isEmpty()) {
            return null;
        }
        CaptainBadge known = KNOWN.get(line);
        if (known != null) {
            return known;
        }
        String[] part = line.split(";");
        Quirk quirk = part.length < 7 ? null : Quirk.byId(part[2]);
        if (quirk == null) {
            return null;
        }
        try {
            CaptainBadge badge = new CaptainBadge(part[0], part[1].equals("f"), quirk, Integer.parseInt(part[3]), Integer.parseInt(part[4]), CaptainKit.byId(part[5]), Integer.parseInt(part[6]));
            if (KNOWN.size() > 512) {
                KNOWN.clear();
            }
            KNOWN.put(line, badge);
            return badge;
        } catch (NumberFormatException broken) {
            return null;
        }
    }

    /** 0: Hauptmann, 1: Feldhauptmann, 2: Feldherr. */
    public int rank() {
        return rank(this.level);
    }

    public static int rank(int level) {
        return level >= 6 ? 2 : level >= 3 ? 1 : 0;
    }

    /** „Wulfram der Fuchs“. */
    public MutableComponent fullName() {
        return fullName(this.name, this.quirk, this.female);
    }

    public static MutableComponent fullName(String name, Quirk quirk, boolean female) {
        return Component.translatable("captain.kingdomsatwar.name", name, quirk.epithet(female));
    }

    /** „Feldhauptmann“, „Feldherrin“. */
    public Component title() {
        return title(this.level, this.female);
    }

    public static Component title(int level, boolean female) {
        return Component.translatable("captain.kingdomsatwar.rank." + rank(level) + (female ? ".her" : ".his"));
    }
}
