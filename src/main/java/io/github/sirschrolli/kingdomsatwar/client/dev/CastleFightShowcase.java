package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code burgkampf}, seit 2.0): Jeder der vier großen Herrscher kämpft in seinem eigenen Thronsaal, in einer Burg, wie die Welt sie
 * baut – mit Säulen, Podest, Decke und seinen Wachen. Ein zäher Gegner kommt herein; ein Teil der Bilder zeigt den Kampf, das Protokoll sagt,
 * wo der Herrscher steht, was er tut und ob er irgendwo hängen bleibt. {@code -Dkingdomsatwar.realms=eisenmark,…}: nur diese Burgen.
 */
final class CastleFightShowcase {
    private CastleFightShowcase() {}

    private static final class Court {
        final double[] c = new double[5];
        int lord = -1;
        int foe = -1;
        Vec3 seat = Vec3.ZERO;
        /** Der Weg vom Thron zur Saaltür. */
        Vec3 south = new Vec3(0.0, 0.0, 1.0);
        int stuck;
        int seen;
    }

    /** {@code thronsaal}: Jeder der vier großen Herrscher auf seinem Thron, neben ihm der Gesandte. */
    static void halls(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.command("difficulty normal"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(6)));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.command("weather clear"));
        for (Realm realm : Realm.values()) {
            Court court = new Court();
            steps.add(Step.server(level -> CastleShowcase.generate(level, realm, court.c)));
            steps.add(Step.until(() -> court.c[3] != 0, 6000));
            steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                    "tp @s %.2f %.2f %.2f", court.c[0], court.c[2] + 9.0, court.c[1]))));
            steps.add(Step.waitTicks(100));
            steps.add(Step.waitForChunks(1500));
            steps.add(Step.server(level -> find(level, realm, court)));
            steps.add(Step.waitTicks(10));
            double[][] views = {{5.6, 0.6, 0.0, 1.1}, {5.0, -1.9, -0.2, 0.9}, {4.2, 2.6, 0.1, 1.3}};
            for (int i = 0; i < views.length; i++) {
                double[] v = views[i];
                steps.add(Step.once(minecraft -> look(minecraft, court.seat.add(court.south.scale(v[0])).add(court.south.z * v[1], -0.9 + v[2], -court.south.x * v[1]),
                        court.seat.add(court.south.z * 0.9, v[3], -court.south.x * 0.9))));
                steps.add(Step.waitTicks(i == 0 ? 120 : 40));
                steps.add(Step.screenshot("thronsaal_" + realm.id() + "_" + i));
            }
        }
    }

    static void fight(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.command("difficulty normal"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(6)));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.command("weather clear"));
        String only = System.getProperty("kingdomsatwar.realms", "");
        for (Realm realm : Realm.values()) {
            if (!only.isBlank() && !java.util.Arrays.asList(only.split(",")).contains(realm.id())) {
                continue;
            }
            Court court = new Court();
            steps.add(Step.server(level -> CastleShowcase.generate(level, realm, court.c)));
            steps.add(Step.until(() -> court.c[3] != 0, 6000));
            steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                    "tp @s %.2f %.2f %.2f", court.c[0], court.c[2] + 9.0, court.c[1]))));
            steps.add(Step.waitTicks(100));
            steps.add(Step.waitForChunks(1500));
            steps.add(Step.server(level -> find(level, realm, court)));
            steps.add(Step.waitTicks(10));
            steps.add(Step.once(minecraft -> look(minecraft, court.seat.add(court.south.scale(9.0)).add(court.south.z * 2.4, 1.0, -court.south.x * 2.4), court.seat.add(0.0, 1.2, 0.0))));
            steps.add(Step.waitTicks(50));
            steps.add(Step.screenshot("burgkampf_" + realm.id() + "_00"));
            steps.add(Step.server(level -> enter(level, court)));
            for (int i = 1; i <= 18; i++) {
                int number = i;
                steps.add((minecraft, ticks) -> {
                    follow(minecraft, court, number);
                    return ticks >= 22;
                });
                steps.add(Step.server(level -> report(level, realm, court, number)));
                steps.add(Step.screenshot(String.format(Locale.ROOT, "burgkampf_%s_%02d", realm.id(), i)));
                if (i == 9) {
                    // die halbe Kraft ist fort: zweite Phase
                    steps.add(Step.server(level -> {
                        if (level.getEntity(court.lord) instanceof RealmLordEntity lord) {
                            lord.forcePhase(2);
                        }
                    }));
                }
            }
            steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Burgkampf {}: von {} Blicken {} mal in der Wand", realm.id(), court.seen, court.stuck)));
        }
    }

    private static void find(ServerLevel level, Realm realm, Court court) {
        RealmCastlePiece piece = RealmWar.castle(level, realm);
        if (piece == null) {
            KingdomsAtWar.LOGGER.info("[Showcase] Burgkampf {}: keine Burg", realm.id());
            return;
        }
        float yaw = piece.southYaw() * Mth.DEG_TO_RAD;
        court.south = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        AABB all = AABB.of(piece.getBoundingBox()).inflate(8.0);
        for (RealmLordEntity lord : level.getEntitiesOfClass(RealmLordEntity.class, all)) {
            court.lord = lord.getId();
            court.seat = lord.position();
        }
        java.util.Map<String, Integer> men = new java.util.TreeMap<>();
        level.getEntitiesOfClass(RealmWarriorEntity.class, all).forEach(man -> men.merge(man.role().id(), 1, Integer::sum));
        KingdomsAtWar.LOGGER.info("[Showcase] Burgkampf {}: Herrscher {} bei {}, Besatzung {}", realm.id(), court.lord, court.seat, men);
    }

    /** Der Gegner: ein eigener Ritter mit sehr viel Kraft, sieben Schritte vor dem Thron. */
    private static void enter(ServerLevel level, Court court) {
        if (!(level.getEntity(court.lord) instanceof RealmLordEntity lord)) {
            return;
        }
        Mob soldier = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
        soldier.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        soldier.setHealth(1000.0f);
        Vec3 at = court.seat.add(court.south.scale(7.5));
        soldier.snapTo(at.x, at.y + 0.2, at.z, 0.0f, 0.0f);
        soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.COMMAND, null);
        soldier.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        soldier.setHealth(1000.0f);
        soldier.setPersistenceRequired();
        level.addFreshEntity(soldier);
        court.foe = soldier.getId();
        soldier.setTarget(lord);
        lord.setTarget(soldier);
    }

    private static void report(ServerLevel level, Realm realm, Court court, int number) {
        Entity foe = level.getEntity(court.foe);
        if (!(level.getEntity(court.lord) instanceof RealmLordEntity lord)) {
            return;
        }
        if (foe instanceof LivingEntity living && living.getHealth() < 600.0f) {
            living.setHealth(1000.0f);
        }
        Vec3 way = lord.position().subtract(court.seat);
        boolean wall = lord.isInWall();
        court.seen++;
        court.stuck += wall ? 1 : 0;
        KingdomsAtWar.LOGGER.info(String.format(Locale.ROOT, "[Showcase] %s %02d: %.1f vor dem Thron, %.1f zur Seite, %+.1f hoch, Gegner %.1f fern, Leben %.0f, Zug %d%s%s", realm.id(), number,
                way.dot(court.south), way.x * court.south.z - way.z * court.south.x, way.y, foe == null ? -1.0 : foe.distanceTo(lord), lord.getHealth(), lord.actNumber(), wall ? ", IN DER WAND" : "",
                lord.horizontalCollision ? ", stößt an" : ""));
    }

    /** Die Kamera steht mal rechts, mal links im Saal und blickt auf die beiden. */
    private static void follow(Minecraft minecraft, Court court, int number) {
        Entity lord = minecraft.level == null ? null : minecraft.level.getEntity(court.lord);
        Entity foe = minecraft.level == null ? null : minecraft.level.getEntity(court.foe);
        if (lord == null || foe == null) {
            return;
        }
        Vec3 mid = lord.position().lerp(foe.position(), 0.4).add(0.0, 1.2, 0.0);
        Vec3 side = new Vec3(court.south.z, 0.0, -court.south.x);
        double ahead = Math.max(6.0, mid.subtract(court.seat).dot(court.south) + 5.0);
        Vec3 eye = court.seat.add(court.south.scale(ahead)).add(side.scale(number % 6 < 3 ? 3.4 : -3.4)).add(0.0, 1.6, 0.0);
        look(minecraft, eye, mid);
    }

    private static void look(Minecraft minecraft, Vec3 eye, Vec3 at) {
        Vec3 way = at.subtract(eye.add(0.0, 1.62, 0.0));
        float yaw = (float) (-Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(way.y, Math.sqrt(way.x * way.x + way.z * way.z)) * Mth.RAD_TO_DEG);
        minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y, eye.z, yaw, pitch));
    }
}
