package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.hero.HeroCraft;
import io.github.sirschrolli.kingdomsatwar.hero.HeroCrowns;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkills;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import io.github.sirschrolli.kingdomsatwar.magic.Spell;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeRhythm;
import java.util.EnumSet;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Talentbaums (3.6.2, seit 3.8.0 das ganze Levelsystem, seit 3.9.0 riesig): der Bau des Baums (acht Wege mit ihren Stämmen,
 * zwanzig Äste fächerförmig daran, jeder mit seiner Krone ganz außen; jeder Knoten hat einen Vorgänger, keiner steht auf dem Platz
 * eines anderen), seine Regeln (tiefer geht es erst mit genug Punkten im Vorgänger und – für die stärkeren Knoten – auf einer höheren
 * Stufe, kein Knoten fasst mehr als sein Höchstwert, Neuverteilen gibt alle Punkte frei) und was die Knoten bewirken – Werte, Zauber,
 * Runen, Händler, Amboss, Dungeons, Essen, Blutrausch und Förster, die kleinen Knoten, die Knoten der Lage und die Kronen.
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
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SMALL =
            ModGameTests.TEST_FUNCTIONS.register("tree_small", () -> TalentGameTests::small);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITUATIONS =
            ModGameTests.TEST_FUNCTIONS.register("tree_situations", () -> TalentGameTests::situations);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROWNS =
            ModGameTests.TEST_FUNCTIONS.register("tree_crowns", () -> TalentGameTests::crowns);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VEIN =
            ModGameTests.TEST_FUNCTIONS.register("tree_vein", () -> TalentGameTests::vein);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROWNED =
            ModGameTests.TEST_FUNCTIONS.register("tree_crowned", () -> TalentGameTests::crowned);

    private TalentGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SHAPE, RULES, NODES, BLESSING, BLOODLUST, HIDDEN, SEALS, SMALL, SITUATIONS, CROWNS, VEIN, CROWNED)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        HeroLevel.set(player, HeroLevel.Hero.NONE);
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** Wie viele Spalten ein Knoten auf dieser Stufe seines Asts haben darf (Mitte 0; ±1, weiter außen ±2 – der Anfang nur 0). */
    private static int columns(HeroSkill skill) {
        if (skill.branch().trunk() || skill.depth() == 1) {
            return 0;
        }
        // die Kleinode (seit 1.0 Beta 4) dürfen schon auf Stufe 6 in die zweite Spalte – am Ende ihres Strangs ist dort Platz
        return skill.depth() <= 6 && !skill.jewel() ? 1 : 2;
    }

    /**
     * Der Bau (seit 3.9.0): Nur die acht Stämme beginnen an der Mitte (ohne Vorgänger, drei Knoten lang); jeder Ast beginnt mit genau
     * einem Knoten, der am Ende des Stamms seines Wegs hängt; jeder andere Knoten hat einen Vorgänger im selben Ast, der näher an der
     * Mitte steht und höchstens eine Spalte daneben, die geforderten Punkte überhaupt fassen kann und sich nicht später öffnet als er;
     * kein Knoten steht auf dem Platz eines anderen. Acht Wege in acht Richtungen, je zwei oder drei Äste im Fächer, zwanzig Äste mit je
     * einer Krone ganz außen (ein Punkt, erst ab Stufe 300). Die Talente stecken als Grundknoten, Meisterschaft und Großmeisterschaft im
     * Baum; die Fähigkeiten, das Streicheln und das Licht der Unsterblichkeit sind Knoten, die sich erst auf einer höheren Stufe öffnen.
     */
    private static void shape(GameTestHelper helper) {
        Set<String> places = new HashSet<>();
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            int starts = 0;
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() == branch && skill.depth() == 1) {
                    starts++;
                }
            }
            helper.assertValueEqual(starts, 1, "Anfänge im Ast " + branch);
        }
        for (HeroSkill skill : HeroSkill.values()) {
            HeroSkill parent = skill.parent();
            HeroSkill.Branch branch = skill.branch();
            if (skill.legend()) {
                // die Legende (seit 1.0 Beta 7): in der Mitte (Stufe 0), ohne Vorgänger, ab Stufe 800, 200 Punkte – die einzige
                helper.assertTrue(skill == HeroSkill.LEGEND && parent == null && skill.depth() == 0 && skill.side() == 0 && skill.level() == 800
                        && skill.max() == 200 && branch.trunk(), "Legende: " + skill);
                helper.assertTrue(places.add("legend"), "zwei Legenden");
                continue;
            }
            helper.assertTrue(skill.depth() >= 1 && skill.depth() <= (branch.trunk() ? 3 : 10) && Math.abs(skill.side()) <= columns(skill),
                    skill + " steht außerhalb des Baums");
            helper.assertTrue(skill.level() >= 1 && skill.level() < HeroLevel.MAX_LEVEL, skill + " öffnet sich nie");
            if (parent == null) {
                helper.assertTrue(branch.trunk() && skill.depth() == 1 && skill.level() == 1, skill + ": nur die Stämme beginnen an der Mitte");
            } else {
                if (skill.depth() == 1 && !branch.trunk()) {
                    helper.assertTrue(parent.branch() == branch.arm().trunk() && parent.depth() == 3, skill + " hängt nicht am Ende des Stamms");
                } else {
                    helper.assertTrue(parent.branch() == branch, skill + " hängt an einem anderen Ast");
                    helper.assertTrue(skill.depth() > parent.depth(), skill + " steht nicht weiter draußen als sein Vorgänger");
                    helper.assertTrue(Math.abs(skill.side() - parent.side()) <= 1, skill + " springt über mehr als eine Spalte");
                }
                helper.assertTrue(skill.need() > 0 && skill.need() <= parent.max(), skill + " braucht mehr, als " + parent + " fasst");
                helper.assertTrue(skill.level() >= parent.level(), skill + " öffnet sich vor seinem Vorgänger");
                helper.assertTrue(skill.ordinal() > parent.ordinal(), skill + " steht in der Reihenfolge vor seinem Vorgänger");
            }
            helper.assertTrue(skill.max() > 0, skill + " fasst nichts");
            helper.assertTrue(places.add(branch + "/" + skill.depth() + "/" + skill.side()), skill + " steht auf dem Platz eines anderen");
            helper.assertTrue(!(skill.small() && skill.situation() != null), skill + " ist klein und eine Lage zugleich");
        }
        // acht Wege in acht Richtungen (je 45 Grad), jeder mit seinem Stamm und zwei oder drei Ästen im Fächer, jeder Ast mit seiner Krone
        Set<Integer> angles = new HashSet<>();
        int branches = 0;
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            helper.assertTrue(Math.floorMod(arm.angle(), 45) == 0 && angles.add(Math.floorMod(arm.angle(), 360)), "Richtung von " + arm);
            helper.assertTrue(arm.trunk().trunk() && arm.trunk().arm() == arm && arm.trunk().reach() == 3, "Stamm von " + arm);
            List<HeroSkill.Branch> fan = arm.branches();
            helper.assertTrue(fan.size() >= 2 && fan.size() <= 3, arm + " hat " + fan.size() + " Äste");
            for (int i = 0; i < fan.size(); i++) {
                HeroSkill.Branch branch = fan.get(i);
                helper.assertTrue(Math.abs(branch.offset()) <= 27.0 && (i == 0 || branch.offset() >= fan.get(i - 1).offset() + 18.0),
                        "Fächer von " + arm + ": " + branch);
                HeroSkill crown = branch.crown();
                helper.assertTrue(crown != null && crown.max() == 1 && crown.depth() == branch.reach() && crown.side() == 0 && crown.level() >= 300,
                        "Krone von " + branch + ": " + crown);
                // jede Krone ist zu erreichen: ihr Ast fasst (ohne sie) mindestens die Punkte, die sie braucht
                int room = 0;
                for (HeroSkill skill : HeroSkill.values()) {
                    room += skill.branch() == branch && !skill.crown() ? skill.max() : 0;
                }
                helper.assertTrue(room >= HeroSkill.CROWN_POINTS, "Der Ast " + branch + " fasst zu wenig für seine Krone: " + room);
            }
            branches += fan.size();
        }
        helper.assertValueEqual(branches, 20, "Äste an den Wegen");
        helper.assertValueEqual(HeroSkill.crowns().size(), 20, "Kronen");
        // riesig: über dreihundert Knoten, die meisten klein, jeder Wert und jede Lage kommt vor
        Set<HeroSkill.Stat> stats = EnumSet.noneOf(HeroSkill.Stat.class);
        Set<HeroSkill.Situation> situations = EnumSet.noneOf(HeroSkill.Situation.class);
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.stat() != null) {
                stats.add(skill.stat());
            }
            if (skill.situation() != null) {
                situations.add(skill.situation());
            }
        }
        helper.assertTrue(HeroSkill.values().length >= 300, "Knoten im riesigen Baum: " + HeroSkill.values().length);
        helper.assertValueEqual(stats.size(), HeroSkill.Stat.values().length, "Werte der kleinen Knoten");
        helper.assertValueEqual(situations.size(), HeroSkill.Situation.values().length, "Lagen der Knoten");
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
     * Die Regeln: Die Äste öffnen sich erst am Ende des Stamms ihres Wegs; Zähigkeit erst mit zehn Punkten Lebenskraft (vorher kein
     * Punkt), die Meisterschaft erst mit vollem Grundknoten, kein Knoten nimmt mehr als seinen Höchstwert; Neuverteilen (mit Geld) gibt
     * alle Punkte zurück.
     */
    private static void rules(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            // (seit 1.0 Beta 7 öffnen sich die Meisterschaften erst ab Stufe 300)
            int level = HeroSkill.VITALITY_MASTERY.level();
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(level), List.of(), 0));
            helper.assertTrue("locked".equals(HeroLevel.blocked(HeroLevel.of(player), HeroSkill.TOUGHNESS)), "Zähigkeit ist ohne Lebenskraft offen");
            helper.assertTrue(!HeroLevel.spend(player, HeroSkill.VITALITY), "Lebenskraft vor dem Stamm des Kampfes");
            helper.assertTrue(!HeroLevel.spend(player, HeroSkill.COMBAT_2), "der Stamm überspringt seinen Anfang");
            for (HeroSkill trunk : List.of(HeroSkill.COMBAT_1, HeroSkill.COMBAT_2, HeroSkill.COMBAT_3)) {
                helper.assertTrue(HeroLevel.spend(player, trunk), "Punkt in den Stamm: " + trunk);
            }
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
            // Runenkunde fasst nur drei (die Zauberkunst hinter dem Stamm der Mystik)
            for (HeroSkill trunk : List.of(HeroSkill.MYSTIC_1, HeroSkill.MYSTIC_2, HeroSkill.MYSTIC_3)) {
                HeroLevel.spend(player, trunk);
            }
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
            helper.assertValueEqual(hero.spent() + hero.unspent(), HeroLevel.pointsFor(level), "Verteilt und frei ergeben nicht alle Punkte");
            helper.assertTrue(hero.valid(), "Der Baum ist nach dem Verteilen nicht in Ordnung");
            // neu verteilen (die Kosten zahlt der Spieler im Kreativmodus nicht – hier mit Geld)
            player.getInventory().add(new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.GOLD_COIN.get(), 9));
            helper.assertTrue(HeroLevel.reset(player), "Neu verteilen geht nicht");
            hero = HeroLevel.of(player);
            helper.assertTrue(hero.spent() == 0 && !hero.unlocked(HeroSkill.TOUGHNESS) && !hero.unlocked(HeroSkill.VITALITY),
                    "Nach dem Neuverteilen ist der Baum nicht leer: " + hero);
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
     * Der verborgene Baum (3.7.2): Zu sehen sind am Anfang nur die Anfänge der Stämme; ein Knoten zeigt sich erst, wenn der davor genug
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
            // der Stamm: jeder Punkt zeigt den nächsten Knoten, am Ende die Anfänge der Äste
            HeroLevel.spend(player, HeroSkill.COMBAT_1);
            helper.assertTrue(HeroLevel.of(player).revealed(HeroSkill.COMBAT_2) && !HeroLevel.of(player).revealed(HeroSkill.VITALITY),
                    "der Stamm zeigt sich nicht Schritt für Schritt");
            HeroLevel.spend(player, HeroSkill.COMBAT_2);
            HeroLevel.spend(player, HeroSkill.COMBAT_3);
            helper.assertTrue(HeroLevel.of(player).revealed(HeroSkill.VITALITY) && HeroLevel.of(player).revealed(HeroSkill.STRENGTH)
                    && HeroLevel.of(player).revealed(HeroSkill.AGILITY) && !HeroLevel.of(player).revealed(HeroSkill.ARCANA),
                    "am Ende des Stamms zeigen sich nicht genau die Äste seines Wegs");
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
            helper.assertTrue(!again.revealed(HeroSkill.TOUGHNESS) && !again.revealed(HeroSkill.VITALITY), "nach dem Neuverteilen ist noch etwas zu sehen");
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
            HeroLevel.set(player, HeroLevel.Hero.withTalents(HeroLevel.total(skin.level() - 1), List.of(0, skin.need()), 0)
                    .withTrunk(HeroSkill.Arm.COMBAT));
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

    // ------------------------------------------------------------------------------------------------ seit 3.9.0

    /**
     * Die kleinen Knoten (3.9.0): Schärfe, Ausdauer, Panzerung, Manaader, Glücksfall und Flinkheit heben ihre Werte um so viel, wie ihre
     * Punkte sagen (je Wert alle Knoten zusammen); ohne Punkte ist alles wie zuvor.
     */
    private static void small(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            double health = player.getAttributeValue(Attributes.MAX_HEALTH);
            double armor = player.getAttributeValue(Attributes.ARMOR);
            double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            double luck = player.getAttributeValue(Attributes.LUCK);
            float mana = Mana.maxFor(player);
            // der Stamm des Kampfes: Schärfe, Ausdauer, Schärfe; dazu die Anfänge der Stämme von Handwerk (bis Panzerung), Zauberklinge,
            // Natur und Jagd – je zwei Punkte
            HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(300), List.of(), 0).with(HeroSkill.COMBAT_1, 2).with(HeroSkill.COMBAT_2, 2)
                    .with(HeroSkill.COMBAT_3, 2).with(HeroSkill.CRAFT_1, 1).with(HeroSkill.CRAFT_2, 1).with(HeroSkill.CRAFT_3, 2)
                    .with(HeroSkill.SPELLBLADE_1, 2).with(HeroSkill.NATURE_1, 2).with(HeroSkill.HUNT_1, 2);
            HeroLevel.set(player, hero);
            helper.assertTrue(hero.valid(), "die kleinen Knoten stehen nicht in offenen Knoten");
            // Schärfe: Kampf 1 und 3 je 0,4 und Handwerk 2 (ein Punkt) 0,2
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (damage + 1.0)) < 1.0e-6, "Schärfe: "
                    + (player.getAttributeValue(Attributes.ATTACK_DAMAGE) - damage));
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MAX_HEALTH) - (health + 2.0)) < 1.0e-6, "Ausdauer");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ARMOR) - (armor + 1.0)) < 1.0e-6, "Panzerung");
            helper.assertTrue(Math.abs(Mana.maxFor(player) - (mana + 20.0f)) < 1.0e-3f, "Manaader");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.LUCK) - (luck + 0.4)) < 1.0e-6, "Glücksfall");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.02) < 1.0e-6, "Flinkheit");
            // je Wert zählen alle Knoten zusammen: ein Held mit vollen kleinen Knoten überall
            HeroLevel.Hero full = HeroLevel.Hero.NONE;
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.small()) {
                    full = full.with(skill, skill.max());
                }
            }
            for (HeroSkill.Stat stat : HeroSkill.Stat.values()) {
                double sum = 0.0;
                for (HeroSkill skill : HeroSkill.values()) {
                    if (skill.stat() == stat) {
                        sum += skill.max() * stat.perPoint();
                    }
                }
                helper.assertTrue(Math.abs(HeroLevel.stat(full, stat) - sum) < 1.0e-9 && sum > 0.0, "Summe der kleinen Knoten: " + stat);
            }
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - damage) < 1.0e-6
                    && Math.abs(player.getAttributeValue(Attributes.MAX_HEALTH) - health) < 1.0e-6
                    && Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1.0e-6, "die Werte bleiben ohne Knoten");
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Die Knoten der Lage (3.9.0): Erstschlag gilt gegen unverletzte Feinde, nicht gegen angeschlagene; Totenbann gegen Untote, nicht
     * gegen ein Schwein; Hinterhalt nur von hinten; der Fernschuss nicht mit Hieben. Mehrere Lagen zählen zusammen.
     */
    private static void situations(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(600), List.of(), 0).with(HeroSkill.W_FIRST, 5).with(HeroSkill.K_UNDEAD, 5)
                    .with(HeroSkill.J_BEHIND, 5).with(HeroSkill.R_FARSHOT, 5));
            Mob zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(2, 1, 4));
            Mob pig = helper.spawn(EntityTypes.PIG, new BlockPos(6, 1, 4));
            zombie.setNoAi(true);
            pig.setNoAi(true);
            var hit = level.damageSources().playerAttack(player);
            float first = HeroSkill.Situation.FIRST_STRIKE.perPoint() * 5;
            float undead = HeroSkill.Situation.UNDEAD.perPoint() * 5;
            float behind = HeroSkill.Situation.BEHIND.perPoint() * 5;
            // vor dem Zombie, der ihn ansieht: Erstschlag und Totenbann, kein Hinterhalt
            zombie.snapTo(zombie.getX(), zombie.getY(), zombie.getZ(), 0.0f, 0.0f);
            zombie.setYHeadRot(0.0f);
            zombie.setYBodyRot(0.0f);
            // das Schwein schaut zum Helden hin (nach Westen) – kein Hinterhalt
            pig.snapTo(pig.getX(), pig.getY(), pig.getZ(), 90.0f, 0.0f);
            pig.setYHeadRot(90.0f);
            pig.setYBodyRot(90.0f);
            player.snapTo(zombie.getX(), zombie.getY(), zombie.getZ() + 2.0, 180.0f, 0.0f);
            helper.assertTrue(Math.abs(HeroSkills.situational(player, zombie, hit) - (first + undead)) < 1.0e-5f, "Erstschlag und Totenbann: "
                    + HeroSkills.situational(player, zombie, hit));
            helper.assertTrue(Math.abs(HeroSkills.situational(player, pig, hit) - first) < 1.0e-5f, "gegen ein Schwein nur der Erstschlag: "
                    + HeroSkills.situational(player, pig, hit));
            // von hinten: dazu der Hinterhalt
            player.snapTo(zombie.getX(), zombie.getY(), zombie.getZ() - 2.0, 0.0f, 0.0f);
            helper.assertTrue(HeroSkills.holds(HeroSkill.Situation.BEHIND, player, zombie, hit), "Hinterhalt von hinten gilt nicht");
            helper.assertTrue(Math.abs(HeroSkills.situational(player, zombie, hit) - (first + undead + behind)) < 1.0e-5f, "von hinten: "
                    + HeroSkills.situational(player, zombie, hit));
            // angeschlagen: kein Erstschlag mehr; der Fernschuss nie mit Hieben
            zombie.setHealth(zombie.getMaxHealth() - 2.0f);
            helper.assertTrue(!HeroSkills.holds(HeroSkill.Situation.FIRST_STRIKE, player, zombie, hit), "Erstschlag gegen einen Angeschlagenen");
            helper.assertTrue(!HeroSkills.holds(HeroSkill.Situation.FAR_SHOT, player, zombie, hit), "Fernschuss mit einem Hieb");
            helper.assertTrue(Math.abs(HeroLevel.situation(HeroLevel.of(player), HeroSkill.Situation.UNDEAD) - undead) < 1.0e-6f, "Punkte im Totenbann");
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Die Kronen im Kampf (3.9.0): Dornenpanzer wirft einen Teil des Schadens zurück; Flammenklinge setzt in Brand und trifft Brennende
     * härter; die Blutspur lässt bluten; die Arkane Klinge trifft mit einem Hundertstel des Manas mehr; der Seelenquell macht Mana zu
     * Leben; das Festmahl stärkt; der Ewige Trank lässt Tränke doppelt so lange wirken; der Rudelführer stärkt die Gefährten.
     */
    private static void crowns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);   // (auf „Friedlich“ schmerzt kein Monster)
            player.connection.markClientLoaded();   // sonst ist der Spieler unverwundbar
            HeroLevel.Hero base = new HeroLevel.Hero(HeroLevel.total(800), List.of(), 0);
            // Dornenpanzer: der Zombie, der zuschlägt, trifft sich selbst
            HeroLevel.set(player, base.with(HeroSkill.THORN_ARMOR, 1));
            Mob zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(2, 1, 2));
            zombie.setNoAi(true);
            float zombieBefore = zombie.getHealth();
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().mobAttack(zombie), 10.0f);
            helper.assertTrue(zombie.getHealth() < zombieBefore - 1.0f, "Dornenpanzer: " + zombieBefore + " → " + zombie.getHealth());
            // Flammenklinge und Blutspur: ein Hieb setzt das Schwein in Brand und lässt es bluten
            HeroLevel.set(player, base.with(HeroSkill.FLAME_BLADE, 1).with(HeroSkill.BLOOD_TRAIL, 1));
            Mob pig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 2));
            pig.setNoAi(true);
            pig.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
            helper.assertTrue(pig.isOnFire() && pig.hasEffect(ModEffects.BLEEDING), "Flammenklinge und Blutspur: brennt " + pig.isOnFire()
                    + ", blutet " + pig.hasEffect(ModEffects.BLEEDING));
            // ein brennendes Schwein trifft die Flammenklinge härter (ohne Blutspur, damit nur das Feuer zählt)
            HeroLevel.set(player, base.with(HeroSkill.FLAME_BLADE, 1));
            Mob burning = helper.spawn(EntityTypes.PIG, new BlockPos(6, 1, 2));
            burning.setNoAi(true);
            burning.igniteForSeconds(5.0f);
            float health = burning.getHealth();
            burning.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
            helper.assertTrue(Math.abs(health - burning.getHealth() - 2.0f * (1.0f + HeroCrowns.FLAME_BONUS)) < 0.01f, "Flammenklinge gegen "
                    + "Brennende: " + (health - burning.getHealth()));
            // Arkane Klinge: ein Hundertstel des höchsten Manas mehr
            HeroLevel.set(player, base.with(HeroSkill.ARCANE_BLADE, 1));
            Mob arcane = helper.spawn(EntityTypes.PIG, new BlockPos(2, 1, 6));
            arcane.setNoAi(true);
            health = arcane.getHealth();
            arcane.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
            float expected = 2.0f + Mana.maxFor(player) * HeroCrowns.ARCANE_SHARE;
            helper.assertTrue(Math.abs(health - arcane.getHealth() - expected) < 0.01f, "Arkane Klinge: " + (health - arcane.getHealth()) + " statt "
                    + expected);
            // Seelenquell: unter einem Viertel der Lebenspunkte wird Mana zu Leben (bis zur Hälfte)
            HeroLevel.set(player, base.with(HeroSkill.SOUL_WELL, 1));
            player.setHealth(player.getMaxHealth());
            Mana.set(player, Mana.maxFor(player));
            float manaBefore = Mana.get(player);
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().generic(), player.getMaxHealth() - 4.0f);
            float healed = player.getMaxHealth() * 0.5f - 4.0f;
            helper.assertTrue(Math.abs(player.getHealth() - player.getMaxHealth() * 0.5f) < 0.01f
                    && Math.abs(manaBefore - Mana.get(player) - healed * HeroCrowns.SOUL_MANA) < 0.01f, "Seelenquell: Leben " + player.getHealth()
                    + ", Mana " + manaBefore + " → " + Mana.get(player));
            // Festmahl: eine Mahlzeit stärkt eine Minute lang
            HeroLevel.set(player, base.with(HeroSkill.FEAST, 1));
            player.removeAllEffects();
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, new ItemStack(Items.BREAD), 0, ItemStack.EMPTY));
            helper.assertTrue(player.getActiveEffects().stream().anyMatch(e -> e.getDuration() > HeroCrowns.FEAST_TICKS - 40
                    && e.getEffect().value().isBeneficial()), "Festmahl: " + player.getActiveEffects());
            // Ewiger Trank: der Trank wirkt doppelt so lange
            HeroLevel.set(player, base.with(HeroSkill.ETERNAL_DRAUGHT, 1));
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 3600, 0));
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS), 0,
                    new ItemStack(Items.GLASS_BOTTLE)));
            MobEffectInstance swift = player.getEffect(MobEffects.SPEED);
            helper.assertTrue(swift != null && swift.getDuration() >= 7000, "Ewiger Trank: " + swift);
            // Rudelführer: die Gefährten treffen härter und nehmen weniger
            HeroLevel.set(player, base.with(HeroSkill.PACK_LEADER, 1));
            helper.assertTrue(Math.abs(HeroSkills.packDamage(player) - HeroCrowns.PACK_DAMAGE) < 1.0e-6f
                    && Math.abs(HeroSkills.packArmor(player) - HeroCrowns.PACK_ARMOR) < 1.0e-6f, "Rudelführer");
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Erzader, Baumfäller und Große Ernte (3.9.0): Die Spitzhacke baut die ganze Ader ab (nicht das Erz einer anderen Art daneben, und
     * geduckt nur den einen Block); die Axt fällt einen ganzen Baum mit Laub, ein Haus aus Stämmen aber nicht; die Hacke erntet alles
     * Reife ringsum mit.
     */
    private static void vein(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(800), List.of(), 0).with(HeroSkill.ORE_VEIN, 1).with(HeroSkill.TIMBER, 1)
                    .with(HeroSkill.HARVEST, 1));
            // eine Ader aus fünf Eisenerzen, daneben ein Kohleerz
            for (int x = 2; x <= 6; x++) {
                helper.setBlock(x, 2, 3, Blocks.IRON_ORE);
            }
            helper.setBlock(7, 2, 3, Blocks.COAL_ORE);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 2, 3)));
            for (int x = 2; x <= 6; x++) {
                helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(x, 2, 3))).isAir(), "Erzader: das Erz bei x=" + x + " steht noch");
            }
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(7, 2, 3))).is(Blocks.COAL_ORE), "Erzader nimmt eine andere Art mit");
            // geduckt: nur der eine Block
            for (int x = 2; x <= 4; x++) {
                helper.setBlock(x, 2, 3, Blocks.IRON_ORE);
            }
            player.setPose(Pose.CROUCHING);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 2, 3)));
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(3, 2, 3))).is(Blocks.IRON_ORE), "geduckt baut die Erzader mit ab");
            player.setPose(Pose.STANDING);
            // ein Baum: fünf Stämme mit Laub – alles fällt
            for (int y = 1; y <= 5; y++) {
                helper.setBlock(3, y, 6, Blocks.OAK_LOG);
            }
            helper.setBlock(2, 5, 6, Blocks.OAK_LEAVES);
            helper.setBlock(4, 5, 6, Blocks.OAK_LEAVES);
            helper.setBlock(3, 6, 6, Blocks.OAK_LEAVES);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 1, 6)));
            for (int y = 1; y <= 5; y++) {
                helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(3, y, 6))).isAir(), "Baumfäller: der Stamm bei y=" + y + " steht noch");
            }
            // ein Haus aus Stämmen (ohne Laub): nur der eine
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(7, y, 6, Blocks.OAK_LOG);
            }
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(7, 1, 6)));
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(7, 2, 6))).is(Blocks.OAK_LOG), "Baumfäller fällt ein Haus");
            // Große Ernte: neun reife Felder, eines geerntet – alle geerntet
            CropBlock wheat = (CropBlock) Blocks.WHEAT;
            for (int x = 2; x <= 4; x++) {
                for (int z = 8; z <= 10; z++) {
                    helper.setBlock(x, 1, z, Blocks.FARMLAND);
                    helper.setBlock(x, 2, z, wheat.getStateForAge(wheat.getMaxAge()));
                }
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_HOE));
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 2, 9)));
            int replanted = 0;
            for (int x = 2; x <= 4; x++) {
                for (int z = 8; z <= 10; z++) {
                    BlockState state = level.getBlockState(helper.absolutePos(new BlockPos(x, 2, z)));
                    helper.assertTrue(!(state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)), "Große Ernte: bei " + x + "/" + z
                            + " steht noch Reifes");
                    replanted += state.is(Blocks.WHEAT) ? 1 : 0;
                }
            }
            helper.assertTrue(replanted >= 5, "Große Ernte sät zu selten wieder aus: " + replanted + " von 9");
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /**
     * Eine Krone erringen (3.9.0): erst auf ihrer Stufe und wenn ihr Vorgänger genug Punkte hat; mit ihr ist der Ast (alles andere voll)
     * vollendet, der Held trägt die Krone, und ihre Aura lässt sich aus- und wieder anschalten.
     */
    private static void crowned(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroSkill.Branch branch = HeroSkill.Branch.ENCHANTER;
            HeroSkill crown = java.util.Objects.requireNonNull(branch.crown());
            // nur der kürzeste Weg zur Krone: Stufe und Vorgänger reichen, aber zu wenige Punkte im Ast
            HeroLevel.Hero path = new HeroLevel.Hero(HeroLevel.total(HeroLevel.MAX_LEVEL), List.of(), 0).withTrunk(branch.arm());
            for (HeroSkill at = crown; at.parent() != null && at.parent().branch() == branch; at = at.parent()) {
                path = path.with(at.parent(), Math.max(path.rank(at.parent()), at.need()));
            }
            helper.assertTrue(path.reached(crown) && path.points(branch) < HeroSkill.CROWN_POINTS, "der kürzeste Weg zur Krone: " + path.points(branch));
            helper.assertValueEqual(HeroLevel.blocked(path, crown), "branch", "Warum die Krone ohne genug Punkte im Ast keinen Punkt nimmt");
            HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(crown.level() - 1), List.of(), 0).withTrunk(branch.arm());
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() == branch && !skill.crown()) {
                    hero = hero.with(skill, skill.max());
                }
            }
            HeroLevel.set(player, hero);
            helper.assertTrue(hero.valid() && hero.reached(crown), "der Ast vor der Krone ist nicht in Ordnung");
            helper.assertValueEqual(HeroLevel.blocked(hero, crown), "level", "Warum die Krone keinen Punkt nimmt");
            helper.assertTrue(!HeroLevel.full(hero, branch) && HeroCrowns.worn(hero).isEmpty(), "Vor der Krone ist der Ast schon vollendet");
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(crown.level()), hero.skills(), 0));
            helper.assertTrue(HeroLevel.spend(player, crown), "Die Krone lässt sich auf ihrer Stufe nicht erringen");
            HeroLevel.Hero now = HeroLevel.of(player);
            helper.assertTrue(HeroLevel.full(now, branch) && HeroCrowns.worn(now).equals(List.of(crown)), "Mit der Krone ist der Ast nicht vollendet");
            helper.assertValueEqual(HeroLevel.blocked(now, crown), "full", "Eine Krone fasst nur einen Punkt");
            // die Aura: von Anfang an an, ein Klick aus, noch einer an
            helper.assertTrue(player.getData(ModAttachments.HERO_AURA), "Die Aura ist nicht von Anfang an an");
            HeroCrowns.toggleAura(player);
            helper.assertTrue(!player.getData(ModAttachments.HERO_AURA), "Die Aura lässt sich nicht ausschalten");
            HeroCrowns.toggleAura(player);
            helper.assertTrue(player.getData(ModAttachments.HERO_AURA), "Die Aura lässt sich nicht wieder anschalten");
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }
}
