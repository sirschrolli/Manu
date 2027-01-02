package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.sky.Eclipse;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code finsternis}, seit 3.7.0): eine Wiese in einer Mulde, Bäume am Rand, ein Beet Augenblüten, ein Bett. Am Morgen raunen
 * die Sterndeuter; der Blick nach Osten zur Sonne – erst eine Sichel, dann der Diamantring, dann die schwarze Sonne mit der Korona und
 * Sternen; der Titel; Untote, die mitten am Tag nicht brennen; die Augenblüten öffnen sich; im Bett findet niemand Schlaf; und wenn die
 * Sonne wiederkommt, brennen die Untoten.
 */
final class EclipseShowcase {
    /** Die Mitte der Wiese (der erste freie Block über dem Boden). */
    private static final BlockPos C = new BlockPos(-28700, 120, 20700);
    /** Der Tag der Finsternis (sie wird herbeigerufen). */
    private static final long DAY = 3L;
    private static final BlockPos BED = C.offset(-5, 0, -6);
    private static final BlockPos BLOSSOMS = C.offset(5, 0, -4);

    private EclipseShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        final List<Integer> extras = new ArrayList<>();
    }

    static void eclipse(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "gamerule advance_time false",
                "gamerule advance_weather false", "difficulty normal", "time set " + at(500L), "weather clear", "gamemode spectator",
                "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (C.getX() + 2000) + " " + (C.getY() + 10) + " " + C.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.command("tp @s " + C.getX() + " " + (C.getY() + 4) + " " + C.getZ() + " -90 -20"));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Finsternis: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (C.getX() - 24) >> 4; cx <= (C.getX() + 24) >> 4; cx++) {
                for (int cz = (C.getZ() - 24) >> 4; cz <= (C.getZ() + 24) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.until(() -> stage.lit, 8000));
        // der Morgen (was der Tag sonst bringt, ist schon verkündet) – dann kommt sie: herbeigerufen
        steps.add(Step.command("time set " + at(1000L)));
        steps.add(Step.waitTicks(60));
        if (Step.wanted("finsternis_warnung")) {
            // ---- die Sterndeuter raunen es (die Meldung im Gespräch), die Sonne steht noch tief im Osten
            steps.add(Step.once(minecraft -> minecraft.options.chatVisibility().set(ChatVisiblity.FULL)));
            steps.add(Step.hud(true));
            steps.add(Step.server(level -> look(level, stage, eye(0.0, 1.62, 0.0), -80.0f, -18.0f)));
            steps.add(Step.waitTicks(20));
            steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
            steps.add(Step.server(level -> Eclipse.force(level, true)));
            steps.add(Step.waitTicks(50));
            steps.add(Step.waitForChunks(800));
            steps.add(clearToasts());
            steps.add(Step.screenshot("finsternis_warnung"));
            steps.add(Step.once(minecraft -> minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN)));
            steps.add(Step.hud(false));
        } else {
            steps.add(Step.server(level -> Eclipse.force(level, true)));
            steps.add(Step.waitTicks(40));
        }

        // ---- der Blick nach Osten zur Sonne: Sichel, Diamantring, die schwarze Sonne mit der Korona
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(85)));
        steps.add(Step.server(level -> look(level, stage, eye(0.0, 0.4, 0.0), -90.0f, -45.0f)));
        sky(steps, "finsternis_sichel", 4100L);
        sky(steps, "finsternis_ring", 4310L);
        // der Titel, wenn sie ganz verdeckt ist
        if (Step.wanted("finsternis_titel")) {
            steps.add(Step.hud(true));
            steps.add(Step.command("time set " + at(4401L)));
            steps.add(Step.waitTicks(45));
            steps.add(clearToasts());
            steps.add(Step.screenshot("finsternis_titel"));
            steps.add(Step.hud(false));
        }
        sky(steps, "finsternis_total", 5000L);
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            minecraft.gui.hud.clearTitles();
        }));

        // ---- die Augenblüten öffnen sich (schneller Zufallstakt, damit sie es in ein paar Sekunden tun)
        if (Step.wanted("finsternis_augen")) {
            steps.add(Step.command("gamerule random_tick_speed 600"));
            steps.add(Step.server(level -> look(level, stage, Vec3.atBottomCenterOf(BLOSSOMS).add(-3.6, 1.5, 2.6),
                    yawTo(Vec3.atBottomCenterOf(BLOSSOMS).add(-3.6, 1.5, 2.6), Vec3.atBottomCenterOf(BLOSSOMS)), 22.0f)));
            steps.add(Step.waitTicks(80));
            steps.add(Step.command("gamerule random_tick_speed 3"));
            settle(steps, "finsternis_augen", 10);
        }

        // ---- im Bett findet niemand Schlaf
        if (Step.wanted("finsternis_schlaf")) {
            steps.add(sync(level -> {
                ServerPlayer player = self(level, stage);
                player.setGameMode(GameType.SURVIVAL);
                player.getAbilities().invulnerable = true;
                player.onUpdateAbilities();
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                player.getInventory().setItem(1, new ItemStack(Items.TORCH, 16));
                player.getInventory().setItem(2, new ItemStack(Items.BREAD, 5));
                Vec3 feet = Vec3.atBottomCenterOf(BED).add(1.6, 0.0, 1.6);
                player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), yawTo(feet, Vec3.atCenterOf(BED)), 35.0f, true);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
            }));
            steps.add(Step.waitTicks(30));
            steps.add(clearHud());
            steps.add(sync(level -> {
                ServerPlayer player = self(level, stage);
                BlockState bed = level.getBlockState(BED);
                bed.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(BED), Direction.UP, BED, false));
            }));
            steps.add(Step.waitTicks(4));
            // („Wiedereinstiegspunkt gesetzt“ im Gespräch muss nicht ins Bild)
            steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot("finsternis_schlaf"));
            steps.add(Step.hud(false));
            steps.add(Step.once(minecraft -> {
                minecraft.options.guiScale().set(0);
                minecraft.resizeGui();
            }));
            steps.add(Step.command("gamemode spectator"));
        }

        // ---- Untote mitten am Tag – sie brennen nicht
        if (Step.wanted("finsternis_monster") || Step.wanted("finsternis_danach")) {
            steps.add(sync(level -> {
                undead(level, stage, EntityTypes.ZOMBIE, C.offset(-1, 0, 6), 170.0f);
                undead(level, stage, EntityTypes.SKELETON, C.offset(2, 0, 7), 200.0f);
                undead(level, stage, EntityTypes.ZOMBIE, C.offset(0, 0, 9), 185.0f);
                look(level, stage, eye(0.4, 1.3, 1.2), 3.0f, -14.0f);
            }));
            settle(steps, "finsternis_monster", 30);
            // die Sonne kehrt zurück: jetzt brennen sie
            steps.add(Step.command("time set " + at(6500L)));
            steps.add(Step.waitTicks(80));
            steps.add(clearHud());
            steps.add(Step.screenshot("finsternis_danach"));
        }
        steps.add(Step.quit());
    }

    /** Ein Bild des Himmels zu dieser Tageszeit. */
    private static void sky(Deque<Step> steps, String name, long time) {
        if (Step.wanted(name)) {
            steps.add(Step.command("time set " + at(time)));
            settle(steps, name, 30);
        }
    }

    /** Die Uhrzeit {@code time} am Tag der Finsternis. */
    private static long at(long time) {
        return DAY * 24000L + time;
    }

    private static Vec3 eye(double x, double y, double z) {
        return Vec3.atBottomCenterOf(C).add(x, y, z);
    }

    // =====================================================================================
    // Die Wiese
    // =====================================================================================

    private static void build(ServerLevel level) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(C).inflate(28.0), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -24; dx <= 24; dx++) {
            for (int dz = -24; dz <= 24; dz++) {
                int rise = (int) Math.floor(Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - 13.0) / 4.0);
                for (int dy = -5; dy <= 30; dy++) {
                    pos.set(C.getX() + dx, C.getY() + dy, C.getZ() + dz);
                    level.setBlock(pos, dy >= rise ? Blocks.AIR.defaultBlockState() : dy == rise - 1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // Bäume am Rand (Eichen und Birken), im Osten nur niedrige, damit die Sonne frei steht
        int[][] trees = {{-12, 6}, {-9, 12}, {3, 14}, {-14, -5}, {-6, -13}, {6, -14}, {14, 9}, {16, -8}};
        for (int i = 0; i < trees.length; i++) {
            int[] t = trees[i];
            int rise = (int) Math.floor(Math.max(0.0, Math.sqrt(t[0] * t[0] + t[1] * t[1]) - 13.0) / 4.0);
            tree(level, C.offset(t[0], rise, t[1]), i % 3 == 0 ? Blocks.BIRCH_LOG : Blocks.OAK_LOG,
                    i % 3 == 0 ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES, 5 + i % 2);
        }
        // ein Beet Augenblüten (bei Tag geschlossen) auf blassem Moos
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(BLOSSOMS.offset(dx, -1, dz), Blocks.PALE_MOSS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                if ((dx + dz) % 2 == 0) {
                    level.setBlock(BLOSSOMS.offset(dx, 0, dz), Blocks.CLOSED_EYEBLOSSOM.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // ein Bett unter freiem Himmel, daneben eine Truhe
        BlockState foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
                .setValue(BedBlock.PART, BedPart.FOOT);
        level.setBlock(BED, foot, Block.UPDATE_CLIENTS);
        level.setBlock(BED.north(), foot.setValue(BedBlock.PART, BedPart.HEAD), Block.UPDATE_CLIENTS);
        level.setBlock(BED.west(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void tree(ServerLevel level, BlockPos base, Block log, Block leaves, int height) {
        for (int y = 0; y < height; y++) {
            level.setBlock(base.above(y), log.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = height - 2; y <= height + 1; y++) {
                    double d = Math.sqrt(x * x + z * z + (y - height + 0.5) * (y - height + 0.5));
                    BlockPos p = base.offset(x, y, z);
                    if (d < 2.6 && level.getBlockState(p).isAir()) {
                        level.setBlock(p, leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Ein Untoter, der still steht (ohne Verstand, aber er brennt, wenn die Sonne ihn trifft). */
    private static void undead(ServerLevel level, Stage stage, EntityType<? extends Mob> type, BlockPos at, float yaw) {
        Mob mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            return;
        }
        mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0f);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        if (type == EntityTypes.SKELETON) {
            mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        }
        level.addFreshEntity(mob);
        stage.extras.add(mob.getId());
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Nur die Meldungen am Rand fort (Titel, Gespräch und der Text über der Schnellleiste bleiben). */
    private static Step clearToasts() {
        return Step.once(minecraft -> minecraft.gui.toastManager().clear());
    }

    private static Step sync(Consumer<ServerLevel> action) {
        AtomicBoolean queued = new AtomicBoolean();
        AtomicBoolean done = new AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Finsternis: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.waitTicks(10));
        steps.add(clearHud());
        steps.add(Step.screenshot(name));
    }

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) (-Math.atan2(to.x - from.x, to.z - from.z) * 180.0 / Math.PI);
    }

    /** Die Kamera (Zuschauer) mit dem Auge an {@code eye}, in diese Richtung. */
    private static void look(ServerLevel level, Stage stage, Vec3 eye, float yaw, float pitch) {
        ServerPlayer player = self(level, stage);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }
}
