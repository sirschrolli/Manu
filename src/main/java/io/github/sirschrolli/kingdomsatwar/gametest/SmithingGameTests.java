package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Smithing;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeQuality;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeRhythm;
import io.github.sirschrolli.kingdomsatwar.smithing.Forging;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Schmiedens (2.2): der Takt (Zeiger, Zonen, Wertung, Güte aus den Punkten), was sich schmieden lässt, was eine Güte
 * bewirkt (Schaden, Abbauen, Rüstung, Härte, Haltbarkeit, Seltenheit – und dass neu Geschmiedetes die alte Güte ersetzt), ein
 * ganzer Schmiedegang am Amboss (kostet gleich zu Beginn ein Stück Material, zu schnelle Schläge zählen nicht, ohne Material geht es nicht,
 * wer aufhört, verliert es).
 */
final class SmithingGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RHYTHM =
            ModGameTests.TEST_FUNCTIONS.register("smithing_rhythm", () -> SmithingGameTests::rhythm);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUALITY =
            ModGameTests.TEST_FUNCTIONS.register("smithing_quality", () -> SmithingGameTests::quality);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESSION =
            ModGameTests.TEST_FUNCTIONS.register("smithing_session", () -> SmithingGameTests::session);

    private SmithingGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(RHYTHM, QUALITY, SESSION)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static double attribute(ItemStack stack, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, EquipmentSlot slot) {
        return stack.getAttributeModifiers().compute(attribute, 0.0, slot);
    }

    /** Der Zeiger pendelt, die Zone wird enger, die Mitte zählt doppelt; die Punkte ergeben die Güte. */
    private static void rhythm(GameTestHelper helper) {
        helper.assertTrue(ForgeRhythm.marker(0.0f, 0) == 0.0f, "Der Zeiger beginnt nicht links");
        float back = ForgeRhythm.marker(1.5f / ForgeRhythm.speed(0), 0);
        helper.assertTrue(Math.abs(back - 0.5f) < 0.001f, "Der Zeiger kehrt nicht um: " + back);
        for (int s = 0; s < ForgeRhythm.STRIKES; s++) {
            float zone = ForgeRhythm.zone(42L, s);
            helper.assertTrue(zone >= 0.18f && zone <= 0.82f, "Die Zone liegt am Rand: " + zone);
            helper.assertTrue(ForgeRhythm.rating(zone, zone, s) == ForgeRhythm.PERFECT, "Die Mitte ist nicht meisterhaft");
            helper.assertTrue(ForgeRhythm.rating(zone + ForgeRhythm.goodHalf(s) * 0.9f, zone, s) == ForgeRhythm.GOOD, "Der Rand der Zone ist nicht gut");
            helper.assertTrue(ForgeRhythm.rating(zone + ForgeRhythm.goodHalf(s) * 1.2f, zone, s) == ForgeRhythm.MISS, "Neben der Zone trifft man");
            if (s > 0) {
                helper.assertTrue(ForgeRhythm.goodHalf(s) < ForgeRhythm.goodHalf(s - 1) && ForgeRhythm.speed(s) > ForgeRhythm.speed(s - 1),
                        "Die Schläge werden nicht schwerer");
                // seit 1.1.2 sieht man es auch: Jede goldene Mitte ist um mindestens ein Zehntel schmaler als die davor
                helper.assertTrue(ForgeRhythm.perfectHalf(s) < 0.9f * ForgeRhythm.perfectHalf(s - 1), "Die goldene Mitte wird nicht sichtbar kleiner");
            }
        }
        helper.assertTrue(ForgeRhythm.zone(42L, 0) == ForgeRhythm.zone(42L, 0) && ForgeRhythm.zone(42L, 0) != ForgeRhythm.zone(43L, 0),
                "Die Zonen folgen nicht dem Samen");
        helper.assertTrue(ForgeRhythm.tier(10) == ForgeQuality.LEGENDARY && ForgeRhythm.tier(9) == ForgeQuality.MASTER
                && ForgeRhythm.tier(8) == ForgeQuality.MASTER && ForgeRhythm.tier(7) == ForgeQuality.FINE && ForgeRhythm.tier(5) == ForgeQuality.SOLID
                && ForgeRhythm.tier(3) == ForgeQuality.NONE, "Die Punkte ergeben die falsche Güte");
        helper.succeed();
    }

    /** Was sich schmieden lässt und was die Güte bewirkt. */
    private static void quality(GameTestHelper helper) {
        helper.assertTrue(ForgeQuality.forgeable(new ItemStack(Items.IRON_SWORD)), "Ein Eisenschwert lässt sich nicht schmieden");
        helper.assertTrue(ForgeQuality.forgeable(new ItemStack(Items.DIAMOND_PICKAXE)), "Eine Diamantspitzhacke lässt sich nicht schmieden");
        helper.assertTrue(ForgeQuality.forgeable(new ItemStack(Items.IRON_CHESTPLATE)), "Ein Eisenharnisch lässt sich nicht schmieden");
        helper.assertFalse(ForgeQuality.forgeable(new ItemStack(Items.STICK)), "Ein Stock lässt sich schmieden");
        helper.assertFalse(ForgeQuality.forgeable(new ItemStack(Items.BOW)), "Ein Bogen lässt sich schmieden");
        helper.assertTrue(ForgeQuality.material(new ItemStack(Items.IRON_SWORD)).is(Items.IRON_INGOT), "Ein Eisenschwert braucht kein Eisen");

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        double damage = attribute(sword, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND);
        int durability = sword.getMaxDamage();
        ForgeQuality.apply(sword, ForgeQuality.FINE);
        helper.assertTrue(ForgeQuality.of(sword) == ForgeQuality.FINE, "Die Güte bleibt nicht am Schwert");
        helper.assertTrue(Math.abs(attribute(sword, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) - damage - 1.0) < 0.001,
                "Fein gibt nicht einen Schaden mehr: " + attribute(sword, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND));
        helper.assertTrue(sword.getMaxDamage() == Math.round(durability * 1.2f), "Fein hält nicht länger: " + sword.getMaxDamage());
        helper.assertTrue(sword.getRarity() == Rarity.UNCOMMON, "Fein leuchtet nicht gelb");
        // neu geschmiedet ersetzt die Güte (stapelt nicht)
        ForgeQuality.apply(sword, ForgeQuality.MASTER);
        helper.assertTrue(Math.abs(attribute(sword, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) - damage - 1.5) < 0.001,
                "Meisterhaft stapelt sich: " + attribute(sword, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND));
        helper.assertTrue(sword.getMaxDamage() == Math.round(durability * 1.35f), "Meisterhaft hält nicht länger: " + sword.getMaxDamage());
        ForgeQuality.apply(sword, ForgeQuality.NONE);
        helper.assertTrue(Math.abs(attribute(sword, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) - damage) < 0.001 && sword.getMaxDamage() == durability
                && ForgeQuality.of(sword) == ForgeQuality.NONE && sword.getRarity() == Rarity.COMMON, "Schlicht geschmiedet bleibt etwas übrig");
        // Werkzeug: auch schneller abbauen
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        ForgeQuality.apply(pick, ForgeQuality.LEGENDARY);
        helper.assertTrue(attribute(pick, Attributes.MINING_EFFICIENCY, EquipmentSlot.MAINHAND) >= 6.0, "Die Spitzhacke baut nicht schneller ab");
        helper.assertTrue(pick.getRarity() == Rarity.EPIC, "Legendär leuchtet nicht");
        // Rüstung: Rüstung und Härte an ihrem Platz, nicht in der Hand
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        double armor = attribute(chest, Attributes.ARMOR, EquipmentSlot.CHEST);
        ForgeQuality.apply(chest, ForgeQuality.MASTER);
        helper.assertTrue(Math.abs(attribute(chest, Attributes.ARMOR, EquipmentSlot.CHEST) - armor - 1.5) < 0.001, "Der Harnisch schützt nicht mehr");
        helper.assertTrue(attribute(chest, Attributes.ARMOR_TOUGHNESS, EquipmentSlot.CHEST) >= 1.0, "Der Harnisch ist nicht härter");
        helper.assertTrue(attribute(chest, Attributes.ARMOR, EquipmentSlot.MAINHAND) == 0.0, "Der Harnisch schützt in der Hand");
        helper.assertTrue(attribute(chest, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) == 0.0, "Der Harnisch macht Schaden");
        helper.succeed();
    }

    /** Ein ganzer Schmiedegang am Amboss: kostet ein Stück Material, zu schnelle Schläge zählen nicht. */
    private static void session(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        helper.setBlock(4, 1, 4, Smithing.SMITHING_ANVIL.get());
        BlockPos anvil = helper.absolutePos(new BlockPos(4, 1, 4));
        ServerLevel level = helper.getLevel();
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(4.5, 1, 3.0));
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            // ohne Eisen: kein Schmiedegang
            helper.assertTrue(Forging.start(player, anvil, InteractionHand.MAIN_HAND) < 0, "Ohne Eisen beginnt ein Schmiedegang");
            player.getInventory().add(new ItemStack(Items.IRON_INGOT, 2));
            int id = Forging.start(player, anvil, InteractionHand.MAIN_HAND);
            helper.assertTrue(id > 0, "Der Schmiedegang beginnt nicht");
            helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 1, "Das Eisen liegt nicht gleich im Feuer");
            // zweimal geklickt, ehe das Fenster aufging: derselbe Gang, kein zweites Eisen
            helper.assertTrue(Forging.start(player, anvil, InteractionHand.MAIN_HAND) == id && player.getInventory().countItem(Items.IRON_INGOT) == 1,
                    "Ein Doppelklick kostet zweimal");
            long t = level.getGameTime() + 100;
            int[] strikes = {ForgeRhythm.PERFECT, ForgeRhythm.PERFECT, ForgeRhythm.GOOD, ForgeRhythm.PERFECT, ForgeRhythm.PERFECT};
            ForgeQuality result = null;
            for (int i = 0; i < strikes.length; i++) {
                result = Forging.strike(player, id, i, strikes[i], t + i * 10L);
            }
            helper.assertTrue(result == ForgeQuality.MASTER, "Neun Punkte ergeben nicht meisterhaft: " + result);
            helper.assertTrue(ForgeQuality.of(player.getMainHandItem()) == ForgeQuality.MASTER, "Das Schwert in der Hand ist nicht geschmiedet");
            helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 1, "Der Schmiedegang kostet nicht genau ein Eisen");
            // zu schnell geschlagen: zählt nicht (nur der erste Schlag)
            id = Forging.start(player, anvil, InteractionHand.MAIN_HAND);
            long begun = level.getGameTime();
            for (int i = 0; i < ForgeRhythm.STRIKES; i++) {
                result = Forging.strike(player, id, i, ForgeRhythm.PERFECT, begun + i);
            }
            helper.assertTrue(result != null && result.ordinal() < ForgeQuality.MASTER.ordinal(), "Zu schnelle Schläge zählen: " + result);
            helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 0, "Der zweite Schmiedegang kostet kein Eisen");
            // abgebrochen: Das Eisen ist verloren (seit 1.1.2)
            player.getInventory().add(new ItemStack(Items.IRON_INGOT));
            id = Forging.start(player, anvil, InteractionHand.MAIN_HAND);
            Forging.strike(player, id, 0, ForgeRhythm.PERFECT, t + 400);
            Forging.strike(player, id, 1, -1, t + 410);
            helper.assertTrue(Forging.strike(player, id, 1, ForgeRhythm.PERFECT, t + 420) == null, "Der abgebrochene Gang geht weiter");
            helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 0, "Der abgebrochene Gang kostet kein Eisen");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        var recipes = level.getServer().getRecipeManager().recipeMap();
        helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id("smithing_anvil"))) != null, "Rezept fehlt: smithing_anvil");
        helper.succeed();
    }
}
