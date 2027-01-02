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
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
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
    /** So viele Ungeheuer lungern ständig an der Baustelle herum (auch tagsüber). */
    private static final int MONSTERS = Integer.getInteger("kingdomsatwar.soakMonsters", 0);
    private static final List<Mob> LURKING = new ArrayList<>();
    /** Ohne Fortschritt so lange (Ticks), gilt als Stillstand. */
    private static final int STALL = 300;

    private static final UUID OWNER = new UUID(77L, 77L);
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
    private static int fled;

    private BuilderSoak() {}

    @FunctionalInterface
    private interface Search {
        @Nullable Object at(ServerLevel world, BlockPos from) throws Exception;
    }

    /** Ruft eine Suche der Mod auf, die nur ihr eigenes Paket kennt. */
    private static @Nullable Object call(Class<?> type, String name, Object... args) throws Exception {
        for (var method : type.getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                boolean fits = true;
                for (int i = 0; i < args.length; i++) {
                    Class<?> want = method.getParameterTypes()[i];
                    fits &= args[i] == null || want.isInstance(args[i]) || want == int.class && args[i] instanceof Integer || want == long.class && args[i] instanceof Long;
                }
                if (fits) {
                    method.setAccessible(true);
                    return method.invoke(null, args);
                }
            }
        }
        throw new NoSuchMethodException(type.getSimpleName() + "." + name);
    }

    /**
     * Hängersuche ({@code -Dkingdomsatwar.stalls=true}): Wie lange hält jede Suche, die ein Spieler auslösen kann (Karte kaufen, Tafel öffnen,
     * Rätsel beginnen …), das Spiel an? Jede läuft an sechs Stellen der Welt, beim ersten Mal und noch einmal.
     */
    private static void stalls(MinecraftServer server) {
        ServerLevel world = server.overworld();
        java.util.Map<String, Search> searches = new java.util.LinkedHashMap<>();
        searches.put("Reiche (Lage der Stammburgen)", (w, p) -> io.github.sirschrolli.kingdomsatwar.war.RealmLocator.all(w));
        searches.put("Nester aller Drachen", (w, p) -> io.github.sirschrolli.kingdomsatwar.worldgen.lair.NestLocator.all(w));
        searches.put("Siegelkreis", (w, p) -> io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLocator.approximateCenter(w));
        searches.put("Atoll", (w, p) -> io.github.sirschrolli.kingdomsatwar.worldgen.atoll.AtollLocator.center(w));
        searches.put("nächstes Dorf", (w, p) -> io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator.nearest(w, p, null, 3));
        searches.put("Dörfer im Umkreis", (w, p) -> io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator.within(w, p, 1500));
        searches.put("Steckbrieftafel", (w, p) -> io.github.sirschrolli.kingdomsatwar.bounty.Bounties.offers(w, p));
        searches.put("Karte: Magierturm", (w, p) -> call(Class.forName("io.github.sirschrolli.kingdomsatwar.economy.citizen.Maps"), "nearestMageTower", w, p));
        searches.put("Karte: Reich", (w, p) -> call(Class.forName("io.github.sirschrolli.kingdomsatwar.economy.citizen.Maps"), "realmMap", w, p));
        searches.put("Karte: Nest", (w, p) -> io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading.nearestNest(w, p));
        searches.put("Karte: Ausgrabung", (w, p) -> io.github.sirschrolli.kingdomsatwar.worldgen.site.DigSite.nearestOther(w, p));
        searches.put("Karte: Dungeon", (w, p) -> io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMaps.create(w, p));
        searches.put("Karte zeichnen", (w, p) -> io.github.sirschrolli.kingdomsatwar.economy.citizen.Maps.explorerMap(w, p.offset(3000, 0, 1000), "item.kingdomsatwar.map.nest"));
        searches.put("Rätselkarte", (w, p) -> io.github.sirschrolli.kingdomsatwar.riddle.RiddleHunts.create(w, p, net.minecraft.util.RandomSource.create(p.asLong())));
        searches.put("Expedition", (w, p) -> io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionTrails.plan(w, p, p.asLong()));
        searches.put("Reiche ringsum", (w, p) -> io.github.sirschrolli.kingdomsatwar.war.RealmMap.around(w, p, 2));
        searches.put("Vulkan", (w, p) -> io.github.sirschrolli.kingdomsatwar.volcano.Volcanoes.nearest(w, p));
        for (String id : List.of("crypt", "dwarf_hall", "brood_grotto")) {
            searches.put("Auftrag: " + id, (w, p) -> w.getChunkSource().getGenerator().findNearestMapStructure(w, net.minecraft.core.HolderSet.direct(
                    w.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(net.minecraft.resources.ResourceKey.create(
                            net.minecraft.core.registries.Registries.STRUCTURE, KingdomsAtWar.id(id)))), p, 24, false));
        }
        searches.forEach((name, search) -> {
            StringBuilder first = new StringBuilder();
            long again = 0;
            int none = 0;
            for (int[] spot : new int[][] {{40, 60}, {3000, -2500}, {-6000, 1500}, {9000, 9000}, {-12000, -7000}, {500, 14000}}) {
                BlockPos from = new BlockPos(spot[0], 70, spot[1]);
                try {
                    long start = System.nanoTime();
                    Object hit = search.at(world, from);
                    long middle = System.nanoTime();
                    search.at(world, from);
                    again = Math.max(again, (System.nanoTime() - middle) / 1_000_000L);
                    none += hit == null ? 1 : 0;
                    first.append(' ').append((middle - start) / 1_000_000L);
                } catch (Exception e) {
                    KingdomsAtWar.LOGGER.error("[Hänger] {} bei {}: {}", name, from.toShortString(), e.getCause() != null ? e.getCause().toString() : e.toString());
                }
            }
            KingdomsAtWar.LOGGER.info("[Hänger] {}: beim ersten Mal{} ms, danach höchstens {} ms, ohne Fund {} von 6", name, first, again, none);
        });
        KingdomsAtWar.LOGGER.info("[Zählung] FERTIG");
    }

    /** Zählung der Bauwerke ({@code -Dkingdomsatwar.census=FELDER}): Wie weit ist es im Mittel bis zum nächsten jeder Art? */
    private static void census(MinecraftServer server) {
        int fields = Integer.getInteger("kingdomsatwar.census", 0);
        for (ServerLevel world : server.getAllLevels()) {
            for (var c : io.github.sirschrolli.kingdomsatwar.worldgen.StructureSpacing.census(world.getChunkSource().getGeneratorState(), fields)) {
                KingdomsAtWar.LOGGER.info("[Zählung] {} {}: Raster {}, {} Felder, {} mit Grund, {} frei -> im Mittel {} Blöcke, Abdruck {}", world.dimension().identifier().getPath(),
                        c.id(), c.spacing(), c.fields(), c.ground(), c.free(), c.distance(), Long.toHexString(c.print()));
            }
        }
        for (ServerLevel world : server.getAllLevels()) {
            KingdomsAtWar.LOGGER.info("[Zählung] Kosten {}: {}", world.dimension().identifier().getPath(),
                    io.github.sirschrolli.kingdomsatwar.worldgen.StructureSpacing.costs(world.getChunkSource().getGeneratorState()));
        }
        maps(server.overworld(), "kingdomsatwar:sea_dragon", net.minecraft.tags.StructureTags.ON_TREASURE_MAPS, "kingdomsatwar:tide_shrine", 75, fields);
        maps(server.overworld(), "kingdomsatwar:pirate_ship", io.github.sirschrolli.kingdomsatwar.registry.ModTags.Structures.ON_PIRATE_MAPS, "", 50, fields);
        tales(server.overworld());
        KingdomsAtWar.LOGGER.info("[Zählung] FERTIG");
    }

    /**
     * Wie lange steht das Spiel still, wenn ein Reisender von einem Ort erzählt? Vergleicht für jeden Ort, von dem jemand erzählen kann, die
     * begrenzte Suche mit der vollen: Beide müssen dasselbe finden.
     */
    private static void tales(ServerLevel world) {
        List<String> ids = new ArrayList<>(io.github.sirschrolli.kingdomsatwar.campfire.Sagas.SITES);
        ids.addAll(List.of("raeuberlager", "karawanserei", "wasserstollen", "gezeitenschrein", "pruefungsarena", "dungeon", "tiefer_kerker", "spiegel", "brutgrotte"));
        for (var wonder : io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders.all()) {
            if (io.github.sirschrolli.kingdomsatwar.command.KawPlaces.level(wonder.kind().world()) == net.minecraft.world.level.Level.OVERWORLD) {
                ids.add(wonder.place());
            }
        }
        for (String id : ids) {
            var site = io.github.sirschrolli.kingdomsatwar.command.KawPlaces.site(id);
            if (site == null) {
                KingdomsAtWar.LOGGER.warn("[Zählung] Erzählung: {} gibt es nicht", id);
                continue;
            }
            long near = 0;
            long far = 0;
            int found = 0;
            int wrong = 0;
            for (int[] spot : new int[][] {{0, 0}, {6000, -3000}, {-7000, 4000}, {15000, 15000}}) {
                BlockPos from = new BlockPos(spot[0], 64, spot[1]);
                long start = System.nanoTime();
                var close = site.finder().within(world, from, 3000.0);
                long middle = System.nanoTime();
                var any = site.finder().find(world, from);
                long end = System.nanoTime();
                near = Math.max(near, (middle - start) / 1_000_000L);
                far = Math.max(far, (end - middle) / 1_000_000L);
                found += close != null ? 1 : 0;
                double dx = any == null ? 0.0 : any.center().getX() - from.getX();
                double dz = any == null ? 0.0 : any.center().getZ() - from.getZ();
                boolean inside = any != null && dx * dx + dz * dz <= 9.0e6;
                wrong += inside != (close != null) || inside && !close.center().equals(any.center()) ? 1 : 0;
            }
            KingdomsAtWar.LOGGER.info("[Zählung] Erzählung {}: {} von 4 in der Nähe, längste Suche {} ms (ohne Grenze danach {} ms){}", id, found, near, far,
                    wrong > 0 ? " FALSCH: " + wrong : "");
        }
    }

    /** Wie oft führt eine Karte, die man in diesen Bauwerken findet, wirklich zu einem Ziel – und wie lange sucht sie danach? */
    private static void maps(ServerLevel world, String from, net.minecraft.tags.TagKey<net.minecraft.world.level.levelgen.structure.Structure> goal, String kind,
                             int rings, int fields) {
        var state = world.getChunkSource().getGeneratorState();
        int asked = 0;
        int found = 0;
        long longest = 0;
        for (net.minecraft.world.level.ChunkPos spot : io.github.sirschrolli.kingdomsatwar.worldgen.StructureSpacing.spots(state, from, fields)) {
            if (++asked > 16) {
                break;
            }
            long start = System.nanoTime();
            BlockPos at = spot.getMiddleBlockPosition(60);
            BlockPos hit = world.findNearestMapStructure(goal, at, rings, false);
            long took = (System.nanoTime() - start) / 1_000_000L;
            longest = Math.max(longest, took);
            found += hit != null ? 1 : 0;
            double share = kind.isEmpty() ? 0.0 : io.github.sirschrolli.kingdomsatwar.worldgen.StructureSpacing.share(state, kind, spot, rings, 5);
            KingdomsAtWar.LOGGER.info("[Zählung] Karte aus {} bei {}: {} nach {} ms; Platz auf {} % der Chunks", from, at.toShortString(),
                    hit == null ? "kein Ziel" : "Ziel " + Math.round(Math.sqrt(hit.distSqr(at))) + " Blöcke weit", took, Math.round(share * 1000.0) / 10.0);
        }
        KingdomsAtWar.LOGGER.info("[Zählung] Karten aus {}: {} von {} führen zu einem Ziel, längste Suche {} ms", from, found, Math.min(asked, 16), longest);
    }

    public static void init() {
        if (Boolean.getBoolean("kingdomsatwar.stalls")) {
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStartedEvent.class, event -> stalls(event.getServer()));
        }
        if (Integer.getInteger("kingdomsatwar.census", 0) > 0) {
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStartedEvent.class, event -> census(event.getServer()));
        }
        if (DAYS > 0) {
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> tick(event.getServer()));
        }
    }

    private static void tick(MinecraftServer server) {
        if (--wait > 0) {
            return;
        }
        if (town == null) {
            Town saved = Towns.of(server).byOwner(OWNER);
            if (saved != null) {
                // dieselbe Welt noch einmal gestartet: Es geht weiter, wo es aufgehört hat (auch mitten im Bau)
                town = saved;
                level = server.overworld();
                types();
                KingdomsAtWar.LOGGER.info("[Dauerlauf] Siedlung geladen: {} Gebäude, {} Baustellen, {} Baumeister", saved.buildings().size(), saved.projects().size(),
                        builders(server.overworld(), saved).size());
            } else {
                found(server.overworld());
            }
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
        Town made = Town.found(OWNER, "Dauerlauf", "Prüfstein", world.dimension(), banner, world.getGameTime());
        Towns.of(world.getServer()).add(made);
        // drei Truhen am Banner – dort, wo es nicht gleich fünf Blöcke hinuntergeht (sonst zählen sie nicht zum Lager)
        int chests = 0;
        for (int i = 0; i < 81 && chests < 3; i++) {
            int dx = i % 9 - 4;
            int dz = i / 9 - 4;
            BlockPos chest = top(world, banner.getX() + dx, banner.getZ() + dz);
            if (Math.abs(dx) + Math.abs(dz) >= 2 && Math.abs(chest.getY() - banner.getY()) <= 3) {
                world.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
                chests++;
            }
        }
        level = world;
        town = made;
        fill(world, made);
        for (int i = 0; i < BUILDERS; i++) {
            TownManager.spawnCitizen(world, made, Profession.BUILDER);
        }
        types();
        KingdomsAtWar.LOGGER.info("[Dauerlauf] Siedlung bei {} (Höhenunterschied {}), {} Baumeister", banner.toShortString(), best, BUILDERS);
    }

    private static void types() {
        for (BuildingType type : BuildingType.values()) {
            if (type != BuildingType.CUSTOM && !type.castle() && (ONLY.isEmpty() || Arrays.asList(ONLY.split(",")).contains(type.id()))) {
                LIST.add(type);
            }
        }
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
        if (MONSTERS > 0 && project != null && world.getGameTime() % 40 == 0) {
            lurk(world, project);
        }
        if (project != current) {
            if (current != null && !town.projects().contains(current)) {
                done++;
                KingdomsAtWar.LOGGER.info("[Dauerlauf] fertig: {}/{} in {} Arbeitsticks; ohne Fortschritt: gehen {}, stehen {}, Baustoff {}, anderes {}; längste Pause {}",
                        current.type.id(), current.design, projectTicks, GAPS[0], GAPS[1], GAPS[2], GAPS[3], longest);
            }
            if (MONSTERS > 0 && fled > 0) {
                KingdomsAtWar.LOGGER.info("[Dauerlauf]   davon {} Ticks auf der Flucht", fled);
            }
            Arrays.fill(GAPS, 0);
            longest = 0;
            fled = 0;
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
        if (still > 20 && !LURKING.isEmpty() && builders(world, town).stream().anyMatch(c -> c.goalSelector.getAvailableGoals().stream()
                .anyMatch(g -> g.isRunning() && g.getGoal().getClass().getSimpleName().equals("Flee")))) {
            fled++;
        }
        if (still == STALL || still > STALL && still / 1000 > reported) {
            reported = still / 1000;
            report(world, town, project);
        }
    }

    /** Ungeheuer, die an der Baustelle herumlungern: nie weit weg, auch bei Tag, und nie weniger als bestellt. */
    private static void lurk(ServerLevel world, Town.Project project) {
        LURKING.removeIf(m -> !m.isAlive() || m.isRemoved());
        BlockPos site = project.origin;
        for (Mob m : LURKING) {
            m.clearFire();
            if (m.blockPosition().distManhattan(site) > 28) {
                BlockPos back = top(world, site.getX() + 7, site.getZ() + 6);
                m.teleportTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
            }
        }
        while (LURKING.size() < MONSTERS) {
            var kinds = List.of(ModEntities.ZOMBIE, ModEntities.SKELETON, ModEntities.CREEPER, ModEntities.SPIDER);
            Mob m = kinds.get(LURKING.size() % kinds.size()).get().create(world, EntitySpawnReason.COMMAND);
            double angle = world.getRandom().nextDouble() * Math.PI * 2.0;
            BlockPos at = top(world, site.getX() + (int) Math.round(Math.cos(angle) * 9.0), site.getZ() + (int) Math.round(Math.sin(angle) * 9.0));
            m.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
            m.setPersistenceRequired();
            m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            world.addFreshEntity(m);
            LURKING.add(m);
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
