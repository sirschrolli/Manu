package io.github.sirschrolli.kingdomsatwar.entity.sea.whale;

import io.github.sirschrolli.kingdomsatwar.entity.sea.SeaCreatures;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerBiomes;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import org.jspecify.annotations.Nullable;

/**
 * Die fünf Wale der Meere (seit 2.0). Längen in Blöcken, Wege in Blöcken je Tick, Zeiten in Ticks. Gestalt und Bewegungen stehen in
 * {@code assets/kingdomsatwar/beast/wal_<gestalt>.beast} (gebaut in tools/wesen/wal.py).
 */
public enum WhaleKind {
    /** Der Sänger: springt gern, winkt mit den langen Flossen, hebt beim Abtauchen die Fluke. */
    HUMPBACK("humpback_whale", "buckelwal", 11.0f, 2.3f, 2.1f, 200.0, 0.11, 0.34, 1.0f, 78, 11, 3, 1500, 3000, 1, 3,
            new Spout(3.3, 0.75, 4.4, 0.0, 0.0), new float[][] {{4.5f, 1.5f}, {2.6f, 2.2f}, {-2.2f, 1.5f}, {-4.3f, 1.0f}}),
    /** Der Taucher: bleibt lange unten, klickt in der Tiefe, bläst schräg nach vorn links. */
    SPERM("sperm_whale", "pottwal", 12.5f, 2.3f, 2.2f, 240.0, 0.10, 0.32, 0.9f, 84, 16, 4, 2600, 4800, 1, 3,
            new Spout(6.0, 0.9, 3.8, 0.55, 0.45), new float[][] {{5.3f, 1.9f}, {3.0f, 2.2f}, {-2.5f, 1.6f}, {-4.9f, 1.0f}}),
    /** Der Größte von allen: selten, zieht allein oder zu zweit, sein Blas steht hoch über dem Meer. */
    BLUE("blue_whale", "blauwal", 18.0f, 3.0f, 2.7f, 340.0, 0.12, 0.36, 0.6f, 104, 17, 4, 2000, 3800, 1, 2,
            new Spout(5.4, 1.0, 9.5, 0.0, 0.0), new float[][] {{7.6f, 1.9f}, {5.2f, 2.6f}, {2.7f, 2.9f}, {-2.7f, 2.2f}, {-5.2f, 1.5f}, {-7.6f, 1.0f}}),
    /** Der Jäger: zieht in Rudeln, jagt Fische, Kalmare und Haie; wer einen angreift, hat alle gegen sich. */
    ORCA("orca", "schwertwal", 7.0f, 1.6f, 1.5f, 90.0, 0.17, 0.46, 2.3f, 40, 8, 3, 900, 1900, 3, 5,
            new Spout(2.4, 0.55, 2.8, 0.0, 0.0), new float[][] {{2.6f, 1.1f}, {-1.7f, 1.1f}, {-2.9f, 0.7f}}),
    /** Der mit dem Stoßzahn: lebt im Eismeer, kreuzt den Zahn mit anderen und bricht sich Atemlöcher ins Eis. */
    NARWHAL("narwhal", "narwal", 5.25f, 1.3f, 1.2f, 60.0, 0.11, 0.34, 2.0f, 46, 7, 3, 1000, 2000, 2, 5,
            new Spout(1.8, 0.5, 1.9, 0.0, 0.0), new float[][] {{1.9f, 0.9f}, {-1.5f, 0.8f}});

    /** Wo das Blasloch sitzt (nach vorn und oben von der Mitte), wie hoch der Blas steht und wie weit er sich nach vorn und links neigt. */
    public record Spout(double ahead, double up, double height, double lean, double left) {}

    /** Name im Register. */
    public final String id;
    /** Name der Gestalt. */
    public final String shape;
    public final float length;
    public final float width;
    public final float height;
    public final double health;
    public final double cruise;
    public final double fast;
    /** So schnell dreht er sich (Grad je Tick). */
    public final float turn;
    /** So lange dauert ein Schlag der Fluke auf der Reise. */
    public final int beat;
    /** So tief muss das Meer sein. */
    public final int depth;
    /** So oft bläst er, bevor er wieder abtaucht. */
    public final int blows;
    public final int breathMin;
    public final int breathMax;
    public final int podMin;
    public final int podMax;
    public final Spout spout;
    /** Trefferzonen außer der Mitte: wie weit vorn (Blöcke von der Mitte), wie groß. */
    public final float[][] zones;

    WhaleKind(String id, String shape, float length, float width, float height, double health, double cruise, double fast, float turn, int beat, int depth, int blows,
            int breathMin, int breathMax, int podMin, int podMax, Spout spout, float[][] zones) {
        this.id = id;
        this.shape = shape;
        this.length = length;
        this.width = width;
        this.height = height;
        this.health = health;
        this.cruise = cruise;
        this.fast = fast;
        this.turn = turn;
        this.beat = beat;
        this.depth = depth;
        this.blows = blows;
        this.breathMin = breathMin;
        this.breathMax = breathMax;
        this.podMin = podMin;
        this.podMax = podMax;
        this.spout = spout;
        this.zones = zones;
    }

    /** Singt er (lange Lieder in der Tiefe)? */
    public boolean sings() {
        return this == HUMPBACK || this == BLUE;
    }

    /** Springt er aus dem Wasser? Der Blauwal ist zu schwer dafür. */
    public boolean leaps() {
        return this != BLUE;
    }

    /** Reckt er den Kopf aus dem Wasser, um sich umzusehen? */
    public boolean spies() {
        return this == ORCA || this == NARWHAL;
    }

    /** Hebt er beim Abtauchen die Fluke aus dem Wasser? */
    public boolean flukes() {
        return this == HUMPBACK || this == SPERM || this == NARWHAL;
    }

    /** Wie gern er in einem solchen Meer lebt (0: gar nicht). */
    private int fits(Holder<Biome> biome, int water) {
        if (water < this.depth) {
            return 0;
        }
        if (biome.is(UrmeerBiomes.HIGH_SEA)) {
            // in der Hochsee des Urmeers ziehen vor allem die Riesen
            return switch (this) {
                case BLUE -> 40;
                case SPERM -> 40;
                case HUMPBACK -> 15;
                case ORCA, NARWHAL -> 0;
            };
        }
        boolean frozen = biome.is(Biomes.FROZEN_OCEAN) || biome.is(Biomes.DEEP_FROZEN_OCEAN);
        boolean cold = SeaCreatures.cold(biome);
        boolean warm = SeaCreatures.warm(biome);
        return switch (this) {
            case HUMPBACK -> frozen ? 0 : warm ? 60 : cold ? 25 : 45;
            case SPERM -> frozen || biome.is(Biomes.WARM_OCEAN) ? 0 : 25;
            case BLUE -> warm ? 8 : 14;
            case ORCA -> frozen ? 30 : cold ? 45 : warm ? 5 : 18;
            case NARWHAL -> frozen ? 70 : biome.is(Biomes.DEEP_COLD_OCEAN) ? 10 : 0;
        };
    }

    /** Wer hier auftauchen könnte; {@code water}: wie tief das Meer hier ist ({@code null}: niemand). */
    public static @Nullable WhaleKind pick(Holder<Biome> biome, int water, RandomSource random) {
        if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(UrmeerBiomes.HIGH_SEA)) {
            return null;
        }
        int all = 0;
        for (WhaleKind kind : values()) {
            all += kind.fits(biome, water);
        }
        if (all <= 0) {
            return null;
        }
        int at = random.nextInt(all);
        for (WhaleKind kind : values()) {
            at -= kind.fits(biome, water);
            if (at < 0) {
                return kind;
            }
        }
        return null;
    }
}
