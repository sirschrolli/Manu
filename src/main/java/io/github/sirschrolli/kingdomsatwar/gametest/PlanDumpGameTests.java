package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Kein Test, sondern ein Werkzeug: Mit {@code -Dkingdomsatwar.dump=ORDNER} setzt „plan_dump“ Baupläne der Siedlung und Gebäude der
 * Dörfer nacheinander auf die Testfläche und schreibt, was dann wirklich dasteht (mit allen Verbindungen und Ecken), als Text in den
 * Ordner. {@code tools/plan_preview.py} macht daraus Bilder, ohne das Spiel zu starten.
 *
 * <p>Was: {@code -Dkingdomsatwar.dump.what=town,town:house,town:house:4,village:timber,village:timber:1:cottage} (mit Kommas); ganze
 * Dörfer im echten Gelände: {@code dorf:timber:1}, {@code dorf:clay:2:angerdorf} (siehe {@link VillageSiteGameTests}).
 */
final class PlanDumpGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DUMP =
            ModGameTests.TEST_FUNCTIONS.register("plan_dump", () -> PlanDumpGameTests::dump);

    private PlanDumpGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        // „village_dump“ ist dasselbe: So läuft es bei allen Dorftests (Muster „*vill*“) in einem Aufwasch mit
        for (Identifier id : List.of(DUMP.getId(), KingdomsAtWar.id("village_dump"))) {
            event.registerTest(id, new FunctionGameTestInstance(DUMP.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void dump(GameTestHelper helper) {
        String folder = System.getProperty("kingdomsatwar.dump", "");
        String list = System.getProperty("kingdomsatwar.dump.what", "town");
        // oder als Auftrag in einer Datei im Laufordner: erste Zeile der Ordner, zweite Zeile was
        Path note = Path.of("plan_dump.txt");
        if (folder.isBlank() && Files.isRegularFile(note)) {
            try {
                List<String> lines = Files.readAllLines(note);
                folder = lines.getFirst().strip();
                list = lines.get(1).strip();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        if (!folder.isBlank()) {
            try {
                Path dir = Path.of(folder);
                Files.createDirectories(dir);
                for (String what : list.split(",")) {
                    String[] part = what.split(":");
                    if (part[0].equals("town")) {
                        town(helper, dir, part);
                    } else if (part[0].equals("village")) {
                        village(helper, dir, part);
                    } else if (part[0].equals("dorf")) {
                        VillageSiteGameTests.dump(helper, dir, part);
                    }
                }
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            TownGameTests.clearArea(helper);
        }
        helper.succeed();
    }

    private static void town(GameTestHelper helper, Path dir, String[] part) throws IOException {
        for (BuildingType type : BuildingType.standard()) {
            if (part.length > 1 && !part[1].equals(type.id())) {
                continue;
            }
            for (int design = 0; design < type.designs(); design++) {
                if (part.length > 2 && Integer.parseInt(part[2]) != design) {
                    continue;
                }
                Blueprint plan = type.blueprint(design);
                TownGameTests.clearArea(helper);
                BlockPos origin = TownGameTests.originFor(helper, plan, 24, 24);
                plan.placeAll(helper.getLevel(), origin, Rotation.NONE);
                BlockPos none = new BlockPos(Integer.MIN_VALUE, 0, 0);
                StringBuilder extra = new StringBuilder();
                for (String view : new String[] {"", "2"}) {
                    BlockPos cam = plan.anchor("camera" + view, none);
                    BlockPos look = plan.anchor("look" + view, none);
                    if (cam != none && look != none) {
                        extra.append("CAM ").append(at(cam)).append(' ').append(at(look)).append('\n');
                    }
                }
                extra.append("COST ").append(java.util.Arrays.toString(plan.costs()).replaceAll("[\\[\\],]", "")).append('\n');
                extra.append("ENTRANCE ").append(at(plan.entrance())).append('\n');
                write(helper.getLevel(), dir.resolve("town_" + type.id() + "_" + design + ".txt"), origin, plan.bounds(), 4, extra.toString());
            }
        }
    }

    private static void village(GameTestHelper helper, Path dir, String[] part) throws IOException {
        ServerLevel level = helper.getLevel();
        for (VillageStyle style : VillageStyle.values()) {
            if (part.length > 1 && !part[1].equals(style.id()) && !part[1].equals("vampire")) {
                continue;
            }
            boolean night = part.length > 1 && part[1].equals("vampire");
            if (night && style != VillageStyle.TIMBER) {
                continue;
            }
            for (int variant = 0; variant < 3; variant++) {
                if (part.length > 2 && Integer.parseInt(part[2]) != variant) {
                    continue;
                }
                if (part.length > 3 && part[3].equals("entwurf")) {
                    plans(helper, dir, style, night, variant, part.length > 4 ? part[4] : "");
                    continue;
                }
                for (VillageBuilding kind : VillageBuilding.values()) {
                    if (part.length > 3 && !part[3].equals(kind.id()) || kind.drawn()) {
                        continue;
                    }
                    TownGameTests.clearArea(helper);
                    int ground = TownGameTests.ground(helper);
                    int floor = style == VillageStyle.STILT ? ground + 2 : ground - 1;
                    BlockPos origin = helper.absolutePos(new BlockPos(24 - (kind.width - 1) / 2, floor, 24 - (kind.depth - 1) / 2));
                    long seed = 31L * kind.ordinal() + style.ordinal() + 1000L * variant;
                    KingdomVillagePiece piece = KingdomVillagePiece.single(style, (night ? VillageStyle.NIGHT : 0) + variant, kind, origin,
                            Rotation.NONE, seed);
                    BoundingBox box = piece.getBoundingBox();
                    BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                            ChunkPos.containing(origin), origin);
                    BoundingBox local = new BoundingBox(box.minX() - origin.getX(), 0, box.minZ() - origin.getZ(), box.maxX() - origin.getX(),
                            kind.height + 2, box.maxZ() - origin.getZ());
                    write(level, dir.resolve("village_" + (night ? "vampire" : style.id()) + "_" + variant + "_" + kind.id() + ".txt"), origin, local, 3, "");
                }
            }
        }
    }

    /** Die gezeichneten Entwürfe einer Bauweise ({@code village:STIL:FARBKLANG:entwurf[:KENNUNG]}), wie sie im Dorf stehen. */
    private static void plans(GameTestHelper helper, Path dir, VillageStyle style, boolean night, int variant, String only) throws IOException {
        ServerLevel level = helper.getLevel();
        int count = 0;
        for (VillageBuilding kind : VillageBuilding.values()) {
            for (var plan : io.github.sirschrolli.kingdomsatwar.economy.town.VillagePlans.of(style, night, kind)) {
                count++;
                if (!only.isEmpty() && !only.equals(plan.id())) {
                    continue;
                }
                TownGameTests.clearArea(helper);
                int tone = (count + variant) % 6 | variant << 4 | (count + variant) % 4 << 8;
                int look = (night ? VillageStyle.NIGHT : 0) + variant;
                KingdomVillagePiece probe = KingdomVillagePiece.single(style, look, kind, BlockPos.ZERO, Rotation.NONE, 1L, plan.id(), tone, false);
                int floor = TownGameTests.ground(helper) + (style == VillageStyle.STILT ? 2 : -1);
                BlockPos origin = helper.absolutePos(new BlockPos(24 - (probe.width() - 1) / 2, floor, 24 - (probe.depth() - 1) / 2));
                KingdomVillagePiece piece = KingdomVillagePiece.single(style, look, kind, origin, Rotation.NONE, 31L * count, plan.id(), tone, false);
                BoundingBox box = piece.getBoundingBox();
                BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                        ChunkPos.containing(origin), origin);
                BoundingBox local = new BoundingBox(box.minX() - origin.getX(), 0, box.minZ() - origin.getZ(), box.maxX() - origin.getX(),
                        piece.height() + 2, box.maxZ() - origin.getZ());
                write(level, dir.resolve("entwurf_" + (night ? "vampire" : style.id()) + "_" + variant + "_" + plan.id() + ".txt"), origin, local, 3, "");
            }
        }
    }

    private static String at(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /** Alles zwischen den Grenzen (und {@code margin} Blöcke ringsum) samt zwei Lagen Boden. */
    static void write(ServerLevel level, Path file, BlockPos origin, BoundingBox bounds, int margin, String extra) throws IOException {
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        StringBuilder blocks = new StringBuilder();
        for (int y = Math.min(bounds.minY(), 0) - 2; y <= bounds.maxY() + 2; y++) {
            for (int z = bounds.minZ() - margin; z <= bounds.maxZ() + margin; z++) {
                for (int x = bounds.minX() - margin; x <= bounds.maxX() + margin; x++) {
                    BlockState state = level.getBlockState(origin.offset(x, y, z));
                    if (!state.isAir()) {
                        int id = palette.computeIfAbsent(state, s -> palette.size());
                        blocks.append(x).append(' ').append(y).append(' ').append(z).append(' ').append(id).append('\n');
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder();
        out.append("BOX ").append(bounds.minX()).append(' ').append(bounds.minY()).append(' ').append(bounds.minZ()).append(' ')
                .append(bounds.maxX()).append(' ').append(bounds.maxY()).append(' ').append(bounds.maxZ()).append('\n').append(extra);
        palette.forEach((state, id) -> out.append("P ").append(id).append(' ').append(state.getLightEmission()).append(' ')
                .append(state.isSolidRender() ? 1 : 0).append(' ').append(BlockStateParser.serialize(state)).append('\n'));
        Files.writeString(file, out.append("BLOCKS\n").append(blocks).toString());
    }
}
