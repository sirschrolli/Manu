package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import net.minecraft.resources.Identifier;

/**
 * Die Häute der Krieger, wie sie bis 1.1 aussahen (seit 2.0 trägt sie nur noch, wer mit dem Soldatenmodell gezeichnet wird: die Ritter der
 * Turniere). Die Truppen selbst zeichnet {@link io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.TroopRenderer}.
 */
public final class RealmWarriorRenderer {
    private RealmWarriorRenderer() {}

    /**
     * Die Haut eines Kriegers: die großen Reiche haben je einen eigenen Satz, die kleineren Reiche (seit 3.0) tragen den Wappenrock
     * in der Farbe ihres Feldes.
     */
    public static Identifier texture(Realm realm, WarriorRole role, int variant) {
        if (!realm.great()) {
            return KingdomsAtWar.id("textures/entity/realm/lesser/" + realm.field().getSerializedName() + "/" + role.id() + "_" + (variant + 1) + ".png");
        }
        return KingdomsAtWar.id("textures/entity/realm/" + realm.id() + "/" + role.id() + "_" + (variant + 1) + ".png");
    }
}
