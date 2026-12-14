package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.hero.HeroCraft;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkills;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import io.github.sirschrolli.kingdomsatwar.magic.Spell;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeRhythm;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Talentbaums (3.6.2, seit 3.8.0 das ganze Levelsystem): der Bau des Baums (jeder Knoten hat einen Vorgänger in seinem Ast,
 * keiner steht auf dem Platz eines anderen), seine Regeln (tiefer geht es erst mit genug Punkten im Vorgänger und – für die stärkeren
 * Knoten – auf einer höheren Stufe, kein Knoten fasst mehr als sein Höchstwert, Neuverteilen gibt alle Punkte frei) und was die neuen
 * Knoten bewirken – Werte, Zauber, Runen, Händler, Amboss, Dungeons, Essen, Blutrausch und Förster.
 */
final class TalentGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHAPE =
            ModGameTests.TEST_FUNCTIONS.register("tree_shape", () -> TalentGameTests::shape);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RULES =
            ModGameTests.TEST_FUNCTIONS.register("tree_rules", () -> TalentGameTests::rules);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NODES =
            ModGameTests.TEST_FUNCTIONS.register("tree_nodes", () -> TalentGameTests::nodes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLESSING =
            ModGameTests.TEST_FUNCTIONS.register("tree_blessing", () -> TalentGameTests::blessing);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOODLUST =
            ModGameTests.TEST_FUNCTIONS.register("tree_bloodlust", () -> TalentGameTests::bloodlust);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HIDDEN =
            ModGameTests.TEST_FUNCTIONS.register("tree_hidden", () -> TalentGameTests::hidden);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEALS =
            ModGameTests.TEST_FUNCTIONS.register("tree_seals", () -> TalentGameTests::seals);

    private TalentGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SHAPE, RULES, NODES, BLESSING, BLOODLUST, HIDDEN, SEALS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        HeroLevel.set(player, HeroLevel.Hero.NONE);
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /**
     * Der Bau: Jeder Ast beginnt mit genau einem Knoten ohne Vorgänger, jeder andere hat einen Vorgänger im selben Ast, der eine Stufe
     * näher an der Mitte steht, in derselben Spalte (oder am Anfang des Asts), die geforderten Punkte überhaupt fassen kann und sich
     * nicht später öffnet als er; kein Knoten steht auf dem Platz eines anderen; die Talente stecken als Grundknoten (in ihrer
     * Reihenfolge), Meisterschaft und Großmeisterschaft im Baum; die Fähigkeiten, das Streicheln und das Licht der Unsterblichkeit sind
     * Knoten, die sich erst auf einer höheren Stufe öffnen.
     */
    private static void shape(GameTestHelper helper) {
        Set<String> places = new HashSet<>();
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            int roots = 0;
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() == branch && skill.parent() == null) {
                    roots++;
                }
            }
            helper.assertValueEqual(roots, 1, "Anfänge im Ast " + branch);
        }
        for (HeroSkill skill : HeroSkill.values()) {
            HeroSkill parent = skill.parent();
            helper.assertTrue(skill.depth() >= 1 && skill.depth() <= 7 && skill.side() >= -1 && skill.side() <= 1, skill + " steht außerhalb des Baums");
            helper.assertTrue(skill.level() >= 1 && skill.level() < HeroLevel.MAX_LEVEL, skill + " öffnet sich nie");
            if (parent == null) {
                helper.assertTrue(skill.depth() == 1 && skill.side() == 0 && skill.level() == 1, skill + ": ein Anfang steht nicht unten in der Mitte seines Asts");
            } else {
                helper.assertTrue(parent.branch() == skill.branch(), skill + " hängt an einem anderen Ast");
                helper.assertTrue(skill.depth() == parent.depth() + 1, skill + " steht nicht eine Stufe über seinem Vorgänger");
                helper.assertTrue(parent.side() == skill.side() || parent.parent() == null, skill + " steht nicht über seinem Vorgänger");
                helper.assertTrue(skill.need() > 0 && skill.need() <= parent.max(), skill + " braucht mehr, als " + parent + " fasst");
                helper.assertTrue(skill.level() >= parent.level(), skill + " öffnet sich vor seinem Vorgänger");
                helper.assertTrue(skill.ordinal() > parent.ordinal(), skill + " steht in der Reihenfolge vor seinem Vorgänger");
            }
            helper.assertTrue(skill.max() > 0, skill + " fasst nichts");
            helper.assertTrue(places.add(skill.branch() + "/" + skill.depth() + "/" + skill.side()), skill + " steht auf dem Platz eines anderen");
        }
        // ein Baum: aus der Mitte vier Wege in die vier Richtungen, jeder mit zwei oder drei Ästen auf eigenen Bahnen
        Set<String> directions = new HashSet<>();
        int branches = 0;
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            helper.assertTrue(Math.abs(arm.dx()) + Math.abs(arm.dy()) == 1 && directions.add(arm.dx() + "/" + arm.dy()), "Richtung von " + arm);
            List<HeroSkill.Branch> lanes = arm.branches();
            helper.assertTrue(lanes.size() >= 2 && lanes.size() <= 3, arm + " hat " + lanes.size() + " Äste");
            for (int i = 0; i < lanes.size(); i++) {
                helper.assertValueEqual(lanes.get(i).lane(), i, "Bahn von " + lanes.get(i));
            }
            branches += lanes.size();
        }
        helper.assertValueEqual(branches, HeroSkill.Branch.values().length, "Äste an den Wegen");
        for (HeroLevel.Talent talent : HeroLevel.Talent.values()) {
            HeroSkill base = HeroSkill.base(talent);
            HeroSkill mastery = HeroSkill.mastery(talent);
            HeroSkill grand = HeroSkill.grand(talent);
            helper.assertTrue(base.talent() == talent && !base.mastery() && !base.grand() && base.max() == HeroLevel.MASTERY, "Grundknoten von " + talent);
            helper.assertTrue(mastery.talent() == talent && mastery.mastery() && mastery.parent() == base && mastery.need() == base.max()
                    && mastery.max() == HeroLevel.GRAND - HeroLevel.MASTERY, "Meisterschaft von " + talent);
            helper.assertTrue(grand.talent() == talent && grand.grand() && grand.branch() == base.branch() && grand.level() > 1
                    && base.max() + mastery.max() + grand.max() == HeroLevel.MAX_TALENT, "Großmeisterschaft von " + talent);
        }
        // was bis 3.7 die Stufe von selbst brachte, steckt jetzt im Baum – und öffnet sich erst später
        for (io.github.sirschrolli.kingdomsatwar.hero.HeroAbility ability : io.github.sirschrolli.kingdomsatwar.hero.HeroAbility.values()) {
            helper.assertTrue(ability.skill().ability() == ability && ability.skill().level() > 1, "Knoten der Fähigkeit " + ability);
        }
        helper.assertTrue(HeroSkill.PAT.level() == 100 && HeroSkill.PAT.max() == 1, "Streicheln ab Stufe 100");
        helper.assertTrue(HeroSkill.IMMORTAL.level() == 500, "Licht der Unsterblichkeit ab Stufe 500");
        for (HeroSkill might : List.of(HeroSkill.HERO_HEART, HeroSkill.HERO_MIGHT, HeroSkill.HERO_HIDE, HeroSkill.HERO_SPIRIT)) {
            helper.assertTrue(might.level() > 1 && might.max() >= 28, "Heldenkraft im Baum: " + might);
        }
        helper.succeed();
    }

    /**
     * Die Regeln: Zähigkeit öffnet sich erst mit zehn Punkten Lebenskraft (vorher kein Punkt), die Meisterschaft erst mit vollem
     * Grundknoten, kein Knoten nimmt mehr als seinen Höchstwert; Neuverteilen (mit Geld) gibt alle Punkte zurück.
     */
    private static void rules(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(200), List.of(), 0));
            helper.assertTrue("locked".equals(HeroLevel.blocked(HeroLevel.of(player), HeroSkill.TOUGHNESS)), "Zähigkeit ist ohne Lebenskraft offen");
            helper.assertTrue(!HeroLevel.spend(player, HeroSkill.TOUGHNESS), "Punkt in die verschlossene Zähigkeit");
            for (int i = 0; i < 9; i++) {
                helper.assertTrue(HeroLevel.spend(player, HeroSkill.VITALITY), "Punkt " + (i + 1) + " in die Lebenskraft");
            }
            helper.assertTrue(!HeroLevel.spend(player, HeroSkill.TOUGHNESS), "Zähigkeit ist mit neun Punkten Lebenskraft schon offen");
            helper.assertTrue(HeroLevel.spend(player, HeroSkill.VITALITY) && HeroLevel.spend(player, HeroSkill.TOUGHNESS),
                    "Zähigkeit öffnet sich nicht mit zehn Punkten Lebenskraft");
            helper.assertTrue(!HeroLevel.spend(player, HeroSkill.VITALITY_MASTERY), "Meisterschaft vor vollem Grundknoten");
            while (HeroLevel.spend(player, HeroSkill.VITALITY)) {
                // bis die Lebenskraft voll ist
            }
            HeroLevel.Hero hero = HeroLevel.of(player);
            helper.assertValueEqual(hero.rank(HeroSkill.VITALITY), HeroSkill.VITALITY.max(), "Lebenskraft voll");
            helper.assertTrue("full".equals(HeroLevel.blocked(hero, HeroSkill.VITALITY)), "Der volle Knoten nimmt noch Punkte");
            helper.assertTrue(HeroLevel.spend(player, HeroSkill.VITALITY_MASTERY), "Meisterschaft mit vollem Grundknoten");
            helper.assertValueEqual(HeroLevel.of(player).points(HeroLevel.Talent.VITALITY), HeroSkill.VITALITY.max() + 1,
                    "Die Lebenskraft zählt Grundknoten und Meisterschaft zusammen");
            // Standhaft hängt an der Meisterschaft der Lebenskraft (fünf Punkte)
            helper.assertTrue(!HeroLevel.spend(player, HeroSkill.STEADFAST), "Standhaft vor fünf Punkten Meisterschaft");
            for (int i = 0; i < 4; i++) {
                HeroLevel.spend(player, HeroSkill.VITALITY_MASTERY);
            }
            helper.assertTrue(HeroLevel.spend(player, HeroSkill.STEADFAST), "Standhaft öffnet sich nicht");
            // Runenkunde fasst nur drei
            for (int i = 0; i < 10; i++) {
                HeroLevel.spend(player, HeroSkill.ARCANA);
            }
            for (int i = 0; i < 5; i++) {
                HeroLevel.spend(player, HeroSkill.MANA_FLOW);
            }
            int lore = 0;
            while (HeroLevel.spend(player, HeroSkill.RUNE_LORE)) {
                lore++;
            }
            helper.assertValueEqual(lore, HeroSkill.RUNE_LORE.max(), "Punkte in der Runenkunde");
            // verteilt und frei ergeben alle Punkte der Stufe
            hero = HeroLevel.of(player);
            helper.assertValueEqual(hero.spent() + hero.unspent(), HeroLevel.pointsFor(200), "Verteilt und frei ergeben nicht alle Punkte");
            helper.assertTrue(hero.valid(), "Der Baum ist nach dem Verteilen nicht in Ordnung");
            // neu verteilen (die Kosten zahlt der Spieler im Kreativmodus nicht – hier mit Geld)
            player.getInventory().add(new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.GOLD_COIN.get(), 9));
            helper.assertTrue(HeroLevel.reset(player), "Neu verteilen geht nicht");
            hero = HeroLevel.of(player);
            helper.assertTrue(hero.spent() == 0 && !hero.unlocked(HeroSkill.TOUGHNESS), "Nach dem Neuverteilen ist der Baum nicht leer: " + hero);
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Die neuen Knoten: Standhaft, Leichtfuß und Seefahrer heben Werte; Manafluss macht Zauber billiger, Runenkunde die Rune (nie
     * unter zwei Stufen), Feilschen die Händler; Schmiedekunst macht die Zonen breiter (ein Schlag knapp neben der Zone sitzt dann),
     * Meisterschmied, Wuchtschlag und Segensglück geben ihre Aussichten; Kochkunst sättigt länger; der Förster kennt die Setzlinge.
     */
    private static void nodes(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            double knock = player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            double fall = player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER);
            double oxygen = player.getAttributeValue(Attributes.OXYGEN_BONUS);
            int fullCost = Mana.cost(Spell.FIRE, 1, 0.0f);
            helper.assertValueEqual(Mana.cost(player, Spell.FIRE, 1, 0.0f), fullCost, "Zauber ohne Manafluss");
            helper.assertValueEqual(RuneForgeMenu.cost(player), RuneForgeMenu.COST, "Rune ohne Runenkunde");
            HeroLevel.Hero hero = HeroLevel.Hero.withTalents(HeroLevel.total(500), List.of(), 0)
                    .with(HeroSkill.STEADFAST, 10).with(HeroSkill.FEATHERFALL, 10).with(HeroSkill.SEAFARER, 3).with(HeroSkill.MANA_FLOW, 10)
                    .with(HeroSkill.RUNE_LORE, 3).with(HeroSkill.HAGGLER, 10).with(HeroSkill.SMITHING, 10).with(HeroSkill.MASTER_SMITH, 10)
                    .with(HeroSkill.CRITICAL, 10).with(HeroSkill.BLESSED, 10).with(HeroSkill.COOKING, 10).with(HeroSkill.FORESTER, 10)
                    .with(HeroSkill.EXECUTIONER, 5).with(HeroSkill.WELLSPRING, 10).with(HeroSkill.TREASURE_HUNTER, 10)
                    .with(HeroSkill.TREASURE_ANGLER, 5).with(HeroSkill.CARPENTER, 10).with(HeroSkill.HERDER, 10);
            HeroLevel.set(player, hero);
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - (knock + 0.4)) < 1.0e-6, "Standhaft: "
                    + player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) - fall * 0.5) < 1.0e-6, "Leichtfuß: "
                    + player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER));
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.OXYGEN_BONUS) - (oxygen + 3.0)) < 1.0e-6, "Seefahrer");
            helper.assertValueEqual(Mana.cost(player, Spell.FIRE, 1, 0.0f), Math.round(fullCost * 0.8f), "Manafluss: ein Fünftel billiger");
            helper.assertValueEqual(RuneForgeMenu.cost(player), RuneForgeMenu.MIN_COST, "Runenkunde: zwei Stufen");
            helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading.haggle(player), 15, "Feilschen: 15 %");
            float widen = ForgeRhythm.widen(player);
            helper.assertTrue(Math.abs(widen - 1.3f) < 1.0e-5f, "Schmiedekunst: " + widen);
            float edge = 0.5f + ForgeRhythm.goodHalf(0) * 1.2f;
            helper.assertTrue(ForgeRhythm.rating(edge, 0.5f, 0) == ForgeRhythm.MISS && ForgeRhythm.rating(edge, 0.5f, 0, widen) == ForgeRhythm.GOOD,
                    "Die breitere Zone fängt den Schlag knapp daneben nicht");
            helper.assertTrue(Math.abs(HeroSkills.masterSmith(player) - 0.2f) < 1.0e-5f && Math.abs(HeroSkills.critChance(player) - 0.15f) < 1.0e-5f
                    && Math.abs(HeroSkills.blessing(player) - 0.2f) < 1.0e-5f && Math.abs(HeroSkills.redraw(player) - 0.4f) < 1.0e-5f
                    && Math.abs(HeroSkills.forester(player) - 0.3f) < 1.0e-5f && Math.abs(HeroSkills.execution(player) - 0.2f) < 1.0e-5f
                    && Math.abs(HeroSkills.wellspring(player) - 0.3f) < 1.0e-5f && Math.abs(HeroSkills.treasure(player) - 0.3f) < 1.0e-5f
                    && Math.abs(HeroSkills.herder(player) - 0.4f) < 1.0e-5f, "Aussichten der Knoten");
            helper.assertTrue(Math.abs(HeroLevel.fishingLuck(player) - 0.75f) < 1.0e-5f, "Schatzangler: " + HeroLevel.fishingLuck(player));
            // Zimmermann: vier Bretter geraten zu sechs
            player.getInventory().clearContent();
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent(player,
                    new ItemStack(Items.OAK_PLANKS, 4), new net.minecraft.world.SimpleContainer(9)));
            helper.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 2, "Zimmermann: Bretter mehr");
            // Kochkunst: ein Steak sättigt die Hälfte länger
            ItemStack steak = new ItemStack(Items.COOKED_BEEF);
            FoodProperties food = steak.get(DataComponents.FOOD);
            helper.assertTrue(food != null, "Das Steak sättigt nicht");
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(0.0f);
            player.getFoodData().eat(food);
            float before = player.getFoodData().getSaturationLevel();
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, steak, 0, ItemStack.EMPTY));
            float after = player.getFoodData().getSaturationLevel();
            helper.assertTrue(Math.abs(after - Math.min(20.0f, before + food.saturation() * 0.5f)) < 1.0e-4f, "Kochkunst: " + before + " → " + after);
            // Förster: der Setzling zum Stamm
            helper.assertTrue(HeroCraft.sapling(Blocks.OAK_LOG.defaultBlockState()) == Items.OAK_SAPLING
                    && HeroCraft.sapling(Blocks.STRIPPED_BIRCH_LOG.defaultBlockState()) == Items.BIRCH_SAPLING
                    && HeroCraft.sapling(Blocks.MANGROVE_LOG.defaultBlockState()) == Items.MANGROVE_PROPAGULE
                    && HeroCraft.sapling(Blocks.CRIMSON_STEM.defaultBlockState()) == Items.CRIMSON_FUNGUS
                    && HeroCraft.sapling(Blocks.STONE.defaultBlockState()) == null, "Der Förster kennt die Setzlinge nicht");
            // ohne Knoten ist alles wieder wie zuvor
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - knock) < 1.0e-6
                    && Math.abs(player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) - fall) < 1.0e-6, "Die Werte bleiben nach dem Zurücksetzen");
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Segensglück: Ohne bleibt der Wurf eines Dungeons, wie er war; mit ganzem Glück wird jeder Fluch ein Segen; mit zehn Punkten
     * (20 %) gibt es deutlich öfter einen Segen als ohne (sonst einer von vier).
     */
    private static void blessing(GameTestHelper helper) {
        int plain = 0;
        int lucky = 0;
        int seeds = 4000;
        for (int n = 0; n < seeds; n++) {
            long seed = n * 7919L + 13L;
            DungeonBane old = DungeonBane.roll(seed, false, DungeonTheme.CRYPT);
            helper.assertTrue(DungeonBane.roll(seed, false, DungeonTheme.CRYPT, 0.0f) == old, "Ohne Segensglück ändert sich der Wurf");
            helper.assertTrue(!DungeonBane.roll(seed, false, DungeonTheme.CRYPT, 1.0f).curse(), "Volles Segensglück gibt noch Flüche");
            if (!old.curse()) {
                plain++;
                helper.assertTrue(DungeonBane.roll(seed, false, DungeonTheme.CRYPT, 0.2f) == old, "Ein Segen wird durch Glück ein anderer");
            }
            if (!DungeonBane.roll(seed, false, DungeonTheme.CRYPT, 0.2f).curse()) {
                lucky++;
            }
        }
        float base = plain / (float) seeds;
        float blessed = lucky / (float) seeds;
        helper.assertTrue(base > 0.2f && base < 0.3f, "Ohne Glück einer von vier: " + base);
        helper.assertTrue(blessed > 0.35f && blessed < 0.45f, "Mit zehn Punkten Segensglück: " + blessed);
        helper.succeed();
    }

    /**
     * Der verborgene Baum (3.7.2): Zu sehen sind am Anfang nur die Anfänge der Äste; ein Knoten zeigt sich erst, wenn der davor genug
     * Punkte hat (mit einem Punkt weniger bleibt er verborgen), und nach dem Neuverteilen ist wieder alles dahinter verborgen.
     */
    private static void hidden(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(300), List.of(), 0));
            HeroLevel.Hero fresh = HeroLevel.of(player);
            for (HeroSkill skill : HeroSkill.values()) {
                helper.assertValueEqual(fresh.revealed(skill), skill.parent() == null, "zu Beginn sichtbar: " + skill);
            }
            // Zähigkeit zeigt sich mit zehn Punkten Lebenskraft – mit neun noch nicht
            for (int i = 0; i < HeroSkill.TOUGHNESS.need() - 1; i++) {
                HeroLevel.spend(player, HeroSkill.VITALITY);
            }
            helper.assertTrue(!HeroLevel.of(player).revealed(HeroSkill.TOUGHNESS), "Zähigkeit zeigt sich zu früh");
            HeroLevel.spend(player, HeroSkill.VITALITY);
            helper.assertTrue(HeroLevel.of(player).revealed(HeroSkill.TOUGHNESS), "Zähigkeit zeigt sich nicht");
            helper.assertTrue(!HeroLevel.of(player).revealed(HeroSkill.VITALITY_MASTERY), "die Meisterschaft zeigt sich vor vollem Grundknoten");
            // was sich zeigt, kann einen Punkt nehmen; was verborgen ist, nicht
            for (HeroSkill skill : HeroSkill.values()) {
                HeroLevel.Hero hero = HeroLevel.of(player);
                if (!hero.revealed(skill)) {
                    helper.assertTrue("locked".equals(HeroLevel.blocked(hero, skill)), "ein verborgener Knoten nimmt Punkte: " + skill);
                }
            }
            player.getInventory().add(new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.GOLD_COIN.get(), 9));
            helper.assertTrue(HeroLevel.reset(player), "Neu verteilen geht nicht");
            HeroLevel.Hero again = HeroLevel.of(player);
            helper.assertTrue(!again.revealed(HeroSkill.TOUGHNESS), "nach dem Neuverteilen ist die Zähigkeit noch zu sehen");
        } finally {
            leave(helper, player);
        }
        helper.succeed();
    }

    /**
     * Die Siegel (3.8.0): Hat der Knoten davor genug Punkte, sieht man den nächsten – öffnet er sich erst auf einer höheren Stufe, ist er
     * versiegelt: Er nimmt keinen Punkt („level“), bis der Held die Stufe erreicht; dann geht es. Beim Aufstieg nennt der Chat, was sich
     * öffnet (nur, was der Held schon sieht).
     */
    private static void seals(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroSkill skin = HeroSkill.IRON_SKIN;
            HeroLevel.set(player, HeroLevel.Hero.withTalents(HeroLevel.total(skin.level() - 1), List.of(0, skin.need()), 0));
            HeroLevel.Hero hero = HeroLevel.of(player);
            helper.assertTrue(hero.revealed(skin) && hero.reached(skin) && !hero.unlocked(skin), "Die Eiserne Haut ist nicht versiegelt");
            helper.assertValueEqual(HeroLevel.blocked(hero, skin), "level", "Warum die Eiserne Haut keinen Punkt nimmt");
            helper.assertTrue(!HeroLevel.spend(player, skin), "Punkt in die versiegelte Eiserne Haut");
            // der Aufstieg auf die Stufe: das Siegel fällt
            HeroLevel.award(player, HeroLevel.total(skin.level()) - hero.experience());
            hero = HeroLevel.of(player);
            helper.assertTrue(hero.level() == skin.level() && hero.unlocked(skin) && HeroLevel.blocked(hero, skin) == null,
                    "Das Siegel fällt nicht auf Stufe " + skin.level());
            helper.assertTrue(HeroLevel.spend(player, skin), "Punkt in die Eiserne Haut auf ihrer Stufe");
            // ein Knoten, dessen Vorgänger zu wenige Punkte hat, ist verschlossen – gleich welche Stufe
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(HeroLevel.MAX_LEVEL), List.of(), 0));
            helper.assertValueEqual(HeroLevel.blocked(HeroLevel.of(player), HeroSkill.BERSERKER), "locked", "Der Berserker ohne Drachentöter");
            // alle Knoten zusammen fassen mehr Punkte, als der ganze Heldenweg hergibt
            helper.assertTrue(HeroSkill.capacity() > HeroLevel.pointsFor(HeroLevel.MAX_LEVEL), "Mit allen Punkten ist der Baum voll");
        } finally {
            leave(helper, player);
        }
        helper.succeed();
    }

    /** Blutrausch: Wer ein Monster erschlägt, heilt je Punkt einen Lebenspunkt; ohne Knoten nicht. */
    private static void bloodlust(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            player.setHealth(10.0f);
            var first = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(2, 1, 2));
            first.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            helper.assertTrue(Math.abs(player.getHealth() - 10.0f) < 1.0e-4f, "Ohne Blutrausch heilt der Sieg: " + player.getHealth());
            HeroLevel.set(player, HeroLevel.Hero.withTalents(HeroLevel.total(300), List.of(20), 0).with(HeroSkill.CRITICAL, 5)
                    .with(HeroSkill.BLOODLUST, 5));
            player.setHealth(10.0f);
            var second = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 2));
            second.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            helper.assertTrue(Math.abs(player.getHealth() - 15.0f) < 1.0e-4f, "Blutrausch mit fünf Punkten: " + player.getHealth());
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }
}
