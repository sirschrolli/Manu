package io.github.sirschrolli.kingdomsatwar.war.honour;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Eine Heldentat, für die ein Soldat einen Orden verdient (seit 2.0, Teil 10). Jeder Orden hat sein Zeichen und seine Farbe; am Soldaten hängt er an der goldenen Ordenskette, immer an
 * derselben Stelle.
 */
public enum Deed {
    /** Er hat einen Anführer besiegt: einen Hauptmann, einen Herrscher oder einen Boss. */
    CROWN(0xC4202C),
    /** Er hat seinem Herrn das Leben gerettet. */
    SHIELD(0x2F63C4),
    /** Er hat schwer verwundet weitergekämpft und gesiegt. */
    BEAR(0x7A4A24),
    /** Er hat dreißig Gegner besiegt. */
    SWORDS(0xE8E2D2),
    /** Er stand zuerst im Thronsaal einer eroberten Burg. */
    TOWER(0x3F8A4A);

    private static final Deed[] ALL = values();
    /** So viele Gegner braucht es für die Schwerter. */
    public static final int FOES = 30;

    private final int color;

    Deed(int color) {
        this.color = color;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    public int color() {
        return this.color;
    }

    /** „Kronenorden“. */
    public Component title() {
        return Component.translatable("honour.kingdomsatwar.medal." + this.id());
    }

    /** Wofür: „hat Graf Gernot besiegt“. */
    public Component reason(String foe) {
        return this == CROWN && !foe.isEmpty() ? Component.translatable("honour.kingdomsatwar.deed.crown.named", foe) : Component.translatable("honour.kingdomsatwar.deed." + this.id(), FOES);
    }

    /** Alle aus einer Reihe von Bits. */
    public static List<Deed> of(int bits) {
        List<Deed> out = new ArrayList<>();
        for (Deed deed : ALL) {
            if ((bits & deed.bit()) != 0) {
                out.add(deed);
            }
        }
        return out;
    }

    public static @Nullable Deed first(int bits) {
        List<Deed> all = of(bits);
        return all.isEmpty() ? null : all.getFirst();
    }
}
