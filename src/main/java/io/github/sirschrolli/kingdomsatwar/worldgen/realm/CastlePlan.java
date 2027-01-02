package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Der Bauplan des Sitzes eines Reichs (seit 3.0): wie groß der ebene Bauplatz ist, wo das Reichsbanner hängt (dort wird die Burg
 * erobert), wo Thron und Schatztruhe stehen, wo die Besatzung wacht, und wie die Burg gebaut wird. Eigene Koordinaten: Mitte des
 * Hofs bei (0, 0, 0), y = 0 ist die oberste Schicht des Hofs, das Tor liegt im Süden (+z).
 */
public interface CastlePlan {
    /** Halbe Kantenlänge des ebenen Bauplatzes (vom Mittelpunkt aus). */
    int platform();

    /** Breite des Übergangs vom Bauplatz ins umliegende Gelände. */
    int blend();

    /** Wie weit die Burg samt Übergang vom Mittelpunkt reicht. */
    default int reach() {
        return this.platform() + this.blend() + 1;
    }

    /** Wie hoch die Burg über den Hof reicht (Fahnen eingeschlossen). */
    int height();

    /**
     * Passt sich die Burg selbst dem Gelände an (Fundamente bis zum Boden, nur der Hof eingeebnet)? Sonst ebnet das Bauteil vorher
     * einen Bauplatz mit Übergang ein (die Stammburgen der großen Reiche, wie eh und je).
     */
    default boolean adaptsTerrain() {
        return false;
    }

    /** Mitte des dreibahnigen Reichsbanners (hier wird die Burg erobert). */
    BlockPos standard();

    /** Wo der Thron steht. */
    BlockPos throne();

    /** Die Schatztruhe des Herrschers (hierhin fließt nach der Eroberung der Tribut). */
    BlockPos treasury();

    /** Wo der Gesandte des Reichs steht (seit 3.0.2): neben dem Herrscher, zwei Schritte vor dem Thron und zwei zur Seite. */
    default BlockPos envoy() {
        return this.throne().offset(2, -1, 2);
    }

    /** Wo die Besatzung steht. */
    List<RealmCastle.Post> posts();

    /**
     * Die Besatzung eines bestimmten Reichs: Ist es schwach besetzt, bleibt jeder dritte Posten der Fußknechte und Schützen leer
     * (Herrscher, Ritter und Hauptmann stehen immer).
     */
    default List<RealmCastle.Post> garrison(Realm realm) {
        List<RealmCastle.Post> all = this.posts();
        if (!realm.has(Realm.Trait.UNDERMANNED)) {
            return all;
        }
        List<RealmCastle.Post> out = new java.util.ArrayList<>();
        int plain = 0;
        for (RealmCastle.Post post : all) {
            boolean simple = post.role().equals("footman") || post.role().equals("archer") || post.role().equals("crossbowman");
            if (simple && plain++ % 3 == 2) {
                continue;
            }
            out.add(post);
        }
        return List.copyOf(out);
    }

    /** Baut die Burg in der Bauweise {@code style} (bei den großen Reichen immer die eigene, sonst nach dem Klima am Sitz). */
    void build(VillageBuilder b, Realm realm, CastleStyle style, CastleStyle.Climate climate, ResourceKey<LootTable> treasury,
            ResourceKey<LootTable> armory, ResourceKey<LootTable> stores);

    /** Der Bauplan eines Reichs: die Stammburg der großen Reiche, sonst der eigene Entwurf des Reichs (seit 3.0). */
    static CastlePlan of(Realm realm) {
        return realm.great() ? RealmCastle.PLAN : CastleDesign.of(realm);
    }
}
