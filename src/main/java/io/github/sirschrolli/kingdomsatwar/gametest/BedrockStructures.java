package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.abyss.hoard.HoardPiece;
import io.github.sirschrolli.kingdomsatwar.arena.CreatorArena;
import io.github.sirschrolli.kingdomsatwar.arena.CreatorStages;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.fae.feature.MondsteinbruchFeature;
import io.github.sirschrolli.kingdomsatwar.fae.feature.MystikStageFeature;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorHall;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.Settle;
import io.github.sirschrolli.kingdomsatwar.worldgen.atoll.AtollPiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.citadel.CitadelPiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.clock.ClockTowerPiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.kraken.KrakenMawPiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.LairContext;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.LairDesign;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.LairDesigns;
import io.github.sirschrolli.kingdomsatwar.worldgen.merfolk.SeaVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.SeaLevel;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmTowerPiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCirclePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.shepherd.SoulPenPiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteLab;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders;
import io.github.sirschrolli.kingdomsatwar.worldgen.throne.ThronePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.tower.MageArenaBuilder;
import io.github.sirschrolli.kingdomsatwar.worldgen.tower.MageTowerPiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.ShadowSitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.ShadowSiteStructure;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.UmbrerVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.UmbrerVillageStructure;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillageStructure;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLayout;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import io.github.sirschrolli.kingdomsatwar.worldgen.weaver.StarWebPiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.witch.WitchGrottoPiece;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import java.util.stream.Collectors;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Kein Test, sondern ein Werkzeug für die Bedrock-Fassung (seit 22. Dezember 2026): Mit {@code -Dkingdomsatwar.bauwerke=ORDNER} baut
 * „bedrock_structures“ jedes Bauwerk der Mod in mehreren Spielarten auf vorbereitetem Grund und schreibt auf, was es gesetzt hat –
 * {@code NAME.json} (Kasten, Palette, Blockentitäten, Wesen, Anker) und {@code NAME.bin} (die Blöcke). Nur, was der Baumeister wirklich
 * angefasst hat, steht darin (auch Luft, die er freiräumt); alles Übrige ist Gelände und bleibt auf Bedrock, wie es ist.
 *
 * <p>{@code -Dkingdomsatwar.bauten=a+b}: nur Muster, deren Name so beginnt (leer: alle). Gelesen wird das von
 * {@code bedrock/tools/kaw/structures.py}. Muster, die mit {@code feature/} beginnen, sind die Gewächse und Felsen der Weltgenerierung
 * (Bäume, Findlinge, Nadeln, Tümpel …): {@code feature/PFAD_n}, sechs je Datei unter {@code worldgen/feature}; ihr Anker {@code origin}
 * ist die Stelle, an die das Feature gesetzt wurde (alles mit kleinerem y steckt im Boden).
 *
 * <p>Format der Blöcke, je Bauteil im eigenen Kasten: Paare aus (Nummer der Palette + 1, Anzahl) als Zahlen veränderlicher Länge, Reihenfolge
 * x, darin z, darin y; 0 heißt „nicht angefasst“.
 */
final class BedrockStructures {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EXPORT =
            ModGameTests.TEST_FUNCTIONS.register("bedrock_structures", () -> BedrockStructures::export);
    private static final BlockPos ORIGIN = new BlockPos(48008, 140, 52008);

    /**
     * Worauf ein Muster steht; {@code depth}: Wassertiefe bei WATER und SEABED (0: wie üblich); {@code height}: auf LAND der oberste Block je
     * Säule ({@code null}: eben), was darin unter {@code sea} liegt, steht unter Wasser.
     */
    private record Site(Wonders.Ground ground, SiteKind.World world, boolean sand, int depth, @Nullable IntBinaryOperator height, int sea,
            @Nullable Cover cover) {
        Site(Wonders.Ground ground, SiteKind.World world, boolean sand, int depth, @Nullable IntBinaryOperator height, int sea) {
            this(ground, world, sand, depth, height, sea, null);
        }

        Site(Wonders.Ground ground, SiteKind.World world, boolean sand, int depth) {
            this(ground, world, sand, depth, null, 0);
        }

        Site covered(@Nullable Cover other) {
            return new Site(this.ground, this.world, this.sand, this.depth, this.height, this.sea, other);
        }

        static Site of(Wonders.Ground ground, SiteKind.World world) {
            return new Site(ground, world, false, 0);
        }
    }

    /** Ein anderer Boden als der übliche der Welt: oberster Block, darunter Erde, darunter Fels. */
    private enum Cover {
        ASH("kingdomsatwar:ash_block", "kingdomsatwar:cinder_soil", "kingdomsatwar:volcanic_rock"),
        SNOW("minecraft:snow_block", "minecraft:snow_block", "minecraft:stone"),
        SAND("minecraft:sand", "minecraft:sandstone", "minecraft:stone"),
        RED_SAND("minecraft:red_sand", "minecraft:red_sandstone", "minecraft:terracotta"),
        GRASS("minecraft:grass_block", "minecraft:dirt", "minecraft:stone"),
        STARDUST("kingdomsatwar:stardust", "kingdomsatwar:stardust", "kingdomsatwar:void_stone");

        final String top;
        final String soil;
        final String rock;

        Cover(String top, String soil, String rock) {
            this.top = top;
            this.soil = soil;
            this.rock = rock;
        }
    }

    /** Ein Bauteil: sein Kasten, wie man es baut, und was man darüber wissen muss. */
    private record Part(String name, JsonObject info, BoundingBox box, Consumer<WorldGenLevel> build) {}

    /** Ein Muster. {@code scan}: Der Baumeister schreibt selbst in die Welt – dann zählt alles, was danach nicht Luft ist. */
    private record Sample(String id, Site site, boolean scan, Function<BlockPos, List<Part>> parts, JsonObject info) {}

    private BedrockStructures() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(EXPORT.getId(), new FunctionGameTestInstance(EXPORT.key(), new TestData<>(environment, Level.OVERWORLD,
                KingdomsAtWar.id("test_arena"), 1_000_000, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Ablauf: je Tick ein Muster (so kommt das Spiel dazwischen zum Aufräumen)
    // =====================================================================================

    private static void export(GameTestHelper helper) {
        String folder = System.getProperty("kingdomsatwar.bauwerke", "");
        if (folder.isBlank()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        Path out = Path.of(folder);
        if (Boolean.getBoolean("kingdomsatwar.formen")) {
            shapes(level, out);
            helper.succeed();
            return;
        }
        List<String> wanted = Arrays.stream(System.getProperty("kingdomsatwar.bauten", "").split("\\+")).filter(s -> !s.isBlank()).toList();
        List<Sample> samples = all().stream().filter(s -> wanted.isEmpty() || wanted.stream().anyMatch(s.id()::startsWith)).toList();
        KingdomsAtWar.LOGGER.info("[Bauwerke] {} Muster, Welten: {}", samples.size(),
                level.getServer().levelKeys().stream().map(k -> k.identifier().getPath()).sorted().toList());
        int[] next = {0};
        BoundingBox[] used = {null};
        helper.onEachTick(() -> {
            if (next[0] < samples.size()) {
                Sample sample = samples.get(next[0]++);
                long started = System.nanoTime();
                try {
                    Files.createDirectories(out.resolve(sample.id()).getParent());
                    String result = run(level, sample, out, used);
                    KingdomsAtWar.LOGGER.info("[Bauwerke] {}/{} {}: {} ({} ms)", next[0], samples.size(), sample.id(), result,
                            (System.nanoTime() - started) / 1_000_000L);
                } catch (IOException | RuntimeException e) {
                    KingdomsAtWar.LOGGER.error("[Bauwerke] {} geht nicht", sample.id(), e);
                }
            } else if (next[0] == samples.size()) {
                next[0]++;
                KingdomsAtWar.LOGGER.info("[Bauwerke] fertig");
                helper.succeed();
            }
        });
    }

    /** {@code -Dkingdomsatwar.formen=true}: die Umrisse aller Vanilla-Zustände – damit prüft die Bedrock-Fassung, ob ihre Richtungen stimmen. */
    private static void shapes(ServerLevel level, Path out) {
        JsonObject all = new JsonObject();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft")) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                String name = BlockStateParser.serialize(state);
                if (!name.contains("[") || name.contains("waterlogged=true") || name.contains("powered=true")) {
                    continue;
                }
                JsonArray boxes = new JsonArray();
                for (AABB b : state.getShape(level, ORIGIN).toAabbs()) {
                    boxes.add(numbers((int) Math.round(b.minX * 32), (int) Math.round(b.minY * 32), (int) Math.round(b.minZ * 32),
                            (int) Math.round(b.maxX * 32), (int) Math.round(b.maxY * 32), (int) Math.round(b.maxZ * 32)));
                }
                all.add(name, boxes);
            }
        }
        try {
            Files.createDirectories(out);
            Files.writeString(out.resolve("formen.json"), GSON.toJson(all), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BoundingBox union(@Nullable BoundingBox a, BoundingBox b) {
        return a == null ? b : BoundingBox.encapsulating(a, b);
    }

    private static String run(ServerLevel level, Sample sample, Path out, BoundingBox[] used) throws IOException {
        BlockPos o = ORIGIN;
        List<Part> parts = sample.parts().apply(o);
        if (parts.isEmpty()) {
            return "kein Platz";
        }
        BoundingBox box = null;
        for (Part part : parts) {
            box = union(box, part.box());
        }
        // ein Rand, damit Mauern und Zäune sehen, was neben ihnen liegt
        BoundingBox area = new BoundingBox(box.minX() - 4, Math.max(level.getMinY() + 1, Math.min(box.minY() - 4, o.getY() - 12)), box.minZ() - 4,
                box.maxX() + 4, Math.min(level.getMaxY() - 1, box.maxY() + 8), box.maxZ() + 4);
        BoundingBox reset = union(used[0], area);
        used[0] = area;
        for (int cx = (reset.minX() >> 4) - 1; cx <= (reset.maxX() >> 4) + 1; cx++) {
            for (int cz = (reset.minZ() >> 4) - 1; cz <= (reset.maxZ() >> 4) + 1; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        for (Entity e : level.getEntities((Entity) null, AABB.of(reset).inflate(8.0), e -> !(e instanceof Player))) {
            e.discard();
        }
        prepare(level, sample.site(), o, reset);

        Recorder recorder = new Recorder(level);
        WorldGenLevel watched = (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class}, recorder);
        for (int i = 0; i < parts.size(); i++) {
            recorder.part = i;
            parts.get(i).build().accept(watched);
        }
        if (sample.scan()) {
            for (BlockPos pos : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                if (!level.getBlockState(pos).isAir()) {
                    recorder.touched.putIfAbsent(pos.asLong(), 0);
                }
            }
            for (Entity e : level.getEntities((Entity) null, AABB.of(area).inflate(4.0), e -> !(e instanceof Player))) {
                recorder.entities.add(e);
                recorder.owners.add(0);
            }
        }
        return write(level, sample, parts, recorder, out, o);
    }

    /** Merkt sich, welche Stellen ein Baumeister anfasst (der letzte gewinnt) und welche Wesen er bringt; alles Übrige geht an die Welt weiter. */
    private static final class Recorder implements InvocationHandler {
        final ServerLevel level;
        final Long2IntLinkedOpenHashMap touched = new Long2IntLinkedOpenHashMap();
        final List<Entity> entities = new ArrayList<>();
        final List<Integer> owners = new ArrayList<>();
        int part;

        Recorder(ServerLevel level) {
            this.level = level;
        }

        private void entity(Entity entity) {
            this.entities.add(entity);
            this.owners.add(this.part);
        }

        @Override
        public @Nullable Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            switch (method.getName()) {
                case "getHeight", "getHeightmapPos" -> {
                    // die Höhenkarten der Weltgenerierung stehen in fertigen Chunks still – gemeint ist das Gelände, wie es jetzt ist
                    if (args != null && args.length > 1 && args[0] instanceof Heightmap.Types type) {
                        args[0] = type == Heightmap.Types.WORLD_SURFACE_WG ? Heightmap.Types.WORLD_SURFACE
                                : type == Heightmap.Types.OCEAN_FLOOR_WG ? Heightmap.Types.OCEAN_FLOOR : type;
                    }
                }
                case "setBlock", "setBlockAndUpdate", "removeBlock", "destroyBlock" -> this.touched.put(((BlockPos) args[0]).asLong(), this.part);
                case "addFreshEntity" -> {
                    this.entity((Entity) args[0]);
                    return Boolean.TRUE;
                }
                case "addFreshEntityWithPassengers" -> {
                    ((Entity) args[0]).getSelfAndPassengers().forEach(this::entity);
                    return null;
                }
                case "equals" -> {
                    return proxy == args[0];
                }
                case "hashCode" -> {
                    return System.identityHashCode(proxy);
                }
                default -> { }
            }
            try {
                return method.invoke(this.level, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }
    }

    // =====================================================================================
    // Schreiben
    // =====================================================================================

    private static JsonArray at(BlockPos pos, BlockPos o) {
        return numbers(pos.getX() - o.getX(), pos.getY() - o.getY(), pos.getZ() - o.getZ());
    }

    private static JsonArray numbers(int... values) {
        JsonArray list = new JsonArray();
        for (int v : values) {
            list.add(v);
        }
        return list;
    }

    private static JsonElement json(CompoundTag tag) {
        return NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag);
    }

    private static void number(OutputStream out, int value) throws IOException {
        int v = value;
        while ((v & ~0x7F) != 0) {
            out.write(v & 0x7F | 0x80);
            v >>>= 7;
        }
        out.write(v);
    }

    private static String write(ServerLevel level, Sample sample, List<Part> parts, Recorder recorder, Path out, BlockPos o) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("id", sample.id());
        root.addProperty("ground", sample.site().ground().name().toLowerCase(Locale.ROOT));
        root.addProperty("world", sample.site().world().name().toLowerCase(Locale.ROOT));
        root.addProperty("sand", sample.site().sand());
        root.addProperty("depth", sample.site().depth());
        root.addProperty("shaped", sample.site().height() != null);
        if (sample.site().cover() != null) {
            root.addProperty("cover", sample.site().cover().top);
        }
        root.add("info", sample.info());
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        int[][] boxes = new int[parts.size()][];
        int[] counts = new int[parts.size()];
        for (Long2IntMap.Entry e : recorder.touched.long2IntEntrySet()) {
            int p = e.getIntValue();
            int x = BlockPos.getX(e.getLongKey());
            int y = BlockPos.getY(e.getLongKey());
            int z = BlockPos.getZ(e.getLongKey());
            int[] b = boxes[p];
            if (b == null) {
                boxes[p] = new int[] {x, y, z, x, y, z};
            } else {
                b[0] = Math.min(b[0], x);
                b[1] = Math.min(b[1], y);
                b[2] = Math.min(b[2], z);
                b[3] = Math.max(b[3], x);
                b[4] = Math.max(b[4], y);
                b[5] = Math.max(b[5], z);
            }
            counts[p]++;
        }
        int total = 0;
        JsonArray list = new JsonArray();
        JsonArray data = new JsonArray();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        try (OutputStream blocks = new BufferedOutputStream(Files.newOutputStream(out.resolve(sample.id() + ".bin")))) {
            for (int p = 0; p < parts.size(); p++) {
                Part part = parts.get(p);
                JsonObject json = new JsonObject();
                json.addProperty("name", part.name());
                json.add("info", part.info());
                json.addProperty("count", counts[p]);
                int[] b = boxes[p];
                if (b != null) {
                    json.add("box", numbers(b[0] - o.getX(), b[1] - o.getY(), b[2] - o.getZ(), b[3] - o.getX(), b[4] - o.getY(), b[5] - o.getZ()));
                    int last = -1;
                    int run = 0;
                    for (int x = b[0]; x <= b[3]; x++) {
                        for (int z = b[2]; z <= b[5]; z++) {
                            for (int y = b[1]; y <= b[4]; y++) {
                                long key = BlockPos.asLong(x, y, z);
                                int id = 0;
                                if (recorder.touched.containsKey(key) && recorder.touched.get(key) == p) {
                                    BlockState state = level.getBlockState(pos.set(x, y, z));
                                    id = palette.computeIfAbsent(state, s -> palette.size()) + 1;
                                    if (state.hasBlockEntity()) {
                                        BlockEntity be = level.getBlockEntity(pos);
                                        if (be != null) {
                                            JsonObject entry = new JsonObject();
                                            entry.addProperty("part", p);
                                            entry.add("pos", at(pos, o));
                                            entry.add("nbt", json(be.saveWithFullMetadata(level.registryAccess())));
                                            data.add(entry);
                                        }
                                    }
                                    total++;
                                }
                                if (id == last) {
                                    run++;
                                } else {
                                    if (last >= 0) {
                                        number(blocks, last);
                                        number(blocks, run);
                                    }
                                    last = id;
                                    run = 1;
                                }
                            }
                        }
                    }
                    number(blocks, last);
                    number(blocks, run);
                }
                list.add(json);
            }
        }
        JsonArray names = new JsonArray();
        palette.keySet().forEach(state -> names.add(BlockStateParser.serialize(state)));
        root.add("palette", names);
        root.add("parts", list);
        root.add("block_entities", data);
        JsonArray entities = new JsonArray();
        for (int i = 0; i < recorder.entities.size(); i++) {
            Entity entity = recorder.entities.get(i);
            JsonObject json = new JsonObject();
            json.addProperty("part", recorder.owners.get(i));
            json.addProperty("id", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            JsonArray where = new JsonArray();
            where.add(Math.round((entity.getX() - o.getX()) * 100.0) / 100.0);
            where.add(Math.round((entity.getY() - o.getY()) * 100.0) / 100.0);
            where.add(Math.round((entity.getZ() - o.getZ()) * 100.0) / 100.0);
            json.add("pos", where);
            json.addProperty("yaw", Math.round(entity.getYRot()));
            try {
                TagValueOutput tag = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                entity.saveWithoutId(tag);
                json.add("nbt", json(tag.buildResult()));
            } catch (RuntimeException e) {
                json.addProperty("error", String.valueOf(e));
            }
            entities.add(json);
        }
        root.add("entities", entities);
        root.add("origin", at(o, BlockPos.ZERO));
        Files.writeString(out.resolve(sample.id() + ".json"), GSON.toJson(root), StandardCharsets.UTF_8);
        return parts.size() + " Teile, " + total + " Blöcke, " + data.size() + " Blockentitäten, " + entities.size() + " Wesen";
    }

    // =====================================================================================
    // Der Grund
    // =====================================================================================

    private static BlockState mod(String name, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(KingdomsAtWar.id(name)).orElse(fallback).defaultBlockState();
    }

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.parse(name)).orElseThrow(() -> new IllegalStateException("kein Block " + name))
                .defaultBlockState();
    }

    /** Der Grund der Muster: wie in der Werkstatt der Bauwerke ({@code WonderGround}), nur bis ganz hinunter fest. */
    private static void prepare(ServerLevel level, Site site, BlockPos o, BoundingBox area) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState lava = Blocks.LAVA.defaultBlockState();
        Cover cover = site.cover();
        BlockState top = cover != null ? block(cover.top) : site.sand() ? Blocks.SAND.defaultBlockState() : switch (site.world()) {
            case NETHER -> Blocks.NETHERRACK.defaultBlockState();
            case END -> Blocks.END_STONE.defaultBlockState();
            case SHADOW -> mod("shadow_grass", Blocks.GRASS_BLOCK);
            case FAE -> mod("fae_grass", Blocks.GRASS_BLOCK);
            case VOID -> mod("void_stone", Blocks.STONE);
            case ABYSS -> mod("chaos_stone", Blocks.STONE);
            case URMEER -> Blocks.SAND.defaultBlockState();
            default -> Blocks.GRASS_BLOCK.defaultBlockState();
        };
        BlockState soil = cover != null ? block(cover.soil) : site.sand() ? Blocks.SANDSTONE.defaultBlockState() : switch (site.world()) {
            case NETHER -> Blocks.NETHERRACK.defaultBlockState();
            case END -> Blocks.END_STONE.defaultBlockState();
            case SHADOW -> mod("shadow_soil", Blocks.DIRT);
            case FAE -> mod("fae_soil", Blocks.DIRT);
            case VOID -> mod("void_stone", Blocks.STONE);
            case ABYSS -> mod("chaos_stone", Blocks.STONE);
            case URMEER -> Blocks.SANDSTONE.defaultBlockState();
            default -> Blocks.DIRT.defaultBlockState();
        };
        BlockState rock = cover != null ? block(cover.rock) : switch (site.world()) {
            case NETHER -> Blocks.NETHERRACK.defaultBlockState();
            case END -> Blocks.END_STONE.defaultBlockState();
            case SHADOW -> mod("shadow_stone", Blocks.STONE);
            case FAE -> mod("faestone", Blocks.STONE);
            case VOID -> mod("void_stone", Blocks.STONE);
            case ABYSS -> mod("chaos_stone", Blocks.STONE);
            case URMEER -> mod("tide_stone", Blocks.STONE);
            default -> Blocks.STONE.defaultBlockState();
        };
        BlockState sand = Blocks.SAND.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();
        int depth = site.depth() > 0 ? site.depth() : site.ground() == Wonders.Ground.SEABED ? 38 : 24;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                int dz = z - o.getZ();
                boolean rim = x == area.minX() || x == area.maxX() || z == area.minZ() || z == area.maxZ();
                int land = site.height() == null ? -1 : site.height().applyAsInt(x, z) - o.getY();
                int sea = site.height() == null ? Integer.MIN_VALUE : site.sea() - o.getY();
                for (int y = area.minY(); y <= area.maxY(); y++) {
                    int dy = y - o.getY();
                    BlockState state = switch (site.ground()) {
                        case LAND -> dy > land ? dy < sea ? rim ? Blocks.GLASS.defaultBlockState() : water : air
                                : dy == land ? land + 1 < sea ? sand : top : dy >= land - 3 ? soil : rock;
                        case SEABED -> dy >= depth ? air : dy >= 0 ? rim ? Blocks.GLASS.defaultBlockState() : water : dy >= -4 ? sand : rock;
                        case WATER -> dy >= 0 ? air : dy >= -depth ? rim ? Blocks.GLASS.defaultBlockState() : water : dy >= -depth - 3 ? sand : rock;
                        case LAVA -> dy >= 0 ? air : dy >= -6 && dz >= -12 ? rim ? Blocks.NETHERRACK.defaultBlockState() : lava : rock;
                        case CEILING -> dy >= 26 ? rock : dy <= -33 ? rock : dy <= -30 ? lava : air;
                        case COAST -> dz >= 7 ? dy >= 0 ? air : dy >= -6 ? rim ? Blocks.GLASS.defaultBlockState() : water : dy >= -9 ? sand : stone
                                : dz >= 0 ? dy >= 0 ? air : dy == -1 ? sand : dy >= -4 ? Blocks.SANDSTONE.defaultBlockState() : stone
                                : dy > 10 ? air : dy == 10 ? top : dy == 9 ? soil : stone;
                        case EDGE -> dz > 6 || dy >= 0 || dy < -(dz <= 0 ? 12 : 12 - dz * 3 / 2) ? air : dy == -1 ? top : soil;
                        case ROCK -> dy > 30 ? air : dy == 30 ? top : dy >= 27 ? soil : dy >= 0 ? stone : Blocks.DEEPSLATE.defaultBlockState();
                        case AIR -> air;
                    };
                    if (level.getBlockState(pos.set(x, y, z)) != state) {
                        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Alle Muster
    // =====================================================================================

    private static JsonObject info(Object... pairs) {
        JsonObject json = new JsonObject();
        for (int i = 0; i < pairs.length; i += 2) {
            Object v = pairs[i + 1];
            if (v instanceof Number n) {
                json.addProperty((String) pairs[i], n);
            } else if (v instanceof Boolean b) {
                json.addProperty((String) pairs[i], b);
            } else if (v instanceof JsonElement e) {
                json.add((String) pairs[i], e);
            } else {
                json.addProperty((String) pairs[i], String.valueOf(v));
            }
        }
        return json;
    }

    private static Part piece(ServerLevel level, StructurePiece piece, String name, JsonObject info) {
        BoundingBox all = new BoundingBox(ORIGIN.getX() - 400, level.getMinY() + 1, ORIGIN.getZ() - 400, ORIGIN.getX() + 400, level.getMaxY() - 1,
                ORIGIN.getZ() + 400);
        return new Part(name, info, piece.getBoundingBox(), world -> piece.postProcess(world, level.structureManager(),
                level.getChunkSource().getGenerator(), level.getRandom(), all, ChunkPos.containing(ORIGIN), ORIGIN));
    }

    private static ServerLevel overworld() {
        return net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer().overworld();
    }

    private static void one(List<Sample> list, String id, Site site, Function<BlockPos, StructurePiece> piece, JsonObject info) {
        list.add(new Sample(id, site, false, o -> List.of(piece(overworld(), piece.apply(o), "main", new JsonObject())), info));
    }

    private static List<Sample> all() {
        List<Sample> list = new ArrayList<>();
        sites(list);
        lairs(list);
        realms(list);
        villages(list);
        worlds(list);
        arenas(list);
        features(list);
        return list;
    }

    /** Alles aus der Werkstatt der Bauwerke: das Muster selbst, dazu drei weitere mit anderem Samen und gedreht, wo der Grund es erlaubt. */
    private static void sites(List<Sample> list) {
        for (SiteLab.Sample sample : SiteLab.all()) {
            Site site = new Site(sample.ground(), sample.world(), sample.sand(), 0);
            boolean turns = switch (sample.ground()) {
                case LAND, AIR, ROCK, SEABED, WATER -> true;
                default -> false;
            };
            // Arten, die ohnehin mehrere Muster haben (Themen, Trümmerarten), brauchen weniger Spielarten je Muster
            int variants = switch (sample.kind()) {
                case DUNGEON, GIANT_BONES, DUNE_RUIN, CLAM_FIELD, FALLEN_STAR -> 2;
                case VOLCANO, SILENT_CATHEDRAL, ROBBER_CASTLE, HORTFESTE, ASH_FORGE, STARWATCH, CORAL_PALACE -> 2;
                // (wer sich darin verlaufen soll, darf den Weg nicht schon kennen; nur hinten anfügen, die Nummern stehen in gespeicherten Welten)
                case LABYRINTH, DEEP_DUNGEON, TRAP_TEMPLE -> 8;
                default -> 3;
            };
            for (int v = 0; v < variants; v++) {
                int variant = v;
                list.add(new Sample("site/" + sample.id() + "/" + v, site, false, o -> {
                    List<SitePiece> pieces = sample.pieces().apply(o);
                    boolean single = pieces.size() == 1;
                    Rotation turn = turns && single ? Rotation.values()[variant % 4] : Rotation.NONE;
                    List<Part> parts = new ArrayList<>();
                    for (SitePiece p : pieces) {
                        SitePiece q = variant == 0 ? p : p.variant(turn, p.seed() + variant * 0x9E3779B9L);
                        parts.add(piece(overworld(), q, p.kind().id() + "_" + p.part(), info("part", p.part(), "rotation", q.rotation().ordinal(),
                                "origin", at(q.origin(), o))));
                    }
                    return parts;
                }, info("kind", sample.kind().id(), "sample", sample.id())));
            }
        }
        // die Köhlerei in den übrigen Holzarten
        for (int wood = 0; wood < 8; wood++) {
            int w = wood;
            if (w != 1) {
                one(list, "site/charcoal_camp_" + w + "/0", Site.of(Wonders.Ground.LAND, SiteKind.World.OVERWORLD), o -> SiteSamples.charcoalCamp(o, w),
                        info("kind", "charcoal_camp", "sample", "charcoal_camp_" + w));
            }
        }
    }

    private static void lairs(List<Sample> list) {
        for (DragonType element : DragonType.values()) {
            if (!LairDesigns.available(element)) {
                continue;
            }
            LairDesign design = LairDesigns.of(element);
            boolean sea = element == DragonType.WATER;
            // die Wassergrotte liegt vier Blöcke unter dem Meeresgrund, das Erdnest neun unter dem Land, das Blitznest drei darüber
            int sink = switch (element) {
                case WATER -> -4;
                case EARTH -> -9;
                case ICE -> -2;
                case LIGHTNING -> 3;
                default -> 0;
            };
            Site site = new Site(sea ? Wonders.Ground.SEABED : Wonders.Ground.LAND, SiteKind.World.OVERWORLD, false, sea ? 34 : 0);
            for (String what : List.of("nest", "zone")) {
                list.add(new Sample("lair/" + element.id() + "/" + what, site, false, o -> {
                    BlockPos center = o.above(sink);
                    int r = what.equals("nest") ? design.radius() : Math.max(design.radius(), design.zoneRadius());
                    BoundingBox box = new BoundingBox(center.getX() - r, center.getY() - design.depthBelow(), center.getZ() - r, center.getX() + r,
                            center.getY() + design.heightAbove(), center.getZ() + r);
                    JsonObject info = info("center", at(center, o), "core", at(design.corePos(center), o), "radius", design.radius(), "zone", design.zoneRadius());
                    return List.of(new Part(what, info, box, world -> {
                        LairContext ctx = new LairContext(world, box, center, 0x5EA1D5A1L + element.ordinal() * 7919L);
                        if (what.equals("nest")) {
                            design.build(ctx);
                        } else {
                            design.buildZone(ctx);
                        }
                        Settle.run(world, box, box.minY(), box.maxY(), Set.of());
                    }));
                }, info("kind", element.id() + "_dragon_lair", "element", element.id())));
            }
        }
        for (DragonType element : DragonType.values()) {
            for (int v = 0; v < 2; v++) {
                Rotation turn = Rotation.values()[v];
                long seed = 991L + element.ordinal() + v * 7919L;
                one(list, "tower/" + element.id() + "/" + v, Site.of(Wonders.Ground.LAND, SiteKind.World.OVERWORLD),
                        o -> new MageTowerPiece(element, o, turn, seed), info("kind", element.id() + "_mage_tower", "element", element.id(),
                                "rotation", turn.ordinal()));
            }
        }
        for (int v = 0; v < 2; v++) {
            long seed = 0x5EA1L + v;
            one(list, "special/seal_circle/" + v, Site.of(Wonders.Ground.LAND, SiteKind.World.OVERWORLD), o -> new SealCirclePiece(o, seed),
                    info("kind", "seal_circle"));
        }
        one(list, "special/sunken_atoll/0", new Site(Wonders.Ground.WATER, SiteKind.World.OVERWORLD, false, 30),
                o -> new AtollPiece(new BlockPos(o.getX(), AtollPiece.platformTop(o.getY()) + 1, o.getZ()), 4242L, o.getY()), info("kind", "sunken_atoll"));
    }

    // =====================================================================================
    // Burgen und Wachtürme der Reiche
    // =====================================================================================

    /** Die kleineren Reiche der Bedrock-Fassung: feste Felder und Startwerte, damit jedes seine Burg, Farben und Namen behält. */
    private static List<Realm> lesser() {
        List<Realm> realms = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            realms.add(Realm.lesser(i % 4 - 2, i / 4 - 2, 0x4B41573AL + i * 104729L));
        }
        return realms;
    }

    private static JsonObject realm(Realm realm) {
        return info("realm", realm.id(), "great", realm.great(), "name", realm.shortName().getString(), "ruler",
                realm.ruler().getString(), "field", realm.field().getName(), "charge",
                realm.charge().getName(), "accent", realm.accent().getName(), "color", realm.color(), "realm_kind", realm.kind().id(), "seat",
                realm.seat().name().toLowerCase(Locale.ROOT));
    }

    private static void realms(List<Sample> list) {
        List<Realm> realms = new ArrayList<>(List.of(Realm.values()));
        realms.addAll(lesser());
        Site land = Site.of(Wonders.Ground.LAND, SiteKind.World.OVERWORLD);
        for (int i = 0; i < realms.size(); i++) {
            Realm realm = realms.get(i);
            // die Klimate gehen reihum, die großen Reiche bauen immer in ihrer eigenen Bauweise
            CastleStyle.Climate climate = realm.great() ? CastleStyle.Climate.TEMPERATE : CastleStyle.Climate.values()[i % 3];
            int index = i;
            Rotation turn = Rotation.values()[i % 4];
            CastlePlan plan = CastlePlan.of(realm);
            JsonObject anchors = new JsonObject();
            Map<String, BlockPos> named = new LinkedHashMap<>();
            named.put("standard", plan.standard());
            named.put("throne", plan.throne());
            named.put("treasury", plan.treasury());
            named.put("envoy", plan.envoy());
            named.forEach((name, pos) -> anchors.add(name, at(pos.rotate(turn), BlockPos.ZERO)));
            JsonArray posts = new JsonArray();
            plan.garrison(realm).forEach(post -> {
                JsonArray entry = at(new BlockPos(post.x(), post.y(), post.z()).rotate(turn), BlockPos.ZERO);
                entry.add(post.role());
                posts.add(entry);
            });
            JsonObject info = realm(realm);
            info.addProperty("kind", "realm_castle");
            info.addProperty("climate", climate.name().toLowerCase(Locale.ROOT));
            info.addProperty("platform", plan.platform());
            info.addProperty("rotation", turn.ordinal());
            info.add("anchors", anchors);
            info.add("posts", posts);
            String name = realm.great() ? realm.id() : "r" + (i - Realm.values().length);
            // (die Mitte einer Burg ist die oberste Schicht des Hofs)
            one(list, "castle/" + name, land, o -> new RealmCastlePiece(realm, o.below(), turn, 300L + index, climate), info);
            for (RealmTowerPiece.Design design : RealmTowerPiece.Design.values()) {
                Rotation door = Rotation.values()[(index + design.ordinal()) % 4];
                JsonObject tower = realm(realm);
                tower.addProperty("kind", "realm_tower");
                tower.addProperty("climate", climate.name().toLowerCase(Locale.ROOT));
                tower.addProperty("rotation", door.ordinal());
                one(list, "watch/" + name + "_" + design.name().toLowerCase(Locale.ROOT), land,
                        o -> new RealmTowerPiece(realm, o, door, 700L + index * 31L + design.ordinal(), climate, design), tower);
            }
        }
    }

    // =====================================================================================
    // Dörfer
    // =====================================================================================

    private static void villages(List<Sample> list) {
        for (int s = 0; s <= VillageStyle.values().length; s++) {
            boolean night = s == VillageStyle.values().length;
            VillageStyle style = night ? VillageStyle.TIMBER : VillageStyle.values()[s];
            String name = night ? "vampire" : style.id();
            for (VillageLayout layout : VillageLayout.values()) {
                if (!layout.suits(style, night)) {
                    continue;
                }
                int variants = layout.needsSite() ? 2 : style == VillageStyle.TIMBER && !night ? 2 : 1;
                for (int v = 0; v < variants; v++) {
                    int variant = v;
                    IntBinaryOperator height = terrain(layout, variant, ORIGIN);
                    Site site = new Site(Wonders.Ground.LAND, SiteKind.World.OVERWORLD, false, 0, height,
                            layout == VillageLayout.UFERDORF ? ORIGIN.getY() - 2 : ORIGIN.getY() - 60);
                    list.add(new Sample("village/" + name + "/" + layout.id() + "_" + v, site, false, o -> village(style, layout, night, variant, site, o), info("kind", "village_" + name, "style", style.id(), "layout", layout.id(),
                                    "vampire", night)));
                }
            }
        }
        farms(list);
    }

    /** Was am Dorfrand liegen soll: Höfe, Ställe, Mühlen, Stollen … Auf dem knappen Platz bringt der Planer sie nur mit manchem Startwert unter. */
    private static final Set<String> OUTSIDE = Set.of("sheepfold", "farmstead", "barn", "windmill", "hayfield", "sawmill", "mine", "storehouse", "orchard", "winery", "fishing_hut");
    private static final int FARM_ATTEMPTS = 160;

    /**
     * Noch einmal jeder Grundriss, diesmal mit dem Startwert, der die meisten Außenhöfe unterbringt („hof_…“). Eigene Muster statt anderer Startwerte für die
     * alten: In gespeicherten Bedrock-Welten stehen Dörfer mit der Nummer ihrer Spielart.
     */
    private static void farms(List<Sample> list) {
        for (VillageStyle style : VillageStyle.values()) {
            for (VillageLayout layout : VillageLayout.values()) {
                if (!layout.suits(style, false) || layout == VillageLayout.MARKTFLECKEN) {
                    continue;
                }
                IntBinaryOperator height = terrain(layout, 0, ORIGIN);
                Site site = new Site(Wonders.Ground.LAND, SiteKind.World.OVERWORLD, false, 0, height,
                        layout == VillageLayout.UFERDORF ? ORIGIN.getY() - 2 : ORIGIN.getY() - 60);
                list.add(new Sample("village/" + style.id() + "/hof_" + layout.id(), site, false, o -> {
                    long best = 0;
                    int most = -1;
                    for (long attempt = 0; attempt < FARM_ATTEMPTS; attempt++) {
                        long seed = (layout.ordinal() * 977L + style.ordinal() * 31L + attempt + 1) * 104729L;
                        List<KingdomVillagePiece> pieces = plan(style, layout, false, site, o, seed);
                        if (pieces.isEmpty() || pieces.getFirst().layout() != layout) {
                            continue;
                        }
                        Set<String> kinds = pieces.stream().filter(p -> p.building() != null).map(p -> p.building().id()).filter(OUTSIDE::contains).collect(Collectors.toSet());
                        int score = kinds.size() * 2 + (kinds.contains("sheepfold") ? 1 : 0) + (kinds.contains("farmstead") ? 1 : 0);
                        if (score > most) {
                            most = score;
                            best = seed;
                        }
                    }
                    List<KingdomVillagePiece> pieces = plan(style, layout, false, site, o, best);
                    KingdomsAtWar.LOGGER.info("[Bauwerke] Höfe {} {}: {}", style.id(), layout.id(), pieces.stream().filter(p -> p.building() != null)
                            .map(p -> p.building().id()).filter(OUTSIDE::contains).sorted().toList());
                    return parts(pieces, o);
                }, info("kind", "village_" + style.id(), "style", style.id(), "layout", layout.id(), "vampire", false)));
            }
        }
    }

    private static List<KingdomVillagePiece> plan(VillageStyle style, VillageLayout layout, boolean night, Site site, BlockPos o, long seed) {
        return site.height() == null ? KingdomVillageStructure.planFlat(style, layout, o.getX(), o.getZ(), o.getY() - 1, seed, night)
                : KingdomVillageStructure.planOn(style, layout, o.getX(), o.getZ(), seed, site.height(), site.sea(), night);
    }

    /** Das Land, das ein Grundriss braucht: ein Hang nach Süden (Spielart 1: nach Osten) oder ein Ufer dort; sonst eben ({@code null}). */
    private static @Nullable IntBinaryOperator terrain(VillageLayout layout, int variant, BlockPos o) {
        return switch (layout) {
            case HANGDORF -> (x, z) -> {
                int down = variant == 0 ? z - o.getZ() : x - o.getX();
                int along = variant == 0 ? x - o.getX() : z - o.getZ();
                return o.getY() - 1 - (int) Math.round(down * 0.22 + 2 * Math.sin(along / 14.0));
            };
            case UFERDORF -> (x, z) -> {
                int out = variant == 0 ? z - o.getZ() : x - o.getX();
                int along = variant == 0 ? x - o.getX() : z - o.getZ();
                return out < 27 + (int) (3 * Math.sin(along / 9.0)) ? o.getY() - 1 : Math.max(o.getY() - 9, o.getY() - 1 - (out - 24) / 3);
            };
            default -> null;
        };
    }

    private static List<Part> village(VillageStyle style, VillageLayout layout, boolean night, int variant, Site site, BlockPos o) {
        for (long attempt = 0; attempt < 40; attempt++) {
            long seed = (layout.ordinal() * 131L + variant * 17L + attempt + 1) * 7919L;
            List<KingdomVillagePiece> pieces = plan(style, layout, night, site, o, seed);
            if (!pieces.isEmpty() && pieces.getFirst().layout() == layout) {
                return parts(pieces, o);
            }
        }
        return List.of();
    }

    private static List<Part> parts(List<KingdomVillagePiece> pieces, BlockPos o) {
        ServerLevel level = overworld();
        List<Part> parts = new ArrayList<>();
        for (KingdomVillagePiece piece : pieces) {
            JsonObject info = info("kind", piece.kind().name().toLowerCase(Locale.ROOT), "origin", at(piece.origin(), o), "rotation",
                    piece.rotation().ordinal(), "center", at(piece.center(), o));
            if (piece.building() != null) {
                info.addProperty("building", piece.building().id());
                info.addProperty("plan", piece.plan());
                info.add("size", numbers(piece.width(), piece.depth(), piece.height()));
                info.addProperty("door", piece.door());
                info.addProperty("step", piece.step());
            } else {
                info.addProperty("direction", piece.direction().getName());
                info.add("heights", numbers(Arrays.stream(piece.heights()).map(y -> y - o.getY()).toArray()));
                info.addProperty("skip", piece.skip());
                info.addProperty("radius", piece.radius());
            }
            if (piece == pieces.getFirst()) {
                info.addProperty("village", piece.villageName());
                info.addProperty("trade", piece.trade().name().toLowerCase(Locale.ROOT));
            }
            parts.add(piece(level, piece, piece.building() == null ? piece.kind().name().toLowerCase(Locale.ROOT) : piece.building().id(), info));
        }
        return parts;
    }

    // =====================================================================================
    // Schattenwelt, Leere, Abgrund, Urmeer
    // =====================================================================================

    private static void worlds(List<Sample> list) {
        Site shadow = Site.of(Wonders.Ground.LAND, SiteKind.World.SHADOW);
        for (UmbrerVillageStructure.Layout layout : UmbrerVillageStructure.Layout.values()) {
            for (int v = 0; v < 2; v++) {
                int variant = v;
                list.add(new Sample("village/umbrer/" + layout.name().toLowerCase(Locale.ROOT) + "_" + v, shadow, false, o -> {
                    for (long attempt = 0; attempt < 40; attempt++) {
                        List<UmbrerVillagePiece> pieces = UmbrerVillageStructure.planFlat(o.getX(), o.getZ(), o.getY() - 1,
                                (variant * 53L + attempt + 1) * 7919L, layout, -1);
                        if (!pieces.isEmpty()) {
                            List<Part> parts = new ArrayList<>();
                            for (UmbrerVillagePiece p : pieces) {
                                BoundingBox b = p.getBoundingBox();
                                CompoundTag tag = p.createTag(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext
                                        .fromLevel(overworld()));
                                parts.add(piece(overworld(), p, "umbrer", info("tag", json(tag), "center", at(b.getCenter(), o))));
                            }
                            return parts;
                        }
                    }
                    return List.of();
                }, info("kind", "umbrer_village", "layout", layout.name().toLowerCase(Locale.ROOT))));
            }
        }
        for (ShadowSiteStructure.Kind kind : ShadowSiteStructure.Kind.values()) {
            for (int v = 0; v < 3; v++) {
                Rotation turn = Rotation.values()[v];
                long seed = 77L + v * 7919L;
                one(list, "shadow/" + kind.id() + "/" + v, shadow, o -> new ShadowSitePiece(kind, o, turn, seed), info("kind", kind.id(), "rotation",
                        turn.ordinal()));
            }
        }
        one(list, "special/shadow_citadel/0", shadow, o -> new CitadelPiece(o, 66613L), info("kind", "shadow_citadel"));
        for (int v = 0; v < 2; v++) {
            long seed = 4711L + v * 7919L;
            one(list, "special/soul_pen/" + v, shadow, o -> new SoulPenPiece(o, seed, o.getY() - 20), info("kind", "soul_pen"));
            one(list, "special/clock_tower/" + v, Site.of(Wonders.Ground.AIR, SiteKind.World.ABYSS), o -> new ClockTowerPiece(o, seed), info("kind", "clock_tower"));
            one(list, "special/star_web/" + v, Site.of(Wonders.Ground.AIR, SiteKind.World.VOID), o -> new StarWebPiece(o, seed), info("kind", "star_web"));
            one(list, "special/witch_grotto/" + v, Site.of(Wonders.Ground.SEABED, SiteKind.World.URMEER), o -> new WitchGrottoPiece(o.below(), seed, o.getY() + 38),
                    info("kind", "witch_grotto"));
            int wood = v;
            one(list, "special/sea_village/" + v, Site.of(Wonders.Ground.SEABED, SiteKind.World.URMEER),
                    o -> new SeaVillagePiece(o.below(), seed, o.getY() + 38, wood), info("kind", "sea_village"));
        }
        one(list, "special/kraken_maw/0", new Site(Wonders.Ground.WATER, SiteKind.World.URMEER, false, 34), o -> new KrakenMawPiece(o, 4242L, o.getY()),
                info("kind", "kraken_maw"));
        one(list, "special/void_throne/0", Site.of(Wonders.Ground.AIR, SiteKind.World.VOID), o -> new ThronePiece(o, 77031L), info("kind", "void_throne"));
        one(list, "special/world_eater_hoard/0", Site.of(Wonders.Ground.AIR, SiteKind.World.ABYSS), o -> new HoardPiece(o, 73731L).withoutClearing(),
                info("kind", "world_eater_hoard"));
    }

    // =====================================================================================
    // Kampfarenen und das Spiegelreich
    // =====================================================================================

    private static BoundingBox around(BlockPos o, int radius, int below, int above) {
        return new BoundingBox(o.getX() - radius, o.getY() - below, o.getZ() - radius, o.getX() + radius, o.getY() + above, o.getZ() + radius);
    }

    private static void arenas(List<Sample> list) {
        Site air = Site.of(Wonders.Ground.AIR, SiteKind.World.VOID);
        long seed = 0x6B696E67646F6DL;
        one(list, "arena/throne_realm/0", air, o -> new ThronePiece(o, seed), info("kind", "throne_realm"));
        one(list, "arena/world_maw/0", air, o -> new HoardPiece(o, seed).withoutClearing(), info("kind", "world_maw"));
        for (DragonType element : DragonType.values()) {
            list.add(new Sample("arena/arcane_sphere/" + element.id(), air, true, o -> List.of(new Part("main", new JsonObject(), around(o, 52, 40, 60),
                    world -> MageArenaBuilder.build(overworld(), o, element))), info("kind", "arcane_sphere", "element", element.id())));
        }
        list.add(new Sample("arena/creation/0", air, true, o -> List.of(new Part("main", new JsonObject(), around(o, 64, 50, 70),
                world -> CreatorArena.build(overworld(), o))), info("kind", "creation", "stage", "0")));
        for (CreatorStages.Stage stage : CreatorStages.Stage.values()) {
            if (stage.ordinal() > 0) {
                list.add(new Sample("arena/creation/" + stage.ordinal(), air, true, o -> List.of(new Part("main", new JsonObject(), around(o, 64, 50, 70),
                        world -> CreatorStages.transform(overworld(), o, stage, null))), info("kind", "creation", "stage", stage.name().toLowerCase(Locale.ROOT))));
            }
        }
        list.add(new Sample("arena/mirror_realm/0", air, false, o -> List.of(new Part("main", new JsonObject(), around(o, MirrorHall.REACH, 60, 60), world -> {
            VillageBuilder b = new VillageBuilder(world, around(o, MirrorHall.REACH + 8, 100, 100), o, Rotation.NONE, 0x313L);
            MirrorHall.build(b, 0x313L);
            b.finish();
        })), info("kind", "mirror_realm")));
    }

    // =====================================================================================
    // Gewächse und Felsen der Weltgenerierung
    // =====================================================================================

    /** Wo ein Feature wächst, in wie vielen Spielarten es aufgezeichnet wird, und wie hoch über der ersten freien Schicht es ansetzt. */
    private record Bed(Site site, int variants, int up) {}

    /**
     * Der Boden, auf dem ein Feature in der Java-Mod wächst; {@code null}: Es lässt sich nicht für sich aufzeichnen (Erze, einzelne Pflanzen,
     * alles, was an Höhlenwänden, Decken oder Ufern hängt).
     */
    private static @Nullable Bed bed(String path, String type) {
        SiteKind.World world = path.equals("abyss/shadow_trees") || path.startsWith("shadow/") ? SiteKind.World.SHADOW
                : path.startsWith("fae/") ? SiteKind.World.FAE : path.startsWith("end/") ? SiteKind.World.END
                : path.startsWith("void/") ? SiteKind.World.VOID : path.startsWith("abyss/") ? SiteKind.World.ABYSS
                : path.startsWith("overworld/urmeer/") ? SiteKind.World.URMEER : SiteKind.World.OVERWORLD;
        Cover cover = path.startsWith("overworld/ash_fields/") ? Cover.ASH
                : path.startsWith("overworld/frost_peaks/") || path.startsWith("overworld/standard/peaks/") ? Cover.SNOW
                : path.startsWith("overworld/coral_coast/") || path.startsWith("overworld/standard/desert/") ? Cover.SAND
                : path.startsWith("overworld/standard/badlands/") ? Cover.RED_SAND
                : type.equals("void_stardust_crater") ? Cover.STARDUST : null;
        Site land = Site.of(Wonders.Ground.LAND, world).covered(cover);
        return switch (type) {
            case "boulder", "spire", "fallen_trunk", "ice_spike", "charred_tree", "windswept_tree", "moor_tree", "grand_oak", "ancient_tree", "palm",
                    "fissure", "vent", "bog_pool", "oasis", "quicksand", "ender_tree", "huge_ender_mushroom", "star_quartz_spire", "shadow_tree",
                    "fae_glimmer_tree", "fae_giant_mushroom", "fae_thorn_tree", "void_crystal_tree", "tree" -> new Bed(land, 6, 0);
            case "sea_tree", "vent_field", "sea_stack", "glow_field", "kelp_forest", "anemone_garden" ->
                    new Bed(new Site(Wonders.Ground.SEABED, world, false, 20), 6, 0);
            case "reef", "shell_bed" -> new Bed(new Site(Wonders.Ground.SEABED, world, false, 6), 6, 0);
            // für die eigenen Welten
            case "rock_spire", "bone_arch", "fae_fairy_ring", "void_stardust_crater", "void_floating_debris", "abyss_seam_vein", "dune", "castle_ruin",
                    "end_ground_cover" -> new Bed(land, 6, 0);
            case "void_shard_spire" -> path.endsWith("_hanging") ? new Bed(Site.of(Wonders.Ground.CEILING, world), 6, 25) : new Bed(land, 6, 0);
            case "void_hanging_growth" -> new Bed(Site.of(Wonders.Ground.CEILING, world), 9, 25);
            case "fae_ruin" -> new Bed(land, 12, 0);
            case "void_ruin" -> path.endsWith("_rare") ? null : new Bed(land, 15, 0);
            case "void_world_remnant" -> new Bed(land, 12, 0);
            case "fae_mondhain", "fae_mystik_stage", "fae_moonstone_quarry" -> new Bed(land, 2, 0);
            case "abyss_world_shard" -> new Bed(Site.of(Wonders.Ground.AIR, world), 10, 0);
            default -> null;
        };
    }

    private static void features(List<Sample> list) {
        overworld().registryAccess().lookupOrThrow(Registries.FEATURE).listElements()
                .filter(h -> h.key().identifier().getNamespace().equals(KingdomsAtWar.MODID))
                .sorted(Comparator.comparing(h -> h.key().identifier().getPath())).forEach(h -> {
                    String path = h.key().identifier().getPath();
                    Identifier kind = BuiltInRegistries.FEATURE_TYPE.getKey(h.value().codec());
                    String type = kind == null ? "" : kind.getPath();
                    Bed bed = bed(path, type);
                    if (bed == null) {
                        return;
                    }
                    for (int v = 0; v < bed.variants(); v++) {
                        // Weltreste stehen auf Gras, Sand oder Schnee
                        Site site = type.equals("void_world_remnant") ? bed.site().covered(List.of(Cover.GRASS, Cover.SAND, Cover.SNOW).get(v % 3)) : bed.site();
                        grown(list, "feature/" + path + "_" + v, path, type, h.value(), site, bed.up(), path.hashCode() * 31L + v * 104_729L);
                    }
                    if (type.equals("sea_tree")) {
                        // im tiefen Wasser des Urmeers werden Tang- und Korallenbäume höher
                        for (int v = 0; v < 3; v++) {
                            grown(list, "feature/" + path + "_deep_" + v, path, type, h.value(), new Site(Wonders.Ground.SEABED, bed.site().world(), false, 40),
                                    0, path.hashCode() * 31L + (v + 50) * 104_729L);
                        }
                    }
                });
    }

    private static void grown(List<Sample> list, String id, String path, String type, Feature feature, Site site, int up, long seed) {
        JsonObject anchors = new JsonObject();
        anchors.add("origin", numbers(0, up, 0));
        list.add(new Sample(id, site, false, o -> {
            BlockPos origin = o.above(up);
            return List.of(new Part("main", new JsonObject(), new BoundingBox(o.getX() - 24, o.getY() - 26, o.getZ() - 24, o.getX() + 24, o.getY() + 48,
                    o.getZ() + 24), world -> {
                ServerLevel level = overworld();
                ChunkGenerator generator = level.getChunkSource().getGenerator();
                SeaLevel.override(site.ground() == Wonders.Ground.SEABED ? o.getY() + site.depth() : null);
                try {
                    // nicht jeder Wurf gelingt (zu schief, zu eng): der nächste Samen
                    for (int attempt = 0; attempt < 40; attempt++) {
                        RandomSource random = RandomSource.create(seed + attempt * 7919L);
                        boolean placed = switch (type) {
                            case "fae_mystik_stage" -> MystikStageFeature.build(world, generator, random, o.getX(), o.getZ());
                            case "fae_moonstone_quarry" -> {
                                MondsteinbruchFeature.build(world, random, o.getX(), o.getZ());
                                yield true;
                            }
                            default -> feature.place(world, generator, random, origin);
                        };
                        if (placed) {
                            return;
                        }
                    }
                    KingdomsAtWar.LOGGER.warn("[Bauwerke] {} fand keinen Platz", id);
                } finally {
                    SeaLevel.override(null);
                }
            }));
        }, info("kind", type, "feature", path, "anchors", anchors)));
    }
}
