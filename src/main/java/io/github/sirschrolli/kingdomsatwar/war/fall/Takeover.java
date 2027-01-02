package io.github.sirschrolli.kingdomsatwar.war.fall;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TableBlock;
import io.github.sirschrolli.kingdomsatwar.block.TableCloth;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Dynasty;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.feud.Vassals;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastle;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Ein neuer Herrscher hält Einzug (seit 2.0): Kommt nach einem {@link Strifes Thronstreit} jemand in die Burg, steht der Sieger mit seinen Getreuen im Hof. Die alte Besatzung kniet vor ihm nieder, und
 * ein Banner nach dem anderen trägt plötzlich seine Farben – erst die nahen, dann die auf den Türmen. Danach geht er hinein und setzt sich auf seinen Thron. Kommt tagelang niemand, geschieht all das
 * ungesehen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Takeover {
    /** So lange (Ticks) wartet er mit seinem Einzug auf Zuschauer. */
    static final long WAITS = 3 * 24_000L;
    private static final double SEEN = 62.0;
    /** Wann was geschieht (Ticks): Die Besatzung kniet, die Banner wechseln, alle jubeln, er geht. */
    private static final int KNEELS = 26;
    private static final int WAVE = 34;
    private static final int WAVES = 130;
    private static final int CHEERS = WAVE + WAVES + 12;
    private static final int GOES = CHEERS + 110;
    private static final int LONGEST = 2_400;
    /** Wer im Halbkreis hinter ihm steht: außen die Bannerträger, in der Mitte der Trommler. */
    private static final WarriorRole[] ESCORT = {WarriorRole.BANNERMAN, WarriorRole.HALBERDIER, WarriorRole.GUARD, WarriorRole.KNIGHT, WarriorRole.DRUMMER, WarriorRole.KNIGHT, WarriorRole.GUARD,
            WarriorRole.HALBERDIER, WarriorRole.BANNERMAN};
    /** So viele der alten Banner fallen zu Boden (ein Andenken für den, der sie aufhebt). */
    private static final int KEEPSAKES = 4;
    private static final int SLICE = 7_000;

    private static final class Show {
        final Realm old;
        final Realm now;
        final BoundingBox box;
        final Vec3 middle;
        final float yaw;
        final List<BlockPos> banners;
        final List<RealmWarriorEntity> escort = new ArrayList<>();
        final List<RealmWarriorEntity> kneeling = new ArrayList<>();
        @Nullable RealmLordEntity lord;
        @Nullable BlockPos seat;
        int t;
        int turned;
        int dyed;
        int dropped;

        Show(Realm old, Realm now, BoundingBox box, Vec3 middle, float yaw, List<BlockPos> banners) {
            this.old = old;
            this.now = now;
            this.box = box;
            this.middle = middle;
            this.yaw = yaw;
            this.banners = banners;
        }
    }

    private static final Map<Realm, Show> RUNNING = new HashMap<>();

    private Takeover() {}

    /** Muss der neue Herrscher dieses Reichs erst noch Einzug halten? */
    public static boolean awaits(ServerLevel level, Realm realm) {
        return Successions.book(level).enters.containsKey(realm);
    }

    // =====================================================================================
    // Wann es losgeht
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !level.tickRateManager().runsNormally()) {
            return;
        }
        if (level.getGameTime() % 20 == 7) {
            for (Map.Entry<Realm, Long> entry : List.copyOf(Successions.book(level).enters.entrySet())) {
                if (!RUNNING.containsKey(entry.getKey())) {
                    look(level, entry.getKey(), entry.getValue());
                }
            }
        }
        for (Show show : List.copyOf(RUNNING.values())) {
            if (!tick(level, show)) {
                RUNNING.remove(show.now);
            }
        }
    }

    private static void look(ServerLevel level, Realm realm, long until) {
        RealmCastlePiece piece = RealmWar.castle(level, realm);
        if (piece == null || !Vassals.loaded(level, piece.getBoundingBox())) {
            return;
        }
        Successions.Past past = Successions.last(level, realm);
        Realm old = past == null ? realm.origin() : past.old();
        if (level.getGameTime() > until) {
            // niemand kam: Alles ist längst geschehen
            for (BlockPos pos : Vassals.banners(level, piece.getBoundingBox())) {
                Vassals.paint(level, pos, realm);
            }
            for (int i = 0; i < volume(piece.getBoundingBox()); i += SLICE) {
                dye(level, piece.getBoundingBox(), i, old, realm);
            }
            done(level, realm);
            return;
        }
        Vec3 center = Vec3.atBottomCenterOf(piece.center());
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.isAlive() && player.position().subtract(center).horizontalDistance() < SEEN) {
                begin(level, piece, old, realm);
                return;
            }
        }
    }

    private static void done(ServerLevel level, Realm realm) {
        Successions.book(level).enters.remove(realm);
        Successions.save(level);
        Vassals.painted(level, realm);
    }

    /** Der Einzug beginnt gleich jetzt. {@code false}: Im Hof ist kein Platz. */
    static boolean begin(ServerLevel level, RealmCastlePiece piece, Realm old, Realm now) {
        Vec3 middle = yard(level, piece);
        if (middle == null) {
            return false;
        }
        List<BlockPos> banners = new ArrayList<>(Vassals.banners(level, piece.getBoundingBox()));
        banners.sort(Comparator.comparingDouble(pos -> middle.distanceToSqr(Vec3.atCenterOf(pos))));
        Show show = new Show(old, now, piece.getBoundingBox(), middle, piece.southYaw(), banners);
        RealmState state = RealmState.of(level);
        show.seat = seat(piece, now);
        // (brach ein Einzug mit dem Server ab, steht der Herr schon hier: Dann fängt er noch einmal von vorn an)
        level.getEntitiesOfClass(RealmLordEntity.class, AABB.of(piece.getBoundingBox()), other -> other.fate() == RealmLordEntity.FREE).forEach(RealmLordEntity::discard);
        RealmLordEntity lord = Dynasty.ruler(level, now);
        if (lord != null) {
            lord.snapTo(middle.x, middle.y, middle.z, show.yaw, 0.0f);
            lord.setYBodyRot(show.yaw);
            lord.setYHeadRot(show.yaw);
            lord.setPost(BlockPos.containing(middle), piece.center());
            lord.finalizeSpawn(level, level.getCurrentDifficultyAt(lord.blockPosition()), EntitySpawnReason.EVENT, null);
            lord.setPersistenceRequired();
            level.addFreshEntity(lord);
            show.lord = lord;
            state.throne(now).vacant = false;
            state.save(level);
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0f, show.yaw);
        Vec3 side = new Vec3(-ahead.z, 0.0, ahead.x);
        for (int i = 0; i < ESCORT.length; i++) {
            double a = (i - (ESCORT.length - 1) / 2.0) * 0.42;
            Vec3 at = ground(level, middle.subtract(ahead.scale(Math.cos(a) * 3.0 - 0.4)).add(side.scale(Math.sin(a) * 4.2)));
            RealmWarriorEntity man = at == null ? null : ModEntities.REALM_WARRIORS.get(ESCORT[i]).get().create(level, EntitySpawnReason.EVENT);
            if (man == null) {
                continue;
            }
            man.setRealm(now);
            man.snapTo(at.x, at.y, at.z, show.yaw, 0.0f);
            man.setYBodyRot(show.yaw);
            man.setYHeadRot(show.yaw);
            man.setPost(BlockPos.containing(at), piece.center());
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.EVENT, null);
            man.setPersistenceRequired();
            level.addFreshEntity(man);
            show.escort.add(man);
        }
        RUNNING.put(now, show);
        level.playSound(null, middle.x, middle.y, middle.z, ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.NEUTRAL, 2.4f, 1.0f);
        KingdomsAtWar.LOGGER.info("[Einzug] {} hält Einzug in der Burg von {}: {} Banner", now.id(), old.id(), banners.size());
        return true;
    }

    private static @Nullable BlockPos seat(RealmCastlePiece piece, Realm realm) {
        for (RealmCastle.Post post : piece.plan().garrison(realm)) {
            if (WarriorRole.byId(post.role()) == WarriorRole.LORD) {
                return piece.world(new BlockPos(post.x(), post.y(), post.z()));
            }
        }
        return null;
    }

    private static @Nullable Vec3 ground(ServerLevel level, Vec3 at) {
        return Court.ground(level, at.add(0.0, 0.2, 0.0), 2);
    }

    /**
     * Die Mitte des Hofs, zwischen Tor und Bergfried. In den größeren Burgen steht dort der Hauptmann, und der neue Herr tritt ihm gegenüber; in den kleinen (da steht in der Mitte der Bergfried
     * selbst) liegt sie ein paar Schritte hinter den Wachen am Tor.
     */
    private static Vec3 heart(RealmCastlePiece piece) {
        Vec3 ahead = Vec3.directionFromRotation(0.0f, piece.southYaw());
        Vec3 sum = Vec3.ZERO;
        int guards = 0;
        for (RealmCastle.Post post : piece.plan().posts()) {
            Vec3 at = Vec3.atBottomCenterOf(piece.world(new BlockPos(post.x(), post.y(), post.z())));
            WarriorRole role = WarriorRole.byId(post.role());
            if (role == WarriorRole.CAPTAIN) {
                return at.subtract(ahead.scale(3.5));
            }
            if (role == WarriorRole.FOOTMAN && Math.abs(at.y - piece.center().getY() - 1.0) < 0.1) {
                sum = sum.add(at);
                guards++;
            }
        }
        return guards == 0 ? Vec3.atBottomCenterOf(piece.center()).add(0.0, 1.0, 0.0) : sum.scale(1.0 / guards).subtract(ahead.scale(3.0));
    }

    /** Ein freier Platz im Hof, unter offenem Himmel, mit ein wenig Raum ringsum. */
    private static @Nullable Vec3 yard(ServerLevel level, RealmCastlePiece piece) {
        Vec3 center = heart(piece);
        Vec3 best = null;
        double wish = Double.MAX_VALUE;
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                Vec3 at = ground(level, center.add(x, 0.0, z));
                if (at == null || Math.abs(at.y - center.y) > 1.5
                        || level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z)) > at.y + 0.6) {
                    continue;
                }
                double cost = Math.hypot(x, z) * 0.7 + walls(level, at, 3.0) * 2.4 + walls(level, at, 5.5) * 1.3;
                if (cost < wish) {
                    wish = cost;
                    best = at;
                }
            }
        }
        return best;
    }

    /** Wie viele von zwölf Stellen im Kreis ringsum verbaut sind. */
    private static int walls(ServerLevel level, Vec3 at, double far) {
        int walls = 0;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            Vec3 near = ground(level, at.add(Math.cos(a) * far, 0.0, Math.sin(a) * far));
            walls += near == null || Math.abs(near.y - at.y) > 0.6 ? 1 : 0;
        }
        return walls;
    }

    // =====================================================================================
    // Was zu sehen ist
    // =====================================================================================

    private static boolean tick(ServerLevel level, Show show) {
        int t = ++show.t;
        RealmLordEntity lord = show.lord;
        boolean fights = lord != null && (lord.isRemoved() || lord.getTarget() != null || lord.fate() != RealmLordEntity.FREE);
        if (lord != null && !fights && t < GOES) {
            lord.getNavigation().stop();
            lord.setYRot(Mth.approachDegrees(lord.getYRot(), show.yaw, 6.0f));
            lord.setYBodyRot(lord.getYRot());
            if (t == 12 || t == CHEERS) {
                lord.exults();
            }
            if (t == 20 || t == 96 || t == CHEERS + 24) {
                int line = t == 20 ? 1 : t == 96 ? 2 : 3;
                for (ServerPlayer player : level.players()) {
                    if (player.distanceToSqr(lord) < 44.0 * 44.0) {
                        player.sendSystemMessage(Component.translatable("fall.kingdomsatwar.speech", lord.rulerName(),
                                Component.translatable("fall.kingdomsatwar.speech." + line, show.old.shortName(), show.now.shortName())).withStyle(ChatFormatting.GOLD));
                    }
                }
            }
        }
        if (t == KNEELS && !fights) {
            kneel(level, show);
        }
        if (t > KNEELS && t < CHEERS) {
            for (RealmWarriorEntity man : show.kneeling) {
                if (man.getTarget() == null && man.fighter() != null) {
                    man.getNavigation().stop();
                    turn(man, show.middle);
                    if (man.distanceToSqr(show.middle) < 26.0 * 26.0 && !man.fighter().plays("kniet_nieder") && !man.fighter().plays("kniet")) {
                        man.fighter().perform(man.fighter().knows("kniet_nieder") && t < KNEELS + 30 ? "kniet_nieder" : "kniet", 0);
                    }
                }
            }
        }
        if (t >= WAVE && show.turned < show.banners.size()) {
            float u = Mth.clamp((t - WAVE) / (float) WAVES, 0.0f, 1.0f);
            int want = Math.round(show.banners.size() * u * u * (3.0f - 2.0f * u));
            while (show.turned < want) {
                unfurl(level, show, show.banners.get(show.turned++));
            }
        }
        if (t == CHEERS) {
            for (RealmWarriorEntity man : all(show)) {
                if (man.getTarget() == null && man.fighter() != null && !man.isRemoved()) {
                    man.fighter().rest();
                    man.fighter().gesture("jubelt");
                }
            }
            level.playSound(null, show.middle.x, show.middle.y, show.middle.z, ModSounds.TROOP_HORN_CHARGE.get(), SoundSource.NEUTRAL, 2.6f, 1.06f);
        } else if (t > 10 && t < GOES && t % 46 == 21) {
            for (RealmWarriorEntity man : show.escort) {
                if (man.getTarget() == null && man.fighter() != null && level.getRandom().nextInt(3) > 0) {
                    man.fighter().gesture("jubelt");
                }
            }
        }
        if (t > CHEERS && show.dyed < volume(show.box)) {
            dye(level, show.box, show.dyed, show.old, show.now);
            show.dyed += SLICE;
        }
        if (t == GOES) {
            done(level, show.now);
            if (lord != null && !lord.isRemoved() && show.seat != null) {
                lord.setPost(show.seat, BlockPos.containing(show.middle));                     // nun geht er hinauf zu seinem Thron
            }
        }
        // seine Getreuen bleiben, bis niemand mehr hinsieht
        if (t > GOES) {
            show.escort.removeIf(man -> {
                if (man.isRemoved()) {
                    return true;
                }
                if (t > GOES + 200 && !level.hasNearbyAlivePlayer(man.getX(), man.getY(), man.getZ(), 30.0)) {
                    man.discard();
                    return true;
                }
                return false;
            });
        }
        return t < LONGEST && (t <= GOES + 40 || !show.escort.isEmpty() || show.dyed < volume(show.box));
    }

    private static List<RealmWarriorEntity> all(Show show) {
        List<RealmWarriorEntity> out = new ArrayList<>(show.escort);
        out.addAll(show.kneeling);
        return out;
    }

    private static void turn(RealmWarriorEntity man, Vec3 to) {
        float yaw = (float) (Mth.atan2(to.z - man.getZ(), to.x - man.getX()) * Mth.RAD_TO_DEG) - 90.0f;
        man.setYRot(Mth.approachDegrees(man.getYRot(), yaw, 12.0f));
        man.setYBodyRot(man.getYRot());
        man.setYHeadRot(man.getYRot());
    }

    /** Wer von der alten Besatzung in der Nähe ist, kniet vor ihm nieder. */
    private static void kneel(ServerLevel level, Show show) {
        for (RealmWarriorEntity man : level.getEntitiesOfClass(RealmWarriorEntity.class, AABB.ofSize(show.middle, 52.0, 24.0, 52.0),
                m -> m.isAlive() && m.raid() == null && m.realm().equals(show.now) && m != show.lord && !m.role().beast() && !m.role().mounted() && m.getTarget() == null && !show.escort.contains(m))) {
            show.kneeling.add(man);
        }
    }

    /** Dieses Banner trägt ab jetzt die neuen Farben; von dem alten fliegen Fetzen. */
    private static void unfurl(ServerLevel level, Show show, BlockPos pos) {
        BlockState before = Blocks.WOOL.pick(show.old.field()).defaultBlockState();
        if (!Vassals.paint(level, pos, show.now)) {
            return;
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, before), pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 14, 0.25, 0.45, 0.25, 0.05);
        level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1.1f, 0.7f + level.getRandom().nextFloat() * 0.3f);
        if (show.dropped < KEEPSAKES) {
            show.dropped++;
            ItemEntity rag = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, show.old.banner(level.registryAccess()));
            Vec3 in = show.middle.subtract(rag.position()).multiply(1.0, 0.0, 1.0).normalize();
            rag.setDeltaMovement(in.x * 0.14, 0.12, in.z * 0.14);
            rag.setPickUpDelay(20);
            level.addFreshEntity(rag);
        }
    }

    // =====================================================================================
    // Teppiche, Betten und Tischtücher
    // =====================================================================================

    private static int volume(BoundingBox box) {
        return box.getXSpan() * box.getYSpan() * box.getZSpan();
    }

    /** Färbt ein Stück der Burg um: Was die alten Farben des Reichs trug, trägt jetzt die neuen. */
    private static void dye(ServerLevel level, BoundingBox box, int from, Realm old, Realm now) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int end = Math.min(volume(box), from + SLICE);
        for (int i = from; i < end; i++) {
            int layer = box.getXSpan() * box.getZSpan();
            pos.set(box.minX() + i % layer % box.getXSpan(), box.minY() + i / layer, box.minZ() + i % layer / box.getXSpan());
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            BlockState next = dyed(state, old, now);
            if (next != null) {
                level.setBlock(pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private static @Nullable BlockState dyed(BlockState state, Realm old, Realm now) {
        if (state.hasProperty(TableBlock.CLOTH)) {
            return state.getValue(TableBlock.CLOTH) == TableCloth.of(old.field()) ? state.setValue(TableBlock.CLOTH, TableCloth.of(now.field())) : null;
        }
        for (int i = 0; i < 2; i++) {
            DyeColor was = i == 0 ? old.field() : old.charge();
            DyeColor is = i == 0 ? now.field() : now.charge();
            if (was == is) {
                continue;
            }
            Block next = state.is(Blocks.CARPET.pick(was)) ? Blocks.CARPET.pick(is) : state.is(Blocks.BED.pick(was)) ? Blocks.BED.pick(is)
                    : state.is(Blocks.STAINED_GLASS_PANE.pick(was)) ? Blocks.STAINED_GLASS_PANE.pick(is) : null;
            if (next != null) {
                return next.withPropertiesOf(state);
            }
        }
        return null;
    }

    // =====================================================================================
    // Abbrechen, prüfen, vorführen
    // =====================================================================================

    public static void stop() {
        for (Show show : RUNNING.values()) {
            all(show).forEach(man -> man.discard());
            if (show.lord != null) {
                show.lord.discard();
            }
        }
        RUNNING.clear();
    }

    /** Wie weit der Einzug ist (−1: Es gibt gerade keinen), und wie viele Banner schon die neuen Farben tragen. */
    public static int[] progress(Realm realm) {
        Show show = RUNNING.get(realm);
        return show == null ? new int[] {-1, 0, 0} : new int[] {show.t, show.turned, show.banners.size()};
    }

    public static @Nullable RealmLordEntity lord(Realm realm) {
        Show show = RUNNING.get(realm);
        return show == null ? null : show.lord;
    }
}
