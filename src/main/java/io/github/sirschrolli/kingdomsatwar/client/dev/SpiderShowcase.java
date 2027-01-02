package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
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

    /** Die besonderen Spinnen in einer Reihe, nach Größe: (Name, Art, Lage x, Abstand der Nahaufnahme, Höhe des Blickziels). */
    private record Special(String name, Supplier<? extends EntityType<? extends Mob>> type, double x, double near, double aim) {}

    private static final List<Special> SPECIALS = List.of(
            new Special("spinnling", ModEntities.SPIDERLING::get, 0.5, 1.4, 0.2),
            new Special("sternspinnling", ModEntities.STAR_SPIDERLING::get, 3.0, 1.6, 0.25),
            new Special("weberin", ModEntities.WEB_WEAVER::get, 6.5, 2.4, 0.45),
            new Special("spinne", ModEntities.SPIDER::get, 10.5, 2.2, 0.4),
            new Special("eisspinne", ModEntities.ICE_SPIDER::get, 15.0, 3.2, 0.6),
            new Special("ritter", ModEntities.SPIDER_KNIGHT::get, 20.5, 3.6, 1.0),
            new Special("koenigin", ModEntities.SPIDER_QUEEN::get, 27.0, 4.6, 0.9),
            new Special("sternenweberin", ModEntities.STAR_WEAVER::get, 36.0, 7.0, 1.4));

    /**
     * Die besonderen Spinnen (Spinnennest, Eis, Leere) nebeneinander – einmal naturgetreu, einmal im Arachnophobie-Modus als
     * Mooslinge, dazu jede aus der Nähe, ein watschelnder Moosling und einer, der umkippt.
     */
    static void specials(Deque<Step> steps) {
        int x0 = X0 + 200;
        Mob[] mobs = new Mob[SPECIALS.size()];
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ModClientConfig.SPIDER_LOOK.set(ModClientConfig.SpiderLook.DETAILED)));
        steps.add(Showcase.tp(x0 + 18.0, 0.4, Z0 + 16.0, 180, 8));
        steps.add(Step.waitTicks(10));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            Showcase.fill(level, new BlockPos(x0 - 12, g - 1, Z0 - 14), new BlockPos(x0 + 50, g - 1, Z0 + 24), Blocks.GRASS_BLOCK.defaultBlockState());
            Showcase.fill(level, new BlockPos(x0 - 12, g, Z0 - 14), new BlockPos(x0 + 50, g + 16, Z0 + 24), Blocks.AIR.defaultBlockState());
            for (int i = 0; i < SPECIALS.size(); i++) {
                Special s = SPECIALS.get(i);
                mobs[i] = spawn(level, s.type().get(), x0 + s.x(), Z0 + 0.5, 0.0f, m -> { });
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(200));

        // ---------------------------------------------------------------- naturgetreu, dann als Mooslinge
        for (String mode : new String[] {"detailed", "moosling"}) {
            ModClientConfig.SpiderLook look = mode.equals("detailed") ? ModClientConfig.SpiderLook.DETAILED : ModClientConfig.SpiderLook.MOOSLING;
            steps.add(Step.once(minecraft -> ModClientConfig.SPIDER_LOOK.set(look)));
            look(steps, "special_" + mode, x0 + 18.0, 4.5, Z0 + 17.0, x0 + 18.0, 0.6, Z0 + 0.5, 30);
            for (Special s : SPECIALS) {
                double sx = x0 + s.x();
                look(steps, "special_" + mode + "_" + s.name(), sx + s.near() * 0.7, s.aim() + s.near() * 0.45, Z0 + 0.5 + s.near(),
                        sx, s.aim(), Z0 + 0.5, 10);
            }
        }

        // ---------------------------------------------------------------- ein watschelnder Moosling (der Ritter) von der Seite
        Special knight = SPECIALS.get(5);
        steps.add(Step.record("moosling_walk", 20, minecraft -> {
            Mob m = mobs[5];
            if (m == null) {
                return;
            }
            minecraft.getSingleplayerServer().execute(() -> {
                m.setYRot(-90.0f);
                m.setYBodyRot(-90.0f);
                m.setYHeadRot(-90.0f);
                m.setPos(m.getX() + 0.12, m.getY(), m.getZ());
            });
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 180 12", m.getX(), Showcase.ground + 0.6,
                    m.getZ() + 4.2));
        }));
        steps.add(Step.command("tick unfreeze"));

        // ---------------------------------------------------------------- einer kippt um (die Weberin)
        steps.add(Showcase.tp(x0 + 6.5 + 1.8, 1.2 - 1.62 + 0.2, Z0 + 3.2, 150, 20));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            if (mobs[2] != null) {
                mobs[2].kill(level);
            }
        }));
        steps.add(Step.record("moosling_death", 16, minecraft -> { }));
        steps.add(Step.command("tick unfreeze"));
        steps.add(Step.once(minecraft -> ModClientConfig.SPIDER_LOOK.set(ModClientConfig.SpiderLook.DETAILED)));
        steps.add(Step.hud(true));
    }
}
