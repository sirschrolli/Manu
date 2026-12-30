package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Sucht nach {@link Landmark}: Jeden Tick werden ein paar zufällige Blöcke ringsum angesehen (nahe öfter als ferne). Was oft vorkommt, prägt den
 * Ort – und weil sich die Suche merkt, wo sie fündig wurde, kommt der Klang auch von dort.
 */
public final class Landmarks {
    /** So viele Blöcke je Tick. */
    private static final int LOOKS = 32;
    private static final int KEPT = 16;
    /** Wie lange ein Fund gilt (Ticks). */
    private static final int FRESH = 240;
    private static final Landmark[] ALL = Landmark.values();

    private final float[] rate = new float[ALL.length];
    private final long[][] found = new long[ALL.length][KEPT];
    private final int[][] when = new int[ALL.length][KEPT];
    private final int[] next = new int[ALL.length];
    private int now;

    public Landmarks() {
        this.reset();
    }

    public void reset() {
        Arrays.fill(this.rate, 0.0f);
        for (int[] times : this.when) {
            Arrays.fill(times, -FRESH - 1);
        }
        this.now = 0;
    }

    /** Einen Tick lang umsehen; {@code sunken}: Das Ohr ist unter Wasser (nur dann zählen Riffe und Ruinen, und nur dort, wo Wasser an sie stößt). */
    public void look(Level level, Vec3 ear, boolean sunken, RandomSource random) {
        this.now++;
        int[] hits = new int[ALL.length];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < LOOKS; i++) {
            // das Quadrat zieht die Blicke nach innen
            double reach = (sunken ? 24.0 : 14.0) * Math.sqrt(random.nextDouble());
            double angle = random.nextDouble() * Math.PI * 2.0;
            double up = (random.nextDouble() + random.nextDouble() - 1.0) * (sunken ? 14.0 : 8.0);
            pos.set(Mth.floor(ear.x + Math.cos(angle) * reach), Mth.floor(ear.y + up), Mth.floor(ear.z + Math.sin(angle) * reach));
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            Landmark mark = Landmark.of(level.getBlockState(pos));
            if (mark == null || mark.sunken() != sunken || reach > mark.reach() || sunken && !besideWater(level, pos)) {
                continue;
            }
            int m = mark.ordinal();
            hits[m]++;
            int slot = this.next[m]++ % KEPT;
            this.found[m][slot] = pos.asLong();
            this.when[m][slot] = this.now;
        }
        for (int m = 0; m < ALL.length; m++) {
            this.rate[m] += (hits[m] - this.rate[m]) * 0.025f;
        }
    }

    private static boolean besideWater(Level level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER) || level.getFluidState(pos.above()).is(FluidTags.WATER) || level.getFluidState(pos.north()).is(FluidTags.WATER)
                || level.getFluidState(pos.south()).is(FluidTags.WATER) || level.getFluidState(pos.east()).is(FluidTags.WATER) || level.getFluidState(pos.west()).is(FluidTags.WATER);
    }

    /** Wie sehr man an einem solchen Ort ist (0 bis 1). */
    public float strength(Landmark mark) {
        float plenty = mark.plenty();
        return Mth.clamp((this.rate[mark.ordinal()] - plenty * 0.12f) / (plenty * 0.88f), 0.0f, 1.0f);
    }

    /** Eine Stelle, die dazugehört: die nächste ({@code nearest}) oder irgendeine; {@code null}: in letzter Zeit keine gesehen. */
    public @Nullable Vec3 spot(Landmark mark, Vec3 ear, boolean nearest, RandomSource random) {
        int m = mark.ordinal();
        Vec3 best = null;
        int start = random.nextInt(KEPT);
        for (int i = 0; i < KEPT; i++) {
            int slot = (start + i) % KEPT;
            if (this.now - this.when[m][slot] > FRESH) {
                continue;
            }
            Vec3 at = Vec3.atCenterOf(BlockPos.of(this.found[m][slot]));
            if (!nearest) {
                return at;
            }
            if (best == null || at.distanceToSqr(ear) < best.distanceToSqr(ear)) {
                best = at;
            }
        }
        return best;
    }
}
