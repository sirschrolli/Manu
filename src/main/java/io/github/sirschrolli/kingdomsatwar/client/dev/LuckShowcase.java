package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung: Glück in Truhen (2.0, {@code glueck}). Zwei Truhen der Burgruinen mit derselben Saat: die linke öffnet der Held
 * ohne Glück, die rechte mit 12 Glück (Trank des Glücks) – dieselbe Truhe, mehr darin. Die Saat wird so gewählt, dass das
 * Glück deutlich hilft (die Ziehung ist mit Saat und Glück festgelegt, also vorher auszurechnen).
 */
final class LuckShowcase {
    private static final float LUCK = 12.0f;

    private LuckShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static int[] count(LootTable table, ServerLevel level, BlockPos pos, float luck, long seed) {
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).withLuck(luck)
                .create(LootContextParamSets.CHEST);
        int n = 0;
        Set<Item> kinds = new HashSet<>();
        for (ItemStack stack : table.getRandomItems(params, seed)) {
            n += stack.getCount();
            kinds.add(stack.getItem());
        }
        return new int[] {n, kinds.size()};
    }

    static void luck(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        for (String command : new String[] {"gamerule advance_time false", "time set 6000", "weather clear", "gamerule spawn_mobs false",
                "kill @e[type=!minecraft:player]", "clear", "effect clear @s", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        BlockPos[] chests = new BlockPos[2];
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = any.getServer().overworld();
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(0, 0, 0));
            Showcase.fill(level, top.offset(-8, -1, -8), top.offset(8, -1, 8), Blocks.SPRUCE_PLANKS.defaultBlockState());
            Showcase.fill(level, top.offset(-8, 0, -8), top.offset(8, 8, 8), Blocks.AIR.defaultBlockState());
            Showcase.fill(level, top.offset(-5, 0, -4), top.offset(5, 4, -4), Blocks.STONE_BRICKS.defaultBlockState());
            LootTable table = level.getServer().reloadableRegistries().getLootTable(ModLootTables.CASTLE_RUIN_CHEST);
            chests[0] = top.offset(-1, 0, -2);
            chests[1] = top.offset(1, 0, -2);
            // die Saat, bei der das Glück am deutlichsten hilft (die linke Truhe soll dabei nicht leer sein)
            long best = 1;
            int bestScore = Integer.MIN_VALUE;
            for (long seed = 1; seed <= 400; seed++) {
                int[] plain = count(table, level, chests[0], 0.0f, seed);
                int[] lucky = count(table, level, chests[1], LUCK, seed);
                int score = lucky[0] - plain[0] + 3 * (lucky[1] - plain[1]);
                if (plain[0] >= 5 && plain[1] >= 3 && score > bestScore) {
                    bestScore = score;
                    best = seed;
                }
            }
            for (BlockPos pos : chests) {
                level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                    chest.setLootTable(ModLootTables.CASTLE_RUIN_CHEST, best);
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Glück: Saat {} (Vorsprung {})", best, bestScore);
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 1.6, Set.of(), 180.0f, 24.0f, true);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
        // ohne Glück: die linke Truhe
        steps.add(Step.server(any -> {
            if (any.getBlockEntity(chests[0]) instanceof ChestBlockEntity chest) {
                player(any).openMenu(chest);
            }
        }));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("glueck_1ohne"));
        steps.add(Step.server(any -> player(any).closeContainer()));
        steps.add(Step.command("effect give @s minecraft:luck infinite " + (int) (LUCK - 1) + " true"));
        steps.add(Step.waitTicks(10));
        // mit Glück: die rechte Truhe – erst der Inhalt, dann (Truhe zu) der Hinweis über der Schnellleiste und das Funkeln
        steps.add(Step.server(any -> {
            if (any.getBlockEntity(chests[1]) instanceof ChestBlockEntity chest) {
                player(any).openMenu(chest);
            }
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("glueck_2mit"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("glueck_3hinweis"));
        steps.add(Step.server(any -> player(any).closeContainer()));
    }
}
