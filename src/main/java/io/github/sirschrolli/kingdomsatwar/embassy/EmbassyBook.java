package io.github.sirschrolli.kingdomsatwar.embassy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.Embassy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;

/** Was sich die Welt über Geschenke, Gesandtschaften, Mündel und Handelssperren merkt (an der Oberwelt; Tage zählt {@link io.github.sirschrolli.kingdomsatwar.war.PlayerRealms#day}). */
public final class EmbassyBook {
    private static final Codec<Map<String, Long>> DAYS = Codec.unboundedMap(Codec.STRING, Codec.LONG);
    public static final Codec<EmbassyBook> CODEC = RecordCodecBuilder.create(i -> i.group(
            DAYS.optionalFieldOf("gifts", Map.of()).forGetter(b -> Map.copyOf(b.gifts)),
            DAYS.optionalFieldOf("visits", Map.of()).forGetter(b -> Map.copyOf(b.visits)),
            Ward.CODEC.listOf().optionalFieldOf("wards", List.of()).forGetter(b -> List.copyOf(b.wards)),
            Pledge.CODEC.listOf().optionalFieldOf("pledges", List.of()).forGetter(b -> List.copyOf(b.pledges)),
            Embargo.CODEC.listOf().optionalFieldOf("embargoes", List.of()).forGetter(b -> List.copyOf(b.embargoes)),
            GlobalPos.CODEC.listOf().optionalFieldOf("lights", List.of()).forGetter(b -> List.copyOf(b.lights))
    ).apply(i, EmbassyBook::new));

    /** An welchem Tag ein Spieler einem Reich zuletzt etwas geschenkt hat ({@link #key}). */
    final Map<String, Long> gifts = new HashMap<>();
    /** Ab welchem Tag wieder eine Gesandtschaft dieses Reichs zu ihm kommt. */
    final Map<String, Long> visits = new HashMap<>();
    final List<Ward> wards = new ArrayList<>();
    final List<Pledge> pledges = new ArrayList<>();
    final List<Embargo> embargoes = new ArrayList<>();
    /** Wo gerade der Schein einer getragenen Laterne steht ({@link WanderLight}). */
    final List<GlobalPos> lights = new ArrayList<>();

    public EmbassyBook() {}

    private EmbassyBook(Map<String, Long> gifts, Map<String, Long> visits, List<Ward> wards, List<Pledge> pledges, List<Embargo> embargoes, List<GlobalPos> lights) {
        this.gifts.putAll(gifts);
        this.visits.putAll(visits);
        this.wards.addAll(wards);
        this.pledges.addAll(pledges);
        this.embargoes.addAll(embargoes);
        this.lights.addAll(lights);
    }

    static EmbassyBook of(MinecraftServer server) {
        return server.overworld().getData(Embassy.BOOK);
    }

    static void save(MinecraftServer server) {
        server.overworld().setData(Embassy.BOOK, of(server));
    }

    static String key(UUID player, Realm realm) {
        return player + "/" + realm.id();
    }
}
