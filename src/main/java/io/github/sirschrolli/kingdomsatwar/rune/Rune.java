package io.github.sirschrolli.kingdomsatwar.rune;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * Die acht Runen der Runenschmiede (seit 3.6.0), aus dem alten Futhark. Vier gehören in Nahkampfwaffen, vier in Rüstungsteile; je
 * Stück eine Rune. Was sie bewirken, steht in {@link RuneEffects}; ein Runenstein entsteht aus einem Runenrohling und einer Zutat.
 */
public enum Rune implements StringRepresentable {
    /** ᚦ Thurisaz, die Rune des Dorns: mehr Schaden. */
    THURISAZ("ᚦ", 0xDCE4F0, Kind.WEAPON, () -> Items.DIAMOND),
    /** ᚲ Kenaz, die Rune der Fackel: Getroffene brennen, Untote nehmen mehr Schaden. */
    KENAZ("ᚲ", 0xFFA23C, Kind.WEAPON, () -> Items.BLAZE_POWDER),
    /** ᛁ Isa, die Rune des Eises: Getroffene werden langsam. */
    ISA("ᛁ", 0x93E4FF, Kind.WEAPON, () -> Items.BLUE_ICE),
    /** ᚨ Ansuz, die Rune der Weisheit: mehr Erfahrung von erschlagenen Gegnern. */
    ANSUZ("ᚨ", 0xBE96FF, Kind.WEAPON, () -> Items.LAPIS_BLOCK),
    /** ᛒ Berkano, die Rune der Birke (des Schutzes): mehr Rüstung. */
    BERKANO("ᛒ", 0x86E07A, Kind.ARMOR, () -> Items.IRON_BLOCK),
    /** ᚢ Uruz, die Rune des Auerochsen (der Kraft): mehr Leben, fester Stand. */
    URUZ("ᚢ", 0xFF6A6A, Kind.ARMOR, () -> Items.GOLDEN_APPLE),
    /** ᛖ Ehwaz, die Rune des Pferdes: schneller zu Fuß. */
    EHWAZ("ᛖ", 0xF2D25A, Kind.ARMOR, () -> Items.SADDLE),
    /** ᛚ Laguz, die Rune des Wassers: längerer Atem, schneller im Wasser. */
    LAGUZ("ᛚ", 0x5C9BFF, Kind.ARMOR, () -> Items.NAUTILUS_SHELL);

    /** Wohin eine Rune gehört. */
    public enum Kind {
        WEAPON,
        ARMOR
    }

    public static final Codec<Rune> CODEC = StringRepresentable.fromEnum(Rune::values);
    public static final StreamCodec<ByteBuf, Rune> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);

    private final String glyph;
    private final int color;
    private final Kind kind;
    private final Supplier<? extends ItemLike> catalyst;

    Rune(String glyph, int color, Kind kind, Supplier<? extends ItemLike> catalyst) {
        this.glyph = glyph;
        this.color = color;
        this.kind = kind;
        this.catalyst = catalyst;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return this.id();
    }

    /** Das Zeichen im Runenalphabet (Unicode). */
    public String glyph() {
        return this.glyph;
    }

    /** Die Farbe, in der die Rune glimmt (RGB). */
    public int color() {
        return this.color;
    }

    public Kind kind() {
        return this.kind;
    }

    public boolean forWeapons() {
        return this.kind == Kind.WEAPON;
    }

    /** Die Zutat, die aus einem Rohling diesen Runenstein macht. */
    public ItemLike catalyst() {
        return this.catalyst.get();
    }

    /** „Thurisaz“ */
    public MutableComponent displayName() {
        return Component.translatable("rune.kingdomsatwar." + this.id());
    }

    /** „Rune des Dorns“ */
    public MutableComponent meaning() {
        return Component.translatable("rune.kingdomsatwar." + this.id() + ".meaning");
    }

    /** Was sie bewirkt, in einem Satz. */
    public MutableComponent effect() {
        return Component.translatable("rune.kingdomsatwar." + this.id() + ".effect");
    }

    /** „ᚦ Thurisaz – Rune des Dorns“ in der Farbe der Rune. */
    public MutableComponent title() {
        return Component.literal(this.glyph + " ").append(this.displayName()).append(" – ").append(this.meaning()).withColor(this.color);
    }
}
