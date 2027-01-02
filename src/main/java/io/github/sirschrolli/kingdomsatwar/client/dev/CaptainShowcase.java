package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.army.CaptainOfferScreen;
import io.github.sirschrolli.kingdomsatwar.client.army.CaptainsScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.network.CaptainListPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenCaptainPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainKit;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.captain.Flaw;
import io.github.sirschrolli.kingdomsatwar.war.captain.Quirk;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Hauptleute mit Namen (seit 2.0, Teil 10): {@code hauptleute} stellt sie nebeneinander, {@code hauptleute_flucht} zeigt, was ohne Hauptmann aus seinem Heer wird,
 * {@code hauptleute_duell} den Zweikampf im Kreis, {@code hauptleute_fenster} die beiden Fenster.
 */
final class CaptainShowcase {
    private CaptainShowcase() {}

    private record One(Realm realm, String name, boolean female, Quirk quirk, CaptainKit kit, int level, int scars, int face) {
        String badge() {
            return new CaptainBadge(this.name, this.female, this.quirk, this.level, this.scars, this.kit, this.face).write();
        }
    }

    private static final List<One> CAST = List.of(
            new One(Realm.EISENMARK, "Wulfram", false, Quirk.WALL, CaptainKit.LONG, 1, 0, 3),
            new One(Realm.RABENSTEIN, "Isolde", true, Quirk.FOX, CaptainKit.SWORD, 2, 4, 11),
            new One(Realm.DORNFELS, "Gerold", false, Quirk.TORCH, CaptainKit.HALBERD, 4, 1, 5),
            new One(Realm.SILBERAU, "Hedwig", true, Quirk.HAWK, CaptainKit.GREAT, 5, 2, 8),
            new One(Realm.EISENMARK, "Ragnar", false, Quirk.BEAR, CaptainKit.AXES, 7, 24, 14),
            new One(Realm.RABENSTEIN, "Konrad", false, Quirk.DUEL, CaptainKit.LONG, 9, 17, 9));

    private static RealmWarriorEntity captain(ServerLevel level, Stage stage, One one, double x, double z, float yaw, boolean still) {
        RealmWarriorEntity man = RealmTroopShowcase.troop(level, stage, WarriorRole.CAPTAIN, one.realm, x, z, yaw, still);
        CaptainTestAccess.put(level, man, one.name, one.female, one.quirk, Flaw.REAR, one.kit, one.level, one.scars, one.face);
        return man;
    }

    static void line(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        double gap = 1.9;
        double left = (CAST.size() - 1) * -0.5 * gap;
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < CAST.size(); i++) {
                double x = left + i * gap;
                captain(level, stage, CAST.get(i), x, 0.0, (float) (x * -3.0), true);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 2.1, 9.2, 0.0, 1.35, 0.0));
        steps.add(Step.waitTicks(70));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("hauptleute_reihe"));
        for (int i = 0; i < CAST.size(); i++) {
            double x = left + i * gap;
            steps.add(RulerShowcase.at(stage, x + 0.7, 1.95, 3.1, x, 1.45, 0.0));
            steps.add(Step.waitTicks(16));
            steps.add(Step.screenshot("hauptleute_" + i + "_" + CAST.get(i).name.toLowerCase(java.util.Locale.ROOT)));
        }
        // einmal an allen vorbei
        steps.add(Step.waitTicks(10));
        film(steps, stage, "film_reihe", 130, f -> { }, t -> new Vec3[] {mix(new Vec3(left - 0.9, 1.9, 3.5), new Vec3(-left + 1.3, 1.9, 3.3), t), mix(new Vec3(left - 0.1, 1.4, 0.0), new Vec3(-left + 0.2, 1.42, 0.0), t)});
    }

    /** Die Kamera steht für dieses eine Bild genau hier (auch zwischen zwei Ticks). */
    private static void eye(Minecraft minecraft, Stage stage, Vec3 eye, Vec3 target) {
        LocalPlayer player = minecraft.player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(OX + eye.x, stage.y + eye.y - player.getEyeHeight(), OZ + eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static void film(Deque<Step> steps, Stage stage, String name, int ticks, java.util.function.IntConsumer before, DoubleFunction<Vec3[]> path) {
        steps.add(Step.record(name, ticks, before, f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(Minecraft.getInstance(), stage, now[0], now[1]);
        }));
    }

    private static Vec3 mix(Vec3 a, Vec3 b, double t) {
        double s = t * t * (3.0 - 2.0 * t);
        return a.add(b.subtract(a).scale(s));
    }

    private static void later(Minecraft minecraft, java.util.function.Consumer<ServerLevel> job) {
        minecraft.getSingleplayerServer().execute(() -> job.accept(minecraft.getSingleplayerServer().overworld()));
    }

    /** Der Hauptmann fällt – und sein Heer läuft. */
    static void rout(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        int[] ids = new int[2];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            RealmWarriorEntity captain = captain(level, stage, CAST.get(4), 0.0, 0.0, 180.0f, false);
            captain.confine(0.0);
            ids[0] = captain.getId();
            List<WarriorRole> roles = List.of(WarriorRole.FOOTMAN, WarriorRole.PIKEMAN, WarriorRole.FOOTMAN, WarriorRole.HALBERDIER, WarriorRole.FOOTMAN, WarriorRole.ARCHER, WarriorRole.CROSSBOWMAN,
                    WarriorRole.ARCHER, WarriorRole.GREATSWORD, WarriorRole.FOOTMAN);
            List<RealmWarriorEntity> men = new ArrayList<>();
            for (int i = 0; i < roles.size(); i++) {
                men.add(RealmTroopShowcase.troop(level, stage, roles.get(i), CAST.get(4).realm, (i % 5 - 2) * 1.7, 2.6 + i / 5 * 2.2, 180.0f, false));
            }
            SoldierEntity foe = foe(level, stage, 0.0, -2.6, 0.0f);
            ids[1] = foe.getId();
            captain.setTarget(foe);
            men.forEach(man -> man.setTarget(foe));
            foe.setTarget(captain);
        }));
        steps.add(RulerShowcase.at(stage, 6.4, 2.6, -5.0, 0.0, 1.1, 1.0));
        steps.add(Step.waitTicks(46));
        steps.add(Step.waitForChunks(400));
        film(steps, stage, "film_flucht", 118, f -> {
            if (f == 26) {
                later(Minecraft.getInstance(), level -> {
                    if (level.getEntity(ids[0]) instanceof RealmWarriorEntity captain && level.getEntity(ids[1]) instanceof LivingEntity foe) {
                        captain.setHealth(1.0f);
                        captain.hurtServer(level, level.damageSources().mobAttack(foe), 1000.0f);
                    }
                });
            }
        }, t -> new Vec3[] {mix(new Vec3(4.6, 3.6, -8.4), new Vec3(3.0, 3.3, 0.5), t), mix(new Vec3(0.0, 1.1, 1.6), new Vec3(-0.4, 0.8, 11.0), t)});
    }

    private static SoldierEntity foe(ServerLevel level, Stage stage, double x, double z, float yaw) {
        SoldierEntity foe = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
        foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        foe.setHealth(1000.0f);
        RulerShowcase.place(level, foe, new Vec3(OX + x, stage.y, OZ + z), yaw, false);
        return foe;
    }

    /** Zweikampf: Sie bilden den Kreis, und in der Mitte schlagen sich zwei. */
    static void duel(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            RealmWarriorEntity captain = captain(level, stage, CAST.get(5), 0.0, 1.6, 180.0f, false);
            List<RealmWarriorEntity> men = new ArrayList<>();
            List<WarriorRole> roles = List.of(WarriorRole.FOOTMAN, WarriorRole.PIKEMAN, WarriorRole.HALBERDIER, WarriorRole.BANNERMAN, WarriorRole.FOOTMAN, WarriorRole.ARCHER, WarriorRole.DRUMMER, WarriorRole.KNIGHT,
                    WarriorRole.FOOTMAN, WarriorRole.CROSSBOWMAN);
            for (int i = 0; i < roles.size(); i++) {
                men.add(RealmTroopShowcase.troop(level, stage, roles.get(i), CAST.get(5).realm, (i % 5 - 2) * 2.0, 5.0 + i / 5 * 2.0, 180.0f, false));
            }
            SoldierEntity foe = foe(level, stage, 0.0, -1.8, 0.0f);
            captain.setTarget(foe);
            men.forEach(man -> man.setTarget(foe));
            foe.setTarget(captain);
            captain.mind().duelWith(level, foe);
        }));
        steps.add(RulerShowcase.at(stage, 9.0, 5.4, 6.0, 0.0, 0.8, 0.0));
        steps.add(Step.waitTicks(100));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.screenshot("duell_kreis"));
        double[] mid = {0.0, 0.0};
        film(steps, stage, "film_duell", 130, f -> { }, t -> {
            double a = Math.toRadians(30.0 + 50.0 * t);
            // die beiden in der Mitte behalten
            Minecraft minecraft = Minecraft.getInstance();
            for (net.minecraft.world.entity.Entity e : minecraft.level.entitiesForRendering()) {
                if (e instanceof RealmWarriorEntity man && man.badge() != null) {
                    mid[0] += (e.getX() - OX - mid[0]) * 0.06;
                    mid[1] += (e.getZ() - OZ - mid[1]) * 0.06;
                }
            }
            // über die Köpfe des Rings hinweg
            double r = 7.6 - 2.0 * t;
            return new Vec3[] {new Vec3(mid[0] + Math.cos(a) * r, 4.9 - 0.7 * t, mid[1] + Math.sin(a) * r), new Vec3(mid[0], 0.9, mid[1])};
        });
    }

    /** Das Fenster des Besiegten und die Liste am Feldherrentisch. */
    static void screens(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        One won = CAST.get(3);
        One other = CAST.get(5);
        int[] ids = new int[2];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            ids[0] = captain(level, stage, won, -1.2, 0.0, 0.0f, true).getId();
            ids[1] = captain(level, stage, other, 1.2, 0.0, 0.0f, true).getId();
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 2.1, 5.0, 0.0, 1.35, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(400));
        shot(steps, () -> new CaptainOfferScreen(new OpenCaptainPayload(ids[0], won.realm.id(), won.badge(), Flaw.NOISE.id(), 9 * (18 + 12 * won.level), 3, 4, 1)), "fenster_besiegt");
        shot(steps, () -> new CaptainOfferScreen(new OpenCaptainPayload(ids[1], other.realm.id(), other.badge(), "", 9 * (18 + 12 * other.level), 3, 1, 0)), "fenster_besiegt_2");
        List<CaptainListPayload.Entry> list = new ArrayList<>();
        int[][] facts = {{0, 0, 2, 0, 0, 0}, {1, 0, 1, 0, 0, 1}, {2, 2, 3, 2, 1, 3}, {3, 0, 4, 1, 0, 0}, {0, 0, 5, 0, 2, 4}, {5, 0, 2, 1, 0, 1}};
        for (int i = 0; i < CAST.size(); i++) {
            One one = CAST.get(i);
            int[] f = facts[i];
            list.add(new CaptainListPayload.Entry(one.realm.id(), one.badge(), i % 2 == 0 ? Flaw.values()[i].id() : "", f[0], f[1], f[2], f[3], f[4], f[5]));
        }
        shot(steps, () -> new CaptainsScreen(new CaptainListPayload(list), null), "fenster_liste");
    }

    private static void shot(Deque<Step> steps, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> screen, String name) {
        steps.add(Step.screen(minecraft -> screen.get()));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(14));
        steps.add(Step.screenshot(name));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.waitTicks(3));
    }
}
