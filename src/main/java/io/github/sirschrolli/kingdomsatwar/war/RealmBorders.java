package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.BorderStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.entity.BorderStoneBlockEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.registry.Borders;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.rules.Compass;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Grenzen der Reiche (seit 3.0.1). Wo die Grenze zweier Reiche eine Linie des Rasters von {@value #GRID} Blöcken kreuzt, steht
 * ein Grenzstein: vorn das Wappen des einen Reichs, hinten das des anderen, oben die Weisung längs der Grenze. Gesetzt werden die
 * Steine, sobald jemand in die Nähe kommt (so auch in alten Welten, und immer nach dem Land, wie es gerade ist) – nur auf
 * natürlichem Boden, nie im Wasser, in einer Siedlung oder auf dem abgesteckten Land eines Spielers.
 *
 * <p>Wer einen Grenzstein der Reiche bricht, begeht <b>Grenzfrevel</b>: Beide Reiche liegen danach mit ihm im Krieg (nicht im
 * Kreativmodus, und nicht ein Reich, das er erobert hat). Wer ihn anschlägt, wird gewarnt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class RealmBorders {
    /** Abstand der Linien des Rasters, an denen Grenzsteine stehen. */
    public static final int GRID = 64;
    /** Auf einem Abschnitt wird alle so viele Blöcke nachgesehen, wem das Land gehört. */
    private static final int STEP = 16;
    /** So nah muss jemand kommen, damit die Steine eines Abschnitts gesetzt werden. */
    private static final int NEAR = 96;

    private RealmBorders() {}

    /** Wem ein Ort gehört (zur Laufzeit nach den stehenden Burgen, bei der Weltentstehung nach den Sitzen). */
    @FunctionalInterface
    public interface Owners {
        Realm at(int x, int z);
    }

    /**
     * Eine Grenzmarke: wo der Stein steht, wohin seine Vorderseite zeigt ({@code front} liegt in dieser Richtung, {@code back}
     * dahinter).
     */
    public record Mark(int x, int z, Direction facing, Realm front, Realm back) {}

    // =====================================================================================
    // Das Raster
    // =====================================================================================

    /** Kennung eines Abschnitts: senkrechte (x fest) oder waagrechte Linie, ihre Nummer und die des Abschnitts darauf. */
    public static long key(boolean vertical, int line, int segment) {
        return ((long) line << 33) ^ ((long) segment & 0xFFFFFFFFL) << 1 ^ (vertical ? 1L : 0L);
    }

    private static Realm owner(Owners owners, boolean vertical, int fixed, int t) {
        return vertical ? owners.at(fixed, t) : owners.at(t, fixed);
    }

    /**
     * Wo die Grenze einen Abschnitt kreuzt. Senkrechte Linie {@code line}: x = {@code line}·{@value #GRID}, z von
     * {@code segment}·{@value #GRID} an; waagrecht entsprechend. Jede Kreuzung gehört genau einem Abschnitt.
     */
    public static List<Mark> crossings(Owners owners, boolean vertical, int line, int segment) {
        int fixed = line * GRID;
        int start = segment * GRID;
        List<Mark> out = new ArrayList<>(1);
        Realm previous = owner(owners, vertical, fixed, start);
        for (int t = start + STEP; t <= start + GRID; t += STEP) {
            Realm next = owner(owners, vertical, fixed, t);
            if (next != previous) {
                int lo = t - STEP;
                int hi = t;
                while (hi - lo > 1) {
                    int mid = Math.floorDiv(lo + hi, 2);
                    if (owner(owners, vertical, fixed, mid) == previous) {
                        lo = mid;
                    } else {
                        hi = mid;
                    }
                }
                Realm beyond = owner(owners, vertical, fixed, hi);
                out.add(mark(owners, vertical, fixed, lo, previous, beyond));
            }
            previous = next;
        }
        return out;
    }

    /**
     * Die Marke an der Kreuzung bei {@code t} (dort noch {@code before}, gleich dahinter {@code after}): Die Vorderseite zeigt zu
     * {@code before}, möglichst quer zur Grenze – dazu wird die Grenze auf einer Linie acht Blöcke daneben noch einmal gesucht.
     */
    private static Mark mark(Owners owners, boolean vertical, int fixed, int t, Realm before, Realm after) {
        int other = fixed + 8;
        Integer found = null;
        Realm last = owner(owners, vertical, other, t - 16);
        for (int s = t - 14; s <= t + 16; s += 2) {
            Realm here = owner(owners, vertical, other, s);
            if (last == before && here != before) {
                found = s - 1;
                break;
            }
            last = here;
        }
        Direction facing;
        if (vertical) {
            // vorher = Norden (kleineres z); die Grenze läuft (8, dz), zu „vorher“ zeigt (dz, -8)
            int dz = found == null ? 0 : found - t;
            facing = Math.abs(dz) > 8 ? (dz > 0 ? Direction.EAST : Direction.WEST) : Direction.NORTH;
            return new Mark(fixed, t, facing, before, after);
        }
        // vorher = Westen (kleineres x); die Grenze läuft (dx, 8), zu „vorher“ zeigt (-8, dx)
        int dx = found == null ? 0 : found - t;
        facing = Math.abs(dx) > 8 ? (dx > 0 ? Direction.SOUTH : Direction.NORTH) : Direction.WEST;
        return new Mark(t, fixed, facing, before, after);
    }

    // =====================================================================================
    // Steine setzen
    // =====================================================================================

    private enum Outcome { PLACED, SKIPPED, NOT_LOADED }

    /** Die erledigten Abschnitte als Menge – zu der gespeicherten Liste, aus der sie stammt (nicht gespeichert). */
    private static @Nullable List<Long> doneList;
    private static Set<Long> doneSet = new HashSet<>();

    /** Alle zwei Sekunden (aus {@link RealmWar}): die Grenzsteine rings um jeden Spieler setzen. */
    static void tick(ServerLevel level) {
        if (level.players().isEmpty()) {
            return;
        }
        List<Long> saved = level.getData(ModAttachments.BORDER_MARKS);
        if (saved != doneList) {
            doneSet = new HashSet<>(saved);
            doneList = saved;
        }
        Set<Long> done = doneSet;
        int before = done.size();
        Owners owners = (x, z) -> RealmMap.owner(level, x, z);
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            int px = player.getBlockX();
            int pz = player.getBlockZ();
            for (int dir = 0; dir < 2; dir++) {
                boolean vertical = dir == 0;
                int fixedCenter = vertical ? px : pz;
                int alongCenter = vertical ? pz : px;
                for (int line = Math.floorDiv(fixedCenter - NEAR, GRID); line <= Math.floorDiv(fixedCenter + NEAR, GRID); line++) {
                    for (int seg = Math.floorDiv(alongCenter - NEAR, GRID); seg <= Math.floorDiv(alongCenter + NEAR, GRID); seg++) {
                        long key = key(vertical, line, seg);
                        if (done.contains(key)) {
                            continue;
                        }
                        List<Mark> marks = crossings(owners, vertical, line, seg);
                        if (marks.isEmpty()) {
                            continue;
                        }
                        boolean complete = true;
                        for (Mark mark : marks) {
                            complete &= place(level, mark) != Outcome.NOT_LOADED;
                        }
                        if (complete) {
                            done.add(key);
                        }
                    }
                }
            }
        }
        if (done.size() != before) {
            List<Long> updated = List.copyOf(done);
            level.setData(ModAttachments.BORDER_MARKS, updated);
            doneList = updated;
        }
    }

    /** Setzt den Stein einer Marke, wenn der Platz es zulässt (auch für Tests). Gibt zurück, ob er steht. */
    public static boolean placeMark(ServerLevel level, Mark mark) {
        return place(level, mark) == Outcome.PLACED;
    }

    /** Den Stein einer Marke setzen – auf natürlichem Boden an der Kreuzung oder gleich daneben. */
    private static Outcome place(ServerLevel level, Mark mark) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (!level.hasChunk((mark.x() + dx) >> 4, (mark.z() + dz) >> 4)) {
                    return Outcome.NOT_LOADED;
                }
            }
        }
        BlockPos at = new BlockPos(mark.x(), 0, mark.z());
        if (Towns.of(level.getServer()).at(level.dimension(), at) != null || TownLand.at(level, at) != null) {
            return Outcome.SKIPPED;
        }
        int[][] tries = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int[] offset : tries) {
            BlockPos spot = spot(level, mark.x() + offset[0], mark.z() + offset[1]);
            if (spot != null) {
                set(level, spot, mark.facing(), mark.front().id(), mark.back().id(), null);
                return Outcome.PLACED;
            }
        }
        return Outcome.SKIPPED;
    }

    /** Setzt einen Grenzstein mit beiden Seiten (für die Reiche, das eigene Land und die Vorführung). */
    public static void set(ServerLevel level, BlockPos pos, Direction facing, String front, String back, @Nullable UUID town) {
        level.setBlock(pos, Borders.BORDER_STONE.get().defaultBlockState().setValue(BorderStoneBlock.FACING, facing), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof BorderStoneBlockEntity stone) {
            stone.setTown(town);
            stone.setSides(front, back);
        }
    }

    /**
     * Ein Platz auf natürlichem Boden: darunter Erde, Sand, Kies, Stein oder Schnee (kein Weg, keine Planke), der Platz frei oder
     * mit Gras bewachsen, kein Wasser, und ringsum nichts Gebautes.
     */
    public static @Nullable BlockPos spot(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos pos = new BlockPos(x, top, z);
        BlockState ground = level.getBlockState(pos.below());
        if (!natural(ground) || !ground.getFluidState().isEmpty() || !ground.isFaceSturdy(level, pos.below(), Direction.UP)) {
            return null;
        }
        BlockState here = level.getBlockState(pos);
        if (!(here.isAir() || wild(here) && !here.is(BlockTags.CROPS) && !(here.getBlock() instanceof DoublePlantBlock))) {
            return null;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockState near = level.getBlockState(pos.offset(dx, dy, dz));
                    if (!near.isAir() && !wild(near) && !natural(near) && !near.is(BlockTags.LEAVES) && !near.is(BlockTags.LOGS)) {
                        return null;
                    }
                    if (!near.getFluidState().isEmpty()) {
                        return null;
                    }
                }
            }
        }
        return pos;
    }

    /** Was wild wächst: Gras, Farn, Blumen, Büsche, Setzlinge, Pilze, Schnee (ein Feld aber nicht: Feldfrüchte sind Gebautes). */
    private static boolean wild(BlockState state) {
        return state.getFluidState().isEmpty() && !state.is(BlockTags.CROPS)
                && (state.canBeReplaced() || state.getBlock() instanceof VegetationBlock || state.is(BlockTags.FLOWERS)
                        || state.is(BlockTags.SAPLINGS) || state.is(Blocks.SNOW));
    }

    /** Gewachsener Boden: Erde und Gras, Sand, Kies, Ton, Schnee, Fels und Terrakotta der Tafelberge. */
    private static boolean natural(BlockState state) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.CLAY)
                || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.CALCITE);
    }

    // =====================================================================================
    // Rechtsklick, Warnung und Grenzfrevel
    // =====================================================================================

    /** Wessen Land eine Seite ist, als Text: das Reich, oder „Land von Siedlung (Herr)“. */
    public static Component sideName(ServerLevel level, String side) {
        if (side.startsWith(BorderStoneBlockEntity.TOWN_PREFIX)) {
            Town town = town(level, side);
            return town == null ? Component.translatable("border.kingdomsatwar.unknown")
                    : Component.translatable("border.kingdomsatwar.town", town.name(), town.ownerName()).withStyle(ChatFormatting.GOLD);
        }
        // (das Reich von damals gibt es vielleicht nicht mehr)
        return io.github.sirschrolli.kingdomsatwar.war.fall.Successions.now(Realm.byId(side)).displayName();
    }

    private static @Nullable Town town(ServerLevel level, String side) {
        try {
            return Towns.of(level.getServer()).byId(UUID.fromString(side.substring(BorderStoneBlockEntity.TOWN_PREFIX.length())));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Rechtsklick: „Grenzstein – Norden: Grafschaft Eschenau · Süden: Herzogtum Hohenrode“. */
    public static void describe(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BorderStoneBlockEntity stone)) {
            return;
        }
        Direction facing = level.getBlockState(pos).getValue(BorderStoneBlock.FACING);
        if (stone.front().isEmpty() && stone.back().isEmpty()) {
            player.sendSystemMessage(Component.translatable("border.kingdomsatwar.blank").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Component front = side(level, facing, stone.front());
        Component back = side(level, facing.getOpposite(), stone.back());
        player.sendSystemMessage(Component.translatable("border.kingdomsatwar.describe", front, back).withStyle(ChatFormatting.GRAY));
        level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.6f, 0.8f);
        if (stone.betweenRealms()) {
            io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/border_stone");
        }
    }

    private static Component side(ServerLevel level, Direction direction, String side) {
        Component where = Compass.describe(direction.getStepX(), direction.getStepZ());
        Component who = side.isEmpty() ? Component.translatable("border.kingdomsatwar.unknown") : sideName(level, side);
        return Component.translatable("border.kingdomsatwar.side", where, who);
    }

    /** Die Reiche eines Grenzsteins, die ein Grenzfrevel dieses Spielers in den Krieg treibt. */
    static List<Realm> offended(ServerLevel level, ServerPlayer player, BorderStoneBlockEntity stone) {
        List<Realm> out = new ArrayList<>(2);
        if (player.isCreative() || player.isSpectator() || level.dimension() != Level.OVERWORLD) {
            return out;
        }
        RealmState state = RealmState.of(level);
        for (String side : new String[] {stone.front(), stone.back()}) {
            if (side.isEmpty() || side.startsWith(BorderStoneBlockEntity.TOWN_PREFIX)) {
                continue;
            }
            Realm realm = io.github.sirschrolli.kingdomsatwar.war.fall.Successions.now(Realm.byId(side));
            if (!out.contains(realm) && !(state.isConquered(realm) && player.getUUID().equals(state.conqueror(realm)))) {
                out.add(realm);
            }
        }
        return out;
    }

    /** Grenzfrevel: Wer einen Grenzstein der Reiche bricht, liegt mit beiden Reichen im Krieg. */
    public static void desecrate(ServerLevel level, ServerPlayer player, BorderStoneBlockEntity stone) {
        List<Realm> realms = offended(level, player, stone);
        if (realms.isEmpty()) {
            return;
        }
        RealmState state = RealmState.of(level);
        for (Realm realm : realms) {
            boolean already = state.atWar(realm, player.getUUID());
            Diplomacy.war(level, realm, player.getUUID());
            if (!already) {
                player.sendSystemMessage(Component.translatable("border.kingdomsatwar.desecrated", realm.displayName()).withStyle(ChatFormatting.RED));
            }
        }
        state.save(level);
        level.playSound(null, stone.getBlockPos(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.2f, 1.3f);
        KingdomsAtWar.LOGGER.info("Grenzfrevel: {} bricht den Grenzstein bei {}", player.getName().getString(), stone.getBlockPos());
    }

    /** Wann jeder Spieler zuletzt gewarnt wurde (nicht gespeichert). */
    private static final Map<UUID, Long> WARNED = new HashMap<>();

    /** Wer einen Grenzstein der Reiche anschlägt, wird gewarnt, ehe er ihn bricht. */
    @SubscribeEvent
    static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)
                || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !(level.getBlockEntity(event.getPos()) instanceof BorderStoneBlockEntity stone) || !stone.betweenRealms()) {
            return;
        }
        List<Realm> realms = offended(level, player, stone);
        realms.removeIf(realm -> RealmState.of(level).atWar(realm, player.getUUID()));
        long now = level.getGameTime();
        Long last = WARNED.get(player.getUUID());
        if (realms.isEmpty() || last != null && now - last < 100L) {
            return;
        }
        WARNED.put(player.getUUID(), now);
        Component names = realms.size() == 1 ? realms.get(0).shortName()
                : Component.translatable("border.kingdomsatwar.and", realms.get(0).shortName(), realms.get(1).shortName());
        player.sendSystemMessage(Component.translatable("border.kingdomsatwar.warning", names).withStyle(ChatFormatting.RED), true);
    }
}
