package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.glass.GlassBenchMenu;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowItem;
import io.github.sirschrolli.kingdomsatwar.glass.WindowPattern;
import io.github.sirschrolli.kingdomsatwar.registry.Glassworks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code glas}, seit 3.2.14): die Glashütte der Siedlung auf einer Wiese – außen mit ihren Buntglasfenstern, innen der
 * Glasbläser an seinem Tisch vor dem glühenden Ofen; das Fenster des Tischs mit Scheiben, zwei Farbstoffen und vier Lilienfenstern;
 * eine Halle mit einem großen Fenster aus vielen Mustern, eine Dorfkapelle mit ihrem neuen Chorfenster; ein Fenster und die
 * Glasmacherpfeife in der Hand (aus den eigenen Augen und von vorn) und der Laden des Glasbläsers.
 */
final class GlassShowcase {
    /** Der Ursprung der Glashütte (Fußboden: y = 0; die Wiese liegt einen Block tiefer). */
    private static final BlockPos HUT = new BlockPos(5600, 180, -6800);
    /** Die Halle mit dem großen Fenster (hinter der Hütte); Fußboden y = 0. */
    private static final BlockPos HALL = HUT.offset(-6, 0, 24);
    /** Die Dorfkapelle (östlich; ihr Ursprung liegt auf der Höhe der Wiese, ihr Turm vorn bei z = 0). */
    private static final BlockPos CHAPEL = HUT.offset(14, -1, -6);

    private GlassShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile int glassblower = -1;
    }

    static void glas(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty peaceful", "gamerule advance_time false", "weather clear",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(sync(level -> clock(level, 5200)));
        steps.add(Step.command("tp @s " + (HUT.getX() + 2000) + " " + (HUT.getY() + 6) + " " + HUT.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            long started = System.currentTimeMillis();
            try {
                build(level, stage);
                KingdomsAtWar.LOGGER.info("[Showcase] Glas: gebaut in {} ms", System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Glas: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.until(() -> stage.lit, 4000));
        steps.add(Step.waitTicks(40));
        steps.add(Step.command("tp @s " + HUT.getX() + " " + (HUT.getY() + 6) + " " + (HUT.getZ() - 20) + " 0 20"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));

        // 1. die Glashütte von außen: Ziegel, rotes Dach, Rauch aus dem Schornstein, die Fenster in allen Mustern
        steps.add(at(HUT, -8.0, 4.0, -12.5, -0.3, 4.4, -3.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.screenshot("glas_huette"));
        // 2. innen: der Glasbläser am Tisch (von vorn rechts), hinter ihm die Fenster der Vorderwand im Gegenlicht
        steps.add(at(HUT, 0.2, 2.0, 0.4, -2.0, 1.9, -2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("glas_blaeser"));
        // 3. das große Fenster in der Halle (von innen gegen den Himmel)
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(58)));
        steps.add(at(HALL, 0.0, 2.1, -1.6, 0.0, 4.2, 5.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(300));
        steps.add(Step.screenshot("glas_fenster"));
        // 4. die Dorfkapelle: vom Mittelgang auf Altar und Chorfenster
        steps.add(at(CHAPEL, 4.0, 2.5, 7.4, 4.0, 4.0, 14.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(300));
        steps.add(Step.screenshot("glas_kapelle"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        // 5. das Fenster in der Hand (aus den eigenen Augen), draußen vor der Glashütte
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, StainedWindowItem.of(WindowPattern.ROSE, DyeColor.BLUE, DyeColor.RED, 16));
            player.getInventory().setItem(1, StainedWindowItem.of(WindowPattern.DRAGON, DyeColor.GREEN, DyeColor.RED, 8));
            player.getInventory().setItem(2, StainedWindowItem.of(WindowPattern.LILY, DyeColor.BLUE, DyeColor.YELLOW, 16));
            player.getInventory().setItem(3, StainedWindowItem.of(WindowPattern.STAR, DyeColor.PURPLE, DyeColor.YELLOW, 4));
            player.getInventory().setItem(4, new ItemStack(Glassworks.GLASS_PIPE.get()));
            player.getInventory().setItem(5, new ItemStack(Glassworks.GLASS_BENCH.get()));
            player.getInventory().setItem(6, new ItemStack(Items.GLASS_PANE, 32));
            player.getInventory().setSelectedSlot(0);
            look(player, HUT.getX() + 2.2, HUT.getY(), HUT.getZ() - 8.0, HUT.getX() + 0.3, HUT.getY() + 4.2, HUT.getZ() - 3.0);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(0);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.screenshot("glas_hand"));
        // dasselbe in der Halle: das Drachenfenster in der Hand, vor dem großen Fenster (die Steinwand hinter der Hand ist ruhig)
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getInventory().setSelectedSlot(1);
            look(player, HALL.getX() + 1.8, HALL.getY() + 1, HALL.getZ() - 2.6, HALL.getX() - 0.2, HALL.getY() + 3.6, HALL.getZ() + 5.0);
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(1)));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.screenshot("glas_hand_halle"));
        // 6. von vorn: die Glasmacherpfeife in der Hand, hinten die Glashütte
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getInventory().setSelectedSlot(4);
            look(player, HUT.getX() + 0.5, HUT.getY(), HUT.getZ() - 7.5, HUT.getX() + 0.5, HUT.getY() + 1.6, HUT.getZ() - 16.0);
        }));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(4);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("glas_hand_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        // 7. das Fenster des Glasbläsertischs: Scheiben, Blau als Grund, Gelb als Motiv, die Lilie gewählt
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            BlockPos bench = HUT.offset(-2, 1, -1);
            look(player, HUT.getX() - 1.5, HUT.getY() + 1, HUT.getZ() - 1.5, bench.getX() + 0.5, bench.getY() + 0.6, bench.getZ() + 0.5);
            player.openMenu(level.getBlockState(bench).getMenuProvider(level, bench));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(4);
            minecraft.resizeGui();
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.glass.GlassBenchScreen, 100));
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            if (player.containerMenu instanceof GlassBenchMenu menu) {
                menu.getSlot(GlassBenchMenu.GLASS).set(new ItemStack(Items.GLASS_PANE, 24));
                menu.getSlot(GlassBenchMenu.GROUND).set(new ItemStack(Items.DYE.blue(), 6));
                menu.getSlot(GlassBenchMenu.FIGURE).set(new ItemStack(Items.DYE.yellow(), 6));
                menu.clickMenuButton(player, WindowPattern.LILY.ordinal());
                menu.broadcastChanges();
            }
        }));
        steps.add(Step.waitTicks(10));
        // die Maus auf das Ergebnis (der Name des Fensters und seine Farben)
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> hover(minecraft, -88 + 152, -83 + 43)));
        }
        steps.add(Step.waitTicks(4));
        steps.add(clearHud());
        steps.add(Step.screenshot("glas_tisch"));
        // dieselbe Wahl, die Maus über einem Muster (dem Drachen)
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> hover(minecraft, -88 + 49 + 9, -83 + 15 + 18 * 2 + 9)));
        }
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("glas_tisch_muster"));
        steps.add(Step.once(minecraft -> minecraft.player.closeContainer()));
        // 8. der Laden des Glasbläsers
        steps.add(sync(level -> {
            if (level.getEntity(stage.glassblower) instanceof CitizenEntity citizen) {
                ServerPlayer player = player(level);
                look(player, HUT.getX() - 0.5, HUT.getY() + 1, HUT.getZ() - 1.5, citizen.getX(), citizen.getEyeY(), citizen.getZ());
                Trading.open(player, citizen);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.town.TradeScreen, 100));
        // die Maus auf das erste Angebot (die Rosettenfenster)
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(5));
            steps.add(Step.once(minecraft -> hover(minecraft, -20, -52)));
        }
        steps.add(Step.waitTicks(4));
        steps.add(clearHud());
        steps.add(Step.screenshot("glas_handel"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        // zum Schluss: die Glashütte von der Seite und von hinten (Drache, Schwert; Krone im Giebel)
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.command("gamemode spectator"));
        steps.add(at(HUT, -12.0, 3.6, 4.5, -4.0, 3.0, 0.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("glas_huette_seite"));
        steps.add(at(HUT, 3.5, 5.0, 14.0, 0.0, 5.5, 4.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("glas_huette_hinten"));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level, Stage stage) {
        force(level, HUT, 48);
        fill(level, HUT, -44, -5, -30, 36, -2, 30, Blocks.DIRT.defaultBlockState());
        fill(level, HUT, -44, -1, -30, 36, -1, 30, Blocks.GRASS_BLOCK.defaultBlockState());
        fill(level, HUT, -44, 0, -30, 36, 24, 30, Blocks.AIR.defaultBlockState());
        BuildingType.GLASSWORKS.blueprint().placeAll(level, HUT, Rotation.NONE);
        hall(level);
        chapel(level);
        meadow(level);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(HUT).inflate(60))) {
            mob.discard();
        }
        // der Glasbläser an seinem Tisch, die Pfeife in der Hand
        CitizenEntity glassblower = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.COMMAND);
        if (glassblower != null) {
            glassblower.setProfession(Profession.GLASSBLOWER);
            glassblower.setVariant(0);
            glassblower.setNoAi(true);
            glassblower.setWorking(true);
            glassblower.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Glassworks.GLASS_PIPE.get()));
            Vec3 spot = local(HUT, -2.0, 1.0, -2.0);
            glassblower.snapTo(spot.x, spot.y, spot.z, 0.0f, 0.0f);
            level.addFreshEntity(glassblower);
            face(glassblower, local(HUT, -2.0, 1.6, -0.6));
            stage.glassblower = glassblower.getId();
        }
        var light = level.getChunkSource().getLightEngine();
        List<java.util.concurrent.CompletableFuture<?>> pending = new ArrayList<>();
        for (int cx = (HUT.getX() - 48) >> 4; cx <= (HUT.getX() + 40) >> 4; cx++) {
            for (int cz = (HUT.getZ() - 32) >> 4; cz <= (HUT.getZ() + 32) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
        java.util.concurrent.CompletableFuture.allOf(pending.toArray(java.util.concurrent.CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /**
     * Eine Halle aus dunklem Stein (9 × 9, sieben Blöcke hoch) mit einem großen Fenster in der Südwand: drei Bahnen aus je fünf
     * Fenstern – unten Rahmen, Rauten und Wappen, darüber Kreuz, Lilien und die Rosette, oben ein Stern.
     */
    private static void hall(ServerLevel level) {
        BlockState wall = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState dark = Blocks.DEEPSLATE_TILES.defaultBlockState();
        fill(level, HALL, -5, -1, -4, 5, -1, 5, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        for (int y = 0; y <= 8; y++) {
            for (int x = -5; x <= 5; x++) {
                for (int z = -4; z <= 5; z++) {
                    boolean rim = x == -5 || x == 5 || z == -4 || z == 5;
                    if (rim || y == 8) {
                        set(level, HALL, x, y, z, y == 0 || y == 8 ? dark : wall);
                    }
                }
            }
        }
        fill(level, HALL, -4, 0, -3, 4, 0, 4, Blocks.POLISHED_ANDESITE.defaultBlockState());
        // das Fenster: x -1..1, y 2..6 in der Südwand (z = 5)
        WindowPattern[][] rows = {
            {WindowPattern.FRAME, WindowPattern.FRAME, WindowPattern.FRAME},
            {WindowPattern.LOZENGE, WindowPattern.SHIELD, WindowPattern.LOZENGE},
            {WindowPattern.LOZENGE, WindowPattern.CROSS, WindowPattern.LOZENGE},
            {WindowPattern.LILY, WindowPattern.ROSE, WindowPattern.LILY},
        };
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < 3; c++) {
                WindowPattern p = rows[r][c];
                DyeColor ground = DyeColor.BLUE;
                DyeColor figure = switch (p) {
                    case LILY, FRAME -> DyeColor.YELLOW;
                    case LOZENGE -> DyeColor.LIGHT_BLUE;
                    case CROSS -> DyeColor.WHITE;
                    default -> DyeColor.RED;
                };
                set(level, HALL, c - 1, 2 + r, 5, Glassworks.STAINED_WINDOW.get().with(p, ground, figure, Direction.Axis.X));
            }
        }
        set(level, HALL, 0, 6, 5, Glassworks.STAINED_WINDOW.get().with(WindowPattern.STAR, DyeColor.BLUE, DyeColor.YELLOW, Direction.Axis.X));
        // zwei schmale Fenster in den Seitenwänden, Kerzen in den Ecken, eine Laterne
        set(level, HALL, -5, 3, 1, Glassworks.STAINED_WINDOW.get().with(WindowPattern.DRAGON, DyeColor.GREEN, DyeColor.RED, Direction.Axis.Z));
        set(level, HALL, 5, 3, 1, Glassworks.STAINED_WINDOW.get().with(WindowPattern.CROWN, DyeColor.PURPLE, DyeColor.RED, Direction.Axis.Z));
        set(level, HALL, -3, 1, 4, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
        set(level, HALL, 3, 1, 4, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
        set(level, HALL, 0, 7, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // die Tür im Norden
        set(level, HALL, 0, 1, -4, Blocks.AIR.defaultBlockState());
        set(level, HALL, 0, 2, -4, Blocks.AIR.defaultBlockState());
    }

    /** Eine Kapelle, wie sie in den Fachwerkdörfern steht (seit 3.2.14 mit Buntglas im Chor und im Turm). */
    private static void chapel(ServerLevel level) {
        KingdomVillagePiece piece = KingdomVillagePiece.single(VillageStyle.TIMBER, 0, VillageBuilding.CHAPEL, CHAPEL, Rotation.NONE, 77L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(CHAPEL), CHAPEL);
    }

    /** Ein Weg zur Tür der Hütte, Gras und Blumen auf der Wiese. */
    private static void meadow(ServerLevel level) {
        for (int z = -5; z >= -26; z--) {
            for (int x = -1; x <= 1; x++) {
                set(level, HUT, x, -1, z, Blocks.DIRT_PATH.defaultBlockState());
            }
        }
        for (int x = -44; x <= 36; x++) {
            for (int z = -30; z <= 30; z++) {
                boolean busy = (x >= -12 && x <= 0 && z >= 19 && z <= 30) || (x >= -6 && x <= 6 && z >= -5 && z <= 6)
                        || (x >= 12 && x <= 25 && z >= -9 && z <= 10) || (Math.abs(x) <= 2 && z < -4);
                if (busy || !level.getBlockState(HUT.offset(x, 0, z)).isAir() || !level.getBlockState(HUT.offset(x, -1, z)).is(Blocks.GRASS_BLOCK)) {
                    continue;
                }
                int h = hash(x, z) % 100;
                if (h < 12) {
                    set(level, HUT, x, 0, z, Blocks.SHORT_GRASS.defaultBlockState());
                } else if (h < 15) {
                    Block flower = h == 12 ? Blocks.DANDELION : h == 13 ? Blocks.POPPY : Blocks.CORNFLOWER;
                    set(level, HUT, x, 0, z, flower.defaultBlockState());
                }
            }
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        return Math.floorMod(h ^ h >>> 13, 1 << 20);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Stellt die Uhr dieser Welt (seit 26.x hat jede Welt ihre Uhren). */
    private static void clock(ServerLevel level, int ticks) {
        level.dimensionTypeRegistration().value().defaultClock().ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    /** Das Wesen blickt nach {@code target} (Kopf, Körper und Blick) – und steht still. */
    private static void face(Entity entity, Vec3 target) {
        if (entity instanceof Mob mob) {
            mob.setNoAi(true);
        }
        Vec3 d = target.subtract(entity.getEyePosition());
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        entity.setYRot(yaw);
        entity.setYHeadRot(yaw);
        entity.setXRot(pitch);
        if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
            living.setYBodyRot(yaw);
            living.yBodyRotO = yaw;
            living.yHeadRotO = yaw;
        }
    }

    /** Die Kamera (Augen) nach {@code eye}, Blick auf {@code focus}. */
    private static void aim(ServerLevel level, Vec3 eye, Vec3 focus) {
        Vec3 d = focus.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        player(level).teleportTo(level, eye.x, eye.y - 1.62, eye.z, Set.of(), yaw, pitch, true);
    }

    /** Der Spieler bei ({@code x}, {@code y}, {@code z}), der Blick auf ({@code tx}, {@code ty}, {@code tz}). */
    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    /** Die Maus auf eine Stelle im Fenster ({@code fromCenterX}, {@code fromCenterY} in GUI-Punkten von der Mitte). */
    private static void hover(Minecraft minecraft, int fromCenterX, int fromCenterY) {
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
    }

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Glas: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 2400;
        };
    }

    /** Hält die Chunks ringsum geladen. */
    private static void force(ServerLevel level, BlockPos at, int r) {
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
    }

    private static void set(ServerLevel level, BlockPos origin, int x, int y, int z, BlockState state) {
        level.setBlock(origin.offset(x, y, z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void fill(ServerLevel level, BlockPos origin, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    set(level, origin, x, y, z, state);
                }
            }
        }
    }

    /** Die Mitte des Blocks (x, z) über {@code origin}, auf Höhe y. */
    private static Vec3 local(BlockPos origin, double x, double y, double z) {
        return new Vec3(origin.getX() + x + 0.5, origin.getY() + y, origin.getZ() + z + 0.5);
    }

    /** Kamera (Augenhöhe) am Punkt (dx, dy, dz) über {@code origin}, Blick auf (tx, ty, tz). */
    private static Step at(BlockPos origin, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            Vec3 eye = local(origin, dx, dy, dz);
            Vec3 look = local(origin, tx, ty, tz).subtract(eye);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw,
                    pitch));
        });
    }
}
