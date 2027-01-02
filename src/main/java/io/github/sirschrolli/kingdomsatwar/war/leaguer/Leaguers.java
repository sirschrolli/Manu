package io.github.sirschrolli.kingdomsatwar.war.leaguer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.camp.Camp;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.network.LeaguerViewPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenTermsPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Aushungern (seit 2.0, Teil 10): Wer sein Feldlager vor einer Burg aufschlägt, schneidet ihr den Nachschub ab. Jeden Tag schwinden ihre Vorräte; ihre Leute werden schwächer, einige laufen
 * über. Nachschubzüge versuchen durchzukommen ({@link SupplyTrains}), in der Nacht wagt die Besatzung Ausfälle auf das Lager ({@link Sorties}). Ist nichts mehr zu essen da, hissen sie die
 * weiße Fahne, und ein Herold kommt mit seinem Angebot.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Leaguers {
    public static final long DAY = 24000L;
    /** So nah (Blöcke) muss das Lager an der Mitte der Burg stehen. */
    public static final double REACH = 170.0;
    /** So viele Zelte und Soldaten braucht es für den Anfang. */
    public static final int TENTS = 2;
    public static final int MEN = 4;
    /** So weit um den Tisch zählt alles zum Lager. */
    static final int CAMP = 40;
    /** So lange (Ticks) darf niemand vor der Burg liegen, ehe die Belagerung zu Ende ist. */
    private static final long OPEN = 9000L;
    /** So lange weht die weiße Fahne, wenn niemand antwortet. */
    private static final long WAITS = 3 * DAY;

    // Was der Spieler am Feldherrentisch tut
    public static final int VIEW = 0;
    public static final int BEGIN = 1;
    public static final int DEMAND = 2;
    public static final int LIFT = 3;
    // Was er dem Herold antwortet
    public static final int TAKE = 0;
    public static final int SUBMIT = 1;
    public static final int MERCILESS = 2;

    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    private Leaguers() {}

    // =====================================================================================
    // Was gespeichert wird
    // =====================================================================================

    public static final class Book {
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Leaguer.CODEC.listOf().optionalFieldOf("leaguers", List.of()).forGetter(b -> b.leaguers)
        ).apply(i, Book::new));

        final List<Leaguer> leaguers = new ArrayList<>();

        public Book() {}

        private Book(List<Leaguer> leaguers) {
            this.leaguers.addAll(leaguers);
        }
    }

    static Book book(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.LEAGUERS);
    }

    static void save(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        overworld.setData(ModAttachments.LEAGUERS, overworld.getData(ModAttachments.LEAGUERS));
    }

    static long clock(ServerLevel level) {
        return level.getOverworldClockTime();
    }

    public static List<Leaguer> all(ServerLevel level) {
        return List.copyOf(book(level).leaguers);
    }

    /** Die Belagerung dieser Burg. */
    public static @Nullable Leaguer of(ServerLevel level, Realm realm) {
        for (Leaguer leaguer : book(level).leaguers) {
            if (leaguer.realm.equals(realm)) {
                return leaguer;
            }
        }
        return null;
    }

    private static @Nullable Leaguer by(ServerLevel level, UUID player) {
        for (Leaguer leaguer : book(level).leaguers) {
            if (leaguer.player.equals(player)) {
                return leaguer;
            }
        }
        return null;
    }

    public static void reset(ServerLevel level) {
        for (Leaguer leaguer : List.copyOf(book(level).leaguers)) {
            close(level, leaguer);
        }
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
    }

    // =====================================================================================
    // Was andere wissen wollen
    // =====================================================================================

    /** Kommt niemand mehr in diese Burg hinein (und also auch kein Ersatz)? */
    public static boolean besieged(ServerLevel level, Realm realm) {
        return of(level, realm) != null;
    }

    /** Wie hart ihre Leute noch zuschlagen: Wer hungert, hat keine Kraft. */
    public static float strength(ServerLevel level, Realm realm) {
        Leaguer leaguer = of(level, realm);
        return leaguer == null ? 1.0f : switch (leaguer.hunger()) {
            case 0 -> 1.0f;
            case 1 -> 0.9f;
            case 2 -> 0.75f;
            default -> 0.6f;
        };
    }

    /** Weht über dieser Burg die weiße Fahne für diesen Spieler? Dann ruhen auf beiden Seiten die Waffen. */
    public static boolean truce(ServerLevel level, Realm realm, @Nullable UUID player) {
        Leaguer leaguer = of(level, realm);
        return leaguer != null && leaguer.flag && leaguer.player.equals(player);
    }

    /** Gehört diese Kennung zu einem Nachschubzug oder einem Ausfall, der noch läuft? */
    public static boolean underway(ServerLevel level, UUID raid) {
        for (Leaguer leaguer : book(level).leaguers) {
            if (raid.equals(leaguer.convoy) || raid.equals(leaguer.sortie)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Beginn und Ende
    // =====================================================================================

    /** Die nächste fremde Burg in Reichweite dieses Lagers. */
    public static @Nullable RealmCastlePiece castleNear(ServerLevel level, BlockPos camp) {
        RealmCastlePiece best = null;
        double near = REACH * REACH;
        RealmState state = RealmState.of(level);
        for (Realm realm : state.known()) {
            BlockPos center = state.castle(realm);
            if (center == null || state.isConquered(realm)) {
                continue;
            }
            double dx = center.getX() - camp.getX();
            double dz = center.getZ() - camp.getZ();
            double d = dx * dx + dz * dz;
            if (d < near && RealmWar.castle(level, realm) instanceof RealmCastlePiece piece) {
                near = d;
                best = piece;
            }
        }
        return best;
    }

    static int tents(ServerLevel level, BlockPos camp) {
        return Camp.tents(level, camp, CAMP).size();
    }

    static List<SoldierEntity> soldiers(ServerLevel level, UUID player, BlockPos camp) {
        return level.getEntitiesOfClass(SoldierEntity.class, new AABB(camp).inflate(CAMP, 24.0, CAMP), soldier -> soldier.isAlive() && player.equals(soldier.getOwnerId()));
    }

    /** Was der Belagerung noch im Weg steht ({@code null}: Sie kann beginnen). */
    private static @Nullable Component hindrance(ServerLevel level, ServerPlayer player, BlockPos table, @Nullable RealmCastlePiece piece) {
        if (piece == null) {
            return Component.translatable("leaguer.kingdomsatwar.no_castle", (int) REACH);
        }
        if (Vec3.atCenterOf(table).subtract(Vec3.atCenterOf(piece.center())).horizontalDistance() < half(piece) + 14.0) {
            return Component.translatable("leaguer.kingdomsatwar.too_close");
        }
        if (of(level, piece.realm()) != null) {
            return Component.translatable("leaguer.kingdomsatwar.taken", piece.realm().shortName());
        }
        if (by(level, player.getUUID()) instanceof Leaguer other) {
            return Component.translatable("leaguer.kingdomsatwar.elsewhere", other.realm.shortName());
        }
        if (Diplomacy.allied(level, piece.realm(), player.getUUID())) {
            return Component.translatable("leaguer.kingdomsatwar.ally", piece.realm().shortName());
        }
        if (tents(level, table) < TENTS) {
            return Component.translatable("leaguer.kingdomsatwar.tents", TENTS);
        }
        if (soldiers(level, player.getUUID(), table).size() < MEN) {
            return Component.translatable("leaguer.kingdomsatwar.men", MEN);
        }
        return null;
    }

    private static int half(RealmCastlePiece piece) {
        BoundingBox box = piece.getBoundingBox();
        return Math.max(box.getXSpan(), box.getZSpan()) / 2;
    }

    /** Für wie viele Tage eine Burg Vorräte hat: der Bergfried drei, die Stammburg sechs. */
    static float larder(Realm realm) {
        return 2.0f + Diplomacy.size(realm);
    }

    static @Nullable Leaguer begin(ServerLevel level, ServerPlayer player, BlockPos table, RealmCastlePiece piece) {
        Realm realm = piece.realm();
        long now = clock(level);
        Leaguer leaguer = new Leaguer(realm, player.getUUID());
        leaguer.camp = table.immutable();
        leaguer.castle = piece.center();
        leaguer.reach = half(piece);
        Direction south = piece.rotation().rotate(Direction.SOUTH);
        BlockPos before = piece.center().relative(south, (south.getAxis() == Direction.Axis.X ? piece.getBoundingBox().getXSpan() : piece.getBoundingBox().getZSpan()) / 2 + 5);
        BlockPos ground = ground(level, before);
        leaguer.gate = ground == null ? before : ground;
        leaguer.began = now;
        leaguer.last = now;
        leaguer.full = larder(realm);
        // (sind ihre Speicher verdorben – siehe die Diebesgilde –, reicht es nur halb so lange)
        leaguer.stores = io.github.sirschrolli.kingdomsatwar.magpie.Contacts.spoiled(level, player.getUUID(), realm) ? leaguer.full * 0.5f : leaguer.full;
        leaguer.men = soldiers(level, player.getUUID(), table).size();
        leaguer.dawn = Math.floorDiv(now, DAY);
        leaguer.night = Math.floorMod(now, DAY) > 14000L ? Math.floorDiv(now, DAY) : -1L;         // (in der ersten Nacht erst, wenn das Lager vor ihr steht)
        leaguer.train = now + 6000L + level.getRandom().nextInt(9000);
        book(level).leaguers.add(leaguer);
        RealmState state = RealmState.of(level);
        if (!state.atWar(realm, player.getUUID())) {
            Diplomacy.war(level, realm, player.getUUID());
        }
        save(level);
        title(level, leaguer, Component.translatable("leaguer.kingdomsatwar.begin.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Component.translatable("leaguer.kingdomsatwar.begin.subtitle", realm.displayName()).withStyle(ChatFormatting.GOLD));
        tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.begin", realm.shortName(), days(leaguer.stores)).withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(Component.translatable("leaguer.kingdomsatwar.begin.hint").withStyle(ChatFormatting.GRAY));
        level.playSound(null, table, ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.PLAYERS, 6.0f, 0.85f);
        KingdomsAtWar.LOGGER.info("{} belagert {} (Vorräte für {} Tage)", player.getName().getString(), realm.id(), leaguer.full);
        return leaguer;
    }

    /** Alles, was noch von der Belagerung in der Welt ist, verschwindet. */
    static void close(ServerLevel level, Leaguer leaguer) {
        book(level).leaguers.remove(leaguer);
        SupplyTrains.scatter(level, leaguer);
        Sorties.scatter(level, leaguer);
        Sorties.cool(level, leaguer, true);
        lower(level, leaguer);
        if (leaguer.herald != null && level.getEntity(leaguer.herald) instanceof MessengerEntity herald && herald.waits()) {
            herald.answered();
        }
        ServerBossEvent bar = BARS.remove(leaguer.player);
        if (bar != null) {
            bar.removeAllPlayers();
        }
        save(level);
    }

    static void lift(ServerLevel level, Leaguer leaguer, String why) {
        if (level.getServer().getPlayerList().getPlayer(leaguer.player) instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.translatable("leaguer.kingdomsatwar.lifted." + why, leaguer.realm.shortName()).withStyle(ChatFormatting.GRAY));
        }
        close(level, leaguer);
    }

    // =====================================================================================
    // Jede Sekunde
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20 != 6 || !level.tickRateManager().runsNormally()) {
            return;
        }
        Book book = book(level);
        if (book.leaguers.isEmpty() || level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) {
            return;                                                                          // (in den Spieltests läuft die Uhr von Hand: LeaguerTestAccess)
        }
        for (Leaguer leaguer : List.copyOf(book.leaguers)) {
            second(level, leaguer);
        }
        if (level.getGameTime() % 100 == 6) {
            save(level);
        }
    }

    static void second(ServerLevel level, Leaguer leaguer) {
        RealmState state = RealmState.of(level);
        long now = clock(level);
        long passed = Mth.clamp(now - leaguer.last, 0L, DAY);
        leaguer.last = now;
        if (state.isConquered(leaguer.realm)) {
            if (leaguer.player.equals(state.conqueror(leaguer.realm)) && level.getServer().getPlayerList().getPlayer(leaguer.player) instanceof ServerPlayer victor && leaguer.hunger() >= 2) {
                Achievements.grant(victor, "kingdoms/starved_out");
            }
            close(level, leaguer);
            return;
        }
        if (!leaguer.flag && !state.atWar(leaguer.realm, leaguer.player)) {
            lift(level, leaguer, "peace");
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(leaguer.player);
        if (player == null || player.level() != level) {
            return;                                                                          // (ohne den Feldherrn wartet alles)
        }
        if (level.getGameTime() % 100 < 20 && level.isPositionEntityTicking(leaguer.camp)) {
            leaguer.men = soldiers(level, leaguer.player, leaguer.camp).size();
        }
        double off = player.position().subtract(Vec3.atCenterOf(leaguer.castle)).horizontalDistance();
        bar(level, leaguer, player, off < REACH + 40.0);
        if (leaguer.flag) {
            parley(level, leaguer, player, now, off);
            return;
        }
        if (leaguer.men >= MEN || off < REACH + 30.0 && !player.isSpectator()) {
            leaguer.loose = Math.max(0L, leaguer.loose - passed * 2L);
            leaguer.stores = Math.max(0.0f, leaguer.stores - passed / (float) DAY);
        } else {
            leaguer.loose += passed;
            if (leaguer.loose > OPEN) {
                lift(level, leaguer, "open");
                return;
            }
        }
        tidings(level, leaguer, player);
        SupplyTrains.tick(level, leaguer, player, now);
        Sorties.tick(level, leaguer, player, now);
        deserters(level, leaguer, player, now);
        if (leaguer.stores <= 0.0f && !leaguer.merciless) {
            raise(level, leaguer, player);
        }
    }

    /** Was man von außen sieht, wenn drinnen das Brot knapp wird. */
    private static void tidings(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        int hunger = leaguer.hunger();
        int stage = hunger >= 2 && leaguer.stores < 0.6f ? 3 : hunger;
        if (stage > leaguer.told) {
            leaguer.told = stage;
            tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.hunger." + stage, leaguer.realm.shortName()).withStyle(ChatFormatting.GOLD));
            save(level);
        } else if (stage < leaguer.told) {
            leaguer.told = stage;                                                            // (ein Zug kam durch)
        }
    }

    /** Im Morgengrauen: Wer den Hunger nicht mehr aushält, lässt sich an einem Seil die Mauer hinunter. */
    private static void deserters(ServerLevel level, Leaguer leaguer, ServerPlayer player, long now) {
        long day = Math.floorDiv(now, DAY);
        if (day == leaguer.dawn || Math.floorMod(now, DAY) > 6000L) {
            return;
        }
        leaguer.dawn = day;
        Sorties.cool(level, leaguer, false);
        if (leaguer.hunger() < 2) {
            return;
        }
        int count = 1 + level.getRandom().nextInt(2);
        RealmState state = RealmState.of(level);
        List<RealmWarriorEntity> men = garrison(level, leaguer);
        men.removeIf(man -> man.role() == WarriorRole.LORD || man.role() == WarriorRole.CAPTAIN || man.getTarget() != null);
        int gone = 0;
        for (RealmWarriorEntity man : men) {
            if (gone >= count) {
                break;
            }
            Vec3 away = Vec3.atCenterOf(leaguer.gate).subtract(Vec3.atCenterOf(leaguer.castle)).multiply(1.0, 0.0, 1.0).normalize();
            man.snapTo(leaguer.gate.getX() + 0.5 + gone, leaguer.gate.getY(), leaguer.gate.getZ() + 0.5, man.getYRot(), 0.0f);
            man.goHome(BlockPos.containing(Vec3.atCenterOf(leaguer.gate).add(away.scale(110.0))));
            state.warriorFallen(leaguer.realm);
            gone++;
        }
        if (gone > 0) {
            state.save(level);
            tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.deserters", gone, leaguer.realm.shortName()).withStyle(ChatFormatting.YELLOW));
        }
        save(level);
    }

    /** Die Besatzung, soweit sie geladen ist. */
    static List<RealmWarriorEntity> garrison(ServerLevel level, Leaguer leaguer) {
        return level.getEntitiesOfClass(RealmWarriorEntity.class, new AABB(leaguer.castle).inflate(leaguer.reach + 6.0, 70.0, leaguer.reach + 6.0),
                man -> man.isAlive() && man.realm().equals(leaguer.realm) && man.post() != null && !man.hasYielded());
    }

    /** Wie viele Leute die Burg noch hat (die Gefallenen zählt das Reich mit). */
    static int strength(ServerLevel level, Leaguer leaguer) {
        return Math.max(0, CastlePlan.of(leaguer.realm).garrison(leaguer.realm).size() - RealmState.of(level).fallen(leaguer.realm));
    }

    private static void bar(ServerLevel level, Leaguer leaguer, ServerPlayer player, boolean near) {
        ServerBossEvent bar = BARS.computeIfAbsent(leaguer.player, id -> new ServerBossEvent(id, Component.empty(), leaguer.realm.barColor(), BossEvent.BossBarOverlay.NOTCHED_10));
        bar.setName(leaguer.flag ? Component.translatable("leaguer.kingdomsatwar.bar.flag", leaguer.realm.shortName())
                : Component.translatable("leaguer.kingdomsatwar.bar", leaguer.realm.shortName(), days(leaguer.stores)));
        bar.setProgress(leaguer.flag ? 0.0f : Mth.clamp(leaguer.stores / Math.max(0.1f, leaguer.full), 0.0f, 1.0f));
        List<ServerPlayer> watching = near || leaguer.flag ? audience(level, leaguer) : List.of();
        for (ServerPlayer old : List.copyOf(bar.getPlayers())) {
            if (!watching.contains(old) || old == player && !near) {
                bar.removePlayer(old);
            }
        }
        for (ServerPlayer one : watching) {
            if (one != player || near) {
                bar.addPlayer(one);
            }
        }
    }

    /** „2,5“ – Tage mit einer Stelle. */
    static String days(float days) {
        return String.format(Locale.GERMAN, "%.1f", Math.max(0.0f, days));
    }

    /** Wen das angeht: den Feldherrn, und wer sonst noch vor der Burg liegt (Freunde, die mithelfen). */
    static List<ServerPlayer> audience(ServerLevel level, Leaguer leaguer) {
        Vec3 castle = Vec3.atCenterOf(leaguer.castle);
        return level.getServer().getPlayerList().getPlayers().stream().filter(player -> leaguer.player.equals(player.getUUID())
                || player.level() == level && player.position().subtract(castle).horizontalDistance() < REACH + 40.0).toList();
    }

    static void tell(ServerLevel level, Leaguer leaguer, Component message) {
        for (ServerPlayer player : audience(level, leaguer)) {
            player.sendSystemMessage(message);
        }
    }

    /** Ein Fortschritt für alle, die dabei waren. */
    static void honour(ServerLevel level, Leaguer leaguer, String advancement) {
        for (ServerPlayer player : audience(level, leaguer)) {
            Achievements.grant(player, advancement);
        }
    }

    static void title(ServerLevel level, Leaguer leaguer, Component title, Component subtitle) {
        for (ServerPlayer player : audience(level, leaguer)) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        }
    }

    /** Fester Boden in dieser Spalte – oder {@code null}, wenn dort Wasser ist oder niemand sie bewegt. */
    static @Nullable BlockPos ground(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.isPositionEntityTicking(pos)) {
            return null;
        }
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
        BlockState below = level.getBlockState(top.below());
        return below.getFluidState().isEmpty() && !below.getCollisionShape(level, top.below()).isEmpty() ? top : null;
    }

    // =====================================================================================
    // Die weiße Fahne
    // =====================================================================================

    /** Über dem Tor geht die weiße Fahne hoch; ein Herold macht sich auf den Weg. */
    static void raise(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        leaguer.flag = true;
        leaguer.flagged = clock(level);
        leaguer.asked = 0L;
        SupplyTrains.scatter(level, leaguer);
        Sorties.scatter(level, leaguer);
        hoist(level, leaguer);
        for (RealmWarriorEntity man : garrison(level, leaguer)) {
            man.setTarget(null);
            if (man.fighter() != null) {
                man.fighter().order(null);
            }
        }
        for (SoldierEntity soldier : soldiers(level, leaguer.player, leaguer.camp)) {
            if (soldier.getTarget() instanceof RealmWarriorEntity) {
                soldier.setTarget(null);
            }
        }
        title(level, leaguer, Component.translatable("leaguer.kingdomsatwar.flag.title").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD),
                Component.translatable("leaguer.kingdomsatwar.flag.subtitle", leaguer.realm.displayName()).withStyle(ChatFormatting.GOLD));
        tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.flag", leaguer.realm.shortName()).withStyle(ChatFormatting.WHITE));
        level.playSound(null, leaguer.gate, ModSounds.TROOP_HORN_RETREAT.get(), SoundSource.HOSTILE, 8.0f, 0.8f);
        level.playSound(null, leaguer.gate, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 6.0f, 0.7f);
        save(level);
    }

    /** Die weiße Fahne: ein großes Tuch, das sie vorn über die Mauer hängen – oder, wo dafür kein Platz ist, eine hohe Stange über dem Tor. */
    private static void hoist(ServerLevel level, Leaguer leaguer) {
        lower(level, leaguer);
        Vec3 way = Vec3.atCenterOf(leaguer.castle).subtract(Vec3.atCenterOf(leaguer.gate));
        Direction in = Direction.getApproximateNearest(way.x, 0.0, way.z);
        Direction along = in.getClockWise();
        if (!drape(level, leaguer, in, along)) {
            mast(level, leaguer, in, along);
        }
    }

    private static boolean drape(ServerLevel level, Leaguer leaguer, Direction in, Direction along) {
        BlockPos best = null;
        double worth = Double.MAX_VALUE;
        // von außen nach innen: die erste Wand, vor der es frei hängt; möglichst mitten über dem Tor
        for (int back = 2; back <= 44 && best == null; back++) {
            for (int side = -8; side <= 5; side++) {
                for (int up = 7; up <= 24; up++) {
                    BlockPos corner = leaguer.gate.relative(in, back).relative(along, side).above(up);
                    double price = Math.abs(side + 1.5) + up * 0.45;
                    if (price < worth && level.isLoaded(corner) && hangs(level, corner, in, along)) {
                        best = corner;
                        worth = price;
                    }
                }
            }
        }
        if (best == null) {
            return false;
        }
        BlockState cloth = Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState();
        for (int x = 0; x < 4; x++) {
            for (int y = 0; y < 6; y++) {
                if (y > 0 || x == 0 || x == 3) {                                             // (unten eingeschnitten)
                    sew(level, leaguer, best.relative(along, x).above(y), cloth);
                }
            }
        }
        BlockState pole = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, along.getAxis());
        for (int x = -1; x <= 4; x++) {
            sew(level, leaguer, best.relative(along, x).above(6), pole);
        }
        return true;
    }

    /** Ist vor der Wand Platz für vier mal sechs Blöcke Tuch, und hat es fast überall Mauer hinter sich? */
    private static boolean hangs(ServerLevel level, BlockPos corner, Direction in, Direction along) {
        int backed = 0;
        for (int x = 0; x < 4; x++) {
            for (int y = 0; y < 7; y++) {
                BlockPos pos = corner.relative(along, x).above(y);
                if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.relative(in.getOpposite())).isAir()) {
                    return false;
                }
                backed += level.getBlockState(pos.relative(in)).isAir() ? 0 : 1;
            }
        }
        return backed >= 22;
    }

    private static void mast(ServerLevel level, Leaguer leaguer, Direction in, Direction along) {
        BlockPos best = null;
        double height = 0.0;
        int wall = -1;
        for (int back = 2; back <= 44 && (wall < 0 || back <= wall + 6); back++) {
            for (int side = -7; side <= 7; side++) {
                BlockPos at = leaguer.gate.relative(in, back).relative(along, side);
                if (!level.isLoaded(at)) {
                    continue;
                }
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, at);
                double up = top.getY() - leaguer.gate.getY();
                if (wall < 0 && up >= 5.0 && Math.abs(side) <= 5) {
                    wall = back;
                }
                double worth = up - Math.abs(side) * 0.7 - (wall < 0 ? 0.0 : (back - wall) * 0.8);
                if (level.getBlockState(top.below()).isFaceSturdy(level, top.below(), Direction.UP) && (best == null || worth > height)) {
                    best = top;
                    height = worth;
                }
            }
        }
        if (best == null) {
            return;
        }
        for (int y = 0; y < 9; y++) {
            sew(level, leaguer, best.above(y), Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        // das Tuch: leicht gebauscht, am Ende eingeschnitten
        BlockState cloth = Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState();
        for (int x = 1; x <= 6; x++) {
            for (int y = 0; y < 4; y++) {
                if (x < 6 || y == 0 || y == 3) {
                    BlockPos at = best.above(5 + y).relative(along, x);
                    sew(level, leaguer, x == 3 || x == 4 ? at.relative(in.getOpposite()) : at, cloth);
                }
            }
        }
    }

    private static void sew(ServerLevel level, Leaguer leaguer, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).isAir()) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            leaguer.cloth.add(pos.immutable());
        }
    }

    private static void lower(ServerLevel level, Leaguer leaguer) {
        for (BlockPos pos : leaguer.cloth) {
            BlockState now = level.getBlockState(pos);
            if (now.is(Blocks.SPRUCE_FENCE) || now.is(Blocks.STRIPPED_SPRUCE_LOG) || now.is(Blocks.WOOL.pick(DyeColor.WHITE))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        leaguer.cloth.clear();
    }

    /** Solange die Fahne weht: Der Herold sucht den Feldherrn auf. */
    private static void parley(ServerLevel level, Leaguer leaguer, ServerPlayer player, long now, double off) {
        if (now - leaguer.flagged > WAITS) {
            leaguer.flag = false;
            leaguer.stores = 0.6f;
            lower(level, leaguer);
            tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.flag.down", leaguer.realm.shortName()).withStyle(ChatFormatting.RED));
            save(level);
            return;
        }
        boolean here = leaguer.herald != null && level.getEntity(leaguer.herald) instanceof MessengerEntity herald && herald.waits();
        if (!here && off < REACH + 30.0 && !player.isSpectator() && now >= leaguer.asked) {
            leaguer.asked = now + 1200L;
            Vec3 way = Vec3.atCenterOf(leaguer.gate).subtract(player.position()).multiply(1.0, 0.0, 1.0);
            // er kommt vom Tor her: von dort selbst, wenn es nah genug ist, sonst aus dieser Richtung
            for (double far : new double[] {Math.min(way.length(), 34.0), 22.0, 14.0}) {
                BlockPos at = ground(level, BlockPos.containing(player.position().add(way.normalize().scale(far))));
                MessengerEntity herald = at == null ? null : io.github.sirschrolli.kingdomsatwar.registry.Envoys.MESSENGER.get().create(level, EntitySpawnReason.EVENT);
                if (herald == null) {
                    continue;
                }
                herald.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot() + 180.0f, 0.0f);
                herald.sue(leaguer.realm, player, MessengerEntity.TERMS);
                level.addFreshEntity(herald);
                leaguer.herald = herald.getUUID();
                player.sendSystemMessage(Component.translatable("leaguer.kingdomsatwar.herald", leaguer.realm.shortName()).withStyle(ChatFormatting.YELLOW));
                save(level);
                return;
            }
        }
    }

    /** Was sie zahlen, wenn er abzieht. */
    static int ransom(Realm realm) {
        return 90 + 90 * Diplomacy.size(realm);
    }

    /** Der Herold legt sein Angebot vor. */
    public static void terms(ServerPlayer player, MessengerEntity herald) {
        ServerLevel level = player.level();
        Leaguer leaguer = of(level, herald.realm());
        if (leaguer == null || !leaguer.flag || !leaguer.player.equals(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("feud.kingdomsatwar.messenger.late"));
            herald.answered();
            return;
        }
        ModNetwork.send(player, new OpenTermsPayload(herald.getId(), OpenTermsPayload.CASTLE, leaguer.realm.id(), RealmState.of(level).ruler(leaguer.realm), ransom(leaguer.realm),
                Diplomacy.tributePerDay(leaguer.realm), strength(level, leaguer)));
    }

    public static void answer(ServerPlayer player, MessengerEntity herald, int choice) {
        ServerLevel level = player.level();
        Leaguer leaguer = of(level, herald.realm());
        if (leaguer == null || !leaguer.flag || !leaguer.player.equals(player.getUUID())) {
            herald.answered();
            return;
        }
        Realm realm = leaguer.realm;
        RealmState state = RealmState.of(level);
        switch (choice) {
            case TAKE -> {
                RealmCastlePiece piece = RealmWar.castle(level, realm);
                if (piece == null) {
                    return;
                }
                herald.answered();
                close(level, leaguer);
                state.lordFallen(realm);
                state.save(level);
                RealmWar.conquer(level, player, piece);
                tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.done.take", realm.shortName()).withStyle(ChatFormatting.GREEN));
                honour(level, leaguer, "kingdoms/starved_out");
            }
            case SUBMIT -> {
                herald.answered();
                close(level, leaguer);
                state.makePeace(realm, player.getUUID());
                RealmState.Pact pact = state.pact(realm, player.getUUID());
                pact.setPeaceAt(level.getGameTime());
                pact.setTributary(true);
                pact.setTributeFrom(level.getGameTime());
                state.save(level);
                Coins.give(player, ransom(realm));
                tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.done.submit", realm.shortName(), Coins.format(ransom(realm)), Coins.format(Diplomacy.tributePerDay(realm)))
                        .withStyle(ChatFormatting.GREEN));
                honour(level, leaguer, "kingdoms/starved_out");
            }
            case MERCILESS -> {
                herald.answered();
                defy(level, leaguer);
                tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.done.merciless", realm.shortName()).withStyle(ChatFormatting.RED));
            }
            default -> {
            }
        }
    }

    /** Keine Gnade: Die Fahne kommt herunter, und bis zum Letzten ergibt sich niemand mehr. */
    private static void defy(ServerLevel level, Leaguer leaguer) {
        leaguer.flag = false;
        leaguer.merciless = true;
        leaguer.stores = 0.0f;
        lower(level, leaguer);
        level.playSound(null, leaguer.gate, ModSounds.TROOP_HORN_CHARGE.get(), SoundSource.HOSTILE, 8.0f, 0.8f);
        for (RealmWarriorEntity man : garrison(level, leaguer)) {
            if (man.fighter() != null) {
                man.fighter().gesture("jubelt");
            }
        }
        save(level);
    }

    /** Jemand schlägt unter der weißen Fahne nach ihren Leuten. */
    public static void struck(ServerLevel level, RealmWarriorEntity man, @Nullable UUID by) {
        if (by == null || !truce(level, man.realm(), by)) {
            return;
        }
        Leaguer leaguer = of(level, man.realm());
        if (leaguer != null) {
            defy(level, leaguer);
            if (level.getServer().getPlayerList().getPlayer(by) instanceof ServerPlayer player) {
                player.sendSystemMessage(Component.translatable("leaguer.kingdomsatwar.broken", man.realm().shortName()).withStyle(ChatFormatting.DARK_RED));
            }
        }
    }

    // =====================================================================================
    // Am Feldherrentisch
    // =====================================================================================

    public static void use(ServerPlayer player, BlockPos table, int action) {
        ServerLevel level = player.level();
        if (level.dimension() != Level.OVERWORLD || player.distanceToSqr(Vec3.atCenterOf(table)) > 12.0 * 12.0) {
            player.sendOverlayMessage(Component.translatable("leaguer.kingdomsatwar.no_castle", (int) REACH));
            return;
        }
        Leaguer mine = by(level, player.getUUID());
        RealmCastlePiece piece = mine != null ? RealmWar.castle(level, mine.realm) : castleNear(level, table);
        switch (action) {
            case BEGIN -> {
                Component hindrance = hindrance(level, player, table, piece);
                if (hindrance != null || piece == null) {
                    player.sendSystemMessage(Component.empty().append(hindrance == null ? Component.empty() : hindrance).withStyle(ChatFormatting.RED));
                } else {
                    begin(level, player, table, piece);
                }
            }
            case DEMAND -> {
                if (mine != null) {
                    demand(level, mine, player);
                }
            }
            case LIFT -> {
                if (mine != null) {
                    lift(level, mine, "order");
                    return;
                }
            }
            default -> {
            }
        }
        view(level, player, table);
    }

    /** Er fordert sie auf, das Tor zu öffnen. Je leerer die Speicher und die Mauern, desto eher hören sie zu. */
    static boolean demand(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        long now = clock(level);
        if (leaguer.flag || leaguer.merciless || now < leaguer.scorn && leaguer.scorn - now < 2 * DAY) {
            return false;
        }
        double share = leaguer.stores / Math.max(0.1f, leaguer.full);
        double yields = (0.55 - share) * 1.5 + Diplomacy.losses(level, leaguer.realm) * 0.9;
        if (level.getRandom().nextDouble() < yields) {
            raise(level, leaguer, player);
            return true;
        }
        leaguer.scorn = now + DAY;
        tell(level, leaguer, Component.translatable("leaguer.kingdomsatwar.scorn." + level.getRandom().nextInt(4), leaguer.realm.shortName()).withStyle(ChatFormatting.RED));
        level.playSound(null, leaguer.gate, SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 5.0f, 0.8f);
        save(level);
        return false;
    }

    /** Schickt dem Spieler, wie es um die Burg vor ihm steht. */
    public static void view(ServerLevel level, ServerPlayer player, BlockPos table) {
        Leaguer mine = by(level, player.getUUID());
        RealmCastlePiece piece = mine != null ? RealmWar.castle(level, mine.realm) : castleNear(level, table);
        if (piece == null) {
            player.sendOverlayMessage(Component.translatable("leaguer.kingdomsatwar.no_castle", (int) REACH).withStyle(ChatFormatting.YELLOW));
            return;
        }
        Realm realm = piece.realm();
        RealmState state = RealmState.of(level);
        BlockPos camp = mine == null ? table : mine.camp;
        int full = CastlePlan.of(realm).garrison(realm).size();
        ModNetwork.send(player, new LeaguerViewPayload(table, realm.id(), mine != null, mine == null ? larder(realm) : mine.stores, mine == null ? larder(realm) : mine.full,
                Math.max(0, full - state.fallen(realm)), full, tents(level, camp), soldiers(level, player.getUUID(), camp).size(),
                (int) Math.round(Vec3.atCenterOf(camp).subtract(Vec3.atCenterOf(piece.center())).horizontalDistance()), mine == null ? 0 : (int) ((clock(level) - mine.began) / DAY) + 1,
                mine == null ? 0 : mine.came, mine == null ? 0 : mine.caught, mine == null ? 0 : mine.sorties, mine != null && mine.flag,
                mine != null && !mine.flag && !mine.merciless && (clock(level) >= mine.scorn || mine.scorn - clock(level) > 2 * DAY), state.ruler(realm)));
    }

    // =====================================================================================
    // Für andere Teile der Mod
    // =====================================================================================

    /** Ist das ein Spieler (oder einer seiner Leute), mit dem diese Burg gerade verhandelt? */
    public static boolean parleys(ServerLevel level, Realm realm, Player player) {
        return truce(level, realm, player.getUUID());
    }
}
