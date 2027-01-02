package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.creator.CreatorArmour;
import io.github.sirschrolli.kingdomsatwar.creator.CreatorArts;
import io.github.sirschrolli.kingdomsatwar.creator.CreatorTrophies;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorShotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.DivineShotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.WorldOrbEntity;
import io.github.sirschrolli.kingdomsatwar.item.creator.HeavenSpearItem;
import io.github.sirschrolli.kingdomsatwar.item.creator.LightBladeItem;
import io.github.sirschrolli.kingdomsatwar.item.creator.WorldOrbItem;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Beute Schrollis (seit 2.0): Jeder Sieg bringt ein neues Stück; Speer, Lichtklinge, Weltkugel und Rüstung tun, was auf ihnen steht. */
final class CreatorSpoilGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPOILS =
            ModGameTests.TEST_FUNCTIONS.register("creator_spoils", () -> CreatorSpoilGameTests::spoils);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPEAR =
            ModGameTests.TEST_FUNCTIONS.register("creator_heaven_spear", () -> CreatorSpoilGameTests::spear);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLADE =
            ModGameTests.TEST_FUNCTIONS.register("creator_light_blade", () -> CreatorSpoilGameTests::blade);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORB =
            ModGameTests.TEST_FUNCTIONS.register("creator_world_orb", () -> CreatorSpoilGameTests::orb);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARMOUR =
            ModGameTests.TEST_FUNCTIONS.register("creator_armour", () -> CreatorSpoilGameTests::armour);

    private CreatorSpoilGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SPOILS, SPEAR, BLADE, ORB, ARMOUR)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 600, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // ------------------------------------------------------------------ Hilfen

    /** Ein verwundbarer Spieler in der Mitte des Felds, Blick nach Süden (+z). */
    private static ServerPlayer hero(GameTestHelper helper, SchrolliGameTests.Field field, String name) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        player.teleportTo(field.level(), field.origin().getX() + 0.5, field.origin().getY(), field.origin().getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
        field.level().getChunkSource().move(player);
        player.setYRot(0.0f);
        player.setXRot(0.0f);
        player.setOnGround(true);
        return player;
    }

    /** Ein Ritter ohne eigenen Willen mit viel Leben, {@code ahead} Blöcke vor der Mitte. (Ein Zombie von Minecraft würde beim Erscheinen gegen den eigenen getauscht.) */
    private static LivingEntity foe(SchrolliGameTests.Field field, double aside, double ahead) {
        LivingEntity foe = SchrolliGameTests.dummy(field.level(), field.origin().offset((int) Math.floor(aside), 0, (int) Math.floor(ahead)));
        foe.snapTo(field.origin().getX() + 0.5 + aside, field.origin().getY(), field.origin().getZ() + 0.5 + ahead, 180.0f, 0.0f);
        // (ohne seine Rüstung: Geprüft wird der volle Schaden)
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            foe.setItemSlot(slot, ItemStack.EMPTY);
        }
        foe.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        return foe;
    }

    /** Ein Pfeil, den {@code archer} auf die Mitte des Felds schießt, {@code ahead} Blöcke vor ihr. */
    private static Arrow arrow(SchrolliGameTests.Field field, LivingEntity archer, double ahead, double speed) {
        Arrow arrow = new Arrow(field.level(), archer, new ItemStack(Items.ARROW), null);
        arrow.setPos(field.origin().getX() + 0.5, field.origin().getY() + 1.1, field.origin().getZ() + 0.5 + ahead);
        arrow.setDeltaMovement(0.0, 0.0, -speed);
        field.level().addFreshEntity(arrow);
        return arrow;
    }

    /** So viel kommt bei {@code foe} an, wenn ihn {@code damage} ohne Umweg trifft (ein Ritter steckt Magie gut weg): das Maß für die Fähigkeiten der Waffen. */
    private static float full(ServerPlayer player, LivingEntity foe, float damage) {
        float before = foe.getHealth();
        foe.damageCooldownTime = 0;
        CreatorArts.hit(player.level(), player, ItemStack.EMPTY, foe, damage);
        float taken = before - foe.getHealth();
        foe.setHealth(before);
        foe.damageCooldownTime = 0;
        return taken;
    }

    private static boolean hurt(LivingEntity foe) {
        return foe.getHealth() < foe.getMaxHealth();
    }

    private static void finish(GameTestHelper helper, SchrolliGameTests.Field field, ServerPlayer player, String what, List<String> problems) {
        field.level().getServer().getPlayerList().remove(player);
        field.close();
        helper.assertTrue(problems.isEmpty(), what + ": " + problems);
        helper.succeed();
    }

    // ------------------------------------------------------------------ Jeder Sieg ein Teil

    private static void spoils(GameTestHelper helper) {
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 36, 8);
        ServerPlayer player = hero(helper, field, "test-creator-spoils");
        List<String> problems = new ArrayList<>();
        Set<Item> got = new HashSet<>();
        int all = CreatorBlocks.spoils().size();
        for (int i = 1; i <= all + 1; i++) {
            List<ItemEntity> fallen = CreatorTrophies.award(field.level(), player.position(), player.position(), 12.0);
            if (fallen.size() != 1) {
                problems.add("Sieg " + i + ": " + fallen.size() + " Stücke");
                break;
            }
            got.add(fallen.getFirst().getItem().getItem());
            fallen.getFirst().discard();
            if (got.size() != Math.min(i, all) || CreatorTrophies.count(player) != Math.min(i, all)) {
                problems.add("nach Sieg " + i + ": " + got.size() + " verschiedene, gezählt " + CreatorTrophies.count(player));
            }
        }
        CreatorBlocks.spoils().forEach(item -> {
            if (!got.contains(item.get())) {
                problems.add(item.getId() + " fiel nie");
            }
        });
        finish(helper, field, player, "Beute", problems);
    }

    // ------------------------------------------------------------------ Himmelsspeer

    private static void spear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 37, 26);
        ServerPlayer player = hero(helper, field, "test-heaven-spear");
        ItemStack stack = new ItemStack(CreatorBlocks.HEAVEN_SPEAR.get());
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        List<String> problems = new ArrayList<>();
        // der Wirbel: trifft ringsum, Geschosse prallen ab
        LivingEntity near = foe(field, 0.0, 3.0);
        Arrow arrow = arrow(field, near, 2.2, 1.2);
        int turned = CreatorArts.whirl(level, player, stack, 4);
        if (!hurt(near)) {
            problems.add("Wirbel trifft nicht");
        }
        if (turned != 1 || arrow.getDeltaMovement().z <= 0.0) {
            problems.add("Pfeil prallt nicht ab: " + turned + ", " + arrow.getDeltaMovement());
        }
        arrow.discard();
        near.discard();
        // der Ansturm: wer im Weg steht, wird einmal getroffen
        LivingEntity way = foe(field, 0.4, 6.0);
        CreatorArts.dash(player, stack);
        for (int i = 0; i < HeavenSpearItem.DASH_TICKS; i++) {
            player.setPos(player.getX(), player.getY(), player.getZ() + 1.4);
            CreatorArts.tick(player);
        }
        if (!hurt(way) || way.getHealth() < way.getMaxHealth() - HeavenSpearItem.DASH_DAMAGE * 1.5f) {
            problems.add("Ansturm: " + (way.getMaxHealth() - way.getHealth()) + " Schaden");
        }
        way.discard();
        player.setPos(field.origin().getX() + 0.5, field.origin().getY(), field.origin().getZ() + 0.5);
        // der Wurf: trifft in der Ferne und kehrt zurück
        LivingEntity far = foe(field, 0.0, 17.0);
        CreatorArts.hurl(player, stack);
        if (!HeavenSpearItem.away(stack, level)) {
            problems.add("geworfen, aber noch in der Hand");
        }
        helper.runAfterDelay(64, () -> {
            if (!hurt(far)) {
                problems.add("Wurf trifft nicht");
            }
            if (HeavenSpearItem.away(player.getMainHandItem(), level) || !level.getEntitiesOfClass(CreatorShotEntity.class, field.area()).isEmpty()) {
                problems.add("Speer kehrt nicht zurück");
            }
            finish(helper, field, player, "Himmelsspeer", problems);
        });
    }

    // ------------------------------------------------------------------ Lichtklinge

    private static void blade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 38, 26);
        ServerPlayer player = hero(helper, field, "test-light-blade");
        ItemStack stack = new ItemStack(CreatorBlocks.LIGHT_BLADE.get());
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        List<String> problems = new ArrayList<>();
        if (CreatorArts.third(player) || CreatorArts.third(player) || !CreatorArts.third(player) || CreatorArts.third(player)) {
            problems.add("Nicht jeder dritte Hieb wirft eine Sichel");
        }
        // die Sichel geht durch alle hindurch
        LivingEntity first = foe(field, 0.0, 5.0);
        LivingEntity second = foe(field, 0.8, 11.0);
        LivingEntity beside = foe(field, 9.0, 8.0);
        CreatorArts.sickle(player, stack, true);
        helper.runAfterDelay(24, () -> {
            if (!hurt(first) || !hurt(second)) {
                problems.add("Sichel: " + first.getHealth() + ", " + second.getHealth());
            }
            if (hurt(beside)) {
                problems.add("Sichel trifft, wer weit daneben steht");
            }
            first.setHealth(first.getMaxHealth());
            second.setHealth(second.getMaxHealth());
            first.snapTo(field.origin().getX() + 0.5, field.origin().getY(), field.origin().getZ() + 4.5, 180.0f, 0.0f);
            second.snapTo(field.origin().getX() + 0.5, field.origin().getY(), field.origin().getZ() + 13.0, 180.0f, 0.0f);
            CreatorArts.raiseWorldBlade(player, player.getMainHandItem());
            if (!player.getMainHandItem().has(ModDataComponents.SWELLS_SINCE.get())) {
                problems.add("Die Klinge wächst nicht");
            }
        });
        for (int t = 25; t <= 24 + LightBladeItem.WORLD_ENDS + 2; t++) {
            helper.runAfterDelay(t, () -> CreatorArts.tick(player));
        }
        helper.runAfterDelay(24 + LightBladeItem.WORLD_ENDS + 4, () -> {
            float a = first.getMaxHealth() - first.getHealth();
            float b = second.getMaxHealth() - second.getHealth();
            float full = full(player, beside, LightBladeItem.WORLD_DAMAGE);
            if (full <= 0.0f || a < full * 0.9f || b < full * 0.9f) {
                problems.add("Weltenklinge: " + a + " und " + b + " statt " + full + " Schaden");
            }
            if (player.getMainHandItem().has(ModDataComponents.SWELLS_SINCE.get())) {
                problems.add("Die Klinge schrumpft nicht wieder");
            }
            finish(helper, field, player, "Lichtklinge", problems);
        });
    }

    // ------------------------------------------------------------------ Weltkugel

    private static void orb(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 39, 26);
        ServerPlayer player = hero(helper, field, "test-world-orb");
        ItemStack stack = new ItemStack(CreatorBlocks.WORLD_ORB.get());
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        List<String> problems = new ArrayList<>();
        stack.use(level, player, InteractionHand.MAIN_HAND);
        ItemStack held = player.getMainHandItem();
        List<WorldOrbEntity> there = level.getEntitiesOfClass(WorldOrbEntity.class, field.area());
        if (!WorldOrbItem.called(held) || there.size() != 1) {
            problems.add("gerufen: " + WorldOrbItem.called(held) + ", " + there.size() + " Kugeln");
            finish(helper, field, player, "Weltkugel", problems);
            return;
        }
        WorldOrbEntity orb = there.getFirst();
        LivingEntity foe = foe(field, 0.0, 9.0);

        player.setLastHurtMob(foe);
        Arrow arrow = arrow(field, foe, 4.6, 0.6);
        helper.runAfterDelay(8, () -> {
            if (arrow.isAlive() && arrow.getDeltaMovement().z < 0.0) {
                problems.add("Sie fängt den Pfeil nicht ab");
            }
            arrow.discard();
        });
        helper.runAfterDelay(70, () -> {
            if (!hurt(foe)) {
                problems.add("Sie wirft keine Welten");
            }
            foe.setHealth(foe.getMaxHealth());
            foe.snapTo(field.origin().getX() + 0.5, field.origin().getY(), field.origin().getZ() + 10.0, 180.0f, 0.0f);
            player.setLastHurtMob(null);
            level.getEntitiesOfClass(CreatorShotEntity.class, field.area()).forEach(CreatorShotEntity::discard);
            player.setShiftKeyDown(true);
            player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
            if (orb.mode() != WorldOrbEntity.ROLL || !player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
                problems.add("Sie rollt nicht los");
            }
        });
        helper.runAfterDelay(70 + WorldOrbEntity.ROLL_TICKS + 60, () -> {
            float struck = foe.getMaxHealth() - foe.getHealth();
            float full = full(player, foe, WorldOrbEntity.ROLL_DAMAGE);
            if (full <= 0.0f || struck < full * 0.9f) {
                problems.add("Überrollt: " + struck + " statt " + full + " Schaden");
            }
            if (orb.isRemoved() || orb.mode() != WorldOrbEntity.FOLLOW) {
                problems.add("Sie kehrt nicht zurück");
            }
            player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            if (WorldOrbItem.called(player.getMainHandItem()) || !orb.isRemoved()) {
                problems.add("Sie lässt sich nicht fortschicken");
            }
            finish(helper, field, player, "Weltkugel", problems);
        });
    }

    // ------------------------------------------------------------------ Rüstung

    private static void armour(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 40, 14);
        ServerPlayer player = hero(helper, field, "test-creator-armour");
        List<String> problems = new ArrayList<>();
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(CreatorBlocks.CREATOR_DIADEM.get()));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(CreatorBlocks.CREATOR_CUIRASS.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(CreatorBlocks.CREATOR_KILT.get()));
        if (CreatorArmour.whole(player)) {
            problems.add("Drei Teile gelten als alle vier");
        }
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(CreatorBlocks.CREATOR_GREAVES.get()));
        if (!CreatorArmour.whole(player)) {
            problems.add("Alle vier Teile gelten nicht");
        }
        LivingEntity foe = foe(field, 0.0, 3.0);
        // der Flügelreif: der Pfeil verliert seinen Schwung, aber nur einmal
        Arrow arrow = arrow(field, foe, 2.4, 1.5);
        int slowed = CreatorArmour.slow(level, player);
        if (slowed != 1 || arrow.getDeltaMovement().length() > 0.6 || CreatorArmour.slow(level, player) != 0) {
            problems.add("Zeit: " + slowed + ", " + arrow.getDeltaMovement().length());
        }
        arrow.discard();
        // der Muskelpanzer: Licht bricht hervor, aber erst nach der Pause wieder
        boolean nova = CreatorArmour.nova(level, player);
        if (!nova || !hurt(foe) || !player.hasEffect(MobEffects.ABSORPTION) || CreatorArmour.nova(level, player)) {
            problems.add("Sonnenstein: " + nova + ", Gegner " + foe.getHealth());
        }
        // der Kriegsrock: bis zu dreifach
        int[] stages = {CreatorArmour.rush(player), CreatorArmour.rush(player), CreatorArmour.rush(player), CreatorArmour.rush(player)};
        if (stages[0] != 1 || stages[1] != 2 || stages[2] != 3 || stages[3] != 3) {
            problems.add("Siegesrausch: " + java.util.Arrays.toString(stages));
        }
        // die Stiefel: kein Fallschaden, und springen kann nur noch einmal, wer in der Luft ist
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
        player.hurtServer(level, level.damageSources().fall(), 12.0f);
        if (player.getHealth() < player.getMaxHealth()) {
            problems.add("Fallschaden trotz der Stiefel");
        }
        player.setOnGround(true);
        boolean ground = CreatorArmour.leapt(player);
        player.setOnGround(false);
        if (ground || !CreatorArmour.leapt(player) || CreatorArmour.leap(player).y < 0.5) {
            problems.add("Zweiter Sprung: am Boden " + ground);
        }
        // alle vier: jeder sechste volle Hieb ruft einen Stern
        for (int i = 0; i < CreatorArmour.STAR_EVERY; i++) {
            if (!level.getEntitiesOfClass(DivineShotEntity.class, field.area()).isEmpty()) {
                problems.add("Ein Stern schon nach " + i + " Hieben");
                break;
            }
            foe.damageCooldownTime = 0;
            foe.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
        }
        if (level.getEntitiesOfClass(DivineShotEntity.class, field.area()).isEmpty()) {
            problems.add("Kein Stern nach " + CreatorArmour.STAR_EVERY + " Hieben");
        }
        level.getEntitiesOfClass(DivineShotEntity.class, field.area()).forEach(DivineShotEntity::discard);
        finish(helper, field, player, "Rüstung", problems);
    }
}
