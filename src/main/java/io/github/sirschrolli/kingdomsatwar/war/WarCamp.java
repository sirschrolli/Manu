package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Placed;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Heerlager vor der Siedlung (seit 2.0): eine Palisade, Zelte in den Farben der Verbündeten, ein großes Feuer und vier Stapel Vorräte.
 * Jeder verbrannte oder zerschlagene Stapel kostet das Heer Leute; wer die Wachen schlägt und alle Vorräte vernichtet, hat den Krieg
 * verhindert. Das Lager merkt sich, was vorher da war: Ist der Krieg vorbei und niemand mehr in der Nähe, sieht das Land wieder aus wie zuvor.
 */
final class WarCamp {
    private static final int RADIUS = 14;
    /** So viele Wachen hat das Lager. */
    private static final int GUARDS = 16;

    private WarCamp() {}

    /** Ein ebener, freier Platz neunzig bis hundertzwanzig Blöcke vor der Siedlung, auf der Seite, von der sie kommen ({@code null}: keiner). */
    static @Nullable BlockPos site(ServerLevel level, War war, Town town) {
        int base = war.sides.isEmpty() ? 0 : war.sides.getFirst();
        BlockPos best = null;
        int flattest = 6;
        for (double distance : new double[] {town.radius() + 42.0, town.radius() + 58.0, town.radius() + 30.0}) {
            for (int off : new int[] {0, 15, -15, 30, -30, 45, -45, 65, -65, 90, -90}) {
                double a = Math.toRadians(base + off);
                BlockPos at = war.banner.offset((int) Math.round(Math.cos(a) * distance), 0, (int) Math.round(Math.sin(a) * distance));
                int rough = roughness(level, at);
                if (rough < flattest) {
                    flattest = rough;
                    best = top(level, at);
                }
                if (flattest <= 2) {
                    return best;
                }
            }
        }
        return best;
    }

    /** Wie uneben der Platz ist (Unterschied zwischen höchstem und tiefstem Punkt; 99: ungeeignet). */
    private static int roughness(ServerLevel level, BlockPos center) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int x = -RADIUS; x <= RADIUS; x += 7) {
            for (int z = -RADIUS; z <= RADIUS; z += 7) {
                BlockPos at = center.offset(x, 0, z);
                if (!level.isLoaded(at) || Towns.of(level.getServer()).at(Level.OVERWORLD, at) != null) {
                    return 99;
                }
                BlockPos top = top(level, at);
                BlockState ground = level.getBlockState(top.below());
                if (!ground.is(BlockTags.DIRT) && !ground.is(BlockTags.SAND) && !ground.is(Blocks.SNOW_BLOCK) && !ground.is(Blocks.GRASS_BLOCK) && !ground.is(Blocks.GRAVEL)
                        && !ground.is(BlockTags.TERRACOTTA) && !ground.is(BlockTags.BASE_STONE_OVERWORLD)) {
                    return 99;
                }
                low = Math.min(low, top.getY());
                high = Math.max(high, top.getY());
            }
        }
        return high - low;
    }

    private static BlockPos top(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at).mutable();
        // unter Baumstämme und Schneedecken: der Boden selbst
        while (pos.getY() > level.getMinY() + 2 && (level.getBlockState(pos.below()).is(BlockTags.LOGS) || level.getBlockState(pos.below()).is(BlockTags.LEAVES)
                || level.getBlockState(pos.below()).canBeReplaced())) {
            pos.move(Direction.DOWN);
        }
        return pos.immutable();
    }

    /** Schlägt das Lager auf und stellt die Wachen auf. */
    static void build(ServerLevel level, War war, BlockPos center) {
        war.camp = center.immutable();
        RandomSource random = level.getRandom();
        double gate = Math.atan2(war.banner.getZ() - center.getZ(), war.banner.getX() - center.getX());
        palisade(level, war, center, gate);
        fire(level, war, center);
        int tents = Math.max(4, war.allies.size() * 2);
        for (int i = 0; i < tents; i++) {
            double a = gate + Math.PI + (i - (tents - 1) * 0.5) * (Math.PI * 1.35 / tents);
            BlockPos at = center.offset((int) Math.round(Math.cos(a) * 9.0), 0, (int) Math.round(Math.sin(a) * 9.0));
            Realm realm = war.allies.get(i % war.allies.size());
            tent(level, war, top(level, at), realm, i < war.allies.size());
        }
        for (int i = 0; i < 4; i++) {
            double a = gate + Math.PI * 0.5 + i * Math.PI / 3.0 + 0.3;
            supplies(level, war, top(level, center.offset((int) Math.round(Math.cos(a) * 5.4), 0, (int) Math.round(Math.sin(a) * 5.4))), i);
        }
        for (int i = 0; i < war.allies.size(); i++) {
            double a = gate + (i - (war.allies.size() - 1) * 0.5) * 0.5;
            standard(level, war, top(level, center.offset((int) Math.round(Math.cos(a) * 11.0), 0, (int) Math.round(Math.sin(a) * 11.0))), war.allies.get(i), gate);
        }
        // die Wachen: zwei am Tor, die anderen gehen um
        List<WarriorRole> roles = Muster.troop(war.leader(), GUARDS, 2, WarLessons.of(level, war.player), random);
        for (int i = 0; i < roles.size(); i++) {
            double a = i < 3 ? gate + (i - 1) * 0.16 : random.nextDouble() * Math.PI * 2.0;
            double r = i < 3 ? 12.0 : 3.5 + random.nextDouble() * 7.0;
            BlockPos spot = WarPlans.ground(level, center.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r)));
            RealmWarriorEntity man = WarPlans.muster(level, war, roles.get(i).mounted() ? WarriorRole.HALBERDIER : roles.get(i), war.allies.get(i % war.allies.size()),
                    spot == null ? center.above() : spot);
            if (man != null) {
                man.setRaidGoal(man.blockPosition());
            }
        }
        KingdomsAtWar.LOGGER.info("Heerlager bei {} mit {} Zelten und {} Wachen", center.toShortString(), tents, war.men.size());
    }

    /** Setzt einen Block und merkt sich, was vorher da war. Was jemand gebaut hat (oder Truhen und dergleichen), bleibt unberührt. */
    private static boolean put(ServerLevel level, War war, BlockPos pos, BlockState state) {
        BlockState before = level.getBlockState(pos);
        if (before == state || before.hasBlockEntity() || !before.canBeReplaced() && !before.is(BlockTags.LEAVES) && !before.is(BlockTags.LOGS) && !before.is(BlockTags.FLOWERS)) {
            return false;
        }
        war.blocks.add(new Placed(pos.immutable(), before, state));
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return true;
    }

    private static void palisade(ServerLevel level, War war, BlockPos center, double gate) {
        int posts = 84;
        BlockPos last = BlockPos.ZERO;
        for (int i = 0; i < posts; i++) {
            double a = Math.PI * 2.0 * i / posts;
            double off = Math.abs(Math.atan2(Math.sin(a - gate), Math.cos(a - gate)));
            if (off < 0.17) {
                continue;                                                                   // das Tor
            }
            BlockPos at = top(level, center.offset((int) Math.round(Math.cos(a) * RADIUS), 0, (int) Math.round(Math.sin(a) * RADIUS)));
            if (at.getX() == last.getX() && at.getZ() == last.getZ()) {
                continue;
            }
            last = at;
            boolean tall = i % 6 == 0 || off < 0.26;
            put(level, war, at, Blocks.SPRUCE_LOG.defaultBlockState());
            put(level, war, at.above(), Blocks.SPRUCE_LOG.defaultBlockState());
            if (tall) {
                put(level, war, at.above(2), Blocks.SPRUCE_LOG.defaultBlockState());
                put(level, war, at.above(3), i % 12 == 0 || off < 0.26 ? Blocks.LANTERN.defaultBlockState() : Blocks.SPRUCE_FENCE.defaultBlockState());
            } else {
                put(level, war, at.above(2), Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
    }

    private static void fire(ServerLevel level, War war, BlockPos center) {
        put(level, war, center, Blocks.CAMPFIRE.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos seat = top(level, center.relative(side, 3));
            Direction along = side.getClockWise();
            for (int i = -1; i <= 1; i++) {
                put(level, war, top(level, seat.relative(along, i)), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis()));
            }
        }
    }

    /** Ein Zelt aus Wolle in den Farben des Reichs: groß mit vier Pfosten für die Herren, sonst ein einfaches Satteldach. */
    private static void tent(ServerLevel level, War war, BlockPos at, Realm realm, boolean grand) {
        BlockState field = Blocks.WOOL.pick(realm.field()).defaultBlockState();
        BlockState charge = Blocks.WOOL.pick(realm.charge()).defaultBlockState();
        if (grand) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    int edge = Math.max(Math.abs(x), Math.abs(z));
                    BlockState cloth = (x + z & 1) == 0 ? field : charge;
                    if (edge == 2) {
                        boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                        for (int y = 0; y < 3; y++) {
                            if (corner) {
                                put(level, war, at.offset(x, y, z), Blocks.SPRUCE_FENCE.defaultBlockState());
                            } else if (!(z == 0 && x != 0 || x == 0 && z != 0) || y == 2) {
                                put(level, war, at.offset(x, y, z), y == 2 ? charge : field);
                            }
                        }
                        put(level, war, at.offset(x, 3, z), cloth);
                    } else if (edge == 1) {
                        put(level, war, at.offset(x, 4, z), cloth);
                        put(level, war, at.offset(x, 0, z), Blocks.CARPET.pick(realm.field()).defaultBlockState());
                    } else {
                        put(level, war, at.offset(x, 5, z), field);
                        put(level, war, at.offset(x, 6, z), Blocks.SPRUCE_FENCE.defaultBlockState());
                    }
                }
            }
            return;
        }
        for (int z = -2; z <= 2; z++) {
            put(level, war, at.offset(-2, 0, z), field);
            put(level, war, at.offset(2, 0, z), field);
            put(level, war, at.offset(-1, 1, z), z % 2 == 0 ? field : charge);
            put(level, war, at.offset(1, 1, z), z % 2 == 0 ? field : charge);
            put(level, war, at.offset(0, 2, z), field);
        }
        put(level, war, at.offset(-1, 0, 1), Blocks.HAY_BLOCK.defaultBlockState());
        put(level, war, at.offset(1, 0, -1), Blocks.BARREL.defaultBlockState());
    }

    /** Ein Stapel Vorräte: ein Fass zwischen Heuballen. Fehlt das Fass, ist er verloren. */
    private static void supplies(ServerLevel level, War war, BlockPos at, int number) {
        put(level, war, at.east(), Blocks.HAY_BLOCK.defaultBlockState());
        put(level, war, at.south(), Blocks.HAY_BLOCK.defaultBlockState());
        put(level, war, at.west(), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
        if (put(level, war, at, Blocks.BARREL.defaultBlockState())) {
            put(level, war, at.above(), Blocks.HAY_BLOCK.defaultBlockState());
            war.supplies.add(at.immutable());
            if (level.getBlockEntity(at) instanceof RandomizableContainerBlockEntity barrel) {
                barrel.setLootTable(io.github.sirschrolli.kingdomsatwar.loot.ModLootTables.REALM_STORES, level.getSeed() ^ at.asLong() ^ number);
            }
        }
    }

    /** Eine Stange mit dem Banner des Reichs. */
    private static void standard(ServerLevel level, War war, BlockPos at, Realm realm, double gate) {
        for (int y = 0; y < 3; y++) {
            put(level, war, at.above(y), Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        float yaw = (float) Math.toDegrees(gate) - 90.0f;
        BlockPos top = at.above(3);
        if (put(level, war, top, realm.standingBanner().defaultBlockState().setValue(BannerBlock.ROTATION, net.minecraft.world.level.block.state.properties.RotationSegment.convertToSegment(yaw)))) {
            RealmVillages.paint(level, top, realm.banner(level.registryAccess()));
        }
    }

    /** Sieht nach den Vorräten: Wie viele Stapel sind seit dem letzten Mal verloren gegangen? */
    static int burnt(ServerLevel level, War war) {
        int lost = 0;
        for (Iterator<BlockPos> it = war.supplies.iterator(); it.hasNext();) {
            BlockPos at = it.next();
            if (level.isLoaded(at) && !level.getBlockState(at).is(Blocks.BARREL)) {
                it.remove();
                lost++;
                level.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 30, 0.5, 0.6, 0.5, 0.03);
                level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0f, 0.7f);
            }
        }
        return lost;
    }

    /** Der Krieg ist vorbei: Das Lager wird abgebrochen, sobald niemand mehr in der Nähe ist ({@link #restore}). */
    static void strike(ServerLevel level, War war) {
        if (!war.blocks.isEmpty()) {
            List<Placed> back = new ArrayList<>(war.blocks);
            Collections.reverse(back);
            WarPlans.state(level).ruins.addAll(back);
            war.blocks.clear();
        }
        war.camp = null;
        war.supplies.clear();
    }

    /** Stellt das Land wieder her, wo gerade niemand hinsieht. Was jemand inzwischen verändert hat, bleibt. */
    static void restore(ServerLevel level, boolean atOnce) {
        List<Placed> ruins = WarPlans.state(level).ruins;
        if (ruins.isEmpty()) {
            return;
        }
        boolean changed = false;
        int budget = atOnce ? Integer.MAX_VALUE : 400;
        for (Iterator<Placed> it = ruins.iterator(); it.hasNext() && budget > 0;) {
            Placed placed = it.next();
            if (!level.isLoaded(placed.pos()) || !atOnce && !WarPlans.near(level, placed.pos(), 40.0).isEmpty()) {
                continue;
            }
            budget--;
            BlockState now = level.getBlockState(placed.pos());
            if (now.is(placed.now().getBlock())) {
                level.setBlock(placed.pos(), placed.before(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
            it.remove();
            changed = true;
        }
        if (changed) {
            WarPlans.save(level);
        }
    }

    static Vec3 middle(BlockPos pos) {
        return Vec3.atCenterOf(pos);
    }
}
