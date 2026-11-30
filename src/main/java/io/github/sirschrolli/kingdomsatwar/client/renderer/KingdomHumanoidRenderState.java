package io.github.sirschrolli.kingdomsatwar.client.renderer;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Was das Modell von Soldaten und Banditen für ein Bild braucht. */
public class KingdomHumanoidRenderState extends HumanoidRenderState {
    public @Nullable Identifier texture;
    /** Fortschritt der Gesten (0 = keine). */
    public float salute;
    public float cheer;
    /** Seit 3.0.2: wie weit er auf ein Knie gesunken ist (0 steht, 1 kniet) – wer sich ergeben hat. */
    public float kneel;
    /** Zusatzteile am Modell. */
    public boolean cape;
    public boolean plume;
    public boolean quiver;
    /** Rang des Soldaten (0 Rekrut, 1 Veteran, 2 Elite): Schärpe und Abzeichen. */
    public int rank;
    /** Wie weit der Umhang nach hinten weht (Grad) und wie er flattert. */
    public float capeLean;
    public float capeFlap;
}
