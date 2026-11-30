package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmVillages;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Vorführung „Viele Reiche“ (3.0, {@code reiche}): die Sitze der kleineren Reiche auf echtem Gelände – Bergfried und Burg in den
 * Bauweisen nach dem Klima (Feldstein, Backstein, Weiß, Tuff, Schiefer, Lehm, Rotsand), je von vorn, von oben und im Thronsaal –,
 * dazu die Krieger in den Farben ihrer Reiche, eine Wand aus Bannern und der Titel an der Grenze.
 */
final class RealmsShowcase {
    private RealmsShowcase() {}

    /** Eine Burg der Vorführung: Bauweise, Größe des Sitzes und die Landschaft, in der sie steht. */
    private record Pick(String name, CastleStyle style, Realm.Seat seat, ResourceKey<Biome> biome) {}

    private static final Pick[] PICKS = {
            new Pick("feldstein", CastleStyle.FELDSTEIN, Realm.Seat.KEEP, Biomes.PLAINS),
            new Pick("backstein", CastleStyle.BACKSTEIN, Realm.Seat.CASTLE, Biomes.PLAINS),
            new Pick("weiss", CastleStyle.WEISS, Realm.Seat.CASTLE, Biomes.SUNFLOWER_PLAINS),
            new Pick("tuff", CastleStyle.TUFF, Realm.Seat.KEEP, Biomes.MEADOW),
            new Pick("schiefer", CastleStyle.SCHIEFER, Realm.Seat.CASTLE, Biomes.SNOWY_PLAINS),
            new Pick("lehm", CastleStyle.LEHM, Realm.Seat.KEEP, Biomes.SAVANNA),
            new Pick("rotsand", CastleStyle.ROTSAND, Realm.Seat.CASTLE, Biomes.DESERT)};

    /** Die Reiche der gebauten Burgen (für den Titel an der Grenze). */
    private static final Realm[] BUILT = new Realm[PICKS.length];

    /** Blickwinkel (Füße x, y, z; Ziel x, y, z) in Burgkoordinaten: schräg von vorn, von hinten oben, im Thronsaal. */
    private static double[][] views(Realm.Seat seat) {
        if (seat == Realm.Seat.KEEP) {
            return new double[][] {
                    {25, 17, 32, 0, 9, -3},
                    {-30, 30, -26, 0, 7, -2},
                    {0.5, 7, -0.6, 0, 9.4, -9}};
        }
        return new double[][] {
                {39, 25, 49, 0, 9, -4},
                {-46, 42, -40, 0, 6, -2},
                {0.5, 7, -7.6, 0, 9.4, -18}};
    }

    static void realms(Deque<Step> steps) {
        realms(steps, false);
    }

    /** Nur das Dorf und die Grenze ({@code reiche_grenze}; dieselbe Welt, dieselben Burgen). */
    static void extras(Deque<Step> steps) {
        realms(steps, true);
    }

    private static void realms(Deque<Step> steps, boolean extrasOnly) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        for (int i = 0; i < PICKS.length; i++) {
            if (extrasOnly && i != 0 && i != 2) {
                continue;
            }
            Pick pick = PICKS[i];
            int index = i;
            double[] c = new double[5];
            steps.add(Step.server(level -> place(level, pick, index, c)));
            steps.add(Step.until(() -> c[3] != 0, 6000));
            int n = 0;
            for (double[] v : extrasOnly ? new double[0][] : views(pick.seat())) {
                steps.add(CastleShowcase.at(c, v));
                steps.add(Step.waitTicks(n == 0 ? 160 : 60));
                steps.add(Step.waitForChunks(1500));
                steps.add(Step.screenshot("reich_" + index + "_" + pick.name() + "_" + n++));
            }
            if (index == 0) {
                village(steps, c);
            }
            if (index == 2) {
                // an der Grenze: der Titel beim ersten Betreten
                steps.add(CastleShowcase.at(c, new double[] {39, 25, 49, 0, 9, -4}));
                steps.add(Step.waitTicks(40));
                steps.add(Step.hud(true));
                steps.add(Step.server(level -> {
                    ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
                    if (BUILT[2] != null) {
                        RealmWar.announceBorder(level, player, BUILT[2]);
                    }
                }));
                steps.add(Step.waitTicks(30));
                steps.add(Step.screenshot("reich_grenze"));
                steps.add(Step.hud(false));
                steps.add(Step.waitTicks(130));
            }
        }
        if (!extrasOnly) {
            warriors(steps);
            banners(steps);
        }
    }

    // =====================================================================================
    // Ein Dorf des Reichs
    // =====================================================================================

    /** Das nächste Dorf: sein Fahnenmast mit dem Banner des Reichs, dem es gehört, und die Meldung beim Betreten. */
    private static void village(Deque<Step> steps, double[] c) {
        double[] v = new double[8];
        steps.add(Step.server(level -> {
            BlockPos from = new BlockPos((int) c[0], (int) c[2], (int) c[1]);
            VillageLocator.Found found = VillageLocator.nearest(level, from, null, 8);
            if (found == null) {
                KingdomsAtWar.LOGGER.info("[Showcase] kein Dorf in der Nähe von {}", from);
                v[7] = -1;
                return;
            }
            BlockPos center = found.center();
            for (int cx = (center.getX() >> 4) - 3; cx <= (center.getX() >> 4) + 3; cx++) {
                for (int cz = (center.getZ() >> 4) - 3; cz <= (center.getZ() >> 4) + 3; cz++) {
                    level.getChunk(cx, cz, ChunkStatus.FULL, true);
                }
            }
            RealmVillages.Pole pole = RealmVillages.pole(level, found);
            if (pole == null || !(level.getBlockState(pole.banner()).getBlock() instanceof BannerBlock)) {
                KingdomsAtWar.LOGGER.info("[Showcase] Dorf {} bei {}: kein Fahnenmast", found.name(), center);
                v[7] = -1;
                return;
            }
            BlockPos banner = pole.banner();
            double dx = center.getX() + 0.5 - (banner.getX() + 0.5);
            double dz = center.getZ() + 0.5 - (banner.getZ() + 0.5);
            double len = Math.max(0.5, Math.sqrt(dx * dx + dz * dz));
            dx /= len;
            dz /= len;
            // schräg von vorn und etwas erhöht auf das Banner – von der Seite, auf der weniger im Weg steht
            double best = Double.MAX_VALUE;
            for (int side = -1; side <= 1; side += 2) {
                for (double reach : new double[] {5.0, 4.0, 6.5}) {
                    double ex = banner.getX() + 0.5 + dx * reach + dz * side * 4.0;
                    double ey = banner.getY() + 1.4;
                    double ez = banner.getZ() + 0.5 + dz * reach - dx * side * 4.0;
                    int blocked = blocked(level, ex, ey + 1.62, ez, banner.getX() + 0.5, banner.getY() + 0.6, banner.getZ() + 0.5);
                    if (blocked < best) {
                        best = blocked;
                        v[0] = ex;
                        v[1] = ey;
                        v[2] = ez;
                    }
                }
            }
            v[3] = banner.getX() + 0.5;
            v[4] = banner.getY() + 0.6;
            v[5] = banner.getZ() + 0.5;
            v[7] = 1;
            KingdomsAtWar.LOGGER.info("[Showcase] Dorf {} bei {}: Fahnenmast bei {}, Reich {}", found.name(), center, banner,
                    io.github.sirschrolli.kingdomsatwar.war.RealmMap.owner(level, center).displayName().getString());
            v[6] = 0;
            VILLAGE[0] = found;
        }));
        steps.add(Step.until(() -> v[7] != 0, 4000));
        steps.add(Step.once(minecraft -> {
            if (v[7] > 0) {
                double lx = v[3] - v[0];
                double ly = v[4] - (v[1] + 1.62);
                double lz = v[5] - v[2];
                float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
                float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
                minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT,
                        "execute in minecraft:overworld run tp @s %.2f %.2f %.2f %.1f %.1f", v[0], v[1], v[2], yaw, pitch));
            }
        }));
        steps.add(Step.waitTicks(120));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> {
            if (VILLAGE[0] != null) {
                RealmVillages.announce(level, level.getServer().getPlayerList().getPlayers().getFirst(), VILLAGE[0]);
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("reich_dorf"));
        steps.add(Step.hud(false));
    }

    private static final VillageLocator.Found[] VILLAGE = new VillageLocator.Found[1];

    /** Wie viele feste Blöcke zwischen Auge und Ziel stehen (für einen freien Blick). */
    private static int blocked(ServerLevel level, double x0, double y0, double z0, double x1, double y1, double z1) {
        int count = 0;
        BlockPos last = null;
        for (double t = 0.05; t < 0.92; t += 0.02) {
            BlockPos pos = BlockPos.containing(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t);
            if (!pos.equals(last) && !level.getBlockState(pos).isAir()) {
                count++;
            }
            last = pos;
        }
        // auch der Platz des Auges selbst muss frei sein
        return count + (level.getBlockState(BlockPos.containing(x0, y0, z0)).isAir() ? 0 : 10);
    }

    // =====================================================================================
    // Burgen auf echtem Gelände
    // =====================================================================================

    /** Ein kleineres Reich mit der gewünschten Größe des Sitzes, das im Klima {@code climate} so baut wie gewünscht. */
    private static Realm find(Realm.Seat seat, CastleStyle style, CastleStyle.Climate climate, int salt) {
        Realm fallback = null;
        for (long s = 1; s < 4000; s++) {
            Realm realm = Realm.lesser(40 + salt, -40 - salt, s * 0x9E3779B1L);
            if (realm.seat() != seat) {
                continue;
            }
            if (fallback == null) {
                fallback = realm;
            }
            if (CastleStyle.of(realm, climate) == style) {
                return realm;
            }
        }
        return fallback;
    }

    /** In der gewünschten Landschaft den ebensten trockenen Platz suchen, Chunks erzeugen und die Burg Chunk für Chunk bauen. */
    private static void place(ServerLevel level, Pick pick, int index, double[] c) {
        long started = System.currentTimeMillis();
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var resolver = generator.getBiomeSource().createResolver(
                random.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED));
        BlockPos origin = new BlockPos(-9000 + index * 1600, 80, 9000);
        var found = level.findClosestBiome3d(h -> h.is(pick.biome()), origin, 6400, 32, 24);
        BlockPos near = found == null ? origin : found.getFirst();
        int half = pick.seat() == Realm.Seat.KEEP ? 24 : 36;
        int[] best = {near.getX(), near.getZ()};
        int bestRelief = Integer.MAX_VALUE;
        for (int r = 0; r <= 720 && bestRelief > 3; r += 24) {
            int count = Math.max(1, r / 12);
            for (int a = 0; a < count; a++) {
                double ang = a * Math.PI * 2 / count;
                int x = near.getX() + (int) Math.round(Math.cos(ang) * r);
                int z = near.getZ() + (int) Math.round(Math.sin(ang) * r);
                int surface0 = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                Holder<Biome> biome = resolver.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(surface0), QuartPos.fromBlock(z));
                if (!biome.is(pick.biome())) {
                    continue;
                }
                int min = Integer.MAX_VALUE;
                int max = Integer.MIN_VALUE;
                boolean water = false;
                for (int dx = -half; dx <= half; dx += half / 3) {
                    for (int dz = -half; dz <= half; dz += half / 3) {
                        int floor = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                        int surface = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                        water |= surface > floor;
                        min = Math.min(min, floor);
                        max = Math.max(max, floor);
                    }
                }
                if (!water && max - min < bestRelief) {
                    bestRelief = max - min;
                    best = new int[] {x, z};
                }
            }
        }
        int x = best[0];
        int z = best[1];
        int[] heights = new int[49];
        int n = 0;
        for (int dx = -half; dx <= half; dx += half / 3) {
            for (int dz = -half; dz <= half; dz += half / 3) {
                heights[n++] = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
            }
        }
        java.util.Arrays.sort(heights, 0, n);
        int floor = Math.max(heights[n / 2] - 1, generator.getSeaLevel() + 1);
        Holder<Biome> biome = resolver.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(floor + 1), QuartPos.fromBlock(z));
        CastleStyle.Climate climate = CastleStyle.Climate.of(biome.value());
        Realm realm = find(pick.seat(), pick.style(), climate, index);
        BUILT[index] = realm;
        BlockPos center = new BlockPos(x, floor, z);
        RealmCastlePiece piece = new RealmCastlePiece(realm, center, Rotation.NONE, 300L + index, climate);
        BoundingBox box = piece.getBoundingBox();
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) {
            for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                BoundingBox chunkBox = new BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15, level.getMaxY(), (cz << 4) + 15);
                piece.postProcess(level, level.structureManager(), generator, RandomSource.create(1), chunkBox, new ChunkPos(cx, cz), center);
            }
        }
        c[0] = x + 0.5;
        c[1] = z + 0.5;
        c[2] = floor;
        c[4] = Rotation.NONE.ordinal();
        c[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Reich {}: {} ({}), Sitz {}, Bauweise {} (gewünscht {}), Klima {}, {} bei {} (Unebenheit {}), {} ms",
                index, realm.displayName().getString(), realm.id(), realm.seat(), styleName(piece.style()), pick.name(), climate,
                biome.unwrapKey().map(k -> k.identifier().getPath()).orElse("?"), center, bestRelief, System.currentTimeMillis() - started);
        KingdomsAtWar.LOGGER.info("[Showcase]   Herrscher {}, Stärke {}, Schwäche {}", realm.ruler().getString(), realm.strength().id(),
                realm.weakness().id());
    }

    private static String styleName(CastleStyle style) {
        CastleStyle[] all = {CastleStyle.EISENMARK, CastleStyle.RABENSTEIN, CastleStyle.DORNFELS, CastleStyle.SILBERAU, CastleStyle.FELDSTEIN,
                CastleStyle.TUFF, CastleStyle.BACKSTEIN, CastleStyle.WEISS, CastleStyle.SCHIEFER, CastleStyle.LEHM, CastleStyle.ROTSAND};
        String[] names = {"eisenmark", "rabenstein", "dornfels", "silberau", "feldstein", "tuff", "backstein", "weiss", "schiefer", "lehm",
                "rotsand"};
        for (int i = 0; i < all.length; i++) {
            if (all[i] == style) {
                return names[i];
            }
        }
        return "?";
    }

    // =====================================================================================
    // Die Krieger in ihren Farben, die Bannerwand
    // =====================================================================================

    private static final int KX = -12000;
    private static final int KZ = 12000;
    private static final int SY = 210;

    /** Eine Wiese hoch über dem Land (Rasen auf Erde), darüber alles frei. */
    private static void stage(ServerLevel level) {
        for (int cx = (KX - 40) >> 4; cx <= (KX + 40) >> 4; cx++) {
            for (int cz = (KZ - 30) >> 4; cz <= (KZ + 40) >> 4; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        Showcase.fill(level, new BlockPos(KX - 40, SY, KZ - 30), new BlockPos(KX + 40, SY + 24, KZ + 40), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(KX - 40, SY - 3, KZ - 30), new BlockPos(KX + 40, SY - 2, KZ + 40), Blocks.DIRT.defaultBlockState());
        Showcase.fill(level, new BlockPos(KX - 40, SY - 1, KZ - 30), new BlockPos(KX + 40, SY - 1, KZ + 40), Blocks.GRASS_BLOCK.defaultBlockState());
    }

    /** Ein kleineres Reich mit diesem Feld (für die Krieger und Banner der Vorführung). */
    private static Realm withField(DyeColor field, int salt, List<Realm> taken) {
        for (long s = 1; s < 4000; s++) {
            Realm realm = Realm.lesser(-70 - salt, 70 + salt, s * 0x2545F491L);
            if (realm.field() == field && !taken.contains(realm)) {
                return realm;
            }
        }
        return Realm.lesser(-70 - salt, 70 + salt, 1L);
    }

    /** Je Feldfarbe eine Reihe Krieger (Fußknecht, Bogner, Armbruster, Ritter, Hauptmann, Herrscher), wie auf Rängen hintereinander. */
    private static void warriors(Deque<Step> steps) {
        DyeColor[][] groups = {{DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.BLACK}, {DyeColor.PURPLE, DyeColor.YELLOW, DyeColor.WHITE}};
        steps.add(Step.server(RealmsShowcase::stage));
        BiomeBeastShowcase.look(steps, KX + 0.5, SY + 2.6, KZ + 9.0, KX + 0.5, SY + 2.4, KZ - 2.5);
        steps.add(Step.waitTicks(160));
        steps.add(Step.waitForChunks(1500));
        int g = 0;
        for (DyeColor[] group : groups) {
            int gi = g++;
            steps.add(Step.server(level -> lineUp(level, group, gi)));
            steps.add(Step.waitTicks(60));
            steps.add(Step.screenshot("reich_krieger_" + gi));
        }
    }

    private static void lineUp(ServerLevel level, DyeColor[] colors, int group) {
        for (RealmWarriorEntity old : level.getEntitiesOfClass(RealmWarriorEntity.class,
                new net.minecraft.world.phys.AABB(KX - 30, SY - 4, KZ - 20, KX + 30, SY + 20, KZ + 30))) {
            old.discard();
        }
        // Ränge: die hinteren Reihen stehen höher
        Showcase.fill(level, new BlockPos(KX - 8, SY, KZ - 10), new BlockPos(KX + 8, SY + 6, KZ + 4), Blocks.AIR.defaultBlockState());
        WarriorRole[] roles = {WarriorRole.FOOTMAN, WarriorRole.ARCHER, WarriorRole.CROSSBOWMAN, WarriorRole.KNIGHT, WarriorRole.CAPTAIN,
                WarriorRole.LORD};
        List<Realm> taken = new ArrayList<>();
        for (int row = 0; row < colors.length; row++) {
            int z = KZ + 2 - row * 2;
            int y = SY + row;
            if (row > 0) {
                Showcase.fill(level, new BlockPos(KX - 7, SY, z - 1), new BlockPos(KX + 7, y - 1, z), Blocks.STONE_BRICKS.defaultBlockState());
            }
            Realm realm = withField(colors[row], group * 4 + row, taken);
            taken.add(realm);
            for (int i = 0; i < roles.length; i++) {
                RealmWarriorEntity warrior = ModEntities.REALM_WARRIORS.get(roles[i]).get().create(level, EntitySpawnReason.COMMAND);
                if (warrior == null) {
                    continue;
                }
                double x = KX - 5.0 + i * 2.0 + 0.5;
                warrior.setRealm(realm);
                warrior.snapTo(x, y, z + 0.5, 0.0f, 0.0f);
                // wie in der Burg (mit COMMAND bekäme er ein zufälliges großes Reich)
                warrior.finalizeSpawn(level, level.getCurrentDifficultyAt(warrior.blockPosition()), EntitySpawnReason.STRUCTURE, null);
                warrior.setVariant(row % 2);
                warrior.setNoAi(true);
                warrior.setYRot(0.0f);
                warrior.setYHeadRot(0.0f);
                warrior.setYBodyRot(0.0f);
                warrior.setPersistenceRequired();
                level.addFreshEntity(warrior);
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Krieger-Reihe {}: {} ({}), {}", row, realm.displayName().getString(), colors[row],
                    realm.femaleRuler() ? "Herrscherin" : "Herrscher");
        }
    }

    /** Eine Wand aus Bannern: vorn die vier großen Reiche, dahinter sechzehn kleinere. */
    private static void banners(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            for (RealmWarriorEntity old : level.getEntitiesOfClass(RealmWarriorEntity.class,
                    new net.minecraft.world.phys.AABB(KX - 30, SY - 4, KZ - 20, KX + 30, SY + 20, KZ + 30))) {
                old.discard();
            }
            Showcase.fill(level, new BlockPos(KX - 12, SY, KZ - 12), new BlockPos(KX + 12, SY + 8, KZ + 6), Blocks.AIR.defaultBlockState());
            List<Realm> realms = new ArrayList<>();
            DyeColor[] fields = {DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.BLACK, DyeColor.PURPLE, DyeColor.YELLOW, DyeColor.WHITE};
            for (int i = 0; i < 16; i++) {
                realms.add(withField(fields[i % fields.length], 20 + i, realms));
            }
            // hinten zwei Reihen zu acht, vorn die großen Reiche
            for (int i = 0; i < 16; i++) {
                int row = i / 8;
                int x = KX - 7 + (i % 8) * 2;
                int z = KZ - 4 - row * 3;
                int y = SY + row * 2;
                if (row > 0) {
                    Showcase.fill(level, new BlockPos(x, SY, z), new BlockPos(x, y - 1, z), Blocks.STONE_BRICKS.defaultBlockState());
                }
                banner(level, new BlockPos(x, y, z), realms.get(i));
                KingdomsAtWar.LOGGER.info("[Showcase] Banner {}: {} – {}", i, realms.get(i).displayName().getString(),
                        realms.get(i).heraldry(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN)).layers()
                                .stream().map(l -> l.pattern().unwrapKey().map(k -> k.identifier().getPath()).orElse("?") + "/" + l.color()).toList());
            }
            Realm[] great = Realm.values();
            for (int i = 0; i < great.length; i++) {
                banner(level, new BlockPos(KX - 5 + i * 3 + (i >= 2 ? 1 : 0), SY, KZ + 1), great[i]);
            }
        }));
        steps.add(Step.waitTicks(20));
        BiomeBeastShowcase.look(steps, KX + 1.0, SY + 1.2, KZ + 7.5, KX + 1.0, SY + 2.6, KZ - 4.0);
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("reich_banner"));
    }

    private static void banner(ServerLevel level, BlockPos pos, Realm realm) {
        level.setBlock(pos, realm.standingBanner().defaultBlockState().setValue(BannerBlock.ROTATION, RotationSegment.convertToSegment(0.0f)), 3);
        if (level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
            banner.applyComponentsFromItemStack(realm.banner(level.registryAccess()));
            banner.setChanged();
            level.sendBlockUpdated(pos, banner.getBlockState(), banner.getBlockState(), 3);
        }
    }
}
