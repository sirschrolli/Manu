package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.sky.StarChartScreen;
import io.github.sirschrolli.kingdomsatwar.registry.Starlore;
import io.github.sirschrolli.kingdomsatwar.sky.Constellation;
import io.github.sirschrolli.kingdomsatwar.sky.Stargazing;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Vorführung ({@code sternbilder}, seit 3.6.4, für 3.7.3 erneuert): eine Wiese in einer mondlosen Nacht, zwei Laternen; der weite Himmel
 * mit den zwei Sternbildern dieser Nacht (Fuchs und Amboss), der Blick durchs Fernrohr auf den Wal (der Faden füllt sich), der Augenblick,
 * in dem er gefunden ist und segnet; drei der neuen durchs Fernrohr zu ihrer Stunde (Einhorn am Abend, Harfe in der Nacht, Fuchs am
 * Morgen); die Sternkarte mit allen achtzehn (die dieser Nacht mit goldenem Stern, ein bekanntes und ein unbekanntes unter der Maus); eine
 * Nacht ohne Sternbild im Fernrohr; das Rezept, und die Karte in der Hand – aus eigener Sicht und von vorn.
 */
final class StargazingShowcase {
    /** Die Mitte der Wiese (der erste freie Block über dem Boden). */
    private static final BlockPos C = new BlockPos(-27700, 120, 19700);
    /** Kurz nach eins in der vierten Nacht – Neumond, nur die Sterne; der Wal steht genau im Zenit. */
    private static final long MIDNIGHT = 4L * 24000L + 19123L;

    private StargazingShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
    }

    static void stargazing(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "gamerule advance_time false",
                "gamerule advance_weather false", "difficulty peaceful", "time set " + MIDNIGHT, "weather clear", "gamemode spectator",
                "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (C.getX() + 2000) + " " + (C.getY() + 10) + " " + C.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.command("tp @s " + C.getX() + " " + (C.getY() + 4) + " " + C.getZ() + " 0 10"));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Sternbilder: Bauen fehlgeschlagen", e);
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
        // was er schon kennt: Schiff, Krone, Bär, Eule, Bogen und drei der neuen (Rabe, Feder, Schwan)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            int found = 0;
            for (Constellation c : new Constellation[] {Constellation.SHIP, Constellation.CROWN, Constellation.BEAR, Constellation.OWL,
                    Constellation.BOW, Constellation.RAVEN, Constellation.FEATHER, Constellation.SWAN}) {
                found |= c.bit();
            }
            player.setData(Starlore.STARGAZER, new Stargazing.Stargazer(found, -1L, -1));
            Achievements.grant(player, "adventure/constellation");
            player.removeAllEffects();
            // heute Nacht am Himmel: der Amboss und der Fuchs (beide tief im Süden, der Mond steht im Westen)
            Stargazing.force(level, Constellation.ANVIL.bit() | Constellation.FOX.bit());
        }));
        steps.add(Step.waitTicks(120));

        // ---- der weite Himmel: vom Gras aus nach Süden – heute Nacht nur zwei Sternbilder: links der Fuchs, rechts der Amboss
        if (Step.wanted("sternbilder_himmel")) {
            steps.add(Step.once(minecraft -> minecraft.options.fov().set(80)));
            steps.add(Step.server(level -> look(level, stage, new Vec3(C.getX() + 0.5, C.getY() + 0.35, C.getZ() + 0.5), -13.0f, -38.0f)));
            settle(steps, "sternbilder_himmel", 60);
            steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        }

        // ---- durchs Fernrohr: der Wal (noch unbekannt, genau im Zenit) – der Faden füllt sich; dann ist er gefunden und segnet
        if (Step.wanted("sternbilder_fernrohr") || Step.wanted("sternbilder_gefunden")) {
            steps.add(sync(level -> {
                Stargazing.force(level, Constellation.WHALE.bit() | Constellation.ANVIL.bit());
                ServerPlayer player = equip(level, stage);
                aim(level, player, Constellation.WHALE);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
            }));
            steps.add(Step.waitTicks(30));
            steps.add(Step.waitForChunks(800));
            steps.add(clearHud());
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
            steps.add(Step.waitTicks(22));
            steps.add(clearToasts());
            steps.add(Step.screenshot("sternbilder_fernrohr"));
            steps.add(Step.waitTicks(30));
            steps.add(clearToasts());
            steps.add(Step.screenshot("sternbilder_gefunden"));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
            steps.add(Step.waitTicks(20));
        }

        // ---- drei der neuen durchs Fernrohr, jedes zu seiner Stunde: das Einhorn am Abend, die Harfe in der Nacht, der Fuchs am Morgen
        // (die Zeiten: wann jedes am höchsten steht – der Sternenwinkel läuft nachts schneller als die Uhr)
        for (Object[] shot : new Object[][] {{"sternbilder_einhorn", Constellation.UNICORN, 14588L},
                {"sternbilder_harfe", Constellation.HARP, 20485L}, {"sternbilder_fuchs", Constellation.FOX, 21647L}}) {
            String name = (String) shot[0];
            Constellation target = (Constellation) shot[1];
            long time = 4L * 24000L + (Long) shot[2];
            if (!Step.wanted(name)) {
                continue;
            }
            steps.add(Step.command("time set " + time));
            steps.add(Step.waitTicks(5));
            steps.add(sync(level -> {
                Stargazing.force(level, target.bit());
                ServerPlayer player = equip(level, stage);
                aim(level, player, target);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
            }));
            // es blendet am Himmel ein
            steps.add(Step.waitTicks(60));
            steps.add(clearHud());
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
            steps.add(Step.waitTicks(26));
            // (auch den Titel eines Reichs fort, das sich nach dem Sprung meldet)
            steps.add(clearHud());
            steps.add(Step.screenshot(name));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
            steps.add(Step.waitTicks(10));
        }
        steps.add(Step.command("time set " + MIDNIGHT));

        // ---- die Sternkarte: heute Nacht Wal (gefunden, er segnet) und Harfe (noch unbekannt) – erst der Wal unter der Maus, dann die Harfe
        if (Step.wanted("sternbilder_karte") || Step.wanted("sternbilder_unbekannt")) {
            steps.add(sync(level -> {
                Stargazing.force(level, Constellation.WHALE.bit() | Constellation.HARP.bit());
                ServerPlayer player = equip(level, stage);
                // falls das Fernrohr nicht dran war: der Wal gefunden, sein Segen heute Nacht
                Stargazing.Stargazer gazer = player.getData(Starlore.STARGAZER);
                if (!gazer.has(Constellation.WHALE)) {
                    Stargazing.find(player, Constellation.WHALE);
                }
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screen(minecraft -> new StarChartScreen()));
            steps.add(Step.waitTicks(30));
            hover(steps, Constellation.WHALE);
            steps.add(clearHud());
            steps.add(Step.screenshot("sternbilder_karte"));
            hover(steps, Constellation.HARP);
            steps.add(clearHud());
            steps.add(Step.screenshot("sternbilder_unbekannt"));
            steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
            steps.add(Step.waitTicks(5));
        }

        // ---- eine Nacht ohne Sternbild: das Fernrohr sucht den Himmel ab und sagt es nach einer Weile leise
        if (Step.wanted("sternbilder_leer")) {
            steps.add(sync(level -> {
                Stargazing.force(level, 0);
                ServerPlayer player = equip(level, stage);
                Vec3 feet = Vec3.atBottomCenterOf(C);
                player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), 25.0f, -58.0f, true);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
            }));
            steps.add(Step.waitTicks(60));
            steps.add(clearHud());
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
            steps.add(Step.waitTicks(95));
            steps.add(clearToasts());
            steps.add(Step.screenshot("sternbilder_leer"));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
            steps.add(Step.waitTicks(10));
        }

        // ---- das Rezept: Papier, leuchtende Tinte, Amethyst
        if (Step.wanted("sternbilder_rezept")) {
            steps.add(sync(level -> equip(level, stage)));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
            }));
            steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
            steps.add(Step.waitTicks(5));
            steps.add(sync(level -> {
                InventoryMenu menu = self(level, stage).inventoryMenu;
                menu.getSlot(1).set(new ItemStack(Items.PAPER));
                menu.getSlot(2).set(new ItemStack(Items.GLOW_INK_SAC));
                menu.getSlot(3).set(new ItemStack(Items.AMETHYST_SHARD));
                menu.getSlot(4).set(new ItemStack(Items.PAPER));
                menu.broadcastChanges();
            }));
            hover(steps, -88 + 154 + 8, -83 + 28 + 8);
            steps.add(clearHud());
            steps.add(Step.screenshot("sternbilder_rezept"));
            steps.add(sync(level -> {
                InventoryMenu menu = self(level, stage).inventoryMenu;
                for (int slot = 1; slot <= 4; slot++) {
                    menu.getSlot(slot).set(ItemStack.EMPTY);
                }
                menu.broadcastChanges();
            }));
            steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
            steps.add(Step.waitTicks(5));
        }

        // ---- die Karte in der Hand: bei den Laternen, aus eigener Sicht (vor ihm der Himmel im Süden) und von vorn (hinter ihm der Himmel)
        if (Step.wanted("sternbilder_hand")) {
            steps.add(sync(level -> {
                ServerPlayer player = equip(level, stage);
                Vec3 feet = Vec3.atBottomCenterOf(C);
                player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), 0.0f, -25.0f, true);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                // das gewählte Fach bestimmt der Client
                minecraft.player.getInventory().setSelectedSlot(1);
                ShowcaseRunner.hideHand = false;
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
            }));
            steps.add(Step.waitTicks(30));
            steps.add(clearHud());
            steps.add(Step.screenshot("sternbilder_hand"));
            steps.add(Step.hud(false));
            steps.add(sync(level -> {
                ServerPlayer player = self(level, stage);
                Vec3 feet = Vec3.atBottomCenterOf(C);
                player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), 160.0f, 14.0f, true);
            }));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(30));
            // den Kopf (und mit ihm die Kamera) 40° nach rechts gedreht, der Leib bleibt: so sieht man ihn halb von der Seite und die
            // Karte in seiner Hand von vorn (flache Gegenstände hält man mit der Fläche zur Seite)
            steps.add(Step.once(minecraft -> {
                var player = minecraft.player;
                player.setYRot(200.0f);
                player.yRotO = 200.0f;
                player.setYHeadRot(200.0f);
                player.yHeadRotO = 200.0f;
                player.yBodyRot = 160.0f;
                player.yBodyRotO = 160.0f;
            }));
            steps.add(Step.waitTicks(10));
            steps.add(clearHud());
            steps.add(Step.screenshot("sternbilder_dritte"));
            steps.add(Step.once(minecraft -> {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                ShowcaseRunner.hideHand = true;
                minecraft.options.guiScale().set(0);
                minecraft.resizeGui();
            }));
        }
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Die Wiese, das Feuer
    // =====================================================================================

    private static void build(ServerLevel level) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(C).inflate(28.0), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -24; dx <= 24; dx++) {
            for (int dz = -24; dz <= 24; dz++) {
                // eine leichte Mulde: zum Rand hin steigt die Wiese ein wenig an
                int rise = (int) Math.floor(Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - 13.0) / 4.0);
                for (int dy = -5; dy <= 30; dy++) {
                    pos.set(C.getX() + dx, C.getY() + dy, C.getZ() + dz);
                    level.setBlock(pos, dy >= rise ? Blocks.AIR.defaultBlockState() : dy == rise - 1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                if (rise == 0 && (dx * 7 + dz * 13) % 5 == 0 && Math.abs(dx) + Math.abs(dz) > 3) {
                    level.setBlock(C.offset(dx, 0, dz), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // Bäume am Rand der Mulde (ihre Silhouetten unten im Himmelsbild)
        for (int[] t : new int[][] {{-6, 11}, {5, 12}, {13, 4}, {-12, 3}, {10, -9}, {-9, -10}, {1, 14}, {15, 10}}) {
            BlockPos base = C.offset(t[0], 0, t[1]);
            int rise = (int) Math.floor(Math.max(0.0, Math.sqrt(t[0] * t[0] + t[1] * t[1]) - 13.0) / 4.0);
            tree(level, base.above(rise), 5 + Math.floorMod(t[0] + t[1], 3));
        }
        // ein Baumstamm als Bank mit einer Laterne, eine Laterne auf einem Pfosten (kein Lagerfeuer – sein Rauch stünde im Himmel)
        for (int z = -2; z <= 0; z++) {
            level.setBlock(C.offset(-4, 0, z), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z),
                    Block.UPDATE_CLIENTS);
        }
        level.setBlock(C.offset(-4, 1, -2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(C.offset(2, 0, -2), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(C.offset(2, 1, -2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        // kein hohes Gras gleich vor der Kamera
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (level.getBlockState(C.offset(dx, 0, dz)).is(Blocks.SHORT_GRASS)) {
                    level.setBlock(C.offset(dx, 0, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void tree(ServerLevel level, BlockPos base, int height) {
        for (int y = 0; y < height; y++) {
            level.setBlock(base.above(y), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // eine Fichte: Ringe aus Nadeln, nach oben schmaler
        for (int y = 2; y <= height + 1; y++) {
            int r = y >= height ? 0 : Math.max(1, (height - y + 2) / 2);
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.abs(x) + Math.abs(z) > r + (r > 1 ? 1 : 0)) {
                        continue;
                    }
                    BlockPos p = base.offset(x, y, z);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Was er bei sich hat: Fernrohr, Sternkarte, Fackeln, Brot, eine Laterne (im Überlebensmodus, unverwundbar). */
    private static ServerPlayer equip(ServerLevel level, Stage stage) {
        ServerPlayer player = self(level, stage);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().flying = false;
        player.getAbilities().invulnerable = true;
        player.onUpdateAbilities();
        var inv = player.getInventory();
        inv.clearContent();
        inv.setItem(0, new ItemStack(Items.SPYGLASS));
        inv.setItem(1, new ItemStack(Starlore.STAR_CHART.get()));
        inv.setItem(2, new ItemStack(Items.TORCH, 16));
        inv.setItem(3, new ItemStack(Items.BREAD, 6));
        inv.setItem(4, new ItemStack(Items.LANTERN, 2));
        inv.setItem(9, new ItemStack(Items.PAPER, 5));
        inv.setItem(10, new ItemStack(Items.GLOW_INK_SAC, 2));
        inv.setItem(11, new ItemStack(Items.AMETHYST_SHARD, 7));
        inv.setSelectedSlot(0);
        if (player.distanceToSqr(Vec3.atBottomCenterOf(C)) > 1.0) {
            Vec3 feet = Vec3.atBottomCenterOf(C);
            player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), 0.0f, 0.0f, true);
        }
        return player;
    }

    /** Er richtet den Blick genau auf die Mitte dieses Sternbilds (steht es im Zenit: nach Süden gewandt, so steht es aufrecht). */
    private static void aim(ServerLevel level, ServerPlayer player, Constellation constellation) {
        Vector3f d = Stargazing.direction(constellation, Stargazing.starAngle(level, player.getEyePosition()));
        boolean zenith = d.y > 0.9995f;
        float yaw = zenith ? 0.0f : (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = zenith ? -90.0f : (float) -Math.toDegrees(Math.asin(d.y));
        Vec3 feet = Vec3.atBottomCenterOf(C);
        player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), yaw, pitch, true);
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

    /** Nur die Meldungen am Rand fort (der Text über der Schnellleiste bleibt). */
    private static Step clearToasts() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.getChat().clearMessages(false);
        });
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Sternbilder: Schritt fehlgeschlagen", e);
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

    /** Die Kamera (Zuschauer) mit dem Auge an {@code eye}, in diese Richtung. */
    private static void look(ServerLevel level, Stage stage, Vec3 eye, float yaw, float pitch) {
        ServerPlayer player = self(level, stage);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Die Maus auf eine Stelle im Fenster (GUI-Punkte von der Mitte), ein paar Mal, damit es sicher ankommt. */
    private static void hover(Deque<Step> steps, int fromCenterX, int fromCenterY) {
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> mouse(minecraft, minecraft.getWindow().getGuiScaledWidth() / 2.0 + fromCenterX,
                    minecraft.getWindow().getGuiScaledHeight() / 2.0 + fromCenterY)));
        }
        steps.add(Step.waitTicks(4));
    }

    /** Die Maus auf ein Sternbild der offenen Sternkarte, ein paar Mal, damit es sicher ankommt. */
    private static void hover(Deque<Step> steps, Constellation constellation) {
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> {
                if (minecraft.gui.screen() instanceof StarChartScreen chart) {
                    float[] at = chart.centerOf(constellation);
                    mouse(minecraft, at[0], at[1]);
                }
            }));
        }
        steps.add(Step.waitTicks(4));
    }

    /** Die Maus an diese Stelle (GUI-Punkte). */
    private static void mouse(Minecraft minecraft, double guiX, double guiY) {
        double scale = minecraft.getWindow().getGuiScale();
        try {
            for (String name : new String[] {"xpos", "ypos"}) {
                java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, (name.equals("xpos") ? guiX : guiY) * scale);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
