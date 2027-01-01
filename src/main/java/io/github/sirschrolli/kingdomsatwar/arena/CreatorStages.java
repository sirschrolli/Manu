package io.github.sirschrolli.kingdomsatwar.arena;

import io.github.sirschrolli.kingdomsatwar.block.creator.CreatorAltarBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Die Bühnen der Schöpfung (seit 0.78, neu seit 2.0): Mit jeder Gestalt Schrollis wechselt sein Hof, in einem weißen Licht, in dem alles neu entsteht (siehe
 * {@code SchrolliEntity}):
 * <ol>
 *     <li><b>der Hof</b> ({@link CreatorArena}): weißer Stein und Gold, Säulen, Portale, der Thron vor der Sonne;</li>
 *     <li><b>das Firmament</b> (die Wahre Gestalt): Der Himmel selbst wird zum Boden – eine Galaxie um den Polarstern; zwölf Obelisken schützen vor der Supernova, ringsum
 *     stehen Steine, hoch wie Türme, mit Zeichen aus Sternen, und im Norden dreht sich eine Galaxie im Tor der Sterne;</li>
 *     <li><b>das Herz der Sonne</b> (der Allmächtige): eine Scheibe aus Glut mit Körnung und Flecken, Bögen aus Plasma, schwarze Pylone, und im Norden ein Loch, das das Licht
 *     verschlingt;</li>
 *     <li><b>das All</b> (das Sternenwesen): zerbrochenes Glas voller Sterne, darum die Trümmer der drei Höfe davor, und im Norden ein Auge, groß wie eine Burg.</li>
 * </ol>
 * Gebaut sind sie in tools/schoepfung ({@link StagePlan}). Der Altar (das Abbild auf den Stufen im Norden, der den Kampf hält) bleibt bei jedem Wechsel stehen; der Boden liegt
 * immer gleich hoch, so finden Herausforderer und Gestürzte ihre Plätze wie im Hof.
 */
public final class CreatorStages {
    public enum Stage {
        COURT("hof"), FIRMAMENT("firmament"), SUN_HEART("sonne"), COSMOS("all");

        private final String plan;

        Stage(String plan) {
            this.plan = plan;
        }

        /** Der Name ihres Bauplans. */
        public String plan() {
            return this.plan;
        }

        public static Stage of(int ordinal) {
            Stage[] all = values();
            return all[Mth.clamp(ordinal, 0, all.length - 1)];
        }
    }

    /** So weit um die Mitte wird gebaut und geräumt. */
    public static final int REACH = 136;

    private CreatorStages() {}

    /** Verwandelt den Hof um {@code center} (ein Block über dem Boden) auf einmal in die Bühne {@code stage}; der Altar bleibt stehen und merkt sie sich. */
    public static void transform(ServerLevel level, BlockPos center, Stage stage, @Nullable BlockPos altar) {
        begin(level, center, stage, altar).finish();
    }

    /** Wie {@link #transform}, aber Stück für Stück: Der Auftrag muss danach weitergeführt werden. */
    public static StagePlan.Job begin(ServerLevel level, BlockPos center, Stage stage, @Nullable BlockPos altar) {
        if (altar != null && level.getBlockEntity(altar) instanceof CreatorAltarBlockEntity be) {
            be.setArenaStage(stage.ordinal());
        }
        return StagePlan.of(stage.plan()).job(level, center.below(), REACH, altar);
    }
}
