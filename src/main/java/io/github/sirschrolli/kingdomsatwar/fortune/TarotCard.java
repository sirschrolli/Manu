package io.github.sirschrolli.kingdomsatwar.fortune;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import org.jspecify.annotations.Nullable;

/**
 * Die zwölf Karten der Wahrsagerin (seit 3.6.1), aus den großen Arkana des Tarots: sieben Segen und fünf Flüche. Jede gilt für den
 * Tag – bis zum nächsten Morgen (siehe {@link Tarot#untilDawn}); nur der Magier schenkt gleich Erfahrung. Ein Eimer Milch nimmt
 * Segen wie Fluch.
 */
public enum TarotCard implements StringRepresentable {
    /** I – Der Magier: gleich etwas Erfahrung. */
    MAGICIAN(1, true, null, 0xC9A2FF),
    /** VI – Die Liebenden: zwei Herzen mehr. */
    LOVERS(6, true, () -> MobEffects.HEALTH_BOOST, 0xFF8FA8),
    /** VII – Der Wagen: schneller. */
    CHARIOT(7, true, () -> MobEffects.SPEED, 0x8FC8FF),
    /** VIII – Die Kraft: stärker. */
    STRENGTH(8, true, () -> MobEffects.STRENGTH, 0xFFB050),
    /** IX – Der Eremit: Nachtsicht. */
    HERMIT(9, true, () -> MobEffects.NIGHT_VISION, 0xFFE28A),
    /** XVII – Der Stern: Glück. */
    STAR(17, true, () -> MobEffects.LUCK, 0x9FE8FF),
    /** XIX – Die Sonne: Eile. */
    SUN(19, true, () -> MobEffects.HASTE, 0xFFD23C),
    /** XII – Der Gehängte: langsamer. */
    HANGED_MAN(12, false, () -> MobEffects.SLOWNESS, 0x86A8B8),
    /** XIII – Der Tod: schwächer. */
    DEATH(13, false, () -> MobEffects.WEAKNESS, 0xC0C0D0),
    /** XV – Der Teufel: Hunger. */
    DEVIL(15, false, () -> MobEffects.HUNGER, 0xE85040),
    /** XVI – Der Turm: Abbaulähmung. */
    TOWER(16, false, () -> MobEffects.MINING_FATIGUE, 0xFF8A3A),
    /** XVIII – Der Mond: Pech. */
    MOON(18, false, () -> MobEffects.UNLUCK, 0xB4A8FF);

    private static final String[] ROMAN = {"0", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII", "XIV", "XV",
        "XVI", "XVII", "XVIII", "XIX", "XX", "XXI"};

    private final int number;
    private final boolean blessing;
    private final @Nullable Supplier<Holder<MobEffect>> effect;
    private final int color;

    TarotCard(int number, boolean blessing, @Nullable Supplier<Holder<MobEffect>> effect, int color) {
        this.number = number;
        this.blessing = blessing;
        this.effect = effect;
        this.color = color;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return this.id();
    }

    /** Die Nummer der Karte als römische Zahl („XVII“). */
    public String numeral() {
        return ROMAN[this.number];
    }

    public boolean blessing() {
        return this.blessing;
    }

    /** Die Wirkung für den Tag (null: der Magier schenkt Erfahrung). */
    public @Nullable Holder<MobEffect> effect() {
        return this.effect == null ? null : this.effect.get();
    }

    /** Die Farbe der Karte (RGB) – für den Schein, wenn sie sich aufdeckt. */
    public int color() {
        return this.color;
    }

    /** „Der Stern“ */
    public MutableComponent displayName() {
        return Component.translatable("tarot.kingdomsatwar." + this.id());
    }

    /** Die Prophezeiung („Ein guter Stern wacht über dir.“). */
    public MutableComponent prophecy() {
        return Component.translatable("tarot.kingdomsatwar." + this.id() + ".prophecy");
    }

    /** Was sie bewirkt („Segen: Glück bis zum Morgen“). */
    public MutableComponent effectText() {
        return Component.translatable("tarot.kingdomsatwar." + this.id() + ".effect");
    }
}
