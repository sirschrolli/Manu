package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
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
    /** Die weiße Fahne eines Herolds ({@code null}: Er trägt keine). */
    public @Nullable Identifier flag;
    /** Nah genug für kleine Teile? */
    public boolean near = true;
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
}
