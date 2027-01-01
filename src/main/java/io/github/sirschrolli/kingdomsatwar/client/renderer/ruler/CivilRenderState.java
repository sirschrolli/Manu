package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Zeichenzustand eines Bürgers, Dorfbewohners oder Händlers (seit 2.0). */
public class CivilRenderState extends TroopRenderState {
    /** Ein Vampir: Seine Augen glühen rot ({@code null}: gewöhnliche Augen). */
    public @Nullable Identifier eyes;
    /** Was ihm fehlt, als Bild über dem Kopf (leer: nichts) … */
    public final ItemStackRenderState lacking = new ItemStackRenderState();
    /** … und darunter „Fehlt: Stein“ ({@code null}: zu weit weg oder nichts fehlt). */
    public @Nullable Component lackingText;
}
