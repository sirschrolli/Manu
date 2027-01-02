package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.HonourShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.HonourShowcase.OZ;


import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.Deque;
import java.util.function.DoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Die Hängenden Gärten, das zweite Wunder der Siedlung (seit 2.0). */
final class TerraceShowcase {
    private TerraceShowcase() {}

    private static Vec3 mix(double x0, double y0, double z0, double x1, double y1, double z1, double t) {
        return HonourShowcase.mix(new Vec3(x0, y0, z0), new Vec3(x1, y1, z1), t);
    }

    private static void film(Deque<Step> steps, int[] y, String name, int ticks, DoubleFunction<Vec3[]> path) {
        HonourShowcase.film(steps, y, name, ticks, f -> { }, path);
    }

    /** Die Wiese und darauf die Gärten, mit der Treppe nach −z. */
    static void gardens(Deque<Step> steps, int[] y, int time) {
        HonourShowcase.land(steps, y, time, false);
        steps.add(Step.server(level -> {
            long start = System.nanoTime();
            // (die Mitte der Grundfläche liegt nicht in der Mitte der Zeichnung: So steht die Mitte der Zeichnung auf OX/OZ)
            BlockPos middle = WonderPlans.local(WonderPlans.GARDENS, 0, 0, 0);
            WonderPlans.blueprint(WonderPlans.GARDENS).placeAll(level, new BlockPos(OX - middle.getX(), y[0], OZ - middle.getZ()), Rotation.NONE);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(OX, y[0], OZ)).inflate(60.0)).forEach(ItemEntity::discard);
            KingdomsAtWar.LOGGER.info("[Showcase] Gärten gebaut in {} ms, Mitte {} {} {}", (System.nanoTime() - start) / 1_000_000L, OX, y[0], OZ);
        }));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(1600));
        steps.add(Step.server(level -> level.getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(OX, y[0], OZ)).inflate(60.0)).forEach(ItemEntity::discard)));
    }

    /** Der Bau von allen Seiten. */
    static void building(Deque<Step> steps) {
        int[] y = new int[1];
        gardens(steps, y, 8_400);
        film(steps, y, "film_aussen", 180, t -> {
            double a = -1.1 + 1.2 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 54.0, 17.0 + 10.0 * t, -Math.cos(a) * 54.0), new Vec3(0.0, 11.0, 0.0)};
        });
        double[][] shots = {{-4, 7, -52, 0, 13, 0}, {-36, 24, -42, -1, 10, -2}, {-14, 2.2, -33, -2, 10, -6}, {-19, 6.9, -18.4, 2, 9, -12}, {13, 11.9, -11, -8, 13, 4}, {34, 20, 40, 0, 10, 0},
                {-9, 27, -13, 0, 22, 8}, {11.6, 1.7, -11.5, -3, 1.3, -4}, {5, 22, -2.5, 1, 22.5, 9}, {-28, 4, -6, -20, 5, 6}};
        for (int i = 0; i < shots.length; i++) {
            double[] s = shots[i];
            steps.add(HonourShowcase.look(y, s[0], s[1], s[2], s[3], s[4], s[5]));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot("g" + (i + 1)));
        }
        film(steps, y, "film_treppe", 150, t -> new Vec3[] {mix(0.0, 1.8, -36.0, 0.0, 22.5, -2.5, t), mix(0.0, 8.0, -12.0, 0.0, 23.5, 9.0, t)});
        film(steps, y, "film_wasser", 100, t -> new Vec3[] {mix(-15.0, 2.2, -30.0, -11.0, 3.0, -31.0, t), new Vec3(-6.5, 5.5, -19.0)});
    }
}
