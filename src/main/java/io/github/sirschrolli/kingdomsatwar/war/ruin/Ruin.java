package io.github.sirschrolli.kingdomsatwar.war.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Ein geplündertes Dorf (seit 2.0, Teil 10, {@link Ruins}): wem es gehörte, wer es anzündete, welche Häuser brannten und was dort einmal stand. Jeder Block ist gemerkt – beim Wiederaufbau
 * steht am Ende wieder genau dasselbe Haus da.
 */
public final class Ruin {
    /** Geplündert, aber noch hat es niemand gesehen · es liegt in Schutt und Asche · alles steht wieder. */
    public enum Stage { MARKED, BURNT, REBUILT }

    /** Was ein Haus noch braucht. */
    public static final int GOODS = 3;
    public static final int WOOD = 0;
    public static final int STONE = 1;
    public static final int BREAD = 2;

    // (Ströme lassen sich nur einmal lesen und taugen deshalb nicht als Vorgabe)
    private static final Codec<long[]> LONGS = Codec.LONG_STREAM.xmap(LongStream::toArray, LongStream::of);
    private static final Codec<int[]> INTS = Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of);

    /** Ein Haus, das brannte. */
    public static final class House {
        private static final Codec<House> CODEC = RecordCodecBuilder.create(i -> i.group(
                BoundingBox.CODEC.fieldOf("box").forGetter(h -> h.box),
                Codec.STRING.fieldOf("kind").forGetter(h -> h.kind),
                Codec.BOOL.optionalFieldOf("burnt", false).forGetter(h -> h.burnt),
                BlockState.CODEC.listOf().optionalFieldOf("states", List.of()).forGetter(h -> List.copyOf(new java.util.LinkedHashSet<>(h.was.values()))),
                LONGS.optionalFieldOf("at", new long[0]).forGetter(h -> h.was.keySet().stream().mapToLong(Long::longValue).toArray()),
                INTS.optionalFieldOf("what", new int[0]).forGetter(House::numbers),
                INTS.optionalFieldOf("need", new int[0]).forGetter(h -> h.need.clone()),
                INTS.optionalFieldOf("have", new int[0]).forGetter(h -> h.have.clone()),
                Codec.INT.optionalFieldOf("back", 0).forGetter(h -> h.back),
                CompoundTag.CODEC.listOf().optionalFieldOf("family", List.of()).forGetter(h -> List.copyOf(h.family)),
                BlockPos.CODEC.optionalFieldOf("door").forGetter(h -> java.util.Optional.ofNullable(h.door))
        ).apply(i, House::new));

        public final BoundingBox box;
        /** Was für ein Haus es war ({@code VillageBuilding#id}). */
        public final String kind;
        boolean burnt;
        /** Was an jeder veränderten Stelle stand, von unten nach oben. */
        final Map<Long, BlockState> was = new LinkedHashMap<>();
        final int[] need = new int[GOODS];
        final int[] have = new int[GOODS];
        /** So viele dieser Blöcke stehen wieder. */
        int back;
        /** Wer hier wohnte: Sie kehren heim, wenn das Haus fertig ist. */
        final List<CompoundTag> family = new ArrayList<>();
        @Nullable BlockPos door;

        House(BoundingBox box, String kind) {
            this.box = box;
            this.kind = kind;
        }

        private House(BoundingBox box, String kind, boolean burnt, List<BlockState> states, long[] places, int[] numbers, int[] need, int[] have, int back, List<CompoundTag> family,
                java.util.Optional<BlockPos> door) {
            this(box, kind);
            this.burnt = burnt;
            for (int i = 0; i < Math.min(places.length, numbers.length); i++) {
                if (numbers[i] >= 0 && numbers[i] < states.size()) {
                    this.was.put(places[i], states.get(numbers[i]));
                }
            }
            copy(need, this.need);
            copy(have, this.have);
            this.back = back;
            this.family.addAll(family);
            this.door = door.orElse(null);
        }

        private static void copy(int[] from, int[] to) {
            System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length));
        }

        private int[] numbers() {
            Map<BlockState, Integer> number = new HashMap<>();
            for (BlockState state : new java.util.LinkedHashSet<>(this.was.values())) {
                number.put(state, number.size());
            }
            return this.was.values().stream().mapToInt(number::get).toArray();
        }

        public boolean burnt() {
            return this.burnt;
        }

        public int need(int good) {
            return this.need[good];
        }

        public int have(int good) {
            return this.have[good];
        }

        /** Alles da, was es braucht? */
        public boolean supplied() {
            for (int i = 0; i < GOODS; i++) {
                if (this.have[i] < this.need[i]) {
                    return false;
                }
            }
            return true;
        }

        public boolean stands() {
            return this.burnt && this.back >= this.was.size();
        }

        /** Wie weit der Bau ist (0 bis 1). */
        public float built() {
            return this.was.isEmpty() ? 1.0f : this.back / (float) this.was.size();
        }

        public int size() {
            return this.was.size();
        }

        public BlockPos middle() {
            return new BlockPos((this.box.minX() + this.box.maxX()) / 2, this.box.minY() + 2, (this.box.minZ() + this.box.maxZ()) / 2);
        }
    }

    static final Codec<Ruin> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("center").forGetter(r -> r.center),
            Codec.STRING.fieldOf("name").forGetter(r -> r.name),
            Codec.STRING.fieldOf("realm").forGetter(r -> r.realm),
            Codec.STRING.fieldOf("foe").forGetter(r -> r.foe),
            Codec.LONG.fieldOf("since").forGetter(r -> r.since),
            Codec.STRING.xmap(Stage::valueOf, Stage::name).fieldOf("stage").forGetter(r -> r.stage),
            House.CODEC.listOf().optionalFieldOf("houses", List.of()).forGetter(r -> List.copyOf(r.houses)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("helpers", Map.of()).forGetter(r -> Map.copyOf(r.helpers)),
            Codec.BOOL.optionalFieldOf("laid", false).forGetter(r -> r.laid),
            UUIDUtil.CODEC.optionalFieldOf("elder").forGetter(r -> java.util.Optional.ofNullable(r.elder)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("gifts", Map.of()).forGetter(r -> Map.copyOf(r.gifts)),
            Codec.INT.optionalFieldOf("hands", 0).forGetter(r -> r.hands),
            Codec.BOOL.optionalFieldOf("any", false).forGetter(r -> r.any)
    ).apply(i, Ruin::new));

    public final BlockPos center;
    public final String name;
    /** Das Reich, dem das Dorf gehört, und wer es geplündert hat. */
    public final String realm;
    public final String foe;
    long since;
    Stage stage = Stage.MARKED;
    /** Die Häuser sind ausgesucht (das geht erst, wenn das Dorf geladen ist). */
    boolean laid;
    final List<House> houses = new ArrayList<>();
    /** Wer wie viel gespendet hat. */
    final Map<UUID, Integer> helpers = new HashMap<>();
    @Nullable UUID elder;
    /** An welchem Tag wer zuletzt ein Geschenk vom Dorfältesten bekam. */
    final Map<UUID, Long> gifts = new HashMap<>();
    /** So viele Heimkehrer packen mit an (Flüchtlinge, die du versorgt hast). */
    int hands;
    /** Auf Befehl geplündert: Dann zählt nicht, ob schon einmal jemand hier war. */
    boolean any;

    Ruin(BlockPos center, String name, String realm, String foe, long since) {
        this.center = center;
        this.name = name;
        this.realm = realm;
        this.foe = foe;
        this.since = since;
    }

    private Ruin(BlockPos center, String name, String realm, String foe, long since, Stage stage, List<House> houses, Map<UUID, Integer> helpers, boolean laid, java.util.Optional<UUID> elder,
            Map<UUID, Long> gifts, int hands, boolean any) {
        this(center, name, realm, foe, since);
        this.stage = stage;
        this.houses.addAll(houses);
        this.helpers.putAll(helpers);
        this.laid = laid;
        this.elder = elder.orElse(null);
        this.gifts.putAll(gifts);
        this.hands = hands;
        this.any = any;
    }

    public Stage stage() {
        return this.stage;
    }

    public List<House> houses() {
        return this.houses;
    }

    public boolean helped(UUID player) {
        return this.helpers.getOrDefault(player, 0) > 0;
    }

    /** Das Haus, an dem gerade gebaut wird ({@code null}: keines hat alles, was es braucht). */
    @Nullable House site() {
        for (House house : this.houses) {
            if (house.burnt && !house.stands() && house.supplied()) {
                return house;
            }
        }
        return null;
    }

    /** Das nächste Haus, dem noch etwas fehlt. */
    public @Nullable House wanting() {
        for (House house : this.houses) {
            if (house.burnt && !house.supplied()) {
                return house;
            }
        }
        return null;
    }
}
