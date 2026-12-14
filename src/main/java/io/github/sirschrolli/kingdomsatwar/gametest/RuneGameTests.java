package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Runes;
import io.github.sirschrolli.kingdomsatwar.rune.Rune;
import io.github.sirschrolli.kingdomsatwar.rune.RuneEffects;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeQuality;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Runenschmiede (3.6.0): das Fenster (Stück und Runenstein ergeben das Stück mit der Rune, das Herausnehmen kostet fünf
 * Stufen und einen Stein, falsche Art und gleiche Rune ergeben nichts, eine neue Rune ersetzt die alte), die Rüstungsrunen zählen
 * je Stück (wie seit 3.6.0 auch die Schmiedegüte), die Waffenrunen im Kampf (Thurisaz, Kenaz, Isa) und Ansuz beim Erschlagen.
 */
final class RuneGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FORGE =
            ModGameTests.TEST_FUNCTIONS.register("rune_forge", () -> RuneGameTests::forge);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARMOR =
            ModGameTests.TEST_FUNCTIONS.register("rune_armor", () -> RuneGameTests::armor);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRIKE =
            ModGameTests.TEST_FUNCTIONS.register("rune_strike", () -> RuneGameTests::strike);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WISDOM =
            ModGameTests.TEST_FUNCTIONS.register("rune_wisdom", () -> RuneGameTests::wisdom);

    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Item[] IRON = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};

    private RuneGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(FORGE, ARMOR, STRIKE, WISDOM)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    private static ItemStack stone(Rune rune, int count) {
        return new ItemStack(Runes.stone(rune).get(), count);
    }

    private static ItemStack runed(Item item, Rune rune) {
        return RuneEffects.inscribe(new ItemStack(item), rune);
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static double value(LivingEntity entity, Holder<Attribute> attribute) {
        return entity.getAttributeValue(attribute);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.001;
    }

    // =====================================================================================

    /** Das Fenster der Runenschmiede. */
    private static void forge(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(4, 1, 4, Runes.RUNE_FORGE.get());
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 2), 0.0f);
        player.setGameMode(GameType.SURVIVAL);
        player.experienceLevel = 12;
        RuneForgeMenu menu = new RuneForgeMenu(1, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4))));
        try {
            helper.assertFalse(menu.getSlot(RuneForgeMenu.ITEM).mayPlace(new ItemStack(Items.IRON_PICKAXE)), "Eine Spitzhacke nimmt eine Rune");
            helper.assertFalse(menu.getSlot(RuneForgeMenu.ITEM).mayPlace(new ItemStack(Items.ELYTRA)), "Ein Elytra nimmt eine Rune");
            helper.assertTrue(menu.getSlot(RuneForgeMenu.ITEM).mayPlace(new ItemStack(Items.TRIDENT)), "Ein Dreizack nimmt keine Rune");
            helper.assertTrue(menu.getSlot(RuneForgeMenu.ITEM).mayPlace(new ItemStack(Items.LEATHER_BOOTS)), "Lederstiefel nehmen keine Rune");

            menu.getSlot(RuneForgeMenu.ITEM).set(new ItemStack(Items.IRON_SWORD));
            menu.getSlot(RuneForgeMenu.RUNE).set(stone(Rune.THURISAZ, 2));
            ItemStack out = menu.getSlot(RuneForgeMenu.RESULT).getItem();
            helper.assertTrue(out.is(Items.IRON_SWORD) && RuneEffects.of(out) == Rune.THURISAZ, "Kein Schwert mit Thurisaz: " + out);
            helper.assertTrue(menu.cost() == RuneForgeMenu.COST, "Die Kosten fehlen: " + menu.cost());

            menu.clicked(RuneForgeMenu.RESULT, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(player.experienceLevel == 12 - RuneForgeMenu.COST, "Es kostete nicht fünf Stufen: " + player.experienceLevel);
            helper.assertTrue(menu.getSlot(RuneForgeMenu.ITEM).getItem().isEmpty(), "Das alte Schwert liegt noch da");
            helper.assertTrue(menu.getSlot(RuneForgeMenu.RUNE).getItem().getCount() == 1, "Es kostete keinen Runenstein");
            ItemStack sword = ItemStack.EMPTY;
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                if (stack.is(Items.IRON_SWORD)) {
                    sword = stack;
                }
            }
            helper.assertTrue(RuneEffects.of(sword) == Rune.THURISAZ, "Das Schwert mit der Rune ist nicht im Inventar");

            // eine Waffenrune passt nicht in eine Rüstung; dieselbe Rune noch einmal gibt nichts
            menu.getSlot(RuneForgeMenu.ITEM).set(new ItemStack(Items.IRON_CHESTPLATE));
            helper.assertTrue(menu.getSlot(RuneForgeMenu.RESULT).getItem().isEmpty() && menu.problem() == RuneForgeMenu.Problem.WRONG_KIND,
                    "Thurisaz passt in einen Harnisch");
            menu.getSlot(RuneForgeMenu.ITEM).set(sword.copy());
            helper.assertTrue(menu.getSlot(RuneForgeMenu.RESULT).getItem().isEmpty() && menu.problem() == RuneForgeMenu.Problem.SAME_RUNE,
                    "Dieselbe Rune lässt sich noch einmal setzen");
            // eine neue Rune ersetzt die alte
            ItemStack isa = RuneForgeMenu.forge(sword, stone(Rune.ISA, 1));
            helper.assertTrue(RuneEffects.of(isa) == Rune.ISA, "Isa ersetzt Thurisaz nicht");
            // zu wenig Erfahrung: nicht herausnehmen
            player.experienceLevel = 2;
            menu.getSlot(RuneForgeMenu.ITEM).set(new ItemStack(Items.IRON_AXE));
            helper.assertFalse(menu.getSlot(RuneForgeMenu.RESULT).getItem().isEmpty(), "Keine Axt mit Thurisaz");
            helper.assertFalse(menu.getSlot(RuneForgeMenu.RESULT).mayPickup(player), "Mit zwei Stufen lässt sich die Rune setzen");
        } finally {
            menu.removed(player);
            leave(player);
        }
        helper.succeed();
    }

    /** Rüstungsrunen zählen je Stück – und die Schmiedegüte jetzt auch (vorher zählte von einer ganzen Rüstung nur ein Teil). */
    private static void armor(GameTestHelper helper) {
        floor(helper);
        ArmorStand plain = helper.spawn(EntityTypes.ARMOR_STAND, new BlockPos(1, 1, 1));
        ArmorStand berkano = helper.spawn(EntityTypes.ARMOR_STAND, new BlockPos(4, 1, 1));
        ArmorStand forged = helper.spawn(EntityTypes.ARMOR_STAND, new BlockPos(7, 1, 1));
        ArmorStand mixed = helper.spawn(EntityTypes.ARMOR_STAND, new BlockPos(4, 1, 5));
        Rune[] mix = {Rune.LAGUZ, Rune.URUZ, Rune.EHWAZ, Rune.URUZ};
        for (int i = 0; i < 4; i++) {
            plain.setItemSlot(ARMOR_SLOTS[i], new ItemStack(IRON[i]));
            berkano.setItemSlot(ARMOR_SLOTS[i], runed(IRON[i], Rune.BERKANO));
            ItemStack piece = new ItemStack(IRON[i]);
            ForgeQuality.apply(piece, ForgeQuality.MASTER);
            forged.setItemSlot(ARMOR_SLOTS[i], piece);
            mixed.setItemSlot(ARMOR_SLOTS[i], runed(IRON[i], mix[i]));
        }
        helper.runAfterDelay(3, () -> {
            double armor = value(plain, Attributes.ARMOR);
            helper.assertTrue(near(value(berkano, Attributes.ARMOR) - armor, 4.0 * RuneEffects.BERKANO_ARMOR),
                    "Vier Berkano geben nicht +4 Rüstung: " + (value(berkano, Attributes.ARMOR) - armor));
            helper.assertTrue(near(value(forged, Attributes.ARMOR) - armor, 6.0),
                    "Vier meisterhafte Teile geben nicht +6 Rüstung: " + (value(forged, Attributes.ARMOR) - armor));
            helper.assertTrue(near(value(mixed, Attributes.MAX_HEALTH) - value(plain, Attributes.MAX_HEALTH), 2.0 * RuneEffects.URUZ_HEALTH),
                    "Zwei Uruz geben nicht +2 Leben");
            helper.assertTrue(near(value(mixed, Attributes.KNOCKBACK_RESISTANCE) - value(plain, Attributes.KNOCKBACK_RESISTANCE),
                    2.0 * RuneEffects.URUZ_KNOCKBACK), "Zwei Uruz geben keinen festeren Stand");
            helper.assertTrue(near(value(mixed, Attributes.MOVEMENT_SPEED) / value(plain, Attributes.MOVEMENT_SPEED), 1.0 + RuneEffects.EHWAZ_SPEED),
                    "Ehwaz macht nicht schneller");
            helper.assertTrue(near(value(mixed, Attributes.OXYGEN_BONUS) - value(plain, Attributes.OXYGEN_BONUS), RuneEffects.LAGUZ_OXYGEN)
                    && near(value(mixed, Attributes.WATER_MOVEMENT_EFFICIENCY) - value(plain, Attributes.WATER_MOVEMENT_EFFICIENCY),
                            RuneEffects.LAGUZ_SWIM), "Laguz hilft nicht im Wasser");
            // abgelegt: der Bonus ist fort
            berkano.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(near(value(berkano, Attributes.ARMOR) - value(plain, Attributes.ARMOR), 3.0 * RuneEffects.BERKANO_ARMOR),
                        "Nach dem Wechsel zählen nicht drei Berkano: " + (value(berkano, Attributes.ARMOR) - value(plain, Attributes.ARMOR)));
                helper.succeed();
            });
        });
    }

    /** Die Waffenrunen im Kampf: Thurisaz mehr Schaden, Kenaz Brand und mehr Schaden gegen Untote, Isa Langsamkeit. */
    private static void strike(GameTestHelper helper) {
        floor(helper);
        Mob kenaz = helper.spawnWithNoFreeWill(EntityTypes.WITHER_SKELETON, new BlockPos(1, 1, 1));
        Mob plain = helper.spawnWithNoFreeWill(EntityTypes.WITHER_SKELETON, new BlockPos(4, 1, 1));
        Mob isa = helper.spawnWithNoFreeWill(EntityTypes.WITHER_SKELETON, new BlockPos(7, 1, 1));
        kenaz.setItemSlot(EquipmentSlot.MAINHAND, runed(Items.IRON_SWORD, Rune.KENAZ));
        plain.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        isa.setItemSlot(EquipmentSlot.MAINHAND, runed(Items.IRON_SWORD, Rune.ISA));
        // die eigenen Arten: Wüstenzombies und Schweine von Minecraft werden beim Betreten der Welt ersetzt
        Mob husk = helper.spawnWithNoFreeWill(ModEntities.HUSK.get(), new BlockPos(1, 1, 6));
        Mob control = helper.spawnWithNoFreeWill(ModEntities.HUSK.get(), new BlockPos(4, 1, 6));
        Mob chilled = helper.spawnWithNoFreeWill(EntityTypes.WITHER_SKELETON, new BlockPos(7, 1, 6));
        for (Mob target : List.of(husk, control)) {
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                target.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        // Thurisaz: der Schaden steht als Eigenschaft am Schwert (nur in der Haupthand)
        ItemStack sharp = runed(Items.IRON_SWORD, Rune.THURISAZ);
        ItemStack blunt = new ItemStack(Items.IRON_SWORD);
        double gain = sharp.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND)
                - blunt.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND);
        helper.assertTrue(near(gain, RuneEffects.THURISAZ_DAMAGE), "Thurisaz gibt nicht +1,5 Schaden: " + gain);
        helper.assertTrue(sharp.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.OFFHAND) == 0.0,
                "Thurisaz wirkt in der Nebenhand");
        helper.runAfterDelay(2, () -> {
            ServerLevel level = helper.getLevel();
            float before = husk.getHealth();
            husk.hurtServer(level, level.damageSources().mobAttack(kenaz), 4.0f);
            control.hurtServer(level, level.damageSources().mobAttack(plain), 4.0f);
            chilled.hurtServer(level, level.damageSources().mobAttack(isa), 1.0f);
            float extra = (before - husk.getHealth()) - (before - control.getHealth());
            helper.assertTrue(extra > 1.8f && extra < 2.1f, "Kenaz trifft Untote nicht härter: " + extra);
            helper.assertTrue(husk.isOnFire(), "Kenaz setzt nicht in Brand");
            helper.assertFalse(control.isOnFire(), "Ein schlichtes Schwert setzt in Brand");
            MobEffectInstance slow = chilled.getEffect(MobEffects.SLOWNESS);
            helper.assertTrue(slow != null && slow.getAmplifier() == 1, "Isa macht nicht langsam");
            // Dornen zählen nicht
            Mob thorny = helper.spawnWithNoFreeWill(ModEntities.HUSK.get(), new BlockPos(7, 1, 4));
            thorny.setItemSlot(EquipmentSlot.MAINHAND, runed(Items.IRON_SWORD, Rune.KENAZ));
            Mob far = helper.spawnWithNoFreeWill(ModEntities.HUSK.get(), new BlockPos(1, 1, 4));
            far.hurtServer(level, level.damageSources().thorns(thorny), 2.0f);
            helper.assertFalse(far.isOnFire(), "Dornen setzen mit Kenaz in Brand");
            helper.succeed();
        });
    }

    /** Ansuz: ein mit der Runenwaffe erschlagener Gegner gibt anderthalbmal so viel Erfahrung (eine Runenrüstung nicht). */
    private static void wisdom(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 2), 0.0f);
        player.setGameMode(GameType.SURVIVAL);
        Mob husk = helper.spawnWithNoFreeWill(ModEntities.HUSK.get(), new BlockPos(4, 1, 5));
        try {
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            int plain = NeoForge.EVENT_BUS.post(new LivingExperienceDropEvent(husk, player, 10)).getDroppedExperience();
            player.setItemSlot(EquipmentSlot.MAINHAND, runed(Items.IRON_SWORD, Rune.THURISAZ));
            int other = NeoForge.EVENT_BUS.post(new LivingExperienceDropEvent(husk, player, 10)).getDroppedExperience();
            player.setItemSlot(EquipmentSlot.MAINHAND, runed(Items.IRON_SWORD, Rune.ANSUZ));
            int wise = NeoForge.EVENT_BUS.post(new LivingExperienceDropEvent(husk, player, 10)).getDroppedExperience();
            helper.assertTrue(plain == 10 && other == 10, "Ohne Ansuz ändert sich die Erfahrung: " + plain + ", " + other);
            helper.assertTrue(wise == 15, "Ansuz gibt nicht anderthalbmal so viel Erfahrung: " + wise);
        } finally {
            leave(player);
        }
        helper.succeed();
    }
}
