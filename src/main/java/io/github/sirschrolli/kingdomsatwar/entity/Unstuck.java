package io.github.sirschrolli.kingdomsatwar.entity;

import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Seit 1.0 Beta 13 (beim Testen gemeldet: „Bewohner bleiben an Kanten hängen“): Bürger und Dorfbewohner bleiben nicht mehr
 * hängen. Will einer irgendwohin (er hat einen Weg) und kommt nicht vom Fleck, hilft er sich in Stufen:
 * <ol>
 * <li>nach zwei Sekunden sucht er sich einen neuen Weg;</li>
 * <li>nach vier Sekunden tritt er auf den nächsten Punkt seines Wegs (höchstens drei Blöcke weit, nur wo er Platz hat);</li>
 * <li>nach acht Sekunden kommt er ans Ende seines Wegs, wenn es niemand sieht – sonst geht es von vorn los.</li>
 * </ol>
 * Gesprungen wird dabei nie (ein Sprung auf Ackerboden zertrampelt ihn – beim Testen gemeldet: „Farmer machen ihr Farmland
 * kaputt“). Wer schläft, reitet, angeleint ist, bei der Arbeit ist (die Berufe haben ihre eigene Hilfe, wenn sie festhängen) oder
 * absichtlich stillsteht (eine Weile ohne Weg), bleibt unberührt. In Tests ohne Abkürzungen ({@link VillagerGoals#allowShortcuts})
 * sucht er nur neu, damit Wegprobleme auffallen.
 */
public final class Unstuck {
    /** So weit (waagerecht, Blöcke) muss er sich bewegen, damit es als Vorankommen zählt (oder 1,5 Blöcke auf und ab). */
    private static final double MOVED = 0.4;
    private static final double CLIMBED = 1.5;
    /** Die Stufen (Ticks ohne Vorankommen, solange er einen Weg hat). */
    private static final int REPATH = 40;
    private static final int STEP = 80;
    private static final int TO_END = 160;
    /** So lange ohne Weg, dann steht er wohl absichtlich (und alles beginnt von vorn). */
    private static final int IDLE = 100;
    /** So weit darf das Ende des Wegs höchstens weg sein, damit er dorthin kommt. */
    private static final double END_RANGE = 48.0;

    private @Nullable Vec3 anchor;
    private int still;
    private int idle;

    /** Jeden Tick aus {@code aiStep} (nur auf dem Server); geprüft wird alle zehn Ticks. {@code working}: gerade bei der Arbeit. */
    public void tick(PathfinderMob mob, boolean working) {
        if ((mob.tickCount + mob.getId()) % 10 != 0) {
            return;
        }
        if (working || mob.isSleeping() || mob.isPassenger() || mob.isNoAi() || mob.isLeashed()) {
            this.reset(null);
            return;
        }
        Vec3 here = mob.position();
        if (this.anchor == null || here.subtract(this.anchor).horizontalDistanceSqr() > MOVED * MOVED
                || Math.abs(here.y - this.anchor.y) > CLIMBED) {
            this.reset(here);
            return;
        }
        PathNavigation navigation = mob.getNavigation();
        Path path = navigation.getPath();
        if (path == null || path.isDone()) {
            // ohne Weg: steht er länger so da, will er nirgends hin (die Stufen beginnen von vorn)
            if ((this.idle += 10) >= IDLE) {
                this.still = 0;
            }
            return;
        }
        this.idle = 0;
        this.still += 10;
        if (this.still == REPATH) {
            navigation.recomputePath();
        } else if (this.still == STEP && VillagerGoals.allowShortcuts) {
            if (this.step(mob, path)) {
                // der Tritt zählt nicht als Vorankommen: hängt er danach noch, geht es mit der nächsten Stufe weiter
                this.anchor = mob.position();
            }
            navigation.recomputePath();
        } else if (this.still >= TO_END) {
            Node end = path.getEndNode();
            Vec3 spot = end == null ? null : spot(mob, end.asBlockPos());
            if (VillagerGoals.allowShortcuts && spot != null && spot.distanceTo(here) <= END_RANGE && !VillagerGoals.seen(mob, spot)) {
                mob.teleportTo(spot.x, spot.y, spot.z);
                navigation.stop();
            }
            this.reset(mob.position());
        }
    }

    private void reset(@Nullable Vec3 at) {
        this.anchor = at;
        this.still = 0;
        this.idle = 0;
    }

    /** Auf den nächsten (oder übernächsten) Punkt seines Wegs treten, wenn er nah ist und dort Platz hat. */
    private boolean step(PathfinderMob mob, Path path) {
        BlockPos feet = mob.blockPosition();
        for (int i = path.getNextNodeIndex(); i < Math.min(path.getNextNodeIndex() + 2, path.getNodeCount()); i++) {
            BlockPos pos = path.getNode(i).asBlockPos();
            if (pos.equals(feet) || pos.distManhattan(feet) > 3 || Math.abs(pos.getY() - feet.getY()) > 1) {
                continue;
            }
            Vec3 spot = spot(mob, pos);
            if (spot != null) {
                mob.teleportTo(spot.x, spot.y, spot.z);
                path.setNextNodeIndex(Math.min(i + 1, path.getNodeCount()));
                return true;
            }
        }
        return false;
    }

    /** Wo er auf diesem Punkt stehen würde (auf dem Boden, Mitte des Blocks) – {@code null}, wenn er dort keinen Platz hat. */
    private static @Nullable Vec3 spot(PathfinderMob mob, BlockPos pos) {
        Level level = mob.level();
        if (!level.isLoaded(pos)) {
            return null;
        }
        // auf dem, was darunter steht (auch auf einer Stufe, einem Trampelpfad oder Ackerboden)
        double floor = WalkNodeEvaluator.getFloorLevel(level, pos);
        Vec3 spot = new Vec3(pos.getX() + 0.5, floor > pos.getY() - 1.0 ? floor : pos.getY(), pos.getZ() + 0.5);
        return level.noCollision(mob, mob.getDimensions(mob.getPose()).makeBoundingBox(spot)) ? spot : null;
    }
}
