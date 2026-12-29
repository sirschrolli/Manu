package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.client.renderer.SkinRelief.Limb;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Ein Mensch, dessen zweite Hautschicht aus der Nähe als Relief hervorsteht (seit 2.0, siehe {@link SkinReliefLayer}). */
public interface ReliefState {
    /** Alle Glieder (Bitmaske nach der Reihenfolge von {@link Limb}). */
    int ALL = (1 << Limb.values().length) - 1;
    int BODY = 1 << Limb.BODY.ordinal();
    int LEGS = 1 << Limb.RIGHT_LEG.ordinal() | 1 << Limb.LEFT_LEG.ordinal();

    /** Seine Haut. */
    @Nullable Identifier reliefTexture();

    /** Welche Glieder gerade als Relief gezeichnet werden (0: alles flach); die flache Schicht blendet das Modell dort aus. */
    int relief();

    /** Ist dieses Glied gerade ein Relief? */
    static boolean raised(int mask, Limb limb) {
        return (mask >> limb.ordinal() & 1) != 0;
    }
}
