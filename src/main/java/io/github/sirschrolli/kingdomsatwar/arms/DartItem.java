package io.github.sirschrolli.kingdomsatwar.arms;

import net.minecraft.world.item.Item;

/** Ein Pfeil für das Blasrohr (seit 2.0): gewöhnlich, giftig oder einschläfernd. */
public class DartItem extends Item {
    public enum Kind {
        PLAIN(4.0f), POISON(2.0f), SLEEP(0.0f);

        /** Schaden bei vollem Atem. */
        public final float damage;

        Kind(float damage) {
            this.damage = damage;
        }

        public static Kind byId(int id) {
            Kind[] all = values();
            return all[Math.floorMod(id, all.length)];
        }
    }

    private final Kind kind;

    public DartItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return this.kind;
    }
}
