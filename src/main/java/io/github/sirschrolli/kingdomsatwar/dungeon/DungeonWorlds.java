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
                Return.CODEC.listOf().optionalFieldOf("returns", List.of()).forGetter(d -> List.copyOf(d.returns))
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

        Dungeon(int index, long seed, DungeonTheme theme, ResourceKey<Level> gateLevel, BlockPos gate, int floorsBuilt, String bane,
                boolean bossSlain, int gatesOpen, List<Integer> mirrorsAwake, List<Integer> mirrorsDone, Optional<UUID> traitor,
                List<Return> returns) {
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

        /** Baut die Ebenen bis einschließlich {@code floor}, soweit sie noch fehlen. */
        void ensureFloor(ServerLevel realm, int floor) {
            DungeonPlan plan = this.plan();
            while (this.floorsBuilt <= floor && this.floorsBuilt < plan.floors) {
                DungeonBuilder.buildFloor(realm, this.theme, this.index, this.seed, DungeonBane.byId(this.bane), this.floorsBuilt);
                this.floorsBuilt++;
            }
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
            Codec.INT.optionalFieldOf("next", 0).forGetter(w -> w.next)
    ).apply(instance, DungeonWorlds::new));

    private final List<Dungeon> dungeons = new ArrayList<>();
    private int next;
    /** Wann jemand zuletzt durch einen Schlund ging (damit er nicht gleich wieder hindurchfällt). */
    private static final Map<UUID, Long> LAST_PASS = new HashMap<>();
    /** So nah muss ein Schlund an dem eines Dungeons sein, um derselbe zu sein (ein Schlund ist mehrere Blöcke breit). */
    private static final int SAME_GATE = 6;
    /** Woran man die Spiegelbilder einer Spiegelkammer erkennt: {@code kaw_dungeon_mirror_<Raum>}. */
    static final String MIRROR_TAG = "kaw_dungeon_mirror_";

    public DungeonWorlds() {
        this(List.of(), 0);
    }

    private DungeonWorlds(List<Dungeon> dungeons, int next) {
        this.dungeons.addAll(dungeons);
        this.next = next;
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
        this.dungeons.removeIf(d -> d.index == index);
        Dungeon dungeon = new Dungeon(index, seed, theme, level, gate, 0, bane.id(), false, 0, List.of(), List.of(), Optional.empty(), List.of());
        this.dungeons.add(dungeon);
        this.next = Math.max(this.next, index + 1);
        return dungeon;
    }

    /** Baut die Ebenen dieses Dungeons bis einschließlich {@code floor} (für Vorführungen und Tests). */
    public static void build(ServerLevel realm, Dungeon dungeon, int floor) {
        dungeon.ensureFloor(realm, floor);
    }

    /** Ein neuer Dungeon; {@code group}: spielen gerade mehrere (dann kommen auch die Flüche für Gruppen in Frage). */
    public Dungeon create(ResourceKey<Level> level, BlockPos gate, DungeonTheme theme, long seed, boolean group) {
        Dungeon dungeon = new Dungeon(this.next++, seed, theme, level, gate, 0, DungeonBane.roll(seed, group).id(), false, 0, List.of(), List.of(),
                Optional.empty(), List.of());
        this.dungeons.add(dungeon);
        return dungeon;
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
        if (dungeon == null) {
            long seed = from.getSeed() ^ gate.asLong() * 0x9E3779B97F4A7C15L ^ from.dimension().identifier().hashCode() ^ 0xD06E0FL;
            dungeon = worlds.create(from.dimension(), gate, theme, seed, server.getPlayerCount() > 1);
        }
        ServerLevel realm = realm(server, dungeon.theme);
        if (realm == null) {
            return;
        }
        dungeon.ensureFloor(realm, 0);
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
        Vec3 arrival = Vec3.atBottomCenterOf(DungeonBuilder.arrival(dungeon.index, dungeon.plan()));
        player.teleport(new TeleportTransition(realm, arrival, Vec3.ZERO, 0.0f, 0.0f, TeleportTransition.DO_NOTHING));
        realm.playSound(null, BlockPos.containing(arrival), SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 1.2f, 0.7f);
        realm.sendParticles(ParticleTypes.REVERSE_PORTAL, arrival.x, arrival.y + 1.0, arrival.z, 40, 0.4, 0.8, 0.4, 0.05);
        DungeonBane bane = DungeonBane.byId(dungeon.bane);
        announce(player, dungeon, bane);
        if (bane != null) {
            bane.enter(player);
        }
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/dungeon");
    }

    /**
     * Der große Titel beim Hineingehen: der Name des Dungeons, darunter nur eine Ahnung – welcher Fluch oder Segen über ihm liegt, verrät
     * niemand; das muss man selbst herausfinden.
     */
    private static void announce(ServerPlayer player, Dungeon dungeon, @Nullable DungeonBane bane) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(15, 80, 25));
        player.connection.send(new ClientboundSetTitleTextPacket(DungeonNames.name(dungeon.theme, dungeon.seed).copy().withStyle(ChatFormatting.GOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(bane != null
                ? Component.translatable("title.kingdomsatwar.dungeon.something").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
                : Component.empty()));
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
        DungeonBane bane = dungeon != null ? DungeonBane.byId(dungeon.bane) : null;
        if (!player.isCreative() && dungeon != null && bane == DungeonBane.NO_RETURN && !dungeon.bossSlain) {
            refuse(player, Component.translatable("message.kingdomsatwar.dungeon.no_return"));
            return;
        }
        if (!player.isCreative() && dungeon != null && bane == DungeonBane.ONLY_TOGETHER && player.level() instanceof ServerLevel realm) {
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
                        exit(other, worlds, dungeon, bane);
                    }
                }
            }
        }
        exit(player, worlds, dungeon, bane);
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
        DungeonBane bane = dungeon != null ? DungeonBane.byId(dungeon.bane) : null;
        exit(player, worlds, dungeon, bane);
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

    private static void exit(ServerPlayer player, DungeonWorlds worlds, @Nullable Dungeon dungeon, @Nullable DungeonBane bane) {
        MinecraftServer server = player.level().getServer();
        Return back = dungeon != null ? dungeon.returnOf(player.getUUID()) : null;
        ServerLevel destination = back != null ? server.getLevel(back.level()) : null;
        if (bane != null) {
            bane.leave(player);
        }
        if (DungeonLoot.claim(player)) {
            io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/dungeon_loot");
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.3f, 1.6f);
        if (back != null && destination != null) {
            player.teleport(new TeleportTransition(destination, back.pos(), Vec3.ZERO, back.yaw(), 0.0f, TeleportTransition.DO_NOTHING));
        } else {
            player.teleport(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
        }
        if (dungeon != null) {
            dungeon.returns.removeIf(r -> r.player().equals(player.getUUID()));
            worlds.save(server);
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
        dungeon.gatesOpen |= 1 << floor;
        if (!last) {
            dungeon.ensureFloor(realm, floor + 1);
        } else {
            dungeon.bossSlain = true;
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
        if (last && DungeonBane.byId(dungeon.bane) == DungeonBane.TRAITOR && dungeon.traitor != null) {
            ServerPlayer traitor = realm.getServer().getPlayerList().getPlayer(dungeon.traitor);
            Component name = traitor != null ? traitor.getName() : Component.literal("?");
            for (ServerPlayer player : party) {
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.traitor_was", name).withStyle(ChatFormatting.DARK_RED));
            }
        }
        worlds.save(realm.getServer());
    }

    /** Lebt der Wächter dieser Ebene noch (irgendwo im Dungeon)? */
    private static boolean guardianAlive(ServerLevel realm, Dungeon dungeon, int floor) {
        BlockPos corner = DungeonRealm.corner(dungeon.index);
        int size = DungeonPlan.MAX_GRID * DungeonRealm.CELL;
        AABB box = new AABB(corner.getX() - 8, DungeonRealm.VOID_Y - 10, corner.getZ() - 8, corner.getX() + size + 8, DungeonRealm.TOP_Y + 20,
                corner.getZ() + size + 8);
        String tag = DungeonFurnisher.FLOOR_TAG + floor;
        return !realm.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e.entityTags().contains(DungeonFurnisher.BOSS_TAG)
                && e.entityTags().contains(tag)).isEmpty();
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
                if (dungeon == null || player.isSpectator()) {
                    continue;
                }
                // wer ins Nichts fällt (unter die unterste Ebene), landet wieder in der Ankunft
                if (player.getY() < DungeonRealm.VOID_Y) {
                    Vec3 arrival = Vec3.atBottomCenterOf(DungeonBuilder.arrival(dungeon.index, dungeon.plan()));
                    player.teleport(new TeleportTransition(realm, arrival, Vec3.ZERO, 0.0f, 0.0f, TeleportTransition.DO_NOTHING));
                    player.resetFallDistance();
                    continue;
                }
                DungeonBane bane = DungeonBane.byId(dungeon.bane);
                if (bane != null && !player.isCreative()) {
                    bane.tick(player);
                }
                if (player.isFallFlying() && !player.isCreative()) {
                    player.stopFallFlying();
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.no_wings").withColor(0xC8B8E8));
                }
                visited.computeIfAbsent(dungeon, d -> new ArrayList<>()).add(player);
                roomTick(realm, worlds, dungeon, player);
            }
            for (Map.Entry<Dungeon, List<ServerPlayer>> entry : visited.entrySet()) {
                Dungeon dungeon = entry.getKey();
                DungeonBane bane = DungeonBane.byId(dungeon.bane);
                if (bane != null && bane.group()) {
                    DungeonGroupBanes.tick(realm, worlds, dungeon, bane, DungeonGroupBanes.party(realm, dungeon.index));
                }
            }
        }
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
                && !guardianAlive(realm, dungeon, room.floor)) {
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
