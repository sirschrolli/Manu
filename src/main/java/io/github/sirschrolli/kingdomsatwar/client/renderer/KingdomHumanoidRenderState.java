package io.github.sirschrolli.kingdomsatwar.client.renderer;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Was das Modell von Soldaten und Banditen für ein Bild braucht. */
public class KingdomHumanoidRenderState extends HumanoidRenderState implements ReliefState {
    public @Nullable Identifier texture;
    /** Fortschritt der Gesten (0 = keine). */
    public float salute;
    public float cheer;
    /** Seit 3.0.2: wie weit er auf ein Knie gesunken ist (0 steht, 1 kniet) – wer sich ergeben hat. */
    public float kneel;
    /** Seit 3.2.4: die Hände – {@link #HANDS_FREE}, erhoben ({@link #HANDS_UP}, ergeben) oder gefesselt ({@link #HANDS_BOUND}). */
    public int hands;
    public static final int HANDS_FREE = 0;
    public static final int HANDS_UP = 1;
    public static final int HANDS_BOUND = 2;
    /** Zusatzteile am Modell. */
    public boolean cape;
    public boolean plume;
    public boolean quiver;
    /** Seit 2.0: Die zweite Hautschicht steht als Relief hervor (aus der Nähe, siehe {@link SkinReliefLayer}). */
    public boolean relief;
    /** Rang des Soldaten (0 Rekrut, 1 Veteran, 2 Elite): Schärpe und Abzeichen. */
    public int rank;
    /** Wie weit der Umhang nach hinten weht (Grad) und wie er flattert. */
    public float capeLean;
    public float capeFlap;

    @Override
    public @Nullable Identifier reliefTexture() {
        return this.texture;
    }

    /** Beim Knien sind die Beine geteilt: Dort bleibt es flach. */
    @Override
    public int relief() {
        return !this.relief ? 0 : this.kneel > 0.0f ? ALL & ~LEGS : ALL;
    }
}
