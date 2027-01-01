package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.UUID;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Räuber und Piraten in 3D (seit 2.0): wie verschieden sie aussehen, die neun Hauptleute, ihre Hiebe, und wie sich einer ergibt und an der Kette geführt wird. */
final class RogueShowcase {
    private RogueShowcase() {}

    private static BanditEntity rogue(ServerLevel level, Stage stage, EntityType<? extends BanditEntity> type, int number, double x, double z, float yaw, boolean still) {
        BanditEntity rogue = type.create(level, EntitySpawnReason.COMMAND);
        rogue.setUUID(new UUID(0x52415542L, number * 7919L + 13));
        rogue.finalizeSpawn(level, level.getCurrentDifficultyAt(rogue.blockPosition()), EntitySpawnReason.COMMAND, null);
        rogue.setVariant(rogue instanceof BanditCaptain ? number : number % BanditEntity.VARIANTS);
        if (!rogue.isArcher() && rogue.getClass() == BanditEntity.class) {
            rogue.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(number % 3 == 2 ? Items.STONE_SWORD : Items.IRON_AXE));
        }
        RulerShowcase.place(level, rogue, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        rogue.setCustomNameVisible(false);
        return rogue;
    }

    private static void row(Deque<Step> steps, Stage stage, String name, EntityType<? extends BanditEntity> type, int count, int first) {
        for (int side = 0; side < 2; side++) {
            float yaw = side == 0 ? 0.0f : 180.0f;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                for (int i = 0; i < count; i++) {
                    double x = (i - (count - 1) / 2.0) * 1.55;
                    rogue(level, stage, type, (type == Bounty.BANDIT_CAPTAIN.get() ? i : first + i * 4 + i % 3), x, 0.0, yaw - (float) x * 3.0f, true);
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 1.9, count * 0.62 + 1.5, 0.0, 1.0, 0.0));
            steps.add(Step.waitTicks(side == 0 ? 70 : 24));
            steps.add(Step.screenshot("raeuber_" + name + "_" + side));
        }
    }

    /** Wie verschieden sie sind: je eine Reihe Banditen, Schützen, Piraten, Kapitäne und die neun Hauptleute der Steckbriefe. */
    static void line(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        row(steps, stage, "banditen", ModEntities.BANDIT.get(), 8, 0);
        row(steps, stage, "banditen2", ModEntities.BANDIT.get(), 8, 40);
        row(steps, stage, "schuetzen", ModEntities.BANDIT_ARCHER.get(), 5, 0);
        row(steps, stage, "piraten", ModEntities.PIRATE.get(), 7, 0);
        row(steps, stage, "kapitaen", ModEntities.PIRATE_CAPTAIN.get(), 3, 0);
        row(steps, stage, "hauptleute", Bounty.BANDIT_CAPTAIN.get(), BanditCaptain.FACES, 0);
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    private static void eye(Stage stage, Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 to = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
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

    /** Die Mitte aller Räuber und Soldaten, die gerade noch stehen, ohne Sprünge. */
    private static Vec3 fray(Vec3[] middle, double t) {
        Vec3 sum = Vec3.ZERO;
        int count = 0;
        for (net.minecraft.world.entity.Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if ((entity instanceof BanditEntity || entity instanceof SoldierEntity) && ((net.minecraft.world.entity.LivingEntity) entity).deathTime == 0) {
                sum = sum.add(entity.getX() - OX, 0.0, entity.getZ() - OZ);
                count++;
            }
        }
        if (count > 0) {
            middle[0] = middle[0].lerp(sum.scale(1.0 / count), t == 0.0 ? 1.0 : 0.05);
        }
        return middle[0];
    }

    private static SoldierEntity soldier(ServerLevel level, Stage stage, SoldierType type, int number, double x, double z, float yaw) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        soldier.equip();
        soldier.setVariant(number % type.variants());
        soldier.setOwner(level.getServer().getPlayerList().getPlayers().getFirst());
        RulerShowcase.place(level, soldier, new Vec3(OX + x, stage.y, OZ + z), yaw, false);
        soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
        soldier.setCustomNameVisible(false);
        return soldier;
    }

    /** Ein Überfall: eine Bande mit Hauptmann gegen ein paar Soldaten; am Ende steht, wer übrig ist. */
    static void raid(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("difficulty normal"));
        BanditEntity[] gang = new BanditEntity[7];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            gang[0] = rogue(level, stage, Bounty.BANDIT_CAPTAIN.get(), 0, 0.0, -9.0, 0.0f, false);
            for (int i = 1; i < gang.length; i++) {
                boolean archer = i > 5;
                gang[i] = rogue(level, stage, archer ? ModEntities.BANDIT_ARCHER.get() : ModEntities.BANDIT.get(), i * 5, (i - 3.5) * 1.9, archer ? -12.0 : -8.0 - i % 2, 0.0f, false);
            }
        }));
        steps.add(RulerShowcase.at(stage, 3.0, 1.9, -3.0, 0.0, 1.1, -9.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            SoldierType[] guards = {SoldierType.SWORDSMAN, SoldierType.SPEARMAN, SoldierType.SWORDSMAN, SoldierType.MAN_AT_ARMS, SoldierType.SHIELDBEARER};
            SoldierEntity[] men = new SoldierEntity[guards.length];
            for (int i = 0; i < guards.length; i++) {
                men[i] = soldier(level, stage, guards[i], i, i * 1.8 - 2.7, 2.0, 180.0f);
            }
            for (int i = 0; i < gang.length; i++) {
                gang[i].setTarget(men[i % men.length]);
                men[i % men.length].setTarget(gang[i]);
            }
        }));
        // (die Kamera bleibt beim Getümmel: Sie folgt der Mitte aller, die noch stehen)
        Vec3[] middle = {new Vec3(0.0, 0.0, -5.0)};
        film(steps, stage, "film_raeuber_sturm", 240, t -> {
            Vec3 now = fray(middle, t);
            return new Vec3[] {now.add(mix(new Vec3(-5.6, 2.1, -4.2), new Vec3(4.4, 2.0, -4.0), t)), now.add(0.0, 0.95, 0.0)};
        });
        steps.add(Step.screenshot("raeuber_kampf"));
        // die Hiebe für sich
        String[] moves = {"hieb", "hackt", "stich", "kopfstoss", "wurf", "jubelt"};
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < 6; i++) {
                gang[i] = rogue(level, stage, i < 4 ? ModEntities.BANDIT.get() : ModEntities.PIRATE.get(), 3 + i * 7, i * 2.4 - 6.0, 0.0, -14.0f, true);
                gang[i].setAggressive(true);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.9, 5.6, 0.0, 1.0, 0.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.record("film_raeuber_hiebe", 110, f -> {
            if (f % 72 == 4) {
                Minecraft.getInstance().getSingleplayerServer().execute(() -> {
                    for (int i = 0; i < 6; i++) {
                        gang[i].act(moves[i]);
                    }
                });
            }
        }, f -> 2, t -> eye(stage, new Vec3(-0.6 + t * 0.011, 1.9, 5.6), new Vec3(0.0, 1.0, 0.0))));
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    /** Er ergibt sich, wird gefesselt und von einem Soldaten an der Kette fortgeführt; daneben einer, der schon kniet. */
    static void captured(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        BanditEntity[] men = new BanditEntity[2];
        SoldierEntity[] guard = {null};
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            men[0] = rogue(level, stage, ModEntities.BANDIT.get(), 5, 0.0, 0.0, 0.0f, false);
            men[1] = rogue(level, stage, ModEntities.BANDIT_ARCHER.get(), 2, 2.4, -0.8, 0.0f, false);
            guard[0] = soldier(level, stage, SoldierType.KNIGHT, 0, -2.2, 1.2, 120.0f);
            for (BanditEntity man : men) {
                man.goalSelector.removeAllGoals(goal -> true);
                man.targetSelector.removeAllGoals(goal -> true);
            }
            guard[0].goalSelector.removeAllGoals(goal -> true);
            guard[0].targetSelector.removeAllGoals(goal -> true);
        }));
        steps.add(RulerShowcase.at(stage, 0.6, 1.8, 5.0, 0.3, 1.0, 0.0));
        steps.add(Step.waitTicks(70));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.record("film_ergibt", 260, f -> Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            ServerLevel level = Minecraft.getInstance().getSingleplayerServer().overworld();
            if (f == 12) {
                men[0].surrender(level, null);
            } else if (f == 30) {
                men[1].surrender(level, null);
            } else if (f == 120) {
                men[0].bind(level, level.getServer().getPlayerList().getPlayers().getFirst());
                men[0].setLeashedTo(guard[0], true);
            } else if (f > 156 && f % 10 == 0) {
                guard[0].getNavigation().moveTo(OX - 13.0, stage.y, OZ + 2.0, 0.75);
            }
        }), f -> 2, t -> eye(stage, mix(new Vec3(1.8, 1.7, 4.2), new Vec3(-4.6, 1.8, 6.2), t / 260.0), mix(new Vec3(0.4, 0.9, 0.0), new Vec3(-4.4, 0.9, 1.2), t / 260.0))));
        steps.add(Step.screenshot("raeuber_gefangen"));
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }
}
