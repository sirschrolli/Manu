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
import net.minecraft.network.chat.MutableComponent;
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
 * <p>Der Held sammelt <b>Heldenerfahrung</b>: für besiegte Monster und Bosse (seit 1.1.2 volle für jeden, der selbst mitgekämpft hat, auch
 * wenn eine Wache den letzten Schlag setzt, {@link KillCredit}; ein Viertel dessen, was seine Soldaten und gezähmten Drachen besiegen), für Erz, das er abbaut, für jeden Fortschritt (Aufgabe, Ziel, Herausforderung),
 * für jedes Biom, das er zum ersten Mal betritt, und für jede eroberte Burg. Damit steigt er seit 3.8.0 bis zur
 * <b>Heldenstufe {@value #MAX_LEVEL}</b> auf (bis 0.76: 100, bis 1.9: 200, bis 3.7: 500) – und Stufe 1000 braucht so viel Erfahrung wie
 * zuvor Stufe 500 (rund 21 Millionen): Die Stufen kommen doppelt so oft, wer schon unterwegs war, steht etwa auf der doppelten Stufe.
 * Seit 1.0 Beta 3 ist der Weg steiler: Jede Stufe kostet {@value #STEP_BASE} Heldenerfahrung mehr, und alles zusammen anderthalbmal so
 * viel ({@link #STEEPER}) – Stufe 2 nach 170 statt 13, Stufe 10 nach rund 3.600, Stufe 1000 nach rund 31,5 Millionen. Wer schon
 * unterwegs war, behält seine Stufe und den Anteil des Wegs zur nächsten. Seit 1.0 Beta 11 beginnt der Held bei <b>Stufe 0</b>
 * (beim Testen gewünscht): Stufe 1 nach 170, Stufe 9 nach rund 3.600 – jede Stufe zählt so viele Talentpunkte, wie ihre Zahl sagt.
 * Wer schon unterwegs war, behält die Zahl seiner Stufe und bekommt einen Punkt dazu ({@link #zeroBased}).
 *
 * <p>Seit 3.8.0 gibt jede Stufe genau einen <b>Talentpunkt</b> – sonst nichts. Alles, was früher die Stufe von selbst brachte, ist ein
 * Knoten im Talentbaum ({@link HeroSkill}): die Heldenkraft (Heldenherz, Heldenhand, Heldengeist, Heldenhaut), die acht Fähigkeiten, das
 * Streicheln und das Licht der Unsterblichkeit. Ränge, Titel und Handwerkspunkte gibt es nicht mehr; die Punkte kommen aus einem Topf.
 * Die stärkeren Knoten weit außen öffnen sich erst ab einer Heldenstufe. Seit 3.9.0 ist der Baum riesig: acht Wege, zwanzig Äste mit je
 * einer Krone, kleine Knoten und Knoten der Lage überall – er fasst gut doppelt so viele Punkte, wie der ganze Weg hergibt; man muss
 * wählen. Neu verteilen kostet {@value #RESET_PER_POINT} Bronze je verteiltem Punkt. Helden aus älteren Spielständen behalten ihre
 * Erfahrung und bekommen beim Laden alle Punkte zurück.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HeroLevel {
    /** Die höchste Heldenstufe (bis 0.76: 100, bis 1.9: 200, bis 3.7: 500). */
    public static final int MAX_LEVEL = 1000;
    /** Die höchste Stufe bis 3.7 – Stufe 1000 braucht seit 3.8.0 so viel Erfahrung wie sie damals. */
    static final int LEGACY_MAX_LEVEL = 500;
    /** Die höchste Stufe bis 1.9 – für das Umrechnen sehr alter Helden. */
    static final int OLD_MAX_LEVEL = 200;
    /** Die Kraftstufen bis 3.7 (über 500 Stufen verteilt) – nur noch für das Umrechnen sehr alter Helden. */
    static final int MIGHT_STEPS = 199;
    /** Die Stufe der Legende bis 3.7 – dort knickt die Kurve ab (und bis 0.60 endete der Weg dort). */
    public static final int LEGEND_LEVEL = 100;
    /** So viele Punkte fasst ein altes Talent: Grundknoten, Meisterschaft und Großmeisterschaft (bis 0.76: 20, bis 3.7: 40). */
    public static final int MAX_TALENT = 80;
    /** Ab so vielen Punkten beginnt die Meisterschaft eines Talents (die zweiten zwanzig Kästchen leuchten golden). */
    public static final int MASTERY = 20;
    /** Ab so vielen Punkten beginnt die Großmeisterschaft (seit 3.8.0) … */
    public static final int GRAND = 40;
    /** … und so stark wie ein Punkt der Meisterschaft ist einer der Großmeisterschaft. */
    public static final double GRAND_SHARE = 0.5;
    /** Licht der Unsterblichkeit: so viele Minuten, bis es wieder bereit ist (mit dem ersten Punkt im Knoten). */
    public static final int IMMORTAL_MINUTES = 20;
    /** Heldenerfahrung bis zur alten Legende: 60 · (L − 1)^2,15 (gerundet), für die alte Stufe 100 also rund 1,17 Millionen. */
    public static final int CURVE = 60;
    public static final double CURVE_POWER = 2.15;
    /**
     * Fassung der Stufenkurve in gespeicherten Helden (1: bis 0.60 – 40 · (L − 1)², 2: seit 0.61, 3: seit 1.9.1 bis Stufe 500, 4: seit
     * 3.8.0 bis Stufe 1000 – dieselbe Erfahrung, doppelt so viele Stufen, und der neue Baum; 5: seit 3.9.0 der riesige Baum mit acht
     * Wegen – dieselbe Erfahrung, alle Punkte zurück; 6: seit 1.0 Beta 3 der steilere Weg – dieselbe Stufe, derselbe Anteil des Wegs,
     * die verteilten Punkte bleiben; 7: seit 1.0 Beta 11 von Stufe 0 an gezählt – dieselbe Zahl, derselbe Anteil des Wegs, ein Punkt
     * mehr).
     */
    public static final int CURVE_VERSION = 7;
    /** Die Fassung mit dem steileren Weg (1.0 Beta 3): Wer von davor kommt, wird umgerechnet ({@link #steeper}). */
    static final int STEEP_CURVE = 6;
    /** Die Fassung, die bei Stufe 0 beginnt (1.0 Beta 11): Wer von davor kommt, wird umgerechnet ({@link #zeroBased}). */
    static final int ZERO_CURVE = 7;
    /** Die Fassung mit dem riesigen Baum (3.9.0): Wer von davor kommt, bekommt beim Laden seine Punkte zurück. */
    static final int HUGE_TREE_CURVE = 5;
    /** Seit 1.0 Beta 3: so viel Heldenerfahrung kostet jede Stufe mehr (die ersten Stufen kamen fast von selbst) … */
    public static final int STEP_BASE = 100;
    /** … und so viel teurer ist danach der ganze Weg. */
    public static final double STEEPER = 1.5;
    /** Neu verteilen: ein Drittel einer Silbermünze (3 Bronze) je verteiltem Punkt. */
    public static final int RESET_PER_POINT = 3;
    /** Heldenerfahrung für einen Sieg: die Hälfte der Lebenspunkte, Bosse doppelt, höchstens so viel. */
    public static final float KILL_SHARE = 0.5f;
    public static final int MAX_KILL = 500;
    /** So viel bekommt der Held, wenn seine Soldaten oder gezähmten Wesen siegen. */
    public static final float FOLLOWER_SHARE = 0.25f;
    /** So viel Heldenerfahrung bringt ein abgebauter Monster-Spawner (seit 1.0 Beta 5, beim Testen gewünscht). */
    public static final int SPAWNER_EXPERIENCE = 1000;
    /** Für ein neues Biom und für eine eroberte Burg. */
    public static final int NEW_BIOME = 20;
    public static final int CONQUEST = 500;
    /** Die Farbe der Heldenstufe (vor dem Namen, im Fenster, im Aufstieg) – seit 3.8.0 für alle gleich. */
    public static final int COLOR = 0xFFF2C14E;

    /**
     * Die alten Talente: was ein Punkt bringt (in der Meisterschaft, ab Punkt {@value #MASTERY}, mitunter etwas anderes; in der
     * Großmeisterschaft ab Punkt {@value #GRAND} halb so viel wie in der Meisterschaft), welches Bild und welche Farbe sie haben. Die
     * Reihenfolge ist die der Grundknoten im Baum.
     */
    public enum Talent implements StringRepresentable {
        /** +0,3 Schaden je Punkt (20 Punkte: +6, 40 Punkte: +12, 80 Punkte: +18). */
        STRENGTH(() -> Items.IRON_SWORD, 0.3, 0.3, 0xFFE0584A),
        /** +1 Lebenspunkt je Punkt (20 Punkte: zehn Herzen, 40 Punkte: zwanzig, 80 Punkte: dreißig). */
        VITALITY(() -> Items.GOLDEN_APPLE, 1.0, 1.0, 0xFFF06A8A),
        /** +1,25 % Lauftempo je Punkt, in der Meisterschaft +0,5 % (20 Punkte: +25 %, 40 Punkte: +35 %, 80 Punkte: +45 %). */
        AGILITY(() -> Items.FEATHER, 1.25, 0.5, 0xFF8FE07A),
        /** +0,4 Rüstung je Punkt, in der Meisterschaft dazu +0,25 Rüstungshärte (40 Punkte: +16 Rüstung, +5 Härte). */
        TOUGHNESS(() -> Items.IRON_CHESTPLATE, 0.4, 0.4, 0xFFB8C4D6),
        /** +8 Mana und +4 % Erholung je Punkt (20 Punkte: +160 Mana, +80 %; 40 Punkte: +320 Mana, +160 %). */
        ARCANA(() -> io.github.sirschrolli.kingdomsatwar.registry.ModItems.MANA_CRYSTAL.get(), 8.0, 8.0, 0xFF6FA8FF),
        /**
         * +0,2 Glück je Punkt (20 Punkte: +4, 40 Punkte: +8): Truhen bleiben voller, oft ein zweiter Griff hinein, mitunter
         * ein Glücksfund obendrauf (siehe {@link io.github.sirschrolli.kingdomsatwar.loot.LuckLoot}).
         */
        FORTUNE(() -> Items.RABBIT_FOOT, 0.2, 0.2, 0xFFF2C14E),
        /**
         * Angelkunst (seit 1.9.2): Die Fische beißen je Punkt 1,5 % schneller (in der Meisterschaft 1 %; höchstens 60 %), die Fangzone
         * im Drill wird je Punkt 1 % größer, und die Meisterschaft gibt je Punkt 0,1 Glück beim Angeln (seltenere Fische, weniger Kram,
         * öfter eine Truhe).
         */
        FISHING(() -> Items.FISHING_ROD, 1.5, 1.0, 0xFF4FC8D8),
        /**
         * Bogenschießen (seit 1.11): Pfeile aus Bogen und Armbrust treffen je Punkt 2,5 % härter (in der Meisterschaft 1,25 %; 20
         * Punkte: 50 %, 40 Punkte: 75 %), und die Meisterschaft spart je Punkt 1,5 % der Pfeile.
         */
        ARCHERY(() -> Items.BOW, 2.5, 1.25, 0xFFD9A05B),
        /**
         * Bergbau (seit 1.11): mit der Spitzhacke je Punkt 2 % schneller (in der Meisterschaft 1 %; 40 Punkte: 60 %), und die
         * Meisterschaft bringt je Punkt 0,75 % Aussicht auf ein zweites Erz.
         */
        MINING(() -> Items.IRON_PICKAXE, 2.0, 1.0, 0xFFD08B5B),
        /**
         * Holzfällen (seit 1.11): Stämme fallen mit der Axt je Punkt 2,5 % schneller (in der Meisterschaft 1,25 %; 40 Punkte: 75 %),
         * und die Meisterschaft bringt je Punkt 1 % Aussicht auf einen Stamm mehr.
         */
        WOODCUTTING(() -> Items.IRON_AXE, 2.5, 1.25, 0xFF9CC25A),
        /**
         * Ackerbau (seit 1.11): Reife Feldfrüchte geben je Punkt mit 2,5 % Aussicht eine Ernte mehr (in der Meisterschaft 1,5 %; 40
         * Punkte: 80 %), und die Meisterschaft sät je Punkt mit 2,5 % Aussicht gleich wieder aus.
         */
        FARMING(() -> Items.IRON_HOE, 2.5, 1.5, 0xFFF0D060);

        private final Supplier<Item> icon;
        private final double perPoint;
        private final double perMastery;
        private final int color;

        Talent(Supplier<Item> icon, double perPoint, double perMastery, int color) {
            this.icon = icon;
            this.perPoint = perPoint;
            this.perMastery = perMastery;
            this.color = color;
        }

        public ItemStack icon() {
            return new ItemStack(this.icon.get());
        }

        /** Was ein Punkt bringt (Schaden, Leben, Prozent Tempo, Rüstung, Mana, Glück). */
        public double perPoint() {
            return this.perPoint;
        }

        /** Was ein Punkt der Meisterschaft bringt (ab Punkt {@value HeroLevel#MASTERY}; in der Großmeisterschaft die Hälfte). */
        public double perMastery() {
            return this.perMastery;
        }

        /** Was {@code points} Punkte zusammen bringen (Grundknoten, Meisterschaft, Großmeisterschaft). */
        public double value(int points) {
            int base = Math.min(points, MASTERY);
            return this.perPoint * base + this.perMastery * mastered(points);
        }

        /** Farbe (ARGB). */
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

    /**
     * Wie viele Punkte der Meisterschaft {@code points} Punkte eines Talents wert sind: die Punkte 21 bis 40 ganz, die der
     * Großmeisterschaft (41 bis 80) halb.
     */
    public static double mastered(int points) {
        return Mth.clamp(points - MASTERY, 0, GRAND - MASTERY) + GRAND_SHARE * Math.max(0, points - GRAND);
    }

    /** Wie viele Punkte {@code points} Punkte eines Talents wert sind, wenn jeder gleich zählt (die der Großmeisterschaft halb). */
    public static double counted(int points) {
        return Math.min(points, GRAND) + GRAND_SHARE * Math.max(0, points - GRAND);
    }

    /** Angelkunst: um welchen Anteil die Fische schneller beißen (je Punkt 1,5 %, in der Meisterschaft 1 %; höchstens 60 %). */
    public static float fishingHaste(Player player) {
        return (float) Math.min(FISHING_HASTE_CAP, Talent.FISHING.value(of(player).points(Talent.FISHING)) / 100.0);
    }

    /** Angelkunst: um wie viel größer die Fangzone im Drill ist (je Punkt 1 %, in der Großmeisterschaft 0,5 %). */
    public static float fishingZone(Player player) {
        return (float) (FISHING_ZONE * counted(of(player).points(Talent.FISHING)));
    }

    /**
     * Angelkunst in der Meisterschaft: Glück beim Angeln (je Punkt über {@value #MASTERY} 0,1) – seit 3.6.2 dazu der Schatzangler
     * aus dem Talentbaum (je Punkt 0,15).
     */
    public static float fishingLuck(Player player) {
        Hero hero = of(player);
        return (float) (FISHING_LUCK * mastered(hero.points(Talent.FISHING))) + HeroSkill.TREASURE_LUCK * hero.rank(HeroSkill.TREASURE_ANGLER);
    }

    /** Angelkunst: Fangzone je Punkt, Glück je Punkt der Meisterschaft, wie schnell es höchstens beißt. */
    public static final float FISHING_ZONE = 0.01f;
    public static final float FISHING_LUCK = 0.1f;
    public static final double FISHING_HASTE_CAP = 0.6;

    /** Bogenschießen, Bergbau, Holzfällen und Ackerbau: was ein Punkt der Meisterschaft bringt (seit 1.11). */
    public static final float ARCHERY_SAVE = 0.015f;
    public static final float MINING_DOUBLE = 0.0075f;
    public static final float WOOD_EXTRA = 0.01f;
    public static final float FARM_REPLANT = 0.025f;

    private static double mastery(Player player, Talent talent) {
        return mastered(of(player).points(talent));
    }

    private static float share(Player player, Talent talent) {
        return (float) (talent.value(of(player).points(talent)) / 100.0);
    }

    /** Bogenschießen: um welchen Anteil Pfeile härter treffen (40 Punkte: 75 %, 80 Punkte: 100 %; dazu die Schussgewalt, seit 3.9.0). */
    public static float archeryBonus(Player player) {
        return share(player, Talent.ARCHERY) + (float) stat(of(player), HeroSkill.Stat.ARROW);
    }

    /** Bogenschießen in der Meisterschaft: Aussicht, dass ein Pfeil nicht verbraucht wird (40 Punkte: 30 %, 80 Punkte: 60 %). */
    public static float archerySave(Player player) {
        return (float) (ARCHERY_SAVE * mastery(player, Talent.ARCHERY));
    }

    /** Bergbau: um welchen Anteil die Spitzhacke schneller abbaut (40 Punkte: 60 %, 80 Punkte: 80 %). */
    public static float miningSpeed(Player player) {
        return share(player, Talent.MINING);
    }

    /** Bergbau in der Meisterschaft: Aussicht auf ein zweites Erz (40 Punkte: 15 %, 80 Punkte: 30 %). */
    public static float miningDouble(Player player) {
        return (float) (MINING_DOUBLE * mastery(player, Talent.MINING));
    }

    /** Holzfällen: um welchen Anteil die Axt Stämme schneller fällt (40 Punkte: 75 %, 80 Punkte: 100 %). */
    public static float woodSpeed(Player player) {
        return share(player, Talent.WOODCUTTING);
    }

    /** Holzfällen in der Meisterschaft: Aussicht auf einen Stamm mehr (40 Punkte: 20 %, 80 Punkte: 40 %). */
    public static float woodExtra(Player player) {
        return (float) (WOOD_EXTRA * mastery(player, Talent.WOODCUTTING));
    }

    /** Ackerbau: Aussicht auf eine Ernte mehr (40 Punkte: 80 %; höchstens immer). */
    public static float farmingExtra(Player player) {
        return Math.min(1.0f, share(player, Talent.FARMING));
    }

    /** Ackerbau in der Meisterschaft: Aussicht, dass gleich wieder ausgesät wird (40 Punkte: 50 %, 80 Punkte und mit der Großen Ernte: immer). */
    public static float farmingReplant(Player player) {
        if (of(player).rank(HeroSkill.HARVEST) > 0) {
            return 1.0f;
        }
        return (float) Math.min(1.0, FARM_REPLANT * mastery(player, Talent.FARMING));
    }

    /** Rüstungshärte durch die Meisterschaft der Zähigkeit: +0,25 je Punkt über {@value #MASTERY} (in der Großmeisterschaft die Hälfte). */
    public static final double MASTERY_TOUGHNESS = 0.25;

    /** Rüstungshärte aus der Meisterschaft der Zähigkeit. */
    public static double masteryToughness(int points) {
        return MASTERY_TOUGHNESS * mastered(points);
    }

    /**
     * Was der Held gesammelt hat: Heldenerfahrung, die Punkte in jedem Knoten des Talentbaums (in der Reihenfolge von
     * {@link HeroSkill}; seit 3.6.2 – zuvor die Punkte der Talente) und wie viele Biome er schon entdeckt hat.
     */
    public record Hero(int experience, List<Integer> skills, int discoveries) {
        public static final Hero NONE = new Hero(0, List.of(), 0);
        /**
         * Gespeichert mit der Fassung der Stufenkurve; ältere Helden werden beim Laden auf die neue Kurve umgerechnet und bekommen –
         * seit dem großen Talentbaum (3.8.0, Fassung 4) – ihre Punkte zurück, ebenso Helden von vor dem Talentbaum (frei verteilte
         * Talentpunkte unter {@code talents}).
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
            int xp = curve < 3 ? upgrade(curve, experience) : experience;
            if (curve < STEEP_CURVE) {
                // der steilere Weg (1.0 Beta 3): dieselbe Stufe, derselbe Anteil des Wegs – die Punkte bleiben, wo sie sind
                xp = steeper(xp);
            }
            if (curve < ZERO_CURVE) {
                // von Stufe 0 an (1.0 Beta 11): dieselbe Zahl, derselbe Anteil des Wegs – und ein Talentpunkt mehr
                xp = zeroBased(xp);
            }
            if (curve < HUGE_TREE_CURVE) {
                // der große Talentbaum (3.8.0): dieselbe Erfahrung, aber ein neuer Baum – alle Punkte zurück
                // (seit 3.9.0 der riesige Talentbaum: wer schon im großen Baum war, bekommt die Punkte wieder zurück)
                boolean spent = skills.map(list -> list.stream().anyMatch(p -> p > 0)).orElse(false) || oldTalents.stream().anyMatch(p -> p > 0);
                Hero hero = new Hero(xp, List.of(), discoveries);
                if (curve < 4) {
                    upgraded(hero);
                } else {
                    huge(hero);
                }
                if (spent) {
                    refunded(hero);
                }
                return hero;
            }
            Hero hero = new Hero(xp, skills.orElse(List.of()), discoveries);
            if (curve < ZERO_CURVE && experience > 0) {
                zeroed(hero);
            }
            return hero;
        }

        /**
         * Ein Held mit Punkten in den alten Talenten (Vorführungen, Tests): je Talent die ersten zwanzig in den Grundknoten, die
         * nächsten zwanzig in die Meisterschaft, der Rest in die Großmeisterschaft – ohne auf die Vorgänger im Baum zu achten.
         */
        public static Hero withTalents(int experience, List<Integer> talents, int discoveries) {
            List<Integer> list = new ArrayList<>();
            for (int i = 0; i < HeroSkill.values().length; i++) {
                list.add(0);
            }
            for (Talent talent : Talent.values()) {
                int p = talent.ordinal() < talents.size() ? Mth.clamp(talents.get(talent.ordinal()), 0, MAX_TALENT) : 0;
                list.set(HeroSkill.base(talent).ordinal(), Math.min(p, MASTERY));
                list.set(HeroSkill.mastery(talent).ordinal(), Mth.clamp(p - MASTERY, 0, GRAND - MASTERY));
                list.set(HeroSkill.grand(talent).ordinal(), Math.max(0, p - GRAND));
            }
            return new Hero(experience, list, discoveries);
        }

        /** Die Punkte in einem Knoten. */
        public int rank(HeroSkill skill) {
            return this.skills.get(skill.ordinal());
        }

        /** Hat der Vorgänger dieses Knotens genug Punkte (die Stufe außer Acht gelassen)? */
        public boolean reached(HeroSkill skill) {
            HeroSkill parent = skill.parent();
            return parent == null || this.rank(parent) >= skill.need();
        }

        /**
         * Ist dieser Knoten offen – hat sein Vorgänger genug Punkte, ist der Held stufenhoch genug (seit 3.8.0) und, für eine Krone
         * (seit 3.9.0), stecken genug Punkte in ihrem Ast?
         */
        public boolean unlocked(HeroSkill skill) {
            return this.reached(skill) && this.level() >= skill.level() && this.filled(skill);
        }

        /** Stecken genug Punkte im Ast dieser Krone ({@link HeroSkill#CROWN_POINTS}, die Krone selbst nicht mitgezählt)? Andere Knoten: ja. */
        public boolean filled(HeroSkill skill) {
            return !skill.crown() || this.points(skill.branch()) - this.rank(skill) >= HeroSkill.CROWN_POINTS;
        }

        /**
         * Sieht er diesen Knoten im Talentbaum (seit 3.7.2)? Nur, was er schon erforscht hat und was sich ihm als Nächstes öffnet – ein
         * Knoten zeigt sich erst, wenn der davor genug Punkte hat (fehlt nur die Stufe, sieht er ihn versiegelt, mit der Stufe darauf);
         * alles dahinter bleibt verborgen (ohne Bild, Namen und Ast).
         */
        public boolean revealed(HeroSkill skill) {
            return this.reached(skill) || this.rank(skill) > 0;
        }

        /**
         * Stehen alle Punkte in offenen Knoten – und in der Legende nicht mehr, als sie auf seiner Stufe fasst (sonst stimmt etwas nicht –
         * siehe {@link HeroLevel#settle})?
         */
        public boolean valid() {
            for (HeroSkill skill : HeroSkill.values()) {
                if (this.rank(skill) > 0 && !this.unlocked(skill)) {
                    return false;
                }
            }
            return this.rank(HeroSkill.LEGEND) <= HeroSkill.legendRoom(this.level());
        }

        /** Die Punkte eines alten Talents: Grundknoten, Meisterschaft und Großmeisterschaft zusammen (0 bis 80). */
        public int points(Talent talent) {
            return this.rank(HeroSkill.base(talent)) + this.rank(HeroSkill.mastery(talent)) + this.rank(HeroSkill.grand(talent));
        }

        /** Die Punkte in einem Ast (die Legende in der Mitte zählt in keinem mit). */
        public int points(HeroSkill.Branch branch) {
            int sum = 0;
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() == branch && !skill.legend()) {
                    sum += this.rank(skill);
                }
            }
            return sum;
        }

        /** Die Punkte in einem Weg (die Legende in der Mitte zählt in keinem mit). */
        public int points(HeroSkill.Arm arm) {
            int sum = 0;
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch().arm() == arm && !skill.legend()) {
                    sum += this.rank(skill);
                }
            }
            return sum;
        }

        public int level() {
            return levelFor(this.experience);
        }

        /** Verteilte Talentpunkte. */
        public int spent() {
            int sum = 0;
            for (int points : this.skills) {
                sum += points;
            }
            return sum;
        }

        /** Alle Talentpunkte, die seine Stufe hergibt (einer je Stufe). */
        public int earned() {
            return pointsFor(this.level());
        }

        /** Noch zu verteilende Talentpunkte. */
        public int unspent() {
            return Math.max(0, this.earned() - this.spent());
        }

        /** Derselbe Held mit {@code points} Punkten in diesem Knoten. */
        public Hero with(HeroSkill skill, int points) {
            List<Integer> list = new ArrayList<>(this.skills);
            list.set(skill.ordinal(), points);
            return new Hero(this.experience, list, this.discoveries);
        }

        /**
         * Derselbe Held mit je einem Punkt in den Stämmen dieser Wege (seit 3.9.0 führt jeder Weg erst durch seinen Stamm – für
         * Vorführungen und Tests, die einem Helden Punkte in Äste geben). Was schon mehr hat, bleibt.
         */
        public Hero withTrunk(HeroSkill.Arm... arms) {
            List<Integer> list = new ArrayList<>(this.skills);
            for (HeroSkill.Arm arm : arms) {
                for (HeroSkill skill : HeroSkill.values()) {
                    // (die Legende steht beim Stamm des Kampfes, gehört aber zu keinem Weg)
                    if (skill.branch() == arm.trunk() && !skill.legend()) {
                        list.set(skill.ordinal(), Math.max(1, list.get(skill.ordinal())));
                    }
                }
            }
            return new Hero(this.experience, list, this.discoveries);
        }

        /** Derselbe Held ohne verteilte Punkte (alle zurück). */
        public Hero cleared() {
            return new Hero(this.experience, List.of(), this.discoveries);
        }
    }

    private HeroLevel() {}

    // ------------------------------------------------------------------------------------------------ Stufen

    /**
     * Die Heldenerfahrung für jede Stufe der Kurve bis 1.0 Beta 10 (Fassung 6: Stufe 1 bis 1000; einmal berechnet, Index = Stufe) –
     * und eine Stufe darüber hinaus: Seit 1.0 Beta 11 beginnt der Held bei Stufe 0, und Stufe {@code n} braucht so viel wie zuvor
     * Stufe {@code n + 1} (Stufe 1000 also so viel wie eine 1001. alte Stufe).
     */
    private static final int[] TOTALS_V6 = new int[MAX_LEVEL + 2];
    /** Dasselbe bis 1.0 Beta 2 (Fassung 5 der Kurve) – zum Umrechnen gespeicherter Helden. */
    private static final int[] TOTALS_BEFORE = new int[MAX_LEVEL + 2];

    static {
        for (int level = 2; level <= MAX_LEVEL + 1; level++) {
            int capped = Math.min(level, MAX_LEVEL);
            double old = 1.0 + (capped - 1) * (double) (LEGACY_MAX_LEVEL - 1) / (MAX_LEVEL - 1);
            TOTALS_BEFORE[level] = (int) Math.round(legacy(old));
            // (bis 1000 genau wie in Fassung 6; die Stufe darüber setzt die Kurve fort)
            double stretched = 1.0 + (level - 1) * (double) (LEGACY_MAX_LEVEL - 1) / (MAX_LEVEL - 1);
            double before = level <= MAX_LEVEL ? TOTALS_BEFORE[level] : Math.round(legacy(stretched));
            TOTALS_V6[level] = (int) Math.round(STEEPER * (before + (double) STEP_BASE * (level - 1)));
        }
    }

    /**
     * Wie viel Heldenerfahrung man für diese Heldenstufe insgesamt braucht (Stufe 0: keine; Stufe 1: 170; Stufe 9: rund 3.600; Stufe
     * 1000: rund 31,5 Millionen) – seit 3.8.0 die Kurve bis 3.7 auf doppelt so viele Stufen verteilt, seit 1.0 Beta 3 je Stufe
     * {@value #STEP_BASE} mehr und alles anderthalbmal so viel, seit 1.0 Beta 11 von Stufe 0 an gezählt (beim Testen gewünscht).
     */
    public static int total(int level) {
        if (level <= 0) {
            return 0;
        }
        return TOTALS_V6[Math.min(level, MAX_LEVEL) + 1];
    }

    /** Die Heldenerfahrung für diese Stufe der Kurve bis 1.0 Beta 10 (Fassung 6, von Stufe 1 an gezählt) – zum Umrechnen. */
    public static int totalV6(int level) {
        if (level <= 1) {
            return 0;
        }
        return TOTALS_V6[Math.min(level, MAX_LEVEL)];
    }

    /** Die Stufe zu dieser Heldenerfahrung in der Kurve bis 1.0 Beta 10 (Fassung 6: Stufe 1 bis 1000). */
    static int levelForV6(int experience) {
        int low = 1;
        int high = MAX_LEVEL;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (experience >= totalV6(mid)) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    /**
     * Rechnet einen Helden der Kurve bis 1.0 Beta 10 (Stufe 1 bis 1000) auf die Zählung ab Stufe 0 um: Er behält die Zahl seiner
     * Stufe und den Anteil des Wegs zur nächsten – und weil jede Stufe nun genau so viele Punkte gibt, wie sie zählt, einen
     * Talentpunkt mehr. Niemand steht danach niedriger da; nur der weitere Weg ist eine Stufe länger.
     */
    public static int zeroBased(int experience) {
        int level = levelForV6(experience);
        if (level >= MAX_LEVEL) {
            long over = Math.max(0L, experience - (long) totalV6(MAX_LEVEL));
            return (int) Math.min(Integer.MAX_VALUE, total(MAX_LEVEL) + over);
        }
        int from = totalV6(level);
        double progress = Mth.clamp((experience - from) / (double) (totalV6(level + 1) - from), 0.0, 1.0);
        return total(level) + (int) Math.floor(progress * (total(level + 1) - total(level)));
    }

    /** Die Heldenerfahrung für diese Stufe bis 1.0 Beta 2 (Stufe 1000: 20.913.566). */
    public static int totalBefore(int level) {
        if (level <= 1) {
            return 0;
        }
        return TOTALS_BEFORE[Math.min(level, MAX_LEVEL)];
    }

    /**
     * Rechnet Heldenerfahrung der Kurve bis 1.0 Beta 2 auf die steilere um: dieselbe Stufe, derselbe Anteil des Wegs zur nächsten –
     * niemand verliert eine Stufe (und keinen Talentpunkt), nur der weitere Weg wird länger.
     */
    public static int steeper(int experience) {
        int low = 1;
        int high = MAX_LEVEL;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (experience >= totalBefore(mid)) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        if (low >= MAX_LEVEL) {
            long over = Math.round((experience - (long) totalBefore(MAX_LEVEL)) * STEEPER);
            return (int) Math.min(Integer.MAX_VALUE, totalV6(MAX_LEVEL) + over);
        }
        int from = totalBefore(low);
        double progress = Mth.clamp((experience - from) / (double) (totalBefore(low + 1) - from), 0.0, 1.0);
        return totalV6(low) + (int) Math.floor(progress * (totalV6(low + 1) - totalV6(low)));
    }

    /** Hinter der alten Legende: so viel teurer wird jede weitere alte Stufe. */
    public static final int LATE_GROWTH = 120;

    /** Die Kurve bis 3.7 (Stufe 1 bis 500), auch zwischen den Stufen: bis zur Legende 60 · (L − 1)^2,15, dahinter sanfter. */
    static double legacy(double oldLevel) {
        if (oldLevel <= 1.0) {
            return 0.0;
        }
        if (oldLevel <= LEGEND_LEVEL) {
            return CURVE * Math.pow(oldLevel - 1.0, CURVE_POWER);
        }
        double n = oldLevel - LEGEND_LEVEL;
        long step = early(LEGEND_LEVEL) - early(LEGEND_LEVEL - 1);
        return early(LEGEND_LEVEL) + n * step + LATE_GROWTH * n * (n + 1.0) / 2.0;
    }

    /** Die Heldenerfahrung für die Stufe {@code level} der Kurve bis 3.7 (für das Umrechnen alter Helden). */
    static int legacyTotal(int level) {
        if (level <= 1) {
            return 0;
        }
        return (int) Math.round(legacy(Math.min(level, LEGACY_MAX_LEVEL)));
    }

    /** Die Kurve bis zur alten Legende. */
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
     * Rechnet Heldenerfahrung der ersten Kurve (bis 0.60) auf die zweite um: gleiche Stufe, gleicher Anteil des Wegs zur nächsten –
     * niemand verlor eine Stufe, nur der weitere Weg wurde länger.
     */
    public static int migrate(int oldExperience) {
        int level = 1;
        while (level < LEGEND_LEVEL && oldExperience >= oldTotal(level + 1)) {
            level++;
        }
        if (level >= LEGEND_LEVEL) {
            return legacyTotal(LEGEND_LEVEL);
        }
        int from = oldTotal(level);
        float progress = Mth.clamp((oldExperience - from) / (float) (oldTotal(level + 1) - from), 0.0f, 1.0f);
        return legacyTotal(level) + (int) Math.floor(progress * (legacyTotal(level + 1) - legacyTotal(level)));
    }

    /**
     * Rechnet einen Helden von vor 1.9.1 (Weg bis 200, je Stufe eine Kraftstufe) auf den Weg bis 500 um: auf die erste Stufe, die ihn
     * damals genauso stark machte wie seine alte ({@link #stretched(int)}), und denselben Anteil des Wegs zur nächsten.
     */
    public static int stretch(int experience) {
        int level = 1;
        while (level < OLD_MAX_LEVEL && experience >= legacyTotal(level + 1)) {
            level++;
        }
        if (level >= OLD_MAX_LEVEL) {
            return legacyTotal(LEGACY_MAX_LEVEL);
        }
        float progress = Mth.clamp((experience - legacyTotal(level)) / (float) (legacyTotal(level + 1) - legacyTotal(level)), 0.0f, 1.0f);
        int from = legacyTotal(stretched(level));
        int to = legacyTotal(stretched(level + 1));
        return from + (int) Math.floor(progress * (to - from));
    }

    /** Die Stufe, die von 1.9.1 bis 3.7 so stark machte wie Stufe {@code oldLevel} bis dahin (200 wurde 500). */
    public static int stretched(int oldLevel) {
        int steps = Math.max(0, Math.min(oldLevel, OLD_MAX_LEVEL) - 1);
        return 1 + (steps * (LEGACY_MAX_LEVEL - 1) + MIGHT_STEPS - 1) / MIGHT_STEPS;
    }

    /** Hebt gespeicherte Heldenerfahrung einer sehr alten Fassung der Stufenkurve (vor 1.9.1) auf die heutige. */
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

    /** Helden, die beim Laden auf eine neue Kurve gehoben wurden – sie erfahren es beim Einloggen. */
    private static final Set<Hero> UPGRADED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private static Hero upgraded(Hero hero) {
        synchronized (UPGRADED) {
            UPGRADED.add(hero);
        }
        return hero;
    }

    /** Helden, deren verteilte Punkte beim Laden zurückgegeben wurden (der Talentbaum 3.6.2, der große Talentbaum 3.8.0). */
    private static final Set<Hero> REFUNDED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private static Hero refunded(Hero hero) {
        synchronized (REFUNDED) {
            REFUNDED.add(hero);
        }
        return hero;
    }

    /** Helden, die beim Laden auf die Zählung ab Stufe 0 kamen (1.0 Beta 11) – sie erfahren es beim Einloggen. */
    private static final Set<Hero> ZEROED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private static Hero zeroed(Hero hero) {
        synchronized (ZEROED) {
            ZEROED.add(hero);
        }
        return hero;
    }

    /** Helden aus dem großen Talentbaum (3.8.0), die beim Laden in den riesigen Baum (3.9.0) kamen – sie erfahren es beim Einloggen. */
    private static final Set<Hero> HUGE = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private static Hero huge(Hero hero) {
        synchronized (HUGE) {
            HUGE.add(hero);
        }
        return hero;
    }

    /** Talentpunkte auf dieser Stufe (seit 3.8.0): einer je Stufe – seit 1.0 Beta 11 von Stufe 0 an, auf Stufe 1000 also 1000. */
    public static int pointsFor(int level) {
        return Math.max(0, Math.min(level, MAX_LEVEL));
    }

    /** Die Heldenstufe zu dieser Heldenerfahrung (seit 1.0 Beta 11 von 0 an). */
    public static int levelFor(int experience) {
        int low = 0;
        int high = MAX_LEVEL;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (experience >= total(mid)) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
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
     * Gibt dem Helden Heldenerfahrung (bis zur höchsten Stufe). Steigt er auf, gibt es Klang, Funken und die Aufstiegs-Szene –
     * und je Stufe einen Talentpunkt.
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
        // Lernbegierig (seit 3.8.0) und die kleinen Knoten der Wissbegier (seit 3.9.0): je Punkt 1 % mehr
        double learner = HeroSkill.LEARNER_XP * hero.rank(HeroSkill.LEARNER) + stat(hero, HeroSkill.Stat.XP);
        if (learner > 0.0) {
            amount = Mth.ceil(amount * (1.0 + learner));
        }
        int cap = total(MAX_LEVEL);
        if (hero.experience() >= cap) {
            return;
        }
        int before = hero.level();
        Hero next = new Hero((int) Math.min(cap, (long) hero.experience() + amount), hero.skills(), hero.discoveries());
        player.setData(ModAttachments.HERO, next);
        if (next.level() > before) {
            celebrate(player, before, next.level());
            apply(player);
        }
    }

    /**
     * Der Aufstieg: Auf dem Bildschirm des Helden läuft die Aufstiegs-Szene (Abzeichen, Strahlen, die neue Stufe und der Talentpunkt); in
     * der Welt sehen alle einen Lichtring, der vom Helden aus über den Boden läuft, eine goldene Spirale, die an ihm aufsteigt, und Funken
     * – alle hundert Stufen dazu ein Feuerwerk und eine Fanfare. Öffnen sich mit der Stufe Knoten im Baum, die der Held schon sieht,
     * sagt es der Chat.
     */
    private static void celebrate(ServerPlayer player, int from, int level) {
        ServerLevel world = player.level();
        boolean milestone = level / 100 > from / 100;
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        int rgb = COLOR & 0xFFFFFF;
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
            world.sendParticles(viewer, ParticleTypes.TOTEM_OF_UNDYING, false, false, x, y + 1.3, z, milestone ? 70 : 26, 0.35, 0.6, 0.35,
                    milestone ? 0.5 : 0.28);
            world.sendParticles(viewer, ParticleTypes.ENCHANT, false, false, x, y + 1.0, z, 40, 0.6, 0.8, 0.6, 1.2);
            if (milestone) {
                world.sendParticles(viewer, ParticleTypes.FIREWORK, false, false, x, y + 2.6, z, 60, 0.15, 0.15, 0.15, 0.22);
            }
        }
        world.playSound(null, x, y, z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 0.8f);
        world.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.2f);
        if (milestone) {
            world.playSound(null, x, y, z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1.0f);
            world.playSound(null, x, y, z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.1f);
        }
        // was sich mit der Stufe im Baum öffnet – nur, was der Held schon sieht (das Verborgene bleibt verborgen)
        Hero hero = of(player);
        MutableComponent opened = null;
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.level() > from && skill.level() <= level && hero.reached(skill)) {
                MutableComponent name = Component.translatable(skill.translationKey()).withColor(skill.color() & 0xFFFFFF);
                opened = opened == null ? name : opened.append(Component.literal(", ").withStyle(ChatFormatting.GRAY)).append(name);
            }
        }
        if (opened != null) {
            player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.tree_opened", opened).withStyle(ChatFormatting.GOLD));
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
        int full = killExperience(victim);
        int share = Math.round(full * FOLLOWER_SHARE);
        ServerPlayer killer = event.getSource().getEntity() instanceof ServerPlayer player ? player : null;
        ServerPlayer master = killer == null && event.getSource().getEntity() instanceof OwnableEntity follower
                && follower.getOwner() instanceof ServerPlayer owner ? owner : null;
        // Seit 1.1.2: Wer den Gegner selbst getroffen hat, bekommt die volle Erfahrung, auch wenn ein anderer den letzten Schlag setzt.
        // (Bei Bossen gibt sie den übrigen Mitstreitern BossParty#honour.)
        boolean boss = io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty.isBoss(victim);
        List<ServerPlayer> victors = KillCredit.victors(event);
        for (ServerPlayer victor : victors) {
            if (!boss || victor == killer || victor == master) {
                award(victor, full);
            }
        }
        if (master != null && !victors.contains(master)) {
            award(master, share);
        }
        if (!boss) {
            for (ServerPlayer lord : KillCredit.lords(event)) {
                if (lord != master && !victors.contains(lord)) {
                    award(lord, share);
                }
            }
        }
    }

    /**
     * Abgebaut: Erz und Spawner bringen Heldenerfahrung. Als Letztes (seit 1.0 Beta 5) – was ein Bauverbot (Dungeon, Stadt, Bann)
     * abbricht, kommt hier gar nicht erst an, sonst gäbe es die Erfahrung für einen Block, der stehen bleibt.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.hasInfiniteMaterials()) {
            return;
        }
        // ein Monster-Spawner (seit 1.0 Beta 5): viel Heldenerfahrung – aufheben lässt er sich nicht, also auch nicht wieder setzen
        if (event.getState().is(net.minecraft.world.level.block.Blocks.SPAWNER)) {
            award(player, SPAWNER_EXPERIENCE);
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
        // verleiht (Aufträge, Vampir …): Sie feiern, was schon Erfahrung gebracht hat. Die große Sammlung (seit 1.0 Beta 17)
        // ist nur zum Sammeln da: Mit über tausend Einträgen würde sie sonst jeden Helden zur Legende machen.
        net.minecraft.advancements.Advancement advancement = event.getAdvancement().value();
        if (event.getEntity() instanceof ServerPlayer player && advancement.parent().isPresent() && !granted(advancement)
                && !io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.contains(event.getAdvancement().id())) {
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

    /**
     * Warum ein Punkt nicht in einen Knoten passt (oder {@code null}, wenn er passt): "locked" (der Vorgänger hat zu wenig), "level"
     * (versiegelt bis zu einer Stufe), "branch" (eine Krone: zu wenige Punkte in ihrem Ast, seit 3.9.0), "full", "room" (die Legende
     * fasst auf dieser Stufe nicht mehr, seit 1.0 Beta 7) oder "no_points".
     */
    public static String blocked(Hero hero, HeroSkill skill) {
        if (!hero.reached(skill)) {
            return "locked";
        }
        if (hero.level() < skill.level()) {
            return "level";
        }
        if (!hero.filled(skill)) {
            return "branch";
        }
        if (hero.rank(skill) >= skill.max()) {
            return "full";
        }
        if (skill.legend() && hero.rank(skill) >= HeroSkill.legendRoom(hero.level())) {
            return "room";
        }
        if (hero.unspent() <= 0) {
            return "no_points";
        }
        return null;
    }

    /**
     * Einen Talentpunkt in einen Knoten des Talentbaums stecken (seit 3.6.2): nur, wenn noch einer frei ist, der Knoten nicht voll
     * ist, sein Vorgänger genug Punkte hat und der Held stufenhoch genug ist – tiefer im Baum geht es erst weiter, wenn man in diese
     * Richtung gelevelt hat.
     */
    public static boolean spend(ServerPlayer player, HeroSkill skill) {
        Hero hero = of(player);
        if (blocked(hero, skill) != null) {
            return false;
        }
        boolean opens = false;
        Hero next = hero.with(skill, hero.rank(skill) + 1);
        for (HeroSkill child : skill.children()) {
            opens |= !hero.reached(child) && next.reached(child);
        }
        player.setData(ModAttachments.HERO, next);
        apply(player);
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.tree(player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6f,
                1.3f);
        if (opens) {
            // ein neuer Weg im Baum ist frei
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS,
                    0.9f, 1.2f);
        }
        if (hero.rank(skill) == 0) {
            if (skill == HeroSkill.PAT) {
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.reward.pat", Component.keybind("key.kingdomsatwar.pat"))
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            } else if (skill == HeroSkill.IMMORTAL) {
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.reward.immortal", immortalMinutes(next))
                        .withStyle(ChatFormatting.GOLD));
            } else if (skill.ability() != null) {
                HeroAbilities.introduced(player);
                HeroAbility ability = skill.ability();
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.ability_up", Component.translatable(ability.translationKey())
                        .withColor(ability.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD), Component.keybind("key.kingdomsatwar.ability")
                        .copy().withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.AQUA));
            } else if (skill.crown()) {
                // die Krone eines Asts (seit 3.9.0): eine eigene Feier, und alle hören davon
                HeroCrowns.crowned(player, skill);
            } else if (skill.jewel()) {
                // ein Kleinod (seit 1.0 Beta 4): eine kleinere Feier in der Farbe des Asts
                HeroJewels.won(player, skill);
            }
        }
        if (full(next, skill.branch()) && !full(hero, skill.branch()) && !skill.branch().trunk()) {
            HeroCrowns.completed(player, skill.branch());
        }
        return true;
    }

    /** Ist dieser Ast ganz voll – jeder Knoten mit allen Punkten (seit 3.9.0: dann leuchtet er golden, im Baum und am Helden)? */
    public static boolean full(Hero hero, HeroSkill.Branch branch) {
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.branch() == branch && hero.rank(skill) < skill.max()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Einen Talentpunkt in ein altes Talent stecken: in den Grundknoten, ist der voll, in die Meisterschaft, dann in die
     * Großmeisterschaft (Befehle, Tests und Vorführungen; im Spiel geht es über den Baum).
     */
    public static boolean spend(ServerPlayer player, Talent talent) {
        Hero hero = of(player);
        HeroSkill base = HeroSkill.base(talent);
        HeroSkill mastery = HeroSkill.mastery(talent);
        return spend(player, hero.rank(base) < base.max() ? base : hero.rank(mastery) < mastery.max() ? mastery : HeroSkill.grand(talent));
    }

    /** Was das Neuverteilen des ganzen Baums kostet (in Bronze). */
    public static int resetCost(Hero hero) {
        return hero.spent() * RESET_PER_POINT;
    }

    /** Der ganze Talentbaum zurück – gegen {@value #RESET_PER_POINT} Bronze je verteiltem Punkt. */
    public static boolean reset(ServerPlayer player) {
        Hero hero = of(player);
        int cost = resetCost(hero);
        if (cost == 0 || !player.hasInfiniteMaterials() && !Coins.canAfford(player, cost)) {
            return false;
        }
        if (!player.hasInfiniteMaterials()) {
            Coins.pay(player, cost);
        }
        player.setData(ModAttachments.HERO, hero.cleared());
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
     * {@code /kaw hero} (nur mit Cheats bzw. für Operatoren): {@code /kaw hero} zeigt Stufe, Erfahrung und freie Punkte;
     * {@code xp add <Menge> [Spieler]} gibt Heldenerfahrung (mit Aufstiegs-Szene), {@code xp set <Menge> [Spieler]} setzt
     * sie, {@code level <Stufe> [Spieler]} springt auf eine Heldenstufe, {@code reset [Spieler]} fängt von vorn an.
     */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> command() {
        var amount = com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, total(MAX_LEVEL));
        var levels = com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, MAX_LEVEL);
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
            source.sendSuccess(() -> Component.translatable("commands.kingdomsatwar.hero.status", player.getDisplayName(), hero.level(),
                    String.format(Locale.GERMANY, "%,d", hero.experience()),
                    String.format(Locale.GERMANY, "%,d", hero.level() >= MAX_LEVEL ? total(MAX_LEVEL) : total(hero.level() + 1)), hero.unspent()), true);
        }
        return players.size();
    }

    /** Setzt alles auf einmal (Befehle, Tests) und wendet die Talente an. */
    public static void set(Player player, Hero hero) {
        player.setData(ModAttachments.HERO, hero);
        apply(player);
    }

    /** Erholung des Manas: je Punkt Zauberkunst 4 % schneller (in der Großmeisterschaft 2 %). */
    public static final float REGEN_PER_ARCANA = 0.04f;

    /** Mana mehr durch Zauberkunst, Heldengeist und die kleinen Knoten der Manaader. */
    public static float bonusMana(Player player) {
        Hero hero = of(player);
        return (float) (Talent.ARCANA.value(hero.points(Talent.ARCANA)) + spiritMana(hero) + stat(hero, HeroSkill.Stat.MANA));
    }

    /** Erholung des Manas: Zauberkunst, Klarer Geist, Heldengeist und die kleinen Knoten der Sammlung. */
    public static float manaRegenFactor(Player player) {
        Hero hero = of(player);
        return 1.0f + (float) counted(hero.points(Talent.ARCANA)) * REGEN_PER_ARCANA + HeroSkill.CLARITY_REGEN * hero.rank(HeroSkill.CLARITY)
                + HeroSkill.HERO_SPIRIT_REGEN * hero.rank(HeroSkill.HERO_SPIRIT) + (float) stat(hero, HeroSkill.Stat.MANA_REGEN);
    }

    /** Was die kleinen Knoten (seit 3.9.0) zusammen für {@code stat} bringen: je Punkt {@link HeroSkill.Stat#perPoint()}. */
    public static double stat(Hero hero, HeroSkill.Stat stat) {
        double sum = 0.0;
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.stat() == stat) {
                sum += hero.rank(skill);
            }
        }
        return sum * stat.perPoint();
    }

    /** Was die Knoten der Lage (seit 3.9.0) für {@code situation} zusammen an Schaden bringen (Anteil). */
    public static float situation(Hero hero, HeroSkill.Situation situation) {
        int sum = 0;
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.situation() == situation) {
                sum += hero.rank(skill);
            }
        }
        return sum * situation.perPoint();
    }

    // ------------------------------------------------------------------------------------------------ Heldenkraft (seit 3.8.0 im Baum)

    /** Lebenspunkte des Heldenherzens: je Punkt einer (vierzig Punkte: zwanzig Herzen). */
    public static double heartHealth(Hero hero) {
        return HeroSkill.HERO_HEART_HEALTH * hero.rank(HeroSkill.HERO_HEART);
    }

    /** Schaden der Heldenhand: je Punkt 0,2 (vierzig Punkte: 8). */
    public static double mightDamage(Hero hero) {
        return HeroSkill.HERO_MIGHT_DAMAGE * hero.rank(HeroSkill.HERO_MIGHT);
    }

    /** Rüstungshärte der Heldenhaut: je Punkt 0,25 (28 Punkte: 7). */
    public static double hideToughness(Hero hero) {
        return HeroSkill.HERO_HIDE_TOUGHNESS * hero.rank(HeroSkill.HERO_HIDE);
    }

    /** Mana des Heldengeists: je Punkt 10 (vierzig Punkte: 400). */
    public static int spiritMana(Hero hero) {
        return HeroSkill.HERO_SPIRIT_MANA * hero.rank(HeroSkill.HERO_SPIRIT);
    }

    /** Was die Legende bringt (seit 1.0 Beta 7): so viel mehr Schaden und Leben (Anteil; 200 Punkte: 1, also doppelt so viel). */
    public static float legend(Hero hero) {
        return HeroSkill.LEGEND_BONUS * hero.rank(HeroSkill.LEGEND);
    }

    /**
     * Kennungen der Steigerungen: die Heldenkraft (bis 3.7 von selbst mit der Stufe, seit 3.8.0 aus Heldenherz, Heldenhand und
     * Heldenhaut – dieselben Kennungen, damit alte Spielstände nichts doppelt tragen) und die Meisterschaft der Zähigkeit.
     */
    private static final Identifier LEVEL_HEALTH_ID = KingdomsAtWar.id("hero_level_health");
    private static final Identifier LEVEL_DAMAGE_ID = KingdomsAtWar.id("hero_level_damage");
    private static final Identifier LEVEL_TOUGHNESS_ID = KingdomsAtWar.id("hero_level_toughness");
    private static final Identifier MASTERY_TOUGHNESS_ID = KingdomsAtWar.id("hero_toughness_mastery");
    /** Kennungen der Knoten, die einfach Werte heben (seit 3.6.2 und 3.8.0). */
    private static final Identifier STEADFAST_ID = KingdomsAtWar.id("hero_steadfast");
    private static final Identifier FEATHERFALL_ID = KingdomsAtWar.id("hero_featherfall");
    private static final Identifier SEAFARER_ID = KingdomsAtWar.id("hero_seafarer");
    private static final Identifier FRENZY_ID = KingdomsAtWar.id("hero_frenzy");
    private static final Identifier SWEEP_ID = KingdomsAtWar.id("hero_sweep");
    private static final Identifier REACH_ID = KingdomsAtWar.id("hero_reach");
    private static final Identifier FIREPROOF_ID = KingdomsAtWar.id("hero_fireproof");
    private static final Identifier BULWARK_ID = KingdomsAtWar.id("hero_bulwark");
    private static final Identifier LEAP_ID = KingdomsAtWar.id("hero_leap");
    private static final Identifier STALKER_ID = KingdomsAtWar.id("hero_stalker");
    private static final Identifier SURE_FOOT_ID = KingdomsAtWar.id("hero_sure_foot");
    private static final Identifier TOOLCRAFT_ID = KingdomsAtWar.id("hero_toolcraft");
    private static final Identifier STONEBREAKER_ID = KingdomsAtWar.id("hero_stonebreaker");
    private static final Identifier BUILDER_ID = KingdomsAtWar.id("hero_builder");
    private static final Identifier SWIMMER_ID = KingdomsAtWar.id("hero_swimmer");
    private static final Identifier DIVER_ID = KingdomsAtWar.id("hero_diver");
    /** Kennungen seit 3.9.0: die kleinen Knoten (je Wert eine Steigerung) und der Rüstschmied. */
    private static final Identifier STAT_DAMAGE_ID = KingdomsAtWar.id("hero_stat_damage");
    private static final Identifier STAT_HEALTH_ID = KingdomsAtWar.id("hero_stat_health");
    private static final Identifier STAT_ARMOR_ID = KingdomsAtWar.id("hero_stat_armor");
    private static final Identifier STAT_TOUGHNESS_ID = KingdomsAtWar.id("hero_stat_toughness");
    private static final Identifier STAT_SPEED_ID = KingdomsAtWar.id("hero_stat_speed");
    private static final Identifier STAT_ATTACK_SPEED_ID = KingdomsAtWar.id("hero_stat_attack_speed");
    private static final Identifier STAT_LUCK_ID = KingdomsAtWar.id("hero_stat_luck");
    private static final Identifier STAT_MINING_ID = KingdomsAtWar.id("hero_stat_mining");
    private static final Identifier STAT_KNOCKBACK_ID = KingdomsAtWar.id("hero_stat_knockback");
    private static final Identifier STAT_FALL_ID = KingdomsAtWar.id("hero_stat_fall");
    private static final Identifier ARMORSMITH_ID = KingdomsAtWar.id("hero_armorsmith");
    /** Seit 1.0 Beta 7: das Leben der Legende. */
    private static final Identifier LEGEND_HEALTH_ID = KingdomsAtWar.id("hero_legend_health");

    /**
     * Gehört diese Steigerung des Schadens dem Helden selbst – der Heldenhand, dem Talent Stärke oder seit 3.9.0 den kleinen Knoten der
     * Schärfe? (Seit 2.2.4: Tag und Nacht des Vampirs wirken nicht darauf – was der Held erkämpft hat, behält er.)
     */
    public static boolean heroDamage(Identifier id) {
        return id.equals(LEVEL_DAMAGE_ID) || id.equals(Talent.STRENGTH.modifierId()) || id.equals(STAT_DAMAGE_ID);
    }

    /** Die Talente als dauerhafte Steigerungen der Werte des Spielers. */
    public static void apply(Player player) {
        Hero hero = of(player);
        if (player instanceof ServerPlayer server) {
            HeroFame.publish(server, hero.level());   // die Stufe vor dem Namen, für alle sichtbar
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
        // die Heldenkraft (seit 3.8.0 im Baum)
        modifier(player, Attributes.MAX_HEALTH, LEVEL_HEALTH_ID, heartHealth(hero), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ATTACK_DAMAGE, LEVEL_DAMAGE_ID, mightDamage(hero), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ARMOR_TOUGHNESS, LEVEL_TOUGHNESS_ID, hideToughness(hero), AttributeModifier.Operation.ADD_VALUE);
        // die Knoten des Talentbaums, die einfach Werte heben
        modifier(player, Attributes.KNOCKBACK_RESISTANCE, STEADFAST_ID, HeroSkill.STEADFAST_RESIST * hero.rank(HeroSkill.STEADFAST),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, FEATHERFALL_ID, -HeroSkill.FEATHERFALL_SAVE * hero.rank(HeroSkill.FEATHERFALL),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.OXYGEN_BONUS, SEAFARER_ID, HeroSkill.SEAFARER_OXYGEN * hero.rank(HeroSkill.SEAFARER),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ATTACK_SPEED, FRENZY_ID, HeroSkill.FRENZY_SPEED * hero.rank(HeroSkill.FRENZY),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.SWEEPING_DAMAGE_RATIO, SWEEP_ID, HeroSkill.SWEEP_RATIO * hero.rank(HeroSkill.SWEEP),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ID, HeroSkill.REACH_RANGE * hero.rank(HeroSkill.REACH),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.BURNING_TIME, FIREPROOF_ID, -HeroSkill.FIREPROOF_BURN * hero.rank(HeroSkill.FIREPROOF),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, BULWARK_ID, HeroSkill.BULWARK_RESIST * hero.rank(HeroSkill.BULWARK),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.JUMP_STRENGTH, LEAP_ID, HeroSkill.LEAP_JUMP * hero.rank(HeroSkill.LEAP), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.SNEAKING_SPEED, STALKER_ID, HeroSkill.STALKER_SNEAK * hero.rank(HeroSkill.STALKER),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.STEP_HEIGHT, SURE_FOOT_ID, HeroSkill.SURE_FOOT_STEP * hero.rank(HeroSkill.SURE_FOOT),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MINING_EFFICIENCY, TOOLCRAFT_ID, HeroSkill.TOOLCRAFT_EFFICIENCY * hero.rank(HeroSkill.TOOLCRAFT),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.BLOCK_BREAK_SPEED, STONEBREAKER_ID, HeroSkill.STONEBREAKER_SPEED * hero.rank(HeroSkill.STONEBREAKER),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.BLOCK_INTERACTION_RANGE, BUILDER_ID, HeroSkill.BUILDER_RANGE * hero.rank(HeroSkill.BUILDER),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.WATER_MOVEMENT_EFFICIENCY, SWIMMER_ID, HeroSkill.SWIMMER_SPEED * hero.rank(HeroSkill.SWIMMER),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.SUBMERGED_MINING_SPEED, DIVER_ID, HeroSkill.DIVER_SPEED * hero.rank(HeroSkill.DIVER),
                AttributeModifier.Operation.ADD_VALUE);
        // die kleinen Knoten (seit 3.9.0): je Wert eine Steigerung, die alle Knoten dieses Werts zusammenfasst
        modifier(player, Attributes.ATTACK_DAMAGE, STAT_DAMAGE_ID, stat(hero, HeroSkill.Stat.DAMAGE), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MAX_HEALTH, STAT_HEALTH_ID, stat(hero, HeroSkill.Stat.HEALTH), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ARMOR, STAT_ARMOR_ID, stat(hero, HeroSkill.Stat.ARMOR), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ARMOR_TOUGHNESS, STAT_TOUGHNESS_ID, stat(hero, HeroSkill.Stat.TOUGHNESS),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MOVEMENT_SPEED, STAT_SPEED_ID, stat(hero, HeroSkill.Stat.SPEED), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.ATTACK_SPEED, STAT_ATTACK_SPEED_ID, stat(hero, HeroSkill.Stat.ATTACK_SPEED),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.LUCK, STAT_LUCK_ID, stat(hero, HeroSkill.Stat.LUCK), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.BLOCK_BREAK_SPEED, STAT_MINING_ID, stat(hero, HeroSkill.Stat.MINING),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.KNOCKBACK_RESISTANCE, STAT_KNOCKBACK_ID, stat(hero, HeroSkill.Stat.KNOCKBACK),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, STAT_FALL_ID, -stat(hero, HeroSkill.Stat.FALL),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        // Rüstschmied: mehr von aller Rüstung (vom Ganzen, auch von dem, was man trägt)
        modifier(player, Attributes.ARMOR, ARMORSMITH_ID, HeroSkill.ARMORSMITH_BONUS * hero.rank(HeroSkill.ARMORSMITH),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        // die Legende (seit 1.0 Beta 7): mehr vom ganzen Leben – den Schaden hebt HeroSkills.attack
        modifier(player, Attributes.MAX_HEALTH, LEGEND_HEALTH_ID, legend(hero), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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

    private static final Identifier STAR_LUCK_ID = KingdomsAtWar.id("hero_star_luck");

    /** Sternenglück (seit 3.9.0): nachts mehr Glück – nur solange es Nacht ist, darum nicht gespeichert (aus {@link HeroCrowns}). */
    static void starLuck(Player player, double amount) {
        AttributeInstance instance = player.getAttribute(Attributes.LUCK);
        if (instance == null) {
            return;
        }
        AttributeModifier now = instance.getModifier(STAR_LUCK_ID);
        if (amount == 0.0) {
            if (now != null) {
                instance.removeModifier(STAR_LUCK_ID);
            }
        } else if (now == null || now.amount() != amount) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(STAR_LUCK_ID, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    // ------------------------------------------------------------------------------------------------ Unsterblichkeit

    /** Nach so vielen Minuten ist das Licht der Unsterblichkeit dieses Helden wieder bereit (je Punkt nach dem ersten zwei weniger). */
    public static int immortalMinutes(Hero hero) {
        return IMMORTAL_MINUTES - HeroSkill.IMMORTAL_STEP * Math.max(0, hero.rank(HeroSkill.IMMORTAL) - 1);
    }

    /** Hat der Held das Licht der Unsterblichkeit (seit 3.8.0 ein Knoten im Baum, bis dahin der Rang des Unsterblichen)? */
    public static boolean immortal(Player player) {
        return of(player).rank(HeroSkill.IMMORTAL) > 0;
    }

    /**
     * Licht der Unsterblichkeit: Wer es hat, den bewahrt es einmal alle {@link #immortalMinutes} Minuten vor dem Tod – wie ein Totem (es
     * wirkt erst, wenn kein Totem mehr hilft): Er steht mit der Hälfte seiner Herzen wieder auf, Regeneration, Absorption und
     * Feuerschutz, ein Lichtring und eine Lichtsäule, ein Klang – und auf seinem Bildschirm die Szene des Lichts ({@code ImmortalOverlay}).
     * Gegen /kill und die Leere hilft es nicht. Es kommt vor allem anderen, was ein Tod auslöst (etwa dem Verlust aller Habe in
     * einer Kampfdimension): wen es rettet, der ist nicht gestorben.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    static void onPlayerDeath(LivingDeathEvent event) {
        immortality(event);
        // hilft auch das nicht, kann vielleicht noch ein Mitspieler aufhelfen (seit 1.0 Beta 17)
        io.github.sirschrolli.kingdomsatwar.group.Downed.tryFall(event);
    }

    private static void immortality(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.isCreative()) {
            return;
        }
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || !immortal(player)) {
            return;
        }
        int minutes = immortalMinutes(of(player));
        long now = player.level().getGameTime();
        long last = player.getData(ModAttachments.HERO_IMMORTAL);
        if (last >= 0L && now >= last && now - last < minutes * 1200L) {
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
        player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.immortal.saved", minutes).withStyle(ChatFormatting.GOLD));
        io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player,
                new io.github.sirschrolli.kingdomsatwar.network.HeroImmortalPayload(minutes));
    }

    /** Wie lange das Licht der Unsterblichkeit noch ruht (Ticks; 0: bereit). */
    public static long immortalCooldown(Player player) {
        long last = player.getData(ModAttachments.HERO_IMMORTAL);
        if (last < 0L) {
            return 0L;
        }
        long full = immortalMinutes(of(player)) * 1200L;
        long left = full - (player.level().getGameTime() - last);
        return left > full ? 0L : Math.max(0L, left);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            boolean upgraded;
            synchronized (UPGRADED) {
                upgraded = UPGRADED.remove(of(player));
            }
            boolean refunded;
            synchronized (REFUNDED) {
                refunded = REFUNDED.remove(of(player));
            }
            boolean huge;
            synchronized (HUGE) {
                huge = HUGE.remove(of(player));
            }
            boolean zeroed;
            synchronized (ZEROED) {
                zeroed = ZEROED.remove(of(player));
            }
            if (zeroed) {
                // seit 1.0 Beta 11 von Stufe 0 an gezählt: dieselbe Zahl, ein Talentpunkt mehr
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.zero_based", of(player).level()).withStyle(ChatFormatting.GOLD));
            }
            if (upgraded && (refunded || of(player).level() > 1)) {
                // der große Talentbaum (3.8.0): Stufen bis 1000, ein Punkt je Stufe, alle Punkte zurück – einmal kostenlos neu verteilen
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.great_tree", of(player).level(), MAX_LEVEL,
                        of(player).unspent()).withStyle(ChatFormatting.GOLD));
            } else if (huge && refunded) {
                // der riesige Talentbaum (3.9.0): acht Wege, zwanzig Äste, Kronen – alle Punkte zurück
                player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.huge_tree", of(player).unspent()).withStyle(ChatFormatting.GOLD));
            }
            settle(player);
        }
        apply(event.getEntity());
    }

    /**
     * Stimmen verteilte Punkte und Stufe nicht mehr zusammen (die Stufe ist gesunken) oder stecken Punkte in Knoten, die nicht offen
     * sind, bekommt der Held seine Punkte kostenlos zurück und verteilt neu.
     */
    public static boolean settle(ServerPlayer player) {
        Hero hero = of(player);
        if (hero.spent() <= hero.earned() && hero.valid()) {
            return false;
        }
        player.setData(ModAttachments.HERO, hero.cleared());
        player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.settled", hero.level()).withStyle(ChatFormatting.GOLD));
        return true;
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
