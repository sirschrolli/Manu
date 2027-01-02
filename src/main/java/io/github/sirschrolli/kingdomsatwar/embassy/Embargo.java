package io.github.sirschrolli.kingdomsatwar.embassy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.Mth;

/** Eine Handelssperre, die ein Spieler gegen ein Reich verhängt hat (seit 2.0, {@link Embargoes}). Tage zählt {@code PlayerRealms.day}. */
final class Embargo {
    static final Codec<Embargo> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("host").forGetter(e -> e.host),
            Codec.STRING.fieldOf("realm").forGetter(e -> e.realm),
            Codec.INT.optionalFieldOf("pressure", 0).forGetter(e -> e.pressure),
            Codec.STRING.listOf().optionalFieldOf("friends", List.of()).forGetter(e -> List.copyOf(e.friends)),
            Codec.LONG.optionalFieldOf("counted", 0L).forGetter(e -> e.counted),
            Codec.LONG.optionalFieldOf("night", -1L).forGetter(e -> e.night)
    ).apply(i, Embargo::new));
    static final int FULL = 100;

    final UUID host;
    final String realm;
    /** Wie sehr es drückt (0 bis {@link #FULL}: Dann gibt das Reich nach). */
    int pressure;
    /** Die Reiche, die mitmachen. */
    final List<String> friends;
    /** Der letzte Tag, der schon gezählt ist, und die letzte Nacht, in der es Schmuggler versucht haben (oder nicht). */
    long counted;
    long night;

    Embargo(UUID host, String realm, int pressure, List<String> friends, long counted, long night) {
        this.host = host;
        this.realm = realm;
        this.pressure = pressure;
        this.friends = new ArrayList<>(friends);
        this.counted = counted;
        this.night = night;
    }

    Realm target() {
        return Realm.byId(this.realm);
    }

    void press(int by) {
        this.pressure = Mth.clamp(this.pressure + by, 0, FULL);
    }
}
