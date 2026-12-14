package io.github.sirschrolli.kingdomsatwar.hero;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.boss.ElementalBoss;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Das eigene Levelsystem des Helden – ganz getrennt von der Erfahrung von Minecraft (Erfahrungskugeln, Stufen und
 * Verzauberungen bleiben, wie sie sind).
 *
 * <p>Der Held sammelt <b>Heldenerfahrung</b>: für besiegte Monster und Bosse (auch ein Viertel dessen, was seine
 * Soldaten und gezähmten Drachen besiegen), für Erz, das er abbaut, für jeden Fortschritt (Aufgabe, Ziel, Herausforderung),
 * für jedes Biom, das er zum ersten Mal betritt, und für jede eroberte Burg. Damit steigt er seit 1.9.1 bis zur
 * <b>Heldenstufe {@value #MAX_LEVEL}</b> auf (bis 0.76: 100, bis 1.9: 200): Stufe 100, die Legende, braucht wie seit 0.61 rund
 * 1,17 Millionen Heldenerfahrung; dahinter wird jede weitere Stufe nur noch sanft teurer (von rund 25.000 auf 73.000), Stufe 200
 * braucht rund 4,3 Millionen, Stufe 500 rund 20,9 Millionen. Die Erfahrung je Sieg, Erz und Entdeckung ist dabei immer gleich
 * geblieben.
 *
 * <p>Die Kraft ist dabei nicht gewachsen, sie verteilt sich nur auf den längeren Weg: Die {@value #MIGHT_STEPS}
 * <b>Kraftstufen</b>, die bis 1.9 die Stufen 2 bis 200 brachten, bringen jetzt die Stufen 2 bis 500 (eine etwa alle
 * zweieinhalb Stufen, {@link #might(int)}). Jede Kraftstufe gibt einen <b>Talentpunkt</b>, jeder neue <b>Rang</b> (Knappe,
 * Recke, Ritter, Held, Kriegsherr, Legende – seit 0.77 dazu Mythos, Halbgott, Titan, Sternenwanderer und, ab Stufe
 * {@value #IMMORTAL_LEVEL}, der Unsterbliche als letzter) {@value #RANK_BONUS} Punkte dazu. Die Punkte verteilt er im
 * Charakterfenster (Taste K) auf sieben Talente (seit 1.9.2 auch die Angelkunst) – je Talent höchstens {@value #MAX_TALENT} Punkte (die zweiten zwanzig sind die
 * <b>Meisterschaft</b>), also lässt sich nicht alles meistern. Neu verteilen kostet eine Silbermünze je verteiltem Punkt.
 *
 * <p>Seit 0.77 macht der Weg auch von selbst stärker – die <b>Heldenkraft</b>: je zehn Kraftstufen ein Herz, je Kraftstufe
 * {@value #MIGHT_DAMAGE} Schaden und {@value #MIGHT_MANA} Mana, je fünfundzwanzig Kraftstufen ein Punkt Rüstungshärte und je
 * Kraftstufe ein halbes Prozent schnellere Erholung des Manas (Stufe 500: 19 Herzen, 8 Schaden, 398 Mana, 7 Härte, doppelte
 * Erholung – so viel wie bis 1.9 auf Stufe 200). Wer Legende wird, darf streicheln ({@link HeroPat}); wer <b>Unsterblicher</b>
 * wird, den bewahrt alle {@value #IMMORTAL_MINUTES} Minuten das Licht einmal vor dem Tod. Helden aus älteren Spielständen
 * werden beim Laden auf die Stufe gehoben, die sie genauso stark macht wie bisher ({@link #stretch(int)}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HeroLevel {
    /** Die höchste Heldenstufe (bis 0.76: 100, bis 1.9: 200). */
    public static final int MAX_LEVEL = 500;
    /** Ab dieser Stufe ist der Held Unsterblicher – der letzte Rang (Licht der Unsterblichkeit). */
    public static final int IMMORTAL_LEVEL = 200;
    /** Die höchste Stufe bis 1.9 – für das Umrechnen alter Helden. */
    static final int OLD_MAX_LEVEL = 200;
    /**
     * So viele Kraftstufen hat der ganze Weg (bis 1.9 je Stufe eine, seit 1.9.1 über 500 Stufen verteilt): Sie geben die
     * Heldenkraft und die Talentpunkte der Stufen.
     */
    public static final int MIGHT_STEPS = 199;
    /** Die Stufe der Legende – bis 0.76 die höchste (Streicheln, Umrechnung alter Helden). */
    public static final int LEGEND_LEVEL = 100;
    /** So viele Punkte fasst ein Talent (bis 0.76: 20). */
    public static final int MAX_TALENT = 40;
    /** Ab so vielen Punkten beginnt die Meisterschaft eines Talents (die zweiten zwanzig Kästchen leuchten golden). */
    public static final int MASTERY = 20;
    /** Heldenkraft je Kraftstufe: Schaden und Mana; je so viele Kraftstufen ein Herz bzw. ein Punkt Rüstungshärte. */
    public static final double MIGHT_DAMAGE = 0.04;
    public static final int MIGHT_MANA = 2;
    public static final int MIGHT_PER_HEART = 10;
    public static final int MIGHT_PER_TOUGHNESS = 25;
    /** Erholung des Manas je Kraftstufe (0,5 %). */
    public static final float MIGHT_REGEN = 0.005f;
    /** Licht der Unsterblichkeit: so viele Minuten, bis es wieder bereit ist. */
    public static final int IMMORTAL_MINUTES = 20;
    /** Talentpunkte, die jeder neue Rang zusätzlich bringt. */
    public static final int RANK_BONUS = 2;
    /** Heldenerfahrung für Stufe L: 60 · (L − 1)^2,15 (gerundet), für Stufe 100 also rund 1,17 Millionen. */
    public static final int CURVE = 60;
    public static final double CURVE_POWER = 2.15;
    /** Fassung der Stufenkurve in gespeicherten Helden (1: bis 0.60 – 40 · (L − 1)², 2: seit 0.61, 3: seit 1.9.1 bis Stufe 500). */
    public static final int CURVE_VERSION = 3;
    /** Alle so vielen Stufen ein Handwerkspunkt (seit 1.11). */
    public static final int CRAFT_EVERY = 4;
    /** Neu verteilen: eine Silbermünze (9 Bronze) je verteiltem Punkt. */
    public static final int RESET_PER_POINT = 9;
    /** Heldenerfahrung für einen Sieg: die Hälfte der Lebenspunkte, Bosse doppelt, höchstens so viel. */
    public static final float KILL_SHARE = 0.5f;
    public static final int MAX_KILL = 500;
    /** So viel bekommt der Held, wenn seine Soldaten oder gezähmten Wesen siegen. */
    public static final float FOLLOWER_SHARE = 0.25f;
    /** Für ein neues Biom und für eine eroberte Burg. */
    public static final int NEW_BIOME = 20;
    public static final int CONQUEST = 500;

    /**
     * Woraus ein Talent seine Punkte nimmt (seit 1.11): die Kampftalente aus den Talentpunkten der Stufen und Ränge, das
     * Handwerk (Angeln, Bergbau, Holzfällen, Ackerbau) aus eigenen Handwerkspunkten – eine je {@value #CRAFT_EVERY} Stufen.
     * So macht das Handwerk den Helden nicht schwächer im Kampf.
     */
    public enum Pot implements StringRepresentable {
        COMBAT,
        CRAFT;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "hero.kingdomsatwar.pot." + this.getSerializedName();
        }
    }

    /**
     * Die Talente: was ein Punkt bringt (in der Meisterschaft, ab Punkt {@value #MASTERY}, mitunter etwas anderes), welches
     * Bild und welche Farbe sie im Charakterfenster haben und aus welchem Topf ihre Punkte kommen. Die Reihenfolge ist die
     * der gespeicherten Punkte (neue Talente kommen hinten dazu).
     */
    public enum Talent implements StringRepresentable {
        /** +0,3 Schaden je Punkt (20 Punkte: +6, 40 Punkte: +12). */
        STRENGTH(() -> Items.IRON_SWORD, 0.3, 0.3, 0xFFE0584A, Pot.COMBAT),
        /** +1 Lebenspunkt je Punkt (20 Punkte: zehn Herzen, 40 Punkte: zwanzig). */
        VITALITY(() -> Items.GOLDEN_APPLE, 1.0, 1.0, 0xFFF06A8A, Pot.COMBAT),
        /** +1,25 % Lauftempo je Punkt, in der Meisterschaft +0,5 % (20 Punkte: +25 %, 40 Punkte: +35 %). */
        AGILITY(() -> Items.FEATHER, 1.25, 0.5, 0xFF8FE07A, Pot.COMBAT),
        /** +0,4 Rüstung je Punkt, in der Meisterschaft dazu +0,25 Rüstungshärte (40 Punkte: +16 Rüstung, +5 Härte). */
        TOUGHNESS(() -> Items.IRON_CHESTPLATE, 0.4, 0.4, 0xFFB8C4D6, Pot.COMBAT),
        /** +8 Mana und +4 % Erholung je Punkt (20 Punkte: +160 Mana, +80 %; 40 Punkte: +320 Mana, +160 %). */
        ARCANA(() -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get(), 8.0, 8.0, 0xFF6FA8FF, Pot.COMBAT),
        /**
         * +0,2 Glück je Punkt (20 Punkte: +4, 40 Punkte: +8): Truhen bleiben voller, oft ein zweiter Griff hinein, mitunter
         * ein Glücksfund obendrauf (siehe {@link io.github.sirschrolli.kingdomsatwar.loot.LuckLoot}).
         */
        FORTUNE(() -> Items.RABBIT_FOOT, 0.2, 0.2, 0xFFF2C14E, Pot.COMBAT),
        /**
         * Angelkunst (seit 1.9.2): Die Fische beißen je Punkt 1,5 % schneller (in der Meisterschaft 1 %; 20 Punkte: 30 %, 40
         * Punkte: 50 %), die Fangzone im Drill wird je Punkt 1 % größer, und die Meisterschaft gibt je Punkt 0,1 Glück beim
         * Angeln (seltenere Fische, weniger Kram, öfter eine Truhe). Seit 1.11 ein Handwerk.
         */
        FISHING(() -> Items.FISHING_ROD, 1.5, 1.0, 0xFF4FC8D8, Pot.CRAFT),
        /**
         * Bogenschießen (seit 1.11, ein Kampftalent): Pfeile aus Bogen und Armbrust treffen je Punkt 2,5 % härter (in der
         * Meisterschaft 1,25 %; 20 Punkte: 50 %, 40 Punkte: 75 %), und die Meisterschaft spart je Punkt 1,5 % der Pfeile.
         */
        ARCHERY(() -> Items.BOW, 2.5, 1.25, 0xFFD9A05B, Pot.COMBAT),
        /**
         * Bergbau (seit 1.11, ein Handwerk): mit der Spitzhacke je Punkt 2 % schneller (in der Meisterschaft 1 %; 40 Punkte:
         * 60 %), und die Meisterschaft bringt je Punkt 0,75 % Aussicht auf ein zweites Erz.
         */
        MINING(() -> Items.IRON_PICKAXE, 2.0, 1.0, 0xFFD08B5B, Pot.CRAFT),
        /**
         * Holzfällen (seit 1.11, ein Handwerk): Stämme fallen mit der Axt je Punkt 2,5 % schneller (in der Meisterschaft
         * 1,25 %; 40 Punkte: 75 %), und die Meisterschaft bringt je Punkt 1 % Aussicht auf einen Stamm mehr.
         */
        WOODCUTTING(() -> Items.IRON_AXE, 2.5, 1.25, 0xFF9CC25A, Pot.CRAFT),
        /**
         * Ackerbau (seit 1.11, ein Handwerk): Reife Feldfrüchte geben je Punkt mit 2,5 % Aussicht eine Ernte mehr (in der
         * Meisterschaft 1,5 %; 40 Punkte: 80 %), und die Meisterschaft sät je Punkt mit 2,5 % Aussicht gleich wieder aus.
         */
        FARMING(() -> Items.IRON_HOE, 2.5, 1.5, 0xFFF0D060, Pot.CRAFT);

        private final Supplier<Item> icon;
        private final double perPoint;
        private final double perMastery;
        private final int color;
        private final Pot pot;

        Talent(Supplier<Item> icon, double perPoint, double perMastery, int color, Pot pot) {
            this.icon = icon;
            this.perPoint = perPoint;
            this.perMastery = perMastery;
            this.color = color;
            this.pot = pot;
        }

        /** Aus welchem Topf seine Punkte kommen. */
        public Pot pot() {
            return this.pot;
        }

        /** Die Talente eines Topfs in der Reihenfolge des Charakterfensters (Bogenschießen nach dem Glück). */
        public static List<Talent> of(Pot pot) {
            return pot == Pot.COMBAT ? List.of(STRENGTH, VITALITY, AGILITY, TOUGHNESS, ARCANA, FORTUNE, ARCHERY)
                    : List.of(FISHING, MINING, WOODCUTTING, FARMING);
        }

        public ItemStack icon() {
            return new ItemStack(this.icon.get());
        }

        /** Was ein Punkt bringt (Schaden, Leben, Prozent Tempo, Rüstung, Mana, Glück). */
        public double perPoint() {
            return this.perPoint;
        }

        /** Was ein Punkt der Meisterschaft bringt (ab Punkt {@value HeroLevel#MASTERY}). */
        public double perMastery() {
            return this.perMastery;
        }

        /** Was {@code points} Punkte zusammen bringen. */
        public double value(int points) {
            int base = Math.min(points, MASTERY);
            return this.perPoint * base + this.perMastery * Math.max(0, points - MASTERY);
        }

        /** Farbe im Charakterfenster (ARGB). */
        public int color() {
            return this.color;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "hero.kingdomsatwar.talent." + this.getSerializedName();
        }

        Identifier modifierId() {
            return KingdomsAtWar.id("hero_" + this.getSerializedName());
        }
    }

    /** Angelkunst: um welchen Anteil die Fische schneller beißen (je Punkt 1,5 %, in der Meisterschaft 1 %; höchstens 50 %). */
    public static float fishingHaste(Player player) {
        return (float) (Talent.FISHING.value(of(player).points(Talent.FISHING)) / 100.0);
    }

    /** Angelkunst: um wie viel größer die Fangzone im Drill ist (je Punkt 1 %). */
    public static float fishingZone(Player player) {
        return FISHING_ZONE * of(player).points(Talent.FISHING);
    }

    /**
     * Angelkunst in der Meisterschaft: Glück beim Angeln (je Punkt über {@value #MASTERY} 0,1) – seit 3.6.2 dazu der Schatzangler
     * aus dem Talentbaum (je Punkt 0,15).
     */
    public static float fishingLuck(Player player) {
        Hero hero = of(player);
        return FISHING_LUCK * Math.max(0, hero.points(Talent.FISHING) - MASTERY) + HeroSkill.TREASURE_LUCK * hero.rank(HeroSkill.TREASURE_ANGLER);
    }

    /** Angelkunst: Fangzone je Punkt und Glück je Punkt der Meisterschaft. */
    public static final float FISHING_ZONE = 0.01f;
    public static final float FISHING_LUCK = 0.1f;

    /** Bogenschießen, Bergbau, Holzfällen und Ackerbau: was ein Punkt der Meisterschaft bringt (seit 1.11). */
    public static final float ARCHERY_SAVE = 0.015f;
    public static final float MINING_DOUBLE = 0.0075f;
    public static final float WOOD_EXTRA = 0.01f;
    public static final float FARM_REPLANT = 0.025f;

    private static int mastery(Player player, Talent talent) {
        return Math.max(0, of(player).points(talent) - MASTERY);
    }

    private static float share(Player player, Talent talent) {
        return (float) (talent.value(of(player).points(talent)) / 100.0);
    }

    /** Bogenschießen: um welchen Anteil Pfeile härter treffen (40 Punkte: 75 %). */
    public static float archeryBonus(Player player) {
        return share(player, Talent.ARCHERY);
    }

    /** Bogenschießen in der Meisterschaft: Aussicht, dass ein Pfeil nicht verbraucht wird (40 Punkte: 30 %). */
    public static float archerySave(Player player) {
        return ARCHERY_SAVE * mastery(player, Talent.ARCHERY);
    }

    /** Bergbau: um welchen Anteil die Spitzhacke schneller abbaut (40 Punkte: 60 %). */
    public static float miningSpeed(Player player) {
        return share(player, Talent.MINING);
    }

    /** Bergbau in der Meisterschaft: Aussicht auf ein zweites Erz (40 Punkte: 15 %). */
    public static float miningDouble(Player player) {
        return MINING_DOUBLE * mastery(player, Talent.MINING);
    }

    /** Holzfällen: um welchen Anteil die Axt Stämme schneller fällt (40 Punkte: 75 %). */
    public static float woodSpeed(Player player) {
        return share(player, Talent.WOODCUTTING);
    }

    /** Holzfällen in der Meisterschaft: Aussicht auf einen Stamm mehr (40 Punkte: 20 %). */
    public static float woodExtra(Player player) {
        return WOOD_EXTRA * mastery(player, Talent.WOODCUTTING);
    }

    /** Ackerbau: Aussicht auf eine Ernte mehr (40 Punkte: 80 %). */
    public static float farmingExtra(Player player) {
        return share(player, Talent.FARMING);
    }

    /** Ackerbau in der Meisterschaft: Aussicht, dass gleich wieder ausgesät wird (40 Punkte: 50 %). */
    public static float farmingReplant(Player player) {
        return FARM_REPLANT * mastery(player, Talent.FARMING);
    }

    /** Rüstungshärte durch die Meisterschaft der Zähigkeit: +0,25 je Punkt über {@value #MASTERY}. */
    public static final double MASTERY_TOUGHNESS = 0.25;

    /** Rüstungshärte aus der Meisterschaft der Zähigkeit. */
    public static double masteryToughness(int points) {
        return MASTERY_TOUGHNESS * Math.max(0, points - MASTERY);
    }

    /**
     * Die Ränge des Helden: Wer eine dieser Stufen erreicht, steigt im Rang auf, bekommt {@value #RANK_BONUS} Talentpunkte
     * dazu und ein neues Abzeichen. Die Legende (Stufe 100) darf außerdem streicheln; seit 0.77 geht der Weg weiter – über
     * Mythos, Halbgott, Titan und Sternenwanderer bis zum Unsterblichen (Stufe 200), den das Licht vor dem Tod bewahrt. Er
     * bleibt der letzte Rang, auch seit der Weg bis Stufe {@value #MAX_LEVEL} geht.
     */
    public enum Rank implements StringRepresentable {
        SQUIRE(1, 0xFFD08C52),
        WARRIOR(20, 0xFFD9E1EA),
        KNIGHT(40, 0xFFF2C14E),
        HERO(60, 0xFF52D98F),
        WARLORD(80, 0xFF6EE2F5),
        LEGEND(LEGEND_LEVEL, 0xFFFF9A3C),
        MYTH(120, 0xFFC08CFF),
        DEMIGOD(140, 0xFFFFE9A6),
        TITAN(160, 0xFFFF6B4A),
        STARWALKER(180, 0xFF7FB8FF),
        IMMORTAL(IMMORTAL_LEVEL, 0xFFFFF4E0);

        private final int minLevel;
        private final int color;

        Rank(int minLevel, int color) {
            this.minLevel = minLevel;
            this.color = color;
        }

        /** Ab dieser Heldenstufe. */
        public int minLevel() {
            return this.minLevel;
        }

        /** Die Farbe des Rangs (ARGB). */
        public int color() {
            return this.color;
        }

        /** Der nächste Rang (null für den Unsterblichen). */
        public @org.jspecify.annotations.Nullable Rank next() {
            return this.ordinal() + 1 < values().length ? values()[this.ordinal() + 1] : null;
        }

        public static Rank of(int level) {
            Rank rank = SQUIRE;
            for (Rank r : values()) {
                if (level >= r.minLevel) {
                    rank = r;
                }
            }
            return rank;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "hero.kingdomsatwar.rank." + this.getSerializedName();
        }
    }

    /**
     * Die Titel hinter dem Unsterblichen (seit 1.11): Der Unsterbliche bleibt der letzte Rang, aber alle fünfzig Stufen bis
     * 500 erwirbt er einen Titel – mit eigenem Siegel auf dem Heldenweg und im Charakterfenster. Titel bringen keine Punkte;
     * sie zeigen, wie weit einer gegangen ist.
     */
    public enum Title implements StringRepresentable {
        LIGHTBRINGER(250, 0xFFFFF0A0),
        DRAGONSLAYER(300, 0xFFFF8A6A),
        SUNWARDEN(350, 0xFFFFB84A),
        STARFORGER(400, 0xFFC0B0FF),
        WORLDKEEPER(450, 0xFF7AE8D8),
        ETERNAL(500, 0xFFFFF4E0);

        private final int minLevel;
        private final int color;

        Title(int minLevel, int color) {
            this.minLevel = minLevel;
            this.color = color;
        }

        /** Ab dieser Heldenstufe. */
        public int minLevel() {
            return this.minLevel;
        }

        /** Die Farbe des Titels (ARGB). */
        public int color() {
            return this.color;
        }

        /** Sein Siegel ({@code textures/gui/sprites/hero/title/<name>.png}). */
        public Identifier sprite() {
            return KingdomsAtWar.id("hero/title/" + this.getSerializedName());
        }

        /** Der höchste Titel, den diese Stufe trägt (oder null). */
        public static @org.jspecify.annotations.Nullable Title of(int level) {
            Title title = null;
            for (Title t : values()) {
                if (level >= t.minLevel) {
                    title = t;
                }
            }
            return title;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "hero.kingdomsatwar.title." + this.getSerializedName();
        }
    }

    /**
     * Was der Held gesammelt hat: Heldenerfahrung, die Punkte in jedem Knoten des Talentbaums (in der Reihenfolge von
     * {@link HeroSkill}; seit 3.6.2 – zuvor die Punkte der Talente) und wie viele Biome er schon entdeckt hat.
     */
    public record Hero(int experience, List<Integer> skills, int discoveries) {
        public static final Hero NONE = new Hero(0, List.of(), 0);
        /**
         * Gespeichert mit der Fassung der Stufenkurve; ältere Helden werden beim Laden auf die neue Kurve umgerechnet. Helden von vor
         * dem Talentbaum (frei verteilte Talentpunkte unter {@code talents}) bekommen ihre Punkte zurück und verteilen im Baum neu.
         */
        public static final Codec<Hero> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("experience", 0).forGetter(Hero::experience),
                Codec.INT.listOf().optionalFieldOf("skills").forGetter(h -> java.util.Optional.of(h.skills())),
                Codec.INT.listOf().optionalFieldOf("talents", List.of()).forGetter(h -> List.of()),
                Codec.INT.optionalFieldOf("discoveries", 0).forGetter(Hero::discoveries),
                Codec.INT.optionalFieldOf("curve", 1).forGetter(h -> CURVE_VERSION)).apply(i, Hero::load));
        public static final StreamCodec<ByteBuf, Hero> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Hero::experience,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(HeroSkill.values().length)), Hero::skills,
                ByteBufCodecs.VAR_INT, Hero::discoveries,
                Hero::new);

        public Hero {
            List<Integer> fixed = new ArrayList<>(skills);
            while (fixed.size() < HeroSkill.values().length) {
                fixed.add(0);
            }
            List<Integer> clamped = new ArrayList<>();
            for (HeroSkill skill : HeroSkill.values()) {
                clamped.add(Mth.clamp(fixed.get(skill.ordinal()), 0, skill.max()));
            }
            skills = List.copyOf(clamped);
            experience = Math.max(0, experience);
        }

        private static Hero load(int experience, java.util.Optional<List<Integer>> skills, List<Integer> oldTalents, int discoveries, int curve) {
            Hero hero = new Hero(curve < CURVE_VERSION ? upgrade(curve, experience) : experience, skills.orElse(List.of()), discoveries);
            if (curve < CURVE_VERSION) {
                upgraded(hero);
            }
            if (skills.isEmpty() && oldTalents.stream().anyMatch(p -> p > 0)) {
                refunded(hero);
            }
            return hero;
        }

        /**
         * Ein Held mit Punkten in den alten Talenten (Vorführungen, Tests): je Talent die ersten zwanzig in den Grundknoten, der Rest in
         * die Meisterschaft – ohne auf die Vorgänger im Baum zu achten.
         */
        public static Hero withTalents(int experience, List<Integer> talents, int discoveries) {
            List<Integer> list = new ArrayList<>();
            for (int i = 0; i < HeroSkill.values().length; i++) {
                list.add(0);
            }
            for (Talent talent : Talent.values()) {
                int p = talent.ordinal() < talents.size() ? Mth.clamp(talents.get(talent.ordinal()), 0, MAX_TALENT) : 0;
                list.set(HeroSkill.base(talent).ordinal(), Math.min(p, MASTERY));
                list.set(HeroSkill.mastery(talent).ordinal(), Math.max(0, p - MASTERY));
            }
            return new Hero(experience, list, discoveries);
        }

        /** Die Punkte in einem Knoten. */
        public int rank(HeroSkill skill) {
            return this.skills.get(skill.ordinal());
        }

        /** Ist dieser Knoten offen (hat sein Vorgänger genug Punkte)? */
        public boolean unlocked(HeroSkill skill) {
            HeroSkill parent = skill.parent();
            return parent == null || this.rank(parent) >= skill.need();
        }

        /**
         * Sieht er diesen Knoten im Talentbaum (seit 3.7.2)? Nur, was er schon erforscht hat und was sich ihm als Nächstes öffnet – ein
         * Knoten zeigt sich erst, wenn der davor genug Punkte hat; alles dahinter bleibt verborgen (ohne Bild, Namen und Ast).
         */
        public boolean revealed(HeroSkill skill) {
            return this.unlocked(skill) || this.rank(skill) > 0;
        }

        /** Stehen alle Punkte dieses Topfs in offenen Knoten (sonst stimmt etwas nicht – siehe {@link HeroLevel#settle})? */
        public boolean valid(Pot pot) {
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.pot() == pot && this.rank(skill) > 0 && !this.unlocked(skill)) {
                    return false;
                }
            }
            return true;
        }

        /** Die Punkte eines alten Talents: Grundknoten und Meisterschaft zusammen (0 bis 40). */
        public int points(Talent talent) {
            return this.rank(HeroSkill.base(talent)) + this.rank(HeroSkill.mastery(talent));
        }

        /** Die Punkte in einem Ast. */
        public int points(HeroSkill.Branch branch) {
            int sum = 0;
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() == branch) {
                    sum += this.rank(skill);
                }
            }
            return sum;
        }

        public int level() {
            return levelFor(this.experience);
        }

        /** Verteilte Talentpunkte (die Kampftalente). */
        public int spent() {
            return this.spent(Pot.COMBAT);
        }

        /** Verteilte Punkte eines Topfs. */
        public int spent(Pot pot) {
            int sum = 0;
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.pot() == pot) {
                    sum += this.rank(skill);
                }
            }
            return sum;
        }

        /** Sein Rang. */
        public Rank rank() {
            return Rank.of(this.level());
        }

        /** Sein Titel hinter dem Unsterblichen (oder null). */
        public @org.jspecify.annotations.Nullable Title title() {
            return Title.of(this.level());
        }

        /** Alle Talentpunkte, die seine Stufe und seine Ränge hergeben. */
        public int earned() {
            return pointsFor(this.level());
        }

        /** Alle Punkte eines Topfs, die seine Stufe hergibt. */
        public int earned(Pot pot) {
            return pot == Pot.COMBAT ? pointsFor(this.level()) : craftPointsFor(this.level());
        }

        /** Noch zu verteilende Talentpunkte (Kampf). */
        public int unspent() {
            return this.unspent(Pot.COMBAT);
        }

        /** Noch zu verteilende Punkte eines Topfs. */
        public int unspent(Pot pot) {
            return Math.max(0, this.earned(pot) - this.spent(pot));
        }

        /** Derselbe Held mit {@code points} Punkten in diesem Knoten. */
        public Hero with(HeroSkill skill, int points) {
            List<Integer> list = new ArrayList<>(this.skills);
            list.set(skill.ordinal(), points);
            return new Hero(this.experience, list, this.discoveries);
        }

        /** Derselbe Held mit leerem Topf (alle Punkte dieses Topfs zurück). */
        Hero without(Pot pot) {
            List<Integer> list = new ArrayList<>(this.skills);
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.pot() == pot) {
                    list.set(skill.ordinal(), 0);
                }
            }
            return new Hero(this.experience, list, this.discoveries);
        }
    }

    private HeroLevel() {}

    // ------------------------------------------------------------------------------------------------ Stufen

    /**
     * Wie viel Heldenerfahrung man für diese Heldenstufe insgesamt braucht (Stufe 1: keine; Stufe 100: rund 1,17 Millionen;
     * Stufe 200: rund 4,3 Millionen; Stufe 500: rund 20,9 Millionen). Bis zur Legende 60 · (L − 1)^2,15; dahinter kostet jede
     * Stufe so viel wie die hundertste und {@value #LATE_GROWTH} mehr je Stufe über 100.
     */
    public static int total(int level) {
        if (level <= 1) {
            return 0;
        }
        int clamped = Math.min(level, MAX_LEVEL);
        if (clamped <= LEGEND_LEVEL) {
            return early(clamped);
        }
        long n = clamped - LEGEND_LEVEL;
        long step = early(LEGEND_LEVEL) - early(LEGEND_LEVEL - 1);
        return (int) (early(LEGEND_LEVEL) + n * step + LATE_GROWTH * n * (n + 1) / 2);
    }

    /** Hinter der Legende: so viel teurer wird jede weitere Stufe. */
    public static final int LATE_GROWTH = 120;

    /** Die Kurve bis zur Legende. */
    private static int early(int level) {
        if (level <= 1) {
            return 0;
        }
        return (int) Math.round(CURVE * Math.pow(level - 1, CURVE_POWER));
    }

    /** Die alte Kurve (bis 0.60): 40 · (L − 1)²; sie endete bei Stufe 100. */
    static int oldTotal(int level) {
        if (level <= 1) {
            return 0;
        }
        int steps = Math.min(level, LEGEND_LEVEL) - 1;
        return 40 * steps * steps;
    }

    /**
     * Rechnet Heldenerfahrung der alten Kurve auf die neue um: gleiche Stufe, gleicher Anteil des Wegs zur nächsten –
     * niemand verliert eine Stufe, nur der weitere Weg wird länger.
     */
    public static int migrate(int oldExperience) {
        int level = 1;
        while (level < LEGEND_LEVEL && oldExperience >= oldTotal(level + 1)) {
            level++;
        }
        if (level >= LEGEND_LEVEL) {
            return total(LEGEND_LEVEL);
        }
        int from = oldTotal(level);
        float progress = Mth.clamp((oldExperience - from) / (float) (oldTotal(level + 1) - from), 0.0f, 1.0f);
        return total(level) + (int) Math.floor(progress * (total(level + 1) - total(level)));
    }

    /**
     * Rechnet einen Helden von vor 1.9.1 (Weg bis 200, je Stufe eine Kraftstufe) auf den Weg bis 500 um: auf die erste Stufe,
     * die ihn genauso stark macht wie seine alte ({@link #stretched(int)}), und denselben Anteil des Wegs zur nächsten. Wer
     * Stufe 200 hatte, ist jetzt Stufe 500. Niemand verliert Kraft, Talentpunkte oder Rang.
     */
    public static int stretch(int experience) {
        int level = 1;
        while (level < OLD_MAX_LEVEL && experience >= total(level + 1)) {
            level++;
        }
        if (level >= OLD_MAX_LEVEL) {
            return total(MAX_LEVEL);
        }
        float progress = Mth.clamp((experience - total(level)) / (float) (total(level + 1) - total(level)), 0.0f, 1.0f);
        int from = total(stretched(level));
        int to = total(stretched(level + 1));
        return from + (int) Math.floor(progress * (to - from));
    }

    /** Die Stufe, die seit 1.9.1 so stark macht wie Stufe {@code oldLevel} bis dahin (200 wird 500). */
    public static int stretched(int oldLevel) {
        int steps = Math.max(0, Math.min(oldLevel, OLD_MAX_LEVEL) - 1);
        return 1 + (steps * (MAX_LEVEL - 1) + MIGHT_STEPS - 1) / MIGHT_STEPS;
    }

    /** Hebt gespeicherte Heldenerfahrung einer älteren Fassung der Stufenkurve auf die heutige. */
    static int upgrade(int curve, int experience) {
        int xp = experience;
        if (curve < 2) {
            xp = migrate(xp);
        }
        if (curve < 3) {
            xp = stretch(xp);
        }
        return xp;
    }

    /** Helden, die beim Laden umgerechnet wurden – sie erfahren es beim Einloggen. */
    private static final Set<Hero> UPGRADED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private static Hero upgraded(Hero hero) {
        synchronized (UPGRADED) {
            UPGRADED.add(hero);
        }
        return hero;
    }

    /** Helden von vor dem Talentbaum (3.6.2), deren frei verteilte Punkte beim Laden zurückgegeben wurden. */
    private static final Set<Hero> REFUNDED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private static Hero refunded(Hero hero) {
        synchronized (REFUNDED) {
            REFUNDED.add(hero);
        }
        return hero;
    }

    /**
     * Kraftstufen bis Heldenstufe {@code level}: 0 auf Stufe 1, {@value #MIGHT_STEPS} auf Stufe {@value #MAX_LEVEL} – etwa
     * eine alle zweieinhalb Stufen.
     */
    public static int might(int level) {
        return (Math.max(1, Math.min(level, MAX_LEVEL)) - 1) * MIGHT_STEPS / (MAX_LEVEL - 1);
    }

    /** Dasselbe ungerundet: Schaden, Mana und Erholung wachsen mit jeder Stufe ein wenig. */
    public static double mightExact(int level) {
        return (Math.max(1, Math.min(level, MAX_LEVEL)) - 1) * (double) MIGHT_STEPS / (MAX_LEVEL - 1);
    }

    /** Talentpunkte auf dieser Stufe: einer je Kraftstufe und {@value #RANK_BONUS} für jeden erreichten Rang. */
    public static int pointsFor(int level) {
        return might(level) + RANK_BONUS * Rank.of(level).ordinal();
    }

    /** Handwerkspunkte auf dieser Stufe (seit 1.11): einer je {@value #CRAFT_EVERY} Stufen – auf Stufe 500 also 125. */
    public static int craftPointsFor(int level) {
        return Math.max(1, Math.min(level, MAX_LEVEL)) / CRAFT_EVERY;
    }

    public static int levelFor(int experience) {
        int level = 1;
        while (level < MAX_LEVEL && experience >= total(level + 1)) {
            level++;
        }
        return level;
    }

    /** Wie weit der Weg zur nächsten Stufe gegangen ist (0 bis 1; auf der höchsten Stufe 1). */
    public static float progress(int experience) {
        int level = levelFor(experience);
        if (level >= MAX_LEVEL) {
            return 1.0f;
        }
        int from = total(level);
        return Mth.clamp((experience - from) / (float) (total(level + 1) - from), 0.0f, 1.0f);
    }

    public static Hero of(Player player) {
        return player.getData(ModAttachments.HERO);
    }

    // ------------------------------------------------------------------------------------------------ Erfahrung

    /**
     * Gibt dem Helden Heldenerfahrung (bis zur höchsten Stufe). Steigt er auf, gibt es Klang, Funken und einen Titel –
     * und den Talentpunkt dazu.
     */
    public static void award(ServerPlayer player, int amount) {
        // ein Vampir (2.0, Vampir-Modus) steigt nicht mehr auf: seine Kraft kommt aus dem Blut
        if (amount <= 0 || player.isSpectator() || io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.isVampire(player)) {
            return;
        }
        // ausgeruht aus der Herberge (seit 3.2.6): ein Viertel mehr
        if (player.hasEffect(io.github.sirschrolli.kingdomsatwar.registry.ModEffects.WELL_RESTED)) {
            amount = Mth.ceil(amount * io.github.sirschrolli.kingdomsatwar.inn.Inn.RESTED_XP);
        }
        // in einem Dungeon, den Manuel schwerer gemacht hat (seit 3.2.8): je Stufe mehr
        amount = io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery.scaleExperience(player, amount);
        Hero hero = of(player);
        int cap = total(MAX_LEVEL);
        if (hero.experience() >= cap) {
            return;
        }
        int before = hero.level();
        Hero next = new Hero((int) Math.min(cap, (long) hero.experience() + amount), hero.skills(), hero.discoveries());
        player.setData(ModAttachments.HERO, next);
        if (next.level() > before) {
            celebrate(player, before, next.level());
            // die Heldenkraft wächst mit
            apply(player);
            player.heal((float) (levelHealth(next.level()) - levelHealth(before)));
        }
    }

    /**
     * Der Aufstieg: Auf dem Bildschirm des Helden läuft die Aufstiegs-Szene (Abzeichen, Strahlen, Rangtitel); in der Welt
     * sehen alle einen Lichtring, der vom Helden aus über den Boden läuft, eine Spirale in der Farbe seines Rangs, die an ihm
     * aufsteigt, und Funken – bei einem neuen Rang dazu ein Feuerwerk, eine Fanfare und eine Nachricht im Chat.
     */
    private static void celebrate(ServerPlayer player, int from, int level) {
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.heroLevel(player, level);
        ServerLevel world = player.level();
        Rank rank = Rank.of(level);
        boolean rankUp = Rank.of(from) != rank;
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        int rgb = rank.color() & 0xFFFFFF;
        // der Lichtring über den Boden: die anderen sehen ihn aus Lichtfunken; dem Helden selbst flögen die dicht unter den
        // Augen als große weiße Flecken vorbei – er sieht einen Ring aus feinem Goldstaub, etwas weiter draußen
        net.minecraft.core.particles.DustParticleOptions gold = new net.minecraft.core.particles.DustParticleOptions(0xFFE27A, 0.9f);
        for (ServerPlayer viewer : world.players()) {
            if (viewer.distanceToSqr(player) > 48.0 * 48.0) {
                continue;
            }
            for (int i = 0; i < 36; i++) {
                double a = i * Mth.TWO_PI / 36.0;
                if (viewer == player) {
                    for (double r : new double[] {1.7, 2.3}) {
                        world.sendParticles(viewer, gold, false, false, x + Math.cos(a) * r, y + 0.12, z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
                    }
                } else {
                    world.sendParticles(viewer, ParticleTypes.END_ROD, false, false, x + Math.cos(a) * 0.5, y + 0.15, z + Math.sin(a) * 0.5, 0,
                            Math.cos(a), 0.015, Math.sin(a), 0.2);
                }
            }
        }
        net.minecraft.core.particles.DustColorTransitionOptions dust = new net.minecraft.core.particles.DustColorTransitionOptions(rgb, 0xFFF6DC,
                1.0f);
        // die Spirale sehen nur die anderen (dem Helden selbst flöge sie dicht vor den Augen vorbei)
        for (ServerPlayer viewer : world.players()) {
            if (viewer == player || viewer.distanceToSqr(player) > 48.0 * 48.0) {
                continue;
            }
            for (int i = 0; i < 48; i++) {
                double t = i / 48.0;
                double a = t * Mth.TWO_PI * 3.0;
                double r = 1.05 - t * 0.45;
                for (int k = 0; k < 2; k++) {
                    double b = a + k * Math.PI;
                    world.sendParticles(viewer, dust, false, false, x + Math.cos(b) * r, y + 0.1 + t * 2.7, z + Math.sin(b) * r, 1, 0.0, 0.0, 0.0,
                            0.0);
                }
            }
        }
        // Totem-Funken, Zauberschrift und Feuerwerk sehen nur die anderen – dem Helden selbst flögen sie mitten durchs Bild,
        // er hat ja die Aufstiegs-Szene
        for (ServerPlayer viewer : world.players()) {
            if (viewer == player || viewer.distanceToSqr(player) > 48.0 * 48.0) {
                continue;
            }
            world.sendParticles(viewer, ParticleTypes.TOTEM_OF_UNDYING, false, false, x, y + 1.3, z, rankUp ? 70 : 26, 0.35, 0.6, 0.35,
                    rankUp ? 0.5 : 0.28);
            world.sendParticles(viewer, ParticleTypes.ENCHANT, false, false, x, y + 1.0, z, 40, 0.6, 0.8, 0.6, 1.2);
            if (rankUp) {
                world.sendParticles(viewer, ParticleTypes.FIREWORK, false, false, x, y + 2.6, z, 60, 0.15, 0.15, 0.15, 0.22);
            }
        }
        world.playSound(null, x, y, z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 0.8f);
        world.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.2f);
        if (rankUp) {
            world.playSound(null, x, y, z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1.0f);
            world.playSound(null, x, y, z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.1f);
            player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.rank_up", Component.translatable(rank.translationKey())
                    .withColor(rank.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD), RANK_BONUS).withStyle(ChatFormatting.GOLD));
            // die anderen Spieler erfahren es auch (seit 1.12) – ein neuer Rang kommt nur alle zwanzig Stufen
            Component news = Component.translatable("hero.kingdomsatwar.rank_up.others", player.getName().copy().withStyle(ChatFormatting.WHITE),
                    Component.translatable(rank.translationKey()).withColor(rank.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD), level)
                    .withStyle(ChatFormatting.GOLD);
            for (ServerPlayer other : world.getServer().getPlayerList().getPlayers()) {
                if (other != player) {
                    other.sendSystemMessage(news);
                }
            }
            if (rank == Rank.LEGEND) {
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.reward.pat", Component.keybind("key.kingdomsatwar.pat"))
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            if (rank == Rank.IMMORTAL) {
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.reward.immortal", IMMORTAL_MINUTES)
                        .withStyle(ChatFormatting.GOLD));
            }
        }
        // neue Titel und Fähigkeiten auf dem Weg
        Title title = Title.of(level);
        if (title != null && title != Title.of(from)) {
            world.playSound(null, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.3f);
            player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.title_up", Component.translatable(title.translationKey())
                    .withColor(title.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD)).withStyle(ChatFormatting.GOLD));
        }
        for (HeroAbility ability : HeroAbility.values()) {
            if (ability.level() > from && ability.level() <= level) {
                HeroAbilities.introduced(player);
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.ability_up", Component.translatable(ability.translationKey())
                        .withColor(ability.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD), Component.keybind("key.kingdomsatwar.ability")
                        .copy().withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.AQUA));
            }
        }
        io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player,
                new io.github.sirschrolli.kingdomsatwar.network.HeroLevelUpPayload(from, level));
    }

    /** Heldenerfahrung für einen Sieg über {@code victim}. */
    public static int killExperience(LivingEntity victim) {
        float experience = Math.max(1.0f, victim.getMaxHealth() * KILL_SHARE);
        if (victim instanceof ElementalBoss || victim.typeHolder().is(Tags.EntityTypes.BOSSES)) {
            experience *= 2.0f;
        }
        return Math.min(MAX_KILL, Math.round(experience));
    }

    /**
     * Heldenerfahrung für ein Erz: Diamant, Smaragd, Antiker Schutt und Draconium viel, Edelstein, Aetherit und Wyvernit
     * etwas weniger, Kohle und Karbon wenig, Eisen und Kupfer zwei, andere Erze drei.
     */
    public static int oreExperience(BlockState state) {
        if (!state.is(Tags.Blocks.ORES)) {
            return 0;
        }
        if (state.is(Tags.BlockItems.ORES_DIAMOND.block()) || state.is(Tags.BlockItems.ORES_EMERALD.block())
                || state.is(Tags.BlockItems.ORES_NETHERITE_SCRAP.block())
                || state.is(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.ORES_DRACONIUM)) {
            return 8;
        }
        if (state.is(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.ORES_GEMSTONE)
                || state.is(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.ORES_AETHERIT)
                || state.is(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.ORES_WYVERNIT)) {
            return 5;
        }
        if (state.is(Tags.BlockItems.ORES_COAL.block()) || state.is(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.ORES_CARBON)) {
            return 1;
        }
        if (state.is(Tags.BlockItems.ORES_IRON.block()) || state.is(Tags.BlockItems.ORES_COPPER.block())) {
            return 2;
        }
        return 3;
    }

    /** Heldenerfahrung für einen Fortschritt: Aufgabe 25, Ziel 60, Herausforderung 150 (Rezepte und Unsichtbares nichts). */
    public static int advancementExperience(DisplayInfo display) {
        return switch (display.type()) {
            case TASK -> 25;
            case GOAL -> 60;
            case CHALLENGE -> 150;
        };
    }

    /** Bringt ein Sieg über {@code victim} Heldenerfahrung? (Feinde und Elementarbosse.) */
    public static boolean givesKillExperience(LivingEntity victim) {
        return victim instanceof Enemy || victim instanceof ElementalBoss;
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel) || !givesKillExperience(victim)) {
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer player) {
            award(player, killExperience(victim));
        } else if (event.getSource().getEntity() instanceof OwnableEntity follower && follower.getOwner() instanceof ServerPlayer owner) {
            award(owner, Math.round(killExperience(victim) * FOLLOWER_SHARE));
        }
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.hasInfiniteMaterials()) {
            return;
        }
        int experience = oreExperience(event.getState());
        if (experience <= 0) {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        // mit Behutsamkeit gibt es nichts: sonst ließe sich dasselbe Erz immer wieder setzen und abbauen
        Holder<net.minecraft.world.item.enchantment.Enchantment> silk = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        if (EnchantmentHelper.getItemEnchantmentLevel(silk, tool) > 0 || !player.hasCorrectToolForDrops(event.getState())) {
            return;
        }
        award(player, experience);
    }

    @SubscribeEvent
    static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        // die Wurzeln der Reiter (die jeder sofort hat) bringen nichts – und auch nicht die Fortschritte, die die Mod selbst
        // verleiht (Rang, Titel, Aufträge, Vampir): Sie feiern, was schon Erfahrung gebracht hat
        net.minecraft.advancements.Advancement advancement = event.getAdvancement().value();
        if (event.getEntity() instanceof ServerPlayer player && advancement.parent().isPresent() && !granted(advancement)) {
            advancement.display().ifPresent(display -> award(player, advancementExperience(display)));
        }
    }

    /** Wird der Fortschritt nur von der Mod verliehen (lauter Kriterien, die nie von selbst eintreten)? */
    private static boolean granted(net.minecraft.advancements.Advancement advancement) {
        return !advancement.criteria().isEmpty() && advancement.criteria().values().stream()
                .allMatch(criterion -> criterion.trigger() == net.minecraft.advancements.triggers.CriteriaTriggers.IMPOSSIBLE);
    }

    /** Alle zwei Sekunden: Ist der Held in einem Biom, das er noch nie betreten hat? */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0 || player.isSpectator()) {
            return;
        }
        String biome = player.level().getBiome(player.blockPosition()).unwrapKey().map(key -> key.identifier().toString()).orElse("");
        if (biome.isEmpty()) {
            return;
        }
        List<String> seen = player.getData(ModAttachments.HERO_BIOMES);
        if (seen.contains(biome)) {
            return;
        }
        List<String> next = new ArrayList<>(seen);
        next.add(biome);
        player.setData(ModAttachments.HERO_BIOMES, List.copyOf(next));
        Hero hero = of(player);
        player.setData(ModAttachments.HERO, new Hero(hero.experience(), hero.skills(), next.size()));
        if (seen.isEmpty()) {
            return; // das Biom, in dem er erwacht, ist keine Entdeckung
        }
        award(player, NEW_BIOME);
        player.sendOverlayMessage(Component.translatable("hero.kingdomsatwar.discovered",
                Component.translatable(Util.biomeKey(biome))).withStyle(ChatFormatting.AQUA));
    }

    // ------------------------------------------------------------------------------------------------ Talente

    /** Warum ein Punkt nicht in einen Knoten passt (oder {@code null}, wenn er passt). */
    public static String blocked(Hero hero, HeroSkill skill) {
        if (!hero.unlocked(skill)) {
            return "locked";
        }
        if (hero.rank(skill) >= skill.max()) {
            return "full";
        }
        if (hero.unspent(skill.pot()) <= 0) {
            return "no_points";
        }
        return null;
    }

    /**
     * Einen Talentpunkt in einen Knoten des Talentbaums stecken (seit 3.6.2): nur, wenn noch einer frei ist, der Knoten nicht voll
     * ist und sein Vorgänger genug Punkte hat – tiefer im Baum geht es erst weiter, wenn man in diese Richtung gelevelt hat.
     */
    public static boolean spend(ServerPlayer player, HeroSkill skill) {
        Hero hero = of(player);
        if (blocked(hero, skill) != null) {
            return false;
        }
        boolean opens = false;
        Hero next = hero.with(skill, hero.rank(skill) + 1);
        for (HeroSkill child : skill.children()) {
            opens |= !hero.unlocked(child) && next.unlocked(child);
        }
        player.setData(ModAttachments.HERO, next);
        apply(player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6f,
                1.3f);
        if (opens) {
            // ein neuer Weg im Baum ist frei
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS,
                    0.9f, 1.2f);
        }
        return true;
    }

    /**
     * Einen Talentpunkt in ein altes Talent stecken: in den Grundknoten, ist der voll, in die Meisterschaft (Befehle, Tests und
     * Vorführungen; im Spiel geht es über den Baum).
     */
    public static boolean spend(ServerPlayer player, Talent talent) {
        HeroSkill base = HeroSkill.base(talent);
        return of(player).rank(base) < base.max() ? spend(player, base) : spend(player, HeroSkill.mastery(talent));
    }

    /** Was das Neuverteilen der Kampftalente kostet (in Bronze). */
    public static int resetCost(Hero hero) {
        return resetCost(hero, Pot.COMBAT);
    }

    /** Was das Neuverteilen eines Topfs kostet (in Bronze). */
    public static int resetCost(Hero hero, Pot pot) {
        return hero.spent(pot) * RESET_PER_POINT;
    }

    /** Alle Talentpunkte (Kampf) zurück – gegen eine Silbermünze je Punkt. */
    public static boolean reset(ServerPlayer player) {
        return reset(player, Pot.COMBAT);
    }

    /** Was das Neuverteilen des ganzen Talentbaums kostet – beider Töpfe (in Bronze). */
    public static int resetCostAll(Hero hero) {
        return (hero.spent(Pot.COMBAT) + hero.spent(Pot.CRAFT)) * RESET_PER_POINT;
    }

    /** Der ganze Talentbaum zurück (seit 3.6.2: ein Baum für Kampf und Handwerk) – gegen eine Silbermünze je Punkt. */
    public static boolean resetAll(ServerPlayer player) {
        Hero hero = of(player);
        int cost = resetCostAll(hero);
        if (cost == 0 || !player.hasInfiniteMaterials() && !Coins.canAfford(player, cost)) {
            return false;
        }
        if (!player.hasInfiniteMaterials()) {
            Coins.pay(player, cost);
        }
        player.setData(ModAttachments.HERO, hero.without(Pot.COMBAT).without(Pot.CRAFT));
        apply(player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.9f);
        return true;
    }

    /** Alle Punkte eines Topfs zurück – gegen eine Silbermünze je Punkt (der andere Topf bleibt, wie er ist). */
    public static boolean reset(ServerPlayer player, Pot pot) {
        Hero hero = of(player);
        int cost = resetCost(hero, pot);
        if (hero.spent(pot) == 0 || !player.hasInfiniteMaterials() && !Coins.canAfford(player, cost)) {
            return false;
        }
        if (!player.hasInfiniteMaterials()) {
            Coins.pay(player, cost);
        }
        player.setData(ModAttachments.HERO, hero.without(pot));
        apply(player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.9f);
        return true;
    }

    /**
     * Setzt die Heldenerfahrung (Befehle): Steigt der Held dabei auf, läuft die Aufstiegs-Szene; sinkt er, bekommt er zu viel
     * verteilte Punkte zurück.
     */
    public static void setExperience(ServerPlayer player, int experience) {
        Hero hero = of(player);
        int before = hero.level();
        Hero next = new Hero(Mth.clamp(experience, 0, total(MAX_LEVEL)), hero.skills(), hero.discoveries());
        player.setData(ModAttachments.HERO, next);
        if (next.level() > before) {
            celebrate(player, before, next.level());
        }
        settle(player);
        apply(player);
    }

    // ------------------------------------------------------------------------------------------------ Befehle

    /**
     * {@code /kaw hero} (nur mit Cheats bzw. für Operatoren): {@code /kaw hero} zeigt Stufe, Rang und Erfahrung;
     * {@code xp add <Menge> [Spieler]} gibt Heldenerfahrung (mit Aufstiegs-Szene), {@code xp set <Menge> [Spieler]} setzt
     * sie, {@code level <Stufe> [Spieler]} springt auf eine Heldenstufe, {@code reset [Spieler]} fängt von vorn an.
     */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> command() {
        var amount = com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, total(MAX_LEVEL));
        var levels = com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, MAX_LEVEL);
        return net.minecraft.commands.Commands.literal("hero")
                .requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
                .executes(c -> status(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                .then(net.minecraft.commands.Commands.literal("xp")
                        .then(net.minecraft.commands.Commands.literal("add")
                                .then(net.minecraft.commands.Commands.argument("amount", amount)
                                        .executes(c -> change(c.getSource(), List.of(c.getSource().getPlayerOrException()), Change.ADD,
                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "amount")))
                                        .then(net.minecraft.commands.Commands.argument("targets", net.minecraft.commands.arguments.EntityArgument.players())
                                                .executes(c -> change(c.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayers(c, "targets"),
                                                        Change.ADD, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "amount"))))))
                        .then(net.minecraft.commands.Commands.literal("set")
                                .then(net.minecraft.commands.Commands.argument("amount", amount)
                                        .executes(c -> change(c.getSource(), List.of(c.getSource().getPlayerOrException()), Change.SET,
                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "amount")))
                                        .then(net.minecraft.commands.Commands.argument("targets", net.minecraft.commands.arguments.EntityArgument.players())
                                                .executes(c -> change(c.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayers(c, "targets"),
                                                        Change.SET, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "amount")))))))
                .then(net.minecraft.commands.Commands.literal("level")
                        .then(net.minecraft.commands.Commands.argument("level", levels)
                                .executes(c -> change(c.getSource(), List.of(c.getSource().getPlayerOrException()), Change.LEVEL,
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "level")))
                                .then(net.minecraft.commands.Commands.argument("targets", net.minecraft.commands.arguments.EntityArgument.players())
                                        .executes(c -> change(c.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayers(c, "targets"),
                                                Change.LEVEL, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "level"))))))
                .then(net.minecraft.commands.Commands.literal("reset")
                        .executes(c -> change(c.getSource(), List.of(c.getSource().getPlayerOrException()), Change.RESET, 0))
                        .then(net.minecraft.commands.Commands.argument("targets", net.minecraft.commands.arguments.EntityArgument.players())
                                .executes(c -> change(c.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayers(c, "targets"),
                                        Change.RESET, 0))));
    }

    private enum Change { ADD, SET, LEVEL, RESET }

    private static int change(net.minecraft.commands.CommandSourceStack source, java.util.Collection<ServerPlayer> players, Change change, int value) {
        for (ServerPlayer player : players) {
            Hero hero = of(player);
            switch (change) {
                case ADD -> setExperience(player, (int) Math.min((long) total(MAX_LEVEL), (long) hero.experience() + value));
                case SET -> setExperience(player, value);
                case LEVEL -> setExperience(player, total(value));
                case RESET -> {
                    player.setData(ModAttachments.HERO, new Hero(0, List.of(), hero.discoveries()));
                    apply(player);
                }
            }
        }
        return status(source, players);
    }

    private static int status(net.minecraft.commands.CommandSourceStack source, java.util.Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            Hero hero = of(player);
            Rank rank = hero.rank();
            source.sendSuccess(() -> Component.translatable("commands.kingdomsatwar.hero.status", player.getDisplayName(), hero.level(),
                    Component.translatable(rank.translationKey()).withColor(rank.color() & 0xFFFFFF), String.format(Locale.GERMANY, "%,d", hero.experience()),
                    String.format(Locale.GERMANY, "%,d", hero.level() >= MAX_LEVEL ? total(MAX_LEVEL) : total(hero.level() + 1)), hero.unspent()), true);
        }
        return players.size();
    }

    /** Setzt alles auf einmal (Befehle, Tests) und wendet die Talente an. */
    public static void set(Player player, Hero hero) {
        player.setData(ModAttachments.HERO, hero);
        apply(player);
    }

    /** Erholung des Manas: je Punkt Zauberkunst 4 % schneller. */
    public static final float REGEN_PER_ARCANA = 0.04f;

    /** Mana mehr durch Zauberkunst und Heldenkraft. */
    public static float bonusMana(Player player) {
        Hero hero = of(player);
        return (float) Talent.ARCANA.value(hero.points(Talent.ARCANA)) + levelMana(hero.level());
    }

    /** Erholung des Manas: je Punkt Zauberkunst 4 % schneller, je Stufe ein halbes Prozent. */
    public static float manaRegenFactor(Player player) {
        Hero hero = of(player);
        return 1.0f + hero.points(Talent.ARCANA) * REGEN_PER_ARCANA + levelRegen(hero.level());
    }

    // ------------------------------------------------------------------------------------------------ Heldenkraft

    /** Lebenspunkte der Heldenkraft: je zehn Kraftstufen ein Herz, etwa alle 25 Stufen (Stufe 500: 19 Herzen). */
    public static double levelHealth(int level) {
        return 2.0 * (might(level) / MIGHT_PER_HEART);
    }

    /** Die nächste Stufe über {@code level}, die ein Herz dazugibt (0, wenn keine mehr). */
    public static int nextHeartLevel(int level) {
        double now = levelHealth(level);
        for (int l = Math.max(1, level + 1); l <= MAX_LEVEL; l++) {
            if (levelHealth(l) > now) {
                return l;
            }
        }
        return 0;
    }

    /** Schaden der Heldenkraft: je Kraftstufe {@value #MIGHT_DAMAGE}, mit jeder Stufe ein wenig (Stufe 500: knapp 8). */
    public static double levelDamage(int level) {
        return MIGHT_DAMAGE * mightExact(level);
    }

    /** Rüstungshärte der Heldenkraft: je fünfundzwanzig Kraftstufen ein Punkt, etwa alle 63 Stufen (Stufe 500: 7). */
    public static double levelToughness(int level) {
        return might(level) / MIGHT_PER_TOUGHNESS;
    }

    /** Mana der Heldenkraft: je Kraftstufe {@value #MIGHT_MANA} (Stufe 500: 398). */
    public static int levelMana(int level) {
        return (int) Math.floor(MIGHT_MANA * mightExact(level) + 1.0e-9);
    }

    /** Erholung des Manas durch die Heldenkraft: je Kraftstufe ein halbes Prozent (Stufe 500: fast doppelt so schnell). */
    public static float levelRegen(int level) {
        return (float) (MIGHT_REGEN * mightExact(level));
    }

    /** Kennungen der Steigerungen durch die Heldenkraft und die Meisterschaft der Zähigkeit. */
    private static final Identifier LEVEL_HEALTH_ID = KingdomsAtWar.id("hero_level_health");
    private static final Identifier LEVEL_DAMAGE_ID = KingdomsAtWar.id("hero_level_damage");
    private static final Identifier LEVEL_TOUGHNESS_ID = KingdomsAtWar.id("hero_level_toughness");
    private static final Identifier MASTERY_TOUGHNESS_ID = KingdomsAtWar.id("hero_toughness_mastery");
    /** Kennungen der Knoten Standhaft, Leichtfuß und Seefahrer (seit 3.6.2). */
    private static final Identifier STEADFAST_ID = KingdomsAtWar.id("hero_steadfast");
    private static final Identifier FEATHERFALL_ID = KingdomsAtWar.id("hero_featherfall");
    private static final Identifier SEAFARER_ID = KingdomsAtWar.id("hero_seafarer");

    /**
     * Gehört diese Steigerung des Schadens dem Helden selbst – der Heldenkraft seiner Stufe oder dem Talent Stärke? (Seit 2.2.4:
     * Tag und Nacht des Vampirs wirken nicht darauf – was der Held erkämpft hat, behält er.)
     */
    public static boolean heroDamage(Identifier id) {
        return id.equals(LEVEL_DAMAGE_ID) || id.equals(Talent.STRENGTH.modifierId());
    }

    /** Die Talente und die Heldenkraft als dauerhafte Steigerungen der Werte des Spielers. */
    public static void apply(Player player) {
        Hero hero = of(player);
        int level = hero.level();
        if (player instanceof ServerPlayer server) {
            HeroFame.publish(server, level);   // die Stufe vor dem Namen, für alle sichtbar
        }
        modifier(player, Attributes.ATTACK_DAMAGE, Talent.STRENGTH.modifierId(), Talent.STRENGTH.value(hero.points(Talent.STRENGTH)),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MAX_HEALTH, Talent.VITALITY.modifierId(), Talent.VITALITY.value(hero.points(Talent.VITALITY)),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MOVEMENT_SPEED, Talent.AGILITY.modifierId(), Talent.AGILITY.value(hero.points(Talent.AGILITY)) / 100.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.ARMOR, Talent.TOUGHNESS.modifierId(), Talent.TOUGHNESS.value(hero.points(Talent.TOUGHNESS)),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ARMOR_TOUGHNESS, MASTERY_TOUGHNESS_ID, masteryToughness(hero.points(Talent.TOUGHNESS)),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.LUCK, Talent.FORTUNE.modifierId(), Talent.FORTUNE.value(hero.points(Talent.FORTUNE)),
                AttributeModifier.Operation.ADD_VALUE);
        // die neuen Knoten des Talentbaums (seit 3.6.2), die einfach Werte heben
        modifier(player, Attributes.KNOCKBACK_RESISTANCE, STEADFAST_ID, HeroSkill.STEADFAST_RESIST * hero.rank(HeroSkill.STEADFAST),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, FEATHERFALL_ID, -HeroSkill.FEATHERFALL_SAVE * hero.rank(HeroSkill.FEATHERFALL),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.OXYGEN_BONUS, SEAFARER_ID, HeroSkill.SEAFARER_OXYGEN * hero.rank(HeroSkill.SEAFARER),
                AttributeModifier.Operation.ADD_VALUE);
        // die Heldenkraft: wächst mit jeder Stufe von selbst
        modifier(player, Attributes.MAX_HEALTH, LEVEL_HEALTH_ID, levelHealth(level), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ATTACK_DAMAGE, LEVEL_DAMAGE_ID, levelDamage(level), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ARMOR_TOUGHNESS, LEVEL_TOUGHNESS_ID, levelToughness(level), AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void modifier(Player player, Holder<Attribute> attribute, Identifier id, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (amount != 0.0) {
            instance.addOrReplacePermanentModifier(new AttributeModifier(id, amount, operation));
        } else {
            instance.removeModifier(id);
        }
    }

    // ------------------------------------------------------------------------------------------------ Unsterblichkeit

    /**
     * Licht der Unsterblichkeit: Wer Unsterblicher ist (ab Stufe {@value #IMMORTAL_LEVEL}), den bewahrt das Licht einmal alle
     * {@value #IMMORTAL_MINUTES} Minuten vor dem Tod – wie ein Totem (es wirkt erst, wenn kein Totem mehr hilft): Er steht mit
     * der Hälfte seiner Herzen wieder auf, Regeneration, Absorption und Feuerschutz, ein Lichtring und eine Lichtsäule, ein
 * Klang – und auf seinem Bildschirm die Szene des Lichts ({@code ImmortalOverlay}).
     * Gegen /kill und die Leere hilft es nicht. Es kommt vor allem anderen, was ein Tod auslöst (etwa dem Verlust aller Habe in
     * einer Kampfdimension): wen es rettet, der ist nicht gestorben.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.isCreative()) {
            return;
        }
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || of(player).level() < IMMORTAL_LEVEL) {
            return;
        }
        long now = player.level().getGameTime();
        long last = player.getData(ModAttachments.HERO_IMMORTAL);
        if (last >= 0L && now >= last && now - last < IMMORTAL_MINUTES * 1200L) {
            return;
        }
        event.setCanceled(true);
        player.setData(ModAttachments.HERO_IMMORTAL, now);
        player.setHealth(Math.max(1.0f, player.getMaxHealth() * 0.5f));
        player.removeAllEffects();
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 900, 1));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 200, 3));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 800, 0));
        ServerLevel world = player.level();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        // ein Lichtring läuft über den Boden, eine Lichtsäule steigt auf, goldener Staub schwebt um den Helden
        for (int i = 0; i < 48; i++) {
            double a = i * Mth.TWO_PI / 48.0;
            world.sendParticles(ParticleTypes.END_ROD, x + Math.cos(a) * 0.6, y + 0.2, z + Math.sin(a) * 0.6, 0, Math.cos(a), 0.02, Math.sin(a), 0.35);
        }
        for (int i = 0; i < 28; i++) {
            double a = i * 2.4;
            double r = 0.25 + (i % 4) * 0.08;
            world.sendParticles(ParticleTypes.END_ROD, x + Math.cos(a) * r, y + 0.1 + i * 0.04, z + Math.sin(a) * r, 0, 0.0, 1.0, 0.0,
                    0.12 + (i % 7) * 0.035);
        }
        world.sendParticles(new net.minecraft.core.particles.DustColorTransitionOptions(0xFFE58A, 0xFFFFFF, 1.4f), x, y + 1.0, z, 60, 0.6, 1.0,
                0.6, 0.0);
        world.sendParticles(new net.minecraft.core.particles.DustColorTransitionOptions(0xA8E4FF, 0xFFB8E8, 1.0f), x, y + 1.2, z, 30, 0.8, 1.1,
                0.8, 0.0);
        world.playSound(null, x, y, z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6f, 1.3f);
        world.playSound(null, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.4f);
        world.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.8f);
        player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.immortal.saved", IMMORTAL_MINUTES).withStyle(ChatFormatting.GOLD));
        io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player,
                new io.github.sirschrolli.kingdomsatwar.network.HeroImmortalPayload(IMMORTAL_MINUTES));
    }

    /** Wie lange das Licht der Unsterblichkeit noch ruht (Ticks; 0: bereit). */
    public static long immortalCooldown(Player player) {
        long last = player.getData(ModAttachments.HERO_IMMORTAL);
        if (last < 0L) {
            return 0L;
        }
        long left = IMMORTAL_MINUTES * 1200L - (player.level().getGameTime() - last);
        return left > IMMORTAL_MINUTES * 1200L ? 0L : Math.max(0L, left);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            boolean upgraded;
            synchronized (UPGRADED) {
                upgraded = UPGRADED.remove(of(player));
            }
            if (upgraded && of(player).level() > 1) {
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.stretched", MAX_LEVEL, of(player).level())
                        .withStyle(ChatFormatting.GOLD));
            }
            boolean refunded;
            synchronized (REFUNDED) {
                refunded = REFUNDED.remove(of(player));
            }
            if (refunded) {
                // der Talentbaum (3.6.2): die frei verteilten Punkte sind zurück – einmal kostenlos neu verteilen
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.tree_refund", of(player).unspent(Pot.COMBAT),
                        of(player).unspent(Pot.CRAFT)).withStyle(ChatFormatting.GOLD));
            }
            settle(player);
        }
        apply(event.getEntity());
    }

    /**
     * Stimmen verteilte Punkte und Stufe nicht mehr zusammen (ältere Spielstände: früher reichte weniger Erfahrung für eine
     * Stufe, und ein Talent fasste weniger Punkte) oder stecken Punkte in Knoten, die nicht offen sind, bekommt der Held seine
     * Punkte kostenlos zurück und verteilt neu.
     */
    public static boolean settle(ServerPlayer player) {
        boolean settled = false;
        for (Pot pot : Pot.values()) {
            Hero hero = of(player);
            if (hero.spent(pot) <= hero.earned(pot) && hero.valid(pot)) {
                continue;
            }
            player.setData(ModAttachments.HERO, hero.without(pot));
            player.sendSystemMessage(Component.translatable(pot == Pot.COMBAT ? "hero.kingdomsatwar.settled" : "hero.kingdomsatwar.settled.craft",
                    hero.level()).withStyle(ChatFormatting.GOLD));
            settled = true;
        }
        return settled;
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        apply(event.getEntity());
        if (!event.isEndConquered()) {
            event.getEntity().setHealth(event.getEntity().getMaxHealth());
        }
    }

    /** Für Anzeigen: welche Biome der Held schon kennt (nur auf dem Server). */
    public static Set<String> biomes(Player player) {
        return new HashSet<>(player.getData(ModAttachments.HERO_BIOMES));
    }

    /** Hilfen für Texte. */
    static final class Util {
        private Util() {}

        /** Der Übersetzungsschlüssel eines Bioms aus seiner Kennung ("minecraft:plains" → "biome.minecraft.plains"). */
        static String biomeKey(String id) {
            int colon = id.indexOf(':');
            return colon < 0 ? "biome.minecraft." + id : "biome." + id.substring(0, colon) + "." + id.substring(colon + 1).replace('/', '.');
        }
    }
}
