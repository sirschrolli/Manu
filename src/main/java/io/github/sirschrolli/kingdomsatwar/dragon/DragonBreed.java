package io.github.sirschrolli.kingdomsatwar.dragon;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import net.minecraft.util.StringRepresentable;

/**
 * Alle Drachen, die man sein Eigen nennen kann (seit 2.0): die sechs Elementdrachen der Geschichte ({@link DragonType}) und vier seltene. Die Art bestimmt Aussehen, Größe,
 * Kraft und Odem; Stimme und Schuppen kommen von ihrem Element.
 */
public enum DragonBreed implements StringRepresentable {
    FIRE(DragonType.FIRE, "feuer"),
    ICE(DragonType.ICE, "eis"),
    LIGHTNING(DragonType.LIGHTNING, "blitz"),
    NATURE(DragonType.NATURE, "natur"),
    EARTH(DragonType.EARTH, "erde"),
    WATER(DragonType.WATER, "wasser"),
    /** Kristalldrache: dicke Schuppen, sein Splitterodem geht durch jede Rüstung. */
    CRYSTAL("crystal", DragonType.ICE, "kristall", 0xC77DFF, 0.88f),
    /** Knochendrache: ein Gerippe, das ein Seelenfeuer zusammenhält; sein Odem zehrt an Lebenden. */
    BONE("bone", DragonType.EARTH, "knochen", 0x5CFFD2, 0.70f),
    /** Zwergdrache: wird nie größer als eine Katze, sitzt auf der Schulter und passt auf. */
    PYGMY("pygmy", DragonType.NATURE, "zwerg", 0x4FD0A6, 1.80f),
    /** Zweiköpfiger Drache: halb Feuer, halb Eis, jeder Kopf mit eigenem Odem. */
    TWIN("twin", DragonType.FIRE, "zwilling", 0xFF9A5A, 0.90f);

    public static final Codec<DragonBreed> CODEC = StringRepresentable.fromEnum(DragonBreed::values);
    private static final float[] PYGMY_SIZE = {0.065f, 0.078f, 0.09f, 0.10f, 0.115f};
    private static final double[] PYGMY_HEALTH = {8, 12, 16, 22, 30};

    private final String id;
    private final DragonType element;
    private final String shape;
    private final int color;
    private final float pitch;

    DragonBreed(DragonType element, String shape) {
        this(element.id(), element, shape, element.color(), 1.0f);
    }

    DragonBreed(String id, DragonType element, String shape, int color, float pitch) {
        this.id = id;
        this.element = element;
        this.shape = shape;
        this.color = color;
        this.pitch = pitch;
    }

    public static DragonBreed of(DragonType type) {
        return switch (type) {
            case FIRE -> FIRE;
            case ICE -> ICE;
            case LIGHTNING -> LIGHTNING;
            case NATURE -> NATURE;
            case EARTH -> EARTH;
            case WATER -> WATER;
        };
    }

    /** Keiner der sechs aus der Geschichte. */
    public boolean rare() {
        return this.ordinal() >= CRYSTAL.ordinal();
    }

    public String id() {
        return this.id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    /** Von diesem Element kommen Stimme, Schuppen und kleine Funken. */
    public DragonType element() {
        return this.element;
    }

    /** Name seiner Gestalt (tools/wesen/drache.py, drachen_selten.py). */
    public String shape() {
        return this.shape;
    }

    public int color() {
        return this.color;
    }

    /** Wie hoch seine Stimme ist (1: wie bei den Elementdrachen). */
    public float pitch() {
        return this.pitch;
    }

    /** Größe in diesem Alter (1: ein ausgewachsener Elementdrache). */
    public float size(DragonStage stage) {
        return this == PYGMY ? PYGMY_SIZE[stage.ordinal()] : stage.scale();
    }

    public double health(DragonStage stage) {
        return switch (this) {
            case PYGMY -> PYGMY_HEALTH[stage.ordinal()];
            case TWIN -> stage.maxHealth() * 1.25;
            case BONE -> stage.maxHealth() * 0.9;
            default -> stage.maxHealth();
        };
    }

    public double attack(DragonStage stage) {
        return this == PYGMY ? 1.0 + stage.ordinal() * 0.5 : this == TWIN ? stage.attack() * 1.15 : stage.attack();
    }

    public double armor(DragonStage stage) {
        return switch (this) {
            case PYGMY -> stage.ordinal();
            case CRYSTAL -> stage.armor() + 1.0 + stage.ordinal();
            default -> stage.armor();
        };
    }

    /** Zwergdrachen fliegen schon als Jungtiere. */
    public boolean canFly(DragonStage stage) {
        return this == PYGMY ? stage.number() >= 2 : stage.canFly();
    }

    public boolean rideable(DragonStage stage) {
        return this != PYGMY && stage.rideable();
    }

    public boolean canBreathe(DragonStage stage) {
        return this != PYGMY && stage.canBreathe();
    }
}
