package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.town.TownScreen;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Vorführung der Baupläne der Siedlung: jedes Gebäude wird auf ebenem Land gebaut und von vorn, hinten und innen gezeigt. */
final class TownShowcase {
    private TownShowcase() {}

    static void plans(Deque<Step> steps, String only) {
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 1500"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        int i = 0;
        // "house" zeigt alle Entwürfe des Wohnhauses, "house:2" nur den dritten
        String onlyType = only.contains(":") ? only.substring(0, only.indexOf(':')) : only;
        int onlyDesign = only.contains(":") ? Integer.parseInt(only.substring(only.indexOf(':') + 1)) : -1;
        for (BuildingType type : BuildingType.standard()) {
          if (!onlyType.isEmpty() && !type.id().equals(onlyType)) {
              continue;
          }
          for (int design = 0; design < type.designs(); design++) {
            if (onlyDesign >= 0 && design != onlyDesign) {
                continue;
            }
            final int dsg = design;
            final Blueprint plan = type.blueprint(design);
            final String name = type.id() + (type.designs() > 1 ? "_d" + design : "");
            double[] c = new double[4];
            int ox = 40 + i * 48;
            int oz = 40;
            i++;
            steps.add(Step.server(level -> {
                for (int cx = (ox - 24) >> 4; cx <= (ox + 24) >> 4; cx++) {
                    for (int cz = (oz - 24) >> 4; cz <= (oz + 24) >> 4; cz++) {
                        level.getChunk(cx, cz);
                    }
                }
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
                BlockPos origin = new BlockPos(ox, y, oz);
                plan.placeAll(level, origin, Rotation.NONE);
                c[0] = ox + 0.5;
                c[1] = oz + 0.5;
                c[2] = y;
                c[3] = 1;
                KingdomsAtWar.LOGGER.info("[Showcase] {} (Entwurf {}) gebaut bei {}", type.id(), dsg, origin);
            }));
            steps.add(Step.until(() -> c[3] != 0, 600));
            BoundingBox b = plan.bounds();
            double cx = (b.minX() + b.maxX()) / 2.0;
            double cz = (b.minZ() + b.maxZ()) / 2.0;
            double h = b.maxY();
            double d = Math.max(Math.max(b.getXSpan(), b.getZSpan()), h) * 0.75 + 3;
            double[][] views = {
                    {cx - d * 0.5, h * 0.5 + d * 0.22, b.minZ() - d * 0.7, cx, h * 0.38, cz},
                    {cx + d * 0.55, h * 0.5 + d * 0.25, b.maxZ() + d * 0.65, cx, h * 0.38, cz},
                    {cx, h + d * 0.9, cz - d * 0.3, cx, 0, cz},
                    interior(type, plan, design),
                    interior2(plan)
            };
            int n = 0;
            for (double[] v : views) {
                if (v == null) {
                    continue;
                }
                steps.add(at(c, v));
                steps.add(Step.waitTicks(n == 0 ? 80 : 30));
                steps.add(Step.waitForChunks(800));
                steps.add(Step.screenshot("plan_" + name + "_" + n++));
            }
          }
        }
    }

    /** Blick nach innen, den der Entwurf selbst festlegt ("camera" → "look"), sonst der alte je Gebäude. */
    private static double[] interior(BuildingType type, Blueprint plan, int design) {
        BlockPos none = new BlockPos(Integer.MIN_VALUE, 0, 0);
        BlockPos cam = plan.anchor("camera", none);
        BlockPos look = plan.anchor("look", none);
        if (cam != none && look != none) {
            return new double[] {cam.getX() + 0.5, cam.getY(), cam.getZ() + 0.5, look.getX() + 0.5, look.getY() + 0.5, look.getZ() + 0.5};
        }
        return design == 0 ? interior(type, plan.bounds()) : null;
    }

    /** Ein zweiter Blick nach innen (z. B. ins Obergeschoss), wenn der Entwurf einen festlegt. */
    private static double[] interior2(Blueprint plan) {
        BlockPos none = new BlockPos(Integer.MIN_VALUE, 0, 0);
        BlockPos cam = plan.anchor("camera2", none);
        BlockPos look = plan.anchor("look2", none);
        if (cam == none || look == none) {
            return null;
        }
        return new double[] {cam.getX() + 0.5, cam.getY(), cam.getZ() + 0.5, look.getX() + 0.5, look.getY() + 0.5, look.getZ() + 0.5};
    }

    /**
     * Der Baumeister baut ein Bürgerhaus (im Zeitraffer): Aufnahmen vom Bauplatz bei 15, 35, 55, 75 und 95 % und am Ende,
     * dazu jeweils eine Nahaufnahme vom Baumeister (auf dem Gerüst, im Haus, auf dem Dach).
     */
    static void builder(Deque<Step> steps, BuildingType type) {
        int ox = 400;
        int oz = -300;
        int[] g = {Integer.MIN_VALUE};
        Town[] town = {null};
        int[] builder = {-1};
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 1500"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("tp @s " + ox + " 140 " + (oz - 20) + " 0 30"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int cx = (ox - 40) >> 4; cx <= (ox + 40) >> 4; cx++) {
                for (int cz = (oz - 40) >> 4; cz <= (oz + 40) >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            BlockState dirt = Blocks.DIRT.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = ox - 30; x <= ox + 30; x++) {
                for (int z = oz - 30; z <= oz + 30; z++) {
                    for (int dy = -4; dy <= 30; dy++) {
                        level.setBlock(new BlockPos(x, y + dy, z), dy < -1 ? dirt : dy == -1 ? grass : air, Block.UPDATE_CLIENTS);
                    }
                }
            }
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos banner = new BlockPos(ox - 12, y, oz - 14);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(player, level, banner);
            Town t = Towns.of(level.getServer()).byOwner(player.getUUID());
            CitizenEntity c = TownManager.spawnCitizen(level, t, Profession.BUILDER);
            builder[0] = c == null ? -1 : c.getId();
            io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage.supply(level, banner.offset(2, 0, 1), type.costs());
            TownManager.startProject(level, t, type, new BlockPos(ox, y, oz), Rotation.NONE);
            town[0] = t;
            g[0] = y;
        }));
        steps.add(Step.until(() -> g[0] != Integer.MIN_VALUE, 600));
        steps.add(Step.command("tick rate 80"));
        BoundingBox b = type.blueprint().bounds();
        double[] c = {ox + 0.5, oz + 0.5, 0, 0};
        double cx = (b.minX() + b.maxX()) / 2.0;
        double cz = (b.minZ() + b.maxZ()) / 2.0;
        double h = b.maxY();
        double d = Math.max(Math.max(b.getXSpan(), b.getZSpan()), h) * 0.75 + 5;
        double[] front = {cx - d * 0.55, h * 0.45 + d * 0.2, b.minZ() - d * 0.75, cx, h * 0.35, cz};
        int shot = 0;
        for (double target : new double[] {0.15, 0.35, 0.55, 0.75, 0.95, 2.0}) {
            steps.add(Step.until(() -> {
                Town t = town[0];
                if (t == null || g[0] == Integer.MIN_VALUE) {
                    return false;
                }
                c[2] = g[0];
                if (t.projects().isEmpty()) {
                    return true;
                }
                return target <= 1.0 && t.projects().getFirst().fraction() >= target;
            }, 60000));
            steps.add(Step.command("tick freeze"));
            steps.add(at(c, front));
            steps.add(Step.waitTicks(30));
            steps.add(Step.waitForChunks(400));
            steps.add(Step.screenshot("builder_" + type.id() + "_" + shot + "_site"));
            // nah am Baumeister (schräg von außen und etwas über ihm)
            steps.add(Step.server(level -> {
                net.minecraft.world.entity.Entity e = level.getEntity(builder[0]);
                ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
                if (e == null) {
                    return;
                }
                double bx = e.getX() - (ox + cx + 0.5);
                double bz = e.getZ() - (oz + cz + 0.5);
                double len = Math.max(0.1, Math.sqrt(bx * bx + bz * bz));
                double px = e.getX() + bx / len * 4.5 + 1.5;
                double pz = e.getZ() + bz / len * 4.5 - 1.0;
                double py = e.getY() + 2.6;
                double lx = e.getX() - px;
                double ly = e.getY() + 1.0 - (py + 1.62);
                double lz = e.getZ() - pz;
                float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
                float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
                player.teleportTo(level, px, py, pz, java.util.Set.of(), yaw, pitch, false);
            }));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("builder_" + type.id() + "_" + shot + "_close"));
            steps.add(Step.command("tick unfreeze"));
            shot++;
        }
        steps.add(Step.command("tick rate 20"));
    }

    /**
     * Seit 1.0 Beta 13: Dem Baumeister gehen die Baustoffe aus. Im Lager liegt nur ein knappes Drittel von allem; er baut, bis
     * es ausgeht, und wartet dann am Lager. Aufnahmen: der fehlende Baustoff über seinem Kopf (nah, weiter weg, bei Nacht), die
     * Nachricht im Chat, das Stadtfenster mit der Zeile „Fehlt:“ (und dem Hinweis beim Darüberfahren) – und wie das Bild
     * verschwindet, sobald alles im Lager liegt.
     */
    static void builderLack(Deque<Step> steps) {
        BuildingType type = BuildingType.TOWNHOUSE;
        int ox = 520;
        int oz = -420;
        int[] g = {Integer.MIN_VALUE};
        Town[] town = {null};
        int[] builder = {-1};
        BlockPos[] chest = {null};
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 1500"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("tp @s " + ox + " 140 " + (oz - 20) + " 0 30"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int cx = (ox - 40) >> 4; cx <= (ox + 40) >> 4; cx++) {
                for (int cz = (oz - 40) >> 4; cz <= (oz + 40) >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            BlockState dirt = Blocks.DIRT.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = ox - 30; x <= ox + 30; x++) {
                for (int z = oz - 30; z <= oz + 30; z++) {
                    for (int dy = -4; dy <= 30; dy++) {
                        level.setBlock(new BlockPos(x, y + dy, z), dy < -1 ? dirt : dy == -1 ? grass : air, Block.UPDATE_CLIENTS);
                    }
                }
            }
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos banner = new BlockPos(ox - 12, y, oz - 14);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(player, level, banner);
            Town t = Towns.of(level.getServer()).byOwner(player.getUUID());
            CitizenEntity c = TownManager.spawnCitizen(level, t, Profession.BUILDER);
            builder[0] = c == null ? -1 : c.getId();
            int[] part = type.costs().clone();
            for (int i = 0; i < part.length; i++) {
                part[i] = part[i] * 3 / 10;
            }
            chest[0] = banner.offset(2, 0, 1);
            io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage.supply(level, chest[0], part);
            TownManager.startProject(level, t, type, new BlockPos(ox, y, oz), Rotation.NONE);
            town[0] = t;
            g[0] = y;
        }));
        steps.add(Step.until(() -> g[0] != Integer.MIN_VALUE, 600));
        steps.add(Step.command("tick rate 80"));
        // bauen, bis etwas ausgeht – dann wartet er am Lager
        steps.add(Step.until(() -> {
            Town t = town[0];
            if (t == null || t.projects().isEmpty()) {
                return false;
            }
            Town.Project p = t.projects().getFirst();
            return p.waiting != null || p.waitingItem != null;
        }, 60000));
        steps.add(Step.command("tick rate 20"));
        steps.add(Step.waitTicks(60));
        double[][] shots = {{3.4, 0.55, 50}, {7.5, 2.2, 35}};
        String[] names = {"builder_lack_close", "builder_lack_far"};
        for (int s = 0; s < shots.length; s++) {
            double[] shot = shots[s];
            steps.add(Step.server(level -> look(level, builder[0], shot[0], shot[1], shot[2])));
            steps.add(Step.waitTicks(25));
            steps.add(Step.waitForChunks(300));
            steps.add(Step.screenshot(names[s]));
        }
        // bei Nacht: das Bild leuchtet aus sich heraus
        steps.add(Step.command("time set 18000"));
        steps.add(Step.server(level -> look(level, builder[0], 3.4, 0.55, 50)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("builder_lack_night"));
        steps.add(Step.command("time set 1500"));
        // die Nachricht im Chat (erst wenn der Server weiß, dass der Chat wieder an ist: dann noch einmal von vorn warten lassen)
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            Town.Project p = town[0].projects().getFirst();
            p.waiting = null;
            p.waitingItem = null;
        }));
        steps.add(Step.until(() -> {
            Town.Project p = town[0].projects().getFirst();
            return p.waiting != null || p.waitingItem != null;
        }, 600));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.gui.openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod.MESSAGE)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("builder_lack_chat"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        // das Stadtfenster: „Fehlt:“ an der Baustelle, beim Darüberfahren alles mit Menge
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            TownActions.open(player, town[0], new BlockPos(ox - 12, g[0], oz - 14));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TownScreen, 100));
        steps.add(Step.once(minecraft -> {
            Showcase.parkMouse(minecraft);
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                screen.selectTab(0);
            }
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("builder_lack_ui"));
        steps.add(Step.once(minecraft -> hover(minecraft, 9 + 158 + 40, 52 + 4 + 13 + 29 + 3)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("builder_lack_ui_tooltip"));
        steps.add(Step.once(minecraft -> {
            Showcase.parkMouse(minecraft);
            minecraft.gui.setScreen(null);
        }));
        steps.add(Step.hud(false));
        // alles ins Lager: er holt es, und das Bild über seinem Kopf verschwindet
        steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage.supply(level, chest[0], type.costs())));
        steps.add(Step.until(() -> {
            Town t = town[0];
            return t != null && (t.projects().isEmpty() || t.projects().getFirst().waiting == null && t.projects().getFirst().waitingItem == null);
        }, 2000));
        steps.add(Step.waitTicks(200));
        // die Baustelle von vorn (wie in der Vorführung „builder“): er baut weiter, über ihm schwebt nichts mehr
        BoundingBox b = type.blueprint().bounds();
        double cx = (b.minX() + b.maxX()) / 2.0;
        double cz = (b.minZ() + b.maxZ()) / 2.0;
        double h = b.maxY();
        double d = Math.max(Math.max(b.getXSpan(), b.getZSpan()), h) * 0.75 + 5;
        double[] site = {ox + 0.5, oz + 0.5, 0, 0};
        steps.add(Step.once(minecraft -> site[2] = g[0]));
        steps.add(at(site, new double[] {cx - d * 0.55, h * 0.45 + d * 0.2, b.minZ() - d * 0.75, cx, h * 0.35, cz}));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.screenshot("builder_lack_resolved"));
    }

    /**
     * Seit 1.0 Beta 13 (beim Testen gemeldet: „man steht im Rahmen“): der Rahmen eines Bauplans steht vor dem Spieler. Ein
     * Bürgerhaus und der große Thronsaal in der Hand, der Blick auf den Boden ein paar Schritte voraus – einmal aus den eigenen
     * Augen, einmal von hinten über die Schulter (F5).
     */
    static void planFront(Deque<Step> steps) {
        int ox = 640;
        int oz = -540;
        int[] g = {Integer.MIN_VALUE};
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 1500"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("tp @s " + ox + " 140 " + oz + " 180 30"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int cx = (ox - 40) >> 4; cx <= (ox + 40) >> 4; cx++) {
                for (int cz = (oz - 40) >> 4; cz <= (oz + 40) >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            BlockState dirt = Blocks.DIRT.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = ox - 34; x <= ox + 34; x++) {
                for (int z = oz - 40; z <= oz + 20; z++) {
                    for (int dy = -4; dy <= 30; dy++) {
                        level.setBlock(new BlockPos(x, y + dy, z), dy < -1 ? dirt : dy == -1 ? grass : air, Block.UPDATE_CLIENTS);
                    }
                }
            }
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos banner = new BlockPos(ox + 6, y, oz + 6);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.NORTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(player, level, banner);
            player.getInventory().setSelectedSlot(0);
            player.getInventory().setItem(0, io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.of(BuildingType.TOWNHOUSE));
            g[0] = y;
        }));
        steps.add(Step.until(() -> g[0] != Integer.MIN_VALUE, 600));
        String[] names = {"plan_front_townhouse", "plan_front_hall"};
        for (int k = 0; k < 2; k++) {
            int kk = k;
            if (k == 1) {
                steps.add(Step.server(level -> level.getServer().getPlayerList().getPlayers().getFirst().getInventory().setItem(0,
                        io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.of(BuildingType.THRONE_HALL))));
            }
            // Blick nach Norden auf den Boden, gut drei Schritte voraus
            steps.add(Step.once(minecraft -> {
                minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                minecraft.player.getInventory().setSelectedSlot(0);
                minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.1f %d %.1f 180 %d", ox + 0.5, g[0], oz + 0.5,
                        kk == 0 ? 26 : 22));
            }));
            steps.add(Step.waitTicks(30));
            steps.add(Step.waitForChunks(400));
            // der Rahmen erscheint nur mit eingeblendeter Oberfläche (wie im Spiel); die Ankündigung des Reichs wegnehmen
            steps.add(Step.hud(true));
            steps.add(Step.command("title @s clear"));
            steps.add(Step.waitTicks(10));
            steps.add(Step.once(minecraft -> minecraft.gui.toastManager().clear()));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(names[k] + "_eyes"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(15));
            steps.add(Step.screenshot(names[k] + "_behind"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
            steps.add(Step.hud(false));
        }
    }

    /**
     * Seit 1.0 Beta 13 (beim Testen gemeldet: „Dorfbewohner können keine Zauntore öffnen“): Ein Bürger geht aus einem
     * umzäunten Feld hinaus – er öffnet das Zauntor, geht hindurch und schließt es hinter sich. Aufnahmen: vorher (Tor zu), im
     * Tor (offen) und danach (wieder zu).
     */
    static void gateWalk(Deque<Step> steps) {
        int ox = 760;
        int oz = -660;
        int[] g = {Integer.MIN_VALUE};
        int[] walker = {-1};
        BlockPos[] gate = {null};
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 1500"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("tp @s " + ox + " 140 " + oz + " 0 30"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int cx = (ox - 30) >> 4; cx <= (ox + 30) >> 4; cx++) {
                for (int cz = (oz - 30) >> 4; cz <= (oz + 30) >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
            for (int x = ox - 20; x <= ox + 20; x++) {
                for (int z = oz - 20; z <= oz + 20; z++) {
                    for (int dy = -4; dy <= 20; dy++) {
                        level.setBlock(new BlockPos(x, y + dy, z), dy < -1 ? Blocks.DIRT.defaultBlockState()
                                : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            // ein kleines umzäuntes Feld (7 × 7) mit Weizen, das Tor in der Mitte der Südseite
            java.util.List<BlockPos> ring = new java.util.ArrayList<>();
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos p = new BlockPos(ox + dx, y, oz + dz);
                    if (Math.abs(dx) == 3 || Math.abs(dz) == 3) {
                        ring.add(p);
                    } else if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && !(dx == 0 && dz == 0)) {
                        level.setBlock(p.below(), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(p, Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7),
                                Block.UPDATE_ALL);
                    }
                }
            }
            gate[0] = new BlockPos(ox, y, oz + 3);
            for (BlockPos p : ring) {
                level.setBlock(p, p.equals(gate[0]) ? Blocks.SPRUCE_FENCE_GATE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, Direction.SOUTH) : Blocks.SPRUCE_FENCE.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
            for (BlockPos p : ring) {
                level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), Block.UPDATE_ALL);
            }
            CitizenEntity c = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.COMMAND);
            if (c != null) {
                c.snapTo(ox - 2 + 0.5, y, oz - 2 + 0.5, 180.0f, 0.0f);
                c.setProfession(Profession.FARMER);
                level.addFreshEntity(c);
                c.goalSelector.removeAllGoals(goal -> !(goal instanceof io.github.sirschrolli.kingdomsatwar.entity.FenceGates.OpenGoal));
                walker[0] = c.getId();
            }
            g[0] = y;
        }));
        steps.add(Step.until(() -> g[0] != Integer.MIN_VALUE, 600));
        // von Südwesten auf das Tor
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f %.1f %.1f", ox - 4.5, g[0] + 2.6, oz + 9.0, -150.0f, 22.0f))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(300));
        steps.add(Step.screenshot("gate_before"));
        // er will hinaus (vor das Tor, ein Stück weiter)
        steps.add(Step.server(level -> {
            if (level.getEntity(walker[0]) instanceof CitizenEntity c) {
                c.getNavigation().moveTo(ox + 0.5, g[0], oz + 8.5, 0.6);
            }
        }));
        steps.add(Step.until(() -> {
            net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
            return level != null && gate[0] != null && level.getBlockState(gate[0]).getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock
                    && level.getBlockState(gate[0]).getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN);
        }, 600));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("gate_open"));
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot("gate_after"));
    }

    /**
     * Seit 1.0 Beta 13 (beim Testen gemeldet: „in den eigenen Siedlungen haben die Bewohner keine Tagesabläufe“): Nach dem
     * Feierabend am Nachmittag treffen sich die Bürger am Banner. Sechs Bürger verschiedener Berufe, kurz nach drei Uhr.
     */
    static void routine(Deque<Step> steps) {
        int ox = 880;
        int oz = -780;
        int[] g = {Integer.MIN_VALUE};
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 8000"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("tp @s " + ox + " 140 " + oz + " 0 30"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int cx = (ox - 30) >> 4; cx <= (ox + 30) >> 4; cx++) {
                for (int cz = (oz - 30) >> 4; cz <= (oz + 30) >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
            for (int x = ox - 24; x <= ox + 24; x++) {
                for (int z = oz - 24; z <= oz + 24; z++) {
                    for (int dy = -4; dy <= 20; dy++) {
                        boolean path = Math.abs(x - ox) <= 6 && Math.abs(z - oz) <= 6;
                        level.setBlock(new BlockPos(x, y + dy, z), dy < -1 ? Blocks.DIRT.defaultBlockState()
                                : dy == -1 ? (path ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState())
                                : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos banner = new BlockPos(ox, y, oz);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(player, level, banner);
            Town t = Towns.of(level.getServer()).byOwner(player.getUUID());
            Profession[] who = {Profession.FARMER, Profession.LUMBERJACK, Profession.MINER, Profession.SMITH, Profession.MERCHANT,
                    Profession.GLASSBLOWER};
            for (int i = 0; i < who.length; i++) {
                CitizenEntity c = TownManager.spawnCitizen(level, t, who[i]);
                if (c != null) {
                    double a = i * Math.PI * 2.0 / who.length;
                    c.teleportTo(ox + 0.5 + Math.cos(a) * 14.0, y, oz + 0.5 + Math.sin(a) * 14.0);
                }
            }
            g[0] = y;
        }));
        steps.add(Step.until(() -> g[0] != Integer.MIN_VALUE, 600));
        // Feierabend: kurz nach drei – alle kommen zum Banner
        steps.add(Step.command("time set " + (CitizenEntity.WORK_UNTIL + 100)));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f %.1f %.1f", ox - 7.5, g[0] + 4.5, oz + 10.5, -145.0f, 22.0f))));
        steps.add(Step.waitTicks(500));
        steps.add(Step.waitForChunks(300));
        steps.add(Step.screenshot("routine_gather"));
        steps.add(Step.waitTicks(300));
        steps.add(Step.screenshot("routine_gather_2"));
    }

    /**
     * Stellt die Kamera schräg vor den Bürger ({@code dist} Blöcke weit, {@code angle} Grad aus seiner Blickrichtung gedreht,
     * die Augen {@code above} Blöcke über seinem Kopf) und richtet sie auf seinen Kopf und das, was darüber schwebt.
     */
    private static void look(ServerLevel level, int id, double dist, double above, double angle) {
        net.minecraft.world.entity.Entity e = level.getEntity(id);
        ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
        if (e == null) {
            return;
        }
        double yaw = Math.toRadians(e.getYRot() + angle);
        double px = e.getX() - Math.sin(yaw) * dist;
        double pz = e.getZ() + Math.cos(yaw) * dist;
        double eye = e.getY() + e.getBbHeight() + above;
        double lx = e.getX() - px;
        double ly = e.getY() + e.getBbHeight() + 0.45 - eye;
        double lz = e.getZ() - pz;
        float camYaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
        float camPitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
        player.teleportTo(level, px, eye - 1.62, pz, java.util.Set.of(), camYaw, camPitch, false);
    }

    /**
     * Die Siedlung im Spiel: Stadtbanner, Gebäude, Bürger aller Berufe (vorn und hinten, bei der Arbeit), dazu das
     * Stadtfenster mit allen Reitern und das Handelsfenster des Händlers.
     */
    static void town(Deque<Step> steps) {
        int ox = -240;
        int oz = 240;
        int[] g = {Integer.MIN_VALUE};
        int[] merchant = {-1};
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 1500"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("tp @s " + ox + " 140 " + (oz + 30) + " 180 30"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int cx = (ox - 40) >> 4; cx <= (ox + 70) >> 4; cx++) {
                for (int cz = (oz - 40) >> 4; cz <= (oz + 50) >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            BlockState dirt = Blocks.DIRT.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = ox - 36; x <= ox + 66; x++) {
                for (int z = oz - 36; z <= oz + 46; z++) {
                    for (int dy = -4; dy <= 32; dy++) {
                        BlockPos p = new BlockPos(x, y + dy, z);
                        level.setBlock(p, dy < -1 ? dirt : dy == -1 ? grass : air, Block.UPDATE_CLIENTS);
                    }
                }
            }
            g[0] = y;
            KingdomsAtWar.LOGGER.info("[Showcase] Siedlung auf Höhe {}", y);
        }));
        steps.add(Step.until(() -> g[0] != Integer.MIN_VALUE, 600));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos banner = new BlockPos(ox, g[0], oz);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(player, level, banner);
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            TownManager.buildInstantly(level, town, BuildingType.HOUSE, new BlockPos(ox - 13, g[0], oz - 8), Rotation.CLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.FIELD, new BlockPos(ox + 14, g[0], oz - 10), Rotation.NONE);
            TownManager.buildInstantly(level, town, BuildingType.SMITHY, new BlockPos(ox - 14, g[0], oz + 8), Rotation.CLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.MARKET, new BlockPos(ox + 1, g[0], oz - 16), Rotation.NONE);
            TownManager.buildInstantly(level, town, BuildingType.TOWNHOUSE, new BlockPos(ox + 13, g[0], oz + 6), Rotation.COUNTERCLOCKWISE_90);
            for (Profession p : new Profession[] {Profession.BUILDER, Profession.FARMER, Profession.SMITH, Profession.MERCHANT,
                    Profession.MERCHANT}) {
                CitizenEntity c = TownManager.spawnCitizen(level, town, p);
                if (c != null && p == Profession.MERCHANT && merchant[0] < 0) {
                    merchant[0] = c.getId();
                }
            }
            Coins.give(player, 2345);
            io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage.supply(level, banner.offset(2, 0, -1), BuildingType.HOUSE.costs());
            // Essen im Lager: Brot, Möhren und Braten für gut eine Woche
            if (level.getBlockEntity(banner.offset(2, 0, -1)) instanceof net.minecraft.world.Container pantry) {
                net.minecraft.world.item.ItemStack[] food = {new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 24),
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CARROT, 16),
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COOKED_BEEF, 8)};
                int next = 0;
                for (int i = 0; i < pantry.getContainerSize() && next < food.length; i++) {
                    if (pantry.getItem(i).isEmpty()) {
                        pantry.setItem(i, food[next++]);
                    }
                }
            }
            TownManager.placeProject(player, BuildingType.HOUSE, new BlockPos(ox + 1, g[0], oz + 12), Rotation.NONE);
            // Reihen mit allen Bürgern (je Gesicht eine Reihe, Blick nach Süden)
            for (int v = 0; v < 3; v++) {
                for (Profession p : Profession.values()) {
                    CitizenEntity c = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.COMMAND);
                    c.setProfession(p);
                    c.setVariant(v);
                    c.setNoAi(true);
                    c.setCustomName(net.minecraft.network.chat.Component.literal(p.id() + " " + (v + 1)));
                    double x = ox + 30 + v * 20 + p.ordinal() * 2 + 0.5;
                    c.snapTo(x, g[0], oz + 30.5, 0.0f, 0.0f);
                    c.setYBodyRot(0.0f);
                    c.setYHeadRot(0.0f);
                    level.addFreshEntity(c);
                }
            }
            // zwei bei der Arbeit (Werkzeug in der Hand)
            for (Profession p : new Profession[] {Profession.LUMBERJACK, Profession.MINER}) {
                CitizenEntity c = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.COMMAND);
                c.setProfession(p);
                c.setNoAi(true);
                c.setWorking(true);
                c.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, p.workItem());
                c.snapTo(ox + 36 + p.ordinal() * 2 + 0.5, g[0], oz + 38.5, 0.0f, 0.0f);
                c.setYBodyRot(0.0f);
                c.setYHeadRot(0.0f);
                level.addFreshEntity(c);
            }
        }));
        steps.add(Step.waitTicks(60));
        // Reihen von vorn und hinten
        for (int v = 0; v < 3; v++) {
            double cx = ox + 30 + v * 20 + 7.5;
            steps.add(Step.command(String.format(Locale.ROOT, "tp @s %.1f %d %.1f 180 8", cx, g[0] == Integer.MIN_VALUE ? 100 : 0, oz + 38.5)));
            int vv = v;
            steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                    "tp @s %.1f %.1f %.1f 180 8", ox + 30 + vv * 20 + 7.5, g[0] + 1.2, oz + 38.0))));
            steps.add(Step.waitTicks(30));
            steps.add(Step.waitForChunks(300));
            steps.add(Step.screenshot("citizens_front_" + (v + 1)));
            steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                    "tp @s %.1f %.1f %.1f 0 8", ox + 30 + vv * 20 + 7.5, g[0] + 1.2, oz + 23.0))));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("citizens_back_" + (v + 1)));
        }
        // nah: Bauer, Bergmann und Händler (Hut, Lampe, Barett mit Feder)
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f 160 12", ox + 34.5, g[0] + 1.9, oz + 33.8))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("citizens_close_1"));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f 200 12", ox + 82.5, g[0] + 1.9, oz + 33.8))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("citizens_close_women"));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f 0 15", ox + 80.5, g[0] + 2.0, oz + 27.0))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("citizens_back_women_close"));
        // die Siedlung von oben und das Banner
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f 180 35", ox + 0.5, g[0] + 18.0, oz + 34.0))));
        steps.add(Step.waitTicks(100));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.screenshot("town_overview"));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f 153 15", ox + 2.5, g[0] + 0.8, oz + 4.5))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("town_banner"));
        // Baumeister an der Baustelle
        steps.add(Step.waitTicks(300));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f 200 25", ox - 4.0, g[0] + 6.0, oz + 22.0))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("town_builder_working"));
        steps.add(Step.waitTicks(400));
        steps.add(Step.screenshot("town_builder_working_2"));
        // Stadtfenster mit allen Reitern
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                "tp @s %.1f %.1f %.1f 180 10", ox + 0.5, g[0] + 0.5, oz + 5.0))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            TownActions.open(player, town, new BlockPos(ox, g[0], oz));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TownScreen, 100));
        steps.add(Step.once(Showcase::parkMouse));
        String[] tabs = {"overview", "hire", "residents", "build", "council", "crown"};
        for (int i = 0; i < tabs.length; i++) {
            int index = i;
            steps.add(Step.once(minecraft -> {
                if (minecraft.gui.screen() instanceof TownScreen screen) {
                    screen.selectTab(index);
                }
            }));
            steps.add(Step.waitTicks(6));
            steps.add(Step.screenshot("town_ui_" + tabs[i]));
        }
        // Tooltip über einem Bauplan
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                screen.selectTab(3);
            }
            hover(minecraft, 9 + 2 + 75 + 30, 52 + 15 + 44 + 20);
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("town_ui_build_tooltip"));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                screen.selectTab(1);
            }
            hover(minecraft, 9 + 2 + 40, 52 + 15 + 10);
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("town_ui_hire_tooltip"));
        steps.add(Step.once(minecraft -> {
            Showcase.parkMouse(minecraft);
            minecraft.gui.setScreen(null);
        }));
        // Handelsfenster des Händlers
        steps.add(Step.server(level -> {
            if (level.getEntity(merchant[0]) instanceof CitizenEntity m) {
                ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
                m.setNoAi(true);
                player.teleportTo(m.getX() + 2.0, m.getY(), m.getZ() + 0.5);
                Trading.open(player, m);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.town.TradeScreen, 100));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("town_ui_trade"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }

    /** Mauszeiger auf eine Stelle des Fensters (in Fensterkoordinaten der Oberfläche, links oben = 0). */
    static void hover(Minecraft minecraft, int guiX, int guiY) {
        int left = (minecraft.getWindow().getGuiScaledWidth() - 320) / 2;
        int top = (minecraft.getWindow().getGuiScaledHeight() - 210) / 2;
        double scale = minecraft.getWindow().getGuiScale();
        try {
            for (String name : new String[] {"xpos", "ypos"}) {
                java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, name.equals("xpos") ? (left + guiX) * scale : (top + guiY) * scale);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Blick von innen (vom Eingang zur Rückwand), wo es ein Inneres gibt. */
    private static double[] interior(BuildingType type, BoundingBox b) {
        return switch (type) {
            case HOUSE -> new double[] {1.5, 1, -2, -1.5, 1.5, 3};
            case LUMBER_HUT -> new double[] {1.5, 1, -1, -1.5, 1.2, 2};
            case SMITHY -> new double[] {2.5, 1, -3.5, -3, 1.5, 0};
            case MINE -> new double[] {2.5, -11, 0.5, 0, -10.5, -3.5};
            case TAVERN -> new double[] {2.5, 1, -4, -2, 1.5, 3};
            case TOWNHOUSE -> new double[] {1.5, 1, -3, -1.5, 2, 2};
            case BARRACKS -> new double[] {3.5, 1, -3, -2, 1.5, 2};
            case MAP_HOUSE -> new double[] {1.5, 1, -2, -0.5, 1, 2};
            case THRONE_HALL -> new double[] {0, 1, -9, 0, 4, 8};
            default -> null;
        };
    }

    private static Step at(double[] c, double[] v) {
        return Step.once(minecraft -> {
            double dx = v[0];
            double dy = v[1];
            double dz = v[2];
            double lx = v[3] - dx;
            double ly = v[4] - (dy + 1.62);
            double lz = v[5] - dz;
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                    c[0] + dx, c[2] + dy, c[1] + dz, yaw, pitch));
        });
    }
}
