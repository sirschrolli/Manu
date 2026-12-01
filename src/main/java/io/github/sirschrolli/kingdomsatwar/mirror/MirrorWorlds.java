package io.github.sirschrolli.kingdomsatwar.mirror;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.block.mirror.MirrorBlock;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Spiegelinseln (seit 3.2.2; Anhang an der Oberwelt, damit sie einen Neustart überstehen): Für jeden alten Spiegel entsteht beim
 * ersten Hindurchgehen eine eigene schwebende Insel ({@link MirrorHall}) im Spiegelreich ({@link MirrorRealm}), immer wieder dieselbe
 * für diesen Spiegel. Wer eine ihrer Kammern betritt, dem treten seine Spiegelbilder aus der Wand ({@link MirrorImageEntity}); stehen
 * keine mehr, zerspringt das Spiegeltor des Schatzhauses. Wer den Schatz gehoben hat und durch einen Rückspiegel heimkehrt, hinter dem
 * zerspringt der alte Spiegel – jeder Spiegel öffnet sich nur einmal.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class MirrorWorlds {
    /** Wohin ein Spieler zurückkehrt (vor den Spiegel, durch den er kam). */
    public record Return(UUID player, ResourceKey<Level> level, Vec3 pos, float yaw) {
        static final Codec<Return> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(Return::player),
                Level.RESOURCE_KEY_CODEC.fieldOf("level").forGetter(Return::level),
                Vec3.CODEC.fieldOf("pos").forGetter(Return::pos),
                Codec.FLOAT.optionalFieldOf("yaw", 0.0f).forGetter(Return::yaw)
        ).apply(instance, Return::new));
    }

    /** Eine Spiegelinsel (der Name stammt noch aus der Zeit, als sie ein Saal war). */
    public static final class Hall {
        static final Codec<Hall> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("index").forGetter(h -> h.index),
                Codec.LONG.fieldOf("seed").forGetter(h -> h.seed),
                Level.RESOURCE_KEY_CODEC.fieldOf("mirror_level").forGetter(h -> h.mirrorLevel),
                BlockPos.CODEC.fieldOf("mirror").forGetter(h -> h.mirror),
                Codec.BOOL.optionalFieldOf("built", false).forGetter(h -> h.built),
                Codec.INT.optionalFieldOf("chambers", 0).forGetter(h -> h.chambers),
                UUIDUtil.CODEC.listOf().optionalFieldOf("images", List.of()).forGetter(h -> List.copyOf(h.images)),
                Codec.BOOL.optionalFieldOf("open", false).forGetter(h -> h.open),
                Codec.BOOL.optionalFieldOf("looted", false).forGetter(h -> h.looted),
                Return.CODEC.listOf().optionalFieldOf("returns", List.of()).forGetter(h -> List.copyOf(h.returns))
        ).apply(instance, Hall::new));

        private final int index;
        private final long seed;
        private final ResourceKey<Level> mirrorLevel;
        private final BlockPos mirror;
        private boolean built;
        /** Die Kammern, deren Spiegelbilder schon heraustraten (Bits von {@link MirrorHall.Room}). */
        private int chambers;
        /** Die Spiegelbilder, die noch stehen. */
        private final List<UUID> images = new ArrayList<>();
        /** Ist das Spiegeltor zersprungen? */
        private boolean open;
        /** Hat jemand die Schatztruhe geöffnet? */
        private boolean looted;
        private final List<Return> returns = new ArrayList<>();

        Hall(int index, long seed, ResourceKey<Level> mirrorLevel, BlockPos mirror, boolean built, int chambers, List<UUID> images, boolean open,
                boolean looted, List<Return> returns) {
            this.index = index;
            this.seed = seed;
            this.mirrorLevel = mirrorLevel;
            this.mirror = mirror.immutable();
            this.built = built;
            this.chambers = chambers;
            this.images.addAll(images);
            this.open = open;
            this.looted = looted;
            this.returns.addAll(returns);
        }

        public int index() {
            return this.index;
        }

        public long seed() {
            return this.seed;
        }

        public ResourceKey<Level> mirrorLevel() {
            return this.mirrorLevel;
        }

        public BlockPos mirror() {
            return this.mirror;
        }

        public boolean built() {
            return this.built;
        }

        public int chambers() {
            return this.chambers;
        }

        public List<UUID> images() {
            return List.copyOf(this.images);
        }

        public boolean open() {
            return this.open;
        }

        public boolean looted() {
            return this.looted;
        }

        /** Die Mitte des Saals im Spiegelreich. */
        public BlockPos center() {
            return MirrorRealm.center(this.index);
        }

        void remember(Return back) {
            this.returns.removeIf(r -> r.player().equals(back.player()));
            this.returns.add(back);
        }

        @Nullable Return returnOf(UUID player) {
            for (Return r : this.returns) {
                if (r.player().equals(player)) {
                    return r;
                }
            }
            return null;
        }
    }

    public static final Codec<MirrorWorlds> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Hall.CODEC.listOf().optionalFieldOf("halls", List.of()).forGetter(w -> List.copyOf(w.halls)),
            Codec.INT.optionalFieldOf("next", 0).forGetter(w -> w.next)
    ).apply(instance, MirrorWorlds::new));

    private final List<Hall> halls = new ArrayList<>();
    private int next;

    public MirrorWorlds() {
        this(List.of(), 0);
    }

    private MirrorWorlds(List<Hall> halls, int next) {
        this.halls.addAll(halls);
        this.next = next;
    }

    public static MirrorWorlds of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.MIRROR_WORLDS);
    }

    /**
     * Nur für die Tests (der Testserver lädt allein die Grunddimensionen): eine Welt, die das Spiegelreich vertritt – die Säle stehen
     * dann dort hoch oben, und es zählen nur Spieler, die durch einen Spiegel kamen.
     */
    private static @Nullable ResourceKey<Level> standIn;

    public static void standIn(@Nullable ResourceKey<Level> level) {
        standIn = level;
    }

    /** Das Spiegelreich (oder auf dem Testserver sein Vertreter). */
    public static @Nullable ServerLevel realm(MinecraftServer server) {
        ServerLevel realm = server.getLevel(MirrorRealm.LEVEL);
        return realm != null || standIn == null ? realm : server.getLevel(standIn);
    }

    /** Ist diese Welt das Spiegelreich (oder auf dem Testserver sein Vertreter)? */
    public static boolean isRealm(Level level) {
        if (MirrorRealm.is(level)) {
            return true;
        }
        MinecraftServer server = level.getServer();
        return standIn != null && level.dimension() == standIn && server != null && server.getLevel(MirrorRealm.LEVEL) == null;
    }

    public void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.MIRROR_WORLDS, this);
    }

    /** Der Saal hinter diesem Spiegel (untere Hälfte) – oder keiner, wenn noch niemand hindurchging. */
    public @Nullable Hall byMirror(ResourceKey<Level> level, BlockPos mirror) {
        for (Hall hall : this.halls) {
            if (hall.mirrorLevel.equals(level) && hall.mirror.equals(mirror)) {
                return hall;
            }
        }
        return null;
    }

    /** Der Saal mit dieser Nummer. */
    public @Nullable Hall byIndex(int index) {
        for (Hall hall : this.halls) {
            if (hall.index == index) {
                return hall;
            }
        }
        return null;
    }

    public List<Hall> halls() {
        return List.copyOf(this.halls);
    }

    Hall create(ResourceKey<Level> level, BlockPos mirror, long seed) {
        Hall hall = new Hall(this.next++, seed, level, mirror, false, 0, List.of(), false, false, List.of());
        this.halls.add(hall);
        return hall;
    }

    // =====================================================================================
    // Hinein und hinaus
    // =====================================================================================

    /** Durch den alten Spiegel (untere Hälfte bei {@code mirror}) in sein Reich – beim ersten Mal wird der Saal gebaut. */
    public static void enter(ServerPlayer player, ServerLevel from, BlockPos mirror) {
        MinecraftServer server = from.getServer();
        ServerLevel realm = realm(server);
        if (realm == null) {
            return;
        }
        MirrorWorlds worlds = of(server);
        Hall hall = worlds.byMirror(from.dimension(), mirror);
        if (hall == null) {
            long seed = from.getSeed() ^ mirror.asLong() * 0x9E3779B97F4A7C15L ^ from.dimension().identifier().hashCode();
            hall = worlds.create(from.dimension(), mirror, seed);
        }
        if (!hall.built) {
            build(realm, hall);
            hall.built = true;
        }
        BlockState state = from.getBlockState(mirror);
        Direction facing = state.getBlock() instanceof MirrorBlock ? state.getValue(MirrorBlock.FACING) : Direction.SOUTH;
        Vec3 back = Vec3.atBottomCenterOf(mirror.relative(facing, 2));
        hall.remember(new Return(player.getUUID(), from.dimension(), back, facing.getOpposite().toYRot()));
        worlds.save(server);
        from.playSound(null, mirror, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2f, 0.7f);
        from.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(1.0), player.getZ(), 24, 0.3, 0.6, 0.3, 0.05);
        Vec3 arrival = Vec3.atBottomCenterOf(hall.center().offset(MirrorHall.ARRIVAL));
        player.teleport(new TeleportTransition(realm, arrival, Vec3.ZERO, 180.0f, 0.0f, TeleportTransition.DO_NOTHING));
        realm.playSound(null, BlockPos.containing(arrival), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 0.6f);
        player.sendOverlayMessage(Component.translatable(hall.looted ? "message.kingdomsatwar.mirror.again" : "message.kingdomsatwar.mirror.enter")
                .withColor(0xD9D4FF));
    }

    /**
     * Durch den Rückspiegel heim – dorthin, woher man kam (sonst zum eigenen Bett oder zum Weltspawn). Ist der Schatz gehoben, zerspringt
     * hinter einem der alte Spiegel.
     */
    public static void leave(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        MirrorWorlds worlds = of(server);
        boolean inRealm = isRealm(player.level());
        Hall hall = inRealm ? worlds.byIndex(MirrorRealm.index(player.getX())) : null;
        Return back = hall != null ? hall.returnOf(player.getUUID()) : null;
        ServerLevel destination = back != null ? server.getLevel(back.level()) : null;
        if (back == null && !MirrorRealm.is(player.level())) {
            return;
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.2f);
        if (back != null && destination != null) {
            player.teleport(new TeleportTransition(destination, back.pos(), Vec3.ZERO, back.yaw(), 0.0f, TeleportTransition.DO_NOTHING));
        } else {
            player.teleport(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
        }
        if (hall != null) {
            hall.returns.removeIf(r -> r.player().equals(player.getUUID()));
            worlds.save(server);
        }
        if (hall != null && hall.looted) {
            ServerLevel mirrorLevel = server.getLevel(hall.mirrorLevel);
            if (mirrorLevel != null) {
                MirrorBlock.crack(mirrorLevel, hall.mirror);
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mirror.shattered").withColor(0xB8B2D8));
            }
        }
    }

    /** Baut den Saal (samt Insel) an seinem Platz im Spiegelreich. */
    static void build(ServerLevel realm, Hall hall) {
        BlockPos center = hall.center();
        int r = MirrorHall.REACH;
        for (int cx = (center.getX() - r) >> 4; cx <= (center.getX() + r) >> 4; cx++) {
            for (int cz = (center.getZ() - r) >> 4; cz <= (center.getZ() + r) >> 4; cz++) {
                realm.getChunk(cx, cz);
            }
        }
        BoundingBox box = new BoundingBox(center.getX() - r, realm.getMinY() + 1, center.getZ() - r, center.getX() + r, realm.getMaxY() - 1,
                center.getZ() + r);
        long started = System.currentTimeMillis();
        VillageBuilder builder = new VillageBuilder(realm, box, center, Rotation.NONE, hall.seed);
        MirrorHall.build(builder, hall.seed);
        int trees = MirrorHall.grow(realm, builder, hall.seed);
        builder.finish();
        KingdomsAtWar.LOGGER.info("Spiegelinsel {} bei {} entstanden ({} Bäume, {} ms)", hall.index, center.toShortString(), trees,
                System.currentTimeMillis() - started);
    }

    // =====================================================================================
    // Kammern, Spiegelbilder, Spiegeltor, Schatz
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        ServerLevel realm = realm(server);
        if (realm == null || realm.players().isEmpty()) {
            return;
        }
        boolean standingIn = !MirrorRealm.is(realm);
        MirrorWorlds worlds = of(server);
        boolean dirty = false;
        Set<Hall> visited = new HashSet<>();
        for (ServerPlayer player : List.copyOf(realm.players())) {
            Hall hall = worlds.byIndex(MirrorRealm.index(player.getX()));
            if (hall == null || player.isSpectator() || standingIn && hall.returnOf(player.getUUID()) == null) {
                continue;
            }
            visited.add(hall);
            BlockPos center = hall.center();
            // der Sturz ins Nichts (unter der Insel hindurch): das Glas fängt ihn auf und setzt ihn auf den Ankunftsplatz
            if (player.getY() < MirrorRealm.FLOOR_Y - 45) {
                Vec3 arrival = Vec3.atBottomCenterOf(center.offset(MirrorHall.ARRIVAL));
                player.teleport(new TeleportTransition(realm, arrival, Vec3.ZERO, 180.0f, 0.0f, TeleportTransition.DO_NOTHING));
                player.resetFallDistance();
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mirror.caught").withColor(0xD9D4FF));
                continue;
            }
            MirrorHall.Room room = MirrorHall.roomAt(player.getX() - center.getX(), player.getZ() - center.getZ());
            if (room != null && room.images() > 0 && (hall.chambers & room.bit()) == 0 && !player.isCreative()) {
                awaken(realm, hall, room, player);
                dirty = true;
            }
        }
        for (Hall hall : visited) {
            // (erst wenn die Wesen im ganzen Saal geladen sind, heißt „nicht gefunden“ wirklich „nicht mehr da“)
            if (!hall.open && (hall.chambers & MirrorHall.ALL_CHAMBERS) == MirrorHall.ALL_CHAMBERS && entitiesLoaded(realm, hall)) {
                hall.images.removeIf(id -> {
                    Entity image = realm.getEntity(id);
                    return image == null || !image.isAlive();
                });
                if (hall.images.isEmpty()) {
                    openGate(realm, hall);
                    dirty = true;
                }
            }
        }
        if (dirty) {
            worlds.save(server);
        }
    }

    private static boolean entitiesLoaded(ServerLevel realm, Hall hall) {
        for (ChunkPos chunk : chunks(hall, 64)) {
            if (!realm.areEntitiesLoaded(chunk.pack())) {
                return false;
            }
        }
        return true;
    }

    /** Im Spiegelreich trägt kein Sprung – sonst ginge es mit Enderperle oder Chorusfrucht an den Spiegelbildern vorbei. */
    @SubscribeEvent
    static void onPearl(EntityTeleportEvent.EnderPearl event) {
        if (MirrorRealm.is(event.getPlayer().level()) && !event.getPlayer().isCreative()) {
            event.setCanceled(true);
            event.getPlayer().sendOverlayMessage(Component.translatable("message.kingdomsatwar.mirror.no_leap").withColor(0xD9D4FF));
        }
    }

    @SubscribeEvent
    static void onChorus(EntityTeleportEvent.ItemConsumption event) {
        if (event.getEntity() instanceof ServerPlayer player && MirrorRealm.is(player.level()) && !player.isCreative()) {
            event.setCanceled(true);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mirror.no_leap").withColor(0xD9D4FF));
        }
    }

    /** Ein Spieler betritt eine Kammer: seine Spiegelbilder treten aus den Spiegeln der Wand. */
    public static void awaken(ServerLevel realm, Hall hall, MirrorHall.Room room, ServerPlayer player) {
        hall.chambers |= room.bit();
        Set<Item> used = new HashSet<>();
        for (UUID id : hall.images) {
            if (realm.getEntity(id) instanceof MirrorImageEntity image && !image.getMainHandItem().isEmpty()) {
                used.add(image.getMainHandItem().getItem());
            }
        }
        List<ItemStack> items = MirrorImages.pick(player, room.images(), used, room == MirrorHall.Room.NORTH);
        List<BlockPos> spawns = MirrorHall.spawns(room);
        BlockPos center = hall.center();
        for (int i = 0; i < room.images() && i < spawns.size(); i++) {
            MirrorImageEntity image = ModEntities.MIRROR_IMAGE.get().create(realm, EntitySpawnReason.EVENT);
            if (image == null) {
                continue;
            }
            BlockPos at = center.offset(spawns.get(i));
            Vec3 pos = Vec3.atBottomCenterOf(at);
            float yaw = (float) Math.toDegrees(Math.atan2(-(player.getX() - pos.x), player.getZ() - pos.z));
            image.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
            image.setYHeadRot(yaw);
            image.setYBodyRot(yaw);
            image.mirror(player, items.get(i), hall.index);
            image.setTarget(player);
            realm.addFreshEntity(image);
            hall.images.add(image.getUUID());
            realm.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), pos.x, pos.y + 1.0, pos.z, 40, 0.4,
                    0.8, 0.4, 0.1);
            realm.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1.0, pos.z, 12, 0.3, 0.7, 0.3, 0.04);
            realm.playSound(null, at, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.4f, 0.6f);
        }
        player.sendOverlayMessage(Component.translatable(room.images() > 1 ? "message.kingdomsatwar.mirror.awaken_two"
                : "message.kingdomsatwar.mirror.awaken").withColor(0xD9D4FF));
    }

    /** Ein Spiegelbild ist zersprungen: Steht keins mehr und sind alle Kammern erwacht, öffnet sich das Tor. */
    static void imageGone(ServerLevel level, MirrorImageEntity image) {
        if (!isRealm(level) || image.hall() < 0) {
            return;
        }
        MirrorWorlds worlds = of(level.getServer());
        Hall hall = worlds.byIndex(image.hall());
        if (hall == null) {
            return;
        }
        hall.images.remove(image.getUUID());
        if (!hall.open && hall.images.isEmpty() && (hall.chambers & MirrorHall.ALL_CHAMBERS) == MirrorHall.ALL_CHAMBERS) {
            openGate(level, hall);
        }
        worlds.save(level.getServer());
    }

    /** Das Spiegeltor zerspringt: Der Weg in die Schatzkammer ist frei. */
    static void openGate(ServerLevel realm, Hall hall) {
        hall.open = true;
        BlockPos center = hall.center();
        for (BlockPos local : MirrorHall.gate()) {
            realm.destroyBlock(center.offset(local), false);
        }
        BlockPos middle = center.offset(0, 1, MirrorHall.GATE_Z);
        realm.playSound(null, middle, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0f, 0.6f);
        realm.playSound(null, middle, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2.0f, 1.0f);
        realm.sendParticles(ParticleTypes.END_ROD, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5, 40, 0.6, 1.0, 1.2, 0.08);
        for (ServerPlayer player : realm.players()) {
            if (MirrorRealm.index(player.getX()) == hall.index) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mirror.gate").withColor(0xF2E6A6));
            }
        }
    }

    /** Wer die Schatztruhe öffnet, hat den Schatz gehoben (dann zerspringt der alte Spiegel beim Heimkehren). */
    @SubscribeEvent
    static void onOpenChest(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level) || !isRealm(level)) {
            return;
        }
        MirrorWorlds worlds = of(level.getServer());
        Hall hall = worlds.byIndex(MirrorRealm.index(event.getPos().getX()));
        if (hall == null || !event.getPos().equals(hall.center().offset(MirrorHall.TREASURE_CHEST))) {
            return;
        }
        if (!hall.looted) {
            hall.looted = true;
            worlds.save(level.getServer());
        }
        Achievements.grant(player, "adventure/mirror_treasure");
    }

    /** Für Tests und Vorführungen: der Saal hinter einem Spiegel, bei Bedarf neu angelegt und gebaut. */
    public static Hall prepare(ServerLevel from, BlockPos mirror) {
        MinecraftServer server = from.getServer();
        MirrorWorlds worlds = of(server);
        Hall hall = worlds.byMirror(from.dimension(), mirror);
        if (hall == null) {
            hall = worlds.create(from.dimension(), mirror, from.getSeed() ^ mirror.asLong());
        }
        ServerLevel realm = realm(server);
        if (realm != null && !hall.built) {
            build(realm, hall);
            hall.built = true;
        }
        worlds.save(server);
        return hall;
    }

    /** Für Tests und Vorführungen: die Chunks rund um eine Insel (damit sie geladen bleiben). */
    public static List<ChunkPos> chunks(Hall hall) {
        return chunks(hall, MirrorHall.REACH);
    }

    /** Die Chunks bis {@code r} Blöcke um die Mitte einer Insel. */
    public static List<ChunkPos> chunks(Hall hall, int r) {
        List<ChunkPos> out = new ArrayList<>();
        BlockPos center = hall.center();
        for (int cx = (center.getX() - r) >> 4; cx <= (center.getX() + r) >> 4; cx++) {
            for (int cz = (center.getZ() - r) >> 4; cz <= (center.getZ() + r) >> 4; cz++) {
                out.add(new ChunkPos(cx, cz));
            }
        }
        return out;
    }
}
