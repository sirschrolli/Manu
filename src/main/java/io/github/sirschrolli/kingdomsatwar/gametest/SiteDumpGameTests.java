package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteLab;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Kein Test, sondern ein Werkzeug (seit 1.0 Beta 18): Mit {@code -Dkingdomsatwar.baudump=ORDNER} und {@code -Dkingdomsatwar.bauten=a+b+c}
 * baut „site_dump“ die gewählten Bauwerke aus {@link SiteLab} und schreibt, was dann wirklich dasteht, als Text in den Ordner – im selben
 * Format wie „plan_dump“, sodass {@code tools/plan_preview.py} daraus ohne das Spiel Bilder zeichnet. Ohne die Angaben tut es nichts.
 *
 * <p>Dazu schreibt es {@code pruefung.txt}: die Bauprüfung ({@link BuildAudit}) und ob das Bauwerk Chunk für Chunk gebaut genauso aussieht
 * wie in einem Zug (nicht mit {@code -Dkingdomsatwar.baunurbild=true}). {@code -Dkingdomsatwar.bauhang=3} baut Bauwerke an Land noch einmal
 * auf hügeligem Grund (…_hang.txt).
 */
final class SiteDumpGameTests {
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DUMP =
            ModGameTests.TEST_FUNCTIONS.register("site_dump", () -> SiteDumpGameTests::dump);

    private SiteDumpGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(DUMP.getId(), new FunctionGameTestInstance(DUMP.key(), new TestData<>(environment, Level.OVERWORLD,
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("test_arena"), 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    private static void dump(GameTestHelper helper) {
        String folder = System.getProperty("kingdomsatwar.baudump", "");
        if (!folder.isBlank()) {
            List<String> wanted = List.of(System.getProperty("kingdomsatwar.bauten", "").split("\\+"));
            boolean check = !Boolean.getBoolean("kingdomsatwar.baunurbild");
            int hang = Integer.getInteger("kingdomsatwar.bauhang", 0);
            ServerLevel level = helper.getLevel();
            StringBuilder report = new StringBuilder();
            int n = 0;
            try {
                Files.createDirectories(Path.of(folder));
                for (SiteLab.Sample sample : SiteLab.all()) {
                    String world = sample.world().name().toLowerCase(java.util.Locale.ROOT);
                    if (!wanted.contains(sample.id()) && !wanted.contains(world) && !wanted.contains(sample.kind().id())) {
                        continue;
                    }
                    BlockPos origin = new BlockPos(48000 + n++ * 224, 140, 52000);
                    long started = System.nanoTime();
                    List<SitePiece> pieces = SiteLab.build(level, sample, origin, false);
                    long millis = (System.nanoTime() - started) / 1_000_000;
                    write(level, Path.of(folder).resolve(sample.id() + ".txt"), sample, origin, pieces, 0);
                    if (check) {
                        report.append("== ").append(sample.id()).append(" (").append(millis).append(" ms samt Boden)\n");
                        audit(level, sample, origin, pieces, report);
                        compare(level, sample, origin, pieces, report);
                    }
                    clear(level, origin, pieces);
                    if (hang > 0 && sample.ground() == Wonders.Ground.LAND) {
                        BlockPos slope = origin.south(640);
                        List<SitePiece> tilted = SiteLab.build(level, sample, slope, false, hang);
                        write(level, Path.of(folder).resolve(sample.id() + "_hang.txt"), sample, slope, tilted, hang);
                        clear(level, slope, tilted);
                    }
                }
                if (check) {
                    Files.writeString(Path.of(folder).resolve("pruefung.txt"), report.toString());
                }
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        helper.succeed();
    }

    /** Die Wesen fort (sie sollen keine anderen Tests stören). */
    private static void clear(ServerLevel level, BlockPos origin, List<SitePiece> pieces) {
        AABB area = AABB.of(SiteLab.area(origin, pieces)).inflate(4.0);
        for (Entity e : level.getEntities((Entity) null, area, e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
            e.discard();
        }
    }

    /** Die Bauprüfung ({@link BuildAudit}): nichts ohne Halt, keine zugestellte Truhe, alles erreichbar. */
    private static void audit(ServerLevel level, SiteLab.Sample sample, BlockPos origin, List<SitePiece> pieces, StringBuilder report) {
        for (SitePiece piece : pieces) {
            for (String problem : BuildAudit.log(level, piece.getBoundingBox(), piece.origin(), "Muster " + sample.id())) {
                report.append("   Bau: ").append(problem).append('\n');
            }
        }
    }

    /**
     * Baut dasselbe noch einmal Chunk für Chunk an einer Stelle, die anders zu den Chunkgrenzen liegt – wie es die Weltgenerierung tut –, und
     * vergleicht Block für Block: Was sich unterscheidet, hing von einem Nachbarchunk ab und wäre in der Welt an der Grenze zerschnitten.
     */
    private static void compare(ServerLevel level, SiteLab.Sample sample, BlockPos origin, List<SitePiece> pieces, StringBuilder report) {
        BlockPos other = origin.offset(5, 0, 331);
        List<SitePiece> twice = SiteLab.build(level, sample, other, true);
        BoundingBox area = SiteLab.area(origin, pieces);
        int different = 0;
        StringBuilder examples = new StringBuilder();
        BlockPos.MutableBlockPos a = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
        for (int y = area.minY(); y <= area.maxY(); y++) {
            for (int z = area.minZ() + 1; z < area.maxZ(); z++) {
                for (int x = area.minX() + 1; x < area.maxX(); x++) {
                    BlockState one = level.getBlockState(a.set(x, y, z));
                    BlockState two = level.getBlockState(b.set(x + 5, y, z + 331));
                    if (one == two) {
                        continue;
                    }
                    different++;
                    if (different <= 14) {
                        examples.append("      (").append(x - origin.getX()).append(", ").append(y - origin.getY()).append(", ").append(z - origin.getZ())
                                .append("): ").append(BlockStateParser.serialize(one)).append(" / chunkweise ").append(BlockStateParser.serialize(two))
                                .append('\n');
                    }
                }
            }
        }
        if (different > 0) {
            report.append("   Chunkweise anders: ").append(different).append(" Blöcke\n").append(examples);
        }
        clear(level, other, twice);
    }

    private static void write(ServerLevel level, Path file, SiteLab.Sample sample, BlockPos origin, List<SitePiece> pieces, int hang) throws IOException {
        BoundingBox box = pieces.getFirst().getBoundingBox();
        for (SitePiece piece : pieces) {
            box = BoundingBox.encapsulating(box, piece.getBoundingBox());
        }
        boolean open = sample.ground() == Wonders.Ground.AIR || sample.ground() == Wonders.Ground.CEILING || sample.ground() == Wonders.Ground.ROCK;
        int from = open ? box.minY() : Math.max(box.minY(), origin.getY() - (sample.ground() == Wonders.Ground.LAND ? 2 + hang : 6));
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        StringBuilder blocks = new StringBuilder();
        int maxY = from;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = from; y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir() || state.is(Blocks.WATER) && level.getBlockState(pos.above()).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
                        continue;
                    }
                    if (!state.is(Blocks.WATER)) {
                        maxY = Math.max(maxY, y);
                    }
                    int id = palette.computeIfAbsent(state, s -> palette.size());
                    blocks.append(x - origin.getX()).append(' ').append(y - origin.getY()).append(' ').append(z - origin.getZ()).append(' ').append(id)
                            .append('\n');
                }
            }
        }
        StringBuilder out = new StringBuilder();
        out.append("BOX ").append(box.minX() - origin.getX()).append(' ').append(from - origin.getY()).append(' ').append(box.minZ() - origin.getZ())
                .append(' ').append(box.maxX() - origin.getX()).append(' ').append(maxY - origin.getY()).append(' ').append(box.maxZ() - origin.getZ())
                .append('\n');
        palette.forEach((state, id) -> out.append("P ").append(id).append(' ').append(state.getLightEmission()).append(' ')
                .append(state.isSolidRender() ? 1 : 0).append(' ').append(BlockStateParser.serialize(state)).append('\n'));
        Files.writeString(file, out.append("BLOCKS\n").append(blocks).toString());
    }
}
