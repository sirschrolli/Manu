package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arms.BattleStaffItem;
import io.github.sirschrolli.kingdomsatwar.arms.BlowgunItem;
import io.github.sirschrolli.kingdomsatwar.arms.BlunderbussItem;
import io.github.sirschrolli.kingdomsatwar.arms.DartEntity;
import io.github.sirschrolli.kingdomsatwar.arms.DragonArrowEntity;
import io.github.sirschrolli.kingdomsatwar.arms.Dragonbone;
import io.github.sirschrolli.kingdomsatwar.arms.FinalBlow;
import io.github.sirschrolli.kingdomsatwar.arms.RapierItem;
import io.github.sirschrolli.kingdomsatwar.arms.Riposte;
import io.github.sirschrolli.kingdomsatwar.arms.Slumber;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Tests der neuen Waffen von 2.0: Parade und Gegenstoß, Stabwirbel, Blasrohr und Schlummer, Donnerbüchse, die Kräfte der Drachenknochen. */
final class HeroArmsGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BASICS =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_basics", () -> HeroArmsGameTests::basics);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RAPIER =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_rapier", () -> HeroArmsGameTests::rapier);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STAFF =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_staff", () -> HeroArmsGameTests::staff);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOWGUN =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_blowgun", () -> HeroArmsGameTests::blowgun);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLEEP =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_slumber", () -> HeroArmsGameTests::slumber);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GUN =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_blunderbuss", () -> HeroArmsGameTests::blunderbuss);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BONES =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_dragonbone", () -> HeroArmsGameTests::dragonbone);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOW =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_dragonbow", () -> HeroArmsGameTests::bow);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FINAL =
            ModGameTests.TEST_FUNCTIONS.register("hero_arms_final_blow", () -> HeroArmsGameTests::finalBlow);

    private HeroArmsGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        // (eine Umgebung für sich: Die Büchse ist laut und trifft weit)
        Holder<TestEnvironmentDefinition<?>> alone = event.registerEnvironment(KingdomsAtWar.id("hero_arms"));
        for (var test : List.of(BASICS, RAPIER, STAFF, BLOWGUN, SLEEP, GUN, BONES, BOW, FINAL)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(alone, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                for (int y = 1; y < 5; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    private static void clear(GameTestHelper helper, ServerPlayer player) {
        AABB area = new AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-2, -1, -2))), Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(11, 10, 11))));
        helper.getLevel().getEntitiesOfClass(Entity.class, area, e -> !(e instanceof Player)).forEach(Entity::discard);
        if (player != null) {
            Fix11WesenGameTests.leave(player);
        }
    }

    /** Ein Spieler, der nach Süden schaut (+z), mit dieser Waffe in der Hand. */
    private static ServerPlayer hero(GameTestHelper helper, String name, double x, double z, Item weapon) {
        ServerPlayer player = Fix11WesenGameTests.player(helper, name, helper.absoluteVec(new Vec3(x, 1.0, z)), 0.0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
        player.setInvulnerableTime(0);
        return player;
    }

    /** Ein Gegner ohne eigenen Willen (Wüstenzombie: brennt nicht in der Sonne), der nach Norden schaut. */
    private static Mob husk(GameTestHelper helper, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(ModEntities.HUSK.get(), BlockPos.containing(x, 1.0, z));
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        mob.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        mob.setYHeadRot(180.0f);
        mob.setYBodyRot(180.0f);
        mob.setHealth(mob.getMaxHealth());
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
        return mob;
    }

    private static float hit(ServerLevel level, LivingEntity victim, LivingEntity attacker, float damage) {
        victim.setInvulnerableTime(0);
        victim.damageCooldownTime = 0;
        float before = victim.getHealth() + victim.getAbsorptionAmount();
        victim.hurtServer(level, level.damageSources().mobAttack(attacker), damage);
        return before - victim.getHealth() - victim.getAbsorptionAmount();
    }

    /** Lässt den Spieler {@code ticks} lang das tun, was er tut (die Verbindung des Testspielers tickt ihn sonst nicht). */
    private static void live(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.doTick();
        }
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    private static void basics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (DeferredItem<? extends Item> item : HeroArms.all()) {
            String name = item.getId().getPath();
            boolean bone = name.endsWith("_dragon_bone");
            boolean recipe = level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, item.getId())).isPresent();
            helper.assertTrue(recipe != bone, name + (bone ? ": Knochen gibt es nur vom Drachen" : ": kein Rezept"));
        }
        helper.assertTrue(HeroArms.all().size() == 8 + 6 * 5, "Es sollten 38 Dinge sein, sind aber " + HeroArms.all().size());
        helper.assertTrue(new ItemStack(HeroArms.STEEL_RAPIER.get()).is(ItemTags.SWORDS), "Das Rapier ist kein Schwert");
        for (DragonType type : DragonType.values()) {
            helper.assertTrue(new ItemStack(HeroArms.DRAGONBONE_SWORDS.get(type).get()).is(ItemTags.SWORDS), type + ": Schwert ohne Tag");
            helper.assertTrue(new ItemStack(HeroArms.DRAGONBONE_AXES.get(type).get()).is(ItemTags.AXES), type + ": Axt ohne Tag");
            helper.assertTrue(new ItemStack(HeroArms.DRAGONBONE_SPEARS.get(type).get()).is(ItemTags.SPEARS), type + ": Speer ohne Tag");
            helper.assertTrue(new ItemStack(HeroArms.DRAGONBONE_BOWS.get(type).get()).is(ItemTags.BOW_ENCHANTABLE), type + ": Bogen lässt sich nicht verzaubern");
        }
        helper.succeed();
    }

    /** Parade im richtigen Augenblick, der Gegenstoß trifft doppelt; von hinten, zu spät und gegen Bosse ist sie anders. */
    private static void rapier(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, "kaw-rapier", 4.5, 2.5, HeroArms.STEEL_RAPIER.get());
        Mob front = husk(helper, 4.5, 4.5);
        Mob back = husk(helper, 4.5, 0.9);
        helper.runAfterDelay(2, () -> {
            float open = hit(level, player, front, 6.0f);
            helper.assertTrue(open > 3.0f, "Ohne Parade trifft der Hieb nicht: " + open);
            HeroArms.STEEL_RAPIER.get().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(Riposte.parrying(player), "Die Klinge ist nicht oben");
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "Die Parade ruht danach nicht");
            helper.assertTrue(hit(level, player, back, 6.0f) > 3.0f, "Die Parade schützt auch von hinten");
            helper.assertTrue(Riposte.parrying(player), "Ein Hieb von hinten hat die Parade verbraucht");
            float parried = hit(level, player, front, 6.0f);
            helper.assertTrue(parried <= 0.0f, "Die Parade lässt " + parried + " Schaden durch");
            helper.assertTrue(Riposte.ready(player) && !Riposte.parrying(player), "Kein Gegenstoß bereit");
            helper.assertTrue(front.hasEffect(MobEffects.SLOWNESS), "Der Angreifer stolpert nicht");
            // der Gegenstoß: doppelt so viel wie ein gewöhnlicher Stich
            float bonus = HeroArms.STEEL_RAPIER.get().getAttackDamageBonus(front, 5.0f, level.damageSources().playerAttack(player));
            helper.assertTrue(Math.abs(bonus - 5.0f) < 0.01f, "Der Gegenstoß bringt " + bonus + " statt 5 dazu");
            HeroArms.STEEL_RAPIER.get().hurtEnemy(player.getMainHandItem(), front, player);
            helper.assertTrue(!Riposte.ready(player), "Der Gegenstoß bleibt für immer");
        });
        helper.runAfterDelay(8, () -> HeroArms.STEEL_RAPIER.get().use(level, player, InteractionHand.MAIN_HAND));
        helper.runAfterDelay(8 + RapierItem.PARRY + 3, () -> {
            helper.assertTrue(!Riposte.parrying(player), "Die Parade hält zu lange");
            FinalBlow.devForget(player);                                                // (fällt nebenan gerade ein Boss, wäre er geschützt)
            player.setHealth(player.getMaxHealth());                                    // (auf „Schwer“ haben ihm die Hiebe von eben nur zwei Leben gelassen)
            float late = hit(level, player, front, 4.0f);
            helper.assertTrue(late > 2.0f, "Zu spät ist zu spät: Der Hieb müsste treffen, er nahm aber nur " + late + " (Leben " + player.getHealth() + ", " + level.getDifficulty()
                    + ", " + player.gameMode() + ", Husk lebt " + front.isAlive() + ")");
            clear(helper, player);
            helper.succeed();
        });
    }

    /** Der Stab fegt durch alle vor ihm; wirbelt er, prallen Pfeile ab, Hiebe treffen halb, und irgendwann geht der Atem aus. */
    private static void staff(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, "kaw-stab", 4.5, 2.5, HeroArms.BATTLE_STAFF.get());
        Mob middle = husk(helper, 4.5, 4.6);
        Mob left = husk(helper, 6.4, 4.2);
        Mob right = husk(helper, 2.6, 4.2);
        Mob behind = husk(helper, 4.5, 0.8);
        helper.runAfterDelay(2, () -> {
            live(player, 20);
            List<LivingEntity> swept = BattleStaffItem.sweep(level, middle, player);
            helper.assertTrue(swept.contains(left) && swept.contains(right) && !swept.contains(middle) && !swept.contains(behind),
                    "Der Schlag fegt falsch: " + swept.size() + " getroffen");
            float full = hit(level, player, middle, 8.0f);
            HeroArms.BATTLE_STAFF.get().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(BattleStaffItem.whirling(player), "Der Stab wirbelt nicht");
            float half = hit(level, player, middle, 8.0f);
            helper.assertTrue(half > 0.0f && half < full * 0.75f, "Der Wirbel hält nichts ab: " + half + " statt " + full);
            // ein Pfeil von vorn und einer von hinten
            Arrow front = arrow(level, middle, player.getEyePosition().add(0.0, -0.2, 2.2), new Vec3(0.0, 0.0, -1.6));
            Arrow rear = arrow(level, behind, player.getEyePosition().add(0.0, -0.2, -1.6), new Vec3(0.0, 0.0, 1.6));
            helper.assertTrue(BattleStaffItem.deflect(level, player, player.getMainHandItem()) == 1, "Es müsste genau ein Pfeil abprallen");
            helper.assertTrue(front.getDeltaMovement().z > 0.5, "Der Pfeil fliegt nicht zurück: " + front.getDeltaMovement());
            helper.assertTrue(rear.getDeltaMovement().z > 0.5, "Der Pfeil von hinten wurde abgelenkt");
            front.discard();
            rear.discard();
            live(player, BattleStaffItem.LONGEST + 2);
            helper.assertTrue(!BattleStaffItem.whirling(player), "Der Atem geht nie aus");
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "Nach dem Wirbel gibt es keine Pause");
            clear(helper, player);
            helper.succeed();
        });
    }

    private static Arrow arrow(ServerLevel level, LivingEntity owner, Vec3 at, Vec3 motion) {
        Arrow arrow = new Arrow(level, owner, new ItemStack(Items.ARROW), null);
        arrow.setPos(at.x, at.y, at.z);
        arrow.setDeltaMovement(motion);
        level.addFreshEntity(arrow);
        return arrow;
    }

    private static void blowgun(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, "kaw-blasrohr", 4.5, 1.5, HeroArms.BLOWGUN.get());
        Mob target = husk(helper, 4.5, 6.5);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!HeroArms.BLOWGUN.get().use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "Ohne Pfeile lässt es sich ansetzen");
            player.getInventory().add(new ItemStack(HeroArms.BLOW_DART.get(), 3));
            HeroArms.BLOWGUN.get().use(level, player, InteractionHand.MAIN_HAND);
            live(player, 2);
            player.releaseUsingItem();
            helper.assertTrue(level.getEntitiesOfClass(DartEntity.class, player.getBoundingBox().inflate(8.0)).isEmpty(), "Ohne Luft fliegt ein Pfeil");
            HeroArms.BLOWGUN.get().use(level, player, InteractionHand.MAIN_HAND);
            live(player, BlowgunItem.BREATH + 1);
            player.releaseUsingItem();
            helper.assertTrue(player.getInventory().countItem(HeroArms.BLOW_DART.get()) == 2, "Der Pfeil wurde nicht verbraucht");
            helper.assertTrue(level.getEntitiesOfClass(DartEntity.class, player.getBoundingBox().inflate(8.0)).size() == 1, "Es müsste genau ein Pfeil fliegen");
        });
        helper.runAfterDelay(12, () -> {
            float lost = target.getMaxHealth() - target.getHealth();
            helper.assertTrue(lost > 1.5f && lost < 6.0f, "Der Pfeil macht " + lost + " Schaden");
            clear(helper, player);
            helper.succeed();
        });
    }

    /** Der Schlafpfeil: Der Getroffene rührt sich nicht und vergisst sein Ziel, bis ihn etwas trifft; ein Boss schläft nicht. */
    private static void slumber(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, "kaw-schlaf", 4.5, 1.5, HeroArms.BLOWGUN.get());
        Mob hunter = helper.spawn(ModEntities.HUSK.get(), new BlockPos(4, 1, 7));
        hunter.setTarget(player);
        Vec3[] slept = {null};
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(Slumber.put(level, hunter, player), "Er schläft nicht ein");
            helper.assertTrue(hunter.getTarget() == null, "Er hat sein Ziel noch");
        });
        helper.runAfterDelay(12, () -> slept[0] = hunter.position());
        helper.runAfterDelay(42, () -> {
            helper.assertTrue(Slumber.asleep(hunter), "Er ist von allein aufgewacht");
            helper.assertTrue(hunter.position().distanceTo(slept[0]) < 0.2, "Er schlafwandelt: " + hunter.position().distanceTo(slept[0]));
            helper.assertTrue(hunter.getTarget() == null, "Er zielt im Schlaf");
            hit(level, hunter, player, 2.0f);
            helper.assertTrue(!Slumber.asleep(hunter), "Er schläft weiter, obwohl er getroffen wurde");
            Mob boss = ModEntities.PYRRHON.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            helper.assertTrue(boss != null && !Slumber.put(level, boss, player), "Ein Boss schläft ein");
            clear(helper, player);
            helper.succeed();
        });
    }

    private static void blunderbuss(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, "kaw-buechse", 4.5, 1.5, HeroArms.BLUNDERBUSS.get());
        BlunderbussItem gun = HeroArms.BLUNDERBUSS.get();
        Mob near = husk(helper, 4.5, 4.0);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!gun.use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "Ohne Ladung lässt sie sich laden");
            player.getInventory().add(new ItemStack(HeroArms.POWDER_CHARGE.get(), 2));
            gun.use(level, player, InteractionHand.MAIN_HAND);
            live(player, 12);
            player.releaseUsingItem();
            helper.assertTrue(!BlunderbussItem.loaded(player.getMainHandItem()), "Halb geladen ist nicht geladen");
            gun.use(level, player, InteractionHand.MAIN_HAND);
            live(player, BlunderbussItem.LOAD + 1);
            player.releaseUsingItem();
            helper.assertTrue(BlunderbussItem.loaded(player.getMainHandItem()), "Sie ist nicht geladen");
            helper.assertTrue(player.getInventory().countItem(HeroArms.POWDER_CHARGE.get()) == 1, "Die Ladung wurde nicht verbraucht");
            near.damageCooldownTime = 0;
            gun.use(level, player, InteractionHand.MAIN_HAND);
            float lost = near.getMaxHealth() - near.getHealth();
            helper.assertTrue(!near.isAlive() || lost > 10.0f, "Aus drei Blöcken macht sie nur " + lost + " Schaden");
            helper.assertTrue(!BlunderbussItem.loaded(player.getMainHandItem()), "Sie ist nach dem Schuss noch geladen");
            // auf Abstand bleibt davon wenig
            Mob far = husk(helper, 4.5, 4.0);
            Vec3 away = player.position().add(0.0, 0.0, 17.0);
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlockAndUpdate(BlockPos.containing(away.add(dx, -1.0, 0.0)), Blocks.STONE.defaultBlockState());
            }
            near.discard();
            far.snapTo(away.x, away.y, away.z, 180.0f, 0.0f);
            float sum = 0.0f;
            for (int i = 0; i < 4; i++) {
                far.damageCooldownTime = 0;
                Map<LivingEntity, Float> hits = BlunderbussItem.shoot(level, player);
                sum += hits.getOrDefault(far, 0.0f);
                far.setHealth(far.getMaxHealth());
            }
            helper.assertTrue(sum / 4.0f < 8.0f, "Auf siebzehn Blöcke trifft sie noch mit " + sum / 4.0f);
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlockAndUpdate(BlockPos.containing(away.add(dx, -1.0, 0.0)), Blocks.AIR.defaultBlockState());
            }
            far.discard();
            clear(helper, player);
            helper.succeed();
        });
    }

    /** Jede Drachenart hat ihre eigene Kraft. */
    private static void dragonbone(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, "kaw-knochen", 4.5, 2.5, HeroArms.DRAGONBONE_SWORDS.get(DragonType.FIRE).get());
        Mob one = husk(helper, 4.5, 4.5);
        Mob two = husk(helper, 6.0, 4.5);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) > 0.0, "Kein Angriffsschaden");
            Vec3 from = player.position();
            helper.assertTrue(Dragonbone.bonus(DragonType.FIRE, one, 8.0f) == 0.0f, "Das Feuer trifft härter, obwohl nichts brennt");
            Dragonbone.strike(level, DragonType.FIRE, one, player, from);
            helper.assertTrue(one.isOnFire() && Dragonbone.bonus(DragonType.FIRE, one, 8.0f) > 1.9f, "Feuer: brennt nicht oder trifft nicht härter");
            Dragonbone.strike(level, DragonType.WATER, one, player, from);
            helper.assertTrue(!one.isOnFire(), "Wasser löscht nicht");
            Dragonbone.strike(level, DragonType.ICE, one, player, from);
            helper.assertTrue(one.getEffect(MobEffects.SLOWNESS).getAmplifier() == 1, "Eis verlangsamt nicht");
            Dragonbone.strike(level, DragonType.ICE, one, player, from);
            Dragonbone.strike(level, DragonType.ICE, one, player, from);
            helper.assertTrue(one.getEffect(MobEffects.SLOWNESS).getAmplifier() == 6, "Der dritte Treffer friert nicht ein");
            Dragonbone.strike(level, DragonType.EARTH, one, player, from);
            helper.assertTrue(one.hasEffect(ModEffects.DENTED_ARMOR), "Erde verbeult die Rüstung nicht");
            player.setHealth(10.0f);
            Dragonbone.strike(level, DragonType.NATURE, one, player, from);
            helper.assertTrue(player.getHealth() > 10.5f, "Natur heilt nicht");
            float before = two.getHealth();
            for (int i = 0; i < 3; i++) {
                Dragonbone.strike(level, DragonType.LIGHTNING, one, player, from);
            }
            helper.assertTrue(two.getHealth() < before, "Der Blitz springt nicht über");
            clear(helper, player);
            helper.succeed();
        });
    }

    /** Fällt ein Boss, sind alle, die ihn besiegt haben, einen Augenblick lang geschützt – und danach nicht mehr. */
    private static void finalBlow(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, "kaw-todesstoss", 4.5, 2.5, Items.STICK);
        Mob foe = husk(helper, 4.5, 4.5);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!FinalBlow.safe(player), "Er ist schon vorher geschützt");
            helper.assertTrue(FinalBlow.slow(level, foe, List.of(player)) >= 1, "Niemand sieht die Zeitlupe");
            helper.assertTrue(FinalBlow.safe(player) && hit(level, player, foe, 6.0f) <= 0.0f, "In der Zeitlupe trifft ihn ein Hieb");
        });
        helper.runAfterDelay(2 + FinalBlow.LONG / 50 + 12, () -> {
            helper.assertTrue(!FinalBlow.safe(player), "Der Schutz hört nicht auf");
            helper.assertTrue(hit(level, player, foe, 6.0f) > 2.0f, "Danach trifft ihn kein Hieb mehr");
            clear(helper, player);
            helper.succeed();
        });
    }

    /** Der Knochenbogen verschießt Drachenpfeile, die ihre Kraft ins Ziel bringen. */
    private static void bow(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Item bow = HeroArms.DRAGONBONE_BOWS.get(DragonType.EARTH).get();
        ServerPlayer player = hero(helper, "kaw-bogen", 4.5, 1.5, bow);
        Mob target = husk(helper, 4.5, 6.5);
        helper.runAfterDelay(2, () -> {
            player.getInventory().add(new ItemStack(Items.ARROW, 2));
            bow.use(level, player, InteractionHand.MAIN_HAND);
            live(player, 24);
            player.releaseUsingItem();
            List<DragonArrowEntity> flying = level.getEntitiesOfClass(DragonArrowEntity.class, player.getBoundingBox().inflate(9.0));
            helper.assertTrue(flying.size() == 1, "Es fliegen " + flying.size() + " Drachenpfeile");
            helper.assertTrue(flying.getFirst().dragon() == DragonType.EARTH, "Der falsche Drache: " + flying.getFirst().dragon());
            helper.assertTrue(((AbstractArrow) flying.getFirst()).pickup == AbstractArrow.Pickup.ALLOWED, "Der Pfeil lässt sich nicht aufheben");
        });
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(target.getHealth() < target.getMaxHealth() || !target.isAlive(), "Der Pfeil hat nicht getroffen");
            helper.assertTrue(!target.isAlive() || target.hasEffect(ModEffects.DENTED_ARMOR), "Der Pfeil bringt keine Drachenkraft mit");
            clear(helper, player);
            helper.succeed();
        });
    }
}
