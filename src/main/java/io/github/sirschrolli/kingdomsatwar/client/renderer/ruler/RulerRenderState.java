package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Zeichenzustand eines Herrschers (seit 2.0): seine fertig ausgerechnete Haltung, was gerade zu sehen ist, die Spuren seiner Klingen. */
public class RulerRenderState extends LivingEntityRenderState {
    /** Welche Gestalt (harald, morwen, kasimir, ansgar – oder knight, brute, fencer, fox). */
    public String look = "harald";
    /** Seine Textur ({@code null}: Sie wird gerade erst gerechnet – dann ist er noch nicht zu sehen). */
    public @Nullable Identifier texture;
    /** Knochen, die dieser Herrscher nicht zeigt (andere Gesichter, Kronen, Rüstungen – siehe {@link LordTraits}). */
    public Set<String> hidden = Set.of();
    /** Farbe seiner Klingenspur. */
    public int trail = 0xFFFFFF;
    /** Die zweite Phase: Die Rüstung ist gebrochen. */
    public boolean broken;
    /** Seine Haltung und das, was weht. */
    public @Nullable RulerAnimator animator;
    public float @Nullable [] pose;
    /** Laufende Bewegung und Zeit darin (für verborgene Waffen). */
    public int move = -1;
    public float moveTime;
    public RulerAnimator.Input input = new RulerAnimator.Input();
    /** Je Leuchtspur ihre Stellen (siehe {@link RulerAnimator#trail}). */
    public final List<List<float[]>> trails = new ArrayList<>();
    /** Wie weit er im Tod schon vergangen ist (0 bis 1). */
    public float gone;
}
