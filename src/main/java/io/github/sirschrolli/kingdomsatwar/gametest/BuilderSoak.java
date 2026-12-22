package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Dauerlauf für den Baumeister (nur zum Entwickeln, mit {@code -Dkingdomsatwar.soak=TAGE} auf einem Server): gründet im natürlichen Gelände eine
 * Siedlung, gibt ihr Baustoffe und einen Bauplan nach dem anderen und schreibt auf, wann der Baumeister während der Arbeitszeit nicht
 * vorankommt – und warum. Die Spieltests stehen auf ebenem Boden; hier zeigt sich, ob er auch am Hang, unter Bäumen und nachts zurechtkommt.
 */
public final class BuilderSoak {
    private static final int DAYS = Integer.getInteger("kingdomsatwar.soak", 0);
    private static final int BUILDERS = Integer.getInteger("kingdomsatwar.soakBuilders", 1);
    private static final String WHERE = System.getProperty("kingdomsatwar.soakPos", "");
    private static final String ONLY = System.getProperty("kingdomsatwar.soakTypes", "");
    /** Ohne Fortschritt so lange (Ticks), gilt als Stillstand. */
    private static final int STALL = 300;

    private static @Nullable ServerLevel level;
    private static @Nullable Town town;
    private static final List<BuildingType> LIST = new ArrayList<>();
    private static int next;
    private static int wait = 100;
    private static Town.@Nullable Project current;
    private static int progress;
    private static int still;
    private static int reported;
    private static int workTicks;
    private static int stillTicks;
    private static int projectTicks;
    private static int done;
    private static long firstDay = -1;
    /** Ticks ohne Fortschritt (ab einer Sekunde) dieses Baus: er geht, er steht ohne Weg da, er wartet auf Baustoffe, ein anderes Ziel hat Vorrang. */
    private static final int[] GAPS = new int[4];
    private static int longest;

    private BuilderSoak() {}

    public static void init() {
        if (DAYS > 0) {
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> tick(event.getServer()));
        }
    }

    private static void tick(MinecraftServer server) {
        if (--wait > 0) {
            return;
        }
        if (town == null) {
            found(server.overworld());
            wait = 40;
            return;
        }
        ServerLevel level = BuilderSoak.level;
        Town town = BuilderSoak.town;
        if (level == null) {
            return;
        }
        long clock = level.getOverworldClockTime();
        long day = Math.floorDiv(clock, 24000L);
        if (firstDay < 0) {
            firstDay = day;
        }
        if (day - firstDay >= DAYS) {
            KingdomsAtWar.LOGGER.info("[Dauerlauf] FERTIG nach {} Tagen: {} Bauten fertig, {} Arbeitsticks, davon {} im Stillstand", DAYS, done, workTicks,
                    stillTicks);
            wait = Integer.MAX_VALUE;
            return;
        }
        if (town.projects().size() < TownManager.MAX_PROJECTS) {
            order(level, town);
        }
        watch(level, town, Math.floorMod(clock, 24000L));
    }

    // ------------------------------------------------------------------ gründen

    private static void found(ServerLevel world) {
        BlockPos near = world.getRespawnData().pos();
        if (!WHERE.isEmpty()) {
            String[] xz = WHERE.split(",");
            near = new BlockPos(Integer.parseInt(xz[0]), 64, Integer.parseInt(xz[1]));
        }
        BlockPos spot = null;
        int best = Integer.MAX_VALUE;
        for (int r = 0; r <= 10 && best > 12; r++) {
            for (int gx = -r; gx <= r; gx++) {
                for (int gz = -r; gz <= r; gz++) {
                    if (Math.max(Math.abs(gx), Math.abs(gz)) != r) {
                        continue;
                    }
                    int x = near.getX() + gx * 40;
                    int z = near.getZ() + gz * 40;
                    int lo = Integer.MAX_VALUE;
                    int hi = Integer.MIN_VALUE;
                    boolean wet = false;
                    for (int dx = -32; dx <= 32 && !wet; dx += 8) {
                        for (int dz = -32; dz <= 32 && !wet; dz += 8) {
                            world.getChunk(x + dx >> 4, z + dz >> 4);
                            int ground = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x + dx, z + dz);
                            wet = world.getHeight(Heightmap.Types.WORLD_SURFACE, x + dx, z + dz) > ground + 1
                                    && !world.getFluidState(new BlockPos(x + dx, ground, z + dz)).isEmpty();
                            lo = Math.min(lo, ground);
                            hi = Math.max(hi, ground);
                        }
                    }
                    if (!wet && hi - lo < best) {
                        best = hi - lo;
                        spot = new BlockPos(x, 0, z);
                    }
                }
            }
        }
        if (spot == null) {
            KingdomsAtWar.LOGGER.error("[Dauerlauf] kein Platz gefunden");
            wait = Integer.MAX_VALUE;
            return;
        }
        for (int cx = -7; cx <= 7; cx++) {
            for (int cz = -7; cz <= 7; cz++) {
                world.setChunkForced((spot.getX() >> 4) + cx, (spot.getZ() >> 4) + cz, true);
            }
        }
        BlockPos banner = top(world, spot.getX(), spot.getZ());
        BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState();
        world.setBlock(banner, lower, Block.UPDATE_ALL);
        world.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        Town made = Town.found(new UUID(77L, 77L), "Dauerlauf", "Prüfstein", world.dimension(), banner, world.getGameTime());
        Towns.of(world.getServer()).add(made);
        for (int i = 0; i < 3; i++) {
            BlockPos chest = top(world, banner.getX() + 2 + i, banner.getZ() + 2);
            world.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        }
        level = world;
        town = made;
        fill(world, made);
        for (int i = 0; i < BUILDERS; i++) {
            TownManager.spawnCitizen(world, made, Profession.BUILDER);
        }
        for (BuildingType type : BuildingType.values()) {
            if (type != BuildingType.CUSTOM && !type.castle() && (ONLY.isEmpty() || Arrays.asList(ONLY.split(",")).contains(type.id()))) {
                LIST.add(type);
            }
        }
        KingdomsAtWar.LOGGER.info("[Dauerlauf] Siedlung bei {} (Höhenunterschied {}), {} Baumeister", banner.toShortString(), best, BUILDERS);
    }

    private static BlockPos top(ServerLevel world, int x, int z) {
        return new BlockPos(x, world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    /** Das Lager auffüllen, sobald es knapp wird (hier geht es um den Baumeister, nicht um das Sammeln). */
    private static void fill(ServerLevel world, Town made) {
        List<BlockPos> chests = TownStorage.containers(world, made);
        ItemStack[] kinds = {new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.IRON_INGOT, 64),
                new ItemStack(Items.BREAD, 64)};
        for (int i = 0; i < chests.size(); i++) {
            if (world.getBlockEntity(chests.get(i)) instanceof ChestBlockEntity chest) {
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    chest.setItem(slot, kinds[slot % kinds.length].copy());
                }
            }
        }
    }

    // ------------------------------------------------------------------ Aufträge

    private static void order(ServerLevel world, Town town) {
        BuildingType type = LIST.get(next % LIST.size());
        int design = type.firstOffered() + next / LIST.size() % Math.max(1, type.offered());
        next++;
        for (int r = 8; r <= town.radius(); r += 3) {
            for (int step = 0; step < 24; step++) {
                double angle = (step + next * 5) * Math.PI / 12.0;
                int x = town.banner().getX() + (int) Math.round(Math.cos(angle) * r);
                int z = town.banner().getZ() + (int) Math.round(Math.sin(angle) * r);
                BlockPos origin = top(world, x, z);
                for (Rotation rotation : Rotation.values()) {
                    BoundingBox box = type.blueprint(design).worldBounds(origin, rotation);
                    if (box.inflatedBy(1).isInside(town.banner()) || TownManager.check(world, town, type.blueprint(design), origin, rotation)
                            != TownManager.PlaceResult.PLACED) {
                        continue;
                    }
                    TownManager.startProject(world, town, type, design, origin, rotation);
                    KingdomsAtWar.LOGGER.info("[Dauerlauf] Auftrag {}/{} bei {} {}", type.id(), design, origin.toShortString(), rotation);
                    return;
                }
            }
        }
        // kein Platz mehr: die ältesten Bauten vergessen (sie bleiben stehen, zählen aber nicht mehr)
        if (next % LIST.size() == 0) {
            KingdomsAtWar.LOGGER.info("[Dauerlauf] kein Platz mehr für {}", type.id());
        }
    }

    // ------------------------------------------------------------------ zusehen

    private static void watch(ServerLevel world, Town town, long time) {
        if (world.getGameTime() % 200 == 0) {
            int[] stock = TownStorage.counts(world, town);
            if (Arrays.stream(stock).min().orElse(0) < 64 || TownStorage.count(world, town, Items.BREAD) < 32) {
                fill(world, town);
            }
            // Ungeheuer hält er sich hier nicht vom Leib – aber sterben soll er nicht, sonst endet der Lauf
            for (CitizenEntity c : builders(world, town)) {
                c.setHealth(c.getMaxHealth());
            }
            if (builders(world, town).isEmpty()) {
                KingdomsAtWar.LOGGER.warn("[Dauerlauf] KEIN BAUMEISTER MEHR DA (Bücher: {})", town.count(Profession.BUILDER));
            }
        }
        Town.Project project = town.projects().isEmpty() ? null : town.projects().getFirst();
        if (project != current) {
            if (current != null && !town.projects().contains(current)) {
                done++;
                KingdomsAtWar.LOGGER.info("[Dauerlauf] fertig: {}/{} in {} Arbeitsticks; ohne Fortschritt: gehen {}, stehen {}, Baustoff {}, anderes {}; längste Pause {}",
                        current.type.id(), current.design, projectTicks, GAPS[0], GAPS[1], GAPS[2], GAPS[3], longest);
            }
            Arrays.fill(GAPS, 0);
            longest = 0;
            current = project;
            progress = -1;
            still = 0;
            projectTicks = 0;
        }
        boolean work = time >= CitizenEntity.WORK_FROM + 100 && time < CitizenEntity.BUILDER_UNTIL;
        if (project == null || !work) {
            still = 0;
            reported = 0;
            return;
        }
        workTicks++;
        projectTicks++;
        int now = project.whole().progress();
        if (now != progress) {
            progress = now;
            still = 0;
            reported = 0;
            return;
        }
        still++;
        longest = Math.max(longest, still);
        if (still > 20) {
            for (CitizenEntity c : builders(world, town)) {
                boolean job = c.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.isRunning() && g.getGoal().getClass().getSimpleName().equals("Work"));
                GAPS[!job ? 3 : c.idle() == io.github.sirschrolli.kingdomsatwar.economy.citizen.Idle.MATERIAL ? 2 : c.getNavigation().isDone() ? 1 : 0]++;
                break;
            }
        }
        if (still > STALL) {
            stillTicks++;
        }
        if (still == STALL || still > STALL && still / 1000 > reported) {
            reported = still / 1000;
            report(world, town, project);
        }
    }

    private static List<CitizenEntity> builders(ServerLevel world, Town town) {
        List<CitizenEntity> list = new ArrayList<>();
        for (Town.Resident r : town.residents()) {
            if (r.profession() == Profession.BUILDER && world.getEntity(r.entity()) instanceof CitizenEntity c) {
                list.add(c);
            }
        }
        return list;
    }

    private static void report(ServerLevel world, Town town, Town.Project project) {
        var steps = project.whole().steps();
        String step = progress >= 0 && progress < steps.size() ? steps.get(progress).state() + " @ " + steps.get(progress).pos().toShortString() : "Ende";
        KingdomsAtWar.LOGGER.warn("[Dauerlauf] STILLSTAND {} Ticks (Uhr {}): {}/{} Schritt {}/{} {}; Lager {}", still,
                Math.floorMod(world.getOverworldClockTime(), 24000L), project.type.id(), project.design, progress, steps.size(), step,
                Arrays.toString(TownStorage.counts(world, town)));
        for (CitizenEntity c : builders(world, town)) {
            StringBuilder goals = new StringBuilder();
            for (WrappedGoal goal : c.goalSelector.getAvailableGoals()) {
                if (goal.isRunning()) {
                    goals.append(goal.getGoal().getClass().getSimpleName()).append(' ');
                }
            }
            int[] stock = new int[Material.values().length];
            for (Material m : Material.values()) {
                stock[m.ordinal()] = c.stock(m);
            }
            KingdomsAtWar.LOGGER.warn("[Dauerlauf]   Baumeister bei {} (Banner {} weit), Ziele [{}], Grund {}, arbeitet {}, hungrig {}, trägt {}, wartet auf {}, Weg {}",
                    c.position(), Math.round(Math.sqrt(c.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(town.banner())))), goals.toString().trim(), c.idle(), c.isWorking(), c.isHungry(),
                    Arrays.toString(stock), c.lacking(), c.getNavigation().isDone() ? "keiner" : c.getNavigation().getPath());
        }
    }
}
