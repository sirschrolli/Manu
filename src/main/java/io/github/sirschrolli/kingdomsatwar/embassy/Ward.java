package io.github.sirschrolli.kingdomsatwar.embassy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.Mth;

/** Ein Mündel (seit 2.0): ein junger Verwandter eines Herrschers, der als Pfand für den Frieden ein paar Tage am Hof eines Spielers lebt ({@link Wards}). Tage zählt {@code PlayerRealms.day}. */
final class Ward {
    static final Codec<Ward> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(w -> w.id),
            UUIDUtil.STRING_CODEC.fieldOf("host").forGetter(w -> w.host),
            Codec.STRING.fieldOf("realm").forGetter(w -> w.realm),
            Codec.STRING.fieldOf("name").forGetter(w -> w.name),
            Codec.BOOL.optionalFieldOf("female", false).forGetter(w -> w.female),
            Codec.INT.optionalFieldOf("heart", 0).forGetter(w -> w.heart),
            Codec.LONG.fieldOf("from").forGetter(w -> w.from),
            Codec.BOOL.optionalFieldOf("arrived", false).forGetter(w -> w.arrived),
            Codec.INT.optionalFieldOf("mood", 50).forGetter(w -> w.mood),
            Codec.STRING.optionalFieldOf("wish", "").forGetter(w -> w.wish),
            Codec.LONG.optionalFieldOf("wished", -1L).forGetter(w -> w.wished),
            Codec.LONG.optionalFieldOf("counted", -1L).forGetter(w -> w.counted)
    ).apply(i, Ward::new));

    final UUID id;
    final UUID host;
    final String realm;
    final String name;
    final boolean female;
    /** Was für ein Mensch er ist ({@link Wards.Heart}). */
    final int heart;
    /** Der Tag, an dem er kam. */
    final long from;
    /** Ist er schon im Dorf gewesen? (Das erste Mal kommt er zu Fuß.) */
    boolean arrived;
    /** Wie wohl er sich fühlt (0 bis 100). */
    int mood;
    /** Was er sich gerade wünscht (Art, Doppelpunkt, wovon; leer: nichts), und seit welchem Tag (oder wann er sich zuletzt etwas gewünscht hat). */
    String wish;
    long wished;
    /** Der letzte Tag, an dem nachgezählt wurde. */
    long counted;

    Ward(UUID id, UUID host, String realm, String name, boolean female, int heart, long from, boolean arrived, int mood, String wish, long wished, long counted) {
        this.id = id;
        this.host = host;
        this.realm = realm;
        this.name = name;
        this.female = female;
        this.heart = heart;
        this.from = from;
        this.arrived = arrived;
        this.mood = mood;
        this.wish = wish;
        this.wished = wished;
        this.counted = counted;
    }

    void cheer(int by) {
        this.mood = Mth.clamp(this.mood + by, 0, 100);
    }

    /** Die Art des Wunschs und wovon ({@code "item:minecraft:book"}, {@code "sight:smithy"}, {@code "story:"}). */
    String kind() {
        int at = this.wish.indexOf(':');
        return at < 0 ? "" : this.wish.substring(0, at);
    }

    String object() {
        return this.wish.substring(this.wish.indexOf(':') + 1);
    }
}
