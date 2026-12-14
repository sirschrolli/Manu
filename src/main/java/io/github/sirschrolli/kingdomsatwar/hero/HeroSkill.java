package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Talent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Die Knoten des Talentbaums (seit 3.6.2) – ein einziger großer Baum, seit 3.8.0 das ganze Levelsystem: Jede Heldenstufe gibt einen
 * Talentpunkt, und alles, was früher die Stufe von selbst brachte (die Heldenkraft, die Fähigkeiten, das Streicheln, das Licht der
 * Unsterblichkeit), steckt jetzt hier. Man beginnt in der Mitte (beim Helden), und von dort führen vier Wege ({@link Arm}) nach oben
 * (Kampf), rechts (Mystik), unten (Handwerk) und links (Natur). An jedem Weg wachsen zwei oder drei Äste ({@link Branch}), und an jedem
 * Ast öffnen sich die Knoten erst, wenn man in seine Richtung gegangen ist – wenn ihr Vorgänger {@link #need()} Punkte hat – und, für die
 * stärkeren weiter außen, ab einer Heldenstufe ({@link #level()}). Die alten Talente stecken als Grundknoten (die ersten zwanzig Punkte),
 * Meisterschaft (die zweiten zwanzig) und seit 3.8.0 Großmeisterschaft (vierzig Punkte, jeder halb so stark wie einer der
 * Meisterschaft) im Baum. Der Baum fasst rund anderthalbmal so viele Punkte, wie der ganze Heldenweg hergibt – man muss wählen.
 *
 * <p>Jeder Knoten hat seine Stufe im Ast ({@link #depth()}: 1 der Anfang des Asts, nach außen bis 7) und seine Spalte ({@link #side()}:
 * −1, 0 die Mitte, +1 – quer zum Weg). In der Mitte jedes Asts läuft sein Rückgrat: Fähigkeiten, Heldenkraft und was am Ende des Wegs
 * wartet; links die Meisterschaften, rechts was dazugehört.
 *
 * <p>Die Reihenfolge ist die der gespeicherten Ränge: zuerst die elf Grundknoten in der Reihenfolge von {@link Talent}, dann ihre
 * Meisterschaften, dann alle übrigen Knoten – jeder nach seinem Vorgänger.
 */
public enum HeroSkill implements StringRepresentable {
    // ---------------------------------------------------------------- die Grundtalente (je 20 Punkte)
    STRENGTH(Branch.WARRIOR, 1, 0, 20, null, 0, 1, Talent.STRENGTH, 0, () -> Items.IRON_SWORD),
    VITALITY(Branch.GUARDIAN, 1, 0, 20, null, 0, 1, Talent.VITALITY, 0, () -> Items.GOLDEN_APPLE),
    AGILITY(Branch.RANGER, 1, 0, 20, null, 0, 1, Talent.AGILITY, 0, () -> Items.FEATHER),
    TOUGHNESS(Branch.GUARDIAN, 2, 1, 20, VITALITY, 10, 1, Talent.TOUGHNESS, 0, () -> Items.IRON_CHESTPLATE),
    ARCANA(Branch.MYSTIC, 1, 0, 20, null, 0, 1, Talent.ARCANA, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get()),
    FORTUNE(Branch.FORTUNE, 1, 0, 20, null, 0, 1, Talent.FORTUNE, 0, () -> Items.RABBIT_FOOT),
    FISHING(Branch.ANGLER, 1, 0, 20, null, 0, 1, Talent.FISHING, 0, () -> Items.FISHING_ROD),
    ARCHERY(Branch.RANGER, 2, 1, 20, AGILITY, 10, 1, Talent.ARCHERY, 0, () -> Items.BOW),
    MINING(Branch.MINER, 1, 0, 20, null, 0, 1, Talent.MINING, 0, () -> Items.IRON_PICKAXE),
    WOODCUTTING(Branch.WOODCUTTER, 1, 0, 20, null, 0, 1, Talent.WOODCUTTING, 0, () -> Items.IRON_AXE),
    FARMING(Branch.FARMER, 1, 0, 20, null, 0, 1, Talent.FARMING, 0, () -> Items.IRON_HOE),
    // ---------------------------------------------------------------- die Meisterschaften (je 20 Punkte, offen mit vollem Grundknoten)
    STRENGTH_MASTERY(Branch.WARRIOR, 2, -1, 20, STRENGTH, 20, 1, Talent.STRENGTH, 1, () -> Items.DIAMOND_SWORD),
    VITALITY_MASTERY(Branch.GUARDIAN, 2, -1, 20, VITALITY, 20, 1, Talent.VITALITY, 1, () -> Items.ENCHANTED_GOLDEN_APPLE),
    AGILITY_MASTERY(Branch.RANGER, 2, -1, 20, AGILITY, 20, 1, Talent.AGILITY, 1, () -> Items.SUGAR),
    TOUGHNESS_MASTERY(Branch.GUARDIAN, 3, 1, 20, TOUGHNESS, 20, 1, Talent.TOUGHNESS, 1, () -> Items.DIAMOND_CHESTPLATE),
    ARCANA_MASTERY(Branch.MYSTIC, 2, -1, 20, ARCANA, 20, 1, Talent.ARCANA, 1, () -> Items.AMETHYST_CLUSTER),
    FORTUNE_MASTERY(Branch.FORTUNE, 2, -1, 20, FORTUNE, 20, 1, Talent.FORTUNE, 1, () -> Items.DIAMOND),
    FISHING_MASTERY(Branch.ANGLER, 2, -1, 20, FISHING, 20, 1, Talent.FISHING, 1, () -> Items.TROPICAL_FISH),
    ARCHERY_MASTERY(Branch.RANGER, 3, 1, 20, ARCHERY, 20, 1, Talent.ARCHERY, 1, () -> Items.CROSSBOW),
    MINING_MASTERY(Branch.MINER, 2, -1, 20, MINING, 20, 1, Talent.MINING, 1, () -> Items.DIAMOND_PICKAXE),
    WOODCUTTING_MASTERY(Branch.WOODCUTTER, 2, -1, 20, WOODCUTTING, 20, 1, Talent.WOODCUTTING, 1, () -> Items.DIAMOND_AXE),
    FARMING_MASTERY(Branch.FARMER, 2, -1, 20, FARMING, 20, 1, Talent.FARMING, 1, () -> Items.GOLDEN_CARROT),

    // ---------------------------------------------------------------- Kampf: der Krieger
    /** Wuchtschlag: je Punkt 1,5 % Aussicht, dass ein Hieb anderthalbfach trifft. */
    CRITICAL(Branch.WARRIOR, 2, 1, 10, STRENGTH, 10, 1, null, 0, () -> Items.MACE),
    /** Blutrausch: Wer ein Monster erschlägt, heilt je Punkt einen Lebenspunkt. */
    BLOODLUST(Branch.WARRIOR, 3, 1, 5, CRITICAL, 5, 1, null, 0, () -> Items.REDSTONE),
    /** Vollstrecker: je Punkt 4 % mehr Schaden mit der Waffe gegen Gegner unter einem Drittel ihrer Lebenspunkte. */
    EXECUTIONER(Branch.WARRIOR, 3, -1, 5, STRENGTH_MASTERY, 10, 1, null, 0, () -> Items.NETHERITE_AXE),
    /** Die Fähigkeit Kampfschrei (seit 3.8.0 ein Talent; bis dahin ab Stufe 30). */
    WAR_CRY(Branch.WARRIOR, 2, 0, 5, STRENGTH, 5, 40, null, 0, () -> Items.GOAT_HORN),
    /** Kampfrausch: je Punkt 2 % schnellere Hiebe. */
    FRENZY(Branch.WARRIOR, 3, 0, 10, WAR_CRY, 1, 80, null, 0, () -> Items.BLAZE_POWDER),
    /** Schwertwind: Der Schwung des Schwerts trifft die Gegner daneben je Punkt mit 6 % des Schadens mehr. */
    SWEEP(Branch.WARRIOR, 4, -1, 10, EXECUTIONER, 3, 150, null, 0, () -> Items.GOLDEN_SWORD),
    /** Heldenhand (die Heldenkraft des Schadens): je Punkt 0,2 Schaden. */
    HERO_MIGHT(Branch.WARRIOR, 4, 0, 40, FRENZY, 5, 150, null, 0, () -> Items.BLAZE_ROD),
    /** Langer Arm: je Punkt 0,1 Blöcke mehr Reichweite für Hiebe. */
    REACH(Branch.WARRIOR, 4, 1, 10, BLOODLUST, 3, 200, null, 0, () -> Items.TRIDENT),
    STRENGTH_GRAND(Branch.WARRIOR, 5, -1, 40, SWEEP, 5, 350, Talent.STRENGTH, 2, () -> Items.NETHERITE_SWORD),
    /** Die Fähigkeit Wirbelschlag (bis 3.8.0 ab Stufe 150). */
    WHIRLWIND(Branch.WARRIOR, 5, 0, 5, HERO_MIGHT, 10, 300, null, 0, () -> Items.BREEZE_ROD),
    /** Drachentöter: je Punkt 1,5 % mehr Schaden gegen Bosse und Drachen. */
    DRAGONSLAYER(Branch.WARRIOR, 6, 0, 20, WHIRLWIND, 1, 600, null, 0, () -> Items.DRAGON_HEAD),
    /** Berserker: Unter der Hälfte der eigenen Lebenspunkte je Punkt 1,5 % mehr Schaden. */
    BERSERKER(Branch.WARRIOR, 7, 0, 20, DRAGONSLAYER, 10, 850, null, 0, () -> Items.FIRE_CHARGE),

    // ---------------------------------------------------------------- Kampf: der Wächter
    /** Standhaft: je Punkt 4 % Rückstoßfestigkeit. */
    STEADFAST(Branch.GUARDIAN, 3, -1, 10, VITALITY_MASTERY, 5, 1, null, 0, () -> Items.SHIELD),
    /** Die Fähigkeit Eiserne Haut (bis 3.8.0 ab Stufe 60). */
    IRON_SKIN(Branch.GUARDIAN, 2, 0, 5, VITALITY, 5, 100, null, 0, () -> Items.IRON_BLOCK),
    /** Feuerfest: Man brennt je Punkt 8 % kürzer. */
    FIREPROOF(Branch.GUARDIAN, 3, 0, 10, IRON_SKIN, 1, 120, null, 0, () -> Items.MAGMA_CREAM),
    /** Felsenfest: je Punkt 5 % weniger Rückstoß durch Explosionen. */
    BULWARK(Branch.GUARDIAN, 4, -1, 10, STEADFAST, 5, 150, null, 0, () -> Items.OBSIDIAN),
    /** Heldenherz (die Heldenkraft des Lebens): je Punkt ein Lebenspunkt, vierzig Punkte zwanzig Herzen. */
    HERO_HEART(Branch.GUARDIAN, 4, 0, 40, FIREPROOF, 3, 150, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.HEART_CRYSTAL.get()),
    /** Heldenhaut (die Heldenkraft der Härte): je Punkt 0,25 Rüstungshärte. */
    HERO_HIDE(Branch.GUARDIAN, 4, 1, 28, TOUGHNESS_MASTERY, 10, 200, null, 0, () -> Items.ARMADILLO_SCUTE),
    VITALITY_GRAND(Branch.GUARDIAN, 5, -1, 40, BULWARK, 3, 350, Talent.VITALITY, 2, () -> Items.GLISTERING_MELON_SLICE),
    /**
     * Das Licht der Unsterblichkeit (bis 3.8.0 der Rang des Unsterblichen, Stufe 200): bewahrt einmal vor dem Tod – mit dem ersten
     * Punkt alle {@value HeroLevel#IMMORTAL_MINUTES} Minuten, mit jedem weiteren {@value #IMMORTAL_STEP} Minuten früher wieder –,
     * und wer in einer Kampfdimension fällt, behält, was er bei sich trägt.
     */
    IMMORTAL(Branch.GUARDIAN, 5, 0, 5, HERO_HEART, 20, 500, null, 0, () -> Items.TOTEM_OF_UNDYING),
    TOUGHNESS_GRAND(Branch.GUARDIAN, 5, 1, 40, HERO_HIDE, 10, 350, Talent.TOUGHNESS, 2, () -> Items.NETHERITE_CHESTPLATE),
    /** Die Fähigkeit Letztes Gefecht (bis 3.8.0 ab Stufe 450). */
    LAST_STAND(Branch.GUARDIAN, 6, 0, 5, IMMORTAL, 1, 850, null, 0, () -> Items.CRYING_OBSIDIAN),

    // ---------------------------------------------------------------- Kampf: der Waldläufer
    /** Leichtfuß: je Punkt 5 % weniger Fallschaden. */
    FEATHERFALL(Branch.RANGER, 3, -1, 10, AGILITY_MASTERY, 5, 1, null, 0, () -> Items.PHANTOM_MEMBRANE),
    /** Die Fähigkeit Sturmlauf (bis 3.8.0 ab Stufe 10). */
    SPRINT(Branch.RANGER, 2, 0, 5, AGILITY, 5, 20, null, 0, () -> Items.WIND_CHARGE),
    /** Sprungkraft: je Punkt höher springen. */
    LEAP(Branch.RANGER, 3, 0, 10, SPRINT, 1, 60, null, 0, () -> Items.SLIME_BALL),
    /** Schleicher: geduckt je Punkt schneller. */
    STALKER(Branch.RANGER, 4, -1, 10, FEATHERFALL, 5, 150, null, 0, () -> Items.LEATHER_BOOTS),
    /** Trittsicher: je Punkt 0,1 Blöcke höher steigen, ohne zu springen (mit fünf Punkten ganze Blöcke). */
    SURE_FOOT(Branch.RANGER, 4, 0, 5, LEAP, 5, 250, null, 0, () -> Items.LADDER),
    ARCHERY_GRAND(Branch.RANGER, 4, 1, 40, ARCHERY_MASTERY, 10, 350, Talent.ARCHERY, 2, () -> Items.SPECTRAL_ARROW),
    AGILITY_GRAND(Branch.RANGER, 5, -1, 40, STALKER, 5, 350, Talent.AGILITY, 2, () -> Items.DIAMOND_BOOTS),
    /** Die Fähigkeit Adlerblick (bis 3.8.0 ab Stufe 250). */
    EAGLE_EYE(Branch.RANGER, 5, 0, 5, SURE_FOOT, 1, 450, null, 0, () -> Items.SPYGLASS),
    /** Die Fähigkeit Himmelssturz (bis 3.8.0 ab Stufe 350). */
    SKYFALL(Branch.RANGER, 6, 0, 5, EAGLE_EYE, 1, 650, null, 0, () -> Items.FIREWORK_ROCKET),

    // ---------------------------------------------------------------- Mystik: der Mystiker
    /** Manafluss: Zauber kosten je Punkt 2 % weniger Mana. */
    MANA_FLOW(Branch.MYSTIC, 2, 1, 10, ARCANA, 10, 1, null, 0, () -> Items.LAPIS_LAZULI),
    /** Runenkunde: Eine Rune zu setzen kostet je Punkt eine Stufe weniger (fünf werden bis zu zwei). */
    RUNE_LORE(Branch.MYSTIC, 3, 1, 3, MANA_FLOW, 5, 1, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.Runes.BLANK.get()),
    /** Manaquell: je Punkt 3 % Aussicht, dass ein Zauber gar kein Mana kostet. */
    WELLSPRING(Branch.MYSTIC, 3, -1, 10, ARCANA_MASTERY, 10, 1, null, 0, () -> Items.EXPERIENCE_BOTTLE),
    /** Klarer Geist: das Mana kommt je Punkt 4 % schneller wieder. */
    CLARITY(Branch.MYSTIC, 2, 0, 10, ARCANA, 5, 30, null, 0, () -> Items.GLOWSTONE_DUST),
    /** Die Fähigkeit Zweiter Atem (bis 3.8.0 ab Stufe 100). */
    SECOND_WIND(Branch.MYSTIC, 3, 0, 5, CLARITY, 3, 150, null, 0, () -> Items.GHAST_TEAR),
    ARCANA_GRAND(Branch.MYSTIC, 4, -1, 40, WELLSPRING, 5, 350, Talent.ARCANA, 2, () -> Items.END_CRYSTAL),
    /** Heldengeist (die Heldenkraft des Manas): je Punkt 10 Mana und 2,5 % schnellere Erholung. */
    HERO_SPIRIT(Branch.MYSTIC, 4, 0, 40, SECOND_WIND, 1, 200, null, 0, () -> Items.ENDER_EYE),
    /** Manaschild: je Punkt 2 % jedes Treffers zahlt das Mana statt des Lebens (vier Mana je Lebenspunkt). */
    MANA_SHIELD(Branch.MYSTIC, 5, 0, 10, HERO_SPIRIT, 10, 450, null, 0, () -> Items.SHULKER_SHELL),

    // ---------------------------------------------------------------- Mystik: das Glück
    /** Segensglück: Dungeons, die man öffnet, haben je Punkt 2 % öfter einen Segen; bei der Wahrsagerin je Punkt 4 % Aussicht, einen Fluch neu zu ziehen. */
    BLESSED(Branch.FORTUNE, 2, 1, 10, FORTUNE, 10, 1, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.Fortune.card(io.github.sirschrolli.kingdomsatwar.fortune.TarotCard.STAR).get()),
    /** Feilschen: Händler geben je Punkt 1,5 % Rabatt. */
    HAGGLER(Branch.FORTUNE, 3, 1, 10, BLESSED, 5, 1, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.SILVER_COIN.get()),
    /** Schatzsucher: Monster lassen je Punkt mit 3 % Aussicht eine Münze fallen. */
    TREASURE_HUNTER(Branch.FORTUNE, 3, -1, 10, FORTUNE_MASTERY, 10, 1, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.GOLD_COIN.get()),
    /** Lernbegierig: je Punkt 1 % mehr Heldenerfahrung. */
    LEARNER(Branch.FORTUNE, 2, 0, 10, FORTUNE, 5, 50, null, 0, () -> Items.BOOK),
    FORTUNE_GRAND(Branch.FORTUNE, 4, -1, 40, TREASURE_HUNTER, 5, 350, Talent.FORTUNE, 2, () -> Items.EMERALD),

    // ---------------------------------------------------------------- Handwerk: der Bergmann
    /** Schmiedekunst: Am Schmiedeamboss sind die Zonen je Punkt 3 % breiter. */
    SMITHING(Branch.MINER, 2, 1, 10, MINING, 10, 1, null, 0, () -> Items.ANVIL),
    /** Meisterschmied: je Punkt 2 % Aussicht, dass ein geschmiedetes Stück eine Güte besser wird. */
    MASTER_SMITH(Branch.MINER, 3, 1, 10, SMITHING, 5, 1, null, 0, () -> Items.NETHERITE_INGOT),
    /** Werkzeuggeschick: Werkzeuge bauen je Punkt so viel schneller ab wie eine Stufe Effizienz am Anfang. */
    TOOLCRAFT(Branch.MINER, 2, 0, 10, MINING, 5, 80, null, 0, () -> Items.GRINDSTONE),
    /** Steinbrecher: je Punkt 3 % schneller abbauen – alles, mit jedem Werkzeug. */
    STONEBREAKER(Branch.MINER, 3, 0, 10, TOOLCRAFT, 3, 200, null, 0, () -> Items.TNT),
    MINING_GRAND(Branch.MINER, 3, -1, 40, MINING_MASTERY, 10, 350, Talent.MINING, 2, () -> Items.NETHERITE_PICKAXE),

    // ---------------------------------------------------------------- Handwerk: der Holzfäller
    /** Förster: Wer einen Stamm fällt, findet je Punkt mit 3 % Aussicht einen Setzling dieses Baums. */
    FORESTER(Branch.WOODCUTTER, 2, 1, 10, WOODCUTTING, 10, 1, null, 0, () -> Items.OAK_SAPLING),
    /** Zimmermann: Bretter und Stöcke geraten je Punkt 5 % reichlicher. */
    CARPENTER(Branch.WOODCUTTER, 3, 1, 10, FORESTER, 5, 1, null, 0, () -> Items.CRAFTING_TABLE),
    /** Weitgriff: je Punkt 0,15 Blöcke weiter bauen und abbauen. */
    BUILDER(Branch.WOODCUTTER, 2, 0, 10, WOODCUTTING, 5, 40, null, 0, () -> Items.SCAFFOLDING),
    WOODCUTTING_GRAND(Branch.WOODCUTTER, 3, -1, 40, WOODCUTTING_MASTERY, 10, 350, Talent.WOODCUTTING, 2, () -> Items.GOLDEN_AXE),

    // ---------------------------------------------------------------- Natur: der Bauer
    /** Kochkunst: Essen sättigt je Punkt 5 % mehr. */
    COOKING(Branch.FARMER, 2, 1, 10, FARMING, 10, 1, null, 0, () -> Items.RABBIT_STEW),
    /** Hirte: Beim Züchten kommen je Punkt mit 4 % Aussicht Zwillinge. */
    HERDER(Branch.FARMER, 3, -1, 10, FARMING_MASTERY, 5, 1, null, 0, () -> Items.LEAD),
    /** Streicheln (bis 3.8.0 die Belohnung der Legende, Stufe 100): Tiere, Soldaten und Drachen tätscheln. */
    PAT(Branch.FARMER, 2, 0, 1, FARMING, 1, 100, null, 0, () -> Items.COOKIE),
    FARMING_GRAND(Branch.FARMER, 4, -1, 40, HERDER, 5, 350, Talent.FARMING, 2, () -> Items.NETHERITE_HOE),

    // ---------------------------------------------------------------- Natur: der Angler
    /** Seefahrer: je Punkt länger Atem unter Wasser (wie Atmung). */
    SEAFARER(Branch.ANGLER, 2, 1, 3, FISHING, 10, 1, null, 0, () -> Items.TURTLE_HELMET),
    /** Schatzangler: je Punkt 0,15 Glück beim Angeln. */
    TREASURE_ANGLER(Branch.ANGLER, 3, -1, 5, FISHING_MASTERY, 5, 1, null, 0, () -> Items.HEART_OF_THE_SEA),
    /** Schwimmer: je Punkt 5 % schneller schwimmen. */
    SWIMMER(Branch.ANGLER, 3, 1, 10, SEAFARER, 2, 60, null, 0, () -> Items.KELP),
    FISHING_GRAND(Branch.ANGLER, 4, -1, 40, TREASURE_ANGLER, 3, 350, Talent.FISHING, 2, () -> Items.NAUTILUS_SHELL),
    /** Taucher: unter Wasser je Punkt schneller abbauen (mit zehn Punkten wie an Land). */
    DIVER(Branch.ANGLER, 4, 1, 10, SWIMMER, 5, 150, null, 0, () -> Items.CONDUIT);

    // ---------------------------------------------------------------- was die Knoten je Punkt bringen
    public static final float CRIT_CHANCE = 0.015f;
    public static final float CRIT_FACTOR = 1.5f;
    public static final float BLOODLUST_HEAL = 1.0f;
    public static final double STEADFAST_RESIST = 0.04;
    public static final double FEATHERFALL_SAVE = 0.05;
    public static final float MANA_SAVE = 0.02f;
    public static final int RUNE_LEVELS = 1;
    public static final float BLESSED_DUNGEON = 0.02f;
    public static final float BLESSED_TAROT = 0.04f;
    /** Feilschen: Rabatt in Zehntelprozent je Punkt (1,5 %). */
    public static final int HAGGLE_TENTHS = 15;
    public static final float SMITH_ZONE = 0.03f;
    public static final float MASTER_SMITH_CHANCE = 0.02f;
    public static final float COOKING_SATURATION = 0.05f;
    public static final double SEAFARER_OXYGEN = 1.0;
    public static final float FORESTER_SAPLING = 0.03f;
    public static final float EXECUTION_BONUS = 0.04f;
    /** Vollstrecker: unter diesem Anteil seiner Lebenspunkte ist ein Gegner angeschlagen. */
    public static final float EXECUTION_THRESHOLD = 1.0f / 3.0f;
    public static final float WELLSPRING_CHANCE = 0.03f;
    public static final float TREASURE_COIN = 0.03f;
    public static final float TREASURE_LUCK = 0.15f;
    public static final float CARPENTER_BONUS = 0.05f;
    public static final float HERDER_TWINS = 0.04f;
    // seit 3.8.0
    public static final double FRENZY_SPEED = 0.02;
    public static final double SWEEP_RATIO = 0.06;
    public static final double HERO_MIGHT_DAMAGE = 0.2;
    public static final double REACH_RANGE = 0.1;
    public static final float DRAGONSLAYER_BONUS = 0.015f;
    public static final float BERSERKER_BONUS = 0.015f;
    /** Berserker: unter diesem Anteil seiner Lebenspunkte ist der Held in Rage. */
    public static final float BERSERKER_THRESHOLD = 0.5f;
    public static final double FIREPROOF_BURN = 0.08;
    public static final double BULWARK_RESIST = 0.05;
    public static final double HERO_HEART_HEALTH = 1.0;
    public static final double HERO_HIDE_TOUGHNESS = 0.25;
    public static final double LEAP_JUMP = 0.01;
    public static final double STALKER_SNEAK = 0.03;
    public static final double SURE_FOOT_STEP = 0.1;
    public static final float CLARITY_REGEN = 0.04f;
    public static final int HERO_SPIRIT_MANA = 10;
    public static final float HERO_SPIRIT_REGEN = 0.025f;
    public static final float MANA_SHIELD_SHARE = 0.02f;
    /** Manaschild: so viel Mana kostet ein Lebenspunkt, den das Mana statt des Lebens zahlt. */
    public static final float MANA_SHIELD_COST = 4.0f;
    public static final float LEARNER_XP = 0.01f;
    public static final double TOOLCRAFT_EFFICIENCY = 1.0;
    public static final double STONEBREAKER_SPEED = 0.03;
    public static final double BUILDER_RANGE = 0.15;
    public static final double SWIMMER_SPEED = 0.05;
    /** Taucher: je Punkt so viel des Tempos an Land mehr (unter Wasser sonst ein Fünftel; zehn Punkte: wie an Land). */
    public static final double DIVER_SPEED = 0.08;
    /** Fähigkeiten: Jeder Punkt nach dem ersten lässt sie um diesen Anteil schneller wieder bereit sein. */
    public static final float ABILITY_HASTE = 0.1f;
    /** Licht der Unsterblichkeit: Jeder Punkt nach dem ersten macht es so viele Minuten früher wieder bereit. */
    public static final int IMMORTAL_STEP = 2;

    private final Branch branch;
    private final int depth;
    private final int side;
    private final int max;
    private final @Nullable HeroSkill parent;
    private final int need;
    private final int level;
    private final @Nullable Talent talent;
    private final int tier;
    private final Supplier<Item> icon;

    HeroSkill(Branch branch, int depth, int side, int max, @Nullable HeroSkill parent, int need, int level, @Nullable Talent talent, int tier,
            Supplier<Item> icon) {
        this.branch = branch;
        this.depth = depth;
        this.side = side;
        this.max = max;
        this.parent = parent;
        this.need = need;
        this.level = level;
        this.talent = talent;
        this.tier = tier;
        this.icon = icon;
    }

    /** Zu welchem Ast er gehört. */
    public Branch branch() {
        return this.branch;
    }

    /** Seine Stufe im Ast: 1 der Anfang des Asts (an der Wurzel), nach außen bis 7. */
    public int depth() {
        return this.depth;
    }

    /** Seine Spalte im Ast: −1 links, 0 in der Mitte (das Rückgrat des Asts), +1 rechts. */
    public int side() {
        return this.side;
    }

    /** So viele Punkte fasst er. */
    public int max() {
        return this.max;
    }

    /** Sein Vorgänger im Baum (null: der Anfang eines Asts – er hängt an der Wurzel). */
    public @Nullable HeroSkill parent() {
        return this.parent;
    }

    /** So viele Punkte braucht der Vorgänger, damit dieser Knoten offen ist. */
    public int need() {
        return this.need;
    }

    /** Ab dieser Heldenstufe ist er offen (seit 3.8.0; 1: von Anfang an). */
    public int level() {
        return this.level;
    }

    /** Welches alte Talent er speist (null: ein neuer Knoten). */
    public @Nullable Talent talent() {
        return this.talent;
    }

    /** Die Meisterschaft eines alten Talents (seine Punkte 21 bis 40)? */
    public boolean mastery() {
        return this.tier == 1;
    }

    /** Die Großmeisterschaft eines alten Talents (seit 3.8.0: seine Punkte 41 bis 80, jeder halb so stark)? */
    public boolean grand() {
        return this.tier == 2;
    }

    /** Eine Fähigkeit (oder null)? */
    public @Nullable HeroAbility ability() {
        for (HeroAbility ability : HeroAbility.values()) {
            if (ability.skill() == this) {
                return ability;
            }
        }
        return null;
    }

    public ItemStack icon() {
        return new ItemStack(this.icon.get());
    }

    /** Die Farbe des Knotens (die seines Asts). */
    public int color() {
        return this.branch.color();
    }

    /** Der Grundknoten eines alten Talents. */
    public static HeroSkill base(Talent talent) {
        return values()[talent.ordinal()];
    }

    /** Die Meisterschaft eines alten Talents. */
    public static HeroSkill mastery(Talent talent) {
        return tier(talent, 1);
    }

    /** Die Großmeisterschaft eines alten Talents (seit 3.8.0). */
    public static HeroSkill grand(Talent talent) {
        return tier(talent, 2);
    }

    private static HeroSkill tier(Talent talent, int tier) {
        for (HeroSkill skill : values()) {
            if (skill.talent == talent && skill.tier == tier) {
                return skill;
            }
        }
        throw new IllegalArgumentException(talent.name());
    }

    /** So viele Punkte fasst der ganze Baum. */
    public static int capacity() {
        int sum = 0;
        for (HeroSkill skill : values()) {
            sum += skill.max;
        }
        return sum;
    }

    /** Die Knoten, die dieser öffnet. */
    public List<HeroSkill> children() {
        List<HeroSkill> out = new ArrayList<>();
        for (HeroSkill skill : values()) {
            if (skill.parent == this) {
                out.add(skill);
            }
        }
        return out;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "hero.kingdomsatwar.skill." + this.getSerializedName();
    }

    /** Die vier Wege aus der Mitte des Baums: nach oben der Kampf, nach rechts die Mystik, nach unten das Handwerk, nach links die Natur. */
    public enum Arm implements StringRepresentable {
        COMBAT(0, -1, 0xFFE0584A, () -> Items.IRON_SWORD),
        MYSTIC(1, 0, 0xFF7FA6FF, () -> Items.AMETHYST_SHARD),
        CRAFT(0, 1, 0xFFD89A5C, () -> Items.ANVIL),
        NATURE(-1, 0, 0xFF8FD06A, () -> Items.WHEAT);

        private final int dx;
        private final int dy;
        private final int color;
        private final Supplier<Item> icon;

        Arm(int dx, int dy, int color, Supplier<Item> icon) {
            this.dx = dx;
            this.dy = dy;
            this.color = color;
            this.icon = icon;
        }

        /** Wohin der Weg führt (auf dem Bildschirm: x nach rechts, y nach unten). */
        public int dx() {
            return this.dx;
        }

        public int dy() {
            return this.dy;
        }

        public int color() {
            return this.color;
        }

        public ItemStack icon() {
            return new ItemStack(this.icon.get());
        }

        /** Die Äste dieses Wegs, nach ihrer Bahn geordnet (links nach rechts bzw. oben nach unten). */
        public List<Branch> branches() {
            List<Branch> out = new ArrayList<>();
            for (Branch branch : Branch.values()) {
                if (branch.arm == this) {
                    out.add(branch);
                }
            }
            out.sort(java.util.Comparator.comparingInt(Branch::lane));
            return out;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "hero.kingdomsatwar.arm." + this.getSerializedName();
        }
    }

    /** Die Äste des Baums: ihr Weg aus der Mitte, ihre Bahn darin (links nach rechts bzw. oben nach unten), Farbe, Bild. */
    public enum Branch implements StringRepresentable {
        WARRIOR(Arm.COMBAT, 1, 0xFFE0584A, () -> Items.IRON_SWORD),
        GUARDIAN(Arm.COMBAT, 2, 0xFFF06A8A, () -> Items.SHIELD),
        RANGER(Arm.COMBAT, 0, 0xFF8FE07A, () -> Items.BOW),
        MYSTIC(Arm.MYSTIC, 0, 0xFF6FA8FF, () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get()),
        FORTUNE(Arm.MYSTIC, 1, 0xFFF2C14E, () -> Items.RABBIT_FOOT),
        ANGLER(Arm.NATURE, 1, 0xFF4FC8D8, () -> Items.FISHING_ROD),
        MINER(Arm.CRAFT, 1, 0xFFD08B5B, () -> Items.IRON_PICKAXE),
        WOODCUTTER(Arm.CRAFT, 0, 0xFF9CC25A, () -> Items.IRON_AXE),
        FARMER(Arm.NATURE, 0, 0xFFF0D060, () -> Items.IRON_HOE);

        private final Arm arm;
        private final int lane;
        private final int color;
        private final Supplier<Item> icon;

        Branch(Arm arm, int lane, int color, Supplier<Item> icon) {
            this.arm = arm;
            this.lane = lane;
            this.color = color;
            this.icon = icon;
        }

        /** Der Weg aus der Mitte, an dem er wächst. */
        public Arm arm() {
            return this.arm;
        }

        /** Seine Bahn im Weg (0 links bzw. oben). */
        public int lane() {
            return this.lane;
        }

        public int color() {
            return this.color;
        }

        public ItemStack icon() {
            return new ItemStack(this.icon.get());
        }

        /** Wie weit der Ast nach außen reicht (die Stufe seines äußersten Knotens). */
        public int reach() {
            int deepest = 1;
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch == this) {
                    deepest = Math.max(deepest, skill.depth);
                }
            }
            return deepest;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "hero.kingdomsatwar.branch." + this.getSerializedName();
        }
    }
}
