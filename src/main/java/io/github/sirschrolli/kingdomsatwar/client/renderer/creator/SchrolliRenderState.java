package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerAnimator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Zeichenzustand Schrollis des Schöpfers. */
public class SchrolliRenderState extends LivingEntityRenderState {
    /** Seine Haltung in diesem Augenblick. */
    @Nullable CreatorPose figure;
    final RulerAnimator.Input input = new RulerAnimator.Input();
    final CreatorPose.Look look = new CreatorPose.Look();
    /** Laufende Kunst (Ordinalzahl von {@code SchrolliEntity.Attack}) und Ticks darin. */
    public int attack;
    public float attackTime;
    /** Der Stern in der Brust des Sternenwesens. */
    @Nullable Vector3f heartAt;
    /** Die Gestalt: 1 der Schöpfer, 2 die Wahre Gestalt, 3 der Allmächtige, 4 das Sternenwesen. */
    public int form = 1;
    /** Merker (Heiligenschein geworfen, Weltkugel geworfen, verborgen, Neuschöpfung, Taumeln, gleißende Augen). */
    public int flags;
    /** Wie hell er gerade aufleuchtet (Erscheinen, Aufsteigen, Lichtsprung, Neuschöpfung, Vergehen). */
    public float flash;
    /** Wie finster es gerade ist (er hat die Sonne verschlungen), und wie weit die nachgebildete Waffe in seiner Faust entstanden ist (je 0 – 1). */
    public float dark;
    public float copying;
    public final net.minecraft.client.renderer.item.ItemStackRenderState copied = new net.minecraft.client.renderer.item.ItemStackRenderState();
    /** Im Vergehen wird er durchsichtig. */
    public float fade = 1.0f;
    /** Die Wege seiner Waffen durch die Luft (Blöcke, von seinen Füßen aus). */
    final List<List<float[]>> trails = new ArrayList<>();
    /** Wo Licht an ihm hängt (Blöcke, von seinen Füßen aus): Strahlenkranz, Augen, Weltkugel, Anfang und Spitze der Klinge. */
    @Nullable Vector3f haloAt;
    @Nullable Vector3f leftEye;
    @Nullable Vector3f rightEye;
    @Nullable Vector3f orbAt;
    @Nullable Vector3f bladeFrom;
    @Nullable Vector3f bladeTo;
}
