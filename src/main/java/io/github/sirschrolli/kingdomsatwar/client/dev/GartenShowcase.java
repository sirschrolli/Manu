package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.block.garden.RoseArchBlock;
import io.github.sirschrolli.kingdomsatwar.block.garden.TallDecorBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.town.TownScreen;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.registry.Gardens;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code garten}, seit 3.2.1): eine Siedlung (ein Marktflecken) auf einer Wiese, um ihr Banner drei Gärten – im Norden
 * der Rosengarten mit dem Rosenbogen als Eingang, im Westen der Kräutergarten, im Osten der Heckengarten mit dem Ritter –, im Süden
 * eine Allee mit den vier Statuen auf ihren Sockeln und Formschnitt dazwischen, dahinter ein Laubengang aus drei Rosenbögen und eine
 * kleine Gruppe Formschnitte. Die Bilder: der Rosengarten von oben, durch den Rosenbogen, der Springbrunnen, der Kräutergarten, der
 * Heckengarten, der Ritter, die Statuen, der Laubengang, der Formschnitt, eine Statue in der Hand (aus eigener Sicht und von vorn)
 * und das Stadtfenster mit der Seite „Burg und Garten“.
 */
final class GartenShowcase {
    private static final int OX = -380;
    private static final int OZ = -2600;

    private GartenShowcase() {}

    private static final class Stage {
        BlockPos banner;
        boolean ready;
    }

    static void gardens(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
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
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> paths(level, stage)));

        // erst einmal ringsum schauen: So sind alle Chunks gezeichnet und eingeblendet, bevor das erste Bild entsteht (sonst stünden in
        // der Ferne halb durchsichtige Bäume)
        steps.add(Step.waitForChunks(1500));
        for (double[] d : new double[][] {{0, -60}, {60, 0}, {0, 60}, {-60, 0}, {0, -60}}) {
            steps.add(at(stage, 0, 14, 0, d[0], 0, d[1]));
            steps.add(Step.waitTicks(50));
        }
        // der Rosengarten von schräg oben (Südosten)
        steps.add(at(stage, 7, 7, -5, 0, 0, -14));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("garten_rosen"));
        // durch den Rosenbogen auf den Löwenbrunnen
        steps.add(at(stage, 0.6, 1.9, -3.2, 0, 2.0, -14));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("garten_bogen"));
        // der Löwenbrunnen aus der Nähe
        steps.add(at(stage, 0.6, 3.0, -10.2, 0, 1.4, -14));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("garten_brunnen"));
        // der Kräutergarten von schräg oben (Nordosten)
        steps.add(at(stage, -8.5, 7.5, -8.5, -16, 0, 0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("garten_kraeuter"));
        // der Heckengarten von oben
        steps.add(at(stage, 8, 12, -9, 17, 0, 0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("garten_hecken"));
        // der Ritter in seiner Mitte
        steps.add(at(stage, 13.8, 2.6, -1.2, 17, 2.2, 0.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("garten_ritter"));
        // die Allee mit den vier Statuen, in der Mitte der Weg zum Laubengang
        steps.add(at(stage, 0, 2.1, 5.2, 0, 1.7, 10));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("garten_statuen"));
        // die drei Formschnitte
        steps.add(at(stage, -4, 1.6, 12.5, -6.5, 0.9, 15.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("garten_formschnitt"));

        // eine Statue in der Hand: von vorn und aus eigener Sicht
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Gardens.DRAGON_STATUE.get()));
            player.getInventory().setItem(1, new ItemStack(Gardens.KNIGHT_STATUE.get()));
            player.getInventory().setItem(2, new ItemStack(Gardens.KING_STATUE.get()));
            player.getInventory().setItem(3, new ItemStack(Gardens.LION_STATUE.get()));
            player.getInventory().setItem(4, new ItemStack(Gardens.STATUE_PEDESTAL.get()));
            player.getInventory().setItem(5, new ItemStack(Gardens.ROSE_ARCH.get()));
            player.getInventory().setItem(6, new ItemStack(Gardens.TOPIARY_BALL.get()));
            player.getInventory().setItem(7, new ItemStack(Gardens.TOPIARY_CONE.get()));
            player.getInventory().setItem(8, new ItemStack(Gardens.TOPIARY_TIERS.get()));
            // in der anderen Hand der Ritter (so sieht man beide Hände)
            player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Gardens.KNIGHT_STATUE.get()));
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(tp(stage, 0.5, 0, 6.5, 180.0f, 0.0f));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            minecraft.options.fov().set(38);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(body(35.0f));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("garten_hand_vorn"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(tp(stage, 0.5, 0, 4.0, 0.0f, 8.0f));
        // (die Heldenleiste fürs Bauen blendet sich erst aus)
        steps.add(Step.waitTicks(110));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("garten_hand"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));

        // das Stadtfenster: die Seite „Burg und Garten“, die Maus auf dem Rosengarten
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
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                screen.selectTab(3);
            }
            TownScreen.selectBuildPage(1);
        }));
        steps.add(Step.waitTicks(5));
        int card = 2;   // Burgplan, Kräutergarten, Rosengarten, Heckengarten
        steps.add(Step.once(minecraft -> TownShowcase.hover(minecraft, 9 + 2 + (card % 5) * 60 + 29, 52 + 15 + (card / 5) * 44 + 20)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> TownShowcase.hover(minecraft, 9 + 2 + (card % 5) * 60 + 29, 52 + 15 + (card / 5) * 44 + 20)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("garten_fenster"));
        steps.add(Step.once(minecraft -> {
            Showcase.parkMouse(minecraft);
            minecraft.gui.setScreen(null);
            TownScreen.selectBuildPage(0);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.quit());
    }

    /**
     * Eine Wiese; das Stadtbanner mit Wegen in alle vier Richtungen; die drei Gärten mit dem Eingang zum Banner; im Süden die Allee
     * der Statuen, der Laubengang und der Formschnitt; vierzehn Bürger (ein Marktflecken), die still stehen.
     */
    private static void build(ServerLevel level, Stage stage) {
        long started = System.currentTimeMillis();
        int g = Showcase.ground;
        BlockPos banner = new BlockPos(OX, g, OZ);
        stage.banner = banner;
        int r = 44;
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
                for (int dy = -4; dy <= 24; dy++) {
                    level.setBlock(pos.set(x, g + dy, z), dy < -1 ? dirt : dy == -1 ? grass : air, Block.UPDATE_CLIENTS | 16);
                }
            }
        }
        // ringsum Wiese und Wald (sattes Grün statt der gelben Ebene der Testwelt): Gras bis weit hinaus, ab 40 Blöcken Bäume
        int far = 128;
        for (int cx = (OX - far) >> 4; cx <= (OX + far) >> 4; cx++) {
            for (int cz = (OZ - far) >> 4; cz <= (OZ + far) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        for (int x = OX - far; x <= OX + far; x++) {
            for (int z = OZ - far; z <= OZ + far; z++) {
                if (Math.abs(x - OX) > r || Math.abs(z - OZ) > r) {
                    level.setBlock(pos.set(x, g - 1, z), grass, Block.UPDATE_CLIENTS | 16);
                }
            }
        }
        var forest = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getOrThrow(net.minecraft.world.level.biome.Biomes.FOREST);
        net.minecraft.server.commands.FillBiomeCommand.fill(level, banner.offset(-far, -8, -far), banner.offset(far, 40, far), forest);
        var features = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.FEATURE);
        var random = net.minecraft.util.RandomSource.create(3212L);
        for (int gx = -far + 4; gx <= far - 4; gx += 7) {
            for (int gz = -far + 4; gz <= far - 4; gz += 7) {
                int x = gx + random.nextInt(5) - 2;
                int z = gz + random.nextInt(5) - 2;
                double d = Math.sqrt(x * x + z * z);
                if (d < 42.0 || d < 60.0 && random.nextInt(4) != 0) {
                    continue;
                }
                int roll = random.nextInt(20);
                var tree = roll < 3 ? net.minecraft.data.worldgen.features.TreeFeatures.FANCY_OAK
                        : roll < 8 ? net.minecraft.data.worldgen.features.TreeFeatures.BIRCH : net.minecraft.data.worldgen.features.TreeFeatures.OAK;
                features.getOrThrow(tree).value().place(level, level.getChunkSource().getGenerator(), random, banner.offset(x, 0, z));
            }
        }
        // ein kleiner gepflasterter Platz am Banner (die Wege kommen später, siehe paths)
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlock(banner.offset(x, -1, z), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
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
            KingdomsAtWar.LOGGER.error("[Showcase] Garten: keine Siedlung");
            stage.ready = true;
            return;
        }
        // die drei Gärten, der Eingang jeweils zum Banner
        TownManager.buildInstantly(level, town, BuildingType.ROSE_GARDEN, banner.offset(0, 0, -14), Rotation.CLOCKWISE_180);
        TownManager.buildInstantly(level, town, BuildingType.HERB_GARDEN, banner.offset(-16, 0, 0), Rotation.CLOCKWISE_90);
        TownManager.buildInstantly(level, town, BuildingType.HEDGE_GARDEN, banner.offset(17, 0, 0), Rotation.COUNTERCLOCKWISE_90);
        // die Allee: Kies, darauf die vier Statuen auf Sockeln (Blick zum Banner), Formschnitt dazwischen und an den Enden
        for (int x = -8; x <= 8; x++) {
            for (int z = 9; z <= 11; z++) {
                if (x != 0) {
                    level.setBlock(banner.offset(x, -1, z), Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
                }
            }
        }
        int[] statueX = {-3, -1, 1, 3};
        for (int k = 0; k < statueX.length; k++) {
            BlockPos at = banner.offset(statueX[k], 0, 10);
            level.setBlock(at, Gardens.STATUE_PEDESTAL.get().defaultBlockState(), Block.UPDATE_ALL);
            tall(level, at.above(), Gardens.STATUES.get(k).get(), Direction.NORTH);
        }
        for (int x : new int[] {-5, 5}) {
            level.setBlock(banner.offset(x, 0, 10), Gardens.TOPIARY_BALL.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int x : new int[] {-7, 7}) {
            tall(level, banner.offset(x, 0, 10), Gardens.TOPIARY_CONE.get(), Direction.NORTH);
        }
        // der Laubengang: drei Rosenbögen hintereinander über dem Weg, Rosen und Pfingstrosen zu beiden Seiten
        for (int z = 14; z <= 16; z++) {
            BlockPos foot = banner.offset(0, 0, z);
            BlockState arch = Gardens.ROSE_ARCH.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
            for (RoseArchBlock.Part part : RoseArchBlock.Part.values()) {
                level.setBlock(foot.above(part.height()), arch.setValue(RoseArchBlock.PART, part), Block.UPDATE_ALL);
            }
            for (int x : new int[] {-1, 1}) {
                plant(level, banner.offset(x, 0, z), z == 15 ? Blocks.PEONY : Blocks.ROSE_BUSH);
            }
        }
        // drei Formschnitte auf einer kleinen Kiesfläche, dahinter eine Bank
        for (int x = -9; x <= -3; x++) {
            for (int z = 14; z <= 17; z++) {
                level.setBlock(banner.offset(x, -1, z), Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
            }
        }
        tall(level, banner.offset(-8, 0, 15), Gardens.TOPIARY_TIERS.get(), Direction.NORTH);
        tall(level, banner.offset(-6, 0, 15), Gardens.TOPIARY_CONE.get(), Direction.NORTH);
        level.setBlock(banner.offset(-4, 0, 15), Gardens.TOPIARY_BALL.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(banner.offset(-6, 0, 17), ModBlocks.OAK_BENCH.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
                Direction.NORTH), Block.UPDATE_ALL);
        // vierzehn Bürger – ein Marktflecken (alle Gärten sind erlaubt); fünf stehen still in den Gärten und am Platz, die übrigen
        // bleiben unsichtbar (sie zählen nur für die Stufe und stünden sonst überall im Bild)
        double[][] spots = {{-3.5, -13.5, 270}, {-17.5, 1.5, 200}, {2.5, -2.5, 160}, {-2.5, 2.5, 20}, {12.5, 0.5, 270}};
        Profession[] jobs = Profession.values();
        for (int i = 0; i < 14; i++) {
            CitizenEntity c = TownManager.spawnCitizen(level, town, jobs[i % jobs.length]);
            if (c == null) {
                continue;
            }
            c.setNoAi(true);
            boolean seen = i < spots.length;
            double x = seen ? spots[i][0] : -1.5 + i % 3;
            double z = seen ? spots[i][1] : -1.5;
            float yaw = seen ? (float) spots[i][2] : 0.0f;
            c.snapTo(OX + x, g, OZ + z, yaw, 0.0f);
            c.setYBodyRot(yaw);
            c.setYHeadRot(yaw);
            c.setInvisible(!seen);
        }
        Coins.give(player, 3000);
        KingdomsAtWar.LOGGER.info("[Showcase] Garten bei {}: Stufe {}, {} Bauten, {} ms", banner, town.tier(), town.buildings().size(),
                System.currentTimeMillis() - started);
        stage.ready = true;
    }

    /**
     * Die Trampelpfade vom Platz zu den Gärten und durch die Allee – eigens nach dem Bauen gelegt, mit allen Nachbarn: in einem Zug
     * mit der Wiese gesetzt, blieben sie im Schatten (die Lichtberechnung kam hinterher).
     */
    private static void paths(ServerLevel level, Stage stage) {
        // grobe Erde statt Trampelpfad: ein ganzer Block, dessen Licht die Vorführung nie schwarz zeichnet
        BlockState path = Blocks.COARSE_DIRT.defaultBlockState();
        BlockPos banner = stage.banner;
        for (int d = 2; d <= 9; d++) {
            level.setBlock(banner.offset(0, -1, -d), path, Block.UPDATE_ALL);
            level.setBlock(banner.offset(-d, -1, 0), path, Block.UPDATE_ALL);
            level.setBlock(banner.offset(d, -1, 0), path, Block.UPDATE_ALL);
        }
        for (int z = 2; z <= 21; z++) {
            level.setBlock(banner.offset(0, -1, z), path, Block.UPDATE_ALL);
        }
    }

    /** Ein hoher Schmuck (Statue, hoher Formschnitt) mit beiden Hälften. */
    private static void tall(ServerLevel level, BlockPos at, TallDecorBlock block, Direction facing) {
        BlockState state = block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
        level.setBlock(at, state, Block.UPDATE_ALL);
        level.setBlock(at.above(), state.setValue(TallDecorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** Eine zwei Blöcke hohe Blume. */
    private static void plant(ServerLevel level, BlockPos at, Block plant) {
        level.setBlock(at, plant.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS | 16);
        level.setBlock(at.above(), plant.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | 16);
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

    /** Der Spieler (Füße) am Punkt vom Banner mit Blickrichtung. */
    private static Step tp(Stage stage, double x, double y, double z, float yaw, float pitch) {
        return Step.once(minecraft -> {
            if (stage.banner == null) {
                return;
            }
            Vec3 p = local(stage, x, y, z);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", p.x, p.y, p.z, yaw, pitch));
        });
    }

    /** Dreht den Körper gegen den Blick (für die Ansicht von vorn). */
    private static Step body(float offset) {
        return Step.once(minecraft -> {
            float yaw = minecraft.player.getYRot() + offset;
            minecraft.player.setYBodyRot(yaw);
            minecraft.player.yBodyRotO = yaw;
        });
    }
}
