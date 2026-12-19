package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.block.Blocks;

/**
 * Die naturgetreuen Spinnen (1.0 Beta 2): alle Arten nebeneinander und einzeln aus der Nähe, von oben, die Drohgebärde, eine
 * Spinne, die eine Wand hinaufläuft (Bildfolge), der Wechselschritt (Bildfolge von der Seite), die Augen bei Nacht, das
 * Einkrümmen im Tod und zum Vergleich das klassische Aussehen und die Mooslinge (Arachnophobie-Modus).
 */
final class SpiderShowcase {
    private static final int X0 = 9000;
    private static final int Z0 = 9000;

    private SpiderShowcase() {}

    private static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, double x, double z, float yaw, Consumer<T> setup) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            return null;
        }
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.snapTo(x, Showcase.ground, z, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        setup.accept(mob);
        level.addFreshEntity(mob);
        return mob;
    }

    /** Die Kamera bei (cx, Augenhöhe ce über dem Boden, cz), Blick auf (tx, ty, tz). */
    private static void look(Deque<Step> steps, String name, double cx, double ce, double cz, double tx, double ty, double tz, int wait) {
        double dx = tx - cx;
        double dz = tz - cz;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(ce - ty, Math.hypot(dx, dz)));
        steps.add(Showcase.tp(cx, ce - 1.62, cz, yaw, pitch));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.screenshot(name));
    }

    static void spiders(Deque<Step> steps) {
        Mob[] mobs = new Mob[10];
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ModClientConfig.SPIDER_LOOK.set(ModClientConfig.SpiderLook.DETAILED)));
        steps.add(Showcase.tp(X0 + 7.5, 0.4, Z0 + 9.0, 180, 8));
        steps.add(Step.waitTicks(10));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            Showcase.fill(level, new BlockPos(X0 - 14, g - 1, Z0 - 16), new BlockPos(X0 + 44, g - 1, Z0 + 18), Blocks.GRASS_BLOCK.defaultBlockState());
            Showcase.fill(level, new BlockPos(X0 - 14, g, Z0 - 16), new BlockPos(X0 + 44, g + 18, Z0 + 18), Blocks.AIR.defaultBlockState());
            // eine Wand zum Hinauflaufen
            Showcase.fill(level, new BlockPos(X0 + 26, g, Z0 - 7), new BlockPos(X0 + 34, g + 9, Z0 - 7), Blocks.STONE_BRICKS.defaultBlockState());
            int i = 0;
            for (var look : WildSpider.Look.values()) {
                mobs[i] = spawn(level, ModEntities.SPIDER.get(), X0 + i * 3 + 0.5, Z0 + 0.5, 0.0f, m -> m.setLook(look));
                i++;
            }
            mobs[4] = spawn(level, ModEntities.CAVE_SPIDER.get(), X0 + 12.5, Z0 + 0.5, 0.0f, m -> { });
            mobs[5] = spawn(level, ModEntities.BROOD_MOTHER.get(), X0 + 19.5, Z0 - 2.5, 20.0f, m -> { });
            mobs[6] = spawn(level, ModEntities.SPIDER.get(), X0 + 6.5, Z0 + 13.5, 0.0f, m -> {
                m.setLook(WildSpider.Look.WALD);
                m.setAggressive(true);
            });
            mobs[7] = spawn(level, ModEntities.SPIDER.get(), X0 + 30.5, Z0 - 4.5, 180.0f, m -> m.setLook(WildSpider.Look.WALD));
            mobs[8] = spawn(level, ModEntities.SPIDER.get(), X0 - 8.5, Z0 + 0.5, -90.0f, m -> m.setLook(WildSpider.Look.DSCHUNGEL));
            mobs[9] = spawn(level, ModEntities.SPIDER.get(), X0 + 0.5, Z0 + 12.5, 30.0f, m -> m.setLook(WildSpider.Look.WUESTE));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(200));

        // ---------------------------------------------------------------- alle Arten, dann jede aus der Nähe
        look(steps, "spiders_group", X0 + 7.0, 2.4, Z0 + 10.5, X0 + 7.0, 0.3, Z0 + 0.5, 40);
        String[] names = {"wald", "wueste", "dschungel", "schnee", "hoehle"};
        for (int i = 0; i < 5; i++) {
            double sx = X0 + (i == 4 ? 12.5 : i * 3 + 0.5);
            double near = i == 4 ? 1.5 : 2.0;
            look(steps, "spider_" + names[i], sx + near * 0.8, 1.05, Z0 + 0.5 + near, sx, 0.35, Z0 + 0.5, 12);
        }
        look(steps, "spider_wald_top", X0 + 0.5, 3.0, Z0 + 1.6, X0 + 0.5, 0.0, Z0 + 0.5, 12);
        look(steps, "spider_wald_side", X0 - 2.2, 0.6, Z0 + 0.5, X0 + 0.5, 0.4, Z0 + 0.5, 12);
        look(steps, "spider_brood", X0 + 23.5, 2.6, Z0 + 5.5, X0 + 19.5, 0.6, Z0 - 2.5, 12);
        look(steps, "spider_threat", X0 + 8.4, 0.9, Z0 + 15.8, X0 + 6.5, 0.6, Z0 + 13.5, 20);

        // ---------------------------------------------------------------- an der Wand: erst heran, dann hinauf
        // (ohne KI bewegt Minecraft die Spinne nicht – darum wird sie Bild für Bild versetzt und klettert wie von selbst)
        steps.add(Showcase.tp(X0 + 33.5, 2.4 - 1.62 + 1.2, Z0 - 1.5, 135, 20));
        steps.add(Step.waitTicks(10));
        int[] frame = {0};
        steps.add(Step.record("spider_climb", 40, minecraft -> minecraft.getSingleplayerServer().execute(() -> {
            if (mobs[7] instanceof Spider m) {
                int f = frame[0]++;
                double z = Math.max(Z0 - 5.28, Z0 - 4.5 - f * 0.11);
                double y = Showcase.ground + Math.max(0, f - 7) * 0.1;
                boolean wall = f >= 7;
                m.setYRot(180.0f);
                m.setYBodyRot(180.0f);
                m.setYHeadRot(180.0f);
                m.setPos(X0 + 30.5, y, z);
                m.horizontalCollision = wall;
                m.setClimbing(wall);
            }
        })));
        steps.add(Step.command("tick unfreeze"));

        // ---------------------------------------------------------------- der Wechselschritt von der Seite
        steps.add(Step.record("spider_walk", 24, minecraft -> {
            Mob m = mobs[8];
            if (m == null) {
                return;
            }
            minecraft.getSingleplayerServer().execute(() -> {
                m.setYRot(-90.0f);
                m.setYBodyRot(-90.0f);
                m.setYHeadRot(-90.0f);
                m.setPos(m.getX() + 0.13, m.getY(), m.getZ());
            });
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 180 10", m.getX(), Showcase.ground + 0.15,
                    m.getZ() + 3.2));
        }));
        steps.add(Step.command("tick unfreeze"));

        // ---------------------------------------------------------------- bei Nacht: das Augenleuchten
        steps.add(Step.command("time set 18000"));
        steps.add(Step.waitTicks(20));
        look(steps, "spiders_night", X0 + 7.0, 1.8, Z0 + 7.5, X0 + 7.0, 0.3, Z0 + 0.5, 20);
        look(steps, "spider_night_close", X0 + 1.6, 0.8, Z0 + 2.2, X0 + 0.5, 0.45, Z0 + 0.5, 10);
        steps.add(Step.command("time set 6000"));

        // ---------------------------------------------------------------- im Tod: auf dem Rücken, die Beine eingekrümmt
        steps.add(Showcase.tp(X0 + 2.6, 1.0 - 1.62 + 0.6, Z0 + 14.6, 150, 30));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            if (mobs[9] != null) {
                mobs[9].kill(level);
            }
        }));
        steps.add(Step.record("spider_death", 18, minecraft -> { }));
        steps.add(Step.command("tick unfreeze"));

        // ---------------------------------------------------------------- zum Vergleich: klassisch und Mooslinge
        steps.add(Step.once(minecraft -> ModClientConfig.SPIDER_LOOK.set(ModClientConfig.SpiderLook.CLASSIC)));
        look(steps, "spiders_classic", X0 + 7.0, 2.4, Z0 + 10.5, X0 + 7.0, 0.3, Z0 + 0.5, 10);
        steps.add(Step.once(minecraft -> ModClientConfig.SPIDER_LOOK.set(ModClientConfig.SpiderLook.MOOSLING)));
        look(steps, "spiders_moosling", X0 + 7.0, 2.4, Z0 + 10.5, X0 + 7.0, 0.3, Z0 + 0.5, 10);
        steps.add(Step.once(minecraft -> ModClientConfig.SPIDER_LOOK.set(ModClientConfig.SpiderLook.DETAILED)));
        steps.add(Step.hud(true));
    }
}
