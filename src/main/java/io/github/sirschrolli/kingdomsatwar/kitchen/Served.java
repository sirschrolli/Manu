package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Eine Speise mit eigenem 3D-Modell (2.0): wie man sie trägt, in wie viele Stücke man sie am Tisch teilt, wie breit und wie hoch ihr Modell ist
 * (Bildpunkte). Die Tabelle dazu ({@link ServedTable}) schreibt {@code tools/kueche/bauen.py} zusammen mit den Modellen – für die Speisen der Mod und
 * für das Essen von Minecraft.
 */
public record Served(Identifier id, Hold hold, int pieces, float width, float height) {
    /** So trägt man es: auf der flachen Hand, am Griff vor der Brust, am Stiel oder einfach in der Faust. */
    public enum Hold {
        PLATE, BOWL, BOARD, PAN, LOAF, MUG, BOTTLE, JAR, SKEWER, LOLLY, FRUIT;

        /** Teller, Schüssel, Brett, Pfanne und Laib trägt man auf der Hand vor sich her. */
        public boolean carried() {
            return this.ordinal() <= LOAF.ordinal();
        }

        /** Krug, Flasche und Glas hält man vor der Brust. */
        public boolean cup() {
            return this == MUG || this == BOTTLE || this == JAR;
        }
    }

    private static final Map<Identifier, Served> ALL = read();

    private static Map<Identifier, Served> read() {
        Map<Identifier, Served> map = new LinkedHashMap<>();
        for (String row : ServedTable.ROWS.split("\n")) {
            String[] cell = row.strip().split(" ");
            if (cell.length < 5) {
                continue;
            }
            Identifier id = Identifier.parse(cell[0]);
            map.put(id, new Served(id, Hold.valueOf(cell[1].toUpperCase(Locale.ROOT)), Integer.parseInt(cell[2]), Float.parseFloat(cell[3]), Float.parseFloat(cell[4])));
        }
        return map;
    }

    /** Alle Speisen der Tabelle (auch solche, die es als Gegenstand noch nicht gibt). */
    public static Collection<Served> all() {
        return ALL.values();
    }

    public static @Nullable Served of(Item item) {
        return ALL.get(BuiltInRegistries.ITEM.getKey(item));
    }

    public static @Nullable Served of(ItemStack stack) {
        return stack.isEmpty() ? null : of(stack.getItem());
    }

    /** Teilt man es am Tisch in mehrere Stücke (große Platten, Torten, Braten)? */
    public boolean shared() {
        return this.pieces > 1;
    }

    /** So groß steht es auf dem Tisch (Maßstab des Modells): Große Platten füllen fast den ganzen Block, ein Teller nur den halben. */
    public float scale() {
        if (this.shared()) {
            return 0.82f;
        }
        return switch (this.hold) {
            case PLATE, BOARD -> 0.56f;
            case BOWL, PAN -> 0.52f;
            case LOAF -> 0.54f;
            case MUG, BOTTLE, JAR -> 0.5f;
            case SKEWER -> 0.55f;
            case LOLLY -> 0.42f;
            case FRUIT -> 0.42f;
        };
    }

    /** Wie weit es vom eigenen Mittelpunkt reicht, wenn es auf dem Tisch steht (Bildpunkte, höchstens ein halber Block). */
    public float radius() {
        return Math.min(8.0f, Math.max(1.5f, this.width * this.scale() / 2.0f));
    }

    /** Wie hoch es auf dem Tisch steht (Bildpunkte). */
    public float top() {
        return Math.max(1.0f, this.height * this.scale());
    }
}
