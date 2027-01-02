package io.github.sirschrolli.kingdomsatwar.games;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

/** Was sich die Arenen merken (seit 2.0): wie berühmt jede ist, und wie weit jeder Spieler auf der Leiter der Kämpfer gekommen ist. */
public final class ArenaBook {
    /** So berühmt kann eine Arena werden. */
    public static final int GREATEST = 100;

    /**
     * Ein Spieler in der Arena.
     *
     * @param rung so viele der neun hat er schon besiegt (der Reihe nach)
     * @param hunt die beste Runde der Bestienhatz (5: geschafft)
     * @param cups so viele Turniere hat er gewonnen
     * @param battles so viele Schlachten
     * @param day an diesem Tag gab es zuletzt Preisgeld, und {@code paid} so oft
     */
    public record Record(int rung, int hunt, int cups, int battles, long day, int paid) {
        public static final Record NEW = new Record(0, 0, 0, 0, -1L, 0);
        static final Codec<Record> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("rung", 0).forGetter(Record::rung), Codec.INT.optionalFieldOf("hunt", 0).forGetter(Record::hunt),
                Codec.INT.optionalFieldOf("cups", 0).forGetter(Record::cups), Codec.INT.optionalFieldOf("battles", 0).forGetter(Record::battles),
                Codec.LONG.optionalFieldOf("day", -1L).forGetter(Record::day), Codec.INT.optionalFieldOf("paid", 0).forGetter(Record::paid)).apply(i, Record::new));

        Record beat(Fighter who) {
            return new Record(Math.max(this.rung, who.rung() + 1), this.hunt, this.cups, this.battles, this.day, this.paid);
        }

        Record hunted(int round) {
            return new Record(this.rung, Math.max(this.hunt, round), this.cups, this.battles, this.day, this.paid);
        }

        Record cup() {
            return new Record(this.rung, this.hunt, this.cups + 1, this.battles, this.day, this.paid);
        }

        Record battle() {
            return new Record(this.rung, this.hunt, this.cups, this.battles + 1, this.day, this.paid);
        }

        /** So oft gab es heute schon Preisgeld. */
        int today(long now) {
            return this.day == now ? this.paid : 0;
        }

        Record paid(long now) {
            return new Record(this.rung, this.hunt, this.cups, this.battles, now, this.today(now) + 1);
        }
    }

    /** Eine Arena, die zu keiner Siedlung gehört (mit dem Befehl hingestellt). */
    public record Stray(UUID id, ResourceKey<Level> dimension, BlockPos origin, Rotation rotation) {
        static final Codec<Stray> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Stray::id), Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Stray::dimension),
                BlockPos.CODEC.fieldOf("origin").forGetter(Stray::origin), Rotation.CODEC.fieldOf("rotation").forGetter(Stray::rotation)).apply(i, Stray::new));

        Town.Building building() {
            return new Town.Building(BuildingType.GRAND_ARENA, this.origin, this.rotation, 0, Optional.of(WonderPlans.ARENA), 0);
        }
    }

    public static final Codec<ArenaBook> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Record.CODEC).optionalFieldOf("players", Map.of()).forGetter(b -> b.players),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("fame", Map.of()).forGetter(b -> b.fame),
            Stray.CODEC.listOf().optionalFieldOf("strays", List.of()).forGetter(b -> b.strays)).apply(i, ArenaBook::new));

    private final Map<UUID, Record> players = new HashMap<>();
    private final Map<UUID, Integer> fame = new HashMap<>();
    final List<Stray> strays = new ArrayList<>();

    public ArenaBook() {}

    private ArenaBook(Map<UUID, Record> players, Map<UUID, Integer> fame, List<Stray> strays) {
        this.players.putAll(players);
        this.fame.putAll(fame);
        this.strays.addAll(strays);
    }

    public static ArenaBook of(MinecraftServer server) {
        return server.overworld().getData(ArenaGames.BOOK);
    }

    void save(MinecraftServer server) {
        server.overworld().setData(ArenaGames.BOOK, this);
    }

    public Record player(UUID player) {
        return this.players.getOrDefault(player, Record.NEW);
    }

    public void player(MinecraftServer server, UUID player, Record record) {
        this.players.put(player, record);
        this.save(server);
    }

    public int fame(UUID arena) {
        return this.fame.getOrDefault(arena, 0);
    }

    public void famed(MinecraftServer server, UUID arena, int more) {
        this.fame.put(arena, Mth.clamp(this.fame(arena) + more, 0, GREATEST));
        this.save(server);
    }
}
