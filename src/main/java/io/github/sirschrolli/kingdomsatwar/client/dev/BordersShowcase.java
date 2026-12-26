package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.BorderStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.block.entity.BorderStoneBlockEntity;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Borders;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmBorders;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmTowers;
import io.github.sirschrolli.kingdomsatwar.war.TownLand;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmTowerPiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung „Land und Grenzen“ (3.0.1, {@code grenzen}): ein Grenzstein an einer echten Grenze zweier Reiche (beide Seiten, in der
 * Landschaft, beim Lesen), Wachtürme beider Entwürfe aus der Weltentstehung mit ihrer Turmwache, der Alarm mit der Streife, und das
 * eigene Land – von oben mit seinen Grenzen, die Steine innen und außen, beim Betreten, und der Grenzstein in der Hand.
 */
final class BordersShowcase {
    private BordersShowcase() {}

    static void borders(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(10)));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        stone(steps);
        towers(steps);
        land(steps);
    }

    /** Nur das eigene Land ({@code grenzland}, zum Prüfen). */
    static void landOnly(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(10)));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        land(steps);
    }

    /** Die Kamera an (Auge) mit Blick auf (Ziel); die Füße stehen 1,62 unter dem Auge. */
    private static void look(Minecraft minecraft, double ex, double ey, double ez, double tx, double ty, double tz) {
        double lx = tx - ex;
        double ly = ty - ey;
        double lz = tz - ez;
        float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
        minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in minecraft:overworld run tp @s %.2f %.2f %.2f %.1f %.1f",
                ex, ey - 1.62, ez, yaw, pitch));
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void load(ServerLevel level, int x, int z, int radius) {
        for (int cx = (x - radius) >> 4; cx <= (x + radius) >> 4; cx++) {
            for (int cz = (z - radius) >> 4; cz <= (z + radius) >> 4; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
    }

    /** Trockenes, nicht zu steiles Land rings um (x, z) – nach dem Gelände, wie es entsteht (schnell, erzeugt nichts). */
    private static boolean dry(ServerLevel level, int x, int z, int radius, int step, int relief) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
                int surface = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                int floor = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                if (surface != floor || surface <= generator.getSeaLevel() + 1) {
                    return false;
                }
                lo = Math.min(lo, surface);
                hi = Math.max(hi, surface);
            }
        }
        return hi - lo <= relief;
    }

    /**
     * Wie das Land rings um (x, z) liegt – nach dem Gelände, wie es entsteht (schnell, erzeugt nichts): wie viele der Proben im Wasser
     * liegen, die tiefste und die höchste.
     */
    private static int[] terrain(ServerLevel level, int x, int z, int radius, int step) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        int wet = 0;
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
                int surface = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                int floor = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                if (surface != floor) {
                    wet++;
                }
                lo = Math.min(lo, floor);
                hi = Math.max(hi, floor);
            }
        }
        return new int[] {wet, lo, hi};
    }

    /** Wie viel Laub rings um (x, z) steht: der Anteil der Säulen mit Laub über dem Boden (das Land wird dafür erzeugt). */
    private static double leafy(ServerLevel level, int x, int z, int radius, int step) {
        load(level, x, z, radius);
        int columns = 0;
        int leaves = 0;
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
                columns++;
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz)
                        > level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz)) {
                    leaves++;
                }
            }
        }
        return columns == 0 ? 1.0 : (double) leaves / columns;
    }

    /** Offenes Land nach dem Biom (Ebene, Wiese, Savanne) – schnell, erzeugt nichts. */
    private static boolean open(ServerLevel level, BiomeResolver biomes, int x, int z) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        int y = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
        Holder<Biome> biome = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
        return biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS) || biome.is(Biomes.MEADOW) || biome.is(Biomes.SAVANNA);
    }

    /** Gras und Blumen rings um einen eigenen Stein sind niedergetreten (wer ihn setzt, steht dort) – nur Pflanzen, sonst nichts. */
    private static void trample(ServerLevel level, BlockPos stone, int radius) {
        for (BlockPos pos : BlockPos.betweenClosed(stone.offset(-radius, 0, -radius), stone.offset(radius, 1, radius))) {
            var state = level.getBlockState(pos);
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.is(Borders.BORDER_STONE.get())
                    && (state.getBlock() instanceof net.minecraft.world.level.block.VegetationBlock || state.is(BlockTags.FLOWERS))) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Fliegen (im Kreativmodus), damit die Kamera in der Luft stehen bleibt. */
    private static Step fly() {
        // auf dem Server gesetzt (der schickt es dem Spiel) – nur im Spiel gesetzt, fällt man doch
        return Step.server(level -> level.players().forEach(player -> {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
    }

    // =====================================================================================
    // Der Grenzstein der Reiche
    // =====================================================================================

    /** 0/1 Kreuzung x/z, 2 gefunden (1) oder nicht (-1), 3 Stein steht, 4..6 Stein x/y/z, 7 Blickrichtung (Gierwinkel des Blocks). */
    private static final double[] STONE = new double[8];

    private static void stone(Deque<Step> steps) {
        double[] s = STONE;
        steps.add(Step.server(level -> {
            // die nächste Kreuzung zweier Reiche in offenem Land (ohne Bäume) – am liebsten zwischen zwei kleineren Reichen
            RealmBorders.Owners owners = (x, z) -> RealmMap.owner(level, x, z);
            List<RealmBorders.Mark> marks = new ArrayList<>();
            for (int line = -30; line <= 30; line++) {
                for (int seg = -30; seg <= 30; seg++) {
                    for (int dir = 0; dir < 2; dir++) {
                        marks.addAll(RealmBorders.crossings(owners, dir == 0, line, seg));
                    }
                }
            }
            marks.sort(java.util.Comparator.comparingDouble(mark -> Math.hypot(mark.x(), mark.z()) + (mark.front().great() ? 500 : 0)
                    + (mark.back().great() ? 500 : 0)));
            RealmBorders.Mark best = null;
            int tried = 0;
            for (RealmBorders.Mark mark : marks) {
                if (!dry(level, mark.x(), mark.z(), 10, 5, 3)) {
                    continue;
                }
                if (++tried > 40) {
                    break;
                }
                if (leafy(level, mark.x(), mark.z(), 12, 2) < 0.08) {
                    best = mark;
                    break;
                }
            }
            if (best == null) {
                KingdomsAtWar.LOGGER.info("[Showcase] keine Grenze in offenem Land gefunden ({} Kreuzungen)", marks.size());
                s[2] = -1;
                return;
            }
            s[0] = best.x();
            s[1] = best.z();
            s[2] = 1;
            KingdomsAtWar.LOGGER.info("[Showcase] Grenze bei {}/{}: {} | {} ({})", best.x(), best.z(), best.front().displayName().getString(),
                    best.back().displayName().getString(), best.facing());
        }));
        steps.add(Step.until(() -> s[2] != 0, 6000));
        // hingehen (nicht als Zuschauer: Zuschauern setzt das Land keine Steine) – der Stein muss von selbst erscheinen
        steps.add(Step.command("gamemode creative"));
        steps.add(fly());
        steps.add(Step.once(minecraft -> {
            if (s[2] > 0) {
                look(minecraft, s[0] + 0.5, 140, s[1] + 20.5, s[0] + 0.5, 70, s[1] + 0.5);
            }
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(100));
        steps.add(Step.server(level -> {
            if (s[2] < 0) {
                s[3] = -1;
                return;
            }
            int x = (int) s[0];
            int z = (int) s[1];
            BlockPos found = null;
            for (BlockPos pos : BlockPos.betweenClosed(x - 2, level.getMinY(), z - 2, x + 2, level.getMaxY() - 1, z + 2)) {
                if (level.getBlockEntity(pos) instanceof BorderStoneBlockEntity) {
                    found = pos.immutable();
                    break;
                }
            }
            if (found == null) {
                KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: Grenzstein bei {}/{} nicht von selbst gesetzt", x, z);
                s[3] = -1;
                return;
            }
            s[4] = found.getX();
            s[5] = found.getY();
            s[6] = found.getZ();
            s[7] = level.getBlockState(found).getValue(BorderStoneBlock.FACING).toYRot();
            s[3] = 1;
            if (level.getBlockEntity(found) instanceof BorderStoneBlockEntity stone) {
                KingdomsAtWar.LOGGER.info("[Showcase] Grenzstein von selbst gesetzt bei {}: vorn {}, hinten {}", found, stone.front(), stone.back());
            }
        }));
        steps.add(Step.until(() -> s[3] != 0, 600));
        steps.add(Step.command("gamemode spectator"));
        // vorn, hinten, in der Landschaft
        steps.add(Step.once(minecraft -> stoneView(minecraft, s, 0.0, 2.1, 0.55)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("grenzstein_vorn"));
        steps.add(Step.once(minecraft -> stoneView(minecraft, s, 180.0, 2.1, 0.55)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("grenzstein_hinten"));
        steps.add(Step.once(minecraft -> stoneView(minecraft, s, 38.0, 6.5, 2.2)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("grenzstein_land"));
        // lesen: was im Chat steht
        steps.add(Step.once(minecraft -> stoneView(minecraft, s, 20.0, 3.0, 1.6)));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(15));
        steps.add(Step.server(level -> {
            if (s[3] > 0) {
                RealmBorders.describe(level, player(level), BlockPos.containing(s[4], s[5], s[6]));
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("grenzstein_lesen"));
        steps.add(Step.hud(false));
    }

    /** Blick auf den Stein aus {@code angle} Grad neben seiner Vorderseite, {@code distance} weit, Auge {@code up} über dem Boden. */
    private static void stoneView(Minecraft minecraft, double[] s, double angle, double distance, double up) {
        if (s[3] <= 0) {
            return;
        }
        double yaw = Math.toRadians(s[7] + angle);
        // Gierwinkel: 0 = Süden (+z), 90 = Westen (-x)
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double cx = s[4] + 0.5;
        double cz = s[6] + 0.5;
        look(minecraft, cx + fx * distance, s[5] + up, cz + fz * distance, cx, s[5] + 0.42, cz);
    }

    // =====================================================================================
    // Die Wachtürme
    // =====================================================================================

    /** Je Turm: 0..2 Mitte, 3 gefunden, 4 Höhe der Plattform, 5 Entwurf. */
    private static final double[][] TOWERS = new double[2][8];
    /** Je Turm: Auge x/y/z und Höhe des Ziels über dem Boden. */
    private static final double[][] VIEWS = new double[2][4];
    /** Je Turm: Auge und Ziel für die Turmwache. */
    private static final double[][] WATCH = new double[2][6];
    /** Wo der Spieler beim Alarm steht (Auge). */
    private static final double[] ALARM = new double[3];
    /** Wie viele Krieger auf Streife sind (sobald welche da sind). */
    private static final int[] PATROL = new int[1];

    private static void towers(Deque<Step> steps) {
        steps.add(Step.server(BordersShowcase::findTowers));
        steps.add(Step.until(() -> TOWERS[0][3] != 0 && TOWERS[1][3] != 0, 12000));
        for (int i = 0; i < 2; i++) {
            double[] t = TOWERS[i];
            int index = i;
            steps.add(Step.once(minecraft -> {
                if (t[3] > 0) {
                    look(minecraft, t[0] + 0.5, t[1] + 40, t[2] + 30.5, t[0] + 0.5, t[1], t[2] + 0.5);
                }
            }));
            steps.add(Step.waitTicks(80));
            steps.add(Step.waitForChunks(1500));
            steps.add(Step.server(level -> towerView(level, t, index)));
            steps.add(Step.waitTicks(5));
            steps.add(Step.once(minecraft -> {
                if (t[3] > 0) {
                    double[] v = VIEWS[index];
                    look(minecraft, v[0], v[1], v[2], t[0] + 0.5, t[1] + v[3], t[2] + 0.5);
                }
            }));
            steps.add(Step.waitTicks(40));
            steps.add(Step.waitForChunks(1500));
            steps.add(Step.screenshot("wachturm_" + (i + 1)));
            // die Turmwache auf ihrer Plattform
            steps.add(Step.once(minecraft -> {
                if (t[3] > 0) {
                    double[] w = WATCH[index];
                    look(minecraft, w[0], w[1], w[2], w[3], w[4], w[5]);
                }
            }));
            steps.add(Step.waitTicks(30));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("wachturm_" + (i + 1) + "_wache"));
        }
        // der Alarm am ersten Turm: erst hingehen (der Turm muss geladen sein), dann liegt der Spieler mit seinem Reich im Krieg
        double[] t = TOWERS[0];
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("effect give @s minecraft:resistance 600 4 true"));
        steps.add(Step.command("effect give @s minecraft:regeneration 600 2 true"));
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:iron_sword"));
        steps.add(Step.once(minecraft -> {
            if (t[3] > 0) {
                look(minecraft, ALARM[0], ALARM[1], ALARM[2], t[0] + 0.5, t[1] + t[4] * 0.45, t[2] + 0.5);
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(15));
        steps.add(Step.server(level -> {
            if (t[3] <= 0) {
                return;
            }
            RealmWarriorEntity watchman = watchman(level, t);
            if (watchman != null) {
                RealmState.of(level).declareWar(watchman.realm(), player(level).getUUID());
                KingdomsAtWar.LOGGER.info("[Showcase] Krieg mit {} (Turm bei {}/{}, Wache sieht den Spieler: {})", watchman.realm().id(), (int) t[0],
                        (int) t[2], watchman.getSensing().hasLineOfSight(player(level)));
            } else {
                KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: keine Turmwache am Turm {}/{}", (int) t[0], (int) t[2]);
            }
        }));
        // warten, bis die Streife ausgezogen ist (auf dem Server nachgesehen)
        steps.add((minecraft, ticks) -> {
            var server = minecraft.getSingleplayerServer();
            server.execute(() -> {
                if (t[3] > 0) {
                    PATROL[0] = server.overworld().getEntitiesOfClass(RealmWarriorEntity.class,
                            new AABB(BlockPos.containing(t[0], t[1], t[2])).inflate(48), RealmWarriorEntity::onPatrol).size();
                }
            });
            return PATROL[0] > 0 || ticks > 600;
        });
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Streife: {} Krieger", PATROL[0])));
        steps.add(Step.command("title @s clear"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.command("title @s clear"));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("wachturm_alarm"));
        steps.add(Step.hud(false));
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:air"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            for (RealmWarriorEntity warrior : level.getEntitiesOfClass(RealmWarriorEntity.class,
                    new AABB(BlockPos.containing(t[0], t[1], t[2])).inflate(96), RealmWarriorEntity::onPatrol)) {
                warrior.discard();
            }
            RealmState state = RealmState.of(level);
            for (Realm realm : state.wars(player(level).getUUID())) {
                state.makePeace(realm, player(level).getUUID());
            }
        }));
    }

    /**
     * Zwei Wachtürme in der Nähe des Ursprungs suchen und von der Welt erzeugen lassen – einen eckigen und einen runden, am liebsten in
     * offenem Land und von kleineren Reichen.
     */
    private static void findTowers(ServerLevel level) {
        var state = level.getChunkSource().getGeneratorState();
        Holder<Structure> holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ModStructures.REALM_TOWER_STRUCTURE);
        boolean[] have = new boolean[2];
        List<int[]> candidates = new ArrayList<>();
        for (int i = -10; i <= 10; i++) {
            for (int c = -160; c <= 160; c++) {
                candidates.add(new int[] {i * 16, c});
                candidates.add(new int[] {c, i * 16});
            }
        }
        candidates.sort(java.util.Comparator.comparingDouble(p -> Math.hypot(p[0], p[1])));
        int[] tried = {0};
        for (int pass = 0; pass < 2; pass++) {
            for (int[] chunk : candidates) {
                if (have[0] && have[1]) {
                    break;
                }
                RealmTowers.Site site = RealmTowers.at(state, chunk[0], chunk[1]);
                if (site == null || pass == 0 && (!dry(level, site.x(), site.z(), 12, 6, 7) || tried[0]++ > 30
                        || leafy(level, site.x(), site.z(), 20, 3) > 0.15)) {
                    continue;
                }
                int design = (int) Math.floorMod(site.seed() >>> 11, (long) RealmTowerPiece.Design.values().length);
                if (have[design]) {
                    continue;
                }
                StructureStart start = level.getChunk(chunk[0], chunk[1], ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(holder.value());
                if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof RealmTowerPiece piece)) {
                    continue;
                }
                BlockPos center = piece.center();
                load(level, center.getX(), center.getZ(), 40);
                have[design] = true;
                double[] t = TOWERS[design];
                t[0] = center.getX();
                t[1] = center.getY();
                t[2] = center.getZ();
                t[4] = piece.platform();
                t[5] = design;
                t[3] = 1;
                KingdomsAtWar.LOGGER.info("[Showcase] Wachturm {} von {} bei {} ({}, Durchgang {})", piece.design(),
                        piece.realm().displayName().getString(), center,
                        level.getBiome(center).unwrapKey().map(k -> k.identifier().getPath()).orElse("?"), pass);
            }
        }
        for (int i = 0; i < 2; i++) {
            if (!have[i]) {
                TOWERS[i][3] = -1;
                KingdomsAtWar.LOGGER.info("[Showcase] kein Wachturm des Entwurfs {} gefunden", RealmTowerPiece.Design.values()[i]);
            }
        }
    }

    private static @Nullable RealmWarriorEntity watchman(ServerLevel level, double[] t) {
        List<RealmWarriorEntity> watch = level.getEntitiesOfClass(RealmWarriorEntity.class,
                new AABB(BlockPos.containing(t[0], t[1], t[2])).inflate(8, 30, 8), w -> w.watch() != null);
        return watch.isEmpty() ? null : watch.getFirst();
    }

    /** Der freieste Blick auf den Turm (rundum, in zwei Höhen), die Turmwache von nah, und wo der Spieler beim Alarm steht. */
    private static void towerView(ServerLevel level, double[] t, int index) {
        if (t[3] <= 0) {
            return;
        }
        BlockPos center = BlockPos.containing(t[0], t[1], t[2]);
        double tx = t[0] + 0.5;
        double ty = t[1] + t[4] * 0.6;
        double tz = t[2] + 0.5;
        double best = Double.MAX_VALUE;
        for (int a = 0; a < 24; a++) {
            double ang = a * Math.PI / 12;
            for (double distance : new double[] {20.0, 26.0}) {
                for (double up : new double[] {4.0, 9.0}) {
                    double ex = tx + Math.cos(ang) * distance;
                    double ez = tz + Math.sin(ang) * distance;
                    int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(ex), (int) Math.floor(ez));
                    double ey = Math.max(ground + 1.8, t[1] + up);
                    int blocked = blocked(level, ex, ey, ez, tx, ty, tz, center);
                    double score = blocked * 10.0 + Math.abs(ey - (t[1] + 6.0)) * 0.3 + Math.abs(distance - 22.0) * 0.2;
                    if (score < best) {
                        best = score;
                        VIEWS[index][0] = ex;
                        VIEWS[index][1] = ey;
                        VIEWS[index][2] = ez;
                        VIEWS[index][3] = t[4] * 0.6;
                    }
                }
            }
        }
        RealmWarriorEntity watchman = watchman(level, t);
        double wx = watchman != null ? watchman.getX() : tx;
        double wy = watchman != null ? watchman.getY() : t[1] + t[4] + 1;
        double wz = watchman != null ? watchman.getZ() : tz;
        double dx = wx - tx;
        double dz = wz - tz;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.3) {
            dx = 1.0;
            dz = 0.0;
            len = 1.0;
        }
        WATCH[index] = new double[] {wx + dx / len * 6.0 + 1.5, wy + 2.6, wz + dz / len * 6.0 + 1.5, wx, wy + 1.4, wz};
        if (index == 0) {
            // beim Alarm: in 18 bis 30 Blöcken, auf dem Boden, mit freier Sicht auf die Turmwache
            double bestAlarm = Double.MAX_VALUE;
            for (int a = 0; a < 36; a++) {
                double ang = a * Math.PI / 18;
                for (double distance : new double[] {18.0, 24.0, 30.0}) {
                    double ax = tx + Math.cos(ang) * distance;
                    double az = tz + Math.sin(ang) * distance;
                    int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(ax), (int) Math.floor(az));
                    double ay = ground + 1.62;
                    int blocked = blocked(level, ax, ay, az, wx, wy + 1.5, wz, center);
                    double score = blocked * 10.0 + Math.abs(distance - 24.0) * 0.2;
                    if (score < bestAlarm) {
                        bestAlarm = score;
                        ALARM[0] = ax;
                        ALARM[1] = ay;
                        ALARM[2] = az;
                    }
                }
            }
        }
    }

    /** Was zwischen Auge und Turm steht (außer dem Turm selbst). */
    private static int blocked(ServerLevel level, double x0, double y0, double z0, double x1, double y1, double z1, BlockPos center) {
        int count = 0;
        double length = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        BlockPos last = null;
        for (double d = 0.0; d < length; d += 0.5) {
            double f = d / length;
            double x = x0 + (x1 - x0) * f;
            double y = y0 + (y1 - y0) * f;
            double z = z0 + (z1 - z0) * f;
            if (Math.abs(x - center.getX()) < 5 && Math.abs(z - center.getZ()) < 5) {
                break;
            }
            BlockPos pos = BlockPos.containing(x, y, z);
            if (!pos.equals(last)) {
                last = pos;
                if (!level.getBlockState(pos).isAir()) {
                    count++;
                }
            }
        }
        return count;
    }

    // =====================================================================================
    // Das eigene Land
    // =====================================================================================

    /**
     * 0..2 Stadtbanner, 3 fertig, 4..6 ein Stein, 7 dessen Blickrichtung, 8..13 Kamera an der Grenze (Auge, Ziel), 14..16 Auge beim
     * Betreten, 17..19 Auge für die Hand.
     */
    private static final double[] LAND = new double[20];

    /** Steht nichts (auch kein Laub) zwischen den beiden Punkten? */
    private static boolean clear(ServerLevel level, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to) {
        return level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()
                == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** Ein freier Platz (ohne Laub und Stämme in Augenhöhe) im Abstand {@code distance} vom Banner, Gras niedergetreten; Auge x/y/z. */
    private static double[] clearSpot(ServerLevel level, BlockPos banner, double distance, double startAngle) {
        for (int a = 0; a < 16; a++) {
            double angle = startAngle + a * Math.PI / 8;
            int x = banner.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = banner.getZ() + (int) Math.round(Math.sin(angle) * distance);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            boolean clear = level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty();
            for (BlockPos pos : BlockPos.betweenClosed(x - 2, y, z - 2, x + 2, y + 3, z + 2)) {
                var state = level.getBlockState(pos);
                if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.isCollisionShapeFullBlock(level, pos)) {
                    clear = false;
                    break;
                }
            }
            if (clear || a == 15) {
                trample(level, new BlockPos(x, y, z), 3);
                return new double[] {x + 0.5, y + 1.62, z + 0.5};
            }
        }
        return new double[] {banner.getX() + distance, banner.getY() + 1.62, banner.getZ() + 0.5};
    }

    private static void land(Deque<Step> steps) {
        double[] l = LAND;
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            // ein offener, ebener Platz ganz in einem Reich, nicht weit vom Grenzstein
            int sx = STONE[2] > 0 ? (int) STONE[0] : 0;
            int sz = STONE[2] > 0 ? (int) STONE[1] : 0;
            int bx = sx + 200;
            int bz = sz;
            boolean found = false;
            int tried = 0;
            int[] passed = new int[3];
            double bestLeafy = 2.0;
            BiomeResolver biomes = level.getChunkSource().getGenerator().getBiomeSource()
                    .createUncachedResolver(level.getChunkSource().randomState());
            for (int r = 150; r <= 4000 && !found && tried < 16; r += 75) {
                for (int a = 0; a < 24 && !found && tried < 16; a++) {
                    int x = sx + (int) Math.round(Math.cos(a * Math.PI / 12) * r);
                    int z = sz + (int) Math.round(Math.sin(a * Math.PI / 12) * r);
                    // Ebene oder Wiese ringsum (nach dem Biom, schnell), trocken und flach, ganz in einem Reich
                    if (!open(level, biomes, x, z)) {
                        continue;
                    }
                    passed[0]++;
                    if (!open(level, biomes, x - 50, z) || !open(level, biomes, x + 50, z) || !open(level, biomes, x, z - 50)
                            || !open(level, biomes, x, z + 50) || !open(level, biomes, x, z + 80)) {
                        continue;
                    }
                    passed[1]++;
                    Realm here = RealmMap.owner(level, x, z);
                    int[] land = terrain(level, x, z, 60, 20);
                    boolean owned = RealmMap.owner(level, x - 70, z) == here && RealmMap.owner(level, x + 70, z) == here
                            && RealmMap.owner(level, x, z - 70) == here && RealmMap.owner(level, x, z + 70) == here;
                    if (passed[1] <= 8) {
                        KingdomsAtWar.LOGGER.info("[Showcase] Ort {}/{}: Wasser {}, Höhe {}–{}, ein Reich {}", x, z, land[0], land[1], land[2], owned);
                    }
                    if (land[0] > 2 || land[2] - land[1] > 24 || !owned) {
                        continue;
                    }
                    passed[2]++;
                    tried++;
                    double leaves = leafy(level, x, z, 40, 4);
                    if (leaves < bestLeafy) {
                        // der bisher offenste Ort (falls keiner ganz offen ist)
                        bestLeafy = leaves;
                        bx = x;
                        bz = z;
                    }
                    if (leaves < 0.12) {
                        found = true;
                    }
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Platz für die Siedlung: {}/{} ({}; Biom {}, ringsum {}, trocken {}, Laub bestenfalls {})", bx, bz,
                    found ? "offen" : "Notbehelf", passed[0], passed[1], passed[2], bestLeafy);
            load(level, bx, bz, 90);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
            BlockPos banner = new BlockPos(bx, y, bz);
            ServerPlayer player = player(level);
            var lower = ModBlocks.TOWN_BANNER.get().defaultBlockState();
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.FoundResult result = TownManager.placeBanner(player, level, banner);
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            Realm realm = RealmMap.owner(level, banner);
            RealmState.of(level).declareWar(realm, player.getUUID());
            KingdomsAtWar.LOGGER.info("[Showcase] Siedlung {} ({}) bei {} im Land von {}", town == null ? "?" : town.name(), result, banner,
                    realm.displayName().getString());
            // fünf Grenzsteine im Fünfeck (auf trockenem Boden)
            int[][] corners = {{62, 4}, {18, 60}, {-52, 38}, {-48, -40}, {20, -58}};
            for (int i = 0; i < corners.length; i++) {
                int x = bx + corners[i][0];
                int z = bz + corners[i][1];
                int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos pos = new BlockPos(x, sy, z);
                if (!level.getFluidState(pos.below()).isEmpty()) {
                    KingdomsAtWar.LOGGER.info("[Showcase] Stein {} stünde im Wasser – übersprungen", i);
                    continue;
                }
                trample(level, pos, 3);
                level.setBlock(pos, Borders.BORDER_STONE.get().defaultBlockState(), Block.UPDATE_ALL);
                TownLand.place(player, level, pos, new ItemStack(Borders.BORDER_STONE.get()));
                if (l[4] == 0 && level.getBlockState(pos).is(Borders.BORDER_STONE.get())) {
                    l[4] = pos.getX();
                    l[5] = pos.getY();
                    l[6] = pos.getZ();
                    l[7] = level.getBlockState(pos).getValue(BorderStoneBlock.FACING).toYRot();
                }
            }
            // die Kamera an der Grenze: innen dicht über einer Kante, mit Blick die goldene Linie entlang auf ihren Stein (die Punkte
            // sieht man nur aus der Nähe) – dort, wo nichts den Blick verstellt und kein Baum dicht daneben steht
            List<BlockPos> stones = town == null ? List.of() : new ArrayList<>(TownLand.stones(level.getServer(), town.id()));
            int cx = bx;
            int cz = bz;
            stones.sort(java.util.Comparator.comparingDouble(stone -> Math.atan2(stone.getZ() - cz, stone.getX() - cx)));
            boolean framed = false;
            // die Kanten, die flachste zuerst (auf ebenem Boden liegt die goldene Linie am schönsten)
            List<int[]> edges = new ArrayList<>();
            for (int i = 0; i < stones.size() && stones.size() >= 3; i++) {
                BlockPos a = stones.get(i);
                BlockPos b = stones.get((i + 1) % stones.size());
                int lo = Integer.MAX_VALUE;
                int hi = Integer.MIN_VALUE;
                for (int k = 0; k <= 10; k++) {
                    int x = a.getX() + (b.getX() - a.getX()) * k / 10;
                    int z = a.getZ() + (b.getZ() - a.getZ()) * k / 10;
                    int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    lo = Math.min(lo, h);
                    hi = Math.max(hi, h);
                }
                edges.add(new int[] {i, hi - lo});
            }
            edges.sort(java.util.Comparator.comparingInt(edge -> edge[1]));
            for (int[] edge : edges) {
                if (framed) {
                    break;
                }
                int i = edge[0];
                BlockPos from = stones.get(i);
                BlockPos to = stones.get((i + 1) % stones.size());
                double dx = to.getX() - from.getX();
                double dz = to.getZ() - from.getZ();
                double len = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
                dx /= len;
                dz /= len;
                // nach innen: zur Seite des Banners
                double nx = -dz;
                double nz = dx;
                if ((bx - from.getX()) * nx + (bz - from.getZ()) * nz < 0) {
                    nx = -nx;
                    nz = -nz;
                }
                for (double along : new double[] {14.0, 18.0, 10.0}) {
                    for (double up : new double[] {6.0, 9.0}) {
                        double ex = from.getX() + 0.5 + dx * along + nx * 4.0;
                        double ez = from.getZ() + 0.5 + dz * along + nz * 4.0;
                        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(ex), (int) Math.floor(ez));
                        net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(ex, ground + up, ez);
                        net.minecraft.world.phys.Vec3 aim = net.minecraft.world.phys.Vec3.atCenterOf(from).add(0.0, 0.3, 0.0);
                        boolean leafy = false;
                        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(ex - 3, eye.y - 3, ez - 3),
                                BlockPos.containing(ex + 3, eye.y + 2, ez + 3))) {
                            var state = level.getBlockState(pos);
                            if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) {
                                leafy = true;
                                break;
                            }
                        }
                        if (!leafy && clear(level, eye, net.minecraft.world.phys.Vec3.atCenterOf(from.above()))) {
                            l[8] = eye.x;
                            l[9] = eye.y;
                            l[10] = eye.z;
                            l[11] = aim.x - dx * 2.0;
                            l[12] = aim.y - 1.6;
                            l[13] = aim.z - dz * 2.0;
                            framed = true;
                            break;
                        }
                    }
                    if (framed) {
                        break;
                    }
                }
            }
            if (!framed) {
                l[8] = bx + 0.5;
                l[9] = banner.getY() + 40.0;
                l[10] = bz + 60.5;
                l[11] = bx + 0.5;
                l[12] = banner.getY();
                l[13] = bz + 0.5;
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Blick auf die Grenze: {}", framed ? "frei" : "Notbehelf");
            // wo man das Land betritt und wo man mit dem Stein in der Hand steht: frei, das Gras niedergetreten
            double[] enter = clearSpot(level, banner, 24.0, 0.3);
            System.arraycopy(enter, 0, l, 14, 3);
            double[] hand = clearSpot(level, banner, 7.0, 0.9);
            System.arraycopy(hand, 0, l, 17, 3);
            // dazwischen (dort steht die Kamera beim Blick von vorn) ebenfalls
            trample(level, BlockPos.containing((hand[0] + bx) / 2.0, hand[1] - 1.62, (hand[2] + bz) / 2.0), 2);
            l[0] = banner.getX();
            l[1] = banner.getY();
            l[2] = banner.getZ();
            l[3] = 1;
            KingdomsAtWar.LOGGER.info("[Showcase] Land von {}: {} Steine, etwa {} Morgen", town == null ? "?" : town.name(),
                    town == null ? 0 : TownLand.stones(level.getServer(), town.id()).size(), town == null ? 0 : TownLand.morgen(level.getServer(), town.id()));
        }));
        steps.add(Step.until(() -> l[3] != 0, 6000));
        // von oben, mit dem Grenzstein in der Hand: golden die Grenze, blass, wie weit sie reichen darf
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:border_stone"));
        steps.add(fly());
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.once(minecraft -> look(minecraft, l[8], l[9], l[10], l[11], l[12], l[13])));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("land_oben"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        // ein eigener Stein: innen das Wappen des Spielers, außen das des Reichs
        double[] own = new double[8];
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:air"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> {
            own[3] = l[4] != 0 ? 1 : -1;
            own[4] = l[4];
            own[5] = l[5];
            own[6] = l[6];
            own[7] = l[7];
            stoneView(minecraft, own, 0.0, 2.1, 0.55);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("land_stein_innen"));
        steps.add(Step.once(minecraft -> stoneView(minecraft, own, 180.0, 2.1, 0.55)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("land_stein_aussen"));
        // wer das Land betritt, liest es über der Leiste
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.once(minecraft -> look(minecraft, l[14], l[15], l[16], l[0] + 0.5, l[1] + 1.2, l[2] + 0.5)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(15));
        steps.add(Step.server(level -> {
            Town town = Towns.of(level.getServer()).byOwner(player(level).getUUID());
            if (town != null) {
                TownLand.announce(player(level), town);
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("land_betreten"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        // der Grenzstein in der Hand: aus den eigenen Augen (nur die Hand, keine Anzeige), von hinten und von vorn
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:border_stone"));
        steps.add(Step.once(minecraft -> look(minecraft, l[17], l[18], l[19], l[0] + 0.5, l[1] + 1.2, l[2] + 0.5)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> ShowcaseRunner.bareHud = true));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("stein_hand"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.bareHud = false));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("stein_hand_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("stein_hand_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        // der Grenzstein im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("item replace entity @s inventory.0 with kingdomsatwar:border_stone 12"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        // über dem Stapel oben links im Inventar (der Tipp verdeckt so nicht den Stein in der Schnellleiste)
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 8, -83 + 84 + 8)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 8, -83 + 84 + 8)));
        steps.add(Step.waitTicks(3));
        steps.add(Step.screenshot("stein_fenster"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
    }
}
