package io.github.sirschrolli.kingdomsatwar.client.renderer;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Was das Modell eines Bürgers oder Dorfbewohners für ein Bild braucht. */
public class CitizenRenderState extends HumanoidRenderState implements ReliefState {
    public @Nullable Identifier texture;
    /** Ein Vampir aus dem Vampirdorf (seit 2.1): seine Augen glühen rot ({@code null}: keine leuchtenden Augen). */
    public @Nullable Identifier glow;
    /** Getragene Zusatzteile (Bitmaske, siehe {@link io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel}). */
    public int parts;
    public boolean feminine;
    public boolean working;
    /** Hält bei der Arbeit einen Hammer bereit (Schmiede, Steinmetz). */
    public boolean hammer;
    /** Wie weit der Hammer gerade bereitgehalten wird (0..1, weich). */
    public float ready;
    /** Seit 3.0.4: Wie sehr er im Aufstand Werkzeug und Faust reckt (0..1, weich). */
    public float rebel;
    /** Seit 3.0.4: Wie weit er besiegt am Boden sitzt und die Hände hebt (0..1, weich). */
    public float yielded;
    /** Seit 3.3.11, nur bei den Geistern des Geisterdorfs: welcher Geist (-1: keiner). */
    public int ghostRole = -1;
    /** Wie sichtbar der Geist noch ist (1; beim Abschied bis 0). */
    public float fade = 1.0f;
    /** Wie weit der Geist gerade auf und ab schwebt (Blöcke). */
    public float bob;
    /** Seit 3.4.0, ein Steinbild in der Zisterne des Basilisken: seine Haltung (−1: kein Steinbild). */
    public int statuePose = -1;
    /** Seit 3.6.3, nur beim Priester: wie weit er im Stehen die Hände faltet (0..1, weich). */
    public float folded;
    /** Seit 3.6.3, nur beim Priester: wie weit er die Hände hebt, um einen Fluch zu lösen (0..1, weich). */
    public float blessing;
    /** Seit 1.0 Beta 13, nur beim wartenden Baumeister: was ihm fehlt, als Bild über dem Kopf (leer: nichts). */
    public final net.minecraft.client.renderer.item.ItemStackRenderState lacking = new net.minecraft.client.renderer.item.ItemStackRenderState();
    /** … und darunter „Fehlt: Stein“ ({@code null}: zu weit weg oder nichts fehlt). */
    public net.minecraft.network.chat.@Nullable Component lackingText;
    /** Seit 2.0: Diese Glieder stehen als Relief hervor (Bitmaske, siehe {@link ReliefState}; setzt {@link SkinReliefLayer#dress}). */
    public int relief;

    @Override
    public @Nullable Identifier reliefTexture() {
        return this.texture;
    }

    @Override
    public int relief() {
        return this.relief;
    }
}
