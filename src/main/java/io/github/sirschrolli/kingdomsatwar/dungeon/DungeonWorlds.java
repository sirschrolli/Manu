package io.github.sirschrolli.kingdomsatwar.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImages;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Dungeons (seit 3.2.5; Anhang an der Oberwelt, damit sie einen Neustart überstehen): Hinter jedem Schlund liegt ein eigener
 * Dungeon – beim ersten Hineintreten entsteht seine oberste Ebene in der Welt seiner Art ({@link DungeonBuilder}), jede weitere, sobald
 * der Wächter der Ebene darüber fällt; danach ist es immer wieder derselbe. Hier steht, welcher Dungeon zu welchem Schlund gehört, was
 * darin schon geschah (gefallene Wächter, offene Gitter, erwachte und zersprungene Spiegel, der Verräter) und wohin jeder heimkehrt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonWorlds {
    /** Wohin ein Spieler zurückkehrt (vor den Schlund, durch den er kam). */
    public record Return(UUID player, ResourceKey<Level> level, Vec3 pos, float yaw) {
        static final Codec<Return> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(Return::player),
                Level.RESOURCE_KEY_CODEC.fieldOf("level").forGetter(Return::level),
                Vec3.CODEC.fieldOf("pos").forGetter(Return::pos),
                Codec.FLOAT.optionalFieldOf("yaw", 0.0f).forGetter(Return::yaw)
        ).apply(instance, Return::new));
    }

    /**
     * Seit 3.2.6: wie ein Dungeon gebaut wird (die Fassung der Baupläne: 1 = 3.2.5, 2 = die gigantischen Dungeons), welche Räume
     * schon stehen, in welchen die Gegner schon erwacht sind und hinter welchen Wächtern das Fallgitter gerade unten ist.
     */
    static final class Progress {
        /** Die Fassung der Baupläne, nach der neue Dungeons entstehen. */
        static final int CURRENT = 2;
        static final Codec<Progress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("layout", 1).forGetter(p -> p.layout),
                Codec.LONG.listOf().optionalFieldOf("built", List.of()).forGetter(p -> longs(p.built)),
                Codec.LONG.listOf().optionalFieldOf("populated", List.of()).forGetter(p -> longs(p.populated)),
                Codec.INT.optionalFieldOf("locked", 0).forGetter(p -> p.locked),
                Codec.INT.optionalFieldOf("heal", 0).forGetter(p -> p.heal),
                Codec.LONG.optionalFieldOf("clock", 0L).forGetter(p -> p.clock),
                Codec.INT.optionalFieldOf("ruin", 0).forGetter(p -> p.ruin),
                Codec.LONG.optionalFieldOf("doom", 0L).forGetter(p -> p.doom)
        ).apply(instance, (layout, built, populated, locked, heal, clock, ruin, doom) -> {
            Progress progress = new Progress(layout, bits(built), bits(populated), locked, heal);
            progress.clock = clock;
            progress.ruin = ruin;
            progress.doom = doom;
            return progress;
        }));

        int layout;
        final java.util.BitSet built;
        final java.util.BitSet populated;
        int locked;
        /** Seit 3.2.7: Auf welchen Ebenen sich der Wächter noch erholen muss (er war nicht geladen, als alle fort waren). */
        int heal;
        /** Seit 3.2.13: wie lange schon jemand im Dungeon war (Ticks) – die Uhr von Einsturz und Sanduhr ({@link DungeonCollapse}). */
        long clock;
        /**
         * Seit 3.2.13, Bits: 1 eingestürzt, 2 sein Schlund verschüttet, 4 die Sanduhr hat ihn geschlossen (wer noch darin ist, steht
         * draußen – sonst ist er begraben).
         */
        int ruin;
        /** Seit 3.2.13: Wann der bezwungene Dungeon einstürzt (Spielzeit der Oberwelt) – oder 0. */
        long doom;

        Progress(int layout, java.util.BitSet built, java.util.BitSet populated, int locked, int heal) {
            this.layout = layout;
            this.built = built;
            this.populated = populated;
            this.locked = locked;
            this.heal = heal;
        }

        static Progress fresh() {
            return new Progress(CURRENT, new java.util.BitSet(), new java.util.BitSet(), 0, 0);
        }

        private static List<Long> longs(java.util.BitSet bits) {
            List<Long> out = new ArrayList<>();
            for (long word : bits.toLongArray()) {
                out.add(word);
            }
            return out;
        }

        private static java.util.BitSet bits(List<Long> words) {
            long[] array = new long[words.size()];
            for (int k = 0; k < array.length; k++) {
                array[k] = words.get(k);
            }
            return java.util.BitSet.valueOf(array);
        }
    }

    /**
     * Seit 3.2.8: was Manuel der Dungeon Master aus einem Dungeon gemacht hat – die Stufe (0–3), die Flüche und Segen, die er dazugewürfelt
     * hat, und wie es um ihn selbst steht ({@code manuel}: 0 nichts, 1 wartet am Ende, 2 kämpft, 3 besiegt).
     */
    public record Mastery(int level, List<String> extra, int manuel) {
        public static final Mastery NONE = new Mastery(0, List.of(), 0);
        public static final int WAITING = 1;
        public static final int FIGHTING = 2;
        public static final int BEATEN = 3;
        static final Codec<Mastery> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, DungeonMastery.MAX).optionalFieldOf("level", 0).forGetter(Mastery::level),
                Codec.STRING.listOf().optionalFieldOf("extra", List.of()).forGetter(Mastery::extra),
                Codec.INT.optionalFieldOf("manuel", 0).forGetter(Mastery::manuel)
        ).apply(instance, Mastery::new));

        public Mastery withManuel(int state) {
            return new Mastery(this.level, this.extra, state);
        }
    }

    /** Seit 3.2.8: die Stufe, die jemand bei Manuel vor einem Schlund gewählt hat, durch den noch niemand ging. */
    public record Choice(ResourceKey<Level> level, BlockPos gate, int stage) {
        static final Codec<Choice> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("level").forGetter(Choice::level),
                BlockPos.CODEC.fieldOf("gate").forGetter(Choice::gate),
                Codec.intRange(0, DungeonMastery.MAX).fieldOf("stage").forGetter(Choice::stage)
        ).apply(instance, Choice::new));
    }

    /** Ein Dungeon: seine Nummer, sein Samen, seine Art, sein Schlund – und was darin geschah. */
    public static final class Dungeon {
        static final Codec<Dungeon> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("index").forGetter(d -> d.index),
                Codec.LONG.fieldOf("seed").forGetter(d -> d.seed),
                DungeonTheme.CODEC.fieldOf("theme").forGetter(d -> d.theme),
                Level.RESOURCE_KEY_CODEC.fieldOf("gate_level").forGetter(d -> d.gateLevel),
                BlockPos.CODEC.fieldOf("gate").forGetter(d -> d.gate),
                Codec.INT.optionalFieldOf("floors_built", 0).forGetter(d -> d.floorsBuilt),
                Codec.STRING.optionalFieldOf("bane", "").forGetter(d -> d.bane),
                Codec.BOOL.optionalFieldOf("boss_slain", false).forGetter(d -> d.bossSlain),
                Codec.INT.optionalFieldOf("gates_open", 0).forGetter(d -> d.gatesOpen),
                Codec.INT.listOf().optionalFieldOf("mirrors_awake", List.of()).forGetter(d -> List.copyOf(d.mirrorsAwake)),
                Codec.INT.listOf().optionalFieldOf("mirrors_done", List.of()).forGetter(d -> List.copyOf(d.mirrorsDone)),
                UUIDUtil.CODEC.optionalFieldOf("traitor").forGetter(d -> Optional.ofNullable(d.traitor)),
                Return.CODEC.listOf().optionalFieldOf("returns", List.of()).forGetter(d -> List.copyOf(d.returns)),
                Progress.CODEC.optionalFieldOf("progress").forGetter(d -> Optional.of(d.progress)),
                Mastery.CODEC.optionalFieldOf("mastery", Mastery.NONE).forGetter(d -> d.mastery)
        ).apply(instance, Dungeon::new));

        private final int index;
        private final long seed;
        private final DungeonTheme theme;
        private final ResourceKey<Level> gateLevel;
        private final BlockPos gate;
        /** Wie viele Ebenen schon stehen (von oben). */
        private int floorsBuilt;
        /** Der Fluch oder Segen dieses Dungeons ({@link DungeonBane}; leer: noch keiner gewählt). */
        private String bane;
        private boolean bossSlain;
        /** Je Ebene ein Bit: ist das Gitter hinter ihrem Wächter offen? */
        private int gatesOpen;
        private final Set<Integer> mirrorsAwake = new HashSet<>();
        private final Set<Integer> mirrorsDone = new HashSet<>();
        /** Der Verräter (Gruppenfluch), sobald einer gewählt ist. */
        private @Nullable UUID traitor;
        private final List<Return> returns = new ArrayList<>();
        /** Seit 3.2.6: Bau, Gegner, Fallgitter. */
        private final Progress progress;
        /** Seit 3.2.8: Manuels Stufe, seine Flüche und er selbst. */
        private Mastery mastery;
        /** Alle Flüche und Segen (aus {@link #bane} und {@link #mastery}; nur im Speicher). */
        private @Nullable List<DungeonBane> banes;
        /** Der Baumeister der Ebene, die gerade entsteht (nur im Speicher). */
        private @Nullable DungeonBuilder builder;

        Dungeon(int index, long seed, DungeonTheme theme, ResourceKey<Level> gateLevel, BlockPos gate, int floorsBuilt, String bane,
                boolean bossSlain, int gatesOpen, List<Integer> mirrorsAwake, List<Integer> mirrorsDone, Optional<UUID> traitor,
                List<Return> returns, Optional<Progress> progress, Mastery mastery) {
            this.mastery = mastery;
            this.index = index;
            this.seed = seed;
            this.theme = theme;
            this.gateLevel = gateLevel;
            this.gate = gate.immutable();
            this.floorsBuilt = floorsBuilt;
            this.bane = bane;
            this.bossSlain = bossSlain;
            this.gatesOpen = gatesOpen;
            this.mirrorsAwake.addAll(mirrorsAwake);
            this.mirrorsDone.addAll(mirrorsDone);
            this.traitor = traitor.orElse(null);
            this.returns.addAll(returns);
            // (ein Dungeon aus 3.2.5 hat keinen Fortschritt: er gilt als alte Fassung)
            this.progress = progress.orElseGet(() -> new Progress(1, new java.util.BitSet(), new java.util.BitSet(), 0, 0));
        }

        /** Seit 3.2.6: Ist dieser Dungeon noch nach den alten Plänen (3.2.5) gebaut? */
        public boolean outdated() {
            return this.progress.layout < Progress.CURRENT;
        }

        /** Steht dieser Raum schon? */
        public boolean built(Room room) {
            return this.progress.built.get(room.id);
        }

        /** Sind die Gegner dieses Raums schon erwacht? */
        public boolean populated(Room room) {
            return this.progress.populated.get(room.id);
        }

        /** Ist das Fallgitter vor der Halle des Wächters dieser Ebene unten? */
        public boolean locked(int floor) {
            return (this.progress.locked & (1 << floor)) != 0;
        }

        /**
         * Seit 3.2.13: Ist dieser Dungeon eingestürzt (Einsturz, Sanduhr oder zehn Minuten nach dem Endgegner, {@link DungeonCollapse})
         * – nicht mehr spielbar?
         */
        public boolean collapsed() {
            return (this.progress.ruin & 1) != 0;
        }

        /** Seit 3.2.13: Ist auch sein Schlund schon verschüttet? */
        public boolean gateBuried() {
            return (this.progress.ruin & 2) != 0;
        }

        /** Seit 3.2.13: Hat ihn die Sanduhr geschlossen (wer noch darin ist, steht draußen, statt begraben zu sein)? */
        public boolean sanded() {
            return (this.progress.ruin & 4) != 0;
        }

        void collapse(boolean sand) {
            this.progress.ruin |= sand ? 5 : 1;
        }

        void buryGate() {
            this.progress.ruin |= 2;
        }

        /** Seit 3.2.13: Wann der bezwungene Dungeon einstürzt (Spielzeit der Oberwelt) – oder 0: Er ist nicht bezwungen. */
        public long doom() {
            return this.progress.doom;
        }

        /** Für Tests und Vorführungen: wann er einstürzt. */
        public void setDoom(long gameTime) {
            this.progress.doom = gameTime;
        }

        /** Seit 3.2.13: wie lange schon jemand in diesem Dungeon war (Ticks). */
        public long clock() {
            return this.progress.clock;
        }

        /** Die Uhr läuft weiter; gibt den neuen Stand zurück. */
        long advanceClock(long ticks) {
            this.progress.clock += ticks;
            return this.progress.clock;
        }

        /** Für Tests und Vorführungen: die Uhr stellen. */
        public void setClock(long ticks) {
            this.progress.clock = Math.max(0L, ticks);
        }

        public int index() {
            return this.index;
        }

        public long seed() {
            return this.seed;
        }

        public DungeonTheme theme() {
            return this.theme;
        }

        public ResourceKey<Level> gateLevel() {
            return this.gateLevel;
        }

        public BlockPos gate() {
            return this.gate;
        }

        public int floorsBuilt() {
            return this.floorsBuilt;
        }

        public String bane() {
            return this.bane;
        }

        /** Seit 3.2.8: alle Flüche und Segen dieses Dungeons – der eigene, dann die, die Manuel dazugewürfelt hat. */
        public List<DungeonBane> banes() {
            if (this.banes == null) {
                List<DungeonBane> all = new ArrayList<>(DungeonBane.parse(this.bane));
                for (DungeonBane extra : DungeonBane.parse(String.join(",", this.mastery.extra()))) {
                    if (!all.contains(extra)) {
                        all.add(extra);
                    }
                }
                this.banes = List.copyOf(all);
            }
            // seit 3.2.10: Wechselnde Flüche – alle zehn Minuten ein anderer dazu
            if (this.banes.contains(DungeonBane.SHIFTING_CURSES)) {
                long epoch = DungeonCurses.epoch();
                if (this.shifted == null || this.shiftEpoch != epoch) {
                    this.shiftEpoch = epoch;
                    DungeonBane now = DungeonBane.shifting(this.seed, epoch, this.banes, this.theme);
                    List<DungeonBane> all = new ArrayList<>(this.banes);
                    if (now != null) {
                        all.add(now);
                    }
                    this.shifted = List.copyOf(all);
                }
                return this.shifted;
            }
            return this.banes;
        }

        /** Seit 3.2.10: die Flüche mit dem wechselnden der gerade laufenden zehn Minuten (und für welche Spanne er gewürfelt ist). */
        private @Nullable List<DungeonBane> shifted;
        private long shiftEpoch = -1;

        /** Gilt dieser Fluch oder Segen hier? */
        public boolean has(DungeonBane bane) {
            return this.banes().contains(bane);
        }

        /** Seit 3.2.8: die Stufe, die bei Manuel gewählt wurde (0: wie er ist). */
        public int mastery() {
            return this.mastery.level();
        }

        public Mastery masteryState() {
            return this.mastery;
        }

        /** Wie es um Manuel am Ende dieses Dungeons steht ({@link Mastery#WAITING} …). */
        void setManuel(int state) {
            this.mastery = this.mastery.withManuel(state);
        }

        /** Für Vorführungen und Tests: Stufe und dazugewürfelte Flüche fest setzen. */
        public void setMastery(int level, List<DungeonBane> extra) {
            List<String> ids = new ArrayList<>();
            for (DungeonBane bane : extra) {
                ids.add(bane.id());
            }
            this.mastery = new Mastery(level, ids, this.mastery.manuel());
            this.banes = null;
        }

        public boolean bossSlain() {
            return this.bossSlain;
        }

        public boolean gateOpen(int floor) {
            return (this.gatesOpen & (1 << floor)) != 0;
        }

        public boolean mirrorAwake(int room) {
            return this.mirrorsAwake.contains(room);
        }

        public boolean mirrorDone(int room) {
            return this.mirrorsDone.contains(room);
        }

        public @Nullable UUID traitor() {
            return this.traitor;
        }

        void setTraitor(@Nullable UUID traitor) {
            this.traitor = traitor;
        }

        /** Der Grundriss (aus dem Samen, immer derselbe). */
        public DungeonPlan plan() {
            return DungeonPlan.of(this.seed);
        }

        /** Baut die Ebenen bis einschließlich {@code floor} ganz und gleich (Tests, Vorführungen) – mit ihren Gegnern. */
        void ensureFloor(ServerLevel realm, int floor) {
            DungeonPlan plan = this.plan();
            while (this.floorsBuilt <= floor && this.floorsBuilt < plan.floors) {
                int now = this.floorsBuilt;
                DungeonBuilder builder = this.builder(realm, now);
                builder.loadChunks();
                Room room;
                while ((room = builder.next(true)) != null) {
                    this.progress.populated.set(room.id);
                }
                // (was vorher schon stand, aber noch schlief, erwacht jetzt auch)
                for (Room early : plan.rooms(now)) {
                    this.populate(realm, early);
                }
                this.finishIfDone(builder, now);
                if (this.floorsBuilt == now) {
                    break;
                }
            }
        }

        /** Der Baumeister der Ebene {@code floor} (er merkt sich, welche Räume schon stehen). */
        private DungeonBuilder builder(ServerLevel realm, int floor) {
            if (this.builder == null || this.builder.floor != floor || this.builder.level != realm) {
                this.builder = new DungeonBuilder(realm, this.theme, this.index, this.seed, this.banes(), this.mastery(), floor, this.progress.built);
            }
            return this.builder;
        }

        /**
         * Baut die ersten {@code rooms} Räume der Ebene gleich (die Ankunft oder den Fuß der Treppe und was darum liegt) – damit, wer
         * hinkommt, in einem fertigen Raum steht. Der Rest entsteht im Hintergrund.
         */
        void buildStart(ServerLevel realm, int floor, int rooms) {
            if (floor < this.floorsBuilt || floor >= this.plan().floors) {
                return;
            }
            DungeonBuilder builder = this.builder(realm, floor);
            int k = 0;
            for (Room room : builder.order()) {
                if (k++ >= rooms) {
                    break;
                }
                if (!builder.built(room)) {
                    for (long[] chunk : builder.chunks(room)) {
                        realm.getChunk((int) chunk[0], (int) chunk[1]);
                    }
                    builder.build(room, false);
                }
            }
            this.finishIfDone(builder, floor);
        }

        /**
         * Baut im Hintergrund weiter (bis {@code deadline}, System.nanoTime): Raum um Raum, solange ihre Chunks geladen sind (sonst
         * werden sie angefordert, und es geht im nächsten Tick weiter). Gibt zurück, ob die Ebene jetzt steht.
         */
        boolean advance(ServerLevel realm, int floor, long deadline) {
            if (floor < this.floorsBuilt) {
                return true;
            }
            if (floor >= this.plan().floors) {
                return true;
            }
            DungeonBuilder builder = this.builder(realm, floor);
            // die nächsten Räume der Reihe nach; wessen Chunks noch nicht geladen sind, dessen Chunks werden angefordert (sie laden
            // nebeneinander), und es geht mit dem nächsten weiter
            int waiting = 0;
            for (Room room : builder.order()) {
                if (System.nanoTime() >= deadline || waiting >= LOOKAHEAD) {
                    break;
                }
                if (builder.built(room)) {
                    continue;
                }
                boolean ready = true;
                for (long[] chunk : builder.chunks(room)) {
                    if (realm.getChunkSource().getChunkNow((int) chunk[0], (int) chunk[1]) == null) {
                        realm.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.PORTAL,
                                new net.minecraft.world.level.ChunkPos((int) chunk[0], (int) chunk[1]), 0);
                        ready = false;
                    }
                }
                if (ready) {
                    builder.build(room, false);
                } else {
                    waiting++;
                }
            }
            return this.finishIfDone(builder, floor);
        }

        /** So viele Räume, deren Chunks noch laden, überspringt das Bauen im Hintergrund je Tick höchstens. */
        private static final int LOOKAHEAD = 12;

        private boolean finishIfDone(DungeonBuilder builder, int floor) {
            boolean done = builder.pending() == null;
            if (done) {
                this.builder = null;
            }
            // (Ebenen zählen der Reihe nach: eine tiefere kann schon stehen, bevor die darüber fertig ist)
            DungeonPlan plan = this.plan();
            while (this.floorsBuilt < plan.floors && this.complete(plan, this.floorsBuilt)) {
                KingdomsAtWar.LOGGER.info("Dungeon {} ({}) Ebene {} steht: {}", this.index, this.theme.id(), this.floorsBuilt, plan.describe());
                this.floorsBuilt++;
            }
            return done;
        }

        /** Stehen alle Räume dieser Ebene? */
        private boolean complete(DungeonPlan plan, int floor) {
            for (Room room : plan.rooms(floor)) {
                if (!this.progress.built.get(room.id)) {
                    return false;
                }
            }
            return true;
        }

        /** Die Gegner dieses Raums erwachen (wenn jemand in die Nähe kommt). */
        void populate(ServerLevel realm, Room room) {
            if (this.progress.populated.get(room.id) || !this.progress.built.get(room.id)) {
                return;
            }
            this.progress.populated.set(room.id);
            DungeonBuilder builder = new DungeonBuilder(realm, this.theme, this.index, this.seed, this.banes(), this.mastery(), room.floor,
                    this.progress.built);
            builder.populate(room);
        }

        void remember(Return back) {
            this.returns.removeIf(r -> r.player().equals(back.player()));
            this.returns.add(back);
        }

        public @Nullable Return returnOf(UUID player) {
            for (Return r : this.returns) {
                if (r.player().equals(player)) {
                    return r;
                }
            }
            return null;
        }
    }

    public static final Codec<DungeonWorlds> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Dungeon.CODEC.listOf().optionalFieldOf("dungeons", List.of()).forGetter(w -> List.copyOf(w.dungeons)),
            Codec.INT.optionalFieldOf("next", 0).forGetter(w -> w.next),
            Choice.CODEC.listOf().optionalFieldOf("choices", List.of()).forGetter(w -> List.copyOf(w.choices))
    ).apply(instance, DungeonWorlds::new));

    private final List<Dungeon> dungeons = new ArrayList<>();
    private int next;
    /** Seit 3.2.8: was bei Manuel vor Schlünden gewählt wurde, durch die noch niemand ging. */
    private final List<Choice> choices = new ArrayList<>();
    /** Wann jemand zuletzt durch einen Schlund ging (damit er nicht gleich wieder hindurchfällt). */
    private static final Map<UUID, Long> LAST_PASS = new HashMap<>();
    /** So nah muss ein Schlund an dem eines Dungeons sein, um derselbe zu sein (ein Schlund ist mehrere Blöcke breit). */
    private static final int SAME_GATE = 6;
    /** Woran man die Spiegelbilder einer Spiegelkammer erkennt: {@code kaw_dungeon_mirror_<Raum>}. */
    static final String MIRROR_TAG = "kaw_dungeon_mirror_";

    public DungeonWorlds() {
        this(List.of(), 0, List.of());
    }

    private DungeonWorlds(List<Dungeon> dungeons, int next, List<Choice> choices) {
        this.dungeons.addAll(dungeons);
        this.next = next;
        this.choices.addAll(choices);
    }

    public static DungeonWorlds of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.DUNGEON_WORLDS);
    }

    public void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.DUNGEON_WORLDS, this);
    }

    public List<Dungeon> dungeons() {
        return List.copyOf(this.dungeons);
    }

    // =====================================================================================
    // Die Welten (und für die Tests ihr Vertreter)
    // =====================================================================================

    /**
     * Nur für die Tests (der Testserver lädt allein die Grunddimensionen): eine Welt, die alle Dungeonwelten vertritt – die Dungeons
     * stehen dann dort hoch oben, und es zählen nur Spieler, die durch einen Schlund kamen.
     */
    private static @Nullable ResourceKey<Level> standIn;

    public static void standIn(@Nullable ResourceKey<Level> level) {
        standIn = level;
    }

    /** Die Welt dieser Dungeonart (oder auf dem Testserver ihr Vertreter). */
    public static @Nullable ServerLevel realm(MinecraftServer server, DungeonTheme theme) {
        ServerLevel realm = server.getLevel(theme.level());
        return realm != null || standIn == null ? realm : server.getLevel(standIn);
    }

    /** Ist diese Welt eine Dungeonwelt (oder auf dem Testserver ihr Vertreter)? */
    public static boolean isRealm(Level level) {
        if (DungeonRealm.is(level)) {
            return true;
        }
        MinecraftServer server = level.getServer();
        return standIn != null && level.dimension() == standIn && server != null && server.getLevel(DungeonTheme.CRYPT.level()) == null;
    }

    // =====================================================================================
    // Die Dungeons
    // =====================================================================================

    /** Der Dungeon hinter diesem Schlund – oder keiner, wenn noch niemand hindurchging. */
    /** Steht hinter einem Schlund im waagrechten Umkreis von {@code radius} Blöcken um {@code pos} schon ein Dungeon (seit 3.2.9: Karten)? */
    public boolean enteredNear(ResourceKey<Level> level, BlockPos pos, int radius) {
        for (Dungeon dungeon : this.dungeons) {
            if (dungeon.gateLevel.equals(level)) {
                long dx = dungeon.gate.getX() - pos.getX();
                long dz = dungeon.gate.getZ() - pos.getZ();
                if (dx * dx + dz * dz <= (long) radius * radius) {
                    return true;
                }
            }
        }
        return false;
    }

    public @Nullable Dungeon byGate(ResourceKey<Level> level, BlockPos gate) {
        for (Dungeon dungeon : this.dungeons) {
            if (dungeon.gateLevel.equals(level) && dungeon.gate.distSqr(gate) <= SAME_GATE * SAME_GATE) {
                return dungeon;
            }
        }
        return null;
    }

    public @Nullable Dungeon byIndex(int index) {
        for (Dungeon dungeon : this.dungeons) {
            if (dungeon.index == index) {
                return dungeon;
            }
        }
        return null;
    }

    /** Der Dungeon, in dessen Bereich der Spieler steht (in einer Dungeonwelt) – oder keiner. */
    public @Nullable Dungeon at(Entity entity) {
        if (!isRealm(entity.level())) {
            return null;
        }
        Dungeon dungeon = this.byIndex(DungeonRealm.index(entity.getX()));
        DungeonTheme theme = DungeonTheme.of(entity.level().dimension());
        return dungeon != null && (theme == null || theme == dungeon.theme) ? dungeon : null;
    }

    /**
     * Für Vorführungen und Tests: ein Dungeon mit fester Nummer und festem Fluch (ein schon vorhandener mit derselben Nummer wird
     * ersetzt).
     */
    public Dungeon createAt(int index, ResourceKey<Level> level, BlockPos gate, DungeonTheme theme, long seed, DungeonBane bane) {
        return this.createAt(index, level, gate, theme, seed, List.of(bane));
    }

    /** Seit 3.2.10, für Tests: mit mehreren Flüchen zugleich (der erste ist der seine, die anderen wie von Manuel dazugewürfelt). */
    public Dungeon createAt(int index, ResourceKey<Level> level, BlockPos gate, DungeonTheme theme, long seed, List<DungeonBane> banes) {
        this.dungeons.removeIf(d -> d.index == index);
        List<String> extra = new ArrayList<>();
        for (DungeonBane bane : banes.subList(1, banes.size())) {
            extra.add(bane.id());
        }
        Dungeon dungeon = new Dungeon(index, seed, theme, level, gate, 0, banes.getFirst().id(), false, 0, List.of(), List.of(), Optional.empty(),
                List.of(), Optional.of(Progress.fresh()), extra.isEmpty() ? Mastery.NONE : new Mastery(0, extra, 0));
        this.dungeons.add(dungeon);
        this.next = Math.max(this.next, index + 1);
        this.choices.removeIf(c -> c.level() == level && c.gate().closerThan(gate, SAME_GATE));
        return dungeon;
    }

    /**
     * Für Tests: vergisst die Dungeons hinter diesem Schlund und was dort bei Manuel gewählt wurde (die Testwelt bleibt von Lauf zu Lauf
     * erhalten – ein Dungeon aus einem früheren Lauf stünde sonst noch da).
     */
    public void forget(ResourceKey<Level> level, BlockPos gate) {
        this.dungeons.removeIf(d -> d.gateLevel.equals(level) && d.gate.distSqr(gate) <= SAME_GATE * SAME_GATE);
        this.choices.removeIf(c -> c.level() == level && c.gate().closerThan(gate, SAME_GATE));
    }

    /** Baut die Ebenen dieses Dungeons bis einschließlich {@code floor} (für Vorführungen und Tests). */
    public static void build(ServerLevel realm, Dungeon dungeon, int floor) {
        dungeon.ensureFloor(realm, floor);
    }

    /**
     * Baut die Ebene {@code floor} (und alle darüber) ganz und gleich – aber wie im Spiel, ohne ihre Gegner: Die erwachen erst, wenn
     * jemand in die Nähe kommt (für Vorführungen und Tests).
     */
    public static void buildBare(ServerLevel realm, Dungeon dungeon, int floor) {
        DungeonPlan plan = dungeon.plan();
        for (int f = dungeon.floorsBuilt; f <= Math.min(floor, plan.floors - 1); f++) {
            DungeonBuilder builder = dungeon.builder(realm, f);
            builder.loadChunks();
            dungeon.buildStart(realm, f, Integer.MAX_VALUE);
        }
    }

    /**
     * Ein neuer Dungeon; {@code group}: spielen gerade mehrere (dann kommen auch die Flüche für Gruppen in Frage). Seit 3.2.8 gilt, was
     * bei Manuel vor diesem Schlund gewählt wurde: Er würfelt Flüche und Segen dazu ({@link DungeonMastery}).
     */
    public Dungeon create(ResourceKey<Level> level, BlockPos gate, DungeonTheme theme, long seed, boolean group) {
        return this.create(level, gate, theme, seed, group, 0.0f);
    }

    /** Wie oben; {@code blessing}: das Segensglück dessen, der den Dungeon öffnet (Talentbaum, seit 3.6.2). */
    public Dungeon create(ResourceKey<Level> level, BlockPos gate, DungeonTheme theme, long seed, boolean group, float blessing) {
        DungeonBane main = DungeonBane.roll(seed, group, theme, blessing);
        int stage = this.choice(level, gate);
        List<String> extra = new ArrayList<>();
        for (DungeonBane bane : DungeonBane.rollExtra(seed, List.of(main), DungeonMastery.extraBanes(stage), group, theme,
                DungeonMastery.blessingOdds(stage))) {
            extra.add(bane.id());
        }
        Dungeon dungeon = new Dungeon(this.next++, seed, theme, level, gate, 0, main.id(), false, 0, List.of(), List.of(),
                Optional.empty(), List.of(), Optional.of(Progress.fresh()), new Mastery(stage, extra, 0));
        this.dungeons.add(dungeon);
        this.choices.removeIf(c -> c.level() == level && c.gate().closerThan(gate, SAME_GATE));
        return dungeon;
    }

    /** Seit 3.2.8: wie es um Manuel am Ende dieses Dungeons steht ({@link Mastery#WAITING} …) – gemerkt. */
    public static void manuel(ServerLevel level, Dungeon dungeon, int state) {
        dungeon.setManuel(state);
        of(level.getServer()).save(level.getServer());
    }

    /** Seit 3.2.8: die Stufe, die bei Manuel vor diesem Schlund gewählt wurde (0: keine). */
    public int choice(ResourceKey<Level> level, BlockPos gate) {
        for (Choice choice : this.choices) {
            if (choice.level() == level && choice.gate().closerThan(gate, SAME_GATE)) {
                return choice.stage();
            }
        }
        return 0;
    }

    /** Seit 3.2.8: bei Manuel gewählt – gilt für den Dungeon, der hinter diesem Schlund entsteht. */
    public void choose(ResourceKey<Level> level, BlockPos gate, int stage) {
        this.choices.removeIf(c -> c.level() == level && c.gate().closerThan(gate, SAME_GATE));
        if (stage > 0) {
            this.choices.add(new Choice(level, gate.immutable(), Math.min(stage, DungeonMastery.MAX)));
        }
    }

    /**
     * Seit 3.2.6: Ein Dungeon aus 3.2.5 (nach den alten Plänen) wird beim nächsten Hineingehen neu erschaffen – gigantisch, mit neuer
     * Nummer an einem neuen Ort seiner Welt; der alte bleibt verlassen zurück.
     */
    Dungeon renew(Dungeon old, MinecraftServer server) {
        this.dungeons.remove(old);
        // (wer noch im alten steckt, kommt heim: siehe onServerTick)
        return this.create(old.gateLevel, old.gate, old.theme, old.seed ^ 0x3260L, server.getPlayerCount() > 1);
    }

    // =====================================================================================
    // Hinein und hinaus
    // =====================================================================================

    private static boolean cooling(ServerPlayer player) {
        long now = player.level().getGameTime();
        Long last = LAST_PASS.get(player.getUUID());
        if (last != null && now - last < 40 && now >= last) {
            return true;
        }
        LAST_PASS.put(player.getUUID(), now);
        return false;
    }

    /** Durch den Schlund bei {@code gate} in seinen Dungeon – beim ersten Mal entsteht er. */
    public static void enter(ServerPlayer player, ServerLevel from, BlockPos gate) {
        MinecraftServer server = from.getServer();
        // (aus einem Dungeon heraus nicht in den nächsten – auf dem Testserver ist die Oberwelt nur dort Dungeonwelt, wo ein Dungeon steht)
        if (DungeonRealm.is(from) || isRealm(from) && of(server).at(player) != null || cooling(player)) {
            return;
        }
        BlockState gateState = from.getBlockState(gate);
        DungeonTheme theme = gateState.getBlock() instanceof DungeonGateBlock ? gateState.getValue(DungeonGateBlock.THEME) : DungeonTheme.CRYPT;
        DungeonWorlds worlds = of(server);
        Dungeon dungeon = worlds.byGate(from.dimension(), gate);
        // seit 3.2.13: ein eingestürzter Dungeon ist nicht mehr spielbar – sein Schlund ist (spätestens jetzt) verschüttet
        if (dungeon != null && dungeon.collapsed()) {
            refuse(player, Component.translatable("message.kingdomsatwar.dungeon.collapsed_gate"));
            DungeonCollapse.bury(server, worlds, dungeon);
            return;
        }
        // seit 3.3.0: wer darin gestorben ist, kommt nicht wieder hinein, solange noch andere darin sind
        if (dungeon != null && DungeonWatch.barred(server, dungeon, player)) {
            refuse(player, Component.translatable("message.kingdomsatwar.dungeon.fallen_barred"));
            return;
        }
        if (dungeon == null) {
            long seed = from.getSeed() ^ gate.asLong() * 0x9E3779B97F4A7C15L ^ from.dimension().identifier().hashCode() ^ 0xD06E0FL;
            dungeon = worlds.create(from.dimension(), gate, theme, seed, server.getPlayerCount() > 1,
                    io.github.sirschrolli.kingdomsatwar.hero.HeroSkills.blessing(player));
        } else if (dungeon.outdated()) {
            dungeon = worlds.renew(dungeon, server);
        }
        ServerLevel realm = realm(server, dungeon.theme);
        if (realm == null) {
            return;
        }
        // die Ankunft und was darum liegt gleich, der Rest der Ebene im Hintergrund
        dungeon.buildStart(realm, 0, START_ROOMS);
        schedule(dungeon, 0);
        // heimwärts: vor das Tor, auf die Seite, von der man kam
        Direction.Axis axis = gateState.getBlock() instanceof DungeonGateBlock ? gateState.getValue(DungeonGateBlock.AXIS) : Direction.Axis.X;
        Vec3 back;
        float yaw;
        if (axis == Direction.Axis.X) {
            double side = player.getZ() < gate.getZ() + 0.5 ? -1.0 : 1.0;
            back = new Vec3(player.getX(), gate.getY(), gate.getZ() + 0.5 + side * 2.2);
            yaw = side < 0 ? 180.0f : 0.0f;
        } else {
            double side = player.getX() < gate.getX() + 0.5 ? -1.0 : 1.0;
            back = new Vec3(gate.getX() + 0.5 + side * 2.2, gate.getY(), player.getZ());
            yaw = side < 0 ? 90.0f : -90.0f;
        }
        dungeon.remember(new Return(player.getUUID(), from.dimension(), back, yaw));
        worlds.save(server);
        from.playSound(null, gate, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 0.6f, 0.6f);
        // nur Spieler (seit 3.2.7): die Papageien fliegen von der Schulter und bleiben draußen
        DungeonFollowers.leaveShoulders(player);
        Vec3 arrival = Vec3.atBottomCenterOf(DungeonBuilder.arrival(dungeon.index, dungeon.plan()));
        player.teleport(new TeleportTransition(realm, arrival, Vec3.ZERO, 0.0f, 0.0f, TeleportTransition.DO_NOTHING));
        realm.playSound(null, BlockPos.containing(arrival), SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 1.2f, 0.7f);
        realm.sendParticles(ParticleTypes.REVERSE_PORTAL, arrival.x, arrival.y + 1.0, arrival.z, 40, 0.4, 0.8, 0.4, 0.05);
        List<DungeonBane> banes = dungeon.banes();
        announce(player, dungeon, !banes.isEmpty());
        DungeonBane.enter(player, banes);
        // seit 3.2.10: Getrennte Wege – wer zu den anderen stößt, landet in einem anderen Raum
        if (!player.isCreative() && dungeon.has(DungeonBane.SEPARATE_WAYS)) {
            DungeonGroupCurses.arrive(realm, dungeon, player);
        }
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/dungeon");
    }

    /**
     * Der große Titel beim Hineingehen: der Name des Dungeons, darunter nur eine Ahnung – welcher Fluch oder Segen über ihm liegt, verrät
     * niemand; das muss man selbst herausfinden. Seit 3.2.8 steht unter dem Namen, wenn Manuel gewürfelt hat, seine Stufe.
     */
    private static void announce(ServerPlayer player, Dungeon dungeon, boolean something) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(15, 80, 25));
        player.connection.send(new ClientboundSetTitleTextPacket(DungeonNames.name(dungeon.theme, dungeon.seed).copy().withStyle(ChatFormatting.GOLD)));
        Component sub = dungeon.mastery() > 0
                ? Component.translatable("title.kingdomsatwar.dungeon.mastery." + dungeon.mastery()).withColor(DungeonMastery.COLOR)
                : something ? Component.translatable("title.kingdomsatwar.dungeon.something").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
                : Component.empty();
        player.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        // (seit 3.2.6: wie er gebaut ist – jeder anders)
        DungeonPlan plan = dungeon.plan();
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.layout", plan.shape.displayName(), plan.floors)
                .withColor(0xD8C8A0));
    }

    /**
     * Durch den hellen Schlund heim – dorthin, woher man kam (sonst zum eigenen Bett oder zum Weltspawn). Was man aus den Truhen des
     * Dungeons trägt, gehört einem jetzt. „Kein Zurück“: erst wenn der Endgegner fiel; „nur gemeinsam“: alle zugleich.
     */
    public static void leave(ServerPlayer player) {
        if (!isRealm(player.level()) || cooling(player)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        DungeonWorlds worlds = of(server);
        Dungeon dungeon = worlds.byIndex(DungeonRealm.index(player.getX()));
        if (!player.isCreative() && dungeon != null && dungeon.has(DungeonBane.NO_RETURN) && !dungeon.bossSlain) {
            refuse(player, Component.translatable("message.kingdomsatwar.dungeon.no_return"));
            return;
        }
        // seit 3.2.10: Rückweg versperrt – das Tor öffnet sich erst, wenn der erste Wächter fiel
        if (!player.isCreative() && dungeon != null && dungeon.has(DungeonBane.NO_WAY_BACK) && !dungeon.gateOpen(0)) {
            refuse(player, Component.translatable("message.kingdomsatwar.dungeon.no_way_back"));
            return;
        }
        if (!player.isCreative() && dungeon != null && dungeon.has(DungeonBane.ONLY_TOGETHER) && player.level() instanceof ServerLevel realm) {
            List<ServerPlayer> party = DungeonGroupBanes.party(realm, dungeon.index);
            if (party.size() > 1) {
                int here = 0;
                for (ServerPlayer other : party) {
                    if (other.distanceToSqr(player) <= 8 * 8) {
                        here++;
                    }
                }
                if (here < party.size()) {
                    refuse(player, Component.translatable("message.kingdomsatwar.dungeon.only_together", here, party.size()));
                    return;
                }
                for (ServerPlayer other : party) {
                    if (other != player) {
                        LAST_PASS.put(other.getUUID(), other.level().getGameTime());
                        exit(other, worlds, dungeon);
                    }
                }
            }
        }
        exit(player, worlds, dungeon);
    }

    /**
     * Die Schriftrolle der Heimkehr (seit 3.2.5): sofort hinaus, wie durch den hellen Schlund und mit aller Beute – auch unter „Kein
     * Zurück“ und ohne die anderen („nur gemeinsam“ gilt für sie nicht).
     */
    public static boolean escape(ServerPlayer player) {
        if (!isRealm(player.level())) {
            return false;
        }
        DungeonWorlds worlds = of(player.level().getServer());
        Dungeon dungeon = worlds.byIndex(DungeonRealm.index(player.getX()));
        exit(player, worlds, dungeon);
        LAST_PASS.put(player.getUUID(), player.level().getGameTime());
        return true;
    }

    /** Am Tor zurückgewiesen: eine Nachricht und ein Stoß zurück. */
    private static void refuse(ServerPlayer player, Component message) {
        player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.RED));
        Vec3 back = player.getDeltaMovement().scale(-1.6).add(0.0, 0.25, 0.0);
        if (back.horizontalDistanceSqr() < 0.04) {
            back = player.getLookAngle().scale(-0.8).add(0.0, 0.25, 0.0);
        }
        player.setDeltaMovement(back);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.level().playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.6f, 0.6f);
    }

    private static void exit(ServerPlayer player, DungeonWorlds worlds, @Nullable Dungeon dungeon) {
        // seit 3.2.10: Katzengold – draußen zeigt sich, was Kupfer war (bevor die Beute ihm gehört)
        if (dungeon != null && dungeon.has(DungeonBane.FOOLS_GOLD) && !player.isCreative()) {
            DungeonCurses.foolsGold(player);
        }
        if (dungeon != null && !dungeon.banes().isEmpty()) {
            DungeonBane.leaveAll(player);
        }
        if (DungeonLoot.claim(player)) {
            io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/dungeon_loot");
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.3f, 1.6f);
        sendHome(player, dungeon);
    }

    /**
     * Seit 3.2.13: vor den Schlund des Dungeons, dorthin, woher man kam – ohne gemerkten Rückweg ans eigene Bett (oder zum Weltspawn).
     * Der Rückweg ist danach vergessen.
     */
    public static void sendHome(ServerPlayer player, @Nullable Dungeon dungeon) {
        MinecraftServer server = player.level().getServer();
        Return back = dungeon != null ? dungeon.returnOf(player.getUUID()) : null;
        ServerLevel destination = back != null ? server.getLevel(back.level()) : null;
        if (back != null && destination != null) {
            player.teleport(new TeleportTransition(destination, back.pos(), Vec3.ZERO, back.yaw(), 0.0f, TeleportTransition.DO_NOTHING));
        } else {
            player.teleport(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
        }
        if (dungeon != null) {
            dungeon.returns.removeIf(r -> r.player().equals(player.getUUID()));
            of(server).save(server);
        }
    }

    // =====================================================================================
    // Wächter, Gitter, Spiegel
    // =====================================================================================

    /** Auf welcher Ebene ein Wächter wacht (aus seinem Zeichen) – oder −1. */
    public static int floorOf(Entity boss) {
        for (String tag : boss.entityTags()) {
            if (tag.startsWith(DungeonFurnisher.FLOOR_TAG)) {
                try {
                    return Integer.parseInt(tag.substring(DungeonFurnisher.FLOOR_TAG.length()));
                } catch (NumberFormatException ignored) {
                    return -1;
                }
            }
        }
        return -1;
    }

    /**
     * Der Wächter der Ebene {@code floor} ist gefallen: Die nächste Ebene entsteht (falls noch nicht geschehen), das Gitter hebt sich.
     * War es der Endgegner, ist die Schatzkammer offen (und „kein Zurück“ vorbei).
     */
    static void guardianFallen(ServerLevel realm, DungeonWorlds worlds, Dungeon dungeon, int floor) {
        if (floor < 0 || dungeon.gateOpen(floor)) {
            return;
        }
        DungeonPlan plan = dungeon.plan();
        boolean last = floor >= plan.floors - 1;
        // seit 3.2.10: Verschlossene Treppe – das Gitter hebt sich erst, wenn auf der Ebene kein Gegner mehr steht (wer in der Halle des
        // Wächters steht, dem wird es immer wieder geprüft: roomTick)
        if (!last && dungeon.has(DungeonBane.LOCKED_STAIRS)) {
            int foes = DungeonGroupCurses.foesOnFloor(realm, dungeon, floor);
            if (foes > 0) {
                DungeonGroupCurses.stairsLocked(realm, dungeon, floor, foes);
                return;
            }
        }
        dungeon.gatesOpen |= 1 << floor;
        // seit 3.3.2: Punkte für den Dungeonrang
        DungeonRanks.fallen(realm, dungeon, last);
        if (!last) {
            // der Fuß der Treppe und was darum liegt gleich (falls der Bau im Hintergrund noch nicht so weit ist), der Rest weiter dort
            dungeon.buildStart(realm, floor + 1, START_ROOMS);
            schedule(dungeon, floor + 1);
        } else {
            dungeon.bossSlain = true;
            // seit 3.2.13: bezwungen – noch zehn Minuten (bis 3.3.2 fünf), dann stürzt er ein
            DungeonCollapse.conquered(realm, dungeon);
        }
        if (dungeon.locked(floor)) {
            unlock(realm, dungeon, floor, false);
        }
        for (BlockPos pos : DungeonBuilder.gateBars(plan, dungeon.index, floor)) {
            BlockState state = realm.getBlockState(pos);
            if (!state.isAir()) {
                realm.levelEvent(2001, pos, Block.getId(state));
                realm.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        List<BlockPos> bars = DungeonBuilder.gateBars(plan, dungeon.index, floor);
        BlockPos middle = bars.isEmpty() ? DungeonRealm.cellCenter(dungeon.index, floor, 0, 0) : bars.get(bars.size() / 2);
        realm.playSound(null, middle, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5f, 0.6f);
        realm.playSound(null, middle, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5f, 0.7f);
        List<ServerPlayer> party = DungeonGroupBanes.party(realm, dungeon.index);
        for (ServerPlayer player : realm.players()) {
            if (DungeonRealm.index(player.getX()) == dungeon.index && !party.contains(player)) {
                party.add(player);
            }
        }
        Component message = last ? Component.translatable("message.kingdomsatwar.dungeon.boss_slain").withStyle(ChatFormatting.GOLD)
                : Component.translatable("message.kingdomsatwar.dungeon.guardian_slain", floor + 2).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer player : party) {
            player.sendSystemMessage(message);
            if (last) {
                io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/dungeon_boss");
            }
        }
        if (last && dungeon.has(DungeonBane.TRAITOR) && dungeon.traitor != null) {
            ServerPlayer traitor = realm.getServer().getPlayerList().getPlayer(dungeon.traitor);
            Component name = traitor != null ? traitor.getName() : Component.literal("?");
            for (ServerPlayer player : party) {
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.traitor_was", name).withStyle(ChatFormatting.DARK_RED));
            }
        }
        // seit 3.2.8: auf Manuels höchster Stufe wartet er jetzt in der Halle des Endgegners
        if (last) {
            DungeonMastery.endgame(realm, dungeon, party);
        }
        worlds.save(realm.getServer());
    }

    /** Seit 3.2.10 (Verschlossene Treppe): Fiel der letzte Gegner einer Ebene, deren Wächter schon fiel, hebt sich jetzt ihr Gitter. */
    static void recheckStairs(ServerLevel realm, Dungeon dungeon, int floor) {
        Room lair = floor >= 0 && floor < dungeon.plan().floors ? dungeon.plan().lair(floor) : null;
        if (lair != null && !dungeon.gateOpen(floor) && dungeon.populated(lair) && !guardianAlive(realm, dungeon, floor)) {
            guardianFallen(realm, of(realm.getServer()), dungeon, floor);
        }
    }

    /** Lebt der Wächter dieser Ebene noch (irgendwo im Dungeon)? */
    private static boolean guardianAlive(ServerLevel realm, Dungeon dungeon, int floor) {
        return !guardians(realm, dungeon, floor).isEmpty();
    }

    /** Die Spiegelkammer erwacht: Jedem darin treten seine Spiegelbilder aus dem Glas entgegen. */
    private static void awaken(ServerLevel realm, DungeonWorlds worlds, Dungeon dungeon, Room room, List<ServerPlayer> inside) {
        dungeon.mirrorsAwake.add(room.id);
        worlds.save(realm.getServer());
        List<Vec3> spots = DungeonFurnisher.mirrorSpots(dungeon.plan(), dungeon.index, room);
        if (spots.isEmpty()) {
            return;
        }
        int each = Math.min(3, 1 + (room.floor + 1) / 2);
        int k = 0;
        Set<Item> used = new HashSet<>();
        for (ServerPlayer player : inside) {
            List<ItemStack> items = MirrorImages.pick(player, each, used, k == 0);
            for (ItemStack item : items) {
                Vec3 at = spots.get(k++ % spots.size());
                MirrorImageEntity image = ModEntities.MIRROR_IMAGE.get().create(realm, EntitySpawnReason.EVENT);
                if (image == null) {
                    continue;
                }
                image.snapTo(at.x, at.y, at.z, realm.getRandom().nextFloat() * 360.0f, 0.0f);
                image.mirror(player, item, -1);
                image.addTag(MIRROR_TAG + room.id);
                image.addTag(DungeonFurnisher.MOB_TAG);
                image.setTarget(player);
                realm.addFreshEntity(image);
                if (!item.isEmpty()) {
                    used.add(item.getItem());
                }
                realm.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), at.x, at.y + 1.0, at.z, 24, 0.3,
                        0.6, 0.3, 0.05);
            }
        }
        BlockPos center = DungeonRealm.cellCenter(dungeon.index, room.floor, room.i0, room.j0);
        realm.playSound(null, center, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 2.0f, 0.6f);
        realm.playSound(null, center, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.0f, 1.4f);
        for (ServerPlayer player : inside) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.mirror_awake").withColor(0xC9C2F2));
        }
    }

    /** Keines der Spiegelbilder steht mehr: Der große Spiegel zerspringt, der Schatz dahinter ist frei. */
    static void shatter(ServerLevel realm, DungeonWorlds worlds, Dungeon dungeon, Room room) {
        if (dungeon.mirrorsDone.contains(room.id)) {
            return;
        }
        dungeon.mirrorsDone.add(room.id);
        for (BlockPos pos : DungeonFurnisher.mirrorDoor(dungeon.plan(), dungeon.index, room)) {
            BlockState state = realm.getBlockState(pos);
            if (!state.isAir()) {
                realm.levelEvent(2001, pos, Block.getId(state));
                realm.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockPos center = DungeonRealm.cellCenter(dungeon.index, room.floor, room.i0, room.j0);
        realm.playSound(null, center, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0f, 0.6f);
        realm.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2.0f, 1.0f);
        for (ServerPlayer player : realm.players()) {
            if (DungeonRealm.index(player.getX()) == dungeon.index && player.distanceToSqr(Vec3.atCenterOf(center)) < 30 * 30) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.mirror_shattered").withColor(0xC9C2F2));
            }
        }
        worlds.save(realm.getServer());
    }

    /** Wie viele Spiegelbilder dieser Kammer noch stehen. */
    private static int images(ServerLevel realm, Dungeon dungeon, Room room) {
        BlockPos center = DungeonRealm.cellCenter(dungeon.index, room.floor, room.i0, room.j0);
        return realm.getEntitiesOfClass(MirrorImageEntity.class, new AABB(center).inflate(48.0),
                e -> e.isAlive() && e.entityTags().contains(MIRROR_TAG + room.id)).size();
    }

    /** Ein Wächter fällt – oder ein Spiegelbild zerspringt. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity().level() instanceof ServerLevel realm) || !isRealm(realm)) {
            return;
        }
        LivingEntity dead = event.getEntity();
        DungeonWorlds worlds = of(realm.getServer());
        Dungeon dungeon = worlds.byIndex(DungeonRealm.index(dead.getX()));
        if (dungeon == null) {
            return;
        }
        if (dead.entityTags().contains(DungeonFurnisher.BOSS_TAG)) {
            guardianFallen(realm, worlds, dungeon, floorOf(dead));
            return;
        }
        if (dead instanceof MirrorImageEntity) {
            for (String tag : dead.entityTags()) {
                if (tag.startsWith(MIRROR_TAG)) {
                    int id;
                    try {
                        id = Integer.parseInt(tag.substring(MIRROR_TAG.length()));
                    } catch (NumberFormatException e) {
                        return;
                    }
                    List<Room> rooms = dungeon.plan().rooms();
                    // (das sterbende zählt schon nicht mehr als lebend)
                    if (id >= 0 && id < rooms.size() && images(realm, dungeon, rooms.get(id)) == 0) {
                        shatter(realm, worlds, dungeon, rooms.get(id));
                    }
                    return;
                }
            }
        }
    }

    // =====================================================================================
    // Bauen im Hintergrund (seit 3.2.6)
    // =====================================================================================

    /** So viele Räume einer Ebene entstehen gleich, wenn jemand ankommt (die Ankunft bzw. der Fuß der Treppe und die Nachbarn). */
    public static final int START_ROOMS = 8;
    /** So viel Zeit (Nanosekunden) bekommt das Bauen je Tick. */
    private static final long BUDGET = 12_000_000L;
    /** Was gerade gebaut wird: Nummer des Dungeons → bis zu welcher Ebene (der Reihe nach, von oben). */
    private static final Map<Integer, Integer> JOBS = new LinkedHashMap<>();

    /** Die Ebenen bis {@code floor} dieses Dungeons sollen im Hintergrund entstehen (soweit sie noch nicht stehen). */
    static void schedule(Dungeon dungeon, int floor) {
        int last = Math.min(floor, dungeon.plan().floors - 1);
        if (last >= dungeon.floorsBuilt) {
            JOBS.merge(dungeon.index, last, Math::max);
        }
    }

    /** Für Tests: Ist gerade etwas im Bau? */
    public static boolean building() {
        return !JOBS.isEmpty();
    }

    @SubscribeEvent
    static void onBuildTick(ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        DungeonWorlds worlds = of(server);
        long deadline = System.nanoTime() + BUDGET;
        // reihum: wer diesen Tick an der Reihe war, stellt sich hinten an (damit mehrere Dungeons zugleich wachsen)
        for (int index : List.copyOf(JOBS.keySet())) {
            if (System.nanoTime() >= deadline) {
                break;
            }
            Integer last = JOBS.remove(index);
            Dungeon dungeon = worlds.byIndex(index);
            ServerLevel realm = dungeon == null ? null : realm(server, dungeon.theme);
            if (last == null || realm == null || dungeon.floorsBuilt > last) {
                continue;
            }
            if (dungeon.advance(realm, dungeon.floorsBuilt, deadline)) {
                worlds.save(server);
            }
            if (dungeon.floorsBuilt <= last) {
                JOBS.put(index, Math.max(last, JOBS.getOrDefault(index, last)));
            }
        }
    }

    // =====================================================================================
    // Im Dungeon
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        DungeonWorlds worlds = null;
        Set<ServerLevel> seen = new HashSet<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            ServerLevel realm = realm(server, theme);
            // (auf dem Testserver vertritt eine Welt alle vier – sie zählt nur einmal)
            if (realm == null || !seen.add(realm) || realm.players().isEmpty() || !DungeonRealm.is(realm) && standIn == null) {
                continue;
            }
            if (worlds == null) {
                worlds = of(server);
            }
            Map<Dungeon, List<ServerPlayer>> visited = new LinkedHashMap<>();
            for (ServerPlayer player : List.copyOf(realm.players())) {
                Dungeon dungeon = worlds.at(player);
                if (dungeon == null && DungeonRealm.is(realm) && !player.isSpectator() && !player.isCreative()) {
                    // (in einem Dungeon, den es nicht mehr gibt – er wurde neu erschaffen): hinaus
                    evict(player, worlds, null);
                    continue;
                }
                if (dungeon == null || player.isSpectator()) {
                    continue;
                }
                // seit 3.2.13: in einem eingestürzten Dungeon (wer beim Einsturz abgemeldet war und jetzt zurückkommt) – begraben oder
                // draußen, wie die anderen
                if (dungeon.collapsed() && !player.isCreative()) {
                    if (player.isAlive()) {
                        DungeonCollapse.caught(realm, dungeon, player);
                    }
                    continue;
                }
                if (dungeon.outdated()) {
                    // ein Dungeon nach den alten Plänen (3.2.5): er wird beim nächsten Hineingehen neu erschaffen
                    evict(player, worlds, dungeon);
                    continue;
                }
                // wer ins Nichts fällt (unter die unterste Ebene), landet wieder in der Ankunft
                if (player.getY() < DungeonRealm.VOID_Y) {
                    Vec3 arrival = Vec3.atBottomCenterOf(DungeonBuilder.arrival(dungeon.index, dungeon.plan()));
                    player.teleport(new TeleportTransition(realm, arrival, Vec3.ZERO, 0.0f, 0.0f, TeleportTransition.DO_NOTHING));
                    player.resetFallDistance();
                    continue;
                }
                if (dungeon.plan().shape == DungeonShape.ISLANDS && !player.isCreative() && abyss(realm, dungeon, player)) {
                    continue;
                }
                if (!player.isCreative() && !dungeon.banes().isEmpty()) {
                    DungeonBane.tick(player, dungeon.banes());
                }
                wings(player, !player.isCreative());
                visited.computeIfAbsent(dungeon, d -> new ArrayList<>()).add(player);
                awakenAround(realm, worlds, dungeon, player);
                roomTick(realm, worlds, dungeon, player);
                echo(realm, dungeon, player);
            }
            for (Map.Entry<Dungeon, List<ServerPlayer>> entry : visited.entrySet()) {
                Dungeon dungeon = entry.getKey();
                for (DungeonBane bane : dungeon.banes()) {
                    if (bane.group()) {
                        List<ServerPlayer> party = DungeonGroupBanes.party(realm, dungeon.index);
                        DungeonGroupBanes.tick(realm, worlds, dungeon, bane, party);
                        DungeonGroupCurses.tick(realm, dungeon, bane, party);
                    }
                }
                lockTick(realm, worlds, dungeon);
                // seit 3.2.13: die Frist von Einsturz und Sanduhr – für den ganzen Dungeon
                DungeonCollapse.tick(realm, worlds, dungeon, entry.getValue());
            }
        }
        // wer nicht (mehr) in einem Dungeon ist, kann wieder gleiten
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isCreative() || worlds == null || worlds.at(player) == null) {
                wings(player, false);
            }
        }
    }

    /** Seit 3.2.6: Im Dungeon lassen sich keine Flügel öffnen (Elytren und alle Schwingen: das Merkmal „Gleitflug“ ist abgeschaltet). */
    public static final net.minecraft.resources.Identifier NO_WINGS = KingdomsAtWar.id("dungeon_no_wings");

    /** Schaltet das Gleiten für diesen Spieler ab ({@code banned}) oder wieder an. */
    static void wings(ServerPlayer player, boolean banned) {
        var attribute = player.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.GLIDING_FLIGHT);
        if (attribute == null) {
            return;
        }
        boolean has = attribute.hasModifier(NO_WINGS);
        if (banned && !has) {
            attribute.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(NO_WINGS, -1.0,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!banned && has) {
            attribute.removeModifier(NO_WINGS);
        }
        if (banned && player.isFallFlying()) {
            player.stopFallFlying();
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.no_wings").withColor(0xC8B8E8));
        }
    }

    /** Hinaus aus einem Dungeon, den es so nicht mehr gibt (mit allem, was man trägt). */
    private static void evict(ServerPlayer player, DungeonWorlds worlds, @Nullable Dungeon dungeon) {
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.renewed").withStyle(ChatFormatting.GOLD));
        exit(player, worlds, dungeon);
        LAST_PASS.put(player.getUUID(), player.level().getGameTime());
    }

    /**
     * Inseln im Abgrund: Wer zwischen den Inseln in die Tiefe stürzt (und nicht in einem Raum der Ebene darunter landet), den speit
     * der Abgrund am Eingang seiner Ebene wieder aus – verletzt. Gibt zurück, ob das geschah.
     */
    private static boolean abyss(ServerLevel realm, Dungeon dungeon, ServerPlayer player) {
        if (player.onGround() || player.getDeltaMovement().y > -0.4) {
            return false;
        }
        DungeonPlan plan = dungeon.plan();
        int below = DungeonRealm.floorOf(player.getY());
        if (below <= 0 || below > plan.floors) {
            return false;
        }
        Room room = DungeonRealm.room(plan, dungeon.index, player.getX(), player.getY(), player.getZ());
        if (room != null && below < dungeon.floorsBuilt && player.getY() < DungeonRealm.floorY(room.floor) + room.height) {
            return false;
        }
        int from = below - 1;
        Room entry = plan.entry(from);
        if (entry == null) {
            return false;
        }
        // (oben in die Ankunft, sonst neben die Wendeltreppe am Fuß der Treppe)
        BlockPos back = from == 0 ? DungeonBuilder.arrival(dungeon.index, plan)
                : DungeonRealm.cellCenter(dungeon.index, from, entry.i0, entry.j0).offset(0, 0, 2);
        player.teleport(new TeleportTransition(realm, Vec3.atBottomCenterOf(back), Vec3.ZERO, player.getYRot(), 0.0f,
                TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        player.hurtServer(realm, realm.damageSources().fall(), 6.0f);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.abyss").withColor(0xC8B8E8));
        realm.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.4f, 1.6f);
        return true;
    }

    /** Die Gegner der Räume um den Spieler erwachen (auf seiner Ebene, bis zu zwei Felder weit) – erst jetzt erscheinen sie. */
    private static void awakenAround(ServerLevel realm, DungeonWorlds worlds, Dungeon dungeon, ServerPlayer player) {
        if (player.isCreative()) {
            return;
        }
        DungeonPlan plan = dungeon.plan();
        int floor = DungeonRealm.floorOf(player.getY() + 0.1);
        int[] cell = DungeonRealm.cell(dungeon.index, player.getX(), player.getZ());
        if (floor < 0 || cell == null || floor >= plan.floors) {
            return;
        }
        boolean any = false;
        for (int di = -2; di <= 2; di++) {
            for (int dj = -2; dj <= 2; dj++) {
                Room room = plan.roomAt(floor, cell[0] + di, cell[1] + dj);
                if (room != null && dungeon.built(room) && !dungeon.populated(room)) {
                    dungeon.populate(realm, room);
                    any = true;
                }
            }
        }
        if (any) {
            worlds.save(realm.getServer());
        }
    }

    // =====================================================================================
    // Eingesperrt bei den Wächtern (seit 3.2.6)
    // =====================================================================================

    /**
     * Wer die Halle eines Wächters betritt, hinter dem fällt das Fallgitter: Raus geht es erst, wenn der Wächter fällt – oder wenn
     * niemand mehr in der Halle lebt (dann hebt es sich wieder, und der Wächter erholt sich).
     */
    private static void lockTick(ServerLevel realm, DungeonWorlds worlds, Dungeon dungeon) {
        DungeonPlan plan = dungeon.plan();
        for (int floor = 0; floor < Math.min(dungeon.floorsBuilt + 1, plan.floors); floor++) {
            Room lair = plan.lair(floor);
            if (lair == null || !dungeon.built(lair)) {
                continue;
            }
            if (dungeon.gateOpen(floor)) {
                if (dungeon.locked(floor)) {
                    unlock(realm, dungeon, floor, false);
                    worlds.save(realm.getServer());
                }
                continue;
            }
            if ((dungeon.progress.heal & (1 << floor)) != 0) {
                heal(realm, dungeon, floor);
            }
            boolean inside = false;
            for (ServerPlayer player : realm.players()) {
                if (player.isSpectator() || player.isCreative() || !player.isAlive()) {
                    continue;
                }
                if (DungeonRealm.room(plan, dungeon.index, player.getX(), player.getY() + 0.1, player.getZ()) == lair) {
                    inside = true;
                    break;
                }
            }
            boolean locked = dungeon.locked(floor);
            if (inside && !locked && guardianAlive(realm, dungeon, floor)) {
                lock(realm, dungeon, floor);
                worlds.save(realm.getServer());
            } else if (!inside && locked) {
                unlock(realm, dungeon, floor, true);
                worlds.save(realm.getServer());
            } else if (locked) {
                // seit 3.3.2: hinein kommt man immer – nur nicht hinaus
                admit(realm, dungeon, floor, lair);
            }
        }
    }

    /**
     * Seit 3.3.2 sperrt das Fallgitter nur in eine Richtung: Wer draußen dicht davor steht (wer zu spät kommt, wer am Schrein
     * wiederbelebt wurde), den lässt es durch – anderthalb Schritte in die Halle. Hinaus geht es erst, wenn der Wächter fällt.
     */
    static void admit(ServerLevel realm, Dungeon dungeon, int floor, Room lair) {
        List<BlockPos> bars = DungeonBuilder.bossDoorBars(dungeon.plan(), dungeon.index, floor);
        if (bars.isEmpty()) {
            return;
        }
        int y0 = DungeonRealm.floorY(floor);
        BlockPos middle = bars.get(bars.size() / 2);
        // (das Gitter steht quer zur x- oder zur z-Achse; die Halle liegt auf einer Seite davon)
        boolean crossX = bars.getFirst().getX() == bars.getLast().getX();
        Direction in = null;
        for (Direction d : crossX ? new Direction[] {Direction.EAST, Direction.WEST} : new Direction[] {Direction.SOUTH, Direction.NORTH}) {
            BlockPos probe = middle.relative(d, 2);
            if (DungeonRealm.room(dungeon.plan(), dungeon.index, probe.getX() + 0.5, y0 + 0.1, probe.getZ() + 0.5) == lair) {
                in = d;
                break;
            }
        }
        if (in == null) {
            return;
        }
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (BlockPos bar : bars) {
            int along = crossX ? bar.getZ() : bar.getX();
            lo = Math.min(lo, along);
            hi = Math.max(hi, along);
        }
        double plate = (crossX ? middle.getX() : middle.getZ()) + 0.5;
        int sign = crossX ? in.getStepX() : in.getStepZ();
        for (ServerPlayer player : List.copyOf(realm.players())) {
            if (player.isSpectator() || !player.isAlive()) {
                continue;
            }
            double depth = ((crossX ? player.getX() : player.getZ()) - plate) * sign;
            double along = crossX ? player.getZ() : player.getX();
            if (depth >= 0.0 || depth < -1.7 || along < lo - 0.2 || along > hi + 1.2 || Math.abs(player.getY() - y0) > 1.2) {
                continue;
            }
            double cross = plate + sign * 1.5;
            double mid = (lo + hi + 1) / 2.0;
            Vec3 to = crossX ? new Vec3(cross, y0, mid) : new Vec3(mid, y0, cross);
            player.teleport(new TeleportTransition(realm, to, Vec3.ZERO, in.toYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
            player.resetFallDistance();
            realm.playSound(null, BlockPos.containing(to), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.2f, 0.7f);
            realm.sendParticles(ParticleTypes.CRIT, to.x, to.y + 1.0, to.z, 12, 0.4, 0.6, 0.4, 0.05);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.admitted").withStyle(ChatFormatting.RED));
        }
    }

    /** Das Fallgitter fällt (wenn niemand im Tor steht – sonst beim nächsten Blick). */
    private static void lock(ServerLevel realm, Dungeon dungeon, int floor) {
        List<BlockPos> bars = DungeonBuilder.bossDoorBars(dungeon.plan(), dungeon.index, floor);
        if (bars.isEmpty()) {
            return;
        }
        for (BlockPos pos : bars) {
            if (!realm.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, new AABB(pos)).isEmpty()) {
                return;
            }
        }
        for (BlockPos pos : bars) {
            if (realm.getBlockState(pos).isAir()) {
                realm.setBlock(pos, Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        dungeon.progress.locked |= 1 << floor;
        BlockPos middle = bars.get(bars.size() / 2);
        realm.playSound(null, middle, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2.0f, 0.5f);
        realm.playSound(null, middle, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 2.0f, 0.6f);
        realm.sendParticles(ParticleTypes.CRIT, middle.getX() + 0.5, middle.getY() + 1.0, middle.getZ() + 0.5, 20, 1.0, 1.2, 1.0, 0.05);
        for (ServerPlayer player : realm.players()) {
            if (player.distanceToSqr(Vec3.atCenterOf(middle)) < 40 * 40) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.locked_in").withStyle(ChatFormatting.RED));
            }
        }
        // die Ebene darunter entsteht schon jetzt im Hintergrund
        schedule(dungeon, floor + 1);
    }

    /** Das Fallgitter hebt sich; {@code reset}: weil niemand mehr in der Halle lebt – der Wächter erholt sich. */
    private static void unlock(ServerLevel realm, Dungeon dungeon, int floor, boolean reset) {
        List<BlockPos> bars = DungeonBuilder.bossDoorBars(dungeon.plan(), dungeon.index, floor);
        for (BlockPos pos : bars) {
            if (realm.getBlockState(pos).is(Blocks.IRON_BARS)) {
                realm.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        dungeon.progress.locked &= ~(1 << floor);
        if (!bars.isEmpty()) {
            realm.playSound(null, bars.get(bars.size() / 2), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5f, 0.6f);
        }
        if (reset) {
            // (seit 3.2.7 gemerkt: Sind alle fort – gestorben oder weit weg –, ist die Halle oft schon nicht mehr geladen; dann erholt sich
            // der Wächter, sobald sie es wieder ist, und noch bevor ihn jemand wieder angreifen kann)
            dungeon.progress.heal |= 1 << floor;
            heal(realm, dungeon, floor);
        }
    }

    /** Der Wächter dieser Ebene erholt sich ganz (wenn er gerade geladen ist; dann ist es erledigt). */
    private static void heal(ServerLevel realm, Dungeon dungeon, int floor) {
        // (ein Mini-Boss schläft danach von selbst wieder ein, wenn niemand mehr da ist)
        List<LivingEntity> found = guardians(realm, dungeon, floor);
        for (LivingEntity guardian : found) {
            guardian.setHealth(guardian.getMaxHealth());
            if (guardian instanceof net.minecraft.world.entity.Mob mob) {
                mob.setTarget(null);
            }
        }
        if (!found.isEmpty()) {
            dungeon.progress.heal &= ~(1 << floor);
        }
    }

    /** Die lebenden Wächter (oder der Endgegner) dieser Ebene. */
    private static List<LivingEntity> guardians(ServerLevel realm, Dungeon dungeon, int floor) {
        BlockPos corner = DungeonRealm.corner(dungeon.index);
        int size = DungeonPlan.MAX_GRID * DungeonRealm.CELL;
        AABB box = new AABB(corner.getX() - 8, DungeonRealm.VOID_Y - 10, corner.getZ() - 8, corner.getX() + size + 8, DungeonRealm.TOP_Y + 30,
                corner.getZ() + size + 8);
        String tag = DungeonFurnisher.FLOOR_TAG + floor;
        return realm.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e.entityTags().contains(DungeonFurnisher.BOSS_TAG)
                && e.entityTags().contains(tag));
    }

    /** Sagt dem Spieler alle zwei Sekunden, wo der Wächter seiner Ebene wartet: Er hört ihn durch die Wände atmen (seit 2.0). */
    private static void echo(ServerLevel realm, Dungeon dungeon, ServerPlayer player) {
        if (realm.getGameTime() % 40 >= 10) {
            return;
        }
        Vec3 at = waiting(realm, dungeon, DungeonRealm.floorOf(player.getY() + 0.1));
        if (at != null) {
            io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player, new io.github.sirschrolli.kingdomsatwar.network.DungeonEchoPayload(at.x, at.y, at.z));
        }
    }

    /** Wo der Wächter dieser Ebene wartet ({@code null}: Er ist besiegt, kämpft schon, oder es gibt keinen). */
    public static @Nullable Vec3 waiting(ServerLevel realm, Dungeon dungeon, int floor) {
        Room lair = floor < 0 || dungeon.gateOpen(floor) ? null : dungeon.plan().lair(floor);
        if (lair == null) {
            return null;
        }
        if (!dungeon.populated(lair)) {
            // Erschienen ist er noch nicht, aber dort drin wartet er: mitten in seiner Halle
            BlockPos corner = DungeonRealm.corner(dungeon.index);
            return new Vec3(corner.getX() + (lair.i0 + lair.i1 + 1) * DungeonRealm.CELL / 2.0, DungeonRealm.floorY(floor) + 1.6,
                    corner.getZ() + (lair.j0 + lair.j1 + 1) * DungeonRealm.CELL / 2.0);
        }
        Vec3 at = null;
        for (LivingEntity one : guardians(realm, dungeon, floor)) {
            if (one instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() != null) {
                return null;
            }
            at = at == null ? one.getEyePosition() : at;
        }
        return at;
    }

    /** Was der Raum tut, in dem der Spieler steht: Spiegelkammern erwachen; ein verschwundener Wächter öffnet sein Gitter doch. */
    private static void roomTick(ServerLevel realm, DungeonWorlds worlds, Dungeon dungeon, ServerPlayer player) {
        if (player.isCreative()) {
            return;
        }
        DungeonPlan plan = dungeon.plan();
        Room room = DungeonRealm.room(plan, dungeon.index, player.getX(), player.getY() + 0.1, player.getZ());
        if (room == null) {
            return;
        }
        if (room.kind == Kind.MIRROR) {
            if (!dungeon.mirrorAwake(room.id)) {
                List<ServerPlayer> inside = new ArrayList<>();
                for (ServerPlayer other : realm.players()) {
                    Room there = DungeonRealm.room(plan, dungeon.index, other.getX(), other.getY() + 0.1, other.getZ());
                    if (there == room && !other.isCreative() && !other.isSpectator()) {
                        inside.add(other);
                    }
                }
                awaken(realm, worlds, dungeon, room, inside);
            } else if (!dungeon.mirrorDone(room.id) && images(realm, dungeon, room) == 0) {
                shatter(realm, worlds, dungeon, room);
            }
        } else if ((room.kind == Kind.LAIR || room.kind == Kind.BOSS) && !dungeon.gateOpen(room.floor) && realm.getGameTime() % 40 < 10
                && dungeon.populated(room) && !guardianAlive(realm, dungeon, room.floor)) {
            guardianFallen(realm, worlds, dungeon, room.floor);
        }
    }

    /** Im Dungeon trägt kein Sprung – sonst ginge es mit Enderperle oder Chorusfrucht an Fallen und Gittern vorbei. */
    @SubscribeEvent
    static void onPearl(EntityTeleportEvent.EnderPearl event) {
        if (isRealm(event.getPlayer().level()) && !event.getPlayer().isCreative()) {
            event.setCanceled(true);
            event.getPlayer().sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.no_leap").withColor(0xC8B8E8));
        }
    }

    @SubscribeEvent
    static void onChorus(EntityTeleportEvent.ItemConsumption event) {
        if (event.getEntity() instanceof ServerPlayer player && isRealm(player.level()) && !player.isCreative()) {
            event.setCanceled(true);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.no_leap").withColor(0xC8B8E8));
        }
    }
}
