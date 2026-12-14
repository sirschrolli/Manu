package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Pot;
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
 * Die Knoten des Talentbaums (seit 3.6.2) – ein einziger großer Baum. Talentpunkte werden nicht mehr frei auf die Talente verteilt:
 * Man beginnt in der Mitte (beim Helden), und von dort führen vier Wege ({@link Arm}) nach oben (Kampf), rechts (Mystik), unten
 * (Handwerk) und links (Natur) – Kampf und Mystik aus den Talentpunkten, Handwerk und Natur aus den Handwerkspunkten. An jedem Weg
 * wachsen zwei oder drei Äste ({@link Branch}), und an jedem Ast öffnen sich die Knoten erst, wenn man in seine Richtung gegangen ist –
 * wenn ihr Vorgänger {@link #need()} Punkte hat. Die alten Talente stecken als Grundknoten (die ersten zwanzig Punkte) und
 * Meisterschaft (die zweiten zwanzig, offen erst, wenn der Grundknoten voll ist) im Baum; neu sind die Knoten ohne {@link #talent()}.
 * Der Baum fasst mehr Punkte, als der ganze Heldenweg hergibt – man muss wählen.
 *
 * <p>Jeder Knoten hat seine Stufe im Ast ({@link #depth()}: 1 der Anfang des Asts, 2 und 3 weiter außen) und seine Seite
 * ({@link #side()}: −1, 0 Mitte, +1 – quer zum Weg); ein Knoten auf Stufe 3 steht in der Verlängerung seines Vorgängers.
 *
 * <p>Die Reihenfolge ist die der gespeicherten Ränge: zuerst die elf Grundknoten in der Reihenfolge von {@link Talent}, dann die
 * Meisterschaften, dann die neuen Knoten (neue kommen hinten dazu).
 */
public enum HeroSkill implements StringRepresentable {
    // ---------------------------------------------------------------- die Grundtalente (je 20 Punkte)
    STRENGTH(Branch.WARRIOR, 1, 0, 20, null, 0, Talent.STRENGTH, false, () -> Items.IRON_SWORD),
    VITALITY(Branch.GUARDIAN, 1, 0, 20, null, 0, Talent.VITALITY, false, () -> Items.GOLDEN_APPLE),
    AGILITY(Branch.RANGER, 1, 0, 20, null, 0, Talent.AGILITY, false, () -> Items.FEATHER),
    TOUGHNESS(Branch.GUARDIAN, 2, 1, 20, VITALITY, 10, Talent.TOUGHNESS, false, () -> Items.IRON_CHESTPLATE),
    ARCANA(Branch.MYSTIC, 1, 0, 20, null, 0, Talent.ARCANA, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get()),
    FORTUNE(Branch.FORTUNE, 1, 0, 20, null, 0, Talent.FORTUNE, false, () -> Items.RABBIT_FOOT),
    FISHING(Branch.ANGLER, 1, 0, 20, null, 0, Talent.FISHING, false, () -> Items.FISHING_ROD),
    ARCHERY(Branch.RANGER, 2, 1, 20, AGILITY, 10, Talent.ARCHERY, false, () -> Items.BOW),
    MINING(Branch.MINER, 1, 0, 20, null, 0, Talent.MINING, false, () -> Items.IRON_PICKAXE),
    WOODCUTTING(Branch.WOODCUTTER, 1, 0, 20, null, 0, Talent.WOODCUTTING, false, () -> Items.IRON_AXE),
    FARMING(Branch.FARMER, 1, 0, 20, null, 0, Talent.FARMING, false, () -> Items.IRON_HOE),
    // ---------------------------------------------------------------- die Meisterschaften (je 20 Punkte, offen mit vollem Grundknoten)
    STRENGTH_MASTERY(Branch.WARRIOR, 2, -1, 20, STRENGTH, 20, Talent.STRENGTH, true, () -> Items.DIAMOND_SWORD),
    VITALITY_MASTERY(Branch.GUARDIAN, 2, -1, 20, VITALITY, 20, Talent.VITALITY, true, () -> Items.ENCHANTED_GOLDEN_APPLE),
    AGILITY_MASTERY(Branch.RANGER, 2, -1, 20, AGILITY, 20, Talent.AGILITY, true, () -> Items.SUGAR),
    TOUGHNESS_MASTERY(Branch.GUARDIAN, 3, 1, 20, TOUGHNESS, 20, Talent.TOUGHNESS, true, () -> Items.DIAMOND_CHESTPLATE),
    ARCANA_MASTERY(Branch.MYSTIC, 2, -1, 20, ARCANA, 20, Talent.ARCANA, true, () -> Items.AMETHYST_CLUSTER),
    FORTUNE_MASTERY(Branch.FORTUNE, 2, -1, 20, FORTUNE, 20, Talent.FORTUNE, true, () -> Items.DIAMOND),
    FISHING_MASTERY(Branch.ANGLER, 2, -1, 20, FISHING, 20, Talent.FISHING, true, () -> Items.TROPICAL_FISH),
    ARCHERY_MASTERY(Branch.RANGER, 3, 1, 20, ARCHERY, 20, Talent.ARCHERY, true, () -> Items.CROSSBOW),
    MINING_MASTERY(Branch.MINER, 2, -1, 20, MINING, 20, Talent.MINING, true, () -> Items.DIAMOND_PICKAXE),
    WOODCUTTING_MASTERY(Branch.WOODCUTTER, 2, -1, 20, WOODCUTTING, 20, Talent.WOODCUTTING, true, () -> Items.DIAMOND_AXE),
    FARMING_MASTERY(Branch.FARMER, 2, -1, 20, FARMING, 20, Talent.FARMING, true, () -> Items.GOLDEN_CARROT),
    // ---------------------------------------------------------------- neu im Baum
    /** Wuchtschlag: je Punkt 1,5 % Aussicht, dass ein Hieb anderthalbfach trifft. */
    CRITICAL(Branch.WARRIOR, 2, 1, 10, STRENGTH, 10, null, false, () -> Items.MACE),
    /** Blutrausch: Wer ein Monster erschlägt, heilt je Punkt einen Lebenspunkt. */
    BLOODLUST(Branch.WARRIOR, 3, 1, 5, CRITICAL, 5, null, false, () -> Items.REDSTONE),
    /** Standhaft: je Punkt 4 % Rückstoßfestigkeit. */
    STEADFAST(Branch.GUARDIAN, 3, -1, 10, VITALITY_MASTERY, 5, null, false, () -> Items.SHIELD),
    /** Leichtfuß: je Punkt 5 % weniger Fallschaden. */
    FEATHERFALL(Branch.RANGER, 3, -1, 10, AGILITY_MASTERY, 5, null, false, () -> Items.PHANTOM_MEMBRANE),
    /** Manafluss: Zauber kosten je Punkt 2 % weniger Mana. */
    MANA_FLOW(Branch.MYSTIC, 2, 1, 10, ARCANA, 10, null, false, () -> Items.LAPIS_LAZULI),
    /** Runenkunde: Eine Rune zu setzen kostet je Punkt eine Stufe weniger (fünf werden bis zu zwei). */
    RUNE_LORE(Branch.MYSTIC, 3, 1, 3, MANA_FLOW, 5, null, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.Runes.BLANK.get()),
    /** Segensglück: Dungeons, die man öffnet, haben je Punkt 2 % öfter einen Segen; bei der Wahrsagerin je Punkt 4 % Aussicht, einen Fluch neu zu ziehen. */
    BLESSED(Branch.FORTUNE, 2, 1, 10, FORTUNE, 10, null, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.Fortune.card(io.github.sirschrolli.kingdomsatwar.fortune.TarotCard.STAR).get()),
    /** Feilschen: Händler geben je Punkt 1,5 % Rabatt. */
    HAGGLER(Branch.FORTUNE, 3, 1, 10, BLESSED, 5, null, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.SILVER_COIN.get()),
    /** Schmiedekunst: Am Schmiedeamboss sind die Zonen je Punkt 3 % breiter. */
    SMITHING(Branch.MINER, 2, 1, 10, MINING, 10, null, false, () -> Items.ANVIL),
    /** Meisterschmied: je Punkt 2 % Aussicht, dass ein geschmiedetes Stück eine Güte besser wird. */
    MASTER_SMITH(Branch.MINER, 3, 1, 10, SMITHING, 5, null, false, () -> Items.NETHERITE_INGOT),
    /** Kochkunst: Essen sättigt je Punkt 5 % mehr. */
    COOKING(Branch.FARMER, 2, 1, 10, FARMING, 10, null, false, () -> Items.RABBIT_STEW),
    /** Seefahrer: je Punkt länger Atem unter Wasser (wie Atmung). */
    SEAFARER(Branch.ANGLER, 2, 1, 3, FISHING, 10, null, false, () -> Items.TURTLE_HELMET),
    /** Förster: Wer einen Stamm fällt, findet je Punkt mit 3 % Aussicht einen Setzling dieses Baums. */
    FORESTER(Branch.WOODCUTTER, 2, 1, 10, WOODCUTTING, 10, null, false, () -> Items.OAK_SAPLING),
    /** Vollstrecker: je Punkt 4 % mehr Schaden mit der Waffe gegen Gegner unter einem Drittel ihrer Lebenspunkte. */
    EXECUTIONER(Branch.WARRIOR, 3, -1, 5, STRENGTH_MASTERY, 10, null, false, () -> Items.NETHERITE_AXE),
    /** Manaquell: je Punkt 3 % Aussicht, dass ein Zauber gar kein Mana kostet. */
    WELLSPRING(Branch.MYSTIC, 3, -1, 10, ARCANA_MASTERY, 10, null, false, () -> Items.EXPERIENCE_BOTTLE),
    /** Schatzsucher: Monster lassen je Punkt mit 3 % Aussicht eine Münze fallen. */
    TREASURE_HUNTER(Branch.FORTUNE, 3, -1, 10, FORTUNE_MASTERY, 10, null, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.GOLD_COIN.get()),
    /** Schatzangler: je Punkt 0,15 Glück beim Angeln. */
    TREASURE_ANGLER(Branch.ANGLER, 3, -1, 5, FISHING_MASTERY, 5, null, false, () -> Items.HEART_OF_THE_SEA),
    /** Zimmermann: Bretter und Stöcke geraten je Punkt 5 % reichlicher. */
    CARPENTER(Branch.WOODCUTTER, 3, 1, 10, FORESTER, 5, null, false, () -> Items.CRAFTING_TABLE),
    /** Hirte: Beim Züchten kommen je Punkt mit 4 % Aussicht Zwillinge. */
    HERDER(Branch.FARMER, 3, -1, 10, FARMING_MASTERY, 5, null, false, () -> Items.LEAD);

    // ---------------------------------------------------------------- was die neuen Knoten je Punkt bringen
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

    private final Branch branch;
    private final int depth;
    private final int side;
    private final int max;
    private final @Nullable HeroSkill parent;
    private final int need;
    private final @Nullable Talent talent;
    private final boolean mastery;
    private final Supplier<Item> icon;

    HeroSkill(Branch branch, int depth, int side, int max, @Nullable HeroSkill parent, int need, @Nullable Talent talent, boolean mastery,
            Supplier<Item> icon) {
        this.branch = branch;
        this.depth = depth;
        this.side = side;
        this.max = max;
        this.parent = parent;
        this.need = need;
        this.talent = talent;
        this.mastery = mastery;
        this.icon = icon;
    }

    /** Zu welchem Ast er gehört. */
    public Branch branch() {
        return this.branch;
    }

    /** Aus welchem Topf seine Punkte kommen. */
    public Pot pot() {
        return this.branch.pot();
    }

    /** Seine Stufe im Ast: 1 der Anfang des Asts (an der Wurzel), 2 und 3 darüber. */
    public int depth() {
        return this.depth;
    }

    /** Seine Seite im Ast: −1 links, 0 in der Mitte (der Anfang des Asts), +1 rechts. */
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

    /** Welches alte Talent er speist (null: ein neuer Knoten). */
    public @Nullable Talent talent() {
        return this.talent;
    }

    /** Die Meisterschaft eines alten Talents (seine Punkte 21 bis 40)? */
    public boolean mastery() {
        return this.mastery;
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
        for (HeroSkill skill : values()) {
            if (skill.talent == talent && skill.mastery) {
                return skill;
            }
        }
        throw new IllegalArgumentException(talent.name());
    }

    /** Die Knoten eines Topfs. */
    public static List<HeroSkill> of(Pot pot) {
        List<HeroSkill> out = new ArrayList<>();
        for (HeroSkill skill : values()) {
            if (skill.pot() == pot) {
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
     * Die vier Wege aus der Mitte des Baums: nach oben der Kampf, nach rechts die Mystik (beide aus den Talentpunkten), nach unten
     * das Handwerk, nach links die Natur (beide aus den Handwerkspunkten). Richtung, Topf, Farbe, Bild.
     */
    public enum Arm implements StringRepresentable {
        COMBAT(0, -1, Pot.COMBAT, 0xFFE0584A, () -> Items.IRON_SWORD),
        MYSTIC(1, 0, Pot.COMBAT, 0xFF7FA6FF, () -> Items.AMETHYST_SHARD),
        CRAFT(0, 1, Pot.CRAFT, 0xFFD89A5C, () -> Items.ANVIL),
        NATURE(-1, 0, Pot.CRAFT, 0xFF8FD06A, () -> Items.WHEAT);

        private final int dx;
        private final int dy;
        private final Pot pot;
        private final int color;
        private final Supplier<Item> icon;

        Arm(int dx, int dy, Pot pot, int color, Supplier<Item> icon) {
            this.dx = dx;
            this.dy = dy;
            this.pot = pot;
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

        public Pot pot() {
            return this.pot;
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

        public Pot pot() {
            return this.arm.pot();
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

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "hero.kingdomsatwar.branch." + this.getSerializedName();
        }
    }
}
