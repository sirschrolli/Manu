package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.fortune.TarotScreen;
import io.github.sirschrolli.kingdomsatwar.fortune.FortuneTellerEntity;
import io.github.sirschrolli.kingdomsatwar.fortune.Tarot;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCard;
import io.github.sirschrolli.kingdomsatwar.network.OpenTarotPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Fortune;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.FortuneTent;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code fortune}, seit 3.6.1): das Wahrsagerzelt auf einer Wiese (von außen, am späten Nachmittag), drinnen die
 * Wahrsagerin hinter ihrer Kristallkugel, die Kugel aus der Nähe, die Wahrsagerin mit einer gezogenen Karte, ihre drei Gestalten vor
 * dem Zelt; dazu das Tuch mit den drei verdeckten Karten, zwei aufgedeckte Karten (ein Segen, ein Fluch) und das Inventar mit allen
 * zwölf Karten und dem Tooltip einer Karte.
 */
final class FortuneShowcase {
    /** Die Mitte des Zelts (der erste freie Block über dem Boden). */
    private static final BlockPos C = new BlockPos(-26800, 120, 18800);

    private FortuneShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile int teller = -1;
        volatile SitePiece piece;
        final List<Integer> extras = new ArrayList<>();
    }

    static void fortune(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "gamerule advance_time false",
                "gamerule advance_weather false", "difficulty peaceful", "time set 9500", "weather clear", "gamemode spectator", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (C.getX() + 2000) + " " + (C.getY() + 10) + " " + C.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.command("tp @s " + C.getX() + " " + (C.getY() + 4) + " " + (C.getZ() + 14) + " 180 10"));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Wahrsagerin: Bauen fehlgeschlagen", e);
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
        steps.add(Step.waitTicks(60));
        steps.add((minecraft, ticks) -> {
            if (stage.teller < 0 && ticks % 10 == 0) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> find(server.overworld(), stage));
            }
            return stage.teller >= 0 || ticks > 600;
        });

        // ---- das Zelt von außen: schräg von vorn, der Weg, die Laternen, die Blumen
        if (Step.wanted("wahr_zelt")) {
            steps.add(Step.server(level -> tp(level, stage, local(stage, 7.5, 4.2, 13.0), local(stage, 0.0, 3.0, 0.0))));
            settle(steps, "wahr_zelt", 40);
        }
        // ---- drinnen: durch den Eingang auf den Tisch, dahinter die Wahrsagerin
        if (Step.wanted("wahr_innen")) {
            steps.add(Step.server(level -> tp(level, stage, local(stage, 0.6, 2.05, 3.4), local(stage, 0.0, 1.35, -1.0))));
            settle(steps, "wahr_innen", 40);
        }
        // ---- die Kristallkugel aus der Nähe, zwischen Kerzen und Amethyst
        if (Step.wanted("wahr_kugel")) {
            steps.add(Step.server(level -> tp(level, stage, local(stage, 0.75, 1.85, 1.45), local(stage, 0.0, 1.45, 0.0))));
            settle(steps, "wahr_kugel", 30);
        }
        // ---- nach einer Lesung: sie hält die gezogene Karte hoch
        if (Step.wanted("wahr_hand")) {
            steps.add(Step.server(level -> {
                if (level.getEntity(stage.teller) instanceof FortuneTellerEntity teller) {
                    teller.reading(self(level, stage), TarotCard.SUN);
                }
                tp(level, stage, local(stage, -1.1, 2.05, 1.9), local(stage, 0.0, 1.75, -1.0));
            }));
            settle(steps, "wahr_hand", 22);
        }
        // ---- ihre drei Gestalten vor dem Zelt
        if (Step.wanted("wahr_gestalten")) {
            steps.add(Step.server(level -> trio(level, stage)));
            steps.add(Step.server(level -> tp(level, stage, local(stage, 0.0, 2.1, 13.2), local(stage, 0.0, 1.5, 8.0))));
            settle(steps, "wahr_gestalten", 30);
            steps.add(Step.server(level -> {
                for (int id : stage.extras) {
                    if (level.getEntity(id) instanceof Entity e) {
                        e.discard();
                    }
                }
            }));
        }
        // ---- die Fenster: das Tuch mit den Karten, zwei aufgedeckte, das Inventar
        if (Step.wanted("wahr_karten")) {
            windows(steps, stage);
        }
        steps.add(Step.quit());
    }

    private static void windows(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            player.removeAllEffects();
            player.getInventory().clearContent();
            int slot = 9;
            for (TarotCard card : TarotCard.values()) {
                player.getInventory().setItem(slot++, new ItemStack(Fortune.card(card).get()));
            }
            player.getInventory().setItem(0, new ItemStack(Fortune.CRYSTAL_BALL.get()));
            player.getInventory().setItem(1, new ItemStack(io.github.sirschrolli.kingdomsatwar.economy.Coin.SILVER.item(), 6));
            player.getInventory().setSelectedSlot(2);
            Vec3 feet = local(stage, 0.0, 0.0, 2.3);
            player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), yawTo(feet, local(stage, 0.0, 1.5, -1.0)), 8.0f, true);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        // das Tuch: drei verdeckte Karten, die mittlere unter der Maus
        steps.add(Step.screen(minecraft -> new TarotScreen(new OpenTarotPayload(stage.teller, Tarot.PRICE))));
        steps.add(Step.waitTicks(20));
        hover(steps, 0, -112 + 42 + 50);
        steps.add(clearHud());
        steps.add(Step.screenshot("wahr_karten"));
        // aufgedeckt: der Stern (ein Segen)
        steps.add(Step.screen(minecraft -> new TarotScreen(new OpenTarotPayload(stage.teller, Tarot.PRICE))));
        steps.add(Step.waitTicks(16));
        hover(steps, 200, 0);
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TarotScreen screen) {
                screen.reveal(1, TarotCard.STAR);
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.screenshot("wahr_stern"));
        // aufgedeckt: der Turm (ein Fluch), links gezogen
        steps.add(Step.screen(minecraft -> new TarotScreen(new OpenTarotPayload(stage.teller, Tarot.PRICE))));
        steps.add(Step.waitTicks(16));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TarotScreen screen) {
                screen.reveal(0, TarotCard.TOWER);
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.screenshot("wahr_turm"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(5));
        // das Inventar: alle zwölf Karten, der Tooltip des Sterns
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        hover(steps, -88 + 8 + 5 * 18 + 8, -83 + 84 + 8);
        steps.add(clearHud());
        steps.add(Step.screenshot("wahr_inventar"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.hud(false));
    }

    // =====================================================================================
    // Das Zelt
    // =====================================================================================

    private static void build(ServerLevel level, Stage stage) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(C).inflate(24.0), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        // eine ebene Wiese: Gras über Erde, darüber Luft; ringsum ein paar Bäume als Rahmen
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -22; dx <= 22; dx++) {
            for (int dz = -22; dz <= 22; dz++) {
                for (int dy = -5; dy <= 16; dy++) {
                    pos.set(C.getX() + dx, C.getY() + dy, C.getZ() + dz);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int[] t : new int[][] {{-12, -9}, {13, -7}, {-15, 4}, {16, 6}, {-9, -15}, {9, -16}}) {
            tree(level, C.offset(t[0], 0, t[1]), (t[0] + t[1]) % 2 == 0);
        }
        SitePiece piece = FortuneTent.piece(C, 0L);
        stage.piece = piece;
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(C), C);
    }

    /** Die Wahrsagerin des Zelts (eben erschienene Wesen findet man erst nach ein paar Takten): Madame Zora. */
    private static void find(ServerLevel level, Stage stage) {
        for (FortuneTellerEntity teller : level.getEntitiesOfClass(FortuneTellerEntity.class, new AABB(C).inflate(10.0), Entity::isAlive)) {
            if (!stage.extras.contains(teller.getId())) {
                teller.setLook(0);
                stage.teller = teller.getId();
            }
        }
    }

    /** Eine Eiche oder Birke: Stamm und eine runde Krone. */
    private static void tree(ServerLevel level, BlockPos base, boolean birch) {
        Block log = birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG;
        Block leaves = birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES;
        int h = birch ? 6 : 5;
        for (int y = 0; y < h; y++) {
            level.setBlock(base.above(y), log.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = h - 2; y <= h + 1; y++) {
                    double d = Math.sqrt(x * x + z * z + (y - h + 0.5) * (y - h + 0.5));
                    BlockPos p = base.offset(x, y, z);
                    if (d < 2.6 && level.getBlockState(p).isAir()) {
                        level.setBlock(p, leaves.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true),
                                Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Die drei Gestalten nebeneinander vor dem Zelt. */
    private static void trio(ServerLevel level, Stage stage) {
        for (int i = 0; i < 3; i++) {
            FortuneTellerEntity teller = Fortune.FORTUNE_TELLER.get().create(level, EntitySpawnReason.COMMAND);
            if (teller == null) {
                continue;
            }
            Vec3 at = local(stage, -1.6 + i * 1.6, 0.0, 9.0);
            float yaw = yawTo(at, local(stage, 0.0, 0.0, 14.0));
            teller.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            teller.setYHeadRot(yaw);
            teller.setYBodyRot(yaw);
            teller.setNoAi(true);
            teller.setLook(i);
            teller.setPersistenceRequired();
            level.addFreshEntity(teller);
            stage.extras.add(teller.getId());
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Punkt in den Koordinaten des Zelts (gedreht wie das Zelt), Mitte des Blocks. */
    private static Vec3 local(Stage stage, double x, double y, double z) {
        SitePiece piece = stage.piece;
        net.minecraft.world.level.block.Rotation rot = piece == null ? net.minecraft.world.level.block.Rotation.NONE : piece.rotation();
        double rx = x;
        double rz = z;
        switch (rot) {
            case CLOCKWISE_90 -> {
                rx = -z;
                rz = x;
            }
            case CLOCKWISE_180 -> {
                rx = -x;
                rz = -z;
            }
            case COUNTERCLOCKWISE_90 -> {
                rx = z;
                rz = -x;
            }
            default -> { }
        }
        return new Vec3(C.getX() + rx + 0.5, C.getY() + y, C.getZ() + rz + 0.5);
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) (-Math.atan2(to.x - from.x, to.z - from.z) * 180.0 / Math.PI);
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

    /** Die Kamera (Zuschauer) an {@code eye}, Blick auf {@code target}. */
    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = self(level, stage);
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Die Maus auf eine Stelle im Fenster (GUI-Punkte von der Mitte), ein paar Mal, damit es sicher ankommt. */
    private static void hover(Deque<Step> steps, int fromCenterX, int fromCenterY) {
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> {
                double scale = minecraft.getWindow().getGuiScale();
                double x = (minecraft.getWindow().getGuiScaledWidth() / 2.0 + fromCenterX) * scale;
                double y = (minecraft.getWindow().getGuiScaledHeight() / 2.0 + fromCenterY) * scale;
                try {
                    for (String name : new String[] {"xpos", "ypos"}) {
                        java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                        field.setAccessible(true);
                        field.setDouble(minecraft.mouseHandler, name.equals("xpos") ? x : y);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        steps.add(Step.waitTicks(4));
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static Step sync(java.util.function.Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Wahrsagerin: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
