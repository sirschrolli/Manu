package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.trade.MapTableScreen;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import io.github.sirschrolli.kingdomsatwar.trade.Caravan;
import io.github.sirschrolli.kingdomsatwar.trade.CaravanLeader;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableBlock;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des Kartentischs (2.3.1, {@code karawane}): in einem echten Dorf aufgestellt – der Tisch aus der Nähe, sein Fenster mit
 * der Landkarte der Gegend (gewähltes Dorf, Route, ein Dorf unter der Maus), der Aufbruch der Karawane mit zwei Packlamas, das Fenster
 * während der Fahrt (der Planwagen auf der Route), die Heimkehr zum Tisch, die Kasse danach und der Tisch in der Hand.
 */
final class CaravanShowcase {
    private CaravanShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Ein ebener, freier Platz (3 × 3) nah am Dorfplatz: dort steht der Tisch. */
    private static BlockPos spot(ServerLevel level, double[] c) {
        int cx = (int) Math.floor(c[0]);
        int cz = (int) Math.floor(c[1]);
        for (int r = 4; r < 20; r++) {
            for (int k = 0; k < 8 * r; k++) {
                double a = k * Math.PI * 2.0 / (8 * r);
                int x = cx + (int) Math.round(Math.cos(a) * r);
                int z = cz + (int) Math.round(Math.sin(a) * r);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                boolean ok = true;
                for (int dx = -2; dx <= 2 && ok; dx++) {
                    for (int dz = -2; dz <= 2 && ok; dz++) {
                        BlockPos p = new BlockPos(x + dx, y, z + dz);
                        ok = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz) == y && level.getBlockState(p).isAir()
                                && level.getBlockState(p.above()).isAir() && level.getBlockState(p.above(2)).isAir()
                                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.getFluidState(p.below()).isEmpty();
                    }
                }
                if (ok) {
                    return new BlockPos(x, y, z);
                }
            }
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + 6, cz + 6);
        return new BlockPos(cx + 6, y, cz + 6);
    }

    private static MapTableBlockEntity table(ServerLevel level, BlockPos[] pos) {
        return level.getBlockEntity(pos[0]) instanceof MapTableBlockEntity table ? table : null;
    }

    /** Kamera: die Füße bei ({@code x}, {@code y}, {@code z}), Blick auf ({@code tx}, {@code ty}, {@code tz}). */
    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double lx = tx - x;
        double ly = ty - (y + 1.62);
        double lz = tz - z;
        float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    /** Stellt den Spieler vor den Tisch (Blick auf die Platte) – nur von dort lässt sich das Fenster öffnen. */
    private static void atTable(ServerPlayer player, BlockPos table, Direction facing) {
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        Vec3 tp = Vec3.atBottomCenterOf(table);
        Vec3 at = tp.add(facing.getStepX() * 1.8, 0.0, facing.getStepZ() * 1.8);
        look(player, at.x, CaravanLeaderGround.y(player.level(), at, tp.y), at.z, tp.x, tp.y + 0.9, tp.z);
    }

    /** Setzt die Maus (in Oberflächen-Einheiten, vom Bildschirmmittelpunkt aus). */
    private static void hover(Minecraft minecraft, double fromCenterX, double fromCenterY) {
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

    /**
     * Stellt die Kamera schräg über die Seite von Tisch und Karawane (beide im Bild, Führer und Lamas mittendrin), wo frei ist und
     * man sie sieht – der Spieler schwebt dafür (Kreativmodus); {@code delivering}: die heimkehrende, sonst die aufbrechende Karawane.
     */
    private static void frame(ServerLevel level, ServerPlayer player, BlockPos table, boolean delivering) {
        List<CaravanLeader> leaders = level.getEntitiesOfClass(CaravanLeader.class, new AABB(table).inflate(48), l -> l.delivering() == delivering);
        if (leaders.isEmpty()) {
            KingdomsAtWar.LOGGER.info("[Showcase] Keine Karawane zum Zeigen");
            return;
        }
        CaravanLeader leader = leaders.getFirst();
        Vec3 tp = Vec3.atBottomCenterOf(table);
        Vec3 along = new Vec3(leader.getX() - tp.x, 0.0, leader.getZ() - tp.z);
        double length = Math.max(1.0, along.length());
        along = along.normalize();
        // die Mitte zwischen Tisch und Karawane (die Lamas gehen hinter dem Führer)
        Vec3 group = leader.position().subtract(new Vec3(leader.getX() - leader.xo, 0, leader.getZ() - leader.zo).normalize().scale(1.5));
        Vec3 aim = new Vec3((tp.x + group.x) / 2.0, Math.max(tp.y, leader.getY()) + 0.6, (tp.z + group.z) / 2.0);
        double back = 4.0 + length * 0.4;
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        for (double up : new double[] {2.2, 3.4, 5.0}) {
            for (int sign : new int[] {1, -1}) {
                for (double turn : new double[] {0.0, 30.0, -30.0}) {
                    double a = Math.toRadians(turn);
                    Vec3 side = new Vec3(-along.z, 0.0, along.x).scale(sign);
                    Vec3 dirCam = new Vec3(side.x * Math.cos(a) - side.z * Math.sin(a), 0.0, side.x * Math.sin(a) + side.z * Math.cos(a));
                    Vec3 cam = aim.add(dirCam.scale(back));
                    double y = aim.y + up - 1.62;
                    BlockPos foot = BlockPos.containing(cam.x, y, cam.z);
                    if (!level.getBlockState(foot).isAir() || !level.getBlockState(foot.above()).isAir()) {
                        continue;
                    }
                    Vec3 eye = new Vec3(cam.x, y + 1.62, cam.z);
                    boolean clear = true;
                    for (Vec3 target : new Vec3[] {aim, leader.position().add(0, 1.2, 0), tp.add(0, 1.0, 0)}) {
                        if (level.clip(new net.minecraft.world.level.ClipContext(eye, target, net.minecraft.world.level.ClipContext.Block.VISUAL,
                                net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                            clear = false;
                        }
                    }
                    if (clear) {
                        look(player, cam.x, y, cam.z, aim.x, aim.y, aim.z);
                        return;
                    }
                }
            }
        }
        Vec3 cam = aim.add(new Vec3(-along.z, 8.0, along.x).scale(1.0)).add(new Vec3(-along.z, 0, along.x).scale(back));
        look(player, cam.x, cam.y, cam.z, aim.x, aim.y, aim.z);
    }

    static void caravan(Deque<Step> steps) {
        double[] c = new double[6];
        BlockPos[] pos = new BlockPos[1];
        double[] mouse = {0, 0, 0, 0};
        Vec3[] dir = new Vec3[1];
        Direction[] facingRef = {Direction.NORTH};
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 2600", "gamerule advance_time false", "weather clear", "gamerule spawn_mobs false",
                "difficulty peaceful", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> VillageShowcase.locate(level, VillageStyle.TIMBER, c)));
        steps.add(Step.until(() -> c[3] != 0, 4000));
        // der Tisch am Rand des Dorfplatzes, die Vorderseite zum Platz
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            BlockPos spot = spot(level, c);
            pos[0] = spot;
            double tx = c[0] - spot.getX();
            double tz = c[1] - spot.getZ();
            Direction facing = Math.abs(tx) > Math.abs(tz) ? (tx > 0 ? Direction.EAST : Direction.WEST) : (tz > 0 ? Direction.SOUTH : Direction.NORTH);
            level.setBlockAndUpdate(spot, Trade.MAP_TABLE.get().defaultBlockState().setValue(MapTableBlock.FACING, facing));
            facingRef[0] = facing;
            ServerPlayer player = player(any);
            MapTableBlockEntity table = table(level, pos);
            if (table != null) {
                table.setOwner(player);
                List<ItemStack> cargo = List.of(new ItemStack(Items.WHEAT, 64), new ItemStack(Items.WHEAT, 40), new ItemStack(Items.CARROT, 48),
                        new ItemStack(Items.LEATHER, 18), new ItemStack(Items.WOOL.pick(DyeColor.WHITE), 32), new ItemStack(ModItems.ALE.get(), 12),
                        new ItemStack(Pantry.SMOKED_HAM.get(), 16));
                for (int i = 0; i < cargo.size(); i++) {
                    table.setItem(i, cargo.get(i).copy());
                }
            }
            Vec3 front = Vec3.atBottomCenterOf(spot).add(facing.getStepX() * 1.8 - facing.getStepZ() * 1.1, 0.0,
                    facing.getStepZ() * 1.8 + facing.getStepX() * 1.1);
            look(player, front.x, spot.getY() + 0.45, front.z, spot.getX() + 0.5, spot.getY() + 0.85, spot.getZ() + 0.5);
            KingdomsAtWar.LOGGER.info("[Showcase] Kartentisch bei {} (Blick {}), Dorfplatz {} {}", spot, facing, c[0], c[1]);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("karawane_1_tisch"));
        // das Fenster: die Karte der Gegend, ein Dorf gewählt, Ladung und Münzen
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            MapTableBlockEntity table = table(level, pos);
            if (table == null) {
                return;
            }
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Coin.SILVER.item(), 4));
            player.getInventory().setItem(1, new ItemStack(Coin.BRONZE.item(), 7));
            player.getInventory().setItem(9, new ItemStack(Items.POTATO, 37));
            player.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 64));
            player.getInventory().setItem(11, new ItemStack(Items.BREAD, 9));
            player.openMenu(table);
            List<VillageLocator.Found> villages = table.villagesNow(level);
            int chosen = -1;
            int other = -1;
            for (int i = 0; i < villages.size(); i++) {
                double d = table.distance(villages.get(i).center());
                if (table.reachable(villages.get(i).center())) {
                    if (chosen < 0 && d >= 300) {
                        chosen = i;
                    } else if (other < 0 && chosen != i) {
                        other = i;
                    }
                }
            }
            if (chosen < 0) {
                chosen = other;
            }
            if (chosen >= 0) {
                table.select(chosen);
            }
            table.setEscort(false);
            KingdomsAtWar.LOGGER.info("[Showcase] {} Dörfer auf der Karte, gewählt {}, unter der Maus {}", villages.size(), chosen, other);
            for (VillageLocator.Found v : villages) {
                KingdomsAtWar.LOGGER.info("[Showcase]   {} ({}) {} Blöcke", v.name(), v.style().id(), Math.round(table.distance(v.center())));
            }
            double blocks = io.github.sirschrolli.kingdomsatwar.trade.TerrainMap.STEP;
            if (other >= 0 && other != chosen) {
                BlockPos v = villages.get(other).center();
                mouse[0] = -178 + 10 + 84 + (v.getX() - pos[0].getX()) / blocks;
                mouse[1] = -98 + 18 + 84 + (v.getZ() - pos[0].getZ()) / blocks;
                mouse[2] = 1;
            }
            table.opened(player);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof MapTableScreen screen && screen.ready(), 1200));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> hover(minecraft, 300, 120)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("karawane_2_karte"));
        steps.add(Step.once(minecraft -> {
            if (mouse[2] > 0) {
                hover(minecraft, mouse[0], mouse[1]);
            }
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("karawane_3_dorf"));
        // Aufbruch: der Führer mit zwei Packlamas zieht los – von hinter dem Tisch gesehen
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            MapTableBlockEntity table = table(level, pos);
            if (table == null || table.selectedVillage() == null) {
                return;
            }
            BlockPos target = table.selectedVillage().center();
            table.dispatch(player);
            player.closeContainer();
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            dir[0] = new Vec3(target.getX() - pos[0].getX(), 0, target.getZ() - pos[0].getZ()).normalize();
        }));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(45));
        steps.add(Step.server(any -> frame(any.getServer().overworld(), player(any), pos[0], false)));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("karawane_4_aufbruch"));
        // unterwegs: das Fenster zeigt den Planwagen auf der Route
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            MapTableBlockEntity table = table(level, pos);
            if (table == null || table.trip() == null) {
                return;
            }
            for (CaravanLeader leader : level.getEntitiesOfClass(CaravanLeader.class, new AABB(pos[0]).inflate(64))) {
                leader.discard();
            }
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            atTable(player, pos[0], facingRef[0]);
            Caravan.Trip t = table.trip();
            long now = level.getGameTime();
            long duration = t.back() - t.start();
            long start = now - Math.round(duration * 0.3);
            table.setTrip(new Caravan.Trip(t.target(), t.name(), t.cargo(), start, start + duration, t.escort(), t.revenue(), false, t.demanded()));
            player.openMenu(table);
            table.opened(player);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof MapTableScreen screen && screen.ready(), 600));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> hover(minecraft, 300, 120)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("karawane_5_unterwegs"));
        // die Heimkehr: aus der Richtung des Dorfs zurück zum Tisch
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            player.closeContainer();
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            MapTableBlockEntity table = table(level, pos);
            if (table == null || table.trip() == null || dir[0] == null) {
                return;
            }
            Caravan.Trip t = table.trip();
            long now = level.getGameTime();
            table.setTrip(new Caravan.Trip(t.target(), t.name(), t.cargo(), now - (t.back() - t.start()), now + 100000L, t.escort(), t.revenue(),
                    false, t.demanded()));
            table.homecoming(level, 16.0);
        }));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(70));
        steps.add(Step.server(any -> frame(any.getServer().overworld(), player(any), pos[0], true)));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("karawane_6_heimkehr"));
        // angekommen: die Kasse
        steps.add(Step.until(() -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            return server != null && server.overworld().getBlockEntity(pos[0]) instanceof MapTableBlockEntity table && table.trip() == null;
        }, 900));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            MapTableBlockEntity table = table(level, pos);
            if (table != null && table.trip() != null) {
                table.arrive(level);
            }
            ServerPlayer player = player(any);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            atTable(player, pos[0], facingRef[0]);
            if (table != null) {
                player.openMenu(table);
                table.opened(player);
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof MapTableScreen screen && screen.ready(), 600));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> hover(minecraft, 300, 120)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("karawane_7_kasse"));
        steps.add(Step.screen(minecraft -> null));
        // der Tisch in der Hand
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getInventory().setItem(0, new ItemStack(Trade.MAP_TABLE.get()));
            player.getInventory().setSelectedSlot(0);
            Vec3 tp = Vec3.atBottomCenterOf(pos[0]);
            Vec3 f = new Vec3(facingRef[0].getStepX(), 0, facingRef[0].getStepZ());
            Vec3 at = tp.add(f.scale(3.0));
            look(player, at.x, CaravanLeaderGround.y(any.getServer().overworld(), at, tp.y), at.z, tp.x, tp.y + 0.6, tp.z);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("karawane_8_hand"));
        // umgedreht (der Tisch hinter ihm) – von vorn und von hinten
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            Vec3 tp = Vec3.atBottomCenterOf(pos[0]);
            Vec3 f = new Vec3(facingRef[0].getStepX(), 0, facingRef[0].getStepZ());
            Vec3 at = tp.add(f.scale(5.5));
            look(player, at.x, CaravanLeaderGround.y(any.getServer().overworld(), at, tp.y), at.z, tp.x + f.x * 16, tp.y + 1.4, tp.z + f.z * 16);
        }));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("karawane_9_hand_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("karawane_10_hand_hinten"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.command("gamemode creative"));
    }

    /** Der Boden für die Kamera (wie für die Karawane: in der Nähe der Höhe des Tischs). */
    private static final class CaravanLeaderGround {
        static double y(ServerLevel level, Vec3 at, double nearY) {
            int bx = (int) Math.floor(at.x);
            int bz = (int) Math.floor(at.z);
            int near = (int) Math.floor(nearY);
            for (int dy = 3; dy >= -4; dy--) {
                BlockPos p = new BlockPos(bx, near + dy, bz);
                if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                        && !level.getBlockState(p.below()).isAir()) {
                    return p.getY();
                }
            }
            return nearY;
        }
    }
}
