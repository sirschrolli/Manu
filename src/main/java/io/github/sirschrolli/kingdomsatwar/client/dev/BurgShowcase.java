package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.town.TownScreen;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.CastleGrid;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.item.BlueprintItem;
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
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code burg}, seit 3.2.0): eine Siedlung in der flachen Testwelt, rings um das Stadtbanner ein Mauerring aus den
 * Bausteinen des Burgplans – acht Türme (eckig und rund), Mauern, eine davon mit Treppe, das Torhaus im Süden; auf dem Wehrgang
 * Bogenschützen. Eine Lücke im Osten bleibt offen: Dort rastet der Burgplan in der Hand ein. Die Bilder: der Ring von oben, das
 * Torhaus von draußen, der Wehrgang, der runde Turm vom Hof aus (links die Mauertreppe), ein Eckturm von draußen, der Hof mit dem
 * Torhaus von innen, der Ausblick von einem Eckturm, die Vorschau beim Aufstellen und das Stadtfenster mit dem Burgplan.
 */
final class BurgShowcase {
    private static final int OX = 260;
    private static final int OZ = -2600;
    /** Die Bausteine des Rings: Entwurf, Stelle in halben Rastern vom Banner (die Lücke im Osten bei 2, 1 bleibt offen). */
    private static final int[][] RING = {
            {0, -2, -2}, {1, 0, -2}, {0, 2, -2}, {1, 2, 0}, {0, 2, 2}, {1, 0, 2}, {0, -2, 2}, {1, -2, 0},
            {3, -1, -2}, {2, 1, -2}, {2, 2, -1}, {4, 1, 2}, {2, -1, 2}, {2, -2, 1}, {2, -2, -1}};

    private BurgShowcase() {}

    private static final class Stage {
        BlockPos banner;
        boolean ready;
    }

    static void castle(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 4500", "weather clear",
                "gamemode spectator", "gamerule max_block_modifications 4000000"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + OX + " " + (Showcase.ground + 40) + " " + (OZ + 40) + " 180 30"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> build(level, stage)));
        steps.add(Step.until(() -> stage.ready, 8000));
        int p = CastleGrid.PITCH;

        // der Ring von oben (schräg von Südosten), etwas herangeholt
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(52)));
        steps.add(at(stage, p + 20, 32, p + 24, -2, 3, -3));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("burg_ring"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        // das Torhaus von draußen
        steps.add(at(stage, p / 2 - 7, 3.5, p + 15, p / 2, 6, p));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_tor"));
        // auf dem Wehrgang: an den Zinnen entlang zum Eckturm
        steps.add(at(stage, 5, 8.7, -p + 0.4, p - 4, 8.2, -p + 0.4));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_wehrgang"));
        // der runde Turm in der Mitte der Nordmauer, vom Hof aus (zwischen Stadthaus und Wohnhaus hindurch)
        steps.add(at(stage, 0.5, 2.2, -8, 0, 9.5, -p));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_rundturm"));
        // ein Eckturm von draußen, mit seiner Pforte
        steps.add(at(stage, p + 16, 5, -p - 16, p, 8, -p));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_eckturm"));
        // der Hof: der Weg zum Torhaus mit offenen Torflügeln, links der Eckturm, rechts der runde Turm
        steps.add(at(stage, 12.5, 2.6, 3, p / 2, 5, p));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_hof"));
        // Ausblick vom Eckturm im Nordosten über die Zinnen auf Hof und Siedlung
        steps.add(at(stage, p - 1.9, 16.8, -p + 1.9, 1, 2, 10));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_ausblick"));

        // die Vorschau: mit dem Burgplan (Mauerstück) in der Hand auf die Lücke im Osten zielen
        steps.add(Step.command("gamemode creative"));
        // die Lücke liegt gut 15 Blöcke entfernt: weiter greifen, damit die ganze Mauer ins Bild passt (die Vorschau ist dieselbe)
        steps.add(Step.command("attribute @s minecraft:block_interaction_range base set 48"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            player.getInventory().clearContent();
            if (town != null) {
                player.getInventory().setItem(0, BlueprintItem.castle(town, 2));
            }
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(look(stage, 4.0, 0.0, 12.0, p - 2, -0.5, p / 2));
        // die Heldenleiste (+25 fürs Bauen) blendet sich nach gut fünf Sekunden aus
        steps.add(Step.waitTicks(110));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("burg_vorschau"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.server(level -> level.getServer().getPlayerList().getPlayers().getFirst().getInventory().clearContent()));

        // das Stadtfenster: der Burgplan unter „Bauen“
        steps.add(look(stage, 0.5, 0.0, 4.5, 0.5, 1.0, 0.5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            if (town != null) {
                TownActions.open(player, town, stage.banner);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TownScreen, 100));
        // erst wenn das Fenster offen ist und die Maus losgelassen (sie springt dabei in die Mitte), auf die Karte zeigen
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                screen.selectTab(3);
            }
            TownScreen.selectBuildPage(BuildingType.CASTLE.page());
        }));
        steps.add(Step.waitTicks(5));
        // seit 3.2.1 liegt der Burgplan auf der Seite „Burg und Garten“ (dort die erste Karte)
        int card = 0;
        steps.add(Step.once(minecraft -> TownShowcase.hover(minecraft, 9 + 2 + (card % 5) * 60 + 29, 52 + 15 + (card / 5) * 44 + 20)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> TownShowcase.hover(minecraft, 9 + 2 + (card % 5) * 60 + 29, 52 + 15 + (card / 5) * 44 + 20)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("burg_fenster"));
        steps.add(Step.once(minecraft -> {
            Showcase.parkMouse(minecraft);
            minecraft.gui.setScreen(null);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.quit());
    }

    /**
     * Eine Wiese in der flachen Testwelt; die Siedlung mit Stadtbanner (so viele Bürger, dass sie ein Dorf ist), ein paar Häuser
     * und der Markt im Hof; rundum der Mauerring aus den Bausteinen; Bogenschützen auf dem Wehrgang; ein Weg durch das Tor.
     */
    private static void build(ServerLevel level, Stage stage) {
        long started = System.currentTimeMillis();
        int g = Showcase.ground;
        BlockPos banner = new BlockPos(OX, g, OZ);
        stage.banner = banner;
        int r = 64;
        for (int cx = (OX - r) >> 4; cx <= (OX + r) >> 4; cx++) {
            for (int cz = (OZ - r) >> 4; cz <= (OZ + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = OX - r; x <= OX + r; x++) {
            for (int z = OZ - r; z <= OZ + r; z++) {
                for (int dy = -4; dy <= 30; dy++) {
                    level.setBlock(pos.set(x, g + dy, z), dy < -1 ? dirt : dy == -1 ? grass : air, Block.UPDATE_CLIENTS | 16);
                }
            }
        }
        // der Weg vom Banner schräg hinüber zum Tor und hinaus
        int p = CastleGrid.PITCH;
        for (int z = 2; z <= p + 18; z++) {
            int shift = z < p - 4 ? (p - 4 - z) * (p / 2) / (p - 4) : 0;
            for (int x = -1; x <= 1; x++) {
                level.setBlock(pos.set(OX + p / 2 + x - shift, g - 1, OZ + z), Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
            }
        }
        // die Siedlung
        ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
        BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
        level.setBlock(banner, lower, Block.UPDATE_ALL);
        level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        TownManager.placeBanner(player, level, banner);
        Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
        if (town == null) {
            KingdomsAtWar.LOGGER.error("[Showcase] Burg: keine Siedlung");
            stage.ready = true;
            return;
        }
        TownManager.buildInstantly(level, town, BuildingType.TOWNHOUSE, banner.offset(-11, 0, -9), Rotation.CLOCKWISE_180);
        TownManager.buildInstantly(level, town, BuildingType.HOUSE, banner.offset(11, 0, -10), Rotation.CLOCKWISE_180);
        TownManager.buildInstantly(level, town, BuildingType.MARKET, banner.offset(-11, 0, 9), Rotation.CLOCKWISE_90);
        TownManager.buildInstantly(level, town, BuildingType.WELL, banner.offset(5, 0, 5), Rotation.NONE);
        // so viele Bürger, dass die Siedlung ein Dorf ist (sie stehen still: am Markt, am Brunnen, am Tor)
        double[][] spots = {{-7.5, 6.5}, {-8.5, 11.5}, {8.5, 9.5}, {3.5, 9.5}, {13.5, 16.5}, {-3.5, -4.5}, {2.5, -6.5}, {-14.5, 0.5}};
        Profession[] jobs = {Profession.MERCHANT, Profession.FARMER, Profession.FARMER, Profession.BUILDER, Profession.SMITH, Profession.MINER,
                Profession.LUMBERJACK, Profession.BUILDER};
        for (int i = 0; i < spots.length; i++) {
            CitizenEntity c = TownManager.spawnCitizen(level, town, jobs[i]);
            if (c != null) {
                c.setNoAi(true);
                float yaw = (float) (i * 47 % 360);
                c.snapTo(OX + spots[i][0], g, OZ + spots[i][1], yaw, 0.0f);
                c.setYBodyRot(yaw);
                c.setYHeadRot(yaw);
            }
        }
        // der Mauerring
        int h = p / 2;
        for (int[] piece : RING) {
            CastleGrid.Spot spot = CastleGrid.snap(piece[0], banner.offset(piece[1] * h, 0, piece[2] * h), banner, g, OX, OZ);
            TownManager.buildInstantly(level, town, BuildingType.CASTLE, piece[0], spot.origin(), spot.rotation());
        }
        // Bogenschützen auf dem Wehrgang und auf einem Turm
        archer(level, player, banner.offset(10, 7, -p), 180.0f);
        archer(level, player, banner.offset(17, 7, -p + 1), 180.0f);
        archer(level, player, banner.offset(-p + 1, 7, 9), 90.0f);
        archer(level, player, banner.offset(p / 2 + 5, 7, p), 0.0f);
        archer(level, player, banner.offset(p + 1, 13, -p - 1), 225.0f);
        Coins.give(player, 3000);
        KingdomsAtWar.LOGGER.info("[Showcase] Burg bei {}: Stufe {}, {} Bauten, {} ms", banner, town.tier(), town.buildings().size(),
                System.currentTimeMillis() - started);
        stage.ready = true;
    }

    private static void archer(ServerLevel level, ServerPlayer owner, BlockPos at, float yaw) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.ARCHER).get().create(level, EntitySpawnReason.COMMAND);
        if (soldier == null) {
            return;
        }
        soldier.equip();
        soldier.giveRandomName();
        soldier.setNoAi(true);
        soldier.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0f);
        soldier.setYBodyRot(yaw);
        soldier.setYHeadRot(yaw);
        soldier.setOwner(owner);
        level.addFreshEntity(soldier);
    }

    private static Vec3 local(Stage stage, double x, double y, double z) {
        return new Vec3(stage.banner.getX() + x + 0.5, stage.banner.getY() + y, stage.banner.getZ() + z + 0.5);
    }

    /** Kamera (Augenhöhe) am Punkt (dx, dy, dz) vom Banner, Blick auf (tx, ty, tz). */
    private static Step at(Stage stage, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            if (stage.banner == null) {
                return;
            }
            Vec3 eye = local(stage, dx, dy, dz);
            Vec3 look = local(stage, tx, ty, tz).subtract(eye);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw,
                    pitch));
        });
    }

    /** Der Spieler selbst steht (Füße) am Punkt (dx, dy, dz) vom Banner und schaut auf (tx, ty, tz). */
    private static Step look(Stage stage, double dx, double dy, double dz, double tx, double ty, double tz) {
        return at(stage, dx, dy + 1.62, dz, tx, ty, tz);
    }
}
