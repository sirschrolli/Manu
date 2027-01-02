package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import io.github.sirschrolli.kingdomsatwar.gardens.GardenerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jspecify.annotations.Nullable;

/** Zeichnet die Gärtnerin der Hängenden Gärten (seit 2.0): mit der Kanne aus Kupfer, dem Korb voller Blumen oder mit leeren Händen. */
public class GardenerRenderer extends CivilRenderer<GardenerEntity> {
    public GardenerRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** Die Nummer ihrer Haut, ihrer Haare und Augen in {@code TroopData.PEOPLE}: hell, rot, grün. */
    private static final int REDHEAD = 4;

    /** Es gibt nur eine Rosalinde: Sie sieht immer gleich aus. */
    @Override
    TroopLook dress(GardenerEntity who, TroopRenderState state, String kind, @Nullable String weapon) {
        super.dress(who, state, kind, weapon);
        state.folk = TroopTextures.folk(REDHEAD);
        return TroopLook.dignitary("gardener", true, 0, "f1", "tail", null, weapon == null || weapon.isEmpty() || weapon.equals(EMPTY) ? null : weapon, kind);
    }

    @Override
    @Nullable String weapon(GardenerEntity who) {
        return switch (who.tool()) {
            case CAN -> "wt_can";
            case BASKET -> "k_flowers";
            case NONE -> EMPTY;
        };
    }

    @Override
    @Nullable String stance(GardenerEntity who) {
        String told = who.posture();
        if (told != null) {
            return told;
        }
        return who.tool() == GardenerEntity.Tool.CAN ? "steht_kanne" : who.tool() == GardenerEntity.Tool.BASKET ? "steht" : super.stance(who);
    }

    @Override
    @Nullable String gait(GardenerEntity who) {
        return who.tool() == GardenerEntity.Tool.CAN ? "geht_kanne" : null;
    }

    @Override
    boolean glances(GardenerEntity who, @Nullable String stance) {
        return who.posture() == null && (stance == null || super.glances(who, stance) || stance.equals("steht_kanne"));
    }
}
