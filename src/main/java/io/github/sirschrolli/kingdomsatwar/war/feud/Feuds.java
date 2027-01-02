package io.github.sirschrolli.kingdomsatwar.war.feud;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenFeudPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmLocator;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.WarPlans;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Reiche führen gegeneinander Krieg (seit 2.0, Teil 10). Alle paar Tage geraten zwei Nachbarn in der Nähe eines Spielers aneinander: Boten beider Seiten werben um ihn, dann treffen
 * sich die Heere an einem angesagten Mittag auf freiem Feld ({@link FieldBattle}). Wer zwei Schlachten gewinnt, dem gehört danach die Burg des anderen ({@link Vassals}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Feuds {
    static final long DAY = 24000L;
    /** So weit (Blöcke) um das Schlachtfeld spricht sich herum, was geschieht. */
    static final double NEWS = 2600.0;
    /** Näher beieinander toben keine zwei Kriege. */
    private static final double APART = 3000.0;
    /** So weit liegen zwei Burgen höchstens (und mindestens) auseinander, damit ihre Herren sich in die Quere kommen. */
    private static final double FAR = 2500.0;
    private static final double CLOSE = 420.0;
    /** Vom Ausbruch des Streits, bis Ort und Zeit der Schlacht feststehen. */
    private static final long TALK = 5600L;
    /** So lange vor der Schlacht stehen sich die Heere schon gegenüber. */
    private static final long DRAWN = 2400L;
    /** So lange nach der angesagten Zeit wartet sie noch auf Zuschauer; danach wird sie ohne sie geschlagen. */
    private static final long LATE = 5000L;
    /** Die Tageszeit einer Schlacht (kurz vor Mittag). */
    private static final long NOON = 5200L;
    /** Danach bleibt es in der Gegend so lange ruhig. */
    private static final long REST = 5 * DAY;
    /** Eine Schlacht dauert höchstens so lange (Ticks). */
    private static final int LONGEST = 9600;

    private Feuds() {}

    // =====================================================================================
    // Was gespeichert wird
    // =====================================================================================

    /** Alle laufenden Kriege, die Burgen unter fremdem Banner, wer wem einen Gefallen schuldet – und die Schlachtfelder. */
    public static final class Book {
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Feud.CODEC.listOf().optionalFieldOf("feuds", List.of()).forGetter(b -> b.feuds),
                Codec.unboundedMap(Realm.CODEC, Realm.CODEC).optionalFieldOf("lords", Map.of()).forGetter(b -> b.lords),
                Codec.unboundedMap(Realm.CODEC, Realm.CODEC).optionalFieldOf("painted", Map.of()).forGetter(b -> b.painted),
                Codec.unboundedMap(Realm.CODEC, Codec.LONG).optionalFieldOf("rest", Map.of()).forGetter(b -> b.rest),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("favours", Map.of()).forGetter(b -> b.favours),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("lands", Map.of()).forGetter(b -> b.lands),
                Codec.LONG.optionalFieldOf("next", -1L).forGetter(b -> b.next),
                Battlefields.Field.CODEC.listOf().optionalFieldOf("fields", List.of()).forGetter(b -> b.fields)
        ).apply(i, Book::new));

        final List<Feud> feuds = new ArrayList<>();
        /** Wessen Burg (Schlüssel) unter wessen Banner steht (Wert). */
        final Map<Realm, Realm> lords = new HashMap<>();
        /** Bis wann ein Reich vom Krieg genug hat (Uhr der Oberwelt). */
        final Map<Realm, Long> rest = new HashMap<>();
        /** „Spieler/Reich“: So viele Gefallen schuldet es ihm. */
        final Map<String, Integer> favours = new HashMap<>();
        /** „Spieler/Reich“: So oft hat es ihm Land geschenkt. */
        final Map<String, Integer> lands = new HashMap<>();
        /** Wann frühestens der nächste Streit ausbricht (−1: noch nie daran gedacht). */
        long next = -1L;
        final List<Battlefields.Field> fields = new ArrayList<>();
        /** Wessen Banner in einer Burg gerade hängen, wenn es nicht die eigenen sind. */
        final Map<Realm, Realm> painted = new HashMap<>();

        public Book() {}

        private Book(List<Feud> feuds, Map<Realm, Realm> lords, Map<Realm, Realm> painted, Map<Realm, Long> rest, Map<String, Integer> favours, Map<String, Integer> lands, long next,
                List<Battlefields.Field> fields) {
            this.lands.putAll(lands);
            this.feuds.addAll(feuds);
            this.lords.putAll(lords);
            this.painted.putAll(painted);
            this.rest.putAll(rest);
            this.favours.putAll(favours);
            this.next = next;
            this.fields.addAll(fields);
        }
    }

    public static Book book(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.FEUDS);
    }

    static void save(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        overworld.setData(ModAttachments.FEUDS, overworld.getData(ModAttachments.FEUDS));
    }

    public static List<Feud> all(ServerLevel level) {
        return List.copyOf(book(level).feuds);
    }

    static @Nullable Feud byId(ServerLevel level, @Nullable UUID id) {
        for (Feud feud : book(level).feuds) {
            if (feud.id.equals(id)) {
                return feud;
            }
        }
        return null;
    }

    static long clock(ServerLevel level) {
        return level.getOverworldClockTime();
    }

    // =====================================================================================
    // Der Lauf der Dinge
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !level.tickRateManager().runsNormally()) {
            return;
        }
        long t = level.getGameTime();
        if (t % 20 == 13) {
            Book book = book(level);
            for (Feud feud : List.copyOf(book.feuds)) {
                if (feud.stage == Feud.Stage.MARCH) {
                    gather(level, feud);
                } else if (feud.stage == Feud.Stage.BATTLE) {
                    fight(level, feud);
                }
            }
            if (!book.fields.isEmpty()) {
                Battlefields.second(level, book);
            }
        }
        if (t % 200 == 57) {
            pass(level);
        }
    }

    private static void pass(ServerLevel level) {
        Book book = book(level);
        long now = clock(level);
        for (Feud feud : List.copyOf(book.feuds)) {
            advance(level, book, feud, now);
        }
        if (book.next < 0L || book.next > now + 40 * DAY) {
            book.next = now + 2 * DAY;                                                        // (eine neue Welt – oder jemand hat die Uhr zurückgestellt)
            save(level);
        }
        Vassals.refresh(level);
        if (now >= book.next && ModServerConfig.REALM_RAIDS.get() && !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && begin(level, player) != null) {
                    break;
                }
            }
        }
    }

    private static void advance(ServerLevel level, Book book, Feud feud, long now) {
        RealmState state = RealmState.of(level);
        if (feud.stage != Feud.Stage.BATTLE && (state.isConquered(feud.a) || state.isConquered(feud.b))) {
            // einer der beiden hat keinen Herrscher mehr: Damit ist auch der Krieg vorbei
            tell(level, feud, Component.translatable("feud.kingdomsatwar.void", feud.called(1), feud.called(-1)).withStyle(ChatFormatting.GRAY));
            close(level, book, feud);
            return;
        }
        if (feud.due > now + 6 * DAY) {
            feud.due = now + DAY;                                                             // (die Uhr wurde zurückgestellt)
        }
        switch (feud.stage) {
            case TENSION -> {
                messengers(level, feud, now);
                if (now >= feud.due) {
                    march(level, feud, now);
                }
            }
            case MARCH -> {
                messengers(level, feud, now);
                if (now > feud.due + LATE) {
                    decide(level, feud);
                }
            }
            case LULL -> {
                if (now >= feud.due) {
                    march(level, feud, now);
                }
            }
            case BATTLE -> {
            }
        }
    }

    // =====================================================================================
    // Es beginnt
    // =====================================================================================

    /** Ein Sitz mit seinem Ort. */
    private record Seat(Realm realm, double x, double z) {}

    /** Zwei Nachbarn in der Gegend des Spielers geraten aneinander – wenn es dort welche gibt. */
    public static @Nullable Feud begin(ServerLevel level, ServerPlayer player) {
        Book book = book(level);
        for (Feud feud : book.feuds) {
            if (feud.field != null && feud.field.distToCenterSqr(player.getX(), feud.field.getY(), player.getZ()) < APART * APART) {
                return null;
            }
        }
        long now = clock(level);
        RealmState state = RealmState.of(level);
        List<Seat> seats = new ArrayList<>();
        for (RealmMap.Site site : RealmMap.around(level, player.blockPosition(), 2)) {
            seats.add(new Seat(site.realm(), site.x(), site.z()));
        }
        for (Map.Entry<Realm, ChunkPos> great : RealmLocator.all(level).entrySet()) {
            Seat seat = new Seat(great.getKey(), great.getValue().getMiddleBlockX(), great.getValue().getMiddleBlockZ());
            if (Math.hypot(seat.x - player.getX(), seat.z - player.getZ()) < FAR) {
                seats.add(seat);
            }
        }
        seats.removeIf(seat -> state.isConquered(seat.realm) || state.isLordFallen(seat.realm) || book.lords.containsKey(seat.realm) || book.rest.getOrDefault(seat.realm, 0L) > now
                || book.feuds.stream().anyMatch(feud -> feud.involves(seat.realm)) || WarPlans.busy(level, seat.realm));
        Feud best = null;
        double wish = Double.MAX_VALUE;
        RandomSource random = level.getRandom();
        for (int i = 0; i < seats.size(); i++) {
            for (int j = i + 1; j < seats.size(); j++) {
                Seat one = seats.get(i);
                Seat two = seats.get(j);
                double apart = Math.hypot(one.x - two.x, one.z - two.z);
                if (one.realm.equals(two.realm) || apart > FAR || apart < CLOSE || Vassals.lord(level, one.realm).equals(Vassals.lord(level, two.realm))) {
                    continue;
                }
                double off = Math.hypot((one.x + two.x) / 2 - player.getX(), (one.z + two.z) / 2 - player.getZ());
                // am liebsten nah beim Spieler; ein wenig Zufall, damit es nicht immer dieselben sind
                double cost = off + apart * 0.3 + random.nextInt(700);
                if (off < 1500.0 && cost < wish) {
                    Feud feud = new Feud(UUID.randomUUID(), one.realm, two.realm, random.nextInt(Feud.CAUSES), now);
                    if (place(level, feud, 0.5)) {
                        wish = cost;
                        best = feud;
                    }
                }
            }
        }
        if (best == null) {
            return null;
        }
        return open(level, best);
    }

    static Feud open(ServerLevel level, Feud feud) {
        Book book = book(level);
        long now = clock(level);
        feud.stage = Feud.Stage.TENSION;
        feud.since = now;
        feud.due = now + TALK;
        book.feuds.add(feud);
        save(level);
        if (io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
            tell(level, feud, Component.translatable("feud.kingdomsatwar.outbreak", feud.called(1), feud.called(-1)).withStyle(ChatFormatting.GOLD));
            tell(level, feud, feud.reason().copy().withStyle(ChatFormatting.YELLOW));
        }
        for (ServerPlayer player : audience(level, feud)) {
            player.level().playSound(null, player.blockPosition(), ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.HOSTILE, 0.35f, 0.8f);
        }
        KingdomsAtWar.LOGGER.info("Krieg der Reiche: {} gegen {}, Schlachtfeld bei {}", feud.a.id(), feud.b.id(), feud.field == null ? "?" : feud.field.toShortString());
        return feud;
    }

    /** Ein Anwärter greift nach dem Thron (seit 2.0): Vor der Burg von {@code old} stellt er sich mit seinen Leuten zur Schlacht. {@code null}: Dort ist kein Platz dafür. */
    public static @Nullable Feud civil(ServerLevel level, Realm pretender, Realm old, int cause) {
        Feud feud = new Feud(UUID.randomUUID(), pretender, old, Feud.CIVIL + cause, clock(level));
        return before(level, feud) ? open(level, feud) : null;
    }

    /** Ein Feld in Sichtweite der Burg von b; b hat sie im Rücken. */
    private static boolean before(ServerLevel level, Feud feud) {
        ServerLevel overworld = level.getServer().overworld();
        ChunkPos seat = RealmWar.seatChunk(overworld, feud.b);
        if (seat == null) {
            return false;
        }
        RandomSource random = level.getRandom();
        double reach = io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan.of(feud.b).reach();
        for (int tries = 0; tries < 48; tries++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double far = reach + 78.0 + random.nextInt(50) + tries;
            double x = seat.getMiddleBlockX() + Math.cos(a) * far;
            double z = seat.getMiddleBlockZ() + Math.sin(a) * far;
            if (!dry(overworld, x, z) || Towns.of(level.getServer()).all().stream().anyMatch(town -> town.hasBanner() && town.dimension() == Level.OVERWORLD
                    && town.banner().distToCenterSqr(x, town.banner().getY(), z) < 170.0 * 170.0)) {
                continue;
            }
            feud.field = BlockPos.containing(x, 70.0, z);
            feud.toward = (float) Math.toDegrees(Math.atan2(seat.getMiddleBlockZ() - z, seat.getMiddleBlockX() - x));
            feud.settled = false;
            return true;
        }
        return false;
    }

    /** Ein Reich ist untergegangen (seit 2.0): Seine Lehen sind frei, seine Gefallen vergessen; wem es Land schenkte, der behält es. In seiner Burg hängen noch die alten Banner. */
    public static void succeed(ServerLevel level, Realm old, Realm now) {
        Book book = book(level);
        book.lords.remove(old);
        book.lords.values().removeIf(lord -> lord.equals(old));
        Realm hung = book.painted.remove(old);
        book.painted.put(now, hung == null ? old : hung);
        book.favours.keySet().removeIf(key -> key.endsWith("/" + old.id()));
        for (String key : List.copyOf(book.lands.keySet())) {
            if (key.endsWith("/" + old.id())) {
                book.lands.merge(key.substring(0, key.length() - old.id().length()) + now.id(), book.lands.remove(key), Integer::sum);
            }
        }
        book.rest.remove(old);
        book.rest.put(now, clock(level) + 8 * DAY);
        save(level);
    }

    /** Sucht ein Schlachtfeld auf dem Weg zwischen den Burgen ({@code share}: wie weit von a nach b); kein Wasser, kein Gebirge, nicht vor einer Burg oder Siedlung. */
    private static boolean place(ServerLevel level, Feud feud, double share) {
        ServerLevel overworld = level.getServer().overworld();
        ChunkPos one = RealmWar.seatChunk(overworld, feud.a);
        ChunkPos two = RealmWar.seatChunk(overworld, feud.b);
        if (one == null || two == null) {
            return false;
        }
        double ax = one.getMiddleBlockX();
        double az = one.getMiddleBlockZ();
        double dx = two.getMiddleBlockX() - ax;
        double dz = two.getMiddleBlockZ() - az;
        double length = Math.max(1.0, Math.hypot(dx, dz));
        feud.toward = (float) Math.toDegrees(Math.atan2(dz, dx));
        RandomSource random = RandomSource.create(feud.id.getLeastSignificantBits() + feud.round * 7919L);
        List<Town> towns = Towns.of(level.getServer()).all();
        for (int tries = 0; tries < 26; tries++) {
            double along = share + (tries == 0 ? 0.0 : (random.nextDouble() - 0.5) * 0.24);
            double aside = tries == 0 ? 0.0 : (random.nextDouble() - 0.5) * Math.min(420.0, length * 0.4);
            double x = ax + dx * along - dz / length * aside;
            double z = az + dz * along + dx / length * aside;
            if (Math.hypot(x - ax, z - az) < 170.0 || Math.hypot(x - two.getMiddleBlockX(), z - two.getMiddleBlockZ()) < 170.0 || !dry(overworld, x, z)) {
                continue;
            }
            boolean free = true;
            for (Town town : towns) {
                if (town.hasBanner() && town.dimension() == Level.OVERWORLD && town.banner().distToCenterSqr(x, town.banner().getY(), z) < 210.0 * 210.0) {
                    free = false;
                    break;
                }
            }
            if (free) {
                feud.field = BlockPos.containing(x, 70.0, z);
                feud.settled = false;
                return true;
            }
        }
        return false;
    }

    /** Offenes, trockenes Land (nach dem Klima der Welt; erzeugt werden muss es dafür nicht)? */
    private static boolean dry(ServerLevel level, double x, double z) {
        for (int[] off : new int[][] {{0, 0}, {28, 0}, {-28, 0}, {0, 28}, {0, -28}}) {
            Holder<net.minecraft.world.level.biome.Biome> biome = level.getUncachedNoiseBiome(Mth.floor(x + off[0]) >> 2, 18, Mth.floor(z + off[1]) >> 2);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_JUNGLE)) {
                return false;
            }
        }
        return true;
    }

    // =====================================================================================
    // Der Aufmarsch
    // =====================================================================================

    /** Ort und Zeit der nächsten Schlacht stehen fest. */
    private static void march(ServerLevel level, Feud feud, long now) {
        feud.stage = Feud.Stage.MARCH;
        feud.since = now;
        if (feud.round > 0 && !feud.civil()) {
            // wer gewonnen hat, rückt vor
            place(level, feud, 0.5 + 0.16 * Mth.clamp(feud.winsA - feud.winsB, -1, 1));
        }
        feud.round++;
        long wait = Math.floorMod(NOON - now, DAY);
        feud.due = now + (wait < 5000L ? wait + DAY : wait);
        feud.visited.replaceAll((player, bits) -> bits & 3);
        save(level);
        boolean today = Math.floorDiv(feud.due, DAY) == Math.floorDiv(now, DAY);
        for (ServerPlayer player : concerned(level, feud)) {
            player.sendSystemMessage(Component.translatable(today ? "feud.kingdomsatwar.march.today" : "feud.kingdomsatwar.march.tomorrow", feud.called(1), feud.called(-1),
                    where(feud, player)).withStyle(ChatFormatting.GOLD));
        }
    }

    /** „420 Blöcke nordöstlich, bei 1200 / −340“. */
    static Component where(Feud feud, ServerPlayer player) {
        if (feud.field == null) {
            return Component.empty();
        }
        int dx = feud.field.getX() - player.getBlockX();
        int dz = feud.field.getZ() - player.getBlockZ();
        return Component.translatable("feud.kingdomsatwar.where", (int) Math.round(Math.hypot(dx, dz) / 10.0) * 10, Reign.compass(dx, dz), feud.field.getX(), feud.field.getZ());
    }

    /** Ist jemand am Schlachtfeld, treten die Heere vor seinen Augen an. */
    private static void gather(ServerLevel level, Feud feud) {
        long now = clock(level);
        if (feud.field == null || now < feud.due - DRAWN || now > feud.due + LATE) {
            return;
        }
        List<ServerPlayer> near = FieldBattle.audience(level, feud, 125.0);
        near.removeIf(ServerPlayer::isSpectator);
        if (near.isEmpty() || !level.isPositionEntityTicking(feud.field)) {
            return;
        }
        if (!feud.settled) {
            settle(level, feud);
        }
        int size = 40 + 4 * Math.max(Diplomacy.size(feud.a), Diplomacy.size(feud.b)) + 6 * Math.min(3, feud.round - 1);
        if (FieldBattle.draw(level, feud, size)) {
            feud.drawn = level.getGameTime();
            feud.alone = 0;
            save(level);
            for (ServerPlayer player : near) {
                io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("feud.kingdomsatwar.drawn", feud.called(1), feud.called(-1)).withStyle(ChatFormatting.YELLOW));
            }
        } else if (level.getGameTime() % 200 < 20) {
            feud.settled = false;                                                             // (hier ging es nicht: noch einmal suchen)
        }
    }

    /** Sucht um den geplanten Ort die ebenste Stelle ohne Wasser und Wald. */
    private static void settle(ServerLevel level, Feud feud) {
        BlockPos plan = feud.field;
        double a = Math.toRadians(feud.toward);
        double best = Double.MAX_VALUE;
        BlockPos pick = null;
        for (int x = -48; x <= 48; x += 12) {
            for (int z = -48; z <= 48; z += 12) {
                BlockPos mid = plan.offset(x, 0, z);
                double cost = Math.hypot(x, z) * 0.03;
                int low = Integer.MAX_VALUE;
                int high = Integer.MIN_VALUE;
                boolean known = true;
                for (int along = -36; along <= 36 && known; along += 9) {
                    for (int aside = -16; aside <= 16; aside += 8) {
                        BlockPos at = mid.offset((int) Math.round(Math.cos(a) * along - Math.sin(a) * aside), 0, (int) Math.round(Math.sin(a) * along + Math.cos(a) * aside));
                        if (!level.isLoaded(at)) {
                            known = false;
                            break;
                        }
                        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
                        var below = level.getBlockState(top.below());
                        cost += !below.getFluidState().isEmpty() ? 9.0 : below.is(net.minecraft.tags.BlockTags.LOGS) ? 3.0 : 0.0;
                        low = Math.min(low, top.getY());
                        high = Math.max(high, top.getY());
                    }
                }
                if (known && cost + (high - low) * 1.6 < best) {
                    best = cost + (high - low) * 1.6;
                    pick = mid;
                }
            }
        }
        BlockPos chosen = pick == null ? plan : pick;
        feud.field = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, chosen);
        feud.settled = true;
    }

    // =====================================================================================
    // Die Schlacht
    // =====================================================================================

    private static void fight(ServerLevel level, Feud feud) {
        List<ServerPlayer> near = FieldBattle.audience(level, feud, 170.0);
        if (near.isEmpty() || !level.isPositionEntityTicking(feud.field)) {
            feud.alone += 20;
            if (feud.alone > 900) {
                FieldBattle.disband(level, feud);
                decide(level, feud);
            }
            return;
        }
        feud.alone = 0;
        long stood = level.getGameTime() - feud.drawn;
        if (!feud.charged) {
            if (stood % 100 < 20) {
                FieldBattle.prelude(level, feud);
            }
            if (clock(level) >= feud.due && stood >= 320L || stood > DRAWN + 600L) {
                BattleActs.signal(level, feud);
            }
            FieldBattle.second(level, feud);
            return;
        }
        int winner = FieldBattle.second(level, feud);
        if (winner == 0 && stood > LONGEST) {
            winner = FieldBattle.men(level, feud, 1).size() + feud.leftA >= FieldBattle.men(level, feud, -1).size() + feud.leftB ? 1 : -1;
        }
        if (stood % 160 < 20) {
            noise(level, feud);
        }
        Battlefields.trample(level, feud, FieldBattle.men(level, feud, 0));
        if (winner != 0) {
            FieldBattle.end(level, feud, winner);
            finish(level, feud, winner, true);
        }
    }

    /** Niemand war dabei: Die Schlacht wird trotzdem geschlagen. Das größere Reich ist im Vorteil, wer schon verloren hat, kämpft verbissener. */
    private static void decide(ServerLevel level, Feud feud) {
        double a = 1.0 + 0.35 * Diplomacy.size(feud.a) + 0.3 * feud.winsB;
        double b = 1.0 + 0.35 * Diplomacy.size(feud.b) + 0.3 * feud.winsA;
        int winner = level.getRandom().nextDouble() * (a + b) < a ? 1 : -1;
        feud.fallenA = 10 + level.getRandom().nextInt(winner > 0 ? 8 : 18);
        feud.fallenB = 10 + level.getRandom().nextInt(winner > 0 ? 18 : 8);
        feud.deeds.clear();
        finish(level, feud, winner, false);
    }

    /** Eine Schlacht ist geschlagen. */
    private static void finish(ServerLevel level, Feud feud, int winner, boolean seen) {
        if (winner > 0) {
            feud.winsA++;
        } else {
            feud.winsB++;
        }
        long now = clock(level);
        Battlefields.after(level, feud, seen, winner);
        if (feud.civil()) {
            // es ging um den Thron: Diese eine Schlacht entscheidet alles
            settleAccounts(level, feud, winner);
            io.github.sirschrolli.kingdomsatwar.war.fall.Strifes.decided(level, feud, winner, concerned(level, feud));
            close(level, book(level), feud);
            return;
        }
        Component text = Component.translatable("feud.kingdomsatwar.won." + (seen ? "seen" : "far"), feud.realm(winner).displayName(), feud.realm(-winner).shortName(),
                feud.fallenA + feud.fallenB, Math.max(feud.winsA, feud.winsB) + " : " + Math.min(feud.winsA, feud.winsB)).withStyle(ChatFormatting.GOLD);
        tell(level, feud, text);
        io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins.plunder(level, feud.realm(-winner), feud.realm(winner));
        io.github.sirschrolli.kingdomsatwar.war.fall.Hold.shake(level, feud.realm(-winner), 12, io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Cause.DEFEAT);
        settleAccounts(level, feud, winner);
        if (Math.max(feud.winsA, feud.winsB) >= feud.needed()) {
            conclude(level, feud, feud.winsA > feud.winsB ? 1 : -1);
            return;
        }
        feud.stage = Feud.Stage.LULL;
        feud.since = now;
        feud.due = now + DAY + Math.floorMod(1500L - now, DAY);
        tell(level, feud, Component.translatable("feud.kingdomsatwar.lull").withStyle(ChatFormatting.GRAY));
        save(level);
    }

    /** Wer für eine Seite gekämpft hat, bekommt seinen Lohn: den versprochenen, wenn sie gewonnen hat, sonst ein Dankeschön. */
    private static void settleAccounts(ServerLevel level, Feud feud, int winner) {
        for (Map.Entry<UUID, Integer> entry : feud.sides.entrySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            int deeds = feud.deeds.getOrDefault(entry.getKey(), 0);
            if (player == null || entry.getValue() == 0) {
                continue;
            }
            boolean won = entry.getValue() == winner;
            boolean fought = deeds >= 2;
            Realm realm = feud.realm(entry.getValue());
            int owed = feud.promised.getOrDefault(entry.getKey(), 0);
            if (fought) {
                feud.helped.merge(entry.getKey(), 1, Integer::sum);
                player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.deeds", deeds).withStyle(ChatFormatting.GRAY));
                Achievements.grant(player, "kingdoms/field_battle");
            }
            if (won && fought) {
                int pay = owed + Math.min(90, deeds * 5);
                Coins.give(player, pay);
                player.sendSystemMessage(Component.translatable(owed > 0 ? "feud.kingdomsatwar.paid" : "feud.kingdomsatwar.thanks", feud.called(winner), Coins.format(pay))
                        .withStyle(ChatFormatting.GREEN));
            } else if (won && owed > 0) {
                player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.absent", realm.shortName()).withStyle(ChatFormatting.RED));
            }
        }
        feud.deeds.clear();
    }

    /** Der Krieg ist aus: Die Burg des Verlierers bekommt einen neuen Herrn, und jeder erinnert sich, auf wessen Seite man stand. */
    static void conclude(ServerLevel level, Feud feud, int winner) {
        Book book = book(level);
        Realm victor = feud.realm(winner);
        Realm loser = feud.realm(-winner);
        io.github.sirschrolli.kingdomsatwar.war.fall.Hold.shake(level, loser, 16, io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Cause.DEFEAT);
        boolean falls = Vassals.take(level, loser, victor);
        tell(level, feud, Component.translatable(falls ? "feud.kingdomsatwar.end.castle" : "feud.kingdomsatwar.end.tribute", victor.displayName(), loser.displayName())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (Map.Entry<UUID, Integer> entry : feud.sides.entrySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (entry.getValue() == winner && feud.helped.getOrDefault(entry.getKey(), 0) > 0) {
                book.favours.merge(entry.getKey() + "/" + victor.id(), 1, Integer::sum);
                boolean land = gifts(level, entry.getKey()) < GIFTS;
                if (land) {
                    book.lands.merge(entry.getKey() + "/" + victor.id(), 1, Integer::sum);
                }
                if (player != null) {
                    player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.favour", victor.shortName()).withStyle(ChatFormatting.GREEN));
                    if (land) {
                        player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.land", victor.shortName(), io.github.sirschrolli.kingdomsatwar.war.TownLand.GIFT).withStyle(ChatFormatting.GREEN));
                    } else {
                        // mehr Land braucht er nicht: Dann eben Gold
                        Coins.give(player, 135);
                        player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.land.gold", victor.shortName(), Coins.format(135)).withStyle(ChatFormatting.GREEN));
                    }
                    Achievements.grant(player, "kingdoms/kingmaker");
                }
            } else if (entry.getValue() == -winner && !RealmState.of(level).atWar(victor, entry.getKey()) && !io.github.sirschrolli.kingdomsatwar.embassy.Wards.binds(level, victor, entry.getKey())) {
                Diplomacy.war(level, victor, entry.getKey());
                if (player != null) {
                    player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.grudge", victor.displayName()).withStyle(ChatFormatting.RED));
                }
            }
        }
        close(level, book, feud);
    }

    private static void close(ServerLevel level, Book book, Feud feud) {
        long now = clock(level);
        FieldBattle.forget(feud);
        book.feuds.remove(feud);
        book.rest.put(feud.a, now + 8 * DAY);
        book.rest.put(feud.b, now + 8 * DAY);
        book.rest.values().removeIf(until -> until < now);
        book.next = now + REST + level.getRandom().nextInt((int) (2 * DAY));
        save(level);
    }

    // =====================================================================================
    // Boten und Angebote
    // =====================================================================================

    private static void messengers(ServerLevel level, Feud feud, long now) {
        if (feud.round > 1) {
            return;
        }
        for (ServerPlayer player : audience(level, feud)) {
            int seen = feud.visited.getOrDefault(player.getUUID(), 0);
            for (int side : new int[] {1, -1}) {
                // erst kommt der eine, eine Weile später der andere
                long when = feud.stage == Feud.Stage.TENSION ? feud.since + (side > 0 ? 700L : 3200L) : 0L;
                if ((seen & Feud.bit(side)) == 0 && now >= when && receives(level, player) && dispatch(level, feud, side, player) != null) {
                    feud.visited.put(player.getUUID(), seen | Feud.bit(side));
                    save(level);
                    break;
                }
            }
        }
    }

    /** Findet ihn ein Bote? Unter freiem Himmel, und nicht mitten in einem Kampf. */
    private static boolean receives(ServerLevel level, ServerPlayer player) {
        return !player.isSpectator() && player.isAlive() && player.level() == level && level.canSeeSky(player.blockPosition().above())
                && player.tickCount - player.getLastHurtByMobTimestamp() > 160 && player.tickCount - player.getLastHurtMobTimestamp() > 160 && !player.isPassenger()
                && level.getEntitiesOfClass(MessengerEntity.class, player.getBoundingBox().inflate(48.0), MessengerEntity::waits).isEmpty();
    }

    /** Ein Bote macht sich auf den Weg zum Spieler: Er kommt aus der Richtung seines Reichs. */
    static @Nullable MessengerEntity dispatch(ServerLevel level, Feud feud, int side, ServerPlayer player) {
        ChunkPos seat = RealmWar.seatChunk(level.getServer().overworld(), feud.realm(side));
        double from = seat == null ? level.getRandom().nextDouble() * Math.PI * 2.0 : Math.atan2(seat.getMiddleBlockZ() - player.getZ(), seat.getMiddleBlockX() - player.getX());
        for (int tries = 0; tries < 24; tries++) {
            double a = from + (tries % 2 == 0 ? 1 : -1) * (tries / 2) * 0.28;
            double far = 25.0 - (tries % 5) * 2.5;
            BlockPos at = FieldBattle.ground(level, BlockPos.containing(player.getX() + Math.cos(a) * far, player.getY(), player.getZ() + Math.sin(a) * far));
            if (at == null || Math.abs(at.getY() - player.getY()) > 9.0 || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                continue;
            }
            MessengerEntity messenger = io.github.sirschrolli.kingdomsatwar.registry.Envoys.MESSENGER.get().create(level, EntitySpawnReason.EVENT);
            if (messenger == null) {
                return null;
            }
            messenger.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, (float) Math.toDegrees(a) + 90.0f, 0.0f);
            messenger.send(feud, side, player);
            level.addFreshEntity(messenger);
            level.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 8, 0.3, 0.5, 0.3, 0.01);
            io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("feud.kingdomsatwar.messenger.comes", feud.called(side)).withStyle(ChatFormatting.YELLOW));
            level.playSound(null, at, ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.NEUTRAL, 0.6f, 1.25f);
            return messenger;
        }
        return null;
    }

    /** Was ein Reich für seine Hilfe zahlt: eine Hälfte gleich, die andere nach der gewonnenen Schlacht. */
    static int price(Feud feud, int side, boolean haggled) {
        int lost = side > 0 ? feud.winsB : feud.winsA;
        int base = 72 + 36 * Diplomacy.size(feud.realm(side)) + 45 * lost;
        return haggled ? Math.round(base * 1.5f) : base;
    }

    static void open(ServerLevel level, ServerPlayer player, MessengerEntity messenger) {
        Feud feud = byId(level, messenger.feud());
        if (feud == null || feud.stage == Feud.Stage.BATTLE) {
            player.sendOverlayMessage(Component.translatable("feud.kingdomsatwar.messenger.late"));
            messenger.answered();
            return;
        }
        int side = messenger.side();
        int bits = feud.visited.getOrDefault(player.getUUID(), 0);
        boolean haggled = (bits & Feud.bit(side) << 2) != 0;
        int paid = feud.paid.getOrDefault(player.getUUID(), 0);
        BlockPos field = feud.field == null ? player.blockPosition() : feud.field;
        // (streitet man um einen Thron, kommt der Bote des Herrschers mit einem doppelt so großen Grund: So weiß das Fenster, wer da spricht)
        ModNetwork.send(player, new OpenFeudPayload(messenger.getId(), feud.realm(side).id(), feud.realm(-side).id(), feud.cause + (feud.civil() && side < 0 ? Feud.CIVIL : 0), price(feud, side, haggled), haggled,
                RealmState.of(level).atWar(feud.realm(side), player.getUUID()), (paid & Feud.bit(-side)) != 0, Diplomacy.size(feud.realm(side)), Diplomacy.size(feud.realm(-side)),
                (int) Math.round(Math.hypot(field.getX() - player.getX(), field.getZ() - player.getZ()))));
    }

    public static final int ACCEPT = 0;
    public static final int HAGGLE = 1;
    public static final int REFUSE = 2;

    /** Die Antwort des Spielers an den Boten. */
    public static void answer(ServerPlayer player, int entity, int choice) {
        ServerLevel level = player.level();
        if (!(level.getEntity(entity) instanceof MessengerEntity messenger) || !messenger.waits() || !player.getUUID().equals(messenger.seeks()) || messenger.distanceToSqr(player) > 100.0) {
            return;
        }
        if (messenger.errand() == MessengerEntity.TERMS) {
            io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.answer(player, messenger, choice);
            return;
        }
        if (messenger.errand() == MessengerEntity.RANSOM) {
            io.github.sirschrolli.kingdomsatwar.war.WarPlans.answer(player, messenger, choice);
            return;
        }
        Feud feud = byId(level, messenger.feud());
        if (feud == null || feud.stage == Feud.Stage.BATTLE) {
            messenger.answered();
            return;
        }
        int side = messenger.side();
        Realm realm = feud.realm(side);
        UUID id = player.getUUID();
        int bits = feud.visited.getOrDefault(id, 0);
        int asked = Feud.bit(side) << 2;
        switch (choice) {
            case ACCEPT -> {
                int pay = price(feud, side, (bits & asked) != 0);
                RealmState state = RealmState.of(level);
                if (state.atWar(realm, id)) {
                    state.makePeace(realm, id);
                    state.pact(realm, id).setPeaceAt(level.getGameTime());
                    state.save(level);
                    player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.peace", realm.shortName()).withStyle(ChatFormatting.GREEN));
                }
                Coins.give(player, pay / 2);
                feud.promised.put(id, pay - pay / 2);
                feud.sides.put(id, side);
                int paid = feud.paid.merge(id, Feud.bit(side), (x, y) -> x | y);
                player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.accepted", feud.called(side), Coins.format(pay / 2), Coins.format(pay - pay / 2)).withStyle(ChatFormatting.GREEN));
                if (paid == 3) {
                    player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.both").withStyle(ChatFormatting.DARK_RED));
                    Achievements.grant(player, "kingdoms/two_purses");
                }
                messenger.answered();
            }
            case HAGGLE -> {
                if ((bits & asked) != 0) {
                    return;
                }
                feud.visited.put(id, bits | asked);
                // je mehr auf dem Spiel steht, desto eher gibt er nach
                float yields = 0.6f + 0.1f * (side > 0 ? feud.winsB : feud.winsA);
                if (level.getRandom().nextFloat() < yields) {
                    open(level, player, messenger);
                } else {
                    player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.haggled", feud.called(side)).withStyle(ChatFormatting.RED));
                    messenger.answered();
                }
            }
            case REFUSE -> {
                player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.refused", feud.called(side)).withStyle(ChatFormatting.GRAY));
                messenger.answered();
            }
            default -> {
            }
        }
        save(level);
    }

    /** Er nahm ihr Geld und schlägt nun ihre Leute: Das verzeiht kein Reich. */
    static void betrayed(ServerLevel level, Feud feud, ServerPlayer player, int side) {
        Realm realm = feud.realm(side);
        feud.paid.computeIfPresent(player.getUUID(), (id, bits) -> bits & ~Feud.bit(side));
        feud.promised.remove(player.getUUID());
        Diplomacy.war(level, realm, player.getUUID());
        player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.betrayed", realm.displayName()).withStyle(ChatFormatting.DARK_RED));
        level.playSound(null, player.blockPosition(), ModSounds.TROOP_HORN_RETREAT.get(), SoundSource.HOSTILE, 1.2f, 0.7f);
        save(level);
    }

    /** So oft schenkt man jemandem höchstens Land. */
    public static final int GIFTS = 3;

    /** Wie oft ihm ein Reich Land geschenkt hat. */
    public static int gifts(ServerLevel level, UUID player) {
        String mine = player + "/";
        int sum = 0;
        for (Map.Entry<String, Integer> entry : book(level).lands.entrySet()) {
            sum += entry.getKey().startsWith(mine) ? entry.getValue() : 0;
        }
        return sum;
    }

    /** Darf er auf dem Land dieses Reichs Grenzsteine setzen? */
    public static boolean granted(ServerLevel level, Realm realm, UUID player) {
        return book(level).lands.containsKey(player + "/" + realm.id());
    }

    /** Das Reich schuldet ihm einen Gefallen mehr (etwa weil er eines seiner Dörfer wieder aufgebaut hat). */
    public static void owe(ServerLevel level, Realm realm, UUID player) {
        book(level).favours.merge(player + "/" + realm.id(), 1, Integer::sum);
        save(level);
    }

    /** Schuldet das Reich ihm einen Gefallen? {@code use}: Er löst ihn ein. */
    public static boolean favour(ServerLevel level, Realm realm, UUID player, boolean use) {
        Book book = book(level);
        String key = player + "/" + realm.id();
        int owed = book.favours.getOrDefault(key, 0);
        if (owed > 0 && use) {
            if (owed > 1) {
                book.favours.put(key, owed - 1);
            } else {
                book.favours.remove(key);
            }
            save(level);
        }
        return owed > 0;
    }

    // =====================================================================================
    // Kunde und Klang
    // =====================================================================================

    /** Wer davon hört: alle, die (oder deren Siedlung) in der Gegend sind. */
    static List<ServerPlayer> audience(ServerLevel level, Feud feud) {
        List<ServerPlayer> out = new ArrayList<>();
        if (feud.field == null) {
            return out;
        }
        for (ServerPlayer player : level.players()) {
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            if (feud.field.distToCenterSqr(player.getX(), feud.field.getY(), player.getZ()) < NEWS * NEWS
                    || town != null && town.hasBanner() && town.dimension() == Level.OVERWORLD && town.banner().distToCenterSqr(feud.field.getX(), town.banner().getY(), feud.field.getZ()) < 1500.0 * 1500.0) {
                out.add(player);
            }
        }
        return out;
    }

    /** Wen ein Krieg zwischen zwei Reichen etwas angeht: wer für eine Seite kämpft oder gerade am Schlachtfeld steht. (Allen anderen wird seit 2.0 nichts mehr angekündigt.) */
    private static List<ServerPlayer> concerned(ServerLevel level, Feud feud) {
        List<ServerPlayer> out = audience(level, feud);
        if (!io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
            out.removeIf(player -> feud.side(player.getUUID()) == 0 && feud.field.distToCenterSqr(player.getX(), feud.field.getY(), player.getZ()) > 140.0 * 140.0);
        }
        return out;
    }

    static void tell(ServerLevel level, Feud feud, Component text) {
        for (ServerPlayer player : concerned(level, feud)) {
            player.sendSystemMessage(text);
        }
    }

    /** Von fern: Man hört die Hörner aus der Richtung des Felds. */
    static void far(ServerLevel level, Feud feud) {
        beyond(level, feud, ModSounds.TROOP_HORN_CHARGE.get(), 0.32f, 0.7f);
    }

    /** Der Lärm der Schlacht, meilenweit. */
    private static void noise(ServerLevel level, Feud feud) {
        beyond(level, feud, ModSounds.BATTLE_FAR.get(), 0.8f, 1.0f);
    }

    private static void beyond(ServerLevel level, Feud feud, SoundEvent sound, float volume, float pitch) {
        if (feud.field == null) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            Vec3 way = Vec3.atCenterOf(feud.field).subtract(player.position()).multiply(1.0, 0.0, 1.0);
            double off = way.length();
            if (off < 95.0 || off > 800.0) {
                continue;
            }
            Vec3 at = player.getEyePosition().add(way.scale(14.0 / off));
            float loud = volume * (float) Mth.clamp(1.15 - off / 800.0, 0.1, 1.0);
            player.connection.send(new ClientboundSoundPacket(Holder.direct(sound), SoundSource.HOSTILE, at.x, at.y, at.z, loud, pitch, level.getRandom().nextLong()));
        }
    }

    // =====================================================================================
    // Für Befehle, Tests und Vorführungen
    // =====================================================================================

    /** Ein Krieg gleich hier: Das Feld liegt an diesem Ort, a zieht aus dieser Richtung heran. */
    public static Feud force(ServerLevel level, Realm a, Realm b, BlockPos field, float toward) {
        Feud feud = new Feud(UUID.randomUUID(), a, b, 0, clock(level));
        feud.field = field.immutable();
        feud.toward = toward;
        feud.settled = true;
        feud.round = 1;
        feud.stage = Feud.Stage.MARCH;
        feud.due = clock(level) + 400L;
        book(level).feuds.add(feud);
        save(level);
        return feud;
    }

    /** Dasselbe, aber um den Thron: {@code a} ist der Anwärter. */
    public static Feud forceCivil(ServerLevel level, Realm a, Realm b, BlockPos field, float toward, int cause) {
        Feud feud = new Feud(UUID.randomUUID(), a, b, Feud.CIVIL + cause, clock(level));
        feud.field = field.immutable();
        feud.toward = toward;
        feud.settled = true;
        feud.round = 1;
        feud.stage = Feud.Stage.MARCH;
        feud.due = clock(level) + 400L;
        book(level).feuds.add(feud);
        save(level);
        return feud;
    }

    /** Die Schlacht ist gleich heute, sobald jemand hinkommt (für Befehle, Tests und Vorführungen). */
    public static void hasten(ServerLevel level, Feud feud, long in) {
        feud.stage = Feud.Stage.MARCH;
        feud.round = Math.max(1, feud.round);
        feud.since = clock(level);
        feud.due = clock(level) + in;
        save(level);
    }

    /** Wer auf welcher Seite steht und dass er wirklich gekämpft hat (Tests). */
    public static void devSide(ServerLevel level, Feud feud, UUID player, int side) {
        feud.sides.put(player, side);
        feud.deeds.put(player, 5);
        save(level);
    }

    /** Diese Schlacht ist geschlagen, so ging sie aus (Tests und Befehle). */
    public static void devFinish(ServerLevel level, Feud feud, int winner) {
        FieldBattle.disband(level, feud);
        finish(level, feud, winner, false);
    }

    /** Alles vergessen (Tests). */
    public static void reset(ServerLevel level) {
        Book book = book(level);
        for (Feud feud : List.copyOf(book.feuds)) {
            FieldBattle.disband(level, feud);
        }
        book.feuds.clear();
        book.fields.clear();
        book.painted.clear();
        book.lords.clear();
        book.rest.clear();
        book.favours.clear();
        book.lands.clear();
        book.next = -1L;
        save(level);
    }
}
