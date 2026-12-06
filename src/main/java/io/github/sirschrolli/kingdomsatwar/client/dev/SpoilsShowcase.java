package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.LockedChestBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.TreasureBlock;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Die Beute der Dungeons ({@code dungeon_beute}, 3.2.5): eine Galerie auf einer Steinplatte hoch über dem Land – die vier Trophäen der
 * Endgegner (ihr Bild im Kleinen auf dem Sockel), die drei Schätze und die verschlossene Schatztruhe, ein Rüstungsständer in der
 * Wächterrüstung mit der Gruftklinge, an der Wand in Rahmen Frostspeer, Gezeitenanker, Schriftrolle, Schlüssel, Glöckchen und das
 * Zubehör. (Wie man die Waffen hält, zeigt {@code halten}.)
 */
final class SpoilsShowcase {
    private static final BlockPos AT = new BlockPos(5200, 180, -5600);

    private SpoilsShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
    }

    static void spoils(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 6000", "weather clear",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (AT.getX() + 600) + " " + (AT.getY() + 6) + " " + AT.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Beute: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 6000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(20));
        shot(steps, "beute_galerie", new Vec3(0.5, 4.2, 9.5), new Vec3(0.5, 1.2, -1.5));
        shot(steps, "beute_trophaeen", new Vec3(0.5, 2.1, 2.2), new Vec3(0.5, 1.4, -1.5));
        shot(steps, "beute_gruftkoenig", new Vec3(-2.5, 1.8, -0.4), new Vec3(-2.5, 1.6, -1.5));
        shot(steps, "beute_schaetze", new Vec3(0.8, 2.3, 6.2), new Vec3(0.8, 1.3, 3.5));
        shot(steps, "beute_ruestung", new Vec3(6.5, 2.0, 3.6), new Vec3(6.5, 1.3, 0.5));
        shot(steps, "beute_wand", new Vec3(-7.0, 3.0, 1.2), new Vec3(-7.0, 2.9, -2.0));
        steps.add(Step.quit());
    }

    private static void shot(Deque<Step> steps, String name, Vec3 eye, Vec3 target) {
        steps.add(Step.command(String.format(Locale.ROOT, "tp @s %s", look(eye.add(Vec3.atLowerCornerOf(AT)), target.add(Vec3.atLowerCornerOf(AT))))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    private static String look(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "%.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    private static void build(ServerLevel level, Stage stage) {
        // die Platte: polierter Schwarzstein mit einem Rand aus Steinziegeln, hinten eine Wand
        fill(level, AT.offset(-10, -1, -4), AT.offset(10, -1, 10), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        fill(level, AT.offset(-10, 0, -4), AT.offset(10, 8, 10), Blocks.AIR.defaultBlockState());
        fill(level, AT.offset(-10, 0, -3), AT.offset(10, 5, -3), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
        fill(level, AT.offset(-10, 0, -2), AT.offset(10, 0, -2), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        for (int x : new int[] {-5, 5, 9}) {
            level.setBlock(AT.offset(x, 1, -2), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // die Trophäen auf der Bank vor der Wand, nach vorn blickend
        List<Block> trophies = new ArrayList<>();
        DungeonSpoils.trophies().forEach(t -> trophies.add(t.get()));
        for (int i = 0; i < trophies.size(); i++) {
            BlockPos pos = AT.offset(-3 + i * 2, 1, -2);
            level.setBlock(pos, trophies.get(i).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        }
        // die Schätze und die verschlossene Truhe auf einem Tisch aus Stufen
        for (int x = -2; x <= 3; x++) {
            level.setBlock(AT.offset(x, 0, 3), Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP),
                    Block.UPDATE_CLIENTS);
        }
        int x = -2;
        for (var treasure : DungeonSpoils.treasures()) {
            BlockState state = treasure.get().defaultBlockState().setValue(TreasureBlock.FACING, Direction.SOUTH);
            level.setBlock(AT.offset(x, 1, 3), state, Block.UPDATE_CLIENTS);
            x += 2;
        }
        level.setBlock(AT.offset(3, 1, 3), DungeonSpoils.LOCKED_CHEST.get().defaultBlockState().setValue(LockedChestBlock.FACING, Direction.SOUTH),
                Block.UPDATE_CLIENTS);
        // ein Rüstungsständer in der Wächterrüstung mit der Gruftklinge, daneben einer mit dem Gezeitenanker
        command(level, String.format(Locale.ROOT, "summon armor_stand %d %d %.1f {ShowArms:1b,NoBasePlate:1b,Rotation:[0f,0f],"
                        + "equipment:{head:{id:\"kingdomsatwar:dungeon_warden_helmet\",count:1},chest:{id:\"kingdomsatwar:dungeon_warden_chestplate\","
                        + "count:1},legs:{id:\"kingdomsatwar:dungeon_warden_leggings\",count:1},feet:{id:\"kingdomsatwar:dungeon_warden_boots\",count:1},"
                        + "mainhand:{id:\"kingdomsatwar:crypt_blade\",count:1},offhand:{id:\"kingdomsatwar:tide_anchor\",count:1}}}",
                AT.getX() + 6, AT.getY(), AT.getZ() + 0.5));
        // an der Wand in Rahmen: Frostspeer, Anker, Schriftrolle, Schlüssel, Glöckchen und das Zubehör
        String[] items = {"frost_spear", "tide_anchor", "return_scroll", "vault_key", "soul_chime", "trap_finder_amulet", "mirror_ring",
                "truth_talisman"};
        for (int i = 0; i < items.length; i++) {
            BlockPos at = AT.offset(-9 + i % 4, 3 - i / 4, -2);
            net.minecraft.world.entity.decoration.ItemFrame frame = new net.minecraft.world.entity.decoration.ItemFrame(level, at, Direction.SOUTH);
            frame.setItem(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(KingdomsAtWar.id(items[i]))),
                    false);
            level.addFreshEntity(frame);
        }
        List<CompletableFuture<?>> pending = new ArrayList<>();
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (AT.getX() - 16) >> 4; cx <= (AT.getX() + 16) >> 4; cx++) {
            for (int cz = (AT.getZ() - 16) >> 4; cz <= (AT.getZ() + 16) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    private static void command(ServerLevel level, String command) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput()
                .withLevel(level), command);
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }
}
