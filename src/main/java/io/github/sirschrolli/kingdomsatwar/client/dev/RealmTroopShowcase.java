package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopStyle;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Truppen (seit 2.0): {@code truppen} zeigt alle zweiundzwanzig Rollen in den Farben der Reiche, {@code truppen_kampf} ihre
 * Angriffe im Augenblick des Treffers, {@code truppen_schlacht} eine Schlacht (und schreibt auf, wie schnell das Bild dabei läuft).
 */
final class RealmTroopShowcase {
    private static final List<WarriorRole> LINE = List.of(WarriorRole.FOOTMAN, WarriorRole.PIKEMAN, WarriorRole.HALBERDIER, WarriorRole.GREATSWORD, WarriorRole.BERSERKER, WarriorRole.KNIGHT,
            WarriorRole.CAPTAIN, WarriorRole.GUARD);
    private static final List<WarriorRole> FAR = List.of(WarriorRole.ARCHER, WarriorRole.LONGBOWMAN, WarriorRole.CROSSBOWMAN, WarriorRole.PAVISIER, WarriorRole.DRAGONHUNTER,
            WarriorRole.FIREPOT, WarriorRole.BATTLEMAGE);
    private static final List<WarriorRole> REST = List.of(WarriorRole.SCOUT, WarriorRole.ASSASSIN, WarriorRole.HEALER, WarriorRole.DRUMMER, WarriorRole.BANNERMAN);
    private static final List<WarriorRole> RIDERS = List.of(WarriorRole.LANCER, WarriorRole.HORSE_ARCHER);

    private RealmTroopShowcase() {}

    static RealmWarriorEntity troop(ServerLevel level, Stage stage, WarriorRole role, Realm realm, double x, double z, float yaw, boolean still) {
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.COMMAND);
        man.setRealm(realm);
        man.snapTo(OX + x, stage.y, OZ + z, yaw, 0.0f);
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.EVENT, null);
        man.setRealm(realm);
        RulerShowcase.place(level, man, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        if (man.getVehicle() instanceof Mob horse) {
            horse.snapTo(OX + x, stage.y, OZ + z, yaw, 0.0f);
            horse.setYBodyRot(yaw);
            horse.setYHeadRot(yaw);
            horse.setNoAi(still);
        }
        return man;
    }

    static void portraits(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        List<Realm> realms = List.of(Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS, Realm.SILBERAU, RulerShowcase.realms(RulerLook.KNIGHT, 6).get(2),
                RulerShowcase.realms(RulerLook.FOX, 6).get(4));
        // je Reihe andere Reiche: So sieht man jede Rolle und jedes Haus
        row(steps, stage, "reihe_eisenmark", LINE, List.of(realms.get(0)));
        row(steps, stage, "reihe_rabenstein", LINE, List.of(realms.get(1)));
        row(steps, stage, "schuetzen_dornfels", FAR, List.of(realms.get(2)));
        row(steps, stage, "schuetzen_silberau", FAR, List.of(realms.get(3)));
        row(steps, stage, "helfer_bunt", REST, realms);
        row(steps, stage, "reihe_klein", LINE, List.of(realms.get(4)));
        row(steps, stage, "garde", List.of(WarriorRole.GUARD, WarriorRole.GUARD, WarriorRole.GUARD, WarriorRole.GUARD, WarriorRole.GUARD, WarriorRole.GUARD), realms);
        row(steps, stage, "fussknechte", List.of(WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.FOOTMAN), List.of(realms.get(5)));
        // zu Pferd
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < 4; i++) {
                troop(level, stage, RIDERS.get(i % 2), realms.get(i), i * 3.4 - 5.1, 0.0, i < 2 ? -40.0f : 40.0f, true);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 2.6, 10.5, 0.0, 1.7, 0.0));
        steps.add(Step.waitTicks(70));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("reiter"));
        steps.add(RulerShowcase.at(stage, -5.6, 2.4, 5.4, -5.1, 1.9, 0.0));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("reiter_lanze"));
        steps.add(RulerShowcase.at(stage, -2.6, 2.4, 5.4, -1.7, 1.9, 0.0));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("reiter_bogen"));
    }

    private static void row(Deque<Step> steps, Stage stage, String name, List<WarriorRole> roles, List<Realm> realms) {
        if (!Step.wanted(name)) {
            return;
        }
        double gap = 1.75;
        double left = (roles.size() - 1) * -0.5 * gap;
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < roles.size(); i++) {
                double x = left + i * gap;
                troop(level, stage, roles.get(i), realms.get(i % realms.size()), x, 0.0, (float) (x * -3.0), true);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 2.1, 10.6, 0.0, 1.15, 0.0));
        steps.add(Step.waitTicks(70));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot(name));
        for (int i = 1; i < roles.size(); i += 3) {
            double x = left + i * gap;
            steps.add(RulerShowcase.at(stage, x + 0.6, 1.8, 4.6, x, 1.12, 0.0));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot(name + "_" + i));
        }
    }

    /** Bürger und Dorfbewohner mit 3D-Haut: jeder Beruf einmal, von vorn und von hinten. */
    static void folk(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (int set = 0; set < 3; set++) {
            int which = set;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                for (int i = 0; i < 9; i++) {
                    Mob one;
                    if (which == 0) {
                        var professions = io.github.sirschrolli.kingdomsatwar.economy.town.Profession.values();
                        var citizen = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.COMMAND);
                        citizen.setProfession(professions[i % professions.length]);
                        citizen.setVariant(i % 3);
                        one = citizen;
                    } else {
                        var professions = io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession.values();
                        var villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
                        villager.setProfession(professions[(i + (which - 1) * 9) % professions.length]);
                        villager.setVariant(i % 3);
                        one = villager;
                    }
                    RulerShowcase.place(level, one, new Vec3(OX + i * 1.35 - 5.4, stage.y, OZ), i % 4 == 3 ? 150.0f : 0.0f, true);
                }
            }));
            for (int i = 0; i < 3; i++) {
                double x = (i - 1) * 4.05;
                steps.add(RulerShowcase.at(stage, x + 0.4, 1.9, 3.9, x, 1.05, 0.0));
                steps.add(Step.waitTicks(i == 0 ? set == 0 ? 60 : 24 : 10));
                if (i == 0 && set == 0) {
                    steps.add(Step.waitForChunks(800));
                }
                steps.add(Step.screenshot("leute_" + set + (char) ('a' + i)));
            }
        }
    }

    /** Die Gesandten der vier großen Reiche nebeneinander: wie sie stehen, sich verneigen, mit den Händen reden, vorlesen und erschrecken. */
    static void envoys(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        List<Realm> realms = List.of(Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS, Realm.SILBERAU);
        int[] ids = new int[4];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < 4; i++) {
                var envoy = io.github.sirschrolli.kingdomsatwar.registry.Envoys.REALM_ENVOY.get().create(level, EntitySpawnReason.COMMAND);
                envoy.setRealm(realms.get(i));
                RulerShowcase.place(level, envoy, new Vec3(OX + i * 2.0 - 3.0, stage.y, OZ), 0.0f, true);
                envoy.setCustomNameVisible(false);
                ids[i] = envoy.getId();
            }
        }));
        int[][] scenes = {{0, 0}, {1, 20}, {2, 20}, {3, 17}, {4, 16}, {5, 45}, {6, 8}};
        steps.add(RulerShowcase.at(stage, 0.5, 2.0, 6.4, 0.0, 1.1, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        for (int[] scene : scenes) {
            steps.add(Step.server(level -> {
                for (int id : ids) {
                    if (level.getEntity(id) instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity envoy) {
                        envoy.gesture(scene[0]);
                    }
                }
            }));
            steps.add(Step.waitTicks(Math.max(2, scene[1])));
            steps.add(Step.screenshot("hof_" + scene[0]));
            steps.add(Step.waitTicks(20));
        }
        for (int i = 0; i < 4; i++) {
            double x = i * 2.0 - 3.0;
            steps.add(RulerShowcase.at(stage, x + 1.1, 2.0, 2.5, x, 1.25, 0.0));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("hof_nah_" + realms.get(i).id()));
        }
    }

    /** Die Streitwagen: alle vier Gespanne, von allen Seiten, steigend, in voller Fahrt und zerbrochen. */
    static void chariots(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        List<Realm> realms = List.of(Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS, Realm.SILBERAU);
        for (int i = 0; i < 4; i++) {
            int team = i;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                troop(level, stage, WarriorRole.CHARIOT, realms.get(team), 0.0, 0.0, 0.0f, true).setVariant(team);
            }));
            steps.add(RulerShowcase.at(stage, i % 2 == 0 ? 4.6 : -4.6, 2.4, 5.2, 0.0, 1.3, -0.2));
            steps.add(Step.waitTicks(i == 0 ? 60 : 20));
            if (i == 0) {
                steps.add(Step.waitForChunks(800));
            }
            steps.add(Step.screenshot("wagen_" + i));
        }
        double[][] views = {{6.6, 1.9, -0.6}, {3.4, 3.0, -5.4}, {0.6, 2.5, -4.6}, {2.6, 2.7, 1.2}, {-3.4, 2.9, -3.0}, {0.0, 1.6, 6.0}};
        for (int i = 0; i < views.length; i++) {
            steps.add(RulerShowcase.at(stage, views[i][0], views[i][1], views[i][2], 0.0, i == 3 || i == 4 || i == 2 ? 2.0 : 1.3, i == 5 ? 0.0 : -0.8));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("wagen_blick_" + (char) ('a' + i)));
        }
        // in Fahrt gegen einen, der sich nicht rührt
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            RealmWarriorEntity wagon = troop(level, stage, WarriorRole.CHARIOT, Realm.DORNFELS, -9.0, 0.0, -90.0f, false);
            wagon.setVariant(2);
            Mob foe = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.COMMAND);
            foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
            foe.setHealth(1000.0f);
            RulerShowcase.place(level, foe, new Vec3(OX + 4.0, stage.y, OZ), 90.0f, true);
            wagon.setTarget(foe);
        }));
        steps.add(RulerShowcase.at(stage, -4.0, 2.2, 7.5, -4.0, 1.3, 0.0));
        for (int i = 0; i < 12; i++) {
            steps.add(Step.waitTicks(i == 0 ? 9 : 6));
            steps.add(Step.screenshot("wagen_fahrt_" + (char) ('a' + i)));
        }
        // zerbrochen
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            troop(level, stage, WarriorRole.CHARIOT, Realm.SILBERAU, 0.0, 0.0, -60.0f, true).setVariant(1);
        }));
        steps.add(RulerShowcase.at(stage, 3.6, 2.4, 5.4, 0.0, 0.9, 0.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.entity.realm.WarChariotEntity.class,
                new net.minecraft.world.phys.AABB(new Vec3(OX, stage.y, OZ), new Vec3(OX, stage.y, OZ)).inflate(12.0)).forEach(wagon -> wagon.kill(level))));
        for (int i = 0; i < 3; i++) {
            steps.add(Step.waitTicks(i == 0 ? 6 : 10));
            steps.add(Step.screenshot("wagen_bruch_" + (char) ('a' + i)));
        }
    }

    /** Die Kriegshunde: vier Felle in den Farben der Reiche, einer auf der Wache, dann einer im Kampf gegen einen, der sich nicht rührt. */
    static void hounds(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        List<Realm> realms = List.of(Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS, Realm.SILBERAU);
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < 4; i++) {
                troop(level, stage, WarriorRole.HOUND, realms.get(i), i * 2.0 - 3.0, 0.0, 38.0f - i * 24.0f, true).setVariant(i);
            }
            troop(level, stage, WarriorRole.KNIGHT, Realm.EISENMARK, -5.0, 0.0, -20.0f, true);
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.9, 7.0, 0.0, 0.7, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("hunde"));
        for (int i = 0; i < 4; i++) {
            double x = i * 2.0 - 3.0;
            steps.add(RulerShowcase.at(stage, x + (i < 2 ? 1.4 : -1.4), 1.3, 2.3, x, 0.75, 0.0));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot("hund_" + i));
        }
        // im Kampf
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            RealmWarriorEntity hound = troop(level, stage, WarriorRole.HOUND, Realm.RABENSTEIN, -4.5, 0.0, -90.0f, false);
            hound.setVariant(1);
            Mob foe = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.COMMAND);
            foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
            foe.setHealth(1000.0f);
            RulerShowcase.place(level, foe, new Vec3(OX + 1.0, stage.y, OZ), 90.0f, true);
            hound.setTarget(foe);
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.8, 6.0, 0.0, 0.8, 0.0));
        for (int i = 0; i < 12; i++) {
            steps.add(Step.waitTicks(i == 0 ? 14 : 7));
            steps.add(Step.screenshot("hund_kampf_" + (char) ('a' + i)));
        }
        // auf der Wache
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < 2; i++) {
                RealmWarriorEntity hound = troop(level, stage, WarriorRole.HOUND, realms.get(i * 3), i * 2.4 - 1.2, 0.0, 30.0f - i * 60.0f, false);
                hound.setVariant(i * 2);
                hound.setPost(hound.blockPosition(), null);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.5, 3.6, 0.0, 0.5, 0.0));
        steps.add(Step.waitTicks(420));
        steps.add(Step.screenshot("hund_wache"));
    }

    // =====================================================================================
    // Angriffe
    // =====================================================================================

    /** Angriff, Tick des Bilds (0: der erste Treffer), Winkel der Kamera zur Linie Krieger–Gegner (Grad), Abstand, Höhe, Abstand des Gegners. */
    private record Shot(WarriorRole role, String clip, int tick, double angle, double distance, double height, double foe) {}

    private static final Shot[] SHOTS = {
            new Shot(WarriorRole.FOOTMAN, "oberhau", 0, 60, 4.8, 1.8, 1.9),
            new Shot(WarriorRole.FOOTMAN, "schildstoss", 0, 60, 4.8, 1.8, 1.6),
            new Shot(WarriorRole.KNIGHT, "stich", 0, 60, 4.8, 1.8, 2.1),
            new Shot(WarriorRole.KNIGHT, "wall", 14, 40, 4.6, 1.8, 6.0),
            new Shot(WarriorRole.CAPTAIN, "zornhau", 0, 60, 5.2, 1.9, 2.2),
            new Shot(WarriorRole.CAPTAIN, "scheitelhau", 16, 65, 6.4, 2.1, 4.0),
            new Shot(WarriorRole.CAPTAIN, "befehl", 17, 40, 4.6, 1.8, 7.0),
            new Shot(WarriorRole.CAPTAIN, "blaest", 18, 35, 4.2, 1.8, 10.0),
            new Shot(WarriorRole.PIKEMAN, "stoss", 0, 65, 6.2, 1.9, 3.5),
            new Shot(WarriorRole.PIKEMAN, "stemmt", 20, 60, 6.2, 1.9, 7.0),
            new Shot(WarriorRole.GREATSWORD, "rundhieb", 0, 60, 5.6, 1.9, 2.6),
            new Shot(WarriorRole.GREATSWORD, "zornhau", 0, 60, 5.6, 1.9, 2.6),
            new Shot(WarriorRole.HALBERDIER, "haken", 12, 62, 5.4, 1.9, 2.5),
            new Shot(WarriorRole.GUARD, "spalter", 15, 60, 5.6, 2.0, 2.4),
            new Shot(WarriorRole.BERSERKER, "wechsel", 0, 58, 4.6, 1.8, 1.6),
            new Shot(WarriorRole.BERSERKER, "sprung", 12, 68, 6.4, 2.1, 5.0),
            new Shot(WarriorRole.BERSERKER, "gebruell", 14, 38, 4.4, 1.8, 6.0),
            new Shot(WarriorRole.ASSASSIN, "genickstich", 0, 60, 4.4, 1.7, 1.5),
            new Shot(WarriorRole.ASSASSIN, "messerwurf", 8, 55, 5.0, 1.8, 6.0),
            new Shot(WarriorRole.SCOUT, "blaest", 18, 35, 4.2, 1.8, 10.0),
            new Shot(WarriorRole.ARCHER, "spannt", 21, 62, 5.0, 1.8, 9.0),
            new Shot(WarriorRole.LONGBOWMAN, "spannt_hoch", 21, 62, 5.4, 1.9, 9.0),
            new Shot(WarriorRole.CROSSBOWMAN, "schiesst", 2, 58, 4.8, 1.8, 9.0),
            new Shot(WarriorRole.CROSSBOWMAN, "laedt", 16, 48, 4.6, 1.8, 9.0),
            new Shot(WarriorRole.PAVISIER, "stellt", 16, 62, 5.0, 1.8, 9.0),
            new Shot(WarriorRole.PAVISIER, "duckt", 12, 62, 5.0, 1.8, 9.0),
            new Shot(WarriorRole.FIREPOT, "wirft", 20, 60, 5.4, 2.0, 8.0),
            new Shot(WarriorRole.BATTLEMAGE, "feuerball", 16, 60, 5.6, 2.0, 8.0),
            new Shot(WarriorRole.BATTLEMAGE, "flammenwand", 40, 62, 8.6, 2.8, 8.0),
            new Shot(WarriorRole.BATTLEMAGE, "blitz", 42, 62, 9.0, 3.0, 8.0),
            new Shot(WarriorRole.HEALER, "verbindet", 24, 50, 4.4, 1.7, 6.0),
            new Shot(WarriorRole.DRUMMER, "trommelt", 10, 42, 4.4, 1.7, 9.0),
            new Shot(WarriorRole.BANNERMAN, "schwenkt", 14, 50, 6.0, 2.3, 9.0),
            new Shot(WarriorRole.LANCER, "lanzenstoss", 0, 62, 7.0, 2.4, 3.8),
            new Shot(WarriorRole.HORSE_ARCHER, "spannt", 21, 58, 6.4, 2.4, 9.0),
    };

    static void attacks(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(RulerShowcase.at(stage, 5.0, 2.2, 6.0, 0.0, 1.3, 0.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        Realm[] realms = {Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS, Realm.SILBERAU};
        int number = 0;
        for (Shot shot : SHOTS) {
            String name = shot.role.id() + "_" + shot.clip;
            Realm realm = realms[number++ % realms.length];
            if (!Step.wanted(name)) {
                continue;
            }
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                RealmWarriorEntity man = troop(level, stage, shot.role, realm, 0.0, 0.0, -90.0f, false);
                stage.lord = man.getId();
                Mob foe = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
                foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
                foe.setHealth(1000.0f);
                RulerShowcase.place(level, foe, new Vec3(OX + shot.foe, stage.y, OZ), 90.0f, true);
                stage.foe = foe.getId();
                man.setTarget(foe);
                if (shot.role == WarriorRole.PAVISIER && shot.clip.equals("duckt")) {
                    man.plantPavise(level, man.position().add(0.95, 0.0, 0.0));
                }
            }));
            steps.add(Step.command("tick freeze"));
            steps.add(Step.waitTicks(8));
            steps.add(Step.server(level -> {
                if (level.getEntity(stage.lord) instanceof RealmWarriorEntity man && man.fighter() != null) {
                    man.setTarget(level.getEntity(stage.foe) instanceof Mob foe ? foe : null);
                    man.fighter().start(level, shot.clip);
                }
            }));
            RulerTimes.Move move = TroopTimes.of(TroopStyle.of(shot.role).kind()).get(shot.clip);
            int tick = shot.tick > 0 ? shot.tick : Math.round(move.at("hit")[0]);
            Map<Integer, String> shots = new TreeMap<>();
            shots.put(tick, name);
            double mid = Math.min(shot.foe * 0.42, 2.4);
            double a = Math.toRadians(shot.angle);
            steps.add(RulerShowcase.at(stage, mid + Math.cos(a) * shot.distance, shot.height, Math.sin(a) * shot.distance, mid * 0.8, 1.1, 0.0));
            steps.add(RulerShowcase.stepwise(tick + 1, shots, minecraft -> { }));
            steps.add(Step.command("tick unfreeze"));
            steps.add(Step.waitTicks(4));
        }
    }

    // =====================================================================================
    // Eine Schlacht
    // =====================================================================================

    /** Ein Heer aus {@code count} Kriegern gegen ebenso viele eines anderen Reichs; aufgeschrieben wird, wie schnell das Bild läuft. */
    static void battle(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        List<WarriorRole> army = List.of(WarriorRole.CAPTAIN, WarriorRole.BANNERMAN, WarriorRole.FOOTMAN, WarriorRole.PIKEMAN, WarriorRole.FOOTMAN, WarriorRole.HALBERDIER, WarriorRole.GREATSWORD,
                WarriorRole.BERSERKER, WarriorRole.KNIGHT, WarriorRole.FOOTMAN, WarriorRole.ARCHER, WarriorRole.CROSSBOWMAN, WarriorRole.LONGBOWMAN, WarriorRole.PAVISIER, WarriorRole.FIREPOT,
                WarriorRole.HEALER, WarriorRole.DRUMMER, WarriorRole.BATTLEMAGE, WarriorRole.LANCER, WarriorRole.HORSE_ARCHER);
        for (int size : new int[] {20, 40}) {
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                RealmWarriorEntity[] first = new RealmWarriorEntity[2];
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i < size; i++) {
                        WarriorRole role = army.get(i % army.size());
                        int rank = TroopStyle.of(role).way() == TroopStyle.Way.LINE ? 0 : 1;
                        double x = (i % 10 - 4.5) * 1.6;
                        double z = (side == 0 ? -1 : 1) * (4.5 + rank * 3.0 + i / 20 * 1.5);
                        RealmWarriorEntity man = troop(level, stage, role, side == 0 ? Realm.EISENMARK : Realm.RABENSTEIN, x, z, side == 0 ? 0.0f : 180.0f, false);
                        if (i == 0) {
                            first[side] = man;
                        }
                    }
                }
                AABBs.fight(level, stage, first);
            }));
            steps.add(RulerShowcase.at(stage, 13.0, 5.0, 9.0, 0.0, 1.0, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.screenshot("schlacht_" + size + "_a"));
            steps.add(RulerShowcase.at(stage, -11.0, 2.4, 6.0, 0.0, 1.2, 0.0));
            steps.add(Step.waitTicks(50));
            steps.add(Step.screenshot("schlacht_" + size + "_b"));
            steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Schlacht mit {} Kriegern: {} Bilder je Sekunde", size * 2, minecraft.getFps())));
            steps.add(RulerShowcase.at(stage, 6.0, 2.0, 3.0, 0.0, 1.2, 0.0));
            steps.add(Step.waitTicks(50));
            steps.add(Step.screenshot("schlacht_" + size + "_c"));
            steps.add(RulerShowcase.at(stage, 0.0, 9.0, 14.0, 0.0, 0.0, 0.0));
            steps.add(Step.waitTicks(80));
            steps.add(Step.screenshot("schlacht_" + size + "_d"));
        }
    }

    /** Womit das Bild und der Server in einer Schlacht ihre Zeit verbringen: ohne Heer, mit 40, 80 und 150 Kriegern. */
    static void pace(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        List<WarriorRole> army = List.of(WarriorRole.CAPTAIN, WarriorRole.BANNERMAN, WarriorRole.FOOTMAN, WarriorRole.PIKEMAN, WarriorRole.FOOTMAN, WarriorRole.HALBERDIER, WarriorRole.GREATSWORD,
                WarriorRole.BERSERKER, WarriorRole.KNIGHT, WarriorRole.FOOTMAN, WarriorRole.ARCHER, WarriorRole.CROSSBOWMAN, WarriorRole.LONGBOWMAN, WarriorRole.PAVISIER, WarriorRole.FIREPOT,
                WarriorRole.HEALER, WarriorRole.DRUMMER, WarriorRole.BATTLEMAGE, WarriorRole.LANCER, WarriorRole.HORSE_ARCHER);
        for (int size : new int[] {0, 20, 40, 75}) {
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                RealmWarriorEntity[] first = new RealmWarriorEntity[2];
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i < size; i++) {
                        WarriorRole role = army.get(i % army.size());
                        double x = (i % 15 - 7.0) * 1.5;
                        double z = (side == 0 ? -1 : 1) * (4.5 + i / 15 * 2.0);
                        RealmWarriorEntity man = troop(level, stage, role, side == 0 ? Realm.EISENMARK : Realm.RABENSTEIN, x, z, side == 0 ? 0.0f : 180.0f, false);
                        if (i == 0) {
                            first[side] = man;
                        }
                    }
                }
                AABBs.fight(level, stage, first);
            }));
            steps.add(RulerShowcase.at(stage, 15.0, 6.0, 12.0, 0.0, 1.0, 0.0));
            steps.add(Step.waitTicks(50));
            measure(steps, "Schlacht mit " + size * 2 + " Kriegern", 160);
            steps.add(Step.screenshot("tempo_" + size * 2));
        }
    }

    /** Misst über so viele Ticks: Bilder je Sekunde und die Zeit je Server-Tick, dazu woran beide hängen. */
    static void measure(Deque<Step> steps, String what, int span) {
        Sampler[] sampler = new Sampler[1];
        int[] frames = new int[2];
        steps.add(Step.once(minecraft -> {
            frames[0] = frames[1] = 0;
            sampler[0] = Sampler.start(what, Thread.currentThread(), minecraft.getSingleplayerServer().getRunningThread());
        }));
        steps.add((minecraft, ticks) -> {
            frames[0]++;
            frames[1] += minecraft.getFps();
            return ticks >= span;
        });
        steps.add(Step.once(minecraft -> {
            sampler[0].stop();
            KingdomsAtWar.LOGGER.info("[Showcase] {}: im Mittel {} Bilder je Sekunde, ein Server-Tick {} ms", what,
                    frames[1] / Math.max(1, frames[0]), String.format(java.util.Locale.ROOT, "%.1f", minecraft.getSingleplayerServer().getAverageTickTimeNanos() / 1_000_000.0));
        }));
        steps.add(Step.waitTicks(10));
    }

    /** Damit zwei Heere derselben Vorführung wirklich gegeneinander kämpfen: Jeder sucht sich den nächsten Gegner. */
    private static final class AABBs {
        static void fight(ServerLevel level, Stage stage, RealmWarriorEntity[] first) {
            var box = new net.minecraft.world.phys.AABB(OX - 40, stage.y - 5, OZ - 40, OX + 40, stage.y + 20, OZ + 40);
            List<RealmWarriorEntity> all = level.getEntitiesOfClass(RealmWarriorEntity.class, box);
            for (RealmWarriorEntity man : all) {
                all.stream().filter(other -> other.realm() != man.realm()).min(java.util.Comparator.comparingDouble(man::distanceToSqr)).ifPresent(man::setTarget);
            }
        }
    }
}
