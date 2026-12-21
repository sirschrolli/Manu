package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Talent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Die Knoten des Talentbaums (seit 3.6.2) – ein einziger riesiger Baum, seit 3.8.0 das ganze Levelsystem: Jede Heldenstufe gibt einen
 * Talentpunkt, und alles, was früher die Stufe von selbst brachte (die Heldenkraft, die Fähigkeiten, das Streicheln, das Licht der
 * Unsterblichkeit), steckt hier. Man beginnt in der Mitte (beim Helden); seit 3.9.0 führen von dort acht Wege ({@link Arm}) nach außen –
 * Kampf, Zauberklinge, Mystik, Alchemie, Handwerk, Siedlung, Natur und Jagd, je ein Stamm aus drei kleinen Knoten und daran zwei oder drei
 * Äste ({@link Branch}). An jedem Ast öffnen sich die Knoten erst, wenn man in seine Richtung gegangen ist – wenn ihr Vorgänger
 * {@link #need()} Punkte hat – und, für die stärkeren weiter außen, ab einer Heldenstufe ({@link #level()}). Ganz außen trägt jeder Ast
 * seine <b>Krone</b>: einen Knoten mit einer besonderen Kraft (siehe {@link HeroCrowns}); seit 1.0 Beta 4 dazu am Ende seines längsten
 * Seitenstrangs ein <b>Kleinod</b>, eine Fähigkeit, die von selbst wirkt (siehe {@link HeroJewels}).
 *
 * <p>Die Arten der Knoten: die alten Talente als Grundknoten (die ersten zwanzig Punkte), Meisterschaft (die zweiten zwanzig) und
 * Großmeisterschaft (vierzig Punkte, jeder halb so stark); die besonderen Knoten mit eigener Wirkung; die Fähigkeiten; seit 3.9.0 die
 * <b>kleinen Knoten</b> ({@link Stat}: ein Wert je Punkt – Schärfe, Ausdauer, Panzerung …, überall im Baum verteilt), die Knoten der
 * <b>Lage</b> ({@link Situation}: mehr Schaden nachts, gegen Untote, aus dem Sprung …) und die Kronen. Der Baum fasst gut doppelt so
 * viele Punkte, wie der ganze Heldenweg hergibt – man muss wählen.
 *
 * <p>Seit 1.0 Beta 6 kommt der große Waffenschaden spät: Meisterschaft der Stärke und des Bogens ab Stufe 300, Heldenhand ab 500,
 * ihre Großmeisterschaften und der Berserker ab 800 (was dahinter hängt, entsprechend später). Seit 1.0 Beta 7 gilt das für den
 * ganzen Baum: alle Meisterschaften ab 300, die Heldenkraft (Heldenhand, Heldenherz, Heldenhaut, Heldengeist) ab 500, alle
 * Großmeisterschaften ab 800 – und ab 800 wartet in der Mitte die <b>Legende</b> ({@link #LEGEND}). Wer schon Punkte in zu hohen
 * Knoten hat, bekommt beim Einloggen alle zurück ({@link HeroLevel#settle}).
 *
 * <p>Jeder Knoten hat seine Stufe im Ast ({@link #depth()}: 1 der Anfang, nach außen weiter) und seine Spalte ({@link #side()}: 0 die
 * Mitte, ±1 und weiter außen ±2 – quer zum Ast, +1 im Uhrzeigersinn). In der Mitte jedes Asts läuft sein Rückgrat bis zur Krone.
 *
 * <p>Die Reihenfolge ist die der gespeicherten Ränge: jeder Knoten nach seinem Vorgänger (die Stämme zuerst). Ändert sie sich, bekommen
 * alle Helden ihre Punkte zurück ({@link HeroLevel#CURVE_VERSION}).
 */
public enum HeroSkill implements StringRepresentable {
    // ---------------------------------------------------------------- die Stämme: je Weg drei kleine Knoten zur Mitte hin
    COMBAT_1(Branch.TRUNK_COMBAT, 1, 0, Stat.DAMAGE, 2, null, 0, 1),
    COMBAT_2(Branch.TRUNK_COMBAT, 2, 0, Stat.HEALTH, 2, COMBAT_1, 1, 1),
    COMBAT_3(Branch.TRUNK_COMBAT, 3, 0, Stat.DAMAGE, 2, COMBAT_2, 1, 1),
    SPELLBLADE_1(Branch.TRUNK_SPELLBLADE, 1, 0, Stat.MANA, 2, null, 0, 1),
    SPELLBLADE_2(Branch.TRUNK_SPELLBLADE, 2, 0, Stat.DAMAGE, 2, SPELLBLADE_1, 1, 1),
    SPELLBLADE_3(Branch.TRUNK_SPELLBLADE, 3, 0, Stat.ATTACK_SPEED, 2, SPELLBLADE_2, 1, 1),
    MYSTIC_1(Branch.TRUNK_MYSTIC, 1, 0, Stat.MANA, 2, null, 0, 1),
    MYSTIC_2(Branch.TRUNK_MYSTIC, 2, 0, Stat.MANA_REGEN, 2, MYSTIC_1, 1, 1),
    MYSTIC_3(Branch.TRUNK_MYSTIC, 3, 0, Stat.DAMAGE, 2, MYSTIC_2, 1, 1),
    ALCHEMY_1(Branch.TRUNK_ALCHEMY, 1, 0, Stat.HEALTH, 2, null, 0, 1),
    ALCHEMY_2(Branch.TRUNK_ALCHEMY, 2, 0, Stat.MANA, 2, ALCHEMY_1, 1, 1),
    ALCHEMY_3(Branch.TRUNK_ALCHEMY, 3, 0, Stat.DAMAGE, 2, ALCHEMY_2, 1, 1),
    CRAFT_1(Branch.TRUNK_CRAFT, 1, 0, Stat.MINING, 2, null, 0, 1),
    CRAFT_2(Branch.TRUNK_CRAFT, 2, 0, Stat.DAMAGE, 2, CRAFT_1, 1, 1),
    CRAFT_3(Branch.TRUNK_CRAFT, 3, 0, Stat.ARMOR, 2, CRAFT_2, 1, 1),
    SETTLER_1(Branch.TRUNK_SETTLER, 1, 0, Stat.HEALTH, 2, null, 0, 1),
    SETTLER_2(Branch.TRUNK_SETTLER, 2, 0, Stat.SPEED, 2, SETTLER_1, 1, 1),
    SETTLER_3(Branch.TRUNK_SETTLER, 3, 0, Stat.DAMAGE, 2, SETTLER_2, 1, 1),
    NATURE_1(Branch.TRUNK_NATURE, 1, 0, Stat.LUCK, 2, null, 0, 1),
    NATURE_2(Branch.TRUNK_NATURE, 2, 0, Stat.HEALTH, 2, NATURE_1, 1, 1),
    NATURE_3(Branch.TRUNK_NATURE, 3, 0, Stat.DAMAGE, 2, NATURE_2, 1, 1),
    HUNT_1(Branch.TRUNK_HUNT, 1, 0, Stat.SPEED, 2, null, 0, 1),
    HUNT_2(Branch.TRUNK_HUNT, 2, 0, Stat.ARROW, 2, HUNT_1, 1, 1),
    HUNT_3(Branch.TRUNK_HUNT, 3, 0, Stat.DAMAGE, 2, HUNT_2, 1, 1),

    // ---------------------------------------------------------------- Kampf: der Waldläufer
    AGILITY(Branch.RANGER, 1, 0, 20, COMBAT_3, 1, 1, Talent.AGILITY, 0, () -> Items.FEATHER),
    AGILITY_MASTERY(Branch.RANGER, 2, -1, 20, AGILITY, 20, 300, Talent.AGILITY, 1, () -> Items.SUGAR),
    /** Die Fähigkeit Sturmlauf (seit 3.8.0 ein Talent; bis dahin ab Stufe 10). */
    SPRINT(Branch.RANGER, 2, 0, 5, AGILITY, 5, 20, null, 0, () -> Items.WIND_CHARGE),
    ARCHERY(Branch.RANGER, 2, 1, 20, AGILITY, 10, 1, Talent.ARCHERY, 0, () -> Items.BOW),
    /** Leichtfuß: je Punkt 5 % weniger Fallschaden. */
    FEATHERFALL(Branch.RANGER, 3, -1, 10, AGILITY_MASTERY, 5, 300, null, 0, () -> Items.PHANTOM_MEMBRANE),
    /** Sprungkraft: je Punkt höher springen. */
    LEAP(Branch.RANGER, 3, 0, 10, SPRINT, 1, 60, null, 0, () -> Items.SLIME_BALL),
    /** Seit 1.0 Beta 6 erst ab Stufe 300 (der Schaden kommt spät) – und mit ihr der Strang der Pfeile dahinter. */
    ARCHERY_MASTERY(Branch.RANGER, 3, 1, 20, ARCHERY, 20, 300, Talent.ARCHERY, 1, () -> Items.CROSSBOW),
    R_SPEED_1(Branch.RANGER, 4, -1, Stat.SPEED, 3, FEATHERFALL, 3, 300),
    R_FALL_1(Branch.RANGER, 4, 0, Stat.FALL, 3, LEAP, 3, 60),
    R_ARROW_1(Branch.RANGER, 4, 1, Stat.ARROW, 3, ARCHERY_MASTERY, 5, 300),
    /** Schleicher: geduckt je Punkt schneller. */
    STALKER(Branch.RANGER, 5, -1, 10, R_SPEED_1, 2, 300, null, 0, () -> Items.LEATHER_BOOTS),
    /** Trittsicher: je Punkt 0,1 Blöcke höher steigen, ohne zu springen (mit fünf Punkten ganze Blöcke). */
    SURE_FOOT(Branch.RANGER, 5, 0, 5, R_FALL_1, 2, 250, null, 0, () -> Items.LADDER),
    R_FARSHOT(Branch.RANGER, 5, 1, Situation.FAR_SHOT, 5, R_ARROW_1, 2, 300),
    R_SNEAK(Branch.RANGER, 6, -1, Situation.SNEAKING, 5, STALKER, 5, 300),
    /**
     * Die Fähigkeit Adlerblick (bis 3.8.0 ab Stufe 250, bis 1.0 Beta 5 ab 450 – seit der Wirbelschlag erst ab 500 kommt, ab 550: die
     * Fähigkeiten öffnen sich weiter der Reihe nach).
     */
    EAGLE_EYE(Branch.RANGER, 6, 0, 5, SURE_FOOT, 1, 550, null, 0, () -> Items.SPYGLASS),
    R_ARROW_2(Branch.RANGER, 6, 1, Stat.ARROW, 3, R_FARSHOT, 3, 300),
    AGILITY_GRAND(Branch.RANGER, 7, -2, 40, R_SNEAK, 3, 800, Talent.AGILITY, 2, () -> Items.DIAMOND_BOOTS),
    R_SPEED_2(Branch.RANGER, 7, -1, Stat.SPEED, 3, R_SNEAK, 3, 300),
    R_EDGE_1(Branch.RANGER, 7, 0, Stat.DAMAGE, 3, EAGLE_EYE, 1, 550),
    /** Seit 1.0 Beta 6 erst ab Stufe 800 (vorher 350). */
    ARCHERY_GRAND(Branch.RANGER, 7, 1, 40, R_ARROW_2, 2, 800, Talent.ARCHERY, 2, () -> Items.SPECTRAL_ARROW),
    /** Die Fähigkeit Himmelssturz (bis 3.8.0 ab Stufe 350). */
    SKYFALL(Branch.RANGER, 8, 0, 5, R_EDGE_1, 2, 600, null, 0, () -> Items.FIREWORK_ROCKET),
    /** Krone des Waldläufers: Pfeilhagel – ein voll gespannter Bogen schießt drei Pfeile. */
    HAIL(Branch.RANGER, 9, 0, 1, SKYFALL, 1, 650, null, 3, () -> Items.SPECTRAL_ARROW),

    // ---------------------------------------------------------------- Kampf: der Krieger
    STRENGTH(Branch.WARRIOR, 1, 0, 20, COMBAT_3, 1, 1, Talent.STRENGTH, 0, () -> Items.IRON_SWORD),
    /**
     * Seit 1.0 Beta 6 erst ab Stufe 300: Der große Schaden kommt spät (Meisterschaft ab 300, Heldenhand ab 500, Großmeisterschaft und
     * Berserker ab 800) – und mit ihr öffnet sich der Strang dahinter später (Vollstrecker, Schärfe, Schwertwind, Sturzhieb).
     */
    STRENGTH_MASTERY(Branch.WARRIOR, 2, -1, 20, STRENGTH, 20, 300, Talent.STRENGTH, 1, () -> Items.DIAMOND_SWORD),
    /** Die Fähigkeit Kampfschrei (seit 3.8.0 ein Talent; bis dahin ab Stufe 30). */
    WAR_CRY(Branch.WARRIOR, 2, 0, 5, STRENGTH, 5, 40, null, 0, () -> Items.GOAT_HORN),
    /** Wuchtschlag: je Punkt 1,5 % Aussicht, dass ein Hieb anderthalbfach trifft. */
    CRITICAL(Branch.WARRIOR, 2, 1, 10, STRENGTH, 10, 1, null, 0, () -> Items.MACE),
    /** Vollstrecker: je Punkt 4 % mehr Schaden mit der Waffe gegen Gegner unter einem Drittel ihrer Lebenspunkte. */
    EXECUTIONER(Branch.WARRIOR, 3, -1, 5, STRENGTH_MASTERY, 10, 300, null, 0, () -> Items.NETHERITE_AXE),
    /** Kampfrausch: je Punkt 2 % schnellere Hiebe. */
    FRENZY(Branch.WARRIOR, 3, 0, 10, WAR_CRY, 1, 80, null, 0, () -> Items.BLAZE_POWDER),
    /** Blutrausch: Wer ein Monster erschlägt, heilt je Punkt einen Lebenspunkt. */
    BLOODLUST(Branch.WARRIOR, 3, 1, 5, CRITICAL, 5, 1, null, 0, () -> Items.REDSTONE),
    W_EDGE_1(Branch.WARRIOR, 4, -1, Stat.DAMAGE, 3, EXECUTIONER, 3, 300),
    W_SWING_1(Branch.WARRIOR, 4, 0, Stat.ATTACK_SPEED, 3, FRENZY, 3, 80),
    W_EDGE_2(Branch.WARRIOR, 4, 1, Stat.DAMAGE, 3, BLOODLUST, 3, 60),
    /** Schwertwind: Der Schwung des Schwerts trifft die Gegner daneben je Punkt mit 6 % des Schadens mehr. */
    SWEEP(Branch.WARRIOR, 5, -1, 10, W_EDGE_1, 2, 300, null, 0, () -> Items.GOLDEN_SWORD),
    /** Heldenhand (die Heldenkraft des Schadens): je Punkt 0,2 Schaden – seit 1.0 Beta 6 erst ab Stufe 500 (vorher 150). */
    HERO_MIGHT(Branch.WARRIOR, 5, 0, 40, W_SWING_1, 1, 500, null, 0, () -> Items.BLAZE_ROD),
    /** Langer Arm: je Punkt 0,1 Blöcke mehr Reichweite für Hiebe. */
    REACH(Branch.WARRIOR, 5, 1, 10, W_EDGE_2, 2, 200, null, 0, () -> Items.TRIDENT),
    W_AIRBORNE(Branch.WARRIOR, 6, -1, Situation.AIRBORNE, 5, SWEEP, 5, 300),
    /** Die Fähigkeit Wirbelschlag (bis 3.8.0 ab Stufe 150, bis 1.0 Beta 5 ab 300 – jetzt hinter der Heldenhand ab 500). */
    WHIRLWIND(Branch.WARRIOR, 6, 0, 5, HERO_MIGHT, 10, 500, null, 0, () -> Items.BREEZE_ROD),
    W_FIRST(Branch.WARRIOR, 6, 1, Situation.FIRST_STRIKE, 5, REACH, 5, 250),
    /** Seit 1.0 Beta 6 erst ab Stufe 800 (vorher 350). */
    STRENGTH_GRAND(Branch.WARRIOR, 7, -2, 40, W_AIRBORNE, 3, 800, Talent.STRENGTH, 2, () -> Items.NETHERITE_SWORD),
    W_EDGE_3(Branch.WARRIOR, 7, -1, Stat.DAMAGE, 3, W_AIRBORNE, 3, 300),
    W_CROWD(Branch.WARRIOR, 7, 0, Situation.OUTNUMBERED, 5, WHIRLWIND, 1, 500),
    W_EDGE_4(Branch.WARRIOR, 7, 1, Stat.DAMAGE, 3, W_FIRST, 3, 300),
    /** Drachentöter: je Punkt 1,5 % mehr Schaden gegen Bosse und Drachen. */
    DRAGONSLAYER(Branch.WARRIOR, 8, 0, 20, W_CROWD, 3, 550, null, 0, () -> Items.DRAGON_HEAD),
    /** Berserker: Unter der Hälfte der eigenen Lebenspunkte je Punkt 1,5 % mehr Schaden – seit 1.0 Beta 6 erst ab Stufe 800 (vorher 650). */
    BERSERKER(Branch.WARRIOR, 9, 0, 20, DRAGONSLAYER, 10, 800, null, 0, () -> Items.FIRE_CHARGE),
    /** Krone des Kriegers: Flammenklinge – Hiebe setzen in Brand, brennende Feinde trifft man härter (seit 1.0 Beta 6 ab 800, vorher 750). */
    FLAME_BLADE(Branch.WARRIOR, 10, 0, 1, BERSERKER, 10, 800, null, 3, () -> Items.LAVA_BUCKET),

    // ---------------------------------------------------------------- Kampf: der Wächter
    VITALITY(Branch.GUARDIAN, 1, 0, 20, COMBAT_3, 1, 1, Talent.VITALITY, 0, () -> Items.GOLDEN_APPLE),
    VITALITY_MASTERY(Branch.GUARDIAN, 2, -1, 20, VITALITY, 20, 300, Talent.VITALITY, 1, () -> Items.ENCHANTED_GOLDEN_APPLE),
    /** Die Fähigkeit Eiserne Haut (bis 3.8.0 ab Stufe 60). */
    IRON_SKIN(Branch.GUARDIAN, 2, 0, 5, VITALITY, 5, 100, null, 0, () -> Items.IRON_BLOCK),
    TOUGHNESS(Branch.GUARDIAN, 2, 1, 20, VITALITY, 10, 1, Talent.TOUGHNESS, 0, () -> Items.IRON_CHESTPLATE),
    /** Standhaft: je Punkt 4 % Rückstoßfestigkeit. */
    STEADFAST(Branch.GUARDIAN, 3, -1, 10, VITALITY_MASTERY, 5, 300, null, 0, () -> Items.SHIELD),
    /** Feuerfest: Man brennt je Punkt 8 % kürzer. */
    FIREPROOF(Branch.GUARDIAN, 3, 0, 10, IRON_SKIN, 1, 120, null, 0, () -> Items.MAGMA_CREAM),
    TOUGHNESS_MASTERY(Branch.GUARDIAN, 3, 1, 20, TOUGHNESS, 20, 300, Talent.TOUGHNESS, 1, () -> Items.DIAMOND_CHESTPLATE),
    G_HP_1(Branch.GUARDIAN, 4, -1, Stat.HEALTH, 3, STEADFAST, 3, 300),
    G_ARMOR_1(Branch.GUARDIAN, 4, 0, Stat.ARMOR, 3, FIREPROOF, 3, 120),
    G_TOUGH_1(Branch.GUARDIAN, 4, 1, Stat.TOUGHNESS, 3, TOUGHNESS_MASTERY, 5, 300),
    /** Felsenfest: je Punkt 5 % weniger Rückstoß durch Explosionen. */
    BULWARK(Branch.GUARDIAN, 5, -1, 10, G_HP_1, 2, 300, null, 0, () -> Items.OBSIDIAN),
    /** Heldenherz (die Heldenkraft des Lebens): je Punkt ein Lebenspunkt, vierzig Punkte zwanzig Herzen. */
    HERO_HEART(Branch.GUARDIAN, 5, 0, 40, G_ARMOR_1, 2, 500, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.HEART_CRYSTAL.get()),
    /** Heldenhaut (die Heldenkraft der Härte): je Punkt 0,25 Rüstungshärte. */
    HERO_HIDE(Branch.GUARDIAN, 5, 1, 28, G_TOUGH_1, 2, 500, null, 0, () -> Items.ARMADILLO_SCUTE),
    G_SHIELD(Branch.GUARDIAN, 6, -1, Situation.SHIELD, 5, BULWARK, 5, 300),
    /**
     * Das Licht der Unsterblichkeit (bis 3.8.0 der Rang des Unsterblichen, Stufe 200): bewahrt einmal vor dem Tod – mit dem ersten
     * Punkt alle {@value HeroLevel#IMMORTAL_MINUTES} Minuten, mit jedem weiteren {@value #IMMORTAL_STEP} Minuten früher wieder –,
     * und wer in einer Kampfdimension fällt, behält, was er bei sich trägt.
     */
    IMMORTAL(Branch.GUARDIAN, 6, 0, 5, HERO_HEART, 20, 500, null, 0, () -> Items.TOTEM_OF_UNDYING),
    G_KNOCK_1(Branch.GUARDIAN, 6, 1, Stat.KNOCKBACK, 3, HERO_HIDE, 10, 500),
    VITALITY_GRAND(Branch.GUARDIAN, 7, -2, 40, G_SHIELD, 3, 800, Talent.VITALITY, 2, () -> Items.GLISTERING_MELON_SLICE),
    G_HP_2(Branch.GUARDIAN, 7, -1, Stat.HEALTH, 3, G_SHIELD, 3, 300),
    G_UNBROKEN(Branch.GUARDIAN, 7, 0, Situation.FULL_HEALTH, 5, IMMORTAL, 1, 550),
    G_ARMOR_2(Branch.GUARDIAN, 7, 1, Stat.ARMOR, 3, G_KNOCK_1, 2, 500),
    TOUGHNESS_GRAND(Branch.GUARDIAN, 7, 2, 40, G_KNOCK_1, 2, 800, Talent.TOUGHNESS, 2, () -> Items.NETHERITE_CHESTPLATE),
    /** Die Fähigkeit Letztes Gefecht (bis 3.8.0 ab Stufe 450). */
    LAST_STAND(Branch.GUARDIAN, 8, -1, 5, G_UNBROKEN, 3, 650, null, 0, () -> Items.CRYING_OBSIDIAN),
    G_HP_3(Branch.GUARDIAN, 8, 0, Stat.HEALTH, 3, G_UNBROKEN, 3, 550),
    G_TOUGH_2(Branch.GUARDIAN, 8, 1, Stat.TOUGHNESS, 3, G_ARMOR_2, 2, 500),
    /** Krone des Wächters: Dornenpanzer – wer dich im Nahkampf trifft, trifft sich selbst. */
    THORN_ARMOR(Branch.GUARDIAN, 9, 0, 1, G_HP_3, 3, 700, null, 3, () -> Items.CACTUS),

    // ---------------------------------------------------------------- Zauberklinge: der Runenritter
    /** Manastahl: Jeder Hieb gibt je Punkt ein halbes Mana zurück. */
    MANA_STRIKE(Branch.RUNEKNIGHT, 1, 0, 6, SPELLBLADE_3, 1, 1, null, 0, () -> Items.ECHO_SHARD),
    K_EDGE_1(Branch.RUNEKNIGHT, 2, 0, Stat.DAMAGE, 3, MANA_STRIKE, 2, 1),
    K_MANA_1(Branch.RUNEKNIGHT, 3, -1, Stat.MANA, 3, K_EDGE_1, 2, 20),
    K_FULLMANA(Branch.RUNEKNIGHT, 3, 0, Situation.FULL_MANA, 5, K_EDGE_1, 2, 60),
    K_ARMOR_1(Branch.RUNEKNIGHT, 3, 1, Stat.ARMOR, 3, K_EDGE_1, 2, 20),
    K_REGEN_1(Branch.RUNEKNIGHT, 4, -1, Stat.MANA_REGEN, 3, K_MANA_1, 2, 60),
    /** Runenwacht: Solange das Mana mindestens halb voll ist, je Punkt 3 % weniger Schaden. */
    RUNE_GUARD(Branch.RUNEKNIGHT, 4, 0, 5, K_FULLMANA, 3, 120, null, 0, () -> Items.CHAINMAIL_CHESTPLATE),
    K_TOUGH_1(Branch.RUNEKNIGHT, 4, 1, Stat.TOUGHNESS, 3, K_ARMOR_1, 2, 60),
    K_MANA_2(Branch.RUNEKNIGHT, 5, -1, Stat.MANA, 3, K_REGEN_1, 2, 150),
    K_UNDEAD(Branch.RUNEKNIGHT, 5, 0, Situation.UNDEAD, 5, RUNE_GUARD, 3, 200),
    K_HP_1(Branch.RUNEKNIGHT, 5, 1, Stat.HEALTH, 3, K_TOUGH_1, 2, 150),
    K_EDGE_2(Branch.RUNEKNIGHT, 6, 0, Stat.DAMAGE, 3, K_UNDEAD, 3, 300),
    K_SWING_1(Branch.RUNEKNIGHT, 7, -1, Stat.ATTACK_SPEED, 3, K_EDGE_2, 2, 400),
    K_EDGE_3(Branch.RUNEKNIGHT, 7, 0, Stat.DAMAGE, 3, K_EDGE_2, 2, 450),
    K_ARMOR_2(Branch.RUNEKNIGHT, 7, 1, Stat.ARMOR, 3, K_EDGE_2, 2, 400),
    /** Krone des Runenritters: Arkane Klinge – jeder Hieb trifft mit einem Hundertstel des höchsten Manas mehr. */
    ARCANE_BLADE(Branch.RUNEKNIGHT, 8, 0, 1, K_EDGE_3, 3, 650, null, 3, () -> Items.DIAMOND_SWORD),

    // ---------------------------------------------------------------- Zauberklinge: der Sturmrufer
    /** Zauberkraft: Zauber treffen je Punkt 4 % härter. */
    SPELL_POWER(Branch.STORMCALLER, 1, 0, 10, SPELLBLADE_3, 1, 1, null, 0, () -> Items.END_ROD),
    Q_SWING_1(Branch.STORMCALLER, 2, 0, Stat.ATTACK_SPEED, 3, SPELL_POWER, 3, 1),
    Q_MANA_1(Branch.STORMCALLER, 3, -1, Stat.MANA, 3, Q_SWING_1, 2, 20),
    Q_RAIN(Branch.STORMCALLER, 3, 0, Situation.RAIN, 5, Q_SWING_1, 2, 60),
    Q_SPEED_1(Branch.STORMCALLER, 3, 1, Stat.SPEED, 3, Q_SWING_1, 2, 20),
    Q_SPELL_1(Branch.STORMCALLER, 4, -1, Stat.SPELL, 3, Q_MANA_1, 2, 80),
    /** Blitzableiter: je Punkt 20 % weniger Schaden durch Blitze. */
    LIGHTNING_ROD(Branch.STORMCALLER, 4, 0, 5, Q_RAIN, 3, 120, null, 0, () -> Items.COPPER_INGOT),
    Q_EDGE_1(Branch.STORMCALLER, 4, 1, Stat.DAMAGE, 3, Q_SPEED_1, 2, 80),
    Q_REGEN_1(Branch.STORMCALLER, 5, -1, Stat.MANA_REGEN, 3, Q_SPELL_1, 2, 150),
    Q_EDGE_2(Branch.STORMCALLER, 5, 0, Stat.DAMAGE, 3, LIGHTNING_ROD, 2, 200),
    Q_SWING_2(Branch.STORMCALLER, 5, 1, Stat.ATTACK_SPEED, 3, Q_EDGE_1, 2, 150),
    Q_SPELL_2(Branch.STORMCALLER, 6, 0, Stat.SPELL, 3, Q_EDGE_2, 2, 300),
    Q_MANA_2(Branch.STORMCALLER, 7, -1, Stat.MANA, 3, Q_SPELL_2, 2, 400),
    Q_EDGE_3(Branch.STORMCALLER, 7, 0, Stat.DAMAGE, 3, Q_SPELL_2, 2, 450),
    Q_SPEED_2(Branch.STORMCALLER, 7, 1, Stat.SPEED, 3, Q_SPELL_2, 2, 400),
    /** Krone des Sturmrufers: Kettenblitz – Hiebe und Zauber rufen mitunter einen Blitz, der von Feind zu Feind springt. */
    CHAIN_LIGHTNING(Branch.STORMCALLER, 8, 0, 1, Q_EDGE_3, 3, 750, null, 3, () -> Items.LIGHTNING_ROD.weathering().unaffected()),

    // ---------------------------------------------------------------- Mystik: der Mystiker
    ARCANA(Branch.MYSTIC, 1, 0, 20, MYSTIC_3, 1, 1, Talent.ARCANA, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get()),
    ARCANA_MASTERY(Branch.MYSTIC, 2, -1, 20, ARCANA, 20, 300, Talent.ARCANA, 1, () -> Items.AMETHYST_CLUSTER),
    /** Klarer Geist: das Mana kommt je Punkt 4 % schneller wieder. */
    CLARITY(Branch.MYSTIC, 2, 0, 10, ARCANA, 5, 30, null, 0, () -> Items.GLOWSTONE_DUST),
    /** Manafluss: Zauber kosten je Punkt 2 % weniger Mana. */
    MANA_FLOW(Branch.MYSTIC, 2, 1, 10, ARCANA, 10, 1, null, 0, () -> Items.LAPIS_LAZULI),
    /** Manaquell: je Punkt 3 % Aussicht, dass ein Zauber gar kein Mana kostet. */
    WELLSPRING(Branch.MYSTIC, 3, -1, 10, ARCANA_MASTERY, 10, 300, null, 0, () -> Items.EXPERIENCE_BOTTLE),
    /** Die Fähigkeit Zweiter Atem (bis 3.8.0 ab Stufe 100). */
    SECOND_WIND(Branch.MYSTIC, 3, 0, 5, CLARITY, 3, 150, null, 0, () -> Items.GHAST_TEAR),
    /** Runenkunde: Eine Rune zu setzen kostet je Punkt eine Stufe weniger (fünf werden bis zu zwei). */
    RUNE_LORE(Branch.MYSTIC, 3, 1, 3, MANA_FLOW, 5, 1, null, 0, () -> io.github.sirschrolli.kingdomsatwar.registry.Runes.BLANK.get()),
    Y_MANA_1(Branch.MYSTIC, 4, -1, Stat.MANA, 3, WELLSPRING, 3, 300),
    Y_REGEN_1(Branch.MYSTIC, 4, 0, Stat.MANA_REGEN, 3, SECOND_WIND, 1, 150),
    Y_SPELL_1(Branch.MYSTIC, 4, 1, Stat.SPELL, 3, RUNE_LORE, 1, 60),
    ARCANA_GRAND(Branch.MYSTIC, 5, -1, 40, Y_MANA_1, 2, 800, Talent.ARCANA, 2, () -> Items.END_CRYSTAL),
    /** Heldengeist (die Heldenkraft des Manas): je Punkt 10 Mana und 2,5 % schnellere Erholung. */
    HERO_SPIRIT(Branch.MYSTIC, 5, 0, 40, Y_REGEN_1, 2, 500, null, 0, () -> Items.ENDER_EYE),
    Y_ILLAGER(Branch.MYSTIC, 5, 1, Situation.ILLAGER, 5, Y_SPELL_1, 2, 150),
    Y_MANA_2(Branch.MYSTIC, 6, -1, Stat.MANA, 3, ARCANA_GRAND, 10, 800),
    /** Manaschild: je Punkt 2 % jedes Treffers zahlt das Mana statt des Lebens (vier Mana je Lebenspunkt). */
    MANA_SHIELD(Branch.MYSTIC, 6, 0, 10, HERO_SPIRIT, 10, 500, null, 0, () -> Items.SHULKER_SHELL),
    Y_FOREIGN(Branch.MYSTIC, 6, 1, Situation.FOREIGN, 5, Y_ILLAGER, 3, 300),
    Y_REGEN_2(Branch.MYSTIC, 7, 0, Stat.MANA_REGEN, 3, MANA_SHIELD, 3, 500),
    /** Krone des Mystikers: Seelenquell – fällt man unter ein Viertel der Lebenspunkte, wird Mana zu Leben. */
    SOUL_WELL(Branch.MYSTIC, 8, 0, 1, Y_REGEN_2, 3, 650, null, 3, () -> Items.SOUL_LANTERN),

    // ---------------------------------------------------------------- Mystik: der Sterndeuter
    /** Sternenglück: nachts je Punkt 0,5 Glück. */
    STAR_LUCK(Branch.STARGAZER, 1, 0, 5, MYSTIC_3, 1, 1, null, 0, () -> Items.NETHER_STAR),
    Z_NIGHT(Branch.STARGAZER, 2, 0, Situation.NIGHT, 5, STAR_LUCK, 2, 20),
    Z_MANA_1(Branch.STARGAZER, 3, -1, Stat.MANA, 3, Z_NIGHT, 2, 30),
    Z_XP_1(Branch.STARGAZER, 3, 0, Stat.XP, 3, Z_NIGHT, 2, 40),
    Z_LUCK_1(Branch.STARGAZER, 3, 1, Stat.LUCK, 3, Z_NIGHT, 2, 30),
    Z_REGEN_1(Branch.STARGAZER, 4, -1, Stat.MANA_REGEN, 3, Z_MANA_1, 2, 80),
    /** Nachtauge: nachts und unter der Erde sieht man wie am Tag. */
    STARSIGHT(Branch.STARGAZER, 4, 0, 1, Z_XP_1, 2, 150, null, 0, () -> Items.GLOW_BERRIES),
    Z_SPEED_1(Branch.STARGAZER, 4, 1, Stat.SPEED, 3, Z_LUCK_1, 2, 80),
    Z_SPELL_1(Branch.STARGAZER, 5, -1, Stat.SPELL, 3, Z_REGEN_1, 2, 200),
    Z_MOON(Branch.STARGAZER, 5, 0, Situation.FULL_MOON, 5, STARSIGHT, 1, 250),
    Z_EDGE_1(Branch.STARGAZER, 5, 1, Stat.DAMAGE, 3, Z_SPEED_1, 2, 200),
    Z_XP_2(Branch.STARGAZER, 6, 0, Stat.XP, 3, Z_MOON, 3, 350),
    Z_MANA_2(Branch.STARGAZER, 7, -1, Stat.MANA, 3, Z_XP_2, 2, 450),
    Z_EDGE_2(Branch.STARGAZER, 7, 0, Stat.DAMAGE, 3, Z_XP_2, 2, 500),
    Z_LUCK_2(Branch.STARGAZER, 7, 1, Stat.LUCK, 3, Z_XP_2, 2, 450),
    /** Krone des Sterndeuters: Sternschnuppe – nachts fällt mitunter ein Stern auf den Feind. */
    SHOOTING_STAR(Branch.STARGAZER, 8, 0, 1, Z_EDGE_2, 3, 700, null, 3, () -> Items.FIREWORK_STAR),

    // ---------------------------------------------------------------- Mystik: der Glücksritter
    FORTUNE(Branch.FORTUNE, 1, 0, 20, MYSTIC_3, 1, 1, Talent.FORTUNE, 0, () -> Items.RABBIT_FOOT),
    FORTUNE_MASTERY(Branch.FORTUNE, 2, -1, 20, FORTUNE, 20, 300, Talent.FORTUNE, 1, () -> Items.DIAMOND),
    /** Lernbegierig: je Punkt 1 % mehr Heldenerfahrung. */
    LEARNER(Branch.FORTUNE, 2, 0, 10, FORTUNE, 5, 50, null, 0, () -> Items.BOOK),
    /** Segensglück: Dungeons, die man öffnet, haben je Punkt 2 % öfter einen Segen; bei der Wahrsagerin je Punkt 4 % Aussicht, einen Fluch neu zu ziehen. */
    BLESSED(Branch.FORTUNE, 2, 1, 10, FORTUNE, 10, 1, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.Fortune.card(io.github.sirschrolli.kingdomsatwar.fortune.TarotCard.STAR).get()),
    /** Schatzsucher: Monster lassen je Punkt mit 3 % Aussicht eine Münze fallen. */
    TREASURE_HUNTER(Branch.FORTUNE, 3, -1, 10, FORTUNE_MASTERY, 10, 300, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.GOLD_COIN.get()),
    F_XP_1(Branch.FORTUNE, 3, 0, Stat.XP, 3, LEARNER, 3, 60),
    /** Feilschen: Händler geben je Punkt 1,5 % Rabatt. */
    HAGGLER(Branch.FORTUNE, 3, 1, 10, BLESSED, 5, 1, null, 0,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.SILVER_COIN.get()),
    F_LUCK_1(Branch.FORTUNE, 4, -1, Stat.LUCK, 3, TREASURE_HUNTER, 3, 300),
    F_EDGE_1(Branch.FORTUNE, 4, 0, Stat.DAMAGE, 3, F_XP_1, 2, 100),
    F_LUCK_2(Branch.FORTUNE, 4, 1, Stat.LUCK, 3, HAGGLER, 3, 80),
    FORTUNE_GRAND(Branch.FORTUNE, 5, -1, 40, F_LUCK_1, 2, 800, Talent.FORTUNE, 2, () -> Items.EMERALD),
    F_XP_2(Branch.FORTUNE, 5, 0, Stat.XP, 3, F_EDGE_1, 2, 200),
    F_SPEED_1(Branch.FORTUNE, 5, 1, Stat.SPEED, 3, F_LUCK_2, 2, 150),
    F_LUCK_3(Branch.FORTUNE, 6, 0, Stat.LUCK, 3, F_XP_2, 2, 300),
    F_EDGE_2(Branch.FORTUNE, 7, 0, Stat.DAMAGE, 3, F_LUCK_3, 2, 400),
    /** Krone des Glücksritters: Goldregen – erschlagene Monster lassen mitunter alles doppelt fallen, und Münzen regnen. */
    GOLDEN_RAIN(Branch.FORTUNE, 8, 0, 1, F_EDGE_2, 3, 500, null, 3, () -> Items.GOLD_BLOCK),

    // ---------------------------------------------------------------- Alchemie: der Alchemist
    /** Trankkunde: Was man trinkt, wirkt je Punkt 5 % länger. */
    POTION_TIME(Branch.ALCHEMIST, 1, 0, 10, ALCHEMY_3, 1, 1, null, 0, () -> Items.BREWING_STAND),
    L_HP_1(Branch.ALCHEMIST, 2, 0, Stat.HEALTH, 3, POTION_TIME, 3, 1),
    L_MANA_1(Branch.ALCHEMIST, 3, -1, Stat.MANA, 3, L_HP_1, 2, 30),
    /** Heilkunde: Jede Heilung wirkt je Punkt 3 % stärker. */
    HEALING_POWER(Branch.ALCHEMIST, 3, 0, 10, L_HP_1, 2, 60, null, 0, () -> Items.HONEY_BOTTLE),
    L_LUCK_1(Branch.ALCHEMIST, 3, 1, Stat.LUCK, 3, L_HP_1, 2, 30),
    L_AFFLICT(Branch.ALCHEMIST, 4, -1, Situation.AFFLICTED, 5, L_MANA_1, 2, 100),
    L_HP_2(Branch.ALCHEMIST, 4, 0, Stat.HEALTH, 3, HEALING_POWER, 3, 120),
    L_NETHER(Branch.ALCHEMIST, 4, 1, Situation.NETHER, 5, L_LUCK_1, 2, 100),
    L_EDGE_1(Branch.ALCHEMIST, 5, -1, Stat.DAMAGE, 3, L_AFFLICT, 3, 200),
    L_REGEN_1(Branch.ALCHEMIST, 5, 0, Stat.MANA_REGEN, 3, L_HP_2, 2, 200),
    L_TOUGH_1(Branch.ALCHEMIST, 5, 1, Stat.TOUGHNESS, 3, L_NETHER, 3, 200),
    L_HP_3(Branch.ALCHEMIST, 6, 0, Stat.HEALTH, 3, L_REGEN_1, 2, 300),
    L_EDGE_2(Branch.ALCHEMIST, 7, -1, Stat.DAMAGE, 3, L_HP_3, 2, 350),
    L_LUCK_2(Branch.ALCHEMIST, 7, 0, Stat.LUCK, 3, L_HP_3, 2, 380),
    L_ARMOR_1(Branch.ALCHEMIST, 7, 1, Stat.ARMOR, 3, L_HP_3, 2, 350),
    /** Krone des Alchemisten: Ewiger Trank – Tränke wirken doppelt so lange, und mitunter bleibt die Flasche voll. */
    ETERNAL_DRAUGHT(Branch.ALCHEMIST, 8, 0, 1, L_LUCK_2, 3, 450, null, 3, () -> Items.DRAGON_BREATH),

    // ---------------------------------------------------------------- Alchemie: der Verzauberer
    /** Belesenheit: Erfahrungskugeln bringen je Punkt 5 % mehr. */
    ORB_BONUS(Branch.ENCHANTER, 1, 0, 10, ALCHEMY_3, 1, 1, null, 0, () -> Items.ENCHANTING_TABLE),
    E_MANA_1(Branch.ENCHANTER, 2, 0, Stat.MANA, 3, ORB_BONUS, 3, 1),
    E_XP_1(Branch.ENCHANTER, 3, -1, Stat.XP, 3, E_MANA_1, 2, 30),
    /** Zauberschutz: je Punkt 4 % weniger Schaden durch Zauber und Magie. */
    SPELL_WARD(Branch.ENCHANTER, 3, 0, 5, E_MANA_1, 2, 60, null, 0, () -> Items.ENCHANTED_BOOK),
    E_LUCK_1(Branch.ENCHANTER, 3, 1, Stat.LUCK, 3, E_MANA_1, 2, 30),
    E_REGEN_1(Branch.ENCHANTER, 4, -1, Stat.MANA_REGEN, 3, E_XP_1, 2, 100),
    E_ARMOR_1(Branch.ENCHANTER, 4, 0, Stat.ARMOR, 3, SPELL_WARD, 3, 120),
    E_SPELL_1(Branch.ENCHANTER, 4, 1, Stat.SPELL, 3, E_LUCK_1, 2, 100),
    E_MANA_2(Branch.ENCHANTER, 5, -1, Stat.MANA, 3, E_REGEN_1, 2, 200),
    E_EDGE_1(Branch.ENCHANTER, 5, 0, Stat.DAMAGE, 3, E_ARMOR_1, 2, 200),
    E_XP_2(Branch.ENCHANTER, 5, 1, Stat.XP, 3, E_SPELL_1, 2, 200),
    E_TOUGH_1(Branch.ENCHANTER, 6, 0, Stat.TOUGHNESS, 3, E_EDGE_1, 2, 300),
    E_SPELL_2(Branch.ENCHANTER, 7, -1, Stat.SPELL, 3, E_TOUGH_1, 2, 350),
    E_LUCK_2(Branch.ENCHANTER, 7, 0, Stat.LUCK, 3, E_TOUGH_1, 2, 380),
    E_HP_1(Branch.ENCHANTER, 7, 1, Stat.HEALTH, 3, E_TOUGH_1, 2, 350),
    /** Krone des Verzauberers: Weisheit der Alten – Erfahrungskugeln bringen doppelt so viel. */
    ANCIENT_WISDOM(Branch.ENCHANTER, 8, 0, 1, E_LUCK_2, 3, 400, null, 3, () -> Items.BOOKSHELF),

    // ---------------------------------------------------------------- Handwerk: der Schmied
    /** Schmiedekunst: Am Schmiedeamboss sind die Zonen je Punkt 3 % breiter. */
    SMITHING(Branch.SMITH, 1, 0, 10, CRAFT_3, 1, 1, null, 0, () -> Items.ANVIL),
    H_ARMOR_1(Branch.SMITH, 2, 0, Stat.ARMOR, 3, SMITHING, 3, 1),
    /** Meisterschmied: je Punkt 2 % Aussicht, dass ein geschmiedetes Stück eine Güte besser wird. */
    MASTER_SMITH(Branch.SMITH, 3, -1, 10, H_ARMOR_1, 2, 1, null, 0, () -> Items.NETHERITE_INGOT),
    /** Rüstschmied: je Punkt 2 % mehr Rüstung. */
    ARMORSMITH(Branch.SMITH, 3, 0, 10, H_ARMOR_1, 2, 60, null, 0, () -> Items.SMITHING_TABLE),
    H_EDGE_1(Branch.SMITH, 3, 1, Stat.DAMAGE, 3, H_ARMOR_1, 2, 20),
    H_TOUGH_1(Branch.SMITH, 4, -1, Stat.TOUGHNESS, 3, MASTER_SMITH, 3, 80),
    H_BURN(Branch.SMITH, 4, 0, Situation.BURNING, 5, ARMORSMITH, 3, 120),
    H_EDGE_2(Branch.SMITH, 4, 1, Stat.DAMAGE, 3, H_EDGE_1, 2, 80),
    H_HP_1(Branch.SMITH, 5, -1, Stat.HEALTH, 3, H_TOUGH_1, 2, 200),
    H_ARMOR_2(Branch.SMITH, 5, 0, Stat.ARMOR, 3, H_BURN, 3, 200),
    H_SWING_1(Branch.SMITH, 5, 1, Stat.ATTACK_SPEED, 3, H_EDGE_2, 2, 200),
    H_TOUGH_2(Branch.SMITH, 6, 0, Stat.TOUGHNESS, 3, H_ARMOR_2, 2, 300),
    H_KNOCK_1(Branch.SMITH, 7, -1, Stat.KNOCKBACK, 3, H_TOUGH_2, 2, 350),
    H_EDGE_3(Branch.SMITH, 7, 0, Stat.DAMAGE, 3, H_TOUGH_2, 2, 380),
    H_ARMOR_3(Branch.SMITH, 7, 1, Stat.ARMOR, 3, H_TOUGH_2, 2, 350),
    /** Krone des Schmieds: Meisterstück – jedes gelungene Stück gerät eine Güte besser. */
    MASTERWORK(Branch.SMITH, 8, 0, 1, H_EDGE_3, 3, 450, null, 3, () -> Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),

    // ---------------------------------------------------------------- Handwerk: der Bergmann
    MINING(Branch.MINER, 1, 0, 20, CRAFT_3, 1, 1, Talent.MINING, 0, () -> Items.IRON_PICKAXE),
    MINING_MASTERY(Branch.MINER, 2, -1, 20, MINING, 20, 300, Talent.MINING, 1, () -> Items.DIAMOND_PICKAXE),
    /** Werkzeuggeschick: Werkzeuge bauen je Punkt so viel schneller ab wie eine Stufe Effizienz am Anfang. */
    TOOLCRAFT(Branch.MINER, 2, 0, 10, MINING, 5, 80, null, 0, () -> Items.GRINDSTONE),
    B_MINE_1(Branch.MINER, 2, 1, Stat.MINING, 3, MINING, 10, 20),
    B_DEEP(Branch.MINER, 3, -1, Situation.UNDERGROUND, 5, MINING_MASTERY, 5, 300),
    /** Steinbrecher: je Punkt 3 % schneller abbauen – alles, mit jedem Werkzeug. */
    STONEBREAKER(Branch.MINER, 3, 0, 10, TOOLCRAFT, 3, 200, null, 0, () -> Items.TNT),
    B_ARMOR_1(Branch.MINER, 3, 1, Stat.ARMOR, 3, B_MINE_1, 2, 40),
    B_SPIDER(Branch.MINER, 4, -1, Situation.ARTHROPOD, 5, B_DEEP, 3, 300),
    B_MINE_2(Branch.MINER, 4, 0, Stat.MINING, 3, STONEBREAKER, 3, 200),
    B_HP_1(Branch.MINER, 4, 1, Stat.HEALTH, 3, B_ARMOR_1, 2, 80),
    MINING_GRAND(Branch.MINER, 5, -1, 40, B_SPIDER, 3, 800, Talent.MINING, 2, () -> Items.NETHERITE_PICKAXE),
    B_EDGE_1(Branch.MINER, 5, 0, Stat.DAMAGE, 3, B_MINE_2, 2, 250),
    B_LUCK_1(Branch.MINER, 5, 1, Stat.LUCK, 3, B_HP_1, 2, 150),
    B_MINE_3(Branch.MINER, 6, 0, Stat.MINING, 3, B_EDGE_1, 2, 280),
    /** Krone des Bergmanns: Erzader – die Spitzhacke baut eine ganze Ader ab. */
    ORE_VEIN(Branch.MINER, 7, 0, 1, B_MINE_3, 3, 300, null, 3, () -> Items.DIAMOND_ORE),

    // ---------------------------------------------------------------- Handwerk: der Holzfäller
    WOODCUTTING(Branch.WOODCUTTER, 1, 0, 20, CRAFT_3, 1, 1, Talent.WOODCUTTING, 0, () -> Items.IRON_AXE),
    WOODCUTTING_MASTERY(Branch.WOODCUTTER, 2, -1, 20, WOODCUTTING, 20, 300, Talent.WOODCUTTING, 1, () -> Items.DIAMOND_AXE),
    /** Weitgriff: je Punkt 0,15 Blöcke weiter bauen und abbauen. */
    BUILDER(Branch.WOODCUTTER, 2, 0, 10, WOODCUTTING, 5, 40, null, 0, () -> Items.SCAFFOLDING),
    /** Förster: Wer einen Stamm fällt, findet je Punkt mit 3 % Aussicht einen Setzling dieses Baums. */
    FORESTER(Branch.WOODCUTTER, 2, 1, 10, WOODCUTTING, 10, 1, null, 0, () -> Items.OAK_SAPLING),
    O_EDGE_1(Branch.WOODCUTTER, 3, -1, Stat.DAMAGE, 3, WOODCUTTING_MASTERY, 5, 300),
    O_SPEED_1(Branch.WOODCUTTER, 3, 0, Stat.SPEED, 3, BUILDER, 3, 60),
    /** Zimmermann: Bretter und Stöcke geraten je Punkt 5 % reichlicher. */
    CARPENTER(Branch.WOODCUTTER, 3, 1, 10, FORESTER, 5, 1, null, 0, () -> Items.CRAFTING_TABLE),
    WOODCUTTING_GRAND(Branch.WOODCUTTER, 4, -1, 40, O_EDGE_1, 2, 800, Talent.WOODCUTTING, 2, () -> Items.GOLDEN_AXE),
    O_MINE_1(Branch.WOODCUTTER, 4, 0, Stat.MINING, 3, O_SPEED_1, 2, 100),
    O_HP_1(Branch.WOODCUTTER, 4, 1, Stat.HEALTH, 3, CARPENTER, 3, 80),
    O_EDGE_2(Branch.WOODCUTTER, 5, 0, Stat.DAMAGE, 3, O_MINE_1, 2, 200),
    O_LUCK_1(Branch.WOODCUTTER, 5, 1, Stat.LUCK, 3, O_HP_1, 2, 150),
    O_MINE_2(Branch.WOODCUTTER, 6, 0, Stat.MINING, 3, O_EDGE_2, 2, 250),
    /** Krone des Holzfällers: Baumfäller – die Axt fällt den ganzen Baum. */
    TIMBER(Branch.WOODCUTTER, 7, 0, 1, O_MINE_2, 3, 300, null, 3, () -> Items.OAK_LOG),

    // ---------------------------------------------------------------- Siedlung: der Koch
    /** Kochkunst: Essen sättigt je Punkt 5 % mehr. */
    COOKING(Branch.COOK, 1, 0, 10, SETTLER_3, 1, 1, null, 0, () -> Items.RABBIT_STEW),
    C_HP_1(Branch.COOK, 2, 0, Stat.HEALTH, 3, COOKING, 3, 1),
    C_ARMOR_1(Branch.COOK, 3, -1, Stat.ARMOR, 3, C_HP_1, 2, 20),
    /** Feinschmecker: Jede Mahlzeit heilt je Punkt einen halben Lebenspunkt. */
    GOURMET(Branch.COOK, 3, 0, 5, C_HP_1, 2, 60, null, 0, () -> Items.CAKE),
    C_EDGE_1(Branch.COOK, 3, 1, Stat.DAMAGE, 3, C_HP_1, 2, 20),
    C_HP_2(Branch.COOK, 4, -1, Stat.HEALTH, 3, C_ARMOR_1, 2, 80),
    C_FULL(Branch.COOK, 4, 0, Situation.FULL_FOOD, 5, GOURMET, 2, 120),
    C_SPEED_1(Branch.COOK, 4, 1, Stat.SPEED, 3, C_EDGE_1, 2, 80),
    C_TOUGH_1(Branch.COOK, 5, -1, Stat.TOUGHNESS, 3, C_HP_2, 2, 200),
    C_HEAL_1(Branch.COOK, 5, 0, Stat.HEAL, 3, C_FULL, 3, 200),
    C_EDGE_2(Branch.COOK, 5, 1, Stat.DAMAGE, 3, C_SPEED_1, 2, 200),
    C_HP_3(Branch.COOK, 6, 0, Stat.HEALTH, 3, C_HEAL_1, 2, 300),
    C_LUCK_1(Branch.COOK, 7, -1, Stat.LUCK, 3, C_HP_3, 2, 330),
    C_EDGE_3(Branch.COOK, 7, 0, Stat.DAMAGE, 3, C_HP_3, 2, 350),
    C_ARMOR_2(Branch.COOK, 7, 1, Stat.ARMOR, 3, C_HP_3, 2, 330),
    /** Krone des Kochs: Festmahl – jede Mahlzeit stärkt eine Minute lang mit einer guten Wirkung. */
    FEAST(Branch.COOK, 8, 0, 1, C_EDGE_3, 3, 400, null, 3, () -> Items.PUMPKIN_PIE),

    // ---------------------------------------------------------------- Siedlung: der Hirte
    /** Hirte: Beim Züchten kommen je Punkt mit 4 % Aussicht Zwillinge. */
    HERDER(Branch.HERDSMAN, 1, 0, 10, SETTLER_3, 1, 1, null, 0, () -> Items.LEAD),
    X_HP_1(Branch.HERDSMAN, 2, 0, Stat.HEALTH, 3, HERDER, 3, 1),
    X_SPEED_1(Branch.HERDSMAN, 3, -1, Stat.SPEED, 3, X_HP_1, 2, 20),
    /** Reiche Ernte vom Vieh: Tiere lassen je Punkt mit 10 % Aussicht noch einmal Fleisch, Leder und Wolle fallen. */
    ANIMAL_YIELD(Branch.HERDSMAN, 3, 0, 5, X_HP_1, 2, 60, null, 0, () -> Items.WOOL.pick(DyeColor.WHITE)),
    X_KNOCK_1(Branch.HERDSMAN, 3, 1, Stat.KNOCKBACK, 3, X_HP_1, 2, 20),
    X_LUCK_1(Branch.HERDSMAN, 4, -1, Stat.LUCK, 3, X_SPEED_1, 2, 80),
    X_MOUNT(Branch.HERDSMAN, 4, 0, Situation.MOUNTED, 5, ANIMAL_YIELD, 2, 120),
    X_ARMOR_1(Branch.HERDSMAN, 4, 1, Stat.ARMOR, 3, X_KNOCK_1, 2, 80),
    X_SPEED_2(Branch.HERDSMAN, 5, -1, Stat.SPEED, 3, X_LUCK_1, 2, 150),
    X_EDGE_1(Branch.HERDSMAN, 5, 0, Stat.DAMAGE, 3, X_MOUNT, 3, 200),
    X_HP_2(Branch.HERDSMAN, 5, 1, Stat.HEALTH, 3, X_ARMOR_1, 2, 150),
    X_HEAL_1(Branch.HERDSMAN, 6, 0, Stat.HEAL, 3, X_EDGE_1, 2, 250),
    X_HP_3(Branch.HERDSMAN, 7, 0, Stat.HEALTH, 3, X_HEAL_1, 2, 300),
    /** Krone des Hirten: Fruchtbare Herde – beim Züchten immer Zwillinge, und die Jungen wachsen doppelt so schnell. */
    HERD_BLESSING(Branch.HERDSMAN, 8, 0, 1, X_HP_3, 3, 350, null, 3, () -> Items.HAY_BLOCK),

    // ---------------------------------------------------------------- Natur: der Bauer
    FARMING(Branch.FARMER, 1, 0, 20, NATURE_3, 1, 1, Talent.FARMING, 0, () -> Items.IRON_HOE),
    FARMING_MASTERY(Branch.FARMER, 2, -1, 20, FARMING, 20, 300, Talent.FARMING, 1, () -> Items.GOLDEN_CARROT),
    A_HP_1(Branch.FARMER, 2, 0, Stat.HEALTH, 3, FARMING, 5, 1),
    A_LUCK_1(Branch.FARMER, 2, 1, Stat.LUCK, 3, FARMING, 10, 20),
    A_SPEED_1(Branch.FARMER, 3, -1, Stat.SPEED, 3, FARMING_MASTERY, 5, 300),
    A_DAY(Branch.FARMER, 3, 0, Situation.DAY, 5, A_HP_1, 2, 60),
    A_HEAL_1(Branch.FARMER, 3, 1, Stat.HEAL, 3, A_LUCK_1, 2, 60),
    FARMING_GRAND(Branch.FARMER, 4, -1, 40, A_SPEED_1, 2, 800, Talent.FARMING, 2, () -> Items.NETHERITE_HOE),
    A_EDGE_1(Branch.FARMER, 4, 0, Stat.DAMAGE, 3, A_DAY, 3, 120),
    A_HP_2(Branch.FARMER, 4, 1, Stat.HEALTH, 3, A_HEAL_1, 2, 120),
    A_LUCK_2(Branch.FARMER, 5, 0, Stat.LUCK, 3, A_EDGE_1, 2, 200),
    A_ARMOR_1(Branch.FARMER, 5, 1, Stat.ARMOR, 3, A_HP_2, 2, 150),
    /** Krone des Bauern: Große Ernte – wer ein reifes Feld mit der Hacke erntet, erntet alles Reife ringsum mit. */
    HARVEST(Branch.FARMER, 6, 0, 1, A_LUCK_2, 3, 300, null, 3, () -> Items.WHEAT),

    // ---------------------------------------------------------------- Natur: der Druide
    /** Grüner Daumen: Pflanzen um den Helden wachsen je Punkt schneller. */
    GROWTH(Branch.DRUID, 1, 0, 10, NATURE_3, 1, 1, null, 0, () -> Items.BONE_MEAL),
    D_HP_1(Branch.DRUID, 2, 0, Stat.HEALTH, 3, GROWTH, 3, 1),
    D_ARMOR_1(Branch.DRUID, 3, -1, Stat.ARMOR, 3, D_HP_1, 2, 20),
    /** Selbstheilung: alle fünf Sekunden je Punkt 0,2 Lebenspunkte. */
    MENDING_FLESH(Branch.DRUID, 3, 0, 5, D_HP_1, 2, 60, null, 0, () -> Items.MOSS_BLOCK),
    D_LUCK_1(Branch.DRUID, 3, 1, Stat.LUCK, 3, D_HP_1, 2, 20),
    D_TOUGH_1(Branch.DRUID, 4, -1, Stat.TOUGHNESS, 3, D_ARMOR_1, 2, 80),
    D_FOREST(Branch.DRUID, 4, 0, Situation.FOREST, 5, MENDING_FLESH, 2, 120),
    /** Giftfest: je Punkt 15 % Aussicht, dass Gift, Verdorren, Blutung oder Hunger gar nicht wirken. */
    POISON_WARD(Branch.DRUID, 4, 1, 5, D_LUCK_1, 2, 100, null, 0, () -> Items.MILK_BUCKET),
    D_HP_2(Branch.DRUID, 5, -1, Stat.HEALTH, 3, D_TOUGH_1, 2, 150),
    D_HEAL_1(Branch.DRUID, 5, 0, Stat.HEAL, 3, D_FOREST, 3, 200),
    D_REGEN_1(Branch.DRUID, 5, 1, Stat.MANA_REGEN, 3, POISON_WARD, 2, 150),
    D_EDGE_1(Branch.DRUID, 6, 0, Stat.DAMAGE, 3, D_HEAL_1, 2, 300),
    D_HP_3(Branch.DRUID, 7, -1, Stat.HEALTH, 3, D_EDGE_1, 2, 350),
    D_HEAL_2(Branch.DRUID, 7, 0, Stat.HEAL, 3, D_EDGE_1, 2, 400),
    D_ARMOR_2(Branch.DRUID, 7, 1, Stat.ARMOR, 3, D_EDGE_1, 2, 350),
    /** Krone des Druiden: Wurzelkraft – auf natürlichem Boden heilt man, und Pflanzen ringsum wachsen. */
    ROOT_POWER(Branch.DRUID, 8, 0, 1, D_HEAL_2, 3, 500, null, 3, () -> Items.MANGROVE_ROOTS),

    // ---------------------------------------------------------------- Natur: der Angler
    FISHING(Branch.ANGLER, 1, 0, 20, NATURE_3, 1, 1, Talent.FISHING, 0, () -> Items.FISHING_ROD),
    FISHING_MASTERY(Branch.ANGLER, 2, -1, 20, FISHING, 20, 300, Talent.FISHING, 1, () -> Items.TROPICAL_FISH),
    N_LUCK_1(Branch.ANGLER, 2, 0, Stat.LUCK, 3, FISHING, 5, 1),
    /** Seefahrer: je Punkt länger Atem unter Wasser (wie Atmung). */
    SEAFARER(Branch.ANGLER, 2, 1, 3, FISHING, 10, 1, null, 0, () -> Items.TURTLE_HELMET),
    /** Schatzangler: je Punkt 0,15 Glück beim Angeln. */
    TREASURE_ANGLER(Branch.ANGLER, 3, -1, 5, FISHING_MASTERY, 5, 300, null, 0, () -> Items.HEART_OF_THE_SEA),
    N_WATER(Branch.ANGLER, 3, 0, Situation.IN_WATER, 5, N_LUCK_1, 2, 60),
    /** Schwimmer: je Punkt 5 % schneller schwimmen. */
    SWIMMER(Branch.ANGLER, 3, 1, 10, SEAFARER, 2, 60, null, 0, () -> Items.KELP),
    FISHING_GRAND(Branch.ANGLER, 4, -1, 40, TREASURE_ANGLER, 3, 800, Talent.FISHING, 2, () -> Items.NAUTILUS_SHELL),
    N_HP_1(Branch.ANGLER, 4, 0, Stat.HEALTH, 3, N_WATER, 3, 120),
    /** Taucher: unter Wasser je Punkt schneller abbauen (mit zehn Punkten wie an Land). */
    DIVER(Branch.ANGLER, 4, 1, 10, SWIMMER, 5, 150, null, 0, () -> Items.CONDUIT),
    N_AQUATIC(Branch.ANGLER, 5, 0, Situation.AQUATIC, 5, N_HP_1, 2, 200),
    N_SPEED_1(Branch.ANGLER, 5, 1, Stat.SPEED, 3, DIVER, 3, 200),
    N_EDGE_1(Branch.ANGLER, 6, 0, Stat.DAMAGE, 3, N_AQUATIC, 3, 250),
    /** Krone des Anglers: Kind des Meeres – unter Wasser atmet man ewig, sieht klar und schwimmt wie ein Delfin. */
    SEA_CHILD(Branch.ANGLER, 7, 0, 1, N_EDGE_1, 3, 350, null, 3, () -> Items.TROPICAL_FISH_BUCKET),

    // ---------------------------------------------------------------- Jagd: der Tierbändiger
    /** Rudelstärke: Eigene Tiere, Drachen und Soldaten treffen je Punkt 3 % härter. */
    PACK_DAMAGE(Branch.TAMER, 1, 0, 10, HUNT_3, 1, 1, null, 0, () -> Items.NAME_TAG),
    T_HP_1(Branch.TAMER, 2, 0, Stat.HEALTH, 3, PACK_DAMAGE, 3, 1),
    T_KNOCK_1(Branch.TAMER, 3, -1, Stat.KNOCKBACK, 3, T_HP_1, 2, 20),
    /** Treue Gefährten: Eigene Tiere, Drachen und Soldaten nehmen je Punkt 3 % weniger Schaden. */
    PACK_ARMOR(Branch.TAMER, 3, 0, 10, T_HP_1, 2, 40, null, 0, () -> Items.IRON_HORSE_ARMOR),
    /** Streicheln (bis 3.8.0 die Belohnung der Legende, Stufe 100): Tiere, Soldaten und Drachen tätscheln. */
    PAT(Branch.TAMER, 3, 1, 1, T_HP_1, 1, 100, null, 0, () -> Items.COOKIE),
    T_SPEED_1(Branch.TAMER, 4, -1, Stat.SPEED, 3, T_KNOCK_1, 2, 80),
    T_EDGE_1(Branch.TAMER, 4, 0, Stat.DAMAGE, 3, PACK_ARMOR, 3, 120),
    T_ARMOR_1(Branch.TAMER, 4, 1, Stat.ARMOR, 3, PAT, 1, 120),
    T_HEAL_1(Branch.TAMER, 5, -1, Stat.HEAL, 3, T_SPEED_1, 2, 200),
    T_HP_2(Branch.TAMER, 5, 0, Stat.HEALTH, 3, T_EDGE_1, 2, 200),
    T_TOUGH_1(Branch.TAMER, 5, 1, Stat.TOUGHNESS, 3, T_ARMOR_1, 2, 150),
    T_EDGE_2(Branch.TAMER, 6, 0, Stat.DAMAGE, 3, T_HP_2, 2, 300),
    T_LUCK_1(Branch.TAMER, 7, -1, Stat.LUCK, 3, T_EDGE_2, 2, 400),
    T_HP_3(Branch.TAMER, 7, 0, Stat.HEALTH, 3, T_EDGE_2, 2, 450),
    T_ARMOR_2(Branch.TAMER, 7, 1, Stat.ARMOR, 3, T_EDGE_2, 2, 400),
    /** Krone des Tierbändigers: Rudelführer – die Eigenen treffen ein Viertel härter, nehmen ein Fünftel weniger und heilen sich. */
    PACK_LEADER(Branch.TAMER, 8, 0, 1, T_HP_3, 3, 600, null, 3, () -> Items.WOLF_ARMOR),

    // ---------------------------------------------------------------- Jagd: der Jäger
    /** Fährtenleser: Wen man trifft, der leuchtet je Punkt eine Sekunde lang durch Wände. */
    HUNT_TRACK(Branch.HUNTER, 1, 0, 5, HUNT_3, 1, 1, null, 0, () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.WAYSTONE_COMPASS.get()),
    J_ARROW_1(Branch.HUNTER, 2, 0, Stat.ARROW, 3, HUNT_TRACK, 2, 1),
    J_SPEED_1(Branch.HUNTER, 3, -1, Stat.SPEED, 3, J_ARROW_1, 2, 20),
    J_BEAST(Branch.HUNTER, 3, 0, Situation.BEAST, 5, J_ARROW_1, 2, 40),
    J_EDGE_1(Branch.HUNTER, 3, 1, Stat.DAMAGE, 3, J_ARROW_1, 2, 20),
    J_FALL_1(Branch.HUNTER, 4, -1, Stat.FALL, 3, J_SPEED_1, 2, 80),
    J_ARROW_2(Branch.HUNTER, 4, 0, Stat.ARROW, 3, J_BEAST, 3, 100),
    J_BEHIND(Branch.HUNTER, 4, 1, Situation.BEHIND, 5, J_EDGE_1, 2, 120),
    J_SPEED_2(Branch.HUNTER, 5, -1, Stat.SPEED, 3, J_FALL_1, 2, 150),
    J_EDGE_2(Branch.HUNTER, 5, 0, Stat.DAMAGE, 3, J_ARROW_2, 2, 200),
    J_SWING_1(Branch.HUNTER, 5, 1, Stat.ATTACK_SPEED, 3, J_BEHIND, 3, 200),
    J_ARROW_3(Branch.HUNTER, 6, 0, Stat.ARROW, 3, J_EDGE_2, 2, 300),
    J_HP_1(Branch.HUNTER, 7, -1, Stat.HEALTH, 3, J_ARROW_3, 2, 400),
    J_EDGE_3(Branch.HUNTER, 7, 0, Stat.DAMAGE, 3, J_ARROW_3, 2, 450),
    J_LUCK_1(Branch.HUNTER, 7, 1, Stat.LUCK, 3, J_ARROW_3, 2, 400),
    /** Krone des Jägers: Blutspur – Treffer lassen bluten, und Blutende trifft man härter. */
    BLOOD_TRAIL(Branch.HUNTER, 8, 0, 1, J_EDGE_3, 3, 600, null, 3, () -> Items.DYE.pick(DyeColor.RED)),

    // ---------------------------------------------------------------- die Kleinode (seit 1.0 Beta 4, siehe HeroJewels)
    // Je Ast eines am Ende seines längsten Seitenstrangs, ein Punkt, eine Fähigkeit, die von selbst wirkt. Sie stehen am Ende der
    // Reihenfolge, damit die gespeicherten Ränge aller anderen Knoten bleiben, wo sie sind (ältere Helden haben hier einfach null).
    /** Kleinod des Waldläufers: Schattentanz – mitunter weicht der Held einem Angriff ganz aus, und sein nächster Treffer sitzt. */
    SHADOW_DANCE(Branch.RANGER, 8, -2, 1, AGILITY_GRAND, 10, 800, null, 4, () -> Items.ECHO_SHARD),
    /**
     * Kleinod des Kriegers: Hinrichtung – ein Hieb, der einen Feind unter 15 % brächte, fällt ihn (seit 1.0 Beta 6 wie die
     * Großmeisterschaft davor ab 800).
     */
    EXECUTION(Branch.WARRIOR, 8, -2, 1, STRENGTH_GRAND, 10, 800, null, 4, () -> Items.WITHER_SKELETON_SKULL),
    /** Kleinod des Wächters: Unerschütterlich – riesige Treffer prallen zur Hälfte ab, danach wirft ihn nichts zurück. */
    UNSHAKEN(Branch.GUARDIAN, 9, 2, 1, G_TOUGH_2, 3, 550, null, 4, () -> Items.HEAVY_CORE),
    /** Kleinod des Runenritters: Runenmal – jeder fünfte Hieb lässt eine Rune zerbersten. */
    RUNE_MARK(Branch.RUNEKNIGHT, 6, -2, 1, K_MANA_2, 3, 400, null, 4, () -> Items.AMETHYST_CLUSTER),
    /** Kleinod des Sturmrufers: Sturmstoß – ein Hieb aus dem Sprint entlädt einen Windstoß. */
    STORM_BURST(Branch.STORMCALLER, 6, 2, 1, Q_SWING_2, 3, 400, null, 4, () -> Items.WIND_CHARGE),
    /** Kleinod des Mystikers: Zauberecho – mitunter wirkt ein Zauber ein zweites Mal. */
    SPELL_ECHO(Branch.MYSTIC, 7, 1, 1, Y_FOREIGN, 5, 450, null, 4, () -> Items.BELL),
    /** Kleinod des Sterndeuters: Sternenkranz – nachts kreisen Sterne um den Helden und fahren auf, wer ihn trifft. */
    STAR_WREATH(Branch.STARGAZER, 6, 2, 1, Z_EDGE_1, 3, 450, null, 4, () -> Items.NETHER_STAR),
    /** Kleinod des Glücksritters: Glückstreffer – mitunter trifft ein Treffer dreifach. */
    LUCKY_STRIKE(Branch.FORTUNE, 6, 1, 1, F_SPEED_1, 3, 350, null, 4, () -> Items.GOLD_INGOT),
    /** Kleinod des Alchemisten: Unheilswolke – wer unter einer schädlichen Wirkung fällt, hinterlässt eine Wolke damit. */
    BANE_CLOUD(Branch.ALCHEMIST, 6, 2, 1, L_TOUGH_1, 3, 350, null, 4, () -> Items.LINGERING_POTION),
    /** Kleinod des Verzauberers: Spiegelbann – mitunter prallen Geschosse ab und fliegen zurück. */
    SPELL_MIRROR(Branch.ENCHANTER, 6, 2, 1, E_XP_2, 3, 350, null, 4, () -> Items.END_CRYSTAL),
    /** Kleinod des Schmieds: Ambossschlag – mitunter trifft ein Hieb wie ein Schmiedehammer und betäubt. */
    ANVIL_BLOW(Branch.SMITH, 6, 2, 1, H_SWING_1, 3, 350, null, 4, () -> Items.CHIPPED_ANVIL),
    /** Kleinod des Bergmanns: Felsbrecher – eine Spitzhacke bricht drei mal drei. */
    ROCK_BREAKER(Branch.MINER, 6, 2, 1, B_LUCK_1, 3, 300, null, 4, () -> Items.DIAMOND_PICKAXE),
    /** Kleinod des Holzfällers: Neues Grün – wo ein Baum fällt, pflanzt sich sein Setzling. */
    REGROWTH(Branch.WOODCUTTER, 6, 1, 1, O_LUCK_1, 3, 300, null, 4, () -> Items.CHERRY_SAPLING),
    /** Kleinod des Kochs: Pfefferwolke – wer den satten Helden schlägt, muss niesen. */
    PEPPER_CLOUD(Branch.COOK, 6, -2, 1, C_TOUGH_1, 3, 350, null, 4, () -> Items.SUSPICIOUS_STEW),
    /** Kleinod des Hirten: Sturmritt – im Galopp rennt der Held Feinde um, sein Reittier fällt sanft. */
    TRAMPLE(Branch.HERDSMAN, 6, -1, 1, X_SPEED_2, 3, 300, null, 4, () -> Items.SADDLE),
    /** Kleinod des Bauern: Goldene Ernte – mitunter wächst Gold mit. */
    GOLDEN_HARVEST(Branch.FARMER, 6, 2, 1, A_ARMOR_1, 3, 300, null, 4, () -> Items.GOLDEN_CARROT),
    /** Kleinod des Druiden: Wurzelgriff – wer den Helden schlägt, wird mitunter von Wurzeln gepackt. */
    ROOT_GRASP(Branch.DRUID, 6, 2, 1, D_REGEN_1, 3, 400, null, 4, () -> Items.HANGING_ROOTS),
    /** Kleinod des Anglers: Sog der Tiefe – wer den Helden im Wasser angreift, wird in die Tiefe gezogen. */
    UNDERTOW(Branch.ANGLER, 6, 1, 1, N_SPEED_1, 3, 300, null, 4, () -> Items.HEART_OF_THE_SEA),
    /** Kleinod des Tierbändigers: Unzertrennlich – die eigenen Tiere überleben einen tödlichen Schlag. */
    INSEPARABLE(Branch.TAMER, 6, 2, 1, T_TOUGH_1, 3, 400, null, 4, () -> Items.NAME_TAG),
    /** Kleinod des Jägers: Jagdfieber – jede Beute macht schneller und stärker. */
    HUNTING_FEVER(Branch.HUNTER, 6, 2, 1, J_SWING_1, 3, 400, null, 4, () -> Items.ARROW),

    // ---------------------------------------------------------------- seit 1.0 Beta 7: die Legende in der Mitte
    /**
     * Die Legende (seit 1.0 Beta 7): der Knoten in der Mitte des Baums – das Abzeichen des Helden selbst. Ab Heldenstufe 800 bringt
     * jeder Punkt ein halbes Prozent mehr Schaden (mit allem, womit der Held trifft) und mehr Leben; mit jeder Stufe über 800 fasst sie
     * einen Punkt mehr, auf Stufe 1000 alle 200 ({@link #legendRoom}). Sie gehört zu keinem Weg und zählt in keinem mit; gespeichert
     * steht sie beim Stamm des Kampfes, auf Stufe 0 – in der Mitte, vor seinem ersten Knoten.
     */
    LEGEND(Branch.TRUNK_COMBAT, 0, 0, 200, null, 0, 800, null, 5, () -> Items.NETHER_STAR);

    // ---------------------------------------------------------------- was die Knoten je Punkt bringen
    /** Die Legende (seit 1.0 Beta 7): so viel mehr Schaden und Leben je Punkt – ein halbes Prozent, mit allen 200 doppelt so viel. */
    public static final float LEGEND_BONUS = 0.005f;
    /** Die Farbe der Legende: ein warmes Gold. */
    public static final int LEGEND_COLOR = 0xFFFFC94A;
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
    /** Kochkunst (seit 1.0 Beta 9): um so viel sind die Minispiele der Küche je Punkt gnädiger (breitere Felder). */
    public static final float COOKING_LEEWAY = 0.03f;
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
    // seit 3.9.0
    /** Manastahl: so viel Mana bringt ein Hieb je Punkt. */
    public static final float MANA_STRIKE_MANA = 0.5f;
    /** Runenwacht: so viel weniger Schaden je Punkt, solange das Mana mindestens halb voll ist. */
    public static final float RUNE_GUARD_SHARE = 0.03f;
    public static final float SPELL_POWER_BONUS = 0.04f;
    public static final float LIGHTNING_ROD_WARD = 0.2f;
    /** Sternenglück: so viel Glück je Punkt, solange es Nacht ist. */
    public static final double STAR_LUCK_LUCK = 0.5;
    public static final float POTION_TIME_BONUS = 0.05f;
    public static final float HEALING_POWER_BONUS = 0.03f;
    public static final float ORB_BONUS_SHARE = 0.05f;
    public static final float SPELL_WARD_SHARE = 0.04f;
    /** Rüstschmied: so viel mehr Rüstung je Punkt (vom Ganzen). */
    public static final double ARMORSMITH_BONUS = 0.02;
    public static final float GOURMET_HEAL = 0.5f;
    public static final float ANIMAL_YIELD_CHANCE = 0.1f;
    /** Grüner Daumen: so viele Pflanzen ringsum wachsen je Punkt alle zwei Sekunden ein Stück. */
    public static final int GROWTH_TICKS = 1;
    /** Selbstheilung: so viele Lebenspunkte je Punkt alle fünf Sekunden. */
    public static final float MENDING_HEAL = 0.2f;
    public static final float POISON_WARD_CHANCE = 0.15f;
    public static final float PACK_DAMAGE_BONUS = 0.03f;
    public static final float PACK_ARMOR_SHARE = 0.03f;
    /** Fährtenleser: so lange (Ticks) leuchtet ein getroffener Feind je Punkt. */
    public static final int HUNT_TRACK_TICKS = 20;
    /** Eine Krone öffnet sich erst, wenn so viele Punkte in ihrem Ast stecken (dazu ihre Stufe und ihr Vorgänger). */
    public static final int CROWN_POINTS = 40;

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
    private final @Nullable Stat stat;
    private final @Nullable Situation situation;

    HeroSkill(Branch branch, int depth, int side, int max, @Nullable HeroSkill parent, int need, int level, @Nullable Talent talent, int tier,
            Supplier<Item> icon) {
        this(branch, depth, side, max, parent, need, level, talent, tier, icon, null, null);
    }

    /** Ein kleiner Knoten: {@code max} Punkte, jeder hebt {@code stat} ein Stück. */
    HeroSkill(Branch branch, int depth, int side, Stat stat, int max, @Nullable HeroSkill parent, int need, int level) {
        this(branch, depth, side, max, parent, need, level, null, 0, stat.icon, stat, null);
    }

    /** Ein Knoten der Lage: je Punkt mehr Schaden, solange {@code situation} gilt. */
    HeroSkill(Branch branch, int depth, int side, Situation situation, int max, @Nullable HeroSkill parent, int need, int level) {
        this(branch, depth, side, max, parent, need, level, null, 0, situation.icon, null, situation);
    }

    HeroSkill(Branch branch, int depth, int side, int max, @Nullable HeroSkill parent, int need, int level, @Nullable Talent talent, int tier,
            Supplier<Item> icon, @Nullable Stat stat, @Nullable Situation situation) {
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
        this.stat = stat;
        this.situation = situation;
    }

    /** Zu welchem Ast er gehört (die Stämme sind eigene Äste, siehe {@link Branch#trunk()}). */
    public Branch branch() {
        return this.branch;
    }

    /** Sein Weg aus der Mitte. */
    public Arm arm() {
        return this.branch.arm();
    }

    /** Seine Stufe im Ast: 1 der Anfang des Asts (am Stamm), nach außen weiter. */
    public int depth() {
        return this.depth;
    }

    /** Seine Spalte im Ast: 0 in der Mitte (das Rückgrat des Asts), ±1, weiter außen ±2 (+ im Uhrzeigersinn). */
    public int side() {
        return this.side;
    }

    /** So viele Punkte fasst er. */
    public int max() {
        return this.max;
    }

    /** Sein Vorgänger im Baum (null: der Anfang eines Stamms – er hängt an der Mitte). */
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

    /** Die Krone eines Asts (seit 3.9.0): ganz außen, ein Punkt, eine besondere Kraft. */
    public boolean crown() {
        return this.tier == 3;
    }

    /**
     * Ein Kleinod (seit 1.0 Beta 4): am Ende des längsten Seitenstrangs eines Asts, ein Punkt, eine Fähigkeit, die von selbst wirkt
     * ({@link HeroJewels}) – es öffnet sich, wenn der Strang davor voll ist, und ab seiner Heldenstufe.
     */
    public boolean jewel() {
        return this.tier == 4;
    }

    /** Die Legende in der Mitte des Baums (seit 1.0 Beta 7, {@link #LEGEND})? */
    public boolean legend() {
        return this.tier == 5;
    }

    /**
     * So viele Punkte fasst die Legende auf dieser Heldenstufe: auf ihrer Stufe (800) einen, mit jeder Stufe darüber einen mehr – auf
     * Stufe 1000 alle 200; darunter keinen.
     */
    public static int legendRoom(int level) {
        return Math.max(0, Math.min(LEGEND.max, level - LEGEND.level + 1));
    }

    /** Was ein kleiner Knoten hebt (null: kein kleiner Knoten). */
    public @Nullable Stat stat() {
        return this.stat;
    }

    /** In welcher Lage ein Knoten der Lage mehr Schaden bringt (null: keiner). */
    public @Nullable Situation situation() {
        return this.situation;
    }

    /** Ein kleiner Knoten (seit 3.9.0)? */
    public boolean small() {
        return this.stat != null;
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

    /** Die Farbe des Knotens (die seines Asts; die Legende golden). */
    public int color() {
        return this.legend() ? LEGEND_COLOR : this.branch.color();
    }

    /** Der Grundknoten eines alten Talents. */
    public static HeroSkill base(Talent talent) {
        return tier(talent, 0);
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
        HeroSkill[] tiers = Tiers.BY_TALENT.get(talent);
        if (tiers == null || tiers[tier] == null) {
            throw new IllegalArgumentException(talent.name());
        }
        return tiers[tier];
    }

    /** Die Knoten der alten Talente (Grundknoten, Meisterschaft, Großmeisterschaft) – einmal gesucht, denn sie werden oft gebraucht. */
    private static final class Tiers {
        static final java.util.Map<Talent, HeroSkill[]> BY_TALENT = new java.util.EnumMap<>(Talent.class);

        static {
            for (HeroSkill skill : values()) {
                if (skill.talent != null && skill.tier <= 2) {
                    BY_TALENT.computeIfAbsent(skill.talent, t -> new HeroSkill[3])[skill.tier] = skill;
                }
            }
        }
    }

    /** So viele Punkte fasst der ganze Baum. */
    public static int capacity() {
        int sum = 0;
        for (HeroSkill skill : values()) {
            sum += skill.max;
        }
        return sum;
    }

    /** Die Kronen aller Äste. */
    public static List<HeroSkill> crowns() {
        List<HeroSkill> out = new ArrayList<>();
        for (HeroSkill skill : values()) {
            if (skill.crown()) {
                out.add(skill);
            }
        }
        return out;
    }

    /** Die Kleinode aller Äste (seit 1.0 Beta 4). */
    public static List<HeroSkill> jewels() {
        List<HeroSkill> out = new ArrayList<>();
        for (HeroSkill skill : values()) {
            if (skill.jewel()) {
                out.add(skill);
            }
        }
        return out;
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

    /**
     * Die acht Wege aus der Mitte des Baums (seit 3.9.0; bis dahin vier): oben der Kampf, rechts oben die Zauberklinge, rechts die Mystik,
     * rechts unten die Alchemie, unten das Handwerk, links unten die Siedlung, links die Natur, links oben die Jagd. Der Winkel in Grad
     * auf dem Bildschirm (0 nach rechts, 90 nach unten).
     */
    public enum Arm implements StringRepresentable {
        COMBAT(-90, 0xFFE0584A, () -> Items.IRON_SWORD),
        SPELLBLADE(-45, 0xFF9F8CFF, () -> Items.TRIDENT),
        MYSTIC(0, 0xFF7FA6FF, () -> Items.AMETHYST_SHARD),
        ALCHEMY(45, 0xFFB46ADF, () -> Items.BREWING_STAND),
        CRAFT(90, 0xFFD89A5C, () -> Items.ANVIL),
        SETTLER(135, 0xFFE6B070, () -> Items.CAMPFIRE),
        NATURE(180, 0xFF8FD06A, () -> Items.WHEAT),
        HUNT(-135, 0xFFA8B868, () -> Items.CROSSBOW);

        private final int angle;
        private final int color;
        private final Supplier<Item> icon;

        Arm(int angle, int color, Supplier<Item> icon) {
            this.angle = angle;
            this.color = color;
            this.icon = icon;
        }

        /** Wohin der Weg führt: der Winkel in Grad (Bildschirm: 0 nach rechts, 90 nach unten). */
        public int angle() {
            return this.angle;
        }

        /** Die Richtung des Wegs auf dem Bildschirm (x nach rechts, y nach unten). */
        public float dirX() {
            return (float) Math.cos(Math.toRadians(this.angle));
        }

        public float dirY() {
            return (float) Math.sin(Math.toRadians(this.angle));
        }

        public int color() {
            return this.color;
        }

        public ItemStack icon() {
            return new ItemStack(this.icon.get());
        }

        /** Ein Schrägweg zwischen zwei der alten (seit 3.9.0)? */
        public boolean diagonal() {
            return this.angle % 90 != 0;
        }

        /** Der Stamm dieses Wegs (seine drei kleinen Knoten zur Mitte hin). */
        public Branch trunk() {
            for (Branch branch : Branch.values()) {
                if (branch.arm == this && branch.trunk) {
                    return branch;
                }
            }
            throw new IllegalStateException(this.name());
        }

        /** Die Äste dieses Wegs (ohne den Stamm), gegen den Uhrzeigersinn zuerst. */
        public List<Branch> branches() {
            List<Branch> out = new ArrayList<>();
            for (Branch branch : Branch.values()) {
                if (branch.arm == this && !branch.trunk) {
                    out.add(branch);
                }
            }
            out.sort(java.util.Comparator.comparingDouble(Branch::offset));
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

    /**
     * Die Äste des Baums: ihr Weg aus der Mitte, ihr Winkel (Grad auf dem Bildschirm), Farbe, Bild – und je Weg ein Stamm (seit 3.9.0),
     * der vom Rand der Mitte bis zur Gabelung der Äste führt.
     */
    public enum Branch implements StringRepresentable {
        TRUNK_COMBAT(Arm.COMBAT, -90, 0xFFE0584A, () -> Items.IRON_SWORD, true),
        TRUNK_SPELLBLADE(Arm.SPELLBLADE, -45, 0xFF9F8CFF, () -> Items.TRIDENT, true),
        TRUNK_MYSTIC(Arm.MYSTIC, 0, 0xFF7FA6FF, () -> Items.AMETHYST_SHARD, true),
        TRUNK_ALCHEMY(Arm.ALCHEMY, 45, 0xFFB46ADF, () -> Items.BREWING_STAND, true),
        TRUNK_CRAFT(Arm.CRAFT, 90, 0xFFD89A5C, () -> Items.ANVIL, true),
        TRUNK_SETTLER(Arm.SETTLER, 135, 0xFFE6B070, () -> Items.CAMPFIRE, true),
        TRUNK_NATURE(Arm.NATURE, 180, 0xFF8FD06A, () -> Items.WHEAT, true),
        TRUNK_HUNT(Arm.HUNT, -135, 0xFFA8B868, () -> Items.CROSSBOW, true),
        RANGER(Arm.COMBAT, -108, 0xFF8FE07A, () -> Items.BOW, false),
        WARRIOR(Arm.COMBAT, -90, 0xFFE0584A, () -> Items.IRON_SWORD, false),
        GUARDIAN(Arm.COMBAT, -72, 0xFFF06A8A, () -> Items.SHIELD, false),
        RUNEKNIGHT(Arm.SPELLBLADE, -54, 0xFFB59CFF, () -> Items.CHAINMAIL_HELMET, false),
        STORMCALLER(Arm.SPELLBLADE, -36, 0xFF7FE0FF, () -> Items.LIGHTNING_ROD.weathering().unaffected(), false),
        MYSTIC(Arm.MYSTIC, -18, 0xFF6FA8FF, () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get(), false),
        STARGAZER(Arm.MYSTIC, 0, 0xFFB8A0FF, () -> Items.SPYGLASS, false),
        FORTUNE(Arm.MYSTIC, 18, 0xFFF2C14E, () -> Items.RABBIT_FOOT, false),
        ALCHEMIST(Arm.ALCHEMY, 36, 0xFFB070E0, () -> Items.BREWING_STAND, false),
        ENCHANTER(Arm.ALCHEMY, 54, 0xFFD070FF, () -> Items.ENCHANTING_TABLE, false),
        SMITH(Arm.CRAFT, 72, 0xFFE08A4A, () -> Items.ANVIL, false),
        MINER(Arm.CRAFT, 90, 0xFFD08B5B, () -> Items.IRON_PICKAXE, false),
        WOODCUTTER(Arm.CRAFT, 108, 0xFF9CC25A, () -> Items.IRON_AXE, false),
        COOK(Arm.SETTLER, 126, 0xFFF0A060, () -> Items.SMOKER, false),
        HERDSMAN(Arm.SETTLER, 144, 0xFFD8C090, () -> Items.LEAD, false),
        FARMER(Arm.NATURE, 162, 0xFFF0D060, () -> Items.IRON_HOE, false),
        DRUID(Arm.NATURE, 180, 0xFF6FD08A, () -> Items.OAK_SAPLING, false),
        ANGLER(Arm.NATURE, 198, 0xFF4FC8D8, () -> Items.FISHING_ROD, false),
        TAMER(Arm.HUNT, 216, 0xFFC89060, () -> Items.BONE, false),
        HUNTER(Arm.HUNT, 234, 0xFFA0B060, () -> Items.CROSSBOW, false);

        private final Arm arm;
        private final int angle;
        private final int color;
        private final Supplier<Item> icon;
        private final boolean trunk;

        Branch(Arm arm, int angle, int color, Supplier<Item> icon, boolean trunk) {
            this.arm = arm;
            this.angle = angle;
            this.color = color;
            this.icon = icon;
            this.trunk = trunk;
        }

        /** Der Weg aus der Mitte, an dem er wächst. */
        public Arm arm() {
            return this.arm;
        }

        /** Sein Winkel in Grad (Bildschirm: 0 nach rechts, 90 nach unten). */
        public int angle() {
            return this.angle;
        }

        /** Wie weit er vom Winkel seines Wegs abweicht (Grad, −180 bis 180; negativ: gegen den Uhrzeigersinn). */
        public double offset() {
            double d = (this.angle - this.arm.angle) % 360.0;
            if (d > 180.0) {
                d -= 360.0;
            } else if (d < -180.0) {
                d += 360.0;
            }
            return d;
        }

        /** Der Stamm eines Wegs (drei kleine Knoten zur Mitte hin, ohne Namen und Krone)? */
        public boolean trunk() {
            return this.trunk;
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

        /** Seine Krone (null für einen Stamm). */
        public @Nullable HeroSkill crown() {
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch == this && skill.crown()) {
                    return skill;
                }
            }
            return null;
        }

        /** Sein Kleinod (seit 1.0 Beta 4; null für einen Stamm). */
        public @Nullable HeroSkill jewel() {
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch == this && skill.jewel()) {
                    return skill;
                }
            }
            return null;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "hero.kingdomsatwar.branch." + this.getSerializedName();
        }
    }

    /**
     * Was ein kleiner Knoten hebt (seit 3.9.0) – je Punkt um {@link #perPoint()}: Schärfe (Schaden), Ausdauer (Leben), Panzerung, Härte,
     * Flinkheit (Lauftempo), Schwung (Angriffstempo), Manaader, Sammlung (Erholung des Manas), Glücksfall, Kraftgriff (Abbautempo),
     * Standfestigkeit (Rückstoßfestigkeit), Schussgewalt (Pfeilschaden), Wissbegier (Heldenerfahrung), Fallkunst (weniger Fallschaden),
     * Heilkraft (stärkere Heilung) und Zauberkraft (Zauberschaden).
     */
    public enum Stat {
        DAMAGE(0.2, () -> Items.FLINT),
        HEALTH(1.0, () -> Items.APPLE),
        ARMOR(0.5, () -> Items.IRON_INGOT),
        TOUGHNESS(0.25, () -> Items.NETHERITE_SCRAP),
        SPEED(0.01, () -> Items.SUGAR),
        ATTACK_SPEED(0.015, () -> Items.WOODEN_SWORD),
        MANA(10.0, () -> Items.PRISMARINE_CRYSTALS),
        MANA_REGEN(0.03, () -> Items.GLOW_INK_SAC),
        LUCK(0.2, () -> Items.GOLD_NUGGET),
        MINING(0.02, () -> Items.STONE_PICKAXE),
        KNOCKBACK(0.02, () -> Items.IRON_BARS),
        ARROW(0.02, () -> Items.ARROW),
        XP(0.01, () -> Items.PAPER),
        FALL(0.04, () -> Items.POWDER_SNOW_BUCKET),
        HEAL(0.03, () -> Items.SWEET_BERRIES),
        SPELL(0.03, () -> Items.AMETHYST_SHARD);

        private final double perPoint;
        private final Supplier<Item> icon;

        Stat(double perPoint, Supplier<Item> icon) {
            this.perPoint = perPoint;
            this.icon = icon;
        }

        /** So viel bringt ein Punkt (Schaden, Leben, Rüstung … als Zahl; Tempo, Erholung, Erfahrung … als Anteil). */
        public double perPoint() {
            return this.perPoint;
        }

        public ItemStack icon() {
            return new ItemStack(this.icon.get());
        }

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * In welcher Lage ein Knoten der Lage (seit 3.9.0) mehr Schaden bringt – je Punkt {@link #perPoint()}; was gilt, prüft
     * {@link HeroSkills#holds}. Alle zählen für Hiebe, Pfeile und Zauber des Helden – der Sturzhieb nur für Hiebe, der Fernschuss nur
     * für Geschosse.
     */
    public enum Situation {
        NIGHT(0.03f, () -> Items.CLOCK),
        FULL_MOON(0.05f, () -> Items.SNOWBALL),
        DAY(0.03f, () -> Items.SUNFLOWER),
        UNDEAD(0.04f, () -> Items.BONE),
        ARTHROPOD(0.05f, () -> Items.SPIDER_EYE),
        ILLAGER(0.04f, () -> Items.BANNER.pick(DyeColor.WHITE)),
        BEAST(0.04f, () -> Items.LEATHER),
        AQUATIC(0.05f, () -> Items.PRISMARINE_SHARD),
        AIRBORNE(0.04f, () -> Items.ELYTRA),
        BEHIND(0.05f, () -> Items.TRIPWIRE_HOOK),
        FIRST_STRIKE(0.05f, () -> Items.TARGET),
        FULL_HEALTH(0.03f, () -> Items.POPPY),
        OUTNUMBERED(0.03f, () -> Items.ZOMBIE_HEAD),
        BURNING(0.04f, () -> Items.FLINT_AND_STEEL),
        IN_WATER(0.04f, () -> Items.WATER_BUCKET),
        RAIN(0.03f, () -> Items.POINTED_DRIPSTONE),
        UNDERGROUND(0.03f, () -> Items.DEEPSLATE),
        NETHER(0.04f, () -> Items.NETHERRACK),
        FOREIGN(0.04f, () -> Items.END_STONE),
        SNEAKING(0.05f, () -> Items.INK_SAC),
        MOUNTED(0.04f, () -> Items.SADDLE),
        FOREST(0.03f, () -> Items.OAK_LEAVES),
        AFFLICTED(0.04f, () -> Items.FERMENTED_SPIDER_EYE),
        FULL_MANA(0.03f, () -> Items.LAPIS_BLOCK),
        SHIELD(0.03f, () -> Items.IRON_DOOR),
        FAR_SHOT(0.05f, () -> Items.SPYGLASS),
        FULL_FOOD(0.03f, () -> Items.COOKED_BEEF);

        private final float perPoint;
        private final Supplier<Item> icon;

        Situation(float perPoint, Supplier<Item> icon) {
            this.perPoint = perPoint;
            this.icon = icon;
        }

        /** So viel mehr Schaden bringt ein Punkt (Anteil). */
        public float perPoint() {
            return this.perPoint;
        }

        public ItemStack icon() {
            return new ItemStack(this.icon.get());
        }

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
