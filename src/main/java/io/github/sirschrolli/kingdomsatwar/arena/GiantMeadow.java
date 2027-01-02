package io.github.sirschrolli.kingdomsatwar.arena;

import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadowPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadowPlan.Thing;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Riesenwiese (2.0), der Kampfplatz Iridias: eine Waldwiese aus der Sicht von jemandem, der nur noch so groß ist wie eine Ameise. Gebaut in
 * tools/schoepfung/riesenwiese.py ({@link StagePlan}); was darauf steht, sagt {@link GiantMeadowPlan}. Gekämpft wird auf einem runden Platz zwischen den Blumen; darüber hängt die
 * Glockenblume, an der sich die Raupe verpuppt.
 */
public final class GiantMeadow {
    /** Höhe des Bodens (die Mitte der Arena liegt einen Block darüber). */
    public static final int FLOOR_Y = 80;
    /** So weit um die Mitte leben und sterben die Dinge dieses Kampfs. */
    public static final int REACH = 66;
    /** So weit ist der Platz frei; dahinter stehen die Halme dicht an dicht. */
    public static final double RADIUS = 50.0;
    /** So weit um die Mitte wird gebaut. */
    public static final int BUILD = 136;
    private static final String PLAN = "riesenwiese";
    /** Hier (südlich der Mitte) erwacht der Geschrumpfte, dort (im Norden) bricht die Raupe aus dem Gras. */
    private static final double START_Z = 38.0;
    private static final double BOSS_Z = -47.0;
    /** Höher als das steigt der Boden für die Raupe nicht: Darüber ist es ein Ding im Weg. */
    public static final int STEP = 4;

    private static final int WIDTH = 2 * REACH + 1;
    private static float @Nullable [] heights;

    private GiantMeadow() {}

    /** Liest den Bauplan schon einmal im Hintergrund. */
    public static void warmUp() {
        StagePlan.prepare(PLAN);
    }

    /** Der Auftrag, die Wiese um {@code center} zu bauen (oder wieder herzurichten), Stück für Stück. */
    public static StagePlan.Job begin(ServerLevel arena, BlockPos center) {
        return begin(arena, center, BUILD);
    }

    /** Wie oben, aber nur so weit um die Mitte (für Prüfungen). */
    public static StagePlan.Job begin(ServerLevel arena, BlockPos center, int radius) {
        return StagePlan.of(PLAN).job(arena, center.below(), radius, null).bare();
    }

    /** Baut die Wiese auf einmal und stellt die Raupe hinein (für Prüfungen; sonst entsteht sie nebenher, siehe IridiaCall). */
    public static @Nullable Vec3 prepare(ServerLevel arena, BlockPos center) {
        begin(arena, center).finish();
        return settle(arena, center);
    }

    /** Stellt die Raupe auf die fertige Wiese; zurück kommt, wo der Gegner steht. */
    public static @Nullable Vec3 settle(ServerLevel arena, BlockPos center) {
        IridiaEntity iridia = Iridia.IRIDIA.get().create(arena, EntitySpawnReason.EVENT);
        if (iridia == null) {
            return null;
        }
        iridia.bind(center);
        iridia.snapTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5 + BOSS_Z, 0.0f, 0.0f);
        arena.addFreshEntity(iridia);
        return start(arena, center);
    }

    /** Wo der Gegner erwacht. */
    public static Vec3 start(ServerLevel arena, BlockPos center) {
        for (int dx : new int[] {0, 2, -2, 4, -4, 6, -6}) {
            Vec3 spot = BossArenaBuilder.stand(arena, center.getX() + dx, center.getY(), center.getZ() + (int) START_Z);
            if (spot != null && spot.y < center.getY() + 3.0) {
                return spot;
            }
        }
        return new Vec3(center.getX() + 0.5, center.getY() + STEP, center.getZ() + 0.5 + START_Z);
    }

    /** Der Haken an der Glockenblume, von der Mitte aus. */
    public static Vec3 hook(BlockPos center) {
        return new Vec3(center.getX() + 0.5 + GiantMeadowPlan.HOOK_X, center.getY() + GiantMeadowPlan.HOOK_Y, center.getZ() + 0.5 + GiantMeadowPlan.HOOK_Z);
    }

    // =====================================================================================
    // Der Boden
    // =====================================================================================

    /** Wie hoch der Boden hier über dem Platz liegt (Blütenblätter, Zweige, Kiesel), weich gemittelt; höchstens {@link #STEP}. */
    public static double ground(double dx, double dz) {
        float[] all = heights;
        if (all == null) {
            heights = all = survey();
        }
        double u = dx + REACH;
        double v = dz + REACH;
        if (u < 0.0 || v < 0.0 || u >= WIDTH - 1 || v >= WIDTH - 1) {
            return 0.0;
        }
        int i = (int) u;
        int k = (int) v;
        double a = u - i;
        double b = v - k;
        return Mth.lerp2(a, b, all[i * WIDTH + k], all[(i + 1) * WIDTH + k], all[i * WIDTH + k + 1], all[(i + 1) * WIDTH + k + 1]);
    }

    private static float[] survey() {
        StagePlan plan = StagePlan.of(PLAN);
        float[] raw = new float[WIDTH * WIDTH];
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                int top = 0;
                for (int y = 1; y <= STEP; y++) {
                    if (solid(plan.at(x, y, z))) {
                        top = y;
                    }
                }
                raw[(x + REACH) * WIDTH + z + REACH] = top;
            }
        }
        // der höchste Nachbar zählt, dann zweimal weichgezeichnet: So steigt die Raupe über eine Kante, statt hineinzufahren
        float[] out = new float[raw.length];
        for (int i = 0; i < WIDTH; i++) {
            for (int k = 0; k < WIDTH; k++) {
                float best = 0.0f;
                for (int a = Math.max(0, i - 1); a <= Math.min(WIDTH - 1, i + 1); a++) {
                    for (int b = Math.max(0, k - 1); b <= Math.min(WIDTH - 1, k + 1); b++) {
                        best = Math.max(best, raw[a * WIDTH + b]);
                    }
                }
                out[i * WIDTH + k] = best;
            }
        }
        for (int round = 0; round < 2; round++) {
            float[] in = out;
            out = new float[raw.length];
            for (int i = 0; i < WIDTH; i++) {
                for (int k = 0; k < WIDTH; k++) {
                    float sum = 0.0f;
                    int n = 0;
                    for (int a = Math.max(0, i - 1); a <= Math.min(WIDTH - 1, i + 1); a++) {
                        for (int b = Math.max(0, k - 1); b <= Math.min(WIDTH - 1, k + 1); b++) {
                            sum += in[a * WIDTH + b];
                            n++;
                        }
                    }
                    out[i * WIDTH + k] = sum / n;
                }
            }
        }
        return out;
    }

    private static boolean solid(BlockState state) {
        return !state.isAir() && !state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    // =====================================================================================
    // Die Dinge
    // =====================================================================================

    /** Das harte Ding, in dem man an dieser Stelle (von der Mitte aus) steckte, wäre man so dick ({@code null}: freie Bahn). */
    public static @Nullable Thing hit(double dx, double dz, double thick) {
        for (Thing thing : GiantMeadowPlan.THINGS) {
            if (thing.kind().hard() && Mth.square(dx - thing.x()) + Mth.square(dz - thing.z()) < Mth.square(thing.radius() + thick)) {
                return thing;
            }
        }
        return null;
    }

    /** Der Tautropfen, in dem jemand hier (von der Mitte aus) steht, als Nummer in der Liste (−1: keiner). */
    public static int dew(Vec3 from) {
        for (int i = 0; i < GiantMeadowPlan.THINGS.size(); i++) {
            Thing thing = GiantMeadowPlan.THINGS.get(i);
            if (thing.kind() == Kind.DEW && Mth.square(from.x - thing.x()) + Mth.square(from.z - thing.z()) < Mth.square(thing.radius() - 0.4)
                    && from.y < thing.height() && from.y > -1.0) {
                return i;
            }
        }
        return -1;
    }

    /** Ein Tautropfen zerplatzt: Sein Glas verschwindet. */
    public static void burst(ServerLevel arena, BlockPos center, Thing dew) {
        int r = Mth.ceil(dew.radius()) + 1;
        int cx = center.getX() + Mth.floor(dew.x());
        int cz = center.getZ() + Mth.floor(dew.z());
        for (BlockPos pos : BlockPos.betweenClosed(cx - r, center.getY(), cz - r, cx + r, center.getY() + 2 * r, cz + r)) {
            BlockState state = arena.getBlockState(pos);
            if (state.is(Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE)) || state.is(Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.WHITE)) || state.is(Blocks.SEA_LANTERN)) {
                arena.setBlock(pos, Blocks.AIR.defaultBlockState(), ArenaIsland.QUIET);
            }
        }
    }
}
