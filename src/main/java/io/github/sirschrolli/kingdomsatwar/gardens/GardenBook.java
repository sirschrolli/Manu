package io.github.sirschrolli.kingdomsatwar.gardens;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

/** Was in den Hängenden Gärten wächst und wer es gebracht hat (seit 2.0): das Herbarium der Gärtnerin. Es bleibt, auch wenn jemand ein Beet zertrampelt – sie pflanzt nach. */
public final class GardenBook {
    /** Wer eine Blume gebracht hat. */
    public record Giver(UUID id, String name) {
        static final Codec<Giver> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Giver::id), Codec.STRING.fieldOf("name").forGetter(Giver::name)).apply(i, Giver::new));
    }

    /** Gärten, die zu keiner Siedlung gehören (mit dem Befehl hingestellt). */
    public record Stray(UUID id, ResourceKey<Level> dimension, BlockPos origin, Rotation rotation) {
        static final Codec<Stray> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Stray::id), Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Stray::dimension),
                BlockPos.CODEC.fieldOf("origin").forGetter(Stray::origin), Rotation.CODEC.fieldOf("rotation").forGetter(Stray::rotation)).apply(i, Stray::new));

        Town.Building building() {
            return new Town.Building(BuildingType.HANGING_GARDENS, this.origin, this.rotation, 0, Optional.of(WonderPlans.GARDENS), 0);
        }
    }

    public static final Codec<GardenBook> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Bloom.CODEC, Giver.CODEC)).optionalFieldOf("gardens", Map.of()).forGetter(b -> b.gardens),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("bouquets", Map.of()).forGetter(b -> b.bouquets),
            UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("crowned", List.of()).forGetter(b -> b.crowned),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("presents", Map.of()).forGetter(b -> b.presents),
            Stray.CODEC.listOf().optionalFieldOf("strays", List.of()).forGetter(b -> b.strays)).apply(i, GardenBook::new));

    private final Map<UUID, Map<Bloom, Giver>> gardens = new HashMap<>();
    /** An welchem Tag es für ihn zuletzt einen Strauß gab. */
    private final Map<UUID, Long> bouquets = new HashMap<>();
    /** Wer die Blütenkrone schon hat. */
    private final List<UUID> crowned = new ArrayList<>();
    /** Wem er an welchem Tag zuletzt einen Strauß geschenkt hat (Spieler und Reich). */
    private final Map<String, Long> presents = new HashMap<>();
    final List<Stray> strays = new ArrayList<>();

    public GardenBook() {}

    private GardenBook(Map<UUID, Map<Bloom, Giver>> gardens, Map<UUID, Long> bouquets, List<UUID> crowned, Map<String, Long> presents, List<Stray> strays) {
        gardens.forEach((id, blooms) -> {
            Map<Bloom, Giver> own = new EnumMap<>(Bloom.class);
            own.putAll(blooms);
            this.gardens.put(id, own);
        });
        this.bouquets.putAll(bouquets);
        this.crowned.addAll(crowned);
        this.presents.putAll(presents);
        this.strays.addAll(strays);
    }

    public static GardenBook of(MinecraftServer server) {
        return server.overworld().getData(HangingGardens.BOOK);
    }

    void save(MinecraftServer server) {
        server.overworld().setData(HangingGardens.BOOK, this);
    }

    /** Was in diesem Garten wächst, und von wem es ist. */
    public Map<Bloom, Giver> grown(UUID garden) {
        return this.gardens.getOrDefault(garden, Map.of());
    }

    public int count(UUID garden) {
        return this.grown(garden).size();
    }

    /** Die Blumen als Bits (für den Bildschirm). */
    public int mask(UUID garden) {
        int mask = 0;
        for (Bloom bloom : this.grown(garden).keySet()) {
            mask |= 1 << bloom.ordinal();
        }
        return mask;
    }

    void grow(MinecraftServer server, UUID garden, Bloom bloom, Giver giver) {
        this.gardens.computeIfAbsent(garden, id -> new EnumMap<>(Bloom.class)).put(bloom, giver);
        this.save(server);
    }

    void clear(MinecraftServer server, UUID garden) {
        this.gardens.remove(garden);
        this.save(server);
    }

    boolean bouquetToday(UUID player, long day) {
        return this.bouquets.getOrDefault(player, Long.MIN_VALUE) == day;
    }

    void bouquet(MinecraftServer server, UUID player, long day) {
        this.bouquets.put(player, day);
        this.save(server);
    }

    boolean presentedToday(UUID player, String whom, long day) {
        return this.presents.getOrDefault(player + "/" + whom, Long.MIN_VALUE) == day;
    }

    void presented(MinecraftServer server, UUID player, String whom, long day) {
        this.presents.values().removeIf(d -> d < day - 1);                                     // (was länger her ist, zählt nicht mehr)
        this.presents.put(player + "/" + whom, day);
        this.save(server);
    }

    boolean crowned(UUID player) {
        return this.crowned.contains(player);
    }

    void crown(MinecraftServer server, UUID player) {
        this.crowned.add(player);
        this.save(server);
    }
}
