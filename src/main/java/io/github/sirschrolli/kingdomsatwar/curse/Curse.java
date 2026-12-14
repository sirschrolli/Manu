package io.github.sirschrolli.kingdomsatwar.curse;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Die Flüche der verfluchten Gegenstände (seit 3.6.3). Ein verfluchtes Stück ist stärker als ein gewöhnliches (siehe {@link Curses}),
 * trägt aber einen dieser Flüche – bis ein Priester ihn löst. Zwei gehören nur zu einer Art Stück: der Blutzoll zu Waffen, die Bindung zu
 * Rüstungsteilen.
 */
public enum Curse implements StringRepresentable {
    /** Blutzoll: jeder Treffer kostet den Träger einen halben Herzpunkt (nie unter einen Lebenspunkt). Nur Waffen. */
    BLOOD(Kind.WEAPON),
    /** Bindung: einmal angelegt, lässt sich das Stück nicht mehr ablegen (der Fluch der Bindung von Minecraft). Nur Rüstungsteile. */
    BINDING(Kind.ARMOR),
    /** Nimmersatt: in der Hand bzw. am Leib hungert man wie mit dem Effekt Hunger. */
    HUNGER(Kind.ANY),
    /** Ruhelos: solange das Stück im Inventar ist, findet man in keinem Bett Schlaf. */
    RESTLESS(Kind.ANY),
    /** Finsternis: in der Hand bzw. am Leib legt sich ab und zu für ein paar Sekunden Dunkelheit über einen. */
    DARKNESS(Kind.ANY);

    /** Woran ein Fluch haften kann. */
    public enum Kind {
        WEAPON,
        ARMOR,
        ANY
    }

    public static final Codec<Curse> CODEC = StringRepresentable.fromEnum(Curse::values);
    public static final StreamCodec<ByteBuf, Curse> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);

    private final Kind kind;

    Curse(Kind kind) {
        this.kind = kind;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return this.id();
    }

    public Kind kind() {
        return this.kind;
    }

    /** Haftet dieser Fluch an Waffen bzw. an Rüstungsteilen? */
    public boolean fits(boolean weapon) {
        return this.kind == Kind.ANY || (this.kind == Kind.WEAPON) == weapon;
    }

    /** „Blutzoll“ */
    public MutableComponent displayName() {
        return Component.translatable("curse.kingdomsatwar." + this.id());
    }

    /** Was er bewirkt, in einem Satz. */
    public MutableComponent effect() {
        return Component.translatable("curse.kingdomsatwar." + this.id() + ".effect");
    }
}
