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
 * Die Knoten des Talentbaums (seit 3.6.2). Talentpunkte werden nicht mehr frei auf die Talente verteilt: Jeder Ast beginnt mit
 * einem Grundtalent, und die Knoten darunter öffnen sich erst, wenn man in ihre Richtung gegangen ist – wenn ihr Vorgänger
 * {@link #need()} Punkte hat. Die alten Talente stecken als Grundknoten (die ersten zwanzig Punkte) und Meisterschaft (die
 * zweiten zwanzig, offen erst, wenn der Grundknoten voll ist) im Baum; neu sind die Knoten ohne {@link #talent()}.
 *
 * <p>Fünf Äste im Kampf ({@link Branch#WARRIOR Krieger}, {@link Branch#GUARDIAN Wächter}, {@link Branch#RANGER Waldläufer},
 * {@link Branch#MYSTIC Mystiker}, {@link Branch#FORTUNE Glücksritter}) aus den Talentpunkten, vier im Handwerk ({@link Branch#ANGLER
 * Angler}, {@link Branch#MINER Bergmann}, {@link Branch#WOODCUTTER Holzfäller}, {@link Branch#FARMER Bauer}) aus den
 * Handwerkspunkten. Der Baum fasst mehr Punkte, als der ganze Heldenweg hergibt – man muss wählen.
 *
 * <p>Die Reihenfolge ist die der gespeicherten Ränge: zuerst die elf Grundknoten in der Reihenfolge von {@link Talent}, dann die
 * Meisterschaften, dann die neuen Knoten (neue kommen hinten dazu).
 */
public enum HeroSkill implements StringRepresentable {
    // ---------------------------------------------------------------- die Grundtalente (je 20 Punkte)
    STRENGTH(Branch.WARRIOR, 0.5f, 0, 20, null, 0, Talent.STRENGTH, false, () -> Items.IRON_SWORD),
    VITALITY(Branch.GUARDIAN, 2.5f, 0, 20, null, 0, Talent.VITALITY, false, () -> Items.GOLDEN_APPLE),
    AGILITY(Branch.RANGER, 4.5f, 0, 20, null, 0, Talent.AGILITY, false, () -> Items.FEATHER),
    TOUGHNESS(Branch.GUARDIAN, 3.0f, 1, 20, VITALITY, 10, Talent.TOUGHNESS, false, () -> Items.IRON_CHESTPLATE),
    ARCANA(Branch.MYSTIC, 6.5f, 0, 20, null, 0, Talent.ARCANA, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get()),
    FORTUNE(Branch.FORTUNE, 8.5f, 0, 20, null, 0, Talent.FORTUNE, false, () -> Items.RABBIT_FOOT),
    FISHING(Branch.ANGLER, 0.5f, 0, 20, null, 0, Talent.FISHING, false, () -> Items.FISHING_ROD),
    ARCHERY(Branch.RANGER, 5.0f, 1, 20, AGILITY, 10, Talent.ARCHERY, false, () -> Items.BOW),
    MINING(Branch.MINER, 2.5f, 0, 20, null, 0, Talent.MINING, false, () -> Items.IRON_PICKAXE),
    WOODCUTTING(Branch.WOODCUTTER, 4.5f, 0, 20, null, 0, Talent.WOODCUTTING, false, () -> Items.IRON_AXE),
    FARMING(Branch.FARMER, 6.5f, 0, 20, null, 0, Talent.FARMING, false, () -> Items.IRON_HOE),
    // ---------------------------------------------------------------- die Meisterschaften (je 20 Punkte, offen mit vollem Grundknoten)
    STRENGTH_MASTERY(Branch.WARRIOR, 0.0f, 1, 20, STRENGTH, 20, Talent.STRENGTH, true, () -> Items.DIAMOND_SWORD),
    VITALITY_MASTERY(Branch.GUARDIAN, 2.0f, 1, 20, VITALITY, 20, Talent.VITALITY, true, () -> Items.ENCHANTED_GOLDEN_APPLE),
    AGILITY_MASTERY(Branch.RANGER, 4.0f, 1, 20, AGILITY, 20, Talent.AGILITY, true, () -> Items.SUGAR),
    TOUGHNESS_MASTERY(Branch.GUARDIAN, 3.0f, 2, 20, TOUGHNESS, 20, Talent.TOUGHNESS, true, () -> Items.DIAMOND_CHESTPLATE),
    ARCANA_MASTERY(Branch.MYSTIC, 6.0f, 1, 20, ARCANA, 20, Talent.ARCANA, true, () -> Items.AMETHYST_CLUSTER),
    FORTUNE_MASTERY(Branch.FORTUNE, 8.0f, 1, 20, FORTUNE, 20, Talent.FORTUNE, true, () -> Items.DIAMOND),
    FISHING_MASTERY(Branch.ANGLER, 0.0f, 1, 20, FISHING, 20, Talent.FISHING, true, () -> Items.TROPICAL_FISH),
    ARCHERY_MASTERY(Branch.RANGER, 5.0f, 2, 20, ARCHERY, 20, Talent.ARCHERY, true, () -> Items.CROSSBOW),
    MINING_MASTERY(Branch.MINER, 2.0f, 1, 20, MINING, 20, Talent.MINING, true, () -> Items.DIAMOND_PICKAXE),
    WOODCUTTING_MASTERY(Branch.WOODCUTTER, 4.0f, 1, 20, WOODCUTTING, 20, Talent.WOODCUTTING, true, () -> Items.DIAMOND_AXE),
    FARMING_MASTERY(Branch.FARMER, 6.0f, 1, 20, FARMING, 20, Talent.FARMING, true, () -> Items.GOLDEN_CARROT),
    // ---------------------------------------------------------------- neu im Baum
    /** Wuchtschlag: je Punkt 1,5 % Aussicht, dass ein Hieb anderthalbfach trifft. */
    CRITICAL(Branch.WARRIOR, 1.0f, 1, 10, STRENGTH, 10, null, false, () -> Items.MACE),
    /** Blutrausch: Wer ein Monster erschlägt, heilt je Punkt einen Lebenspunkt. */
    BLOODLUST(Branch.WARRIOR, 1.0f, 2, 5, CRITICAL, 5, null, false, () -> Items.REDSTONE),
    /** Standhaft: je Punkt 4 % Rückstoßfestigkeit. */
    STEADFAST(Branch.GUARDIAN, 2.0f, 2, 10, VITALITY_MASTERY, 5, null, false, () -> Items.SHIELD),
    /** Leichtfuß: je Punkt 5 % weniger Fallschaden. */
    FEATHERFALL(Branch.RANGER, 4.0f, 2, 10, AGILITY_MASTERY, 5, null, false, () -> Items.PHANTOM_MEMBRANE),
    /** Manafluss: Zauber kosten je Punkt 2 % weniger Mana. */
    MANA_FLOW(Branch.MYSTIC, 7.0f, 1, 10, ARCANA, 10, null, false, () -> Items.LAPIS_LAZULI),
    /** Runenkunde: Eine Rune zu setzen kostet je Punkt eine Stufe weniger (fünf werden bis zu zwei). */
    RUNE_LORE(Branch.MYSTIC, 7.0f, 2, 3, MANA_FLOW, 5, null, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.Runes.BLANK.get()),
    /** Segensglück: Dungeons, die man öffnet, haben je Punkt 2 % öfter einen Segen; bei der Wahrsagerin je Punkt 4 % Aussicht, einen Fluch neu zu ziehen. */
    BLESSED(Branch.FORTUNE, 9.0f, 1, 10, FORTUNE, 10, null, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.Fortune.card(io.github.sirschrolli.kingdomsatwar.fortune.TarotCard.STAR).get()),
    /** Feilschen: Händler geben je Punkt 1,5 % Rabatt. */
    HAGGLER(Branch.FORTUNE, 9.0f, 2, 10, BLESSED, 5, null, false,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.SILVER_COIN.get()),
    /** Schmiedekunst: Am Schmiedeamboss sind die Zonen je Punkt 3 % breiter. */
    SMITHING(Branch.MINER, 3.0f, 1, 10, MINING, 10, null, false, () -> Items.ANVIL),
    /** Meisterschmied: je Punkt 2 % Aussicht, dass ein geschmiedetes Stück eine Güte besser wird. */
    MASTER_SMITH(Branch.MINER, 3.0f, 2, 10, SMITHING, 5, null, false, () -> Items.NETHERITE_INGOT),
    /** Kochkunst: Essen sättigt je Punkt 5 % mehr. */
    COOKING(Branch.FARMER, 7.0f, 1, 10, FARMING, 10, null, false, () -> Items.RABBIT_STEW),
    /** Seefahrer: je Punkt länger Atem unter Wasser (wie Atmung). */
    SEAFARER(Branch.ANGLER, 1.0f, 1, 3, FISHING, 10, null, false, () -> Items.TURTLE_HELMET),
    /** Förster: Wer einen Stamm fällt, findet je Punkt mit 3 % Aussicht einen Setzling dieses Baums. */
    FORESTER(Branch.WOODCUTTER, 5.0f, 1, 10, WOODCUTTING, 10, null, false, () -> Items.OAK_SAPLING);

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

    private final Branch branch;
    private final float column;
    private final int row;
    private final int max;
    private final @Nullable HeroSkill parent;
    private final int need;
    private final @Nullable Talent talent;
    private final boolean mastery;
    private final Supplier<Item> icon;

    HeroSkill(Branch branch, float column, int row, int max, @Nullable HeroSkill parent, int need, @Nullable Talent talent, boolean mastery,
            Supplier<Item> icon) {
        this.branch = branch;
        this.column = column;
        this.row = row;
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

    /** Wo er im Baum steht: Spalte (in halben Spalten: je Ast zwei) und Reihe (0 oben). */
    public float column() {
        return this.column;
    }

    public int row() {
        return this.row;
    }

    /** So viele Punkte fasst er. */
    public int max() {
        return this.max;
    }

    /** Sein Vorgänger im Baum (null: der erste Knoten eines Asts). */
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

    /** Die Äste des Baums: Topf, Lage (Spalte im Fenster), Farbe, Bild. */
    public enum Branch implements StringRepresentable {
        WARRIOR(Pot.COMBAT, 0, 0xFFE0584A, () -> Items.IRON_SWORD),
        GUARDIAN(Pot.COMBAT, 1, 0xFFF06A8A, () -> Items.SHIELD),
        RANGER(Pot.COMBAT, 2, 0xFF8FE07A, () -> Items.BOW),
        MYSTIC(Pot.COMBAT, 3, 0xFF6FA8FF, () -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get()),
        FORTUNE(Pot.COMBAT, 4, 0xFFF2C14E, () -> Items.RABBIT_FOOT),
        ANGLER(Pot.CRAFT, 0, 0xFF4FC8D8, () -> Items.FISHING_ROD),
        MINER(Pot.CRAFT, 1, 0xFFD08B5B, () -> Items.IRON_PICKAXE),
        WOODCUTTER(Pot.CRAFT, 2, 0xFF9CC25A, () -> Items.IRON_AXE),
        FARMER(Pot.CRAFT, 3, 0xFFF0D060, () -> Items.IRON_HOE);

        private final Pot pot;
        private final int index;
        private final int color;
        private final Supplier<Item> icon;

        Branch(Pot pot, int index, int color, Supplier<Item> icon) {
            this.pot = pot;
            this.index = index;
            this.color = color;
            this.icon = icon;
        }

        public Pot pot() {
            return this.pot;
        }

        /** Die wievielte Spalte im Fenster ihres Topfs. */
        public int index() {
            return this.index;
        }

        public int color() {
            return this.color;
        }

        public ItemStack icon() {
            return new ItemStack(this.icon.get());
        }

        /** Die Äste eines Topfs (in ihrer Reihenfolge im Fenster). */
        public static List<Branch> of(Pot pot) {
            List<Branch> out = new ArrayList<>();
            for (Branch branch : values()) {
                if (branch.pot == pot) {
                    out.add(branch);
                }
            }
            return out;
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
