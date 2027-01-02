package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.riddle.RiddleScreen;
import io.github.sirschrolli.kingdomsatwar.registry.Riddles;
import io.github.sirschrolli.kingdomsatwar.riddle.Landmark;
import io.github.sirschrolli.kingdomsatwar.riddle.Landmarks;
import io.github.sirschrolli.kingdomsatwar.riddle.RiddleHunt;
import io.github.sirschrolli.kingdomsatwar.riddle.RiddleSites;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung „Rätsel-Schatzsuche“ (2.6.0, {@code raetselkarte}) auf einer Wiese: die Rätselkarte (das Blatt, der erste Vers), die
 * vier Wahrzeichen – Steinmann, Steinkreis, toter Baum, Wegkreuz in der Dämmerung –, die Karte mit zwei gelösten Versen, das Kreuz aus
 * grober Erde, die ausgegrabene Truhe, der Schatz darin und zuletzt die gelöste Karte; dazu die Karte in der Hand aus allen Sichten.
 */
final class RiddleShowcase {
    private RiddleShowcase() {}

    private static final int KX = 8400;
    private static final int KZ = 6000;
    private static final int SY = 200;

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void hover(ServerPlayer player, Vec3 eye, Vec3 at) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        CaravanShowcase.look(player, KX + eye.x, SY + eye.y - 1.62, KZ + eye.z, KX + at.x, SY + at.y, KZ + at.z);
    }

    private static void stand(ServerPlayer player, Vec3 feet, Vec3 at) {
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        CaravanShowcase.look(player, KX + feet.x, SY + feet.y, KZ + feet.z, KX + at.x, SY + at.y, KZ + at.z);
    }

    private static void aim(Minecraft minecraft, float yaw, float pitch) {
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
        minecraft.player.setYHeadRot(yaw);
        minecraft.player.yHeadRotO = yaw;
        minecraft.player.setYBodyRot(yaw);
        minecraft.player.yBodyRotO = yaw;
    }

    private static Step fov(int degrees) {
        return Step.once(minecraft -> minecraft.options.fov().set(degrees));
    }

    /** Eine Karte, wie sie unterwegs aussieht: zwei Wahrzeichen, dann der Schatz; {@code found} Verse gelöst. */
    static RiddleHunt hunt(int found) {
        BlockPos start = new BlockPos(KX - 140, SY, KZ + 60);
        return new RiddleHunt(start, List.of(
                new RiddleHunt.Clue(Landmark.CAIRN.ordinal(), 2, 170, 0, new BlockPos(KX + 30, SY, KZ + 60)),
                new RiddleHunt.Clue(Landmark.DEAD_TREE.ordinal(), 5, 120, 1, new BlockPos(KX - 55, SY, KZ + 145)),
                new RiddleHunt.Clue(RiddleHunt.TREASURE, 0, 12, 0, new BlockPos(KX - 55, SY, KZ + 133))), found);
    }

    // =====================================================================================
    // Die Bühne: eine Wiese
    // =====================================================================================

    static void meadow(ServerLevel level) {
        int cx = KX;
        int y = SY;
        int cz = KZ;
        BiomeBeastShowcase.clearAbove(level, cx, y, cz);
        RandomSource random = RandomSource.create(260);
        Showcase.fill(level, new BlockPos(cx - 46, y - 4, cz - 30), new BlockPos(cx + 46, y - 2, cz + 58), Blocks.DIRT.defaultBlockState());
        Showcase.fill(level, new BlockPos(cx - 46, y - 1, cz - 30), new BlockPos(cx + 46, y - 1, cz + 58), Blocks.GRASS_BLOCK.defaultBlockState());
        BlockState[] flowers = {Blocks.POPPY.defaultBlockState(), Blocks.DANDELION.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(),
                Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState()};
        for (int x = cx - 46; x <= cx + 46; x++) {
            for (int z = cz - 30; z <= cz + 58; z++) {
                boolean inner = Math.abs(x - cx) < 8 && z > cz - 10 && z < cz + 9;
                int p = random.nextInt(100);
                if (inner) {
                    if (p < 3) {
                        BiomeBeastShowcase.set(level, x, y, z, flowers[random.nextInt(flowers.length)]);
                    }
                    continue;
                }
                if (p < 14) {
                    BiomeBeastShowcase.set(level, x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
                } else if (p < 18) {
                    BiomeBeastShowcase.set(level, x, y, z, flowers[random.nextInt(flowers.length)]);
                } else if (p < 19) {
                    BiomeBeastShowcase.set(level, x, y, z, Blocks.TALL_GRASS.defaultBlockState()
                            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
                    BiomeBeastShowcase.set(level, x, y + 1, z, Blocks.TALL_GRASS.defaultBlockState()
                            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                }
            }
        }
        // ein paar Eichen und Birken weiter fort
        for (int i = 0; i < 26; i++) {
            int x = cx - 44 + random.nextInt(89);
            int z = cz - 26 + random.nextInt(82);
            if (Math.abs(x - cx) < 16 && z < cz + 16) {
                continue;
            }
            tree(level, x, y, z, 5 + random.nextInt(3), random.nextInt(3) == 0, random);
        }
    }

    private static void tree(ServerLevel level, int x, int y, int z, int height, boolean birch, RandomSource random) {
        BlockState log = birch ? Blocks.BIRCH_LOG.defaultBlockState() : Blocks.OAK_LOG.defaultBlockState();
        BlockState leaves = (birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int dy = 0; dy < height; dy++) {
            BiomeBeastShowcase.set(level, x, y + dy, z, log);
        }
        for (int dy = height - 3; dy <= height + 1; dy++) {
            int r = dy >= height ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
                    if ((!corner || random.nextInt(2) == 0) && level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)).isAir()) {
                        BiomeBeastShowcase.set(level, x + dx, y + dy, z + dz, leaves);
                    }
                }
            }
        }
    }

    /** Räumt die Mitte wieder auf (ein Wahrzeichen fort, der Boden wieder Gras). */
    private static void reset(ServerLevel level) {
        // erst die Truhen leeren – sonst fiele beim Abräumen ihr Inhalt heraus (und der Spieler höbe ihn auf)
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(KX - 7, SY - 4, KZ - 7), new BlockPos(KX + 7, SY + 10, KZ + 7))) {
            if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity box) {
                box.setLootTable(null);
                box.clearContent();
            }
        }
        Showcase.fill(level, new BlockPos(KX - 7, SY, KZ - 7), new BlockPos(KX + 7, SY + 10, KZ + 7), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(KX - 7, SY - 4, KZ - 7), new BlockPos(KX + 7, SY - 2, KZ + 7), Blocks.DIRT.defaultBlockState());
        Showcase.fill(level, new BlockPos(KX - 7, SY - 1, KZ - 7), new BlockPos(KX + 7, SY - 1, KZ + 7), Blocks.GRASS_BLOCK.defaultBlockState());
        BiomeBeastShowcase.clear(level, KX, SY, KZ);
    }

    private static Step landmark(int mark, long seed) {
        return Step.server(o -> {
            reset(o);
            Landmarks.build(o, new RiddleSites.Site(new BlockPos(KX, SY, KZ), mark, seed));
        });
    }

    // =====================================================================================
    // Die Bilder
    // =====================================================================================

    static void riddles(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 1500", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(o -> {
            ServerPlayer p = player(o);
            p.getInventory().clearContent();
            ItemStack map = new ItemStack(Riddles.RIDDLE_MAP.get());
            map.set(Riddles.HUNT.get(), hunt(0));
            p.getInventory().setItem(0, map);
            p.getInventory().setItem(1, new ItemStack(Items.IRON_SHOVEL));
            p.getInventory().setItem(2, new ItemStack(Riddles.RIDDLE_STONE.get()));
            p.getInventory().setSelectedSlot(0);
            hover(p, new Vec3(0.0, 4.0, -8.0), new Vec3(0.0, 1.0, 4.0));
        }));
        BiomeBeastShowcase.build(steps, RiddleShowcase::meadow, Biomes.PLAINS, KX, SY, KZ);
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(30));

        // 1: die Rätselkarte – das Blatt mit dem ersten Vers
        steps.add(Step.server(o -> stand(player(o), new Vec3(0.0, 0.0, -6.0), new Vec3(0.0, 1.0, 6.0))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screen(minecraft -> new RiddleScreen(hunt(0), -1)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("raetsel_1_karte"));
        steps.add(Step.screen(minecraft -> null));

        // 2–5: die vier Wahrzeichen
        steps.add(fov(55));
        steps.add(landmark(Landmark.CAIRN.ordinal(), 11L));
        steps.add(Step.server(o -> hover(player(o), new Vec3(-3.9, 2.3, -5.6), new Vec3(0.0, 1.9, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raetsel_2_steinmann"));

        steps.add(Step.command("time set 3000"));
        steps.add(fov(62));
        steps.add(landmark(Landmark.STONE_CIRCLE.ordinal(), 12L));
        steps.add(Step.server(o -> hover(player(o), new Vec3(-5.5, 5.2, -7.5), new Vec3(0.0, 0.6, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raetsel_3_steinkreis"));

        steps.add(Step.command("time set 11600"));
        steps.add(fov(55));
        steps.add(landmark(Landmark.DEAD_TREE.ordinal(), 13L));
        steps.add(Step.server(o -> hover(player(o), new Vec3(5.2, 2.2, -8.4), new Vec3(0.0, 4.0, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raetsel_4_toter_baum"));

        steps.add(Step.command("time set 12900"));
        steps.add(landmark(Landmark.WAYSIDE_CROSS.ordinal(), 14L));
        steps.add(Step.server(o -> hover(player(o), new Vec3(-4.0, 2.3, -6.0), new Vec3(0.0, 2.7, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raetsel_5_wegkreuz"));

        // 6: unterwegs – zwei Verse gelöst, der letzte führt zum Schatz
        steps.add(Step.command("time set 6000"));
        steps.add(Step.server(o -> reset(o)));
        steps.add(Step.server(o -> stand(player(o), new Vec3(0.0, 0.0, -6.0), new Vec3(0.0, 1.0, 6.0))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new RiddleScreen(hunt(2), 1)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("raetsel_6_unterwegs"));
        steps.add(Step.screen(minecraft -> null));

        // 7: das Kreuz aus grober Erde – aus eigener Sicht, die Schaufel in der Hand
        steps.add(fov(70));
        steps.add(Step.server(o -> {
            reset(o);
            Landmarks.build(o, new RiddleSites.Site(new BlockPos(KX, SY, KZ), RiddleHunt.TREASURE, 15L));
            stand(player(o), new Vec3(0.5, 0.0, -1.75), new Vec3(0.5, 0.0, 0.5));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(1)));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            aim(minecraft, 0.0f, 40.0f);
        }));
        // (bis der Name der Schaufel über der Leiste verblasst ist)
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot("raetsel_7_kreuz"));

        // 8: ausgegraben – die Truhe zwei Spaten tief (die Mitte bis hinab, die Arme des Kreuzes daneben eine Schicht)
        steps.add(Step.server(o -> {
            for (int[] d : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                BiomeBeastShowcase.set(o, KX + d[0], SY - 1, KZ + d[1], Blocks.AIR.defaultBlockState());
            }
            BiomeBeastShowcase.set(o, KX, SY - 2, KZ, Blocks.AIR.defaultBlockState());
            stand(player(o), new Vec3(0.5, 0.0, -1.32), new Vec3(0.5, -2.0, 0.5));
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> aim(minecraft, 0.0f, 66.0f)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("raetsel_8_truhe"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));

        // 9: der Schatz in der Truhe
        steps.add(Step.server(o -> {
            ServerPlayer p = player(o);
            if (o.getBlockEntity(new BlockPos(KX, SY - 3, KZ)) instanceof ChestBlockEntity chest) {
                p.openMenu(chest);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen()
                instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen, 200));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("raetsel_9_schatz"));
        steps.add(Step.screen(minecraft -> null));

        // 10: die gelöste Karte
        steps.add(Step.screen(minecraft -> new RiddleScreen(hunt(3), 2)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("raetsel_10_geloest"));
        steps.add(Step.screen(minecraft -> null));

        // die Karte in der Hand: aus eigener Sicht, von vorn, von hinten
        steps.add(Step.server(o -> {
            reset(o);
            ServerPlayer p = player(o);
            p.getInventory().setSelectedSlot(0);
            stand(p, new Vec3(0.0, 0.0, 0.0), new Vec3(0.0, 1.4, 6.0));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.player.getInventory().setSelectedSlot(0);
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            aim(minecraft, 0.0f, 10.0f);
        }));
        // (bis der Name der Karte über der Leiste verblasst ist)
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot("raetsel_hand_ich"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("raetsel_hand_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("raetsel_hand_hinten"));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = true;
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            KingdomsAtWar.LOGGER.info("[Showcase] Rätselkarte fertig");
        }));
        steps.add(Step.waitTicks(10));
    }
}
