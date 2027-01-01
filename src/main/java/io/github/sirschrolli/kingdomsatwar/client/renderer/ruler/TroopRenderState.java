package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.jspecify.annotations.Nullable;

/** Zeichenzustand eines Kriegers der Reiche (seit 2.0): was er trägt, seine ausgerechnete Haltung, die Spuren seiner Klingen. */
public class TroopRenderState extends LivingEntityRenderState {
    public @Nullable TroopLook look;
    public @Nullable RulerMotion motion;
    /** Die Textur der Ausrüstung und die der Leute ({@code null}: wird gerade erst gerechnet). */
    public @Nullable Identifier gear;
    public @Nullable Identifier folk;
    /** Die Rangzeichen und Waffen der eigenen Soldaten, und was so einer statt der Waffe seiner Art in der Hand hält. */
    public @Nullable Identifier badges;
    public final net.minecraft.client.renderer.item.ItemStackRenderState held = new net.minecraft.client.renderer.item.ItemStackRenderState();
    public net.minecraft.world.item.ItemStack heldStack = net.minecraft.world.item.ItemStack.EMPTY;
    /** Der Orden, den er verdient hat und der über ihm schwebt, bis sein Herr ihn ehrt. */
    public final net.minecraft.client.renderer.item.ItemStackRenderState due = new net.minecraft.client.renderer.item.ItemStackRenderState();
    /** Die weiße Fahne eines Herolds ({@code null}: Er trägt keine). */
    public @Nullable Identifier flag;
    /** Nah genug für kleine Teile? */
    public boolean near = true;
    /** Sind seine Augen gerade zu (ein Lidschlag, der Schlaf, der Tod)? */
    public boolean shut;
    /** Ein Kind: Sein Kopf ist im Vergleich größer. */
    public boolean child;
    /** Ist die Armbrust gespannt? */
    public boolean loaded = true;
    /** Sitzt er im Sattel? */
    public boolean sitting;
    /** So viel höher als seine Füße sitzt er (Blöcke). */
    public float seat;
    /** Trägt er den Setzschild auf dem Rücken? */
    public boolean pavise;
    public int move = -1;
    public float moveTime;
    public @Nullable RulerAnimator animator;
    public float @Nullable [] pose;
    public RulerAnimator.Input input = new RulerAnimator.Input();
    public final List<List<float[]>> trails = new ArrayList<>();
    public int trail = 0xFFFFFF;

    /** So nah (Blöcke) sieht man einen Lidschlag. */
    private static final double SEEN = 28.0;

    /** Alle paar Sekunden ein Lidschlag, manchmal zwei kurz nacheinander; wer schläft oder gefallen ist, hat die Augen zu. */
    void blink(LivingEntity mob, float partialTicks) {
        this.shut = false;
        if (this.distanceToCameraSq > SEEN * SEEN) {
            return;
        }
        if (this.hasPose(Pose.SLEEPING) || mob.deathTime > 9) {
            this.shut = true;
            return;
        }
        int own = Math.floorMod(mob.getId() * 31, 53);
        float cycle = 68.0f + own;
        float time = mob.tickCount + partialTicks + own * 11.0f;
        float into = time % cycle;
        this.shut = into < 2.6f || into > 5.4f && into < 8.0f && ((int) (time / cycle) + own) % 4 == 0;
    }
}
