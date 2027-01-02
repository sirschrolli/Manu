package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.army.FeudOfferScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenEnvoyPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenFeudPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.fall.FallTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.fall.Hold;
import io.github.sirschrolli.kingdomsatwar.war.fall.Successions;
import io.github.sirschrolli.kingdomsatwar.war.fall.Takeover;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feud;
import io.github.sirschrolli.kingdomsatwar.war.feud.FeudTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
import io.github.sirschrolli.kingdomsatwar.war.feud.Vassals;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Reiche zerfallen, neue entstehen (seit 2.0): der Bote des Anwärters, die Schlacht vor der Burg und der Einzug, bei dem ein Banner nach dem anderen die Farben wechselt. */
final class FallShowcase {
    private static final int OX = LeaguerShowcase.OX;
    private static final int OZ = LeaguerShowcase.OZ;

    private FallShowcase() {}

    /** Ein blaues Reich mit einer stattlichen Burg, und wer in Rot nach seinem Thron greift. */
    private static Realm old() {
        for (long s = 1; ; s++) {
            Realm realm = Realm.lesser(61, 17, s * 0x9E3779B1L);
            if (realm.seat() == Realm.Seat.FORTRESS && realm.field() == DyeColor.BLUE && realm.charge() == DyeColor.WHITE && !realm.has(Realm.Trait.UNDERMANNED)) {
                return realm;
            }
        }
    }

    private static Realm rebel(Realm old) {
        for (long s = 1; ; s++) {
            Realm realm = Realm.successor(old, s * 0x632BE5ABL);
            if (realm.field() == DyeColor.RED && realm.charge() == DyeColor.YELLOW && !realm.femaleRuler()) {
                return realm;
            }
        }
    }

    private static void eye(int[] y, Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(OX + eye.x, y[0] + eye.y - player.getEyeHeight(), OZ + eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static Step stand(int[] y, Vec3 from, Vec3 to) {
        return Step.once(minecraft -> {
            eye(y, from, to);
            LocalPlayer player = minecraft.player;
            player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        });
    }

    private static void film(Deque<Step> steps, int[] y, String name, int ticks, DoubleFunction<Vec3[]> path) {
        steps.add(Step.record(name, ticks, f -> { }, f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(y, now[0], now[1]);
        }));
    }

    /** Die Kamera bleibt vor der nächsten Mauer stehen. */
    private static Vec3 clear(int[] y, Vec3 from, Vec3 to) {
        Vec3 base = new Vec3(OX, y[0], OZ);
        var hit = Minecraft.getInstance().level.clip(new net.minecraft.world.level.ClipContext(from.add(base), to.add(base), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
            return to;
        }
        Vec3 way = to.subtract(from);
        double far = hit.getLocation().subtract(base).distanceTo(from);
        return from.add(way.normalize().scale(Math.max(1.0, far - 0.6)));
    }

    private static Vec3 mix(Vec3 a, Vec3 b, double t) {
        double s = t * t * (3.0 - 2.0 * t);
        return a.add(b.subtract(a).scale(s));
    }

    private static ServerPlayer me() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID());
    }

    /** Die Schlacht um den Thron: unter den Mauern der Burg, Blau gegen Rot. */
    static void battle(Deque<Step> steps) {
        int[] y = new int[1];
        Feud[] feud = {null};
        RealmCastlePiece[] piece = new RealmCastlePiece[1];
        Realm old = old();
        Realm rebel = rebel(old);
        LeaguerShowcase.land(steps, y, old, piece, 4_600, false);
        steps.add(stand(y, new Vec3(18.0, 9.0, 58.0), new Vec3(0.0, 2.0, 20.0)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            Successions.reset(level);
            // der Anwärter kommt von Süden, der Herrscher hat die Burg im Rücken
            feud[0] = Feuds.forceCivil(level, rebel, old, new BlockPos(OX, y[0], OZ + 30), -90.0f, Hold.Cause.HARVEST.ordinal());
            KingdomsAtWar.LOGGER.info("[Showcase] Thronstreit: {} ({}) gegen {} ({})", rebel.id(), rebel.displayName().getString(), old.id(), old.displayName().getString());
        }));
        steps.add(Step.until(() -> feud[0] != null && feud[0].stage() == Feud.Stage.BATTLE, 800));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.until(() -> FeudTestAccess.act(feud[0]).equals("STAND"), 1200));
        steps.add(Step.waitTicks(30));
        film(steps, y, "film_aufmarsch", 150, t -> new Vec3[] {mix(new Vec3(26.0, 3.2, 52.0), new Vec3(15.0, 7.0, 62.0), t), mix(new Vec3(2.0, 2.0, 30.0), new Vec3(0.0, 4.0, 6.0), t)});
        steps.add(Step.server(level -> FeudTestAccess.hurry(level, feud[0])));
        film(steps, y, "film_thronschlacht", 320, t -> new Vec3[] {mix(new Vec3(19.0, 5.0, 44.0), new Vec3(10.0, 2.6, 33.0), Math.min(1.0, t * 1.5)), mix(new Vec3(0.0, 2.0, 30.0), new Vec3(-1.0, 1.4, 27.0), t)});
        steps.add(Step.server(level -> FeudTestAccess.rout(level, feud[0], -1, 3)));
        film(steps, y, "film_siegt", 110, t -> new Vec3[] {mix(new Vec3(11.0, 2.4, 40.0), new Vec3(8.0, 3.2, 44.0), t), new Vec3(-1.0, 2.0, 28.0)});
        steps.add(Step.server(level -> {
            Feuds.reset(level);
            Successions.reset(level);
        }));
    }

    /** Der Einzug: Der neue Herrscher steht im Hof, die Besatzung kniet, und die Banner wechseln. */
    static void takeover(Deque<Step> steps) {
        int[] y = new int[1];
        RealmCastlePiece[] piece = new RealmCastlePiece[1];
        Vec3[] lord = {Vec3.ZERO};
        Realm old = old();
        Realm now = rebel(old);
        LeaguerShowcase.land(steps, y, old, piece, 3_600, false);
        int c = LeaguerShowcase.CASTLE;
        steps.add(stand(y, new Vec3(0.0, 24.0, c + 34.0), new Vec3(0.0, 4.0, c)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> {
            Successions.reset(level);
            Feuds.reset(level);
            level.getEntitiesOfClass(RealmLordEntity.class, AABB.of(piece[0].getBoundingBox())).forEach(RealmLordEntity::discard);
        }));
        steps.add(Step.server(level -> {
            Successions.fall(level, old, now, Hold.Cause.HARVEST.ordinal());
            boolean goes = FallTestAccess.enter(level, piece[0], old, now);
            lord[0] = Takeover.lord(now) == null ? new Vec3(0.0, 1.0, c) : Takeover.lord(now).position().subtract(OX, y[0], OZ);
            List<RealmWarriorEntity> men = level.getEntitiesOfClass(RealmWarriorEntity.class, AABB.of(piece[0].getBoundingBox()));
            for (RealmWarriorEntity man : men) {
                Vec3 off = man.position().subtract(OX, y[0], OZ).subtract(lord[0]);
                if (man.badge() != null) {
                    man.showBadge("");                                                         // (ein Name über dem Kopf stünde mitten im Bild)
                } else if (!(man instanceof RealmLordEntity) && off.z > 5.0 && off.z < 24.0 && Math.abs(off.x) < 3.6) {
                    man.discard();                                                             // dort fährt die Kamera
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Einzug: {}, {} Krieger, er steht bei {}", goes, men.size(), lord[0]);
        }));
        steps.add(Step.waitTicks(2));
        // erst vor ihm, dann hinauf, bis die Banner an Mauern und Türmen wechseln
        film(steps, y, "film_einzug", 210, t -> {
            double u = Math.max(0.0, t * 1.3 - 0.3);
            Vec3 to = lord[0].add(mix(new Vec3(0.0, 1.5, 0.0), new Vec3(0.0, 5.0, -4.0), u));
            return new Vec3[] {clear(y, lord[0].add(0.0, 2.6, 0.0), lord[0].add(mix(new Vec3(-2.3, 1.9, 5.0), new Vec3(-0.4, 10.0, 19.0), u))), to};
        });
        film(steps, y, "film_jubel", 90, t -> new Vec3[] {clear(y, lord[0].add(0.0, 1.6, 0.0), lord[0].add(mix(new Vec3(2.9, 2.0, 5.0), new Vec3(1.9, 1.7, 4.0), t))), lord[0].add(0.0, 1.6, 0.0)});
        // noch einmal von außen: Die Welle geht über Mauern und Türme
        int[] south = new int[1];
        steps.add(Step.server(level -> {
            Takeover.stop();
            Successions.reset(level);
            for (BlockPos pos : Vassals.banners(level, piece[0].getBoundingBox())) {
                Vassals.paint(level, pos, old);
            }
            south[0] = piece[0].getBoundingBox().maxZ() - OZ;
        }));
        steps.add(Step.once(minecraft -> {
            eye(y, new Vec3(24.0, 13.0, south[0] + 24.0), new Vec3(0.0, 9.0, c + 12.0));
            LocalPlayer player = minecraft.player;
            player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> {
            Successions.fall(level, old, now, Hold.Cause.HARVEST.ordinal());
            FallTestAccess.enter(level, piece[0], old, now);
        }));
        film(steps, y, "film_welle", 200, t -> new Vec3[] {mix(new Vec3(24.0, 13.0, south[0] + 24.0), new Vec3(-8.0, 20.0, south[0] + 20.0), t), new Vec3(0.0, 9.0, c + 12.0)});
        steps.add(Step.server(level -> {
            Takeover.stop();
            Successions.reset(level);
        }));
    }

    /** Die Fenster: der Gesandte eines wankenden Reichs und die beiden Boten. */
    static void windows(Deque<Step> steps) {
        int[] y = new int[1];
        int[] id = new int[2];
        Realm old = old();
        Realm rebel = rebel(old);
        HonourShowcase.land(steps, y, 3_600, false);
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(HonourShowcase.look(y, 1.6, 1.9, 4.4, 0.0, 1.3, 0.0));
        steps.add(Step.server(level -> {
            Successions.reset(level);
            Hold.set(level, old, 20, Hold.Cause.HARVEST);
            RealmEnvoyEntity envoy = Envoys.REALM_ENVOY.get().create(level, EntitySpawnReason.EVENT);
            envoy.setRealm(old);
            envoy.snapTo(HonourShowcase.OX - 0.9, y[0], HonourShowcase.OZ + 0.5, -10.0f, 0.0f);
            envoy.setNoAi(true);
            level.addFreshEntity(envoy);
            id[0] = envoy.getId();
            Feud feud = Feuds.forceCivil(level, rebel, old, new BlockPos(HonourShowcase.OX, y[0], HonourShowcase.OZ), 0.0f, Hold.Cause.HARVEST.ordinal());
            MessengerEntity messenger = Envoys.MESSENGER.get().create(level, EntitySpawnReason.EVENT);
            messenger.snapTo(HonourShowcase.OX + 1.1, y[0], HonourShowcase.OZ + 0.5, -20.0f, 0.0f);
            messenger.send(feud, 1, level.players().getFirst());
            messenger.setNoAi(true);
            level.addFreshEntity(messenger);
            id[1] = messenger.getId();
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> {
            Feuds.reset(level);                                                                // (sonst stünde da „Streit um den Thron“)
            if (level.getEntity(id[0]) instanceof RealmEnvoyEntity envoy) {
                ModNetwork.send(me(), OpenEnvoyPayload.of(level, me(), envoy, null, false));
            }
        }));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("fenster_wankt"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.waitTicks(4));
        for (int i = 0; i < 2; i++) {
            boolean theirs = i == 0;
            steps.add(Step.screen(minecraft -> new FeudOfferScreen(new OpenFeudPayload(id[1], theirs ? rebel.id() : old.id(), theirs ? old.id() : rebel.id(), (theirs ? 1 : 2) * Feud.CIVIL, 162, false,
                    false, false, 2, 2, 380))));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot("fenster_" + (theirs ? "anwaerter" : "herrscher")));
            steps.add(Step.screen(minecraft -> null));
            steps.add(Step.waitTicks(3));
        }
        steps.add(Step.hud(false));
        steps.add(Step.server(Successions::reset));
    }
}
