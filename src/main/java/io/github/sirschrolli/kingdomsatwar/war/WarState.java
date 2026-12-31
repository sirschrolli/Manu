package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Die geplanten Kriege der Reiche gegen die Siedlungen der Spieler (seit 2.0, gespeichert an der Oberwelt): siehe {@link WarPlans}. */
public final class WarState {
    /** Wie weit ein Krieg ist. */
    public enum Stage implements StringRepresentable {
        /** Die Herrscher haben sich verabredet und beraten. */
        COUNCIL,
        /** Späher kundschaften die Siedlung aus. */
        SCOUTS,
        /** Das Heer lagert vor der Siedlung. */
        CAMP,
        /** Der Angriff. */
        ASSAULT,
        /** Zurückgeschlagen: Das Heer sammelt sich und fasst einen neuen Plan. */
        REGROUP,
        /** Teil 10: Das Heer liegt vor der Siedlung und wartet, bis ihr das Essen ausgeht. */
        SIEGE;

        static final Codec<Stage> CODEC = StringRepresentable.fromEnum(Stage::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Ein Block des Lagers: wo er steht, was vorher da war und was das Lager hingesetzt hat. */
    record Placed(BlockPos pos, BlockState before, BlockState now) {
        static final Codec<Placed> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Placed::pos),
                BlockState.CODEC.fieldOf("before").forGetter(Placed::before),
                BlockState.CODEC.fieldOf("now").forGetter(Placed::now)).apply(i, Placed::new));
    }

    /** Ein geplanter Krieg. */
    public static final class War {
        static final Codec<War> CODEC = CompoundTag.CODEC.xmap(War::new, War::write);

        final UUID id;
        final UUID player;
        final UUID town;
        final BlockPos banner;
        /** Wer sich verbündet hat; das erste Reich führt. */
        final List<Realm> allies = new ArrayList<>();
        Stage stage = Stage.COUNCIL;
        /** Seit wann (Spielzeit) und wann es weitergeht. */
        long since;
        long due;
        /** So viele Krieger hat das Heer, so viele warten noch, so viele sind gefallen. */
        int total;
        int left;
        int fallen;
        /** So viele waren beim Beginn dieses Angriffs schon gefallen. */
        int fallenBefore;
        int attempt;
        int wave;
        long waveAt;
        /** Aus diesen Richtungen kommen sie (Grad, 0 = Osten, 90 = Süden). */
        final List<Integer> sides = new ArrayList<>();
        /** So gut haben sie die Siedlung ausgekundschaftet (0 bis 100). */
        int scouted;
        boolean scoutsOut;
        /** Was der Spieler weiß: {@link #HEARD}, {@link #LETTER}. */
        int known;
        /** Lange hat keiner das Banner verteidigt (Ticks). */
        int quiet;
        /** Der Herrscher des Anführers zieht mit der letzten Kolonne; {@code kingOut}: Er ist schon im Feld. */
        boolean king;
        boolean kingOut;
        /** Alle Krieger, die gerade im Feld stehen (oder das Lager bewachen). */
        final Set<UUID> men = new LinkedHashSet<>();
        // das Lager
        @Nullable BlockPos camp;
        final List<BlockPos> supplies = new ArrayList<>();
        final List<Placed> blocks = new ArrayList<>();
        /** Der Rat ist gestört worden: Ein Verbündeter ist abgesprungen. */
        boolean disturbed;
        int heard;
        // die Belagerung (Teil 10): seit wie vielen Tagen (−1: keine), an welchem Tag zuletzt gezählt, wie viele davon die Siedlung hungerte, wo die Posten stehen
        int siege = -1;
        long dawn;
        int hunger;
        final List<BlockPos> posts = new ArrayList<>();

        /** Er hat den Rat der Herrscher belauscht. */
        public static final int HEARD = 1;
        /** Er hat den Brief eines Spähers gelesen. */
        public static final int LETTER = 2;

        War(UUID id, UUID player, UUID town, BlockPos banner, List<Realm> allies) {
            this.id = id;
            this.player = player;
            this.town = town;
            this.banner = banner.immutable();
            this.allies.addAll(allies);
        }

        /** (für Tests) */
        public static War of(UUID id, UUID player, UUID town, BlockPos banner, List<Realm> allies) {
            return new War(id, player, town, banner, allies);
        }

        /** Die Blöcke des Lagers (für Tests: nur wie viele). */
        public List<BlockPos> blocks() {
            return this.blocks.stream().map(Placed::pos).toList();
        }

        private War(CompoundTag tag) {
            this.id = tag.read("Id", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
            this.player = tag.read("Player", UUIDUtil.CODEC).orElse(this.id);
            this.town = tag.read("Town", UUIDUtil.CODEC).orElse(this.id);
            this.banner = tag.read("Banner", BlockPos.CODEC).orElse(BlockPos.ZERO);
            this.allies.addAll(tag.read("Allies", Realm.CODEC.listOf()).orElse(List.of()));
            this.stage = tag.read("Stage", Stage.CODEC).orElse(Stage.COUNCIL);
            this.since = tag.getLongOr("Since", 0L);
            this.due = tag.getLongOr("Due", 0L);
            this.total = tag.getIntOr("Total", 0);
            this.left = tag.getIntOr("Left", 0);
            this.fallen = tag.getIntOr("Fallen", 0);
            this.fallenBefore = tag.getIntOr("FallenBefore", 0);
            this.attempt = tag.getIntOr("Attempt", 0);
            this.wave = tag.getIntOr("Wave", 0);
            this.waveAt = tag.getLongOr("WaveAt", 0L);
            this.sides.addAll(tag.read("Sides", Codec.INT.listOf()).orElse(List.of()));
            this.scouted = tag.getIntOr("Scouted", 0);
            this.scoutsOut = tag.getBooleanOr("ScoutsOut", false);
            this.known = tag.getIntOr("Known", 0);
            this.quiet = tag.getIntOr("Quiet", 0);
            this.king = tag.getBooleanOr("King", false);
            this.kingOut = tag.getBooleanOr("KingOut", false);
            this.men.addAll(tag.read("Men", UUIDUtil.CODEC.listOf()).orElse(List.of()));
            this.camp = tag.read("Camp", BlockPos.CODEC).orElse(null);
            this.supplies.addAll(tag.read("Supplies", BlockPos.CODEC.listOf()).orElse(List.of()));
            this.blocks.addAll(tag.read("Blocks", Placed.CODEC.listOf()).orElse(List.of()));
            this.disturbed = tag.getBooleanOr("Disturbed", false);
            this.heard = tag.getIntOr("Heard", 0);
            this.siege = tag.getIntOr("Siege", -1);
            this.dawn = tag.getLongOr("Dawn", 0L);
            this.hunger = tag.getIntOr("Hunger", 0);
            this.posts.addAll(tag.read("Posts", BlockPos.CODEC.listOf()).orElse(List.of()));
        }

        private CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.store("Id", UUIDUtil.CODEC, this.id);
            tag.store("Player", UUIDUtil.CODEC, this.player);
            tag.store("Town", UUIDUtil.CODEC, this.town);
            tag.store("Banner", BlockPos.CODEC, this.banner);
            tag.store("Allies", Realm.CODEC.listOf(), List.copyOf(this.allies));
            tag.store("Stage", Stage.CODEC, this.stage);
            tag.putLong("Since", this.since);
            tag.putLong("Due", this.due);
            tag.putInt("Total", this.total);
            tag.putInt("Left", this.left);
            tag.putInt("Fallen", this.fallen);
            tag.putInt("FallenBefore", this.fallenBefore);
            tag.putInt("Attempt", this.attempt);
            tag.putInt("Wave", this.wave);
            tag.putLong("WaveAt", this.waveAt);
            tag.store("Sides", Codec.INT.listOf(), List.copyOf(this.sides));
            tag.putInt("Scouted", this.scouted);
            tag.putBoolean("ScoutsOut", this.scoutsOut);
            tag.putInt("Known", this.known);
            tag.putInt("Quiet", this.quiet);
            tag.putBoolean("King", this.king);
            tag.putBoolean("KingOut", this.kingOut);
            tag.store("Men", UUIDUtil.CODEC.listOf(), List.copyOf(this.men));
            tag.storeNullable("Camp", BlockPos.CODEC, this.camp);
            tag.store("Supplies", BlockPos.CODEC.listOf(), List.copyOf(this.supplies));
            tag.store("Blocks", Placed.CODEC.listOf(), List.copyOf(this.blocks));
            tag.putBoolean("Disturbed", this.disturbed);
            tag.putInt("Heard", this.heard);
            tag.putInt("Siege", this.siege);
            tag.putLong("Dawn", this.dawn);
            tag.putInt("Hunger", this.hunger);
            tag.store("Posts", BlockPos.CODEC.listOf(), List.copyOf(this.posts));
            return tag;
        }

        public UUID id() {
            return this.id;
        }

        public UUID player() {
            return this.player;
        }

        public Stage stage() {
            return this.stage;
        }

        public List<Realm> allies() {
            return List.copyOf(this.allies);
        }

        /** Das Reich, das den Krieg führt. */
        public Realm leader() {
            return this.allies.isEmpty() ? Realm.EISENMARK : this.allies.getFirst();
        }

        public int total() {
            return this.total;
        }

        public int left() {
            return this.left;
        }

        public int fallen() {
            return this.fallen;
        }

        public int attempt() {
            return this.attempt;
        }

        public Set<UUID> men() {
            return Set.copyOf(this.men);
        }

        public @Nullable BlockPos camp() {
            return this.camp;
        }

        public List<BlockPos> supplies() {
            return List.copyOf(this.supplies);
        }

        public int known() {
            return this.known;
        }

        /** Seit wie vielen Tagen sie die Siedlung belagern (−1: gar nicht). */
        public int siege() {
            return this.siege;
        }

        public List<BlockPos> posts() {
            return List.copyOf(this.posts);
        }

        public int scouted() {
            return this.scouted;
        }

        public BlockPos banner() {
            return this.banner;
        }

        public List<Integer> sides() {
            return List.copyOf(this.sides);
        }
    }

    public static final Codec<WarState> CODEC = RecordCodecBuilder.create(i -> i.group(
            War.CODEC.listOf().optionalFieldOf("wars", List.of()).forGetter(s -> List.copyOf(s.wars)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("quiet_until", Map.of()).forGetter(s -> Map.copyOf(s.quietUntil)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("bounty_until", Map.of()).forGetter(s -> Map.copyOf(s.bountyUntil)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("hunted_at", Map.of()).forGetter(s -> Map.copyOf(s.huntedAt)),
            Placed.CODEC.listOf().optionalFieldOf("ruins", List.of()).forGetter(s -> List.copyOf(s.ruins)))
            .apply(i, WarState::new));

    final List<War> wars = new ArrayList<>();
    /** So lange kommen die Herrscher wegen dieses Spielers nicht wieder zusammen (Spielzeit). */
    final Map<UUID, Long> quietUntil = new HashMap<>();
    /** So lange steht ein Kopfgeld auf ihn, und wann zuletzt Kopfgeldjäger kamen. */
    final Map<UUID, Long> bountyUntil = new HashMap<>();
    final Map<UUID, Long> huntedAt = new HashMap<>();
    /** Verlassene Lager: was dort noch steht und was vorher da war. */
    final List<Placed> ruins = new ArrayList<>();

    public WarState() {}

    private WarState(List<War> wars, Map<UUID, Long> quietUntil, Map<UUID, Long> bountyUntil, Map<UUID, Long> huntedAt, List<Placed> ruins) {
        this.ruins.addAll(ruins);
        this.wars.addAll(wars);
        this.quietUntil.putAll(quietUntil);
        this.bountyUntil.putAll(bountyUntil);
        this.huntedAt.putAll(huntedAt);
    }

    public List<War> wars() {
        return List.copyOf(this.wars);
    }

    public void add(War war) {
        this.wars.add(war);
    }
}
