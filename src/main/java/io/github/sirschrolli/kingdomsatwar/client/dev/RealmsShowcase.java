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
            new Pick("weiss", CastleStyle.WEISS, Realm.Seat.FORTRESS, Biomes.SUNFLOWER_PLAINS),
            new Pick("tuff", CastleStyle.TUFF, Realm.Seat.KEEP, Biomes.MEADOW),
            new Pick("schiefer", CastleStyle.SCHIEFER, Realm.Seat.CASTLE, Biomes.SNOWY_PLAINS),
            new Pick("lehm", CastleStyle.LEHM, Realm.Seat.KEEP, Biomes.SAVANNA),
            new Pick("rotsand", CastleStyle.ROTSAND, Realm.Seat.FORTRESS, Biomes.DESERT),
            new Pick("grau", CastleStyle.EISENMARK, Realm.Seat.CASTLE, Biomes.FOREST)};

    /** Die Reiche der gebauten Burgen (für den Titel an der Grenze). */
    private static final Realm[] BUILT = new Realm[PICKS.length];

    /**
     * Blickwinkel (Füße x, y, z; Ziel x, y, z) in Burgkoordinaten nach der Größe der Burg: schräg von vorn, von hinten oben, im
     * Thronsaal. {@code c}: 0–4 wie in {@link CastleShowcase}, 5 Größe, 6 Bergfried x, 7 Saalboden, 8 Südwand, 9 Nordwand, 10 Wehrgang.
     */
    private static double[] view(double[] c, int kind) {
        double p = c[5];
        double mid = Math.max(6.0, c[10] * 0.5);
        return switch (kind) {
            case 0 -> new double[] {1.05 * p, 0.7 * p, 1.5 * p, 0, mid, -0.12 * p};
            case 1 -> new double[] {-1.35 * p, 1.2 * p, -1.15 * p, 0, mid * 0.6, 0};
            default -> new double[] {c[6] + 0.5, c[7] + 1, c[8] - 0.6, c[6], c[7] + 3.4, c[9] + 1};
        };
    }

    /** Wie {@link CastleShowcase#at}, aber der Blickwinkel wird erst berechnet, wenn die Burg steht. */
    private static Step at(double[] c, int kind) {
        return Step.once(minecraft -> {
            if (c[3] < 0) {
                return;
            }
            double[] v = view(c, kind);
            Rotation rotation = Rotation.values()[(int) c[4]];
            double[] eye = turn(v[0], v[2], rotation);
            double[] look = turn(v[3], v[5], rotation);
            double lx = look[0] - eye[0];
            double ly = v[4] - (v[1] + 1.62);
            double lz = look[1] - eye[1];
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT,
                    "execute in minecraft:overworld run tp @s %.2f %.2f %.2f %.1f %.1f", c[0] + eye[0], c[2] + v[1], c[1] + eye[1], yaw, pitch));
        });
    }

    private static double[] turn(double x, double z, Rotation rotation) {
        return switch (rotation) {
            case NONE -> new double[] {x, z};
            case CLOCKWISE_90 -> new double[] {-z, x};
            case CLOCKWISE_180 -> new double[] {-x, -z};
            case COUNTERCLOCKWISE_90 -> new double[] {z, -x};
        };
    }

    /** Größe und Bergfried der Burg in {@code c} merken (für die Blickwinkel). */
    private static void measure(double[] c, io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan plan) {
        c[5] = plan.platform();
        if (plan instanceof io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastleDesign design) {
            c[6] = design.keepX();
            c[7] = design.hallFloor();
            c[8] = design.keepSouth();
            c[9] = design.keepNorth();
            c[10] = design.keepRoof();
        }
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
            if (extrasOnly && i != 2) {
                continue;
            }
            Pick pick = PICKS[i];
            int index = i;
            double[] c = new double[20];
            steps.add(Step.server(level -> place(level, pick, index, c)));
            steps.add(Step.until(() -> c[3] != 0, 6000));
            for (int n = 0; n < (extrasOnly ? 0 : 3); n++) {
                steps.add(n == 0 ? atWorld(c) : at(c, n));
                steps.add(Step.waitTicks(n == 0 ? 160 : 60));
                steps.add(Step.waitForChunks(1500));
                steps.add(Step.screenshot("reich_" + index + "_" + pick.name() + "_" + n));
            }
            if (index == 2) {
                village(steps, c);
                // an der Grenze: der Titel beim ersten Betreten
                steps.add(atWorld(c));
                steps.add(Step.waitTicks(extrasOnly ? 160 : 40));
                steps.add(Step.waitForChunks(1500));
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
    // Von der Welt erzeugt
    // =====================================================================================

    /**
     * {@code reichswelt}: Die Welt erzeugt die Burgen der kleineren Reiche an ihren berechneten Orten rings um den Ursprung – so, wie
     * man sie im Spiel findet (mit Bäumen, Schnee und Gelände); je zwei Blicke.
     */
    static void world(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        // wie dicht die Reiche sitzen (Felder ohne Sitz: Meer, Gebirge, Stammburgen, Nester, Siegelkreis)
        steps.add(Step.server(level -> {
            int seats = 0;
            int cells = 0;
            StringBuilder map = new StringBuilder();
            for (int cz = -6; cz <= 6; cz++) {
                map.append('\n');
                for (int cx = -6; cx <= 6; cx++) {
                    cells++;
                    var site = io.github.sirschrolli.kingdomsatwar.war.RealmMap.site(level, cx, cz);
                    if (site != null) {
                        seats++;
                    }
                    map.append(site == null ? '.' : switch (site.realm().seat()) {
                        case KEEP -> 'k';
                        case CASTLE -> 'B';
                        default -> 'F';
                    });
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Sitze: {} von {} Feldern{}", seats, cells, map);
        }));
        // eine bunte Auswahl: Bergfried, Burg und Festung im Grünen, dazu je eine im Norden und in der Steppe oder Wüste
        steps.add(Step.server(RealmsShowcase::chooseCells));
        for (int i = 0; i < CHOSEN.length; i++) {
            int index = i;
            double[] c = new double[20];
            steps.add(Step.server(level -> {
                if (CHOSEN[index] == null) {
                    c[3] = -1;
                    return;
                }
                generate(level, CHOSEN[index][0], CHOSEN[index][1], c);
            }));
            steps.add(Step.until(() -> c[3] != 0, 6000));
            for (int n = 0; n < 2; n++) {
                int kind = n;
                steps.add(kind == 0 ? atWorld(c) : at(c, kind));
                steps.add(Step.waitTicks(kind == 0 ? 160 : 60));
                steps.add(Step.waitForChunks(1500));
                steps.add(Step.screenshot("reichswelt_" + index + "_" + n));
            }
        }
    }

    /** Die Felder, deren Burgen die Welt zeigt (von {@link #chooseCells} gewählt). */
    private static final int[][] CHOSEN = new int[8][];

    /**
     * Wählt rings um den Ursprung Sitze aus: im gemäßigten Land je einen Bergfried, eine Burg und eine Festung, dazu zwei im Norden
     * und zwei in Steppe oder Wüste, und noch einen beliebigen – nach Klima und Größe verschieden.
     */
    private static void chooseCells(ServerLevel level) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var resolver = generator.getBiomeSource().createResolver(
                random.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED));
        String[] wanted = {"TEMPERATE/KEEP", "TEMPERATE/CASTLE", "TEMPERATE/FORTRESS", "COLD/*", "ARID/*", "COLD/*", "ARID/*", "*/*"};
        boolean[] filled = new boolean[wanted.length];
        java.util.Arrays.fill(CHOSEN, null);
        for (int ring = 0; ring <= 10; ring++) {
            for (int cx = -ring; cx <= ring; cx++) {
                for (int cz = -ring; cz <= ring; cz++) {
                    if (Math.max(Math.abs(cx), Math.abs(cz)) != ring) {
                        continue;
                    }
                    var site = io.github.sirschrolli.kingdomsatwar.war.RealmMap.site(level, cx, cz);
                    if (site == null) {
                        continue;
                    }
                    int y = generator.getBaseHeight(site.x(), site.z(), Heightmap.Types.WORLD_SURFACE_WG, level, random);
                    CastleStyle.Climate climate = CastleStyle.Climate.of(resolver.getNoiseBiome(QuartPos.fromBlock(site.x()), QuartPos.fromBlock(y),
                            QuartPos.fromBlock(site.z())).value());
                    String seat = site.realm().seat().name();
                    for (int i = 0; i < wanted.length; i++) {
                        String[] w = wanted[i].split("/");
                        if (!filled[i] && (w[0].equals("*") || w[0].equals(climate.name())) && (w[1].equals("*") || w[1].equals(seat))) {
                            filled[i] = true;
                            CHOSEN[i] = new int[] {cx, cz};
                            KingdomsAtWar.LOGGER.info("[Showcase] gewählt {}: Feld {}/{} ({} {})", wanted[i], cx, cz, climate, seat);
                            break;
                        }
                    }
                }
            }
        }
    }

    /** Zum besten Blick (in Weltkoordinaten, von {@link #bestView} gesucht). */
    private static Step atWorld(double[] c) {
        return Step.once(minecraft -> {
            if (c[3] < 0) {
                return;
            }
            double lx = c[15] - c[12];
            double ly = c[16] - (c[13] + 1.62);
            double lz = c[17] - c[14];
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT,
                    "execute in minecraft:overworld run tp @s %.2f %.2f %.2f %.1f %.1f", c[12], c[13], c[14], yaw, pitch));
        });
    }

    /**
     * Der freieste Blick auf die Burg: rundum und in drei Höhen der, bei dem am wenigsten Bäume und Gelände zwischen Auge und Burg
     * stehen (die Torseite leicht bevorzugt). Ergebnis in {@code c[12..17]} (Auge, Ziel).
     */
    private static void bestView(ServerLevel level, double[] c, RealmCastlePiece piece) {
        double p = c[5];
        BlockPos center = piece.center();
        double tx = center.getX() + 0.5;
        double ty = center.getY() + Math.max(6.0, c[10] * 0.55);
        double tz = center.getZ() + 0.5;
        double gate = switch (piece.rotation()) {
            case NONE -> Math.PI / 2;
            case CLOCKWISE_90 -> Math.PI;
            case CLOCKWISE_180 -> -Math.PI / 2;
            case COUNTERCLOCKWISE_90 -> 0.0;
        };
        double best = Double.MAX_VALUE;
        for (int a = 0; a < 24; a++) {
            double ang = a * Math.PI / 12;
            for (double h : new double[] {0.5, 0.75, 1.0}) {
                double ex = tx + Math.cos(ang) * 1.75 * p;
                double ez = tz + Math.sin(ang) * 1.75 * p;
                double ey = center.getY() + h * p;
                int blocked = obstruction(level, ex, ey + 1.62, ez, tx, ty, tz, center, p);
                double off = Math.abs(Math.atan2(Math.sin(ang - gate), Math.cos(ang - gate)));
                double score = blocked * 10.0 + off * 4.0 + Math.abs(h - 0.75) * 6.0;
                if (score < best) {
                    best = score;
                    c[12] = ex;
                    c[13] = ey;
                    c[14] = ez;
                }
            }
        }
        c[15] = tx;
        c[16] = ty;
        c[17] = tz;
    }

    /** Was zwischen Auge und Burg steht (Laub, Stämme, Gelände) – gezählt nur außerhalb der Burg. */
    private static int obstruction(ServerLevel level, double x0, double y0, double z0, double x1, double y1, double z1, BlockPos center,
            double radius) {
        int count = 0;
        BlockPos last = null;
        double length = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        for (double d = 0.0; d < length; d += 0.5) {
            double t = d / length;
            double x = x0 + (x1 - x0) * t;
            double y = y0 + (y1 - y0) * t;
            double z = z0 + (z1 - z0) * t;
            if (Math.abs(x - center.getX()) < radius && Math.abs(z - center.getZ()) < radius) {
                break;
            }
            BlockPos pos = BlockPos.containing(x, y, z);
            if (pos.equals(last)) {
                continue;
            }
            last = pos;
            if (!level.getBlockState(pos).isAir()) {
                count++;
            }
        }
        return count;
    }

    /** Die Burg im Feld (cellX, cellZ) von der Welt erzeugen lassen. */
    private static void generate(ServerLevel level, int cellX, int cellZ, double[] c) {
        long started = System.currentTimeMillis();
        io.github.sirschrolli.kingdomsatwar.war.RealmMap.Site site = io.github.sirschrolli.kingdomsatwar.war.RealmMap.site(level, cellX, cellZ);
        if (site == null) {
            KingdomsAtWar.LOGGER.info("[Showcase] Feld {}/{}: kein Sitz", cellX, cellZ);
            c[3] = -1;
            return;
        }
        Holder<net.minecraft.world.level.levelgen.structure.Structure> holder = level.registryAccess()
                .lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .getOrThrow(io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures.REALM_CASTLE_STRUCTURE);
        var start = level.getChunk(site.x() >> 4, site.z() >> 4, ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(holder.value());
        if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof RealmCastlePiece piece)) {
            KingdomsAtWar.LOGGER.info("[Showcase] Feld {}/{}: Sitz von {} bei {}/{}, aber keine Burg erzeugt", cellX, cellZ, site.realm().id(),
                    site.x(), site.z());
            c[3] = -1;
            return;
        }
        BoundingBox box = piece.getBoundingBox();
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) {
            for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        BlockPos center = piece.center();
        measure(c, piece.plan());
        c[0] = center.getX() + 0.5;
        c[1] = center.getZ() + 0.5;
        c[2] = center.getY();
        c[4] = piece.rotation().ordinal();
        bestView(level, c, piece);
        c[3] = 1;
        Holder<Biome> biome = level.getBiome(center);
        KingdomsAtWar.LOGGER.info("[Showcase] Feld {}/{}: {} ({}) bei {} ({}, {}), Bauweise {} – {}, {} ms", cellX, cellZ,
                piece.realm().displayName().getString(), piece.realm().id(), center, piece.rotation(),
                biome.unwrapKey().map(k -> k.identifier().getPath()).orElse("?"), styleName(piece.style()), piece.plan(),
                System.currentTimeMillis() - started);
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
            // auch von außen über den Mast hinweg auf den Platz (das Banner zeigt beidseitig sein Wappen)
            for (int way = -1; way <= 1; way += 2) {
            for (int side = -2; side <= 2; side++) {
                for (double reach : new double[] {5.0, 7.0, 9.0}) {
                    for (double up : new double[] {1.0, 2.5, 4.5}) {
                        double ex = banner.getX() + 0.5 + way * dx * reach + dz * side * 2.5;
                        double ey = banner.getY() + up;
                        double ez = banner.getZ() + 0.5 + way * dz * reach - dx * side * 2.5;
                        int blocked = blocked(level, ex, ey + 1.62, ez, banner.getX() + 0.5, banner.getY() + 0.6, banner.getZ() + 0.5)
                                + clutter(level, ex, ey + 1.62, ez);
                        double score = blocked * 10.0 + Math.abs(reach - 6.0) + Math.abs(up - 2.5) * 0.5 + Math.abs(side) * 0.3
                                + (way > 0 ? 1.5 : 0.0);
                        if (score < best) {
                            best = score;
                            v[0] = ex;
                            v[1] = ey;
                            v[2] = ez;
                        }
                    }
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

    /** Was dicht vor dem Auge steht (Pfosten, Ketten, Laub): verdeckt das halbe Bild. */
    private static int clutter(ServerLevel level, double x, double y, double z) {
        int count = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (!level.getBlockState(BlockPos.containing(x + dx, y + dy, z + dz)).isAir()) {
                        count++;
                    }
                }
            }
        }
        return count / 4;
    }

    /** Wie viele feste Blöcke zwischen Auge und Ziel stehen (für einen freien Blick). */
    private static int blocked(ServerLevel level, double x0, double y0, double z0, double x1, double y1, double z1) {
        int count = 0;
        BlockPos last = null;
        for (double t = 0.0; t < 0.9; t += 0.02) {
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
        measure(c, piece.plan());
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
        bestView(level, c, piece);
        c[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Reich {}: {} ({}), Sitz {}, Bauweise {} (gewünscht {}), Klima {}, {} bei {} (Unebenheit {}), {} ms",
                index, realm.displayName().getString(), realm.id(), realm.seat(), styleName(piece.style()), pick.name(), climate,
                biome.unwrapKey().map(k -> k.identifier().getPath()).orElse("?"), center, bestRelief, System.currentTimeMillis() - started);
        KingdomsAtWar.LOGGER.info("[Showcase]   Herrscher {}, Stärke {}, Schwäche {} – {}", realm.ruler().getString(), realm.strength().id(),
                realm.weakness().id(), piece.plan());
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
