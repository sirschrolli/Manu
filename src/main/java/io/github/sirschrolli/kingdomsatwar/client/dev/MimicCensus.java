package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.MimicLairs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.common.Tags;

/**
 * Zählung in echtem Gelände ({@code worldsite_mimiken}, seit 1.1.6): Stehen die vollen Truhen der Bauwerke, in denen Mimiken lauern dürfen, in gebauten
 * Räumen – oder mitten im gewachsenen Fels, wo eine Mimik wie „in einer Höhle“ aussähe? Jedes solche Bauwerk (auch die von Minecraft) wird gesucht wie
 * mit /locate und ganz erzeugt; je Art steht im Protokoll, wie viele Truhen es hat und wie viele davon wie in einer Höhle stehen.
 */
final class MimicCensus {
    private static final int SLOTS = 170;
    /** Was außer Stein, Erde, Sand, Kies und Erz noch von selbst im Fels steckt. */
    private static final java.util.Set<String> GROWN = java.util.Set.of("calcite", "smooth_basalt", "amethyst_block", "budding_amethyst", "dripstone_block", "pointed_dripstone",
            "moss_block", "clay", "sculk", "sandstone", "red_sandstone", "terracotta", "packed_ice", "blue_ice", "snow_block", "raw_iron_block", "raw_copper_block", "obsidian",
            "magma_block", "soul_sand", "soul_soil", "glowstone", "prismarine");
    /** Von hier aus wird gesucht. */
    private static final List<BlockPos> ORIGINS = List.of(new BlockPos(0, 80, 0), new BlockPos(9000, 80, 9000));

    private MimicCensus() {}

    static void count(Deque<Step> steps) {
        List<Holder<Structure>> targets = new ArrayList<>();
        Map<String, int[]> sums = new TreeMap<>();
        List<String> caves = new ArrayList<>();
        AtomicInteger done = new AtomicInteger(-1);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> {
            level.registryAccess().lookupOrThrow(Registries.STRUCTURE).listElements()
                    .filter(holder -> !MimicLairs.honest(name(holder), false)).forEach(targets::add);
            targets.sort(Comparator.comparing(MimicCensus::name));
            KingdomsAtWar.LOGGER.info("[Showcase] [Mimik] {} Bauwerke zu sehen", targets.size());
        }));
        for (int n = 0; n < SLOTS; n++) {
            int slot = n;
            steps.add(Step.server(level -> {
                if (slot < targets.size()) {
                    for (BlockPos origin : ORIGINS) {
                        look(level, targets.get(slot), origin, sums, caves);
                    }
                }
                done.set(slot);
            }));
            steps.add((minecraft, ticks) -> done.get() >= slot);
        }
        steps.add(Step.server(level -> {
            StringBuilder line = new StringBuilder();
            for (Map.Entry<String, int[]> e : sums.entrySet()) {
                int[] s = e.getValue();
                // (Name gefunden/Truhen/im Dunkeln/wie in einer Höhle)
                line.append(e.getKey()).append(' ').append(s[0]).append('/').append(s[1]).append('/').append(s[2]).append('/').append(s[3]).append("  ");
                if (line.length() > 150) {
                    KingdomsAtWar.LOGGER.info("[Showcase] [Mimik] {}", line);
                    line.setLength(0);
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] [Mimik] {}", line);
            for (String cave : caves.subList(0, Math.min(caves.size(), 30))) {
                KingdomsAtWar.LOGGER.info("[Showcase] [Mimik] Höhle: {}", cave);
            }
            KingdomsAtWar.LOGGER.info("[Showcase] [Mimik] fertig, {} Truhen wie in einer Höhle", caves.size());
        }));
        steps.add(Step.waitTicks(20));
    }

    private static String name(Holder<Structure> holder) {
        return holder.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
    }

    private static void look(ServerLevel any, Holder<Structure> target, BlockPos origin, Map<String, int[]> sums, List<String> caves) {
        int[] sum = sums.computeIfAbsent(name(target), key -> new int[4]);
        for (ServerLevel level : any.getServer().getAllLevels()) {
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(target), origin, 60, false);
            if (found == null) {
                continue;
            }
            ChunkPos chunk = ChunkPos.containing(found.getFirst());
            StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(target.value());
            if (start == null || !start.isValid()) {
                continue;
            }
            sum[0]++;
            BoundingBox box = start.getBoundingBox();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    var full = level.getChunk(cx, cz);
                    for (BlockPos pos : List.copyOf(full.getBlockEntitiesPos())) {
                        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.getLootTable() != null
                                && start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().isInside(pos))) {
                            sum[1]++;
                            boolean dark = level.getBrightness(LightLayer.SKY, pos) == 0;
                            sum[2] += dark ? 1 : 0;
                            int share = natural(level, pos);
                            if (dark && share >= 60) {
                                sum[3]++;
                                caves.add(name(target) + " " + pos.toShortString() + " in " + level.dimension().identifier().getPath() + ", " + share + " % Fels, Boden "
                                        + BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.below()).getBlock()).getPath() + ", "
                                        + chest.getLootTable().identifier().getPath() + (chest.getLootTable() == BuiltInLootTables.SIMPLE_DUNGEON ? " (Kammer)" : ""));
                            }
                        }
                    }
                }
            }
            return;
        }
    }

    /** Wie viel (in Prozent) von allem Festen rund um die Truhe gewachsen ist und nicht gebaut. */
    private static int natural(ServerLevel level, BlockPos pos) {
        int solid = 0;
        int grown = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 3, 3))) {
            BlockState state = level.getBlockState(p);
            if (p.equals(pos) || state.getCollisionShape(level, p).isEmpty()) {
                continue;
            }
            solid++;
            if (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) || state.is(BlockTags.DIRT) || state.is(BlockTags.SUBSTRATE_OVERWORLD)
                    || state.is(Tags.Blocks.GRAVELS) || state.is(Tags.Blocks.SANDS) || state.is(Tags.Blocks.ORES) || state.is(Tags.Blocks.END_STONES)
                    || GROWN.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath())) {
                grown++;
            }
        }
        return solid == 0 ? 0 : grown * 100 / solid;
    }
}
