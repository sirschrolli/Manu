package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleWreckBlock;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Placed;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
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
                if (!natural(level.getBlockState(top.below()))) {
                    return 99;
                }
                low = Math.min(low, top.getY());
                high = Math.max(high, top.getY());
            }
        }
        return high - low;
    }

    /** Gewachsener Boden (nichts Gebautes)? */
    private static boolean natural(BlockState ground) {
        return ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.GRAVEL)
                || ground.is(BlockTags.TERRACOTTA) || ground.is(BlockTags.BASE_STONE_OVERWORLD);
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
        // hinten die runden Zelte der Herren, je Verbündeter eins; an den Seiten die Leinenzelte der Leute
        // (der Anführer in der Mitte, im größten)
        int lords = war.allies.size();
        for (int i = 0; i < lords; i++) {
            int place = i == 0 ? 0 : i % 2 == 1 ? (i + 1) / 2 : -i / 2;
            double a = gate + Math.PI + place * 1.02 - (lords % 2 == 0 ? 0.35 : 0.0);
            pavilion(level, war, top(level, center.offset((int) Math.round(Math.cos(a) * 8.4), 0, (int) Math.round(Math.sin(a) * 8.4))), war.allies.get(i), center, i == 0 ? 3 : 2);
        }
        int tents = 0;
        for (int side = -1; side <= 1; side += 2) {
            for (double a = 0.62; a < 2.6; a += 0.3) {
                tents += tent(level, war, center, gate + side * a, 10.6) ? 1 : 0;           // (wo ein Herrenzelt steht, ist kein Platz)
            }
        }
        for (int i = 0; i < 4; i++) {
            BlockPos at = null;
            for (int attempt = 0; attempt < 14 && at == null; attempt++) {
                // (nie auf dem Dach eines Zelts: lieber ein Stück weiter zum Tor hin)
                double a = gate + (i < 2 ? -1.0 : 1.0) * (0.8 + (i % 2) * 0.85 - (attempt / 2) * 0.1);
                double r = attempt % 2 == 0 ? 6.0 : 7.4;
                BlockPos spot = top(level, center.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r)));
                boolean free = true;
                for (BlockPos pos : List.of(spot, spot.east(), spot.south(), spot.west())) {
                    free &= natural(level.getBlockState(top(level, pos).below())) && level.canSeeSky(top(level, pos));
                }
                at = free ? spot : null;
            }
            if (at != null) {
                supplies(level, war, at, i);
            }
        }
        for (int i = 0; i < war.allies.size(); i++) {
            double a = gate + (i - (war.allies.size() - 1) * 0.5) * 0.5;
            standard(level, war, top(level, center.offset((int) Math.round(Math.cos(a) * 11.0), 0, (int) Math.round(Math.sin(a) * 11.0))), war.allies.get(i), gate);
        }
        // die Wachen: zwei am Tor, die anderen gehen um
        List<WarriorRole> roles = Muster.troop(war.leader(), GUARDS, 2, WarLessons.of(level, war.player), random);
        // (nie auf einem Dach, im Feuer oder in einem Zelt)
        Set<Long> built = new HashSet<>();
        for (Placed placed : war.blocks) {
            built.add(BlockPos.asLong(placed.pos().getX(), 0, placed.pos().getZ()));
        }
        for (int i = 0; i < roles.size(); i++) {
            BlockPos spot = null;
            for (int attempt = 0; attempt < 24 && spot == null; attempt++) {
                double a = i < 3 ? gate + (i - 1) * 0.16 + (random.nextDouble() - 0.5) * 0.02 * attempt : random.nextDouble() * Math.PI * 2.0;
                double r = i < 3 ? 12.0 : 3.5 + random.nextDouble() * 7.5;
                BlockPos at = center.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
                spot = built.contains(BlockPos.asLong(at.getX(), 0, at.getZ())) ? null : WarPlans.ground(level, at);
            }
            RealmWarriorEntity man = WarPlans.muster(level, war, roles.get(i).mounted() || roles.get(i).flies() ? WarriorRole.HALBERDIER : roles.get(i), war.allies.get(i % war.allies.size()),
                    spot == null ? top(level, center.offset((int) Math.round(Math.cos(gate) * 12.0), 0, (int) Math.round(Math.sin(gate) * 12.0))) : spot);
            if (man != null) {
                man.setRaidGoal(man.blockPosition());
            }
        }
        KingdomsAtWar.LOGGER.info("Heerlager bei {} mit {} Zelten und {} Wachen", center.toShortString(), tents, war.men.size());
    }

    /** Setzt einen Block und merkt sich, was vorher da war. Was jemand gebaut hat (oder Truhen und dergleichen), bleibt unberührt. */
    static boolean put(ServerLevel level, War war, BlockPos pos, BlockState state) {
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

    /**
     * Das runde Zelt eines Herrn: Wände und Spitzdach in Streifen, die von der Spitze bis zum Boden laufen, das Dach steht einen Block über
     * (Teppiche auf jeder Stufe machen es glatt), der Eingang zum Feuer hin; oben weht das Banner des Reichs, drinnen Teppich, Kartentisch,
     * Fass und Licht. {@code size}: Halbmesser der Wand (der Anführer hat das größere Zelt).
     */
    private static void pavilion(ServerLevel level, War war, BlockPos at, Realm realm, BlockPos fire, int size) {
        BlockState field = Blocks.WOOL.pick(realm.field()).defaultBlockState();
        BlockState charge = Blocks.WOOL.pick(realm.charge()).defaultBlockState();
        BlockState fieldRug = Blocks.CARPET.pick(realm.field()).defaultBlockState();
        BlockState chargeRug = Blocks.CARPET.pick(realm.charge()).defaultBlockState();
        double door = Math.atan2(fire.getZ() - at.getZ(), fire.getX() - at.getX());
        int eave = size + 1;
        for (int x = -eave; x <= eave; x++) {
            for (int z = -eave; z <= eave; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > eave + 0.45) {
                    continue;
                }
                int ring = Math.max(0, (int) Math.ceil(r - 0.45));
                double a = Math.atan2(z, x);
                boolean stripe = ring == 0 || Math.floorMod((int) Math.floor((a - door) * 4.0 / Math.PI + 0.5), 2) == 0;
                BlockState cloth = stripe ? field : charge;
                BlockState rug = stripe ? fieldRug : chargeRug;
                if (ring == size) {
                    double off = Math.abs(Math.atan2(Math.sin(a - door), Math.cos(a - door)));
                    for (int y = 0; y < 3; y++) {
                        if (off > 1.25 / size) {
                            put(level, war, at.offset(x, y, z), cloth);
                        }
                    }
                    for (int y = -1; y >= -3 && level.getBlockState(at.offset(x, y, z)).canBeReplaced(); y--) {
                        put(level, war, at.offset(x, y, z), cloth);                           // am Hang reicht die Wand bis zum Boden
                    }
                } else if (ring < size) {
                    put(level, war, at.offset(x, 0, z), rug);
                }
                // das Dach: je Stufe ein Ring weniger, obenauf ein Teppich
                int up = 3 + eave - ring;
                put(level, war, at.offset(x, up, z), cloth);
                if (ring == eave - 1) {
                    put(level, war, at.offset(x, up - 1, z), cloth);                          // die Wand schließt an das Dach an
                }
                if (ring > 0) {
                    put(level, war, at.offset(x, up + 1, z), rug);
                }
            }
        }
        // oben die Stange mit dem Banner, drinnen Licht und Hausrat (gegenüber dem Eingang)
        int top = 3 + eave;
        put(level, war, at.offset(0, top - 1, 0), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        put(level, war, at.offset(0, top + 1, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
        flag(level, war, at.offset(0, top + 2, 0), realm, door);
        double back = size - 1.0;
        furnish(level, war, at.offset((int) Math.round(Math.cos(door + Math.PI) * back), 0, (int) Math.round(Math.sin(door + Math.PI) * back)), Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        BlockPos chest = at.offset((int) Math.round(Math.cos(door + Math.PI * 0.62) * back), 0, (int) Math.round(Math.sin(door + Math.PI * 0.62) * back));
        if (furnish(level, war, chest, Blocks.BARREL.defaultBlockState()) && level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity barrel) {
            barrel.setLootTable(io.github.sirschrolli.kingdomsatwar.loot.ModLootTables.REALM_STORES, level.getSeed() ^ chest.asLong());
        }
        // zu beiden Seiten des Eingangs brennt Licht
        for (int side = -1; side <= 1; side += 2) {
            double a = door + side * 2.2 / (eave + 1.0);
            BlockPos post = top(level, at.offset((int) Math.round(Math.cos(a) * (eave + 1.0)), 0, (int) Math.round(Math.sin(a) * (eave + 1.0))));
            put(level, war, post, Blocks.SPRUCE_FENCE.defaultBlockState());
            put(level, war, post.above(), Blocks.LANTERN.defaultBlockState());
        }
    }

    /** Stellt etwas auf den Teppich (der Teppich weicht). */
    private static boolean furnish(ServerLevel level, War war, BlockPos at, BlockState what) {
        BlockState now = level.getBlockState(at);
        for (Iterator<Placed> it = war.blocks.iterator(); it.hasNext();) {
            Placed placed = it.next();
            if (placed.pos().equals(at) && now.is(BlockTags.WOOL_CARPETS)) {
                it.remove();
                level.setBlock(at, placed.before(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                break;
            }
        }
        return put(level, war, at, what);
    }

    /** Ein Leinenzelt am Rand des Lagers, der Eingang zur Mitte hin. Gibt es dort keinen ebenen, freien Platz: keins. */
    private static boolean tent(ServerLevel level, War war, BlockPos center, double angle, double distance) {
        Direction out = Direction.getApproximateNearest(Math.cos(angle), 0.0, Math.sin(angle));
        BlockPos foot = top(level, center.offset((int) Math.round(Math.cos(angle) * distance), 0, (int) Math.round(Math.sin(angle) * distance)));
        BlockPos head = foot.relative(out);
        for (BlockPos pos : new BlockPos[] {foot, head}) {
            if (!top(level, pos).equals(pos) || !level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    || !natural(level.getBlockState(pos.below())) || !level.canSeeSky(pos)) {
                return false;
            }
        }
        BlockState state = Camps.TENT.get().defaultBlockState().setValue(AbstractBedBlock.FACING, out);
        put(level, war, head, state.setValue(AbstractBedBlock.PART, BedPart.HEAD));
        put(level, war, foot, state.setValue(AbstractBedBlock.PART, BedPart.FOOT));
        return true;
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
        flag(level, war, at.above(3), realm, gate);
    }

    /** Ein Posten an einem der Wege (Teil 10): ein Feuer, zur Siedlung hin Spanische Reiter und Schützenschilde, dahinter ein Zelt und das Banner. */
    static void post(ServerLevel level, War war, BlockPos fire, Realm realm) {
        double in = Math.atan2(war.banner.getZ() - fire.getZ(), war.banner.getX() - fire.getX());
        put(level, war, fire, Blocks.CAMPFIRE.defaultBlockState());
        BlockState wreck = io.github.sirschrolli.kingdomsatwar.registry.Warfields.BATTLE_WRECK.get().defaultBlockState().setValue(BattleWreckBlock.SEARCHED, true)
                .setValue(BattleWreckBlock.COLOR, realm.field()).setValue(BattleWreckBlock.FACING, Direction.getApproximateNearest(Math.cos(in), 0.0, Math.sin(in)));
        double[][] things = {{6.0, -3.0, 0}, {6.4, 0.0, 0}, {6.0, 3.0, 0}, {4.0, -1.6, 1}, {4.0, 1.8, 1}};
        for (double[] thing : things) {
            BlockPos at = top(level, fire.offset((int) Math.round(Math.cos(in) * thing[0] - Math.sin(in) * thing[1]), 0, (int) Math.round(Math.sin(in) * thing[0] + Math.cos(in) * thing[1])));
            if (Math.abs(at.getY() - fire.getY()) <= 3 && natural(level.getBlockState(at.below()))) {
                put(level, war, at, wreck.setValue(BattleWreckBlock.KIND, thing[2] == 0 ? BattleWreckBlock.Kind.STAKES : BattleWreckBlock.Kind.PAVISE));
            }
        }
        BlockPos pole = top(level, fire.offset((int) Math.round(-Math.cos(in) * 1.5 - Math.sin(in) * 4.0), 0, (int) Math.round(-Math.sin(in) * 1.5 + Math.cos(in) * 4.0)));
        if (Math.abs(pole.getY() - fire.getY()) <= 3 && natural(level.getBlockState(pole.below()))) {
            standard(level, war, pole, realm, in);
        }
        for (double turn : new double[] {Math.PI, Math.PI - 0.7, Math.PI + 0.7}) {
            if (tent(level, war, fire, in + turn, 5.0)) {
                break;
            }
        }
    }

    /** Das Banner des Reichs auf einer Stange. */
    private static void flag(ServerLevel level, War war, BlockPos top, Realm realm, double angle) {
        float yaw = (float) Math.toDegrees(angle) - 90.0f;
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
