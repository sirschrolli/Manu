package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.item;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.arms.SlowMotion;
import io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.Puppet;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Vorführung „Rüstung bricht sichtbar“ und der Zeitlupe (2.0): Truppen, die Schultern, Helm und Schild verlieren, und Spieler in rissiger Rüstung. */
final class ArmorShowcase {
    private ArmorShowcase() {}

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"_helmet", "_chestplate", "_leggings", "_boots"};

    /** Alle Wesen auf der Bühne auf diesen Anteil ihres Lebens. */
    private static void health(ServerLevel level, Stage stage, float share) {
        for (LivingEntity who : level.getEntitiesOfClass(LivingEntity.class, new AABB(new Vec3(OX, stage.y, OZ), new Vec3(OX, stage.y, OZ)).inflate(14.0, 6.0, 6.0), e -> e instanceof Mob)) {
            who.setHealth(who.getMaxHealth() * share);
        }
    }

    private static void line(ServerLevel level, Stage stage, boolean troops) {
        RulerShowcase.clear(level, stage);
        if (troops) {
            WarriorRole[] roles = {WarriorRole.FOOTMAN, WarriorRole.KNIGHT, WarriorRole.CAPTAIN, WarriorRole.GUARD, WarriorRole.HALBERDIER, WarriorRole.DRAGONHUNTER};
            Realm[] realms = {Realm.EISENMARK, Realm.DORNFELS, Realm.SILBERAU, Realm.RABENSTEIN};
            for (int i = 0; i < roles.length; i++) {
                RealmTroopShowcase.troop(level, stage, roles[i], realms[i % realms.length], i * 1.8 - 4.5, 0.0, 0.0f, true);
            }
            return;
        }
        // wer echte Rüstung trägt: Soldaten, Zombies, Skelette
        String[] suits = {"steel", "minecraft:iron", "minecraft:diamond", "minecraft:chainmail", "minecraft:golden", "nightsteel"};
        for (int i = 0; i < suits.length; i++) {
            Mob mob = i == 0 ? ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND)
                    : i % 2 == 1 ? ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND) : ModEntities.HUSK.get().create(level, EntitySpawnReason.COMMAND);
            for (int s = 0; s < SLOTS.length; s++) {
                mob.setItemSlot(SLOTS[s], item(suits[i] + PIECES[s]));
            }
            RulerShowcase.place(level, mob, new Vec3(OX + i * 1.8 - 4.5, stage.y, OZ), 0.0f, true);
        }
    }

    static void troops(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        ZombieShowcase.shade(steps);
        for (boolean troops : new boolean[] {true, false}) {
            String name = troops ? "bruch_truppen" : "bruch_andere";
            steps.add(Step.server(level -> line(level, stage, troops)));
            steps.add(RulerShowcase.at(stage, 0.0, 1.7, 6.6, 0.0, 1.05, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot(name + "_0"));
            float[] shares = {0.6f, 0.35f, 0.1f};
            for (int i = 0; i < shares.length; i++) {
                float share = shares[i];
                steps.add(Step.server(level -> health(level, stage, share)));
                steps.add(Step.waitTicks(9));
                steps.add(Step.screenshot(name + "_" + (i + 1) + "_flug"));
                steps.add(Step.waitTicks(50));
                steps.add(Step.screenshot(name + "_" + (i + 1)));
            }
        }
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    static void film(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> line(level, stage, true)));
        steps.add(RulerShowcase.at(stage, 1.4, 1.5, 5.2, 0.0, 1.0, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        int[] frame = {0};
        steps.add(Step.record("film_bruch", 110, minecraft -> {
            int f = frame[0]++;
            float share = f == 8 ? 0.6f : f == 38 ? 0.35f : f == 68 ? 0.1f : 0.0f;
            if (share > 0.0f) {
                minecraft.getSingleplayerServer().execute(() -> health(minecraft.getSingleplayerServer().overworld(), stage, share));
            }
        }));
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    /** Vier Rüstungen, jede heil und in den drei Stufen. */
    static void players(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Puppet> cast = new ArrayList<>();
        HeroMovesShowcase.enter(steps, stage);
        String[] suits = {"steel", "minecraft:diamond", "minecraft:iron", "fire_dragon_scale", "nightsteel", "minecraft:netherite", "minecraft:leather", "konterit"};
        for (int set = 0; set < 2; set++) {
            int from = set * 4;
            steps.add(Step.once(minecraft -> {
                for (int i = 0; i < 16; i++) {
                    Puppet p = HeroMovesShowcase.add(minecraft, cast, stage, (i * 5 + from) % 18, i % 8 * 1.35 - 4.7, i / 8 * -2.4, 12.0f);
                    float[] used = {0.0f, 0.55f, 0.80f, 0.93f};
                    for (int s = 0; s < SLOTS.length; s++) {
                        ItemStack piece = item(suits[from + i / 4] + PIECES[s]);
                        piece.setDamageValue((int) (piece.getMaxDamage() * used[i % 4]));
                        p.setItemSlot(SLOTS[s], piece);
                    }
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 2.5, 7.0, 0.0, 0.9, -0.8));
            HeroMovesShowcase.run(steps, 24, cast, f -> { });
            steps.add(Step.screenshot("risse_" + (set + 1)));
            steps.add(RulerShowcase.at(stage, -2.7, 1.6, 3.7, -2.7, 1.0, 0.0));
            HeroMovesShowcase.run(steps, 4, cast, f -> { });
            steps.add(Step.screenshot("risse_" + (set + 1) + "_nah"));
            steps.add(RulerShowcase.at(stage, 2.7, 1.6, 3.7, 2.7, 1.0, 0.0));
            HeroMovesShowcase.run(steps, 4, cast, f -> { });
            steps.add(Step.screenshot("risse_" + (set + 1) + "_nah2"));
            HeroMovesShowcase.leave(steps, cast);
        }
    }

    /** Die Balken und der nahe Blick der Zeitlupe – und ob die Uhr wirklich langsamer geht. */
    static void slow(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.once(minecraft -> HeroMoves.devClock = Float.NaN));
        steps.add(Step.server(level -> line(level, stage, true)));
        steps.add(RulerShowcase.at(stage, 1.4, 1.5, 5.2, 0.0, 1.0, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.hud(true));
        long[] from = new long[2];
        steps.add(Step.once(minecraft -> {
            from[0] = net.minecraft.util.Util.getMillis();
            from[1] = ticks(minecraft);
            SlowMotion.start(3000);
        }));
        steps.add((minecraft, t) -> net.minecraft.util.Util.getMillis() - from[0] > 1200L);
        steps.add(Step.screenshot("zeitlupe"));
        steps.add((minecraft, t) -> net.minecraft.util.Util.getMillis() - from[0] > 2900L);
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Zeitlupe: in {} ms vergingen {} Ticks",
                net.minecraft.util.Util.getMillis() - from[0], ticks(minecraft) - from[1])));
        steps.add((minecraft, t) -> net.minecraft.util.Util.getMillis() - from[0] > 6000L);
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Danach: in {} ms vergingen {} Ticks",
                net.minecraft.util.Util.getMillis() - from[0], ticks(minecraft) - from[1])));
    }

    private static long ticks(Minecraft minecraft) {
        return minecraft.player.tickCount;
    }
}
