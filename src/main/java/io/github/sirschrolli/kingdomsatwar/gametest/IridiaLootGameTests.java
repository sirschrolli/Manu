package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.ModGameTests.TEST_FUNCTIONS;

import io.github.sirschrolli.kingdomsatwar.iridia.BladeFlitterEntity;
import io.github.sirschrolli.kingdomsatwar.iridia.IridiaWings;
import io.github.sirschrolli.kingdomsatwar.iridia.LittleIridia;
import io.github.sirschrolli.kingdomsatwar.iridia.LittleIridiaEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Iridias Beute (2.0): die kleine Raupe vom Ei bis zum Falter, die Schuppenklinge, die Flügel. */
final class IridiaLootGameTests {
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LITTLE = TEST_FUNCTIONS.register("iridia_kleine_raupe", () -> IridiaLootGameTests::little);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FALTER = TEST_FUNCTIONS.register("iridia_kleiner_falter", () -> IridiaLootGameTests::butterfly);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLADE = TEST_FUNCTIONS.register("iridia_klinge", () -> IridiaLootGameTests::blade);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WINGS = TEST_FUNCTIONS.register("iridia_fluegel", () -> IridiaLootGameTests::wings);

    private IridiaLootGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, LITTLE, "iridia_kleine_raupe", 600);
        TownGameTests.own(event, FALTER, "iridia_kleiner_falter", 900);
        TownGameTests.own(event, BLADE, "iridia_klinge", 700);
        TownGameTests.own(event, WINGS, "iridia_fluegel", 300);
    }

    private static ServerPlayer hero(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper);
        player.connection.markClientLoaded();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return player;
    }

    private static LittleIridiaEntity place(GameTestHelper helper, ServerPlayer owner, LittleIridia data, double x, double y, double z) {
        LittleIridiaEntity little = Iridia.LITTLE_IRIDIA.get().create(helper.getLevel(), EntitySpawnReason.EVENT);
        little.become(data);
        little.tame(owner);
        Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
        little.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        helper.getLevel().addFreshEntity(little);
        return little;
    }

    private static LittleIridia eaten(int stage, int kind, int bites, long since) {
        LittleIridia data = LittleIridia.NEW.at(LittleIridia.CATERPILLAR, 0L);
        for (int i = 0; i < bites; i++) {
            data = data.fed(kind);
        }
        return data.at(stage, since);
    }

    /** Vom Ei bis zum Falter: fressen, satt sein, verdauen, verpuppen, schlüpfen – in der Farbe dessen, was sie fraß; und als Gegenstand vergisst sie nichts. */
    private static void little(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        ServerPlayer player = hero(helper, 20.5, ground, 20.5);
        // ---- was sie frisst und was das färbt
        helper.assertTrue(LittleIridia.food(new ItemStack(Items.OAK_LEAVES)) == 4 && LittleIridia.food(new ItemStack(Items.POPPY)) == 1 && LittleIridia.food(new ItemStack(Items.CORNFLOWER)) == 3
                && LittleIridia.food(new ItemStack(Items.BREAD)) < 0, "Sie frisst das Falsche");
        helper.assertTrue(LittleIridia.tint(List.of(0, 0, 0, 0, 24, 0, 0)) == 4, "Lauter Blätter machen sie nicht grün");
        helper.assertTrue(LittleIridia.tint(List.of(0, 0, 0, 5, 19, 0, 0)) == 3, "Blüten zählen nicht mehr als Blätter");
        helper.assertTrue(LittleIridia.tint(List.of(0, 1, 1, 1, 20, 1, 0)) == 0, "Vier Blütenfarben machen sie nicht bunt");
        // ---- das Ei
        ItemStack egg = new ItemStack(Iridia.LITTLE.get());
        helper.assertTrue(LittleIridia.of(egg).stage() == LittleIridia.EGG, "Am Anfang ist sie kein Ei");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, egg);
        BlockPos floor = helper.absolutePos(new BlockPos(22, ground - 1, 22));
        egg.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(floor).add(0.0, 0.5, 0.0), net.minecraft.core.Direction.UP, floor, false)));
        List<LittleIridiaEntity> born = level.getEntitiesOfClass(LittleIridiaEntity.class, player.getBoundingBox().inflate(12.0));
        helper.assertTrue(born.size() == 1 && born.getFirst().stage() == LittleIridia.CATERPILLAR && born.getFirst().isOwnedBy(player), "Aus dem Ei schlüpft keine Raupe: " + born);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Das Ei ist noch da");
        LittleIridiaEntity little = born.getFirst();
        // ---- fressen, bis sie satt ist
        ItemStack blue = new ItemStack(Items.CORNFLOWER, 64);
        int bites = 0;
        for (int i = 0; i < 12; i++) {
            bites += little.feed(level, player, blue, 3) ? 1 : 0;
            little.rest();
        }
        helper.assertTrue(bites == LittleIridia.FULL && blue.getCount() == 64 - bites, "Sie fraß " + bites + " Bissen (übrig " + blue.getCount() + ")");
        helper.assertTrue(little.grown() > 0.3f && little.grown() < 0.36f, "Sie wächst nicht mit: " + little.grown());
        // ---- mit genug im Bauch verpuppt sie sich
        for (int day = 0; day < 4 && little.stage() == LittleIridia.CATERPILLAR; day++) {
            little.digestAll();
            for (int i = 0; i < 10 && little.stage() == LittleIridia.CATERPILLAR; i++) {
                little.feed(level, player, blue, 3);
                little.rest();
            }
        }
        helper.assertTrue(little.stage() == LittleIridia.CHRYSALIS, "Sie verpuppt sich nicht: " + little.data());
        helper.assertTrue(!little.hurtServer(level, level.damageSources().generic(), 5.0f), "Als Puppe ist sie verwundbar");
        // ---- als Gegenstand vergisst sie nichts
        LittleIridia kept = LittleIridia.of(little.asItem());
        helper.assertTrue(kept.equals(little.data()) && "chrysalis".equals(little.asItem().get(DataComponents.CUSTOM_MODEL_DATA).getString(0)), "Als Gegenstand vergisst sie: " + kept);
        // ---- schlüpfen
        little.become(little.data().at(LittleIridia.CHRYSALIS, level.getGameTime() - LittleIridiaEntity.SLEEPS - 1L));
        ModGameTests.await(helper, () -> little.stage() == LittleIridia.BUTTERFLY, 40, () -> "Kein Falter schlüpft: " + little.data(), () -> {
            helper.assertTrue(little.tint() == 3, "Sie fraß Kornblumen und ist nicht himmelblau, sondern " + LittleIridia.TINTS.get(little.tint()));
            helper.assertTrue("himmel".equals(little.data().look()), "Falsches Bild: " + little.data().look());
            // ---- und stirbt sie, bleibt sie als Gegenstand
            little.hurtServer(level, level.damageSources().generic(), 500.0f);
            List<ItemEntity> left = level.getEntitiesOfClass(ItemEntity.class, little.getBoundingBox().inflate(6.0), e -> e.getItem().is(Iridia.LITTLE.get()));
            helper.assertTrue(left.size() == 1 && LittleIridia.of(left.getFirst().getItem()).stage() == LittleIridia.BUTTERFLY, "Nach ihrem Tod ist sie fort: " + left);
            left.forEach(Entity::discard);
            TownGameTests.leave(helper, player);
            helper.succeed();
        });
    }

    /** Der Falter: fliegt mit, setzt sich auf den Kopf, bestäubt Felder, fängt seinen Herrn auf. */
    private static void butterfly(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        ServerPlayer player = hero(helper, 20.5, ground, 20.5);
        player.setOnGround(true);
        BlockPos field = helper.absolutePos(new BlockPos(20, ground, 23));
        level.setBlock(field.below(), Blocks.FARMLAND.defaultBlockState(), 3);
        level.setBlock(field, Blocks.WHEAT.defaultBlockState(), 2);
        LittleIridiaEntity little = place(helper, player, eaten(LittleIridia.BUTTERFLY, 1, 24, 0L), 23.5, ground + 1.0, 20.5);
        ModGameTests.await(helper, () -> little.does() == LittleIridiaEntity.PERCHES, 300, () -> "Er setzt sich nicht auf den Kopf (er: " + little.position() + ", Spieler " + player.position() + ")", () -> {
            little.pollenNow();
            player.snapTo(player.getX(), player.getY(), player.getZ() + 1.0);
            ModGameTests.await(helper, () -> level.getBlockState(field).getBlock() instanceof CropBlock crop && crop.getAge(level.getBlockState(field)) > 0, 60, () -> "Kein Blütenstaub auf dem Feld", () -> {
                // ein tiefer Sturz
                player.snapTo(player.getX(), player.getY() + 24.0, player.getZ());
                player.setOnGround(false);
                player.fallDistance = 9.0;
                ModGameTests.await(helper, () -> little.does() == LittleIridiaEntity.CARRIES && player.hasEffect(MobEffects.SLOW_FALLING) && player.fallDistance < 1.0, 30,
                        () -> "Er fängt ihn nicht auf (tut " + little.does() + ", Fallhöhe " + player.fallDistance + ")", () -> {
                    player.setOnGround(true);
                    ModGameTests.await(helper, () -> little.does() != LittleIridiaEntity.CARRIES, 40, () -> "Er trägt ihn noch am Boden", () -> {
                        player.setOnGround(false);
                        player.fallDistance = 9.0;
                        helper.runAfterDelay(10, () -> {
                            helper.assertTrue(little.does() != LittleIridiaEntity.CARRIES, "Er fängt ihn gleich noch einmal auf, ohne zu ruhen");
                            little.discard();
                            TownGameTests.leave(helper, player);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Die Klinge: Der Schwarm fällt über Ungeheuer her, nicht über Vieh und eigene Tiere; ein voller Hieb löst einen Falter. */
    private static void blade(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        ServerPlayer player = hero(helper, 20.5, ground, 14.5);
        ItemStack blade = new ItemStack(Iridia.BLADE.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, blade);
        helper.assertTrue(blade.is(net.minecraft.tags.ItemTags.SWORDS) && blade.isValidRepairItem(new ItemStack(Iridia.SCALE.get())), "Sie ist kein Schwert oder lässt sich nicht flicken");
        List<Zombie> foes = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.EVENT);
            zombie.setNoAi(true);
            Vec3 at = helper.absoluteVec(new Vec3(17.5 + i * 3.0, ground, 21.5));
            zombie.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
            zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100.0);
            zombie.setHealth(100.0f);
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            level.addFreshEntity(zombie);
            foes.add(zombie);
        }
        Mob cow = EntityTypes.COW.create(level, EntitySpawnReason.EVENT);
        cow.setNoAi(true);
        Vec3 stands = helper.absoluteVec(new Vec3(20.5, ground, 19.0));
        cow.snapTo(stands.x, stands.y, stands.z, 0.0f, 0.0f);
        level.addFreshEntity(cow);
        LittleIridiaEntity pet = place(helper, player, eaten(LittleIridia.CATERPILLAR, 4, 3, 0L), 18.5, ground, 18.5);
        pet.setOrderedToSit(true);
        float petWas = pet.getHealth();
        int targets = Iridia.BLADE.get().swarm(level, player, blade);
        helper.assertTrue(targets == 3, "Der Schwarm sieht " + targets + " statt 3 Gegner");
        int flying = level.getEntitiesOfClass(BladeFlitterEntity.class, player.getBoundingBox().inflate(10.0)).size();
        helper.assertTrue(flying == io.github.sirschrolli.kingdomsatwar.iridia.ScaleBladeItem.SWARM, flying + " Falter fliegen los");
        ModGameTests.await(helper, () -> level.getEntitiesOfClass(BladeFlitterEntity.class, player.getBoundingBox().inflate(40.0)).isEmpty(), 200, () -> "Die Falter bleiben", () -> {
            float sum = 0.0f;
            for (Zombie foe : foes) {
                float hurt = 100.0f - foe.getHealth();
                helper.assertTrue(hurt > 8.0f, "Ein Gegner bekam nur " + hurt + " Schaden");
                sum += hurt;
            }
            helper.assertTrue(sum > 45.0f && sum < 110.0f, "Der Schwarm macht zusammen " + sum + " Schaden");
            helper.assertTrue(cow.getHealth() >= cow.getMaxHealth() && pet.getHealth() >= petWas, "Er fällt auch über Vieh und eigene Tiere her");
            // ---- ein Hieb
            Iridia.BLADE.get().hurtEnemy(blade, foes.getFirst(), foes.get(1));                     // (Mobs schlagen immer voll zu)
            helper.assertTrue(level.getEntitiesOfClass(BladeFlitterEntity.class, player.getBoundingBox().inflate(40.0)).size() == 1, "Ein Hieb löst keinen Falter");
            for (Entity e : level.getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(40.0), e -> e instanceof BladeFlitterEntity || e == cow || e == pet || foes.contains(e))) {
                e.discard();
            }
            TownGameTests.leave(helper, player);
            helper.succeed();
        });
    }

    /** Die Flügel: gleiten, drei Schläge, dann landen; kein Stoß an Wänden. */
    private static void wings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack wings = new ItemStack(Iridia.WINGS.get());
        var equippable = wings.get(DataComponents.EQUIPPABLE);
        helper.assertTrue(wings.has(DataComponents.GLIDER) && equippable != null && equippable.slot() == EquipmentSlot.CHEST, "Sie gleiten nicht oder sitzen nicht auf dem Rücken");
        helper.assertTrue(wings.isValidRepairItem(new ItemStack(Iridia.SCALE.get())), "Schuppen flicken sie nicht");
        Vec3 up = IridiaWings.beat(new Vec3(0.5, -0.6, 0.0), new Vec3(1.0, 0.0, 0.0));
        helper.assertTrue(up.y > 0.7 && up.y < 1.0 && up.x > 0.4, "Ein Schlag trägt nicht hinauf: " + up);
        ServerPlayer player = hero(helper, 4.5, 8.0, 4.5);
        player.setItemSlot(EquipmentSlot.CHEST, wings);
        player.setOnGround(false);
        player.startFallFlying();
        helper.assertTrue(player.isFallFlying(), "Der Test-Spieler gleitet nicht");
        for (int i = 0; i < IridiaWings.BEATS; i++) {
            helper.assertTrue(IridiaWings.beat(player), "Schlag " + (i + 1) + " bleibt aus");
        }
        helper.assertFalse(IridiaWings.beat(player), "Ein vierter Schlag ohne Landung");
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() == IridiaWings.BEATS, "Die Schläge kosten nichts");
        float hp = player.getHealth();
        player.hurtServer(level, level.damageSources().flyIntoWall(), 6.0f);
        helper.assertTrue(player.getHealth() >= hp, "Der Aufprall an der Wand tut weh");
        player.stopFallFlying();
        player.setOnGround(true);
        net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player);
        helper.assertTrue(IridiaWings.used(player) == 0, "Am Boden ruhen sie sich nicht aus");
        TownGameTests.leave(helper, player);
        helper.succeed();
    }
}
