package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroJewels;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import io.github.sirschrolli.kingdomsatwar.magic.Spell;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Kleinode (1.0 Beta 4): Jeder der zwanzig Äste trägt am Ende seines längsten Seitenstrangs genau ein Kleinod (ein Punkt,
 * hohe Stufe, ganz hinten im Baum, damit alte Spielstände passen), es öffnet sich nach denselben Regeln wie die anderen Knoten, und
 * ein Ast ist erst mit ihm vollendet. Dazu, was die Kleinode bewirken – im Kampf, in der Abwehr, beim Abbauen und Ernten, mit Tieren
 * und Zaubern. Was vom Zufall oder von der Nacht abhängt, gelingt für den Testhelden immer ({@link HeroJewels#ALWAYS}).
 */
final class JewelGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHAPE =
            ModGameTests.TEST_FUNCTIONS.register("jewel_shape", () -> JewelGameTests::shape);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOWS =
            ModGameTests.TEST_FUNCTIONS.register("jewel_blows", () -> JewelGameTests::blows);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BURSTS =
            ModGameTests.TEST_FUNCTIONS.register("jewel_bursts", () -> JewelGameTests::bursts);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GUARD =
            ModGameTests.TEST_FUNCTIONS.register("jewel_guard", () -> JewelGameTests::guard);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT =
            ModGameTests.TEST_FUNCTIONS.register("jewel_craft", () -> JewelGameTests::craft);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFE =
            ModGameTests.TEST_FUNCTIONS.register("jewel_life", () -> JewelGameTests::life);

    private JewelGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SHAPE, BLOWS, BURSTS, GUARD, CRAFT, LIFE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Testheld auf Stufe 800 (ohne Punkte im Baum) mitten in der Arena, dem alles Zufällige gelingt. */
    private static ServerPlayer hero(GameTestHelper helper, Vec3 at, float yaw) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);   // (auf „Friedlich“ schmerzt kein Monster)
        player.connection.markClientLoaded();   // sonst ist der Spieler unverwundbar
        Vec3 pos = helper.absoluteVec(at);
        player.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
        HeroJewels.ALWAYS.add(player.getUUID());
        return player;
    }

    private static HeroLevel.Hero base() {
        return new HeroLevel.Hero(HeroLevel.total(800), List.of(), 0);
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        HeroJewels.ALWAYS.remove(player.getUUID());
        HeroLevel.set(player, HeroLevel.Hero.NONE);
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** Prüft etwas später; schlägt es fehl, verlässt der Testheld trotzdem die Welt. */
    private static void later(GameTestHelper helper, ServerPlayer player, long ticks, Runnable check) {
        helper.runAfterDelay(ticks, () -> {
            try {
                check.run();
            } catch (RuntimeException e) {
                leave(helper, player);
                throw e;
            }
        });
    }

    /** Wartet Tick für Tick (höchstens so viele), bis etwas eintritt, und prüft dann weiter. */
    private static void when(GameTestHelper helper, ServerPlayer player, java.util.function.BooleanSupplier ready, int ticks, String why,
            Runnable then) {
        later(helper, player, 1, () -> {
            if (ready.getAsBoolean()) {
                then.run();
            } else {
                helper.assertTrue(ticks > 1, why);
                when(helper, player, ready, ticks - 1, why, then);
            }
        });
    }

    private static Mob still(GameTestHelper helper, net.minecraft.world.entity.EntityType<? extends Mob> type, int x, int z) {
        Mob mob = helper.spawn(type, new BlockPos(x, 1, z));
        mob.setNoAi(true);
        return mob;
    }

    private static float hit(GameTestHelper helper, ServerPlayer player, LivingEntity target, float amount) {
        float before = target.getHealth();
        target.damageCooldownTime = 0;
        target.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), amount);
        return before - target.getHealth();
    }

    /**
     * Der Bau: zwanzig Kleinode, eines je Ast, jedes mit einem Punkt ab Stufe 300 am Ende eines Seitenstrangs, alle zuletzt in der
     * Liste der Knoten. Die Regeln: erst mit genug Punkten im Vorgänger und auf seiner Stufe, nur ein Punkt – und ohne das Kleinod ist
     * kein Ast vollendet.
     */
    private static void shape(GameTestHelper helper) {
        List<HeroSkill> jewels = HeroSkill.jewels();
        HeroSkill[] all = HeroSkill.values();
        int branches = 0;
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            if (branch.trunk()) {
                continue;
            }
            branches++;
            int count = 0;
            for (HeroSkill skill : all) {
                count += skill.branch() == branch && skill.jewel() ? 1 : 0;
            }
            helper.assertTrue(count == 1 && branch.jewel() != null && branch.jewel().branch() == branch, "Kleinode im Ast " + branch + ": " + count);
        }
        helper.assertValueEqual(jewels.size(), 20, "Kleinode im Baum");
        helper.assertValueEqual(jewels.size(), branches, "ein Kleinod je Ast");
        // ganz hinten (alte Spielstände füllen fehlende Knoten am Ende mit null Punkten auf): die Kleinode, danach nur noch die Legende
        // (seit 1.0 Beta 7, der jüngste Knoten)
        helper.assertTrue(all[all.length - 1] == HeroSkill.LEGEND, "Hinter der Legende steht noch ein Knoten: " + all[all.length - 1]);
        for (int i = 0; i < jewels.size(); i++) {
            HeroSkill at = all[all.length - 1 - jewels.size() + i];
            helper.assertTrue(at.jewel(), "Vor einem Kleinod steht ein neuer Knoten: " + at);
        }
        for (HeroSkill jewel : jewels) {
            HeroSkill parent = jewel.parent();
            helper.assertTrue(jewel.max() == 1 && !jewel.crown(), jewel + " fasst mehr als einen Punkt");
            helper.assertTrue(jewel.level() >= 300, jewel + " öffnet sich zu früh: Stufe " + jewel.level());
            helper.assertTrue(jewel.children().isEmpty(), jewel + " hat Nachfolger");
            helper.assertTrue(jewel.side() != 0 && parent != null && parent.branch() == jewel.branch() && !parent.crown() && !parent.jewel(),
                    jewel + " steht nicht am Ende eines Seitenstrangs");
            helper.assertTrue(jewel.depth() <= jewel.branch().reach(), jewel + " steht weiter draußen als die Krone");
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroSkill jewel = HeroSkill.SPELL_MIRROR;
            HeroSkill.Branch branch = jewel.branch();
            // der Weg zum Kleinod: jeder Vorgänger mit so vielen Punkten, wie sein Nachfolger verlangt – eine Stufe zu tief
            HeroLevel.Hero path = new HeroLevel.Hero(HeroLevel.total(jewel.level() - 1), List.of(), 0).withTrunk(branch.arm());
            for (HeroSkill at = jewel; at.parent() != null && at.parent().branch() == branch; at = at.parent()) {
                path = path.with(at.parent(), Math.max(path.rank(at.parent()), at.need()));
            }
            helper.assertTrue(path.reached(jewel), "Der Weg zum Kleinod ist nicht frei");
            helper.assertValueEqual(HeroLevel.blocked(path, jewel), "level", "Warum das Kleinod unter seiner Stufe keinen Punkt nimmt");
            HeroLevel.Hero few = path.with(jewel.parent(), jewel.need() - 1);
            helper.assertValueEqual(HeroLevel.blocked(few, jewel), "locked", "Warum das Kleinod mit zu wenig Punkten davor keinen Punkt nimmt");
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(jewel.level()), path.skills(), 0));
            helper.assertTrue(HeroLevel.spend(player, jewel), "Das Kleinod lässt sich auf seiner Stufe nicht erringen");
            HeroLevel.Hero now = HeroLevel.of(player);
            helper.assertTrue(now.rank(jewel) == 1, "Das Kleinod hat keinen Punkt");
            helper.assertValueEqual(HeroLevel.blocked(now, jewel), "full", "Ein Kleinod fasst nur einen Punkt");
            // vollendet: alles im Ast voll – erst mit dem Kleinod
            HeroLevel.Hero full = new HeroLevel.Hero(HeroLevel.total(HeroLevel.MAX_LEVEL), List.of(), 0).withTrunk(branch.arm());
            for (HeroSkill skill : all) {
                if (skill.branch() == branch && skill != jewel) {
                    full = full.with(skill, skill.max());
                }
            }
            helper.assertTrue(!HeroLevel.full(full, branch), "Ohne sein Kleinod ist der Ast schon vollendet");
            helper.assertTrue(HeroLevel.full(full.with(jewel, 1), branch), "Mit seinem Kleinod ist der Ast nicht vollendet");
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Die Hiebe des Helden: Hinrichtung (ein Zombie, den der Hieb unter 15 % brächte, fällt – einer mit vollem Leben nicht),
     * Glückstreffer (dreifach), Ambossschlag (anderthalbfach und betäubt), Schattentanz (der Held weicht aus, sein nächster Hieb
     * trifft anderthalbfach), Unerschütterlich (ein riesiger Treffer prallt zur Hälfte ab, kein Rückstoß, danach eine Weile nicht
     * mehr) und Jagdfieber (zwei Beuten: zwei Stufen, schneller, 20 % härter).
     */
    private static void blows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, new Vec3(1.5, 1, 1.5), 0.0f);
        try {
            HeroLevel.Hero base = base();
            // Hinrichtung
            HeroLevel.set(player, base.with(HeroSkill.EXECUTION, 1));
            Mob weak = still(helper, ModEntities.ZOMBIE.get(), 2, 4);
            weak.setHealth(4.0f);
            hit(helper, player, weak, 2.0f);
            helper.assertTrue(!weak.isAlive(), "Hinrichtung: der angeschlagene Zombie lebt noch mit " + weak.getHealth());
            Mob strong = still(helper, ModEntities.ZOMBIE.get(), 3, 6);
            hit(helper, player, strong, 2.0f);
            helper.assertTrue(strong.isAlive() && strong.getHealth() > 17.0f, "Hinrichtung fällt einen Zombie mit vollem Leben");
            // Glückstreffer
            HeroLevel.set(player, base.with(HeroSkill.LUCKY_STRIKE, 1));
            float lucky = hit(helper, player, still(helper, ModEntities.FARM_PIG.get(), 5, 4), 2.0f);
            helper.assertTrue(Math.abs(lucky - 2.0f * HeroJewels.LUCKY_FACTOR) < 0.01f, "Glückstreffer: " + lucky);
            // Ambossschlag
            HeroLevel.set(player, base.with(HeroSkill.ANVIL_BLOW, 1));
            Mob dazed = still(helper, ModEntities.FARM_PIG.get(), 7, 4);
            float anvil = hit(helper, player, dazed, 2.0f);
            helper.assertTrue(Math.abs(anvil - 2.0f * HeroJewels.ANVIL_FACTOR) < 0.01f, "Ambossschlag: " + anvil);
            helper.assertTrue(dazed.hasEffect(MobEffects.SLOWNESS) && dazed.hasEffect(MobEffects.WEAKNESS), "Ambossschlag betäubt nicht");
            // Schattentanz: ausweichen, dann der Gegenschlag
            HeroLevel.set(player, base.with(HeroSkill.SHADOW_DANCE, 1));
            player.setHealth(player.getMaxHealth());
            Mob attacker = still(helper, ModEntities.ZOMBIE.get(), 1, 4);
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().mobAttack(attacker), 4.0f);
            helper.assertTrue(player.getHealth() >= player.getMaxHealth() - 0.01f, "Schattentanz: der Held weicht nicht aus (" + player.getHealth() + ")");
            float counter = hit(helper, player, still(helper, ModEntities.FARM_PIG.get(), 5, 6), 2.0f);
            helper.assertTrue(Math.abs(counter - 2.0f * (1.0f + HeroJewels.COUNTER_BONUS)) < 0.01f, "Gegenschlag nach dem Schattentanz: " + counter);
            float plain = hit(helper, player, still(helper, ModEntities.FARM_PIG.get(), 7, 6), 2.0f);
            helper.assertTrue(Math.abs(plain - 2.0f) < 0.01f, "Der Gegenschlag wirkt zweimal: " + plain);
            // Unerschütterlich
            HeroLevel.set(player, base.with(HeroSkill.UNSHAKEN, 1));
            float max = player.getMaxHealth();
            player.setHealth(max);
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().generic(), max * 0.5f);
            helper.assertTrue(Math.abs(player.getHealth() - max * (1.0f - 0.5f * (1.0f - HeroJewels.UNSHAKEN_BLOCK))) < 0.01f,
                    "Unerschütterlich: " + player.getHealth() + " von " + max);
            player.setDeltaMovement(Vec3.ZERO);
            player.knockback(1.0, 1.0, 0.0, level.damageSources().generic(), max * 0.5f);
            helper.assertTrue(player.getDeltaMovement().lengthSqr() < 1.0e-6, "Unerschütterlich: der Held wird zurückgeworfen");
            float before = player.getHealth();
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().generic(), max * 0.5f);
            helper.assertTrue(Math.abs(before - player.getHealth() - max * 0.5f) < 0.01f, "Unerschütterlich ruht nicht: " + (before - player.getHealth()));
            player.setHealth(max);
            // Jagdfieber: zwei Beuten
            HeroLevel.set(player, base.with(HeroSkill.HUNTING_FEVER, 1));
            hit(helper, player, still(helper, ModEntities.ZOMBIE.get(), 3, 8), 100.0f);
            hit(helper, player, still(helper, ModEntities.ZOMBIE.get(), 5, 8), 100.0f);
            MobEffectInstance speed = player.getEffect(MobEffects.SPEED);
            helper.assertTrue(HeroJewels.feverStacks(player) == 2 && speed != null && speed.getAmplifier() == 1, "Jagdfieber: "
                    + HeroJewels.feverStacks(player) + " Stufen, " + speed);
            float fever = hit(helper, player, still(helper, ModEntities.FARM_PIG.get(), 7, 8), 2.0f);
            helper.assertTrue(Math.abs(fever - 2.0f * (1.0f + 2 * HeroJewels.FEVER_BONUS)) < 0.01f, "Jagdfieber: " + fever);
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Was nach einem Hieb losbricht: Sturmstoß (aus dem Sprint – das Ziel und der Zombie daneben werden langsam, der Zombie nimmt
     * Schaden) und Runenmal (der fünfte Hieb brennt eine Rune ein; einen Augenblick später zerbirst sie, trifft den Zombie daneben
     * und gibt Mana zurück).
     */
    private static void bursts(GameTestHelper helper) {
        ServerPlayer player = hero(helper, new Vec3(1.5, 1, 4.5), -90.0f);
        Mob[] runeVictim = new Mob[1];
        try {
            HeroLevel.Hero base = base();
            HeroLevel.set(player, base.with(HeroSkill.STORM_BURST, 1));
            Mob pig = still(helper, ModEntities.FARM_PIG.get(), 3, 4);
            Mob near = still(helper, ModEntities.ZOMBIE.get(), 4, 5);
            player.setSprinting(true);
            boolean sprinting = player.isSprinting();
            float dealt = hit(helper, player, pig, 1.0f);
            player.setSprinting(false);
            helper.assertTrue(pig.hasEffect(MobEffects.SLOWNESS) && near.hasEffect(MobEffects.SLOWNESS), "Sturmstoß verlangsamt nicht (Sprint "
                    + sprinting + ", Schaden " + dealt + ")");
            helper.assertTrue(near.getHealth() <= near.getMaxHealth() - HeroJewels.STORM_DAMAGE + 0.01f, "Sturmstoß trifft den Zombie daneben nicht: "
                    + near.getHealth());
            // ohne Sprint kein Sturmstoß
            Mob calm = still(helper, ModEntities.FARM_PIG.get(), 3, 2);
            hit(helper, player, calm, 1.0f);
            helper.assertTrue(!calm.hasEffect(MobEffects.SLOWNESS), "Sturmstoß ohne Sprint");
            // Runenmal
            HeroLevel.set(player, base.with(HeroSkill.RUNE_MARK, 1));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.AETHERIT_STAFF.get()));
            helper.assertTrue(Mana.maxFor(player) >= HeroJewels.RUNE_MANA, "Der Held fasst kein Mana: " + Mana.maxFor(player));
            Mana.set(player, 0.0f);
            Mob target = still(helper, ModEntities.FARM_PIG.get(), 6, 2);
            runeVictim[0] = still(helper, ModEntities.ZOMBIE.get(), 7, 3);
            for (int i = 0; i < HeroJewels.RUNE_EVERY; i++) {
                hit(helper, player, target, 1.0f);
            }
        } catch (RuntimeException e) {
            leave(helper, player);
            throw e;
        }
        later(helper, player, HeroJewels.RUNE_DELAY + 4, () -> {
            Mob victim = runeVictim[0];
            helper.assertTrue(victim.getHealth() <= victim.getMaxHealth() - HeroJewels.RUNE_DAMAGE + 0.01f, "Runenmal: die Rune trifft den Zombie nicht: "
                    + victim.getHealth());
            helper.assertTrue(Mana.get(player) >= HeroJewels.RUNE_MANA - 0.01f, "Runenmal gibt kein Mana zurück: " + Mana.get(player));
            leave(helper, player);
            helper.succeed();
        });
    }

    /**
     * Die Abwehr: Ein Zombie im Wasser schlägt einen Helden mit Sternenkranz, Pfefferwolke, Wurzelgriff und Sog der Tiefe – er niest
     * (und der Zombie daneben auch), Wurzeln halten ihn, ein Strudel zieht ihn hinab, und einen Augenblick später fährt ein Stern auf ihn
     * nieder. Dazu Spiegelbann (ein Pfeil prallt ab und fliegt zum Skelett zurück) und Unzertrennlich (der eigene Wolf übersteht einen
     * tödlichen Schlag – gleich darauf aber nicht noch einen).
     */
    private static void guard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, new Vec3(4.5, 1, 4.5), 0.0f);
        Mob[] attacker = new Mob[2];
        try {
            HeroLevel.Hero base = base();
            // Spiegelbann
            HeroLevel.set(player, base.with(HeroSkill.SPELL_MIRROR, 1));
            Mob skeleton = still(helper, ModEntities.SKELETON.get(), 1, 1);
            Arrow arrow = new Arrow(EntityTypes.ARROW, level);
            arrow.setOwner(skeleton);
            Vec3 from = player.position().add(0.0, 1.2, -0.8);
            arrow.setPos(from.x, from.y, from.z);
            arrow.setDeltaMovement(player.position().subtract(skeleton.position()).normalize().scale(1.5));
            level.addFreshEntity(arrow);
            ProjectileImpactEvent impact = NeoForge.EVENT_BUS.post(new ProjectileImpactEvent(arrow, new EntityHitResult(player)));
            Vec3 back = skeleton.getEyePosition().subtract(arrow.position());
            helper.assertTrue(impact.isCanceled() && arrow.getOwner() == player && arrow.getDeltaMovement().dot(back) > 0.0,
                    "Spiegelbann: der Pfeil prallt nicht zum Skelett zurück");
            arrow.discard();
            // Unzertrennlich
            HeroLevel.set(player, base.with(HeroSkill.INSEPARABLE, 1));
            TamableAnimal wolf = helper.spawn(ModEntities.WOLF.get(), new BlockPos(1, 1, 7));
            wolf.tame(player);
            wolf.hurtServer(level, level.damageSources().generic(), 1000.0f);
            helper.assertTrue(wolf.isAlive() && Math.abs(wolf.getHealth() - HeroJewels.BOND_HEALTH) < 0.01f && wolf.hasEffect(MobEffects.RESISTANCE),
                    "Unzertrennlich: der Wolf fällt (" + wolf.getHealth() + ")");
            wolf.damageCooldownTime = 0;
            wolf.hurtServer(level, level.damageSources().generic(), 1000.0f);
            helper.assertTrue(!wolf.isAlive(), "Unzertrennlich ruht nicht");
            // die Abwehr: ein Becken aus einem Block Wasser, darin der Angreifer
            HeroLevel.set(player, base.with(HeroSkill.STAR_WREATH, 1).with(HeroSkill.PEPPER_CLOUD, 1).with(HeroSkill.ROOT_GRASP, 1)
                    .with(HeroSkill.UNDERTOW, 1));
            helper.setBlock(4, 1, 7, Blocks.WATER);
            for (BlockPos glass : List.of(new BlockPos(3, 1, 7), new BlockPos(5, 1, 7), new BlockPos(4, 1, 6), new BlockPos(4, 1, 8))) {
                helper.setBlock(glass, Blocks.GLASS);
            }
            attacker[0] = still(helper, ModEntities.ZOMBIE.get(), 4, 7);
            attacker[1] = still(helper, ModEntities.ZOMBIE.get(), 6, 3);
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
            helper.assertValueEqual(HeroJewels.stars(player), HeroJewels.WREATH_STARS, "Sterne im Sternenkranz");
        } catch (RuntimeException e) {
            leave(helper, player);
            throw e;
        }
        float[] health = new float[1];
        // erst einen Augenblick später weiß der Zombie, dass er im Wasser steht
        when(helper, player, () -> attacker[0].isInWater(), 40, "Der Zombie steht nicht im Wasser", () -> {
            Mob zombie = attacker[0];
            player.getFoodData().setFoodLevel(20);
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().mobAttack(zombie), 1.0f);
            helper.assertTrue(zombie.hasEffect(MobEffects.BLINDNESS) && attacker[1].hasEffect(MobEffects.BLINDNESS), "Pfefferwolke: niemand niest");
            MobEffectInstance slow = zombie.getEffect(MobEffects.SLOWNESS);
            helper.assertTrue(slow != null && slow.getAmplifier() >= 6, "Wurzelgriff hält nicht: " + slow);
            helper.assertTrue(HeroJewels.pulling(zombie), "Sog der Tiefe zieht nicht");
            helper.assertValueEqual(HeroJewels.stars(player), HeroJewels.WREATH_STARS - 1, "Sterne nach dem Treffer");
            health[0] = zombie.getHealth();
            later(helper, player, 6, () -> {
                helper.assertTrue(zombie.getHealth() <= health[0] - HeroJewels.WREATH_DAMAGE + 0.01f && zombie.hasEffect(MobEffects.GLOWING),
                        "Sternenkranz: kein Stern fährt nieder (" + health[0] + " → " + zombie.getHealth() + ")");
                leave(helper, player);
                helper.succeed();
            });
        });
    }

    /**
     * Abbauen und Ernten: Felsbrecher (drei mal drei quer zum Blick – nicht Obsidian, nicht den Trichter; geduckt nur einen Block),
     * Neues Grün (wo der Stamm stand, keimt ein Eichensetzling), Goldene Ernte (die reife Karotte wird golden, dazu ein goldener Apfel)
     * und die Setzlinge zu den Stämmen.
     */
    private static void craft(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, new Vec3(4.5, 1, 1.5), 0.0f);
        try {
            HeroLevel.Hero base = base();
            // Felsbrecher: eine Wand aus Stein vor dem Helden (er schaut nach Süden)
            HeroLevel.set(player, base.with(HeroSkill.ROCK_BREAKER, 1));
            for (int x = 3; x <= 5; x++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(x, y, 4, Blocks.STONE);
                }
            }
            helper.setBlock(3, 3, 4, Blocks.HOPPER);
            helper.setBlock(5, 3, 4, Blocks.OBSIDIAN);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 2, 4)));
            for (int x = 3; x <= 5; x++) {
                for (int y = 1; y <= 3; y++) {
                    if (y < 3 || x == 4) {
                        helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(x, y, 4))).isAir(), "Felsbrecher: bei " + x + "/" + y
                                + " steht noch Stein");
                    }
                }
            }
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(3, 3, 4))).is(Blocks.HOPPER)
                    && level.getBlockState(helper.absolutePos(new BlockPos(5, 3, 4))).is(Blocks.OBSIDIAN), "Felsbrecher bricht Trichter oder Obsidian");
            // geduckt: nur der eine Block
            for (int x = 3; x <= 5; x++) {
                helper.setBlock(x, 2, 4, Blocks.STONE);
            }
            player.setPose(Pose.CROUCHING);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 2, 4)));
            player.setPose(Pose.STANDING);
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(3, 2, 4))).is(Blocks.STONE), "Felsbrecher bricht geduckt mit");
            // Neues Grün: eine Eiche auf Erde
            HeroLevel.set(player, base.with(HeroSkill.REGROWTH, 1));
            helper.setBlock(7, 1, 7, Blocks.DIRT);
            for (int y = 2; y <= 4; y++) {
                helper.setBlock(7, y, 7, Blocks.OAK_LOG);
            }
            for (BlockPos leaf : List.of(new BlockPos(6, 4, 7), new BlockPos(8, 4, 7), new BlockPos(7, 4, 6), new BlockPos(7, 4, 8),
                    new BlockPos(7, 5, 7))) {
                helper.setBlock(leaf, Blocks.OAK_LEAVES);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(7, 2, 7)));
            // mit dem Baumfäller fällt der ganze Baum – und doch keimt der Setzling (auf Gras: in 26.3 gehört es nicht mehr zu #dirt)
            HeroLevel.set(player, base.with(HeroSkill.REGROWTH, 1).with(HeroSkill.TIMBER, 1));
            helper.setBlock(7, 1, 1, Blocks.GRASS_BLOCK);
            for (int y = 2; y <= 4; y++) {
                helper.setBlock(7, y, 1, Blocks.BIRCH_LOG);
            }
            for (BlockPos leaf : List.of(new BlockPos(6, 4, 1), new BlockPos(8, 4, 1), new BlockPos(7, 4, 0), new BlockPos(7, 4, 2),
                    new BlockPos(7, 5, 1))) {
                helper.setBlock(leaf, Blocks.BIRCH_LEAVES);
            }
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(7, 2, 1)));
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(7, 4, 1))).isAir(), "Der Baumfäller fällt die Birke nicht");
            // Goldene Ernte: eine reife Karotte
            HeroLevel.set(player, base.with(HeroSkill.GOLDEN_HARVEST, 1));
            CropBlock carrots = (CropBlock) Blocks.CARROTS;
            helper.setBlock(1, 1, 7, Blocks.FARMLAND);
            helper.setBlock(1, 2, 7, carrots.getStateForAge(carrots.getMaxAge()));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 2, 7)));
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(1, 2, 7))).inflate(2.0));
            helper.assertTrue(drops.stream().anyMatch(e -> e.getItem().is(Items.GOLDEN_CARROT)), "Goldene Ernte: keine goldene Karotte");
            helper.assertTrue(drops.stream().anyMatch(e -> e.getItem().is(Items.GOLDEN_APPLE)), "Goldene Ernte: kein goldener Apfel");
            // natürlicher Boden für die Wurzelkraft – auch Gras und Moos
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.hero.HeroCrowns.natural(Blocks.GRASS_BLOCK.defaultBlockState())
                    && io.github.sirschrolli.kingdomsatwar.hero.HeroCrowns.natural(Blocks.MOSS_BLOCK.defaultBlockState())
                    && !io.github.sirschrolli.kingdomsatwar.hero.HeroCrowns.natural(Blocks.STONE.defaultBlockState()), "Wurzelkraft: natürlicher Boden");
            // die Setzlinge zu den Stämmen
            helper.assertTrue(HeroJewels.sapling(Blocks.OAK_LOG) == Blocks.OAK_SAPLING && HeroJewels.sapling(Blocks.CHERRY_LOG) == Blocks.CHERRY_SAPLING
                    && HeroJewels.sapling(Blocks.MANGROVE_LOG) == Blocks.MANGROVE_PROPAGULE && HeroJewels.sapling(Blocks.STRIPPED_OAK_LOG) == null
                    && HeroJewels.sapling(Blocks.CRIMSON_STEM) == null, "Setzlinge zu den Stämmen");
        } catch (RuntimeException e) {
            leave(helper, player);
            throw e;
        }
        later(helper, player, 6, () -> {
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(7, 2, 7))).is(Blocks.OAK_SAPLING), "Neues Grün: kein Setzling, sondern "
                    + level.getBlockState(helper.absolutePos(new BlockPos(7, 2, 7))));
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(7, 2, 1))).is(Blocks.BIRCH_SAPLING), "Neues Grün nach dem Baumfäller: "
                    + level.getBlockState(helper.absolutePos(new BlockPos(7, 2, 1))));
            leave(helper, player);
            helper.succeed();
        });
    }

    /**
     * Beute, Ritt und Zauber: Unheilswolke (wer verlangsamt und geschwächt fällt, hinterlässt eine Wolke, die den Zombie daneben
     * ansteckt), Sturmritt (im Galopp rennt das Pferd den Zombie vor sich um – denselben nicht gleich noch einmal, im Schritt keinen)
     * und Zauberecho (der Aetherblitz hallt einen Atemzug später nach).
     */
    private static void life(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, new Vec3(4.5, 1, 6.5), 0.0f);
        Mob[] neighbour = new Mob[1];
        int[] echoes = new int[1];
        try {
            HeroLevel.set(player, base().with(HeroSkill.BANE_CLOUD, 1).with(HeroSkill.TRAMPLE, 1).with(HeroSkill.SPELL_ECHO, 1));
            // Unheilswolke
            Mob sick = still(helper, ModEntities.ZOMBIE.get(), 2, 2);
            sick.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 1));
            sick.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
            neighbour[0] = still(helper, ModEntities.ZOMBIE.get(), 3, 3);
            hit(helper, player, sick, 100.0f);
            helper.assertTrue(!sick.isAlive(), "Der kranke Zombie fällt nicht");
            // Sturmritt
            LivingEntity horse = still(helper, ModEntities.FARM_HORSE.get(), 6, 2);
            Mob trampled = still(helper, ModEntities.ZOMBIE.get(), 6, 3);
            int hits = HeroJewels.trample(player, horse, new Vec3(0.0, 0.0, 0.5));
            helper.assertTrue(hits == 1 && trampled.getHealth() < trampled.getMaxHealth() - 1.0f && trampled.getLastHurtByMob() == player,
                    "Sturmritt: " + hits + " umgerannt, Zombie " + trampled.getHealth());
            helper.assertValueEqual(HeroJewels.trample(player, horse, new Vec3(0.0, 0.0, 0.5)), 0, "Sturmritt trifft denselben gleich noch einmal");
            Mob slow = still(helper, ModEntities.ZOMBIE.get(), 7, 3);
            helper.assertValueEqual(HeroJewels.trample(player, horse, new Vec3(0.1, 0.0, 0.0)), 0, "Sturmritt im Schritt");
            helper.assertTrue(slow.getHealth() >= slow.getMaxHealth() - 0.01f, "Sturmritt im Schritt verletzt");
            // Zauberecho
            echoes[0] = HeroJewels.echoes;
            HeroJewels.echo(level, player, Spell.AETHER_BOLT, 1, 1.0f);
        } catch (RuntimeException e) {
            leave(helper, player);
            throw e;
        }
        later(helper, player, Math.max(HeroJewels.ECHO_DELAY, 10) + 5, () -> {
            Mob mob = neighbour[0];
            helper.assertTrue(mob.hasEffect(MobEffects.SLOWNESS) && mob.hasEffect(MobEffects.WEAKNESS), "Unheilswolke: der Zombie daneben bleibt gesund");
            helper.assertValueEqual(HeroJewels.echoes, echoes[0] + 1, "Zauberechos");
            leave(helper, player);
            helper.succeed();
        });
    }
}
