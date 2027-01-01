package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Die eigenen Soldaten in 3D (seit 2.0): alle Arten, alle Ränge, geschenkte Waffen, Gruß und Jubel, und wie sie neben den Truppen der Reiche kämpfen. */
final class OwnTroopShowcase {
    private OwnTroopShowcase() {}

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static SoldierEntity soldier(ServerLevel level, Stage stage, SoldierType type, int rank, double x, double z, float yaw, boolean still) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        soldier.equip();
        soldier.setVariant(Math.floorMod((int) Math.round(x * 7 + z * 3) + rank, type.variants()));
        soldier.setRank(rank);
        soldier.snapTo(OX + x, stage.y, OZ + z, yaw, 0.0f);
        soldier.setOwner(player(level));
        soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
        RulerShowcase.place(level, soldier, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        soldier.setCustomNameVisible(false);
        return soldier;
    }

    static void line(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        SoldierType[] types = SoldierType.values();
        // alle Arten nebeneinander, von vorn und von hinten
        for (int side = 0; side < 2; side++) {
            float yaw = side == 0 ? 0.0f : 180.0f;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                for (int i = 0; i < types.length; i++) {
                    soldier(level, stage, types[i], 0, i * 1.6 - 8.0, 0.0, yaw + (float) (8.0 - i * 1.6) * 2.0f, true);
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 2.6, 13.0, 0.0, 1.0, 0.0));
            steps.add(Step.waitTicks(80));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("eigene_reihe_" + side));
            for (int i = 0; i < 4; i++) {
                double x = -6.4 + i * 4.2;
                steps.add(RulerShowcase.at(stage, x + 0.5, 1.9, 4.6, x, 1.1, 0.0));
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot("eigene_nah_" + side + "_" + i));
            }
        }
        // die Ränge
        SoldierType[] shown = {SoldierType.SWORDSMAN, SoldierType.KNIGHT, SoldierType.ARCHER};
        for (int t = 0; t < shown.length; t++) {
            SoldierType type = shown[t];
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                for (int rank = 0; rank <= SoldierEntity.MAX_RANK; rank++) {
                    soldier(level, stage, type, rank, rank * 1.7 - 3.4, 0.0, (float) (3.4 - rank * 1.7) * 4.0f, true);
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.4, 2.0, 6.0, 0.0, 1.1, 0.0));
            steps.add(Step.waitTicks(40));
            steps.add(Step.screenshot("eigene_raenge_" + type.id()));
        }
        // geschenkte Waffen
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            ItemStack[] gifts = {new ItemStack(Items.DIAMOND_SWORD), new ItemStack(ModItems.STEEL_SWORD.get()), new ItemStack(Items.NETHERITE_AXE), new ItemStack(Items.DIAMOND_SPEAR),
                    new ItemStack(Items.MACE), new ItemStack(Items.GOLDEN_SWORD)};
            for (int i = 0; i < gifts.length; i++) {
                soldier(level, stage, i == 3 ? SoldierType.SPEARMAN : SoldierType.SWORDSMAN, i % 3, i * 1.7 - 4.2, 0.0, (float) (4.2 - i * 1.7) * 3.0f, true).setItemSlot(EquipmentSlot.MAINHAND, gifts[i]);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.4, 2.0, 6.6, 0.0, 1.0, 0.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("eigene_geschenkt"));
        // zu Pferd
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < 2; i++) {
                SoldierEntity rider = soldier(level, stage, SoldierType.LANCER, i * 3, i * 3.6 - 1.8, 0.0, i == 0 ? -40.0f : 40.0f, false);
                rider.provideSteed();
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 2.6, 8.4, 0.0, 1.6, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("eigene_reiter"));
    }

    private static void eye(Stage stage, Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(OX + eye.x, stage.y + eye.y - player.getEyeHeight(), OZ + eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static void film(Deque<Step> steps, Stage stage, String name, int ticks, DoubleFunction<Vec3[]> path) {
        steps.add(Step.record(name, ticks, f -> { }, f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(stage, now[0], now[1]);
        }));
    }

    private static Vec3 mix(Vec3 a, Vec3 b, double t) {
        double s = t * t * (3.0 - 2.0 * t);
        return a.add(b.subtract(a).scale(s));
    }

    /** Die Mitte derer, die gerade fechten (von OX/OZ aus); die Kamera zieht ihr weich nach. */
    private static Vec3 fray(Vec3[] middle) {
        Vec3 sum = Vec3.ZERO;
        int count = 0;
        for (var entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof SoldierEntity man && man.isAlive() && man.getSoldierType() != SoldierType.ARCHER && man.getSoldierType() != SoldierType.CROSSBOWMAN) {
                sum = sum.add(man.getX() - OX, 0.0, man.getZ() - OZ);
                count++;
            }
        }
        Vec3 now = count == 0 ? middle[0] == null ? Vec3.ZERO : middle[0] : sum.scale(1.0 / count);
        middle[0] = middle[0] == null ? now : middle[0].add(now.subtract(middle[0]).scale(0.05));
        return middle[0];
    }

    /** Wie viel Rechenzeit die eigenen Soldaten kosten: erst stehen sie nur da, dann kämpfen sie gegen ebenso viele Krieger eines Reichs. */
    static void pace(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        List<SoldierType> army = List.of(SoldierType.SWORDSMAN, SoldierType.SPEARMAN, SoldierType.ARCHER, SoldierType.KNIGHT, SoldierType.MAN_AT_ARMS, SoldierType.CROSSBOWMAN,
                SoldierType.SHIELDBEARER, SoldierType.SWORDSMAN, SoldierType.ARCHER, SoldierType.CAPTAIN);
        List<WarriorRole> foes = List.of(WarriorRole.FOOTMAN, WarriorRole.HALBERDIER, WarriorRole.PIKEMAN, WarriorRole.KNIGHT, WarriorRole.ARCHER, WarriorRole.GREATSWORD);
        steps.add(Step.command("difficulty normal"));
        for (int size : new int[] {0, 30, 60}) {
            for (boolean war : size == 0 ? new boolean[] {false} : new boolean[] {false, true}) {
                steps.add(Step.server(level -> {
                    RulerShowcase.clear(level, stage);
                    if (war) {
                        RealmState.of(level).declareWar(Realm.RABENSTEIN, player(level).getUUID());
                    }
                    for (int i = 0; i < size; i++) {
                        double x = (i % 15 - 7.0) * 1.5;
                        double z = 4.5 + i / 15 * 2.0;
                        SoldierEntity man = soldier(level, stage, army.get(i % army.size()), i % 5, x, z, 180.0f, false);
                        if (war) {
                            RealmWarriorEntity foe = RealmTroopShowcase.troop(level, stage, foes.get(i % foes.size()), Realm.RABENSTEIN, x, -z, 0.0f, false);
                            foe.setTarget(man);
                            man.setTarget(foe);
                        }
                    }
                }));
                steps.add(RulerShowcase.at(stage, 15.0, 6.0, 12.0, 0.0, 1.0, 0.0));
                steps.add(Step.waitTicks(50));
                RealmTroopShowcase.measure(steps, size + " eigene Soldaten" + (war ? " gegen ebenso viele Krieger" : ""), 160);
                steps.add(Step.screenshot("eigene_tempo_" + size + (war ? "_kampf" : "")));
            }
        }
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            RealmState.of(level).reset(Realm.RABENSTEIN);
        }));
    }

    /** Ein Gefecht gegen Krieger eines Reichs, davor der Gruß, danach der Jubel. */
    static void fight(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        List<SoldierType> front = List.of(SoldierType.SWORDSMAN, SoldierType.KNIGHT, SoldierType.SPEARMAN, SoldierType.MAN_AT_ARMS, SoldierType.SHIELDBEARER, SoldierType.CAPTAIN);
        List<SoldierType> back = List.of(SoldierType.ARCHER, SoldierType.CROSSBOWMAN, SoldierType.ARCHER);
        SoldierEntity[] men = new SoldierEntity[front.size() + back.size()];
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("difficulty normal"));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < men.length; i++) {
                boolean first = i < front.size();
                men[i] = soldier(level, stage, first ? front.get(i) : back.get(i - front.size()), i % 5, first ? i * 1.5 - 3.75 : (i - front.size()) * 2.2 - 2.2, first ? 0.0 : 3.0, 180.0f, false);
            }
        }));
        steps.add(RulerShowcase.at(stage, 3.4, 1.9, -5.0, 0.0, 1.1, 0.0));
        steps.add(Step.waitTicks(70));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            for (SoldierEntity man : men) {
                man.salute();
            }
        }));
        film(steps, stage, "film_gruss", 50, t -> new Vec3[] {mix(new Vec3(4.4, 1.8, -4.8), new Vec3(1.2, 1.7, -4.6), t), new Vec3(0.0, 1.15, 0.0)});
        steps.add(Step.server(level -> {
            RealmState.of(level).declareWar(Realm.RABENSTEIN, player(level).getUUID());
            WarriorRole[] roles = {WarriorRole.FOOTMAN, WarriorRole.HALBERDIER, WarriorRole.FOOTMAN, WarriorRole.KNIGHT, WarriorRole.PIKEMAN, WarriorRole.GREATSWORD, WarriorRole.ARCHER, WarriorRole.FOOTMAN};
            for (int i = 0; i < roles.length; i++) {
                RealmWarriorEntity foe = RealmTroopShowcase.troop(level, stage, roles[i], Realm.RABENSTEIN, i * 1.5 - 5.2, -11.0, 0.0f, false);
                foe.setCustomNameVisible(false);
                foe.setTarget(men[i % men.length]);
                men[i % men.length].setTarget(foe);
            }
        }));
        steps.add(Step.waitTicks(20));
        Vec3[] middle = {null};
        film(steps, stage, "film_eigene_kampf", 230, t -> {
            Vec3 now = fray(middle);
            return new Vec3[] {now.add(mix(new Vec3(-6.5, 2.0, 2.5), new Vec3(-3.4, 1.9, -5.2), t)), now.add(0.0, 1.0, 0.0)};
        });
        steps.add(Step.screenshot("eigene_kampf"));
        steps.add(Step.server(level -> {
            int alive = 0;
            for (SoldierEntity man : men) {
                alive += man.isAlive() ? 1 : 0;
                if (man.isAlive()) {
                    man.setTarget(null);
                    man.cheer();
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Eigene Soldaten: {} von {} stehen noch", alive, men.length);
        }));
        film(steps, stage, "film_eigene_jubel", 50, t -> new Vec3[] {mix(new Vec3(-5.0, 2.0, -9.0), new Vec3(-3.0, 1.9, -8.0), t), new Vec3(0.0, 1.1, -3.0)});
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            RealmState.of(level).reset(Realm.RABENSTEIN);
        }));
    }
}
