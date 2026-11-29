package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.world.WorldModeButton;
import io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.vampire.CoffinBlock;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.Deque;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des Vampir-Modus (2.0, {@code vampir}): die Weltmodi im Fenster „Welt erstellen“, Vampire auf einem nächtlichen
 * Friedhof (ruhig, jagend, beim Auftauchen aus dem Schatten, beim Biss), die Anzeige eines Spielers, der selbst Vampir ist
 * (nachts gestärkt, am Tag in der Sonne brennend), und der Sarg in der Gruft – offen, geschlossen und von innen.
 */
final class VampireShowcase {
    private static final String STAGE_TAG = "kaw_vampire_stage";
    private static final int X = 0;
    private static final int Z = 2600;

    private VampireShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void vampire(Deque<Step> steps) {
        Mob[] m = new Mob[6];
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamerule spawn_monsters false"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));

        // ------------------------------------------------------------------ Weltmodi
        steps.add(Step.once(minecraft -> CreateWorldScreen.openFresh(minecraft, () -> minecraft.gui.setScreen(null))));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("vampir_0_weltmodi"));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof CreateWorldScreen screen) {
                WorldModeButton.select(screen, WorldModeButton.Mode.VAMPIRE);
            }
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("vampir_1_weltmodi_vampir"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(4));

        // ------------------------------------------------------------------ Vampire auf dem Friedhof, Nacht
        steps.add(Step.command("time set 13300"));
        arrive(steps, X + 0.5, 0.3, Z - 4.6, X + 0.5, 1.6, Z + 2.0);
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            m[0] = creature(level, ModEntities.VAMPIRE.get(), X - 2.4, g, Z + 1.2, 205.0f, v -> { });
            m[1] = creature(level, ModEntities.VAMPIRE.get(), X + 0.5, g, Z + 3.0, 180.0f, v -> v.setAggressive(true));
            m[2] = creature(level, ModEntities.VAMPIRE.get(), X + 3.2, g, Z + 0.8, 150.0f, v -> { });
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> level.broadcastEntityEvent(m[2], VampireEntity.EVENT_APPEAR)));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("vampir_2_friedhof"));
        // aus der Nähe: Gesicht, Kragen, Brosche
        steps.add(Step.server(level -> {
            m[0].discard();
            m[2].discard();
            m[1].setAggressive(false);
        }));
        steps.add(look(X + 0.9, 1.0, Z + 1.3, X + 0.5, 2.55, Z + 3.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("vampir_3_nah"));
        // der Biss: ein Dorfbewohner, von der Seite
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            m[1].discard();
            m[3] = creature(level, ModEntities.VILLAGER.get(), X + 1.6, g, Z + 2.0, 90.0f, v -> { });
            m[4] = creature(level, ModEntities.VAMPIRE.get(), X + 0.4, g, Z + 2.0, 270.0f, v -> v.setAggressive(true));
        }));
        steps.add(look(X + 1.0, 0.4, Z - 2.6, X + 1.0, 1.5, Z + 2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> level.broadcastEntityEvent(m[4], VampireEntity.EVENT_BITE)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("vampir_4_biss"));
        steps.add(Step.server(VampireShowcase::clearStage));

        // ------------------------------------------------------------------ der Spieler als Vampir
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:steel_sword"));
        steps.add(Step.command("item replace entity @s hotbar.1 with kingdomsatwar:blood_vial 3"));
        steps.add(Step.command("item replace entity @s hotbar.2 with kingdomsatwar:coffin"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, new Vampirism.State(true, java.util.List.of(), false));
            Vampirism.feed(player, 7);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(look(X + 0.5, 0.0, Z - 6.0, X + 0.5, 1.5, Z + 4.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("vampir_5_nacht_hud"));
        // am Tag in der Sonne
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("effect give @s minecraft:resistance 30 4 true"));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("vampir_6_sonne"));
        steps.add(Step.command("effect clear @s"));

        // ------------------------------------------------------------------ der Sarg in der Gruft
        steps.add(Step.command("time set 18000"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(look(X + 21.7, 0.5, Z - 0.6, X + 20.5, 0.1, Z + 1.6));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("vampir_7_sarg_offen"));
        steps.add(Step.server(level -> coffinLid(level, true)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("vampir_8_sarg_zu"));
        steps.add(Step.server(level -> coffinLid(level, false)));
        // ganz nah: das Polster, die Beschläge, der Deckel daneben
        steps.add(look(X + 22.4, 0.1, Z + 3.7, X + 20.5, 0.35, Z + 1.7));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("vampir_7b_sarg_nah"));
        // von innen: am Tag legt er sich hinein
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            BlockPos head = coffinHead();
            player.teleportTo(level, head.getX() + 2.5, head.getY(), head.getZ() + 0.5, Set.of(), 90.0f, 0.0f, true);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            BlockPos head = coffinHead();
            BlockState state = level.getBlockState(head);
            state.useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(head), Direction.UP, head, false));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("vampir_9_sarg_innen"));
        steps.add(Step.server(level -> player(level).stopSleepInBed(true, true)));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            player(level).setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, Vampirism.State.NONE);
            Vampirism.update(player(level));
        }));
    }

    // =====================================================================================
    // Bühne: ein Friedhof mit Gruft
    // =====================================================================================

    private static BlockPos coffinHead() {
        return new BlockPos(X + 20, Showcase.ground, Z + 1);
    }

    private static void coffinLid(ServerLevel level, boolean closed) {
        BlockPos head = coffinHead();
        BlockPos foot = head.south();
        for (BlockPos pos : new BlockPos[] {head, foot}) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof CoffinBlock) {
                level.setBlock(pos, state.setValue(CoffinBlock.OCCUPIED, closed), 2);
            }
        }
    }

    private static void stage(ServerLevel level, int g) {
        // dunkler Boden, Wege aus Kies
        Showcase.fill(level, new BlockPos(X - 30, g - 1, Z - 20), new BlockPos(X + 40, g - 1, Z + 30), Blocks.PODZOL.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 30, g, Z - 20), new BlockPos(X + 40, g + 12, Z + 30), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 1, g - 1, Z - 12), new BlockPos(X + 1, g - 1, Z + 12), Blocks.GRAVEL.defaultBlockState());
        for (int i = -18; i <= 30; i += 3) {
            level.setBlockAndUpdate(new BlockPos(X - 30 + (i * 7) % 61 + 30, g - 1, Z + (i * 13) % 37), Blocks.COARSE_DIRT.defaultBlockState());
        }
        // Grabsteine in Reihen
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 4; col++) {
                int x = X - 9 + col * 3 + (row % 2);
                int z = Z + 4 + row * 3;
                level.setBlockAndUpdate(new BlockPos(x, g, z), (col + row) % 3 == 0 ? Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState()
                        : Blocks.STONE_BRICK_WALL.defaultBlockState());
                if ((col + row) % 2 == 0) {
                    level.setBlockAndUpdate(new BlockPos(x, g + 1, z), Blocks.STONE_BRICK_SLAB.defaultBlockState());
                }
                int x2 = X + 6 + col * 3 + (row % 2);
                level.setBlockAndUpdate(new BlockPos(x2, g, z), Blocks.COBBLESTONE_WALL.defaultBlockState());
            }
        }
        // tote Bäume
        for (int[] t : new int[][] {{X - 12, Z - 2}, {X + 10, Z + 8}, {X - 6, Z + 14}}) {
            for (int y = 0; y < 5; y++) {
                level.setBlockAndUpdate(new BlockPos(t[0], g + y, t[1]), Blocks.DARK_OAK_LOG.defaultBlockState());
            }
            level.setBlockAndUpdate(new BlockPos(t[0] + 1, g + 3, t[1]), Blocks.DARK_OAK_FENCE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(t[0] - 1, g + 4, t[1]), Blocks.DARK_OAK_FENCE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(t[0], g + 5, t[1] + 1), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }
        // Laternen am Weg
        for (int z : new int[] {Z - 8, Z + 6}) {
            level.setBlockAndUpdate(new BlockPos(X - 2, g, z), Blocks.DARK_OAK_FENCE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(X - 2, g + 1, z), Blocks.LANTERN.defaultBlockState());
        }
        // die Gruft: ein Steinboden mit dem Sarg, Kerzen ringsum, eine Mauer dahinter
        Showcase.fill(level, new BlockPos(X + 16, g - 1, Z - 3), new BlockPos(X + 25, g - 1, Z + 6), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 16, g, Z + 6), new BlockPos(X + 25, g + 4, Z + 6), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 16, g, Z - 3), new BlockPos(X + 16, g + 4, Z + 6), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
        BlockPos head = coffinHead();
        BlockState coffin = ModBlocks.COFFIN.get().defaultBlockState().setValue(CoffinBlock.FACING, Direction.NORTH);
        level.setBlock(head.south(), coffin.setValue(CoffinBlock.PART, BedPart.FOOT), 2);
        level.setBlock(head, coffin.setValue(CoffinBlock.PART, BedPart.HEAD), 2);
        for (BlockPos candle : new BlockPos[] {head.west(2), head.east(2), head.south(2).west(2), head.south(2).east(2), head.north()}) {
            level.setBlockAndUpdate(candle, Blocks.DYED_CANDLE.red().defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        }
    }

    private static void clearStage(ServerLevel level) {
        int g = Showcase.ground;
        AABB all = new AABB(X - 40, g - 6, Z - 30, X + 50, g + 30, Z + 40);
        for (Entity e : level.getEntitiesOfClass(Entity.class, all, e -> e.entityTags().contains(STAGE_TAG))) {
            e.discard();
        }
    }

    private static <T extends Mob> T creature(ServerLevel level, EntityType<T> type, double x, double y, double z, float yaw, Consumer<T> setup) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            throw new IllegalStateException("Wesen lässt sich nicht erzeugen: " + type);
        }
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.addTag(STAGE_TAG);
        mob.snapTo(x, y, z, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        level.addFreshEntity(mob);
        setup.accept(mob);
        return mob;
    }

    private static void arrive(Deque<Step> steps, double x, double dy, double z, double tx, double tdy, double tz) {
        steps.add(look(x, dy, z, tx, tdy, tz));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(30));
    }

    /** Kamera mit den Füßen bei (x, ground + dy, z), Blick auf (tx, ground + tdy, tz). */
    private static Step look(double x, double dy, double z, double tx, double tdy, double tz) {
        return Step.once(minecraft -> {
            int g = Showcase.ground;
            double lx = tx - x;
            double ly = tdy - (dy + 1.62);
            double lz = tz - z;
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, g + dy, z, yaw, pitch));
        });
    }

    @SuppressWarnings("unused")
    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0f;
    }
}
