package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.architect.WonderSite;
import io.github.sirschrolli.kingdomsatwar.arena.StagePlan;

import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Wo in der Großen Arena was ist (seit 2.0): dieselben Maße wie in {@code tools/schoepfung/wunder_arena.py}. Das Oval wächst Ring um Ring – 0 der Sand, 1 die Mauer, 2 der untere
 * Umgang, 3 bis 6 die unteren Reihen, 7 der mittlere Umgang, 8 bis 10 die oberen Reihen, 11 die Galerie, 12 die Außenmauer. Vorn (−z) kommen die Kämpfer herein, gegenüber die Bestien.
 */
public final class ArenaPlan {
    private static final double A = 13.5;
    private static final double B = 10.5;
    /** So viele Ringe hat das Oval. */
    public static final int RINGS = 13;

    /** Ein Platz auf den Rängen (von der Mitte des Kampfplatzes aus); {@code around}: wo ringsum (0 bis 1). */
    public record Seat(int x, int y, int z, float yaw, float around) {}

    private static List<Seat> seats;

    private ArenaPlan() {}

    /** In welchem Ring diese Stelle liegt (99: draußen). */
    public static int ring(double x, double z) {
        for (int k = 0; k <= RINGS; k++) {
            double a = x / (A + k);
            double b = z / (B + k);
            if (a * a + b * b <= 1.0) {
                return k;
            }
        }
        return 99;
    }

    /** Wie weit vom Rand des Sands nach innen (0 am Rand, 1 in der Mitte; draußen negativ). */
    public static double inside(double x, double z) {
        return 1.0 - Math.sqrt(x / A * (x / A) + z / B * (z / B));
    }

    /** Alle Plätze, die besten zuerst: Wer früh kommt, sitzt in der Mitte der langen Seiten. */
    public static synchronized List<Seat> seats() {
        if (seats == null) {
            StagePlan plan = StagePlan.of(WonderPlans.ARENA);
            RandomSource random = RandomSource.create(41L);
            record Rated(Seat seat, double worth) {}
            List<Rated> found = new ArrayList<>();
            for (int x = -26; x <= 26; x++) {
                for (int z = -23; z <= 23; z++) {
                    int ring = ring(x, z);
                    if (ring < 3 || ring > 10 || ring == 7) {
                        continue;
                    }
                    BlockState bench = plan.at(x, ring, z);
                    if (!bench.is(Blocks.SPRUCE_PLANKS) && !bench.is(ModBlocks.HEWN_SANDSTONE.base().get()) || !plan.at(x, ring + 1, z).isAir() || !plan.at(x, ring + 2, z).isAir()) {
                        continue;
                    }
                    double a = A + ring;
                    double b = B + ring;
                    double dx = -x / (a * a);
                    double dz = -z / (b * b);
                    float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
                    float around = (float) (Mth.atan2(z / b, x / a) / (Math.PI * 2.0) + 0.5);
                    // (unten ist es voller als oben, und die Leute sitzen in Gruppen beisammen)
                    double worth = random.nextDouble() + (ring < 7 ? 0.0 : 0.42) + Math.abs(x) / 26.0 * 0.3 + 0.22 * Math.sin(around * Math.PI * 2.0 * 7.0 + ring * 0.8);
                    found.add(new Rated(new Seat(x, ring + 1, z, yaw, around), worth));
                }
            }
            found.sort(Comparator.comparingDouble(Rated::worth));
            seats = found.stream().map(Rated::seat).toList();
        }
        return seats;
    }

    // =====================================================================================
    // In der Welt
    // =====================================================================================

    /** Eine Stelle der Zeichnung in der Welt. */
    public static BlockPos block(Town.Building arena, int x, int y, int z) {
        return new WonderSite(arena).block(x, y, z);
    }

    /** Dasselbe auf den Punkt genau ({@code 0/0/0} ist die Mitte des mittleren Blocks auf dem Sand). */
    public static Vec3 at(Town.Building arena, double x, double y, double z) {
        return new WonderSite(arena).at(x, y, z);
    }

    /** Von der Welt zurück in die Zeichnung. */
    public static Vec3 from(Town.Building arena, Vec3 world) {
        return new WonderSite(arena).from(world);
    }

    /** Wohin eine Blickrichtung der Zeichnung in der Welt zeigt. */
    public static float yaw(Town.Building arena, float yaw) {
        return new WonderSite(arena).yaw(yaw);
    }

    public static int quarters(Rotation rotation) {
        return WonderSite.quarters(rotation);
    }

    public static Vec3 turn(Rotation rotation, double x, double z) {
        return WonderSite.turn(rotation, x, z);
    }
}
