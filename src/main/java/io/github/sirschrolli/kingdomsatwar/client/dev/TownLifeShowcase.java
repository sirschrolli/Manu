package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.town.TownScreen;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.economy.town.Upkeep;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Vorführung „town_life“ (seit 1.0 Beta 17): das Leben in der eigenen Siedlung. Erst das Lager am ersten Tag, dann ein Weiler mit lauter
 * Sorgen (nichts zu essen, ein Loch im Haus, jemand ohne Bett und ohne Werkstatt, eine Baustelle ohne Holz) – im Stadtfenster mit allen
 * Hinweisen und draußen mit den Bildern über den Köpfen –, zuletzt ein Dorf, in dem alles gut läuft.
 */
final class TownLifeShowcase {
    /** Die Zeilen der Übersicht (Höhe im Fenster), solange die Zeile unter der Stufe nicht umbricht. */
    private static final int BEDS = 96;
    private static final int SETTLERS = 109;
    private static final int MOOD = 122;
    private static final int FOOD = 135;

    private TownLifeShowcase() {}

    static void scene(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 1500"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule doDaylightCycle false"));
        steps.add(Step.command("gamerule doMobSpawning false"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        camp(steps, 1240, -1180);
        worries(steps, 1440, -1180);
        happy(steps, 1640, -1180);
    }

    // =====================================================================================
    // Die drei Orte
    // =====================================================================================

    /** Der erste Tag: Banner, Truhe, ein Baumeister und eine Baustelle, der noch Holz fehlt. */
    private static void camp(Deque<Step> steps, int ox, int oz) {
        int[] g = {Integer.MIN_VALUE};
        ground(steps, ox, oz, g, "Birkenau");
        steps.add(Step.server(level -> {
            Town town = town(level);
            TownManager.spawnCitizen(level, town, Profession.BUILDER);
            chest(level, new BlockPos(ox + 3, g[0], oz), new ItemStack(Items.OAK_LOG, 9), new ItemStack(Items.COBBLESTONE, 12), new ItemStack(Items.BREAD, 9));
            TownManager.startProject(level, town, BuildingType.HOUSE, new BlockPos(ox + 1, g[0], oz + 13), Rotation.NONE);
        }));
        steps.add(Step.waitTicks(500));
        open(steps, ox, oz, g);
        shot(steps, "life_camp_overview", -1, -1);
        shot(steps, "life_camp_tip_tier", 60, 62);
        close(steps);
    }

    /** Ein Weiler mit Sorgen: Es fehlt an allem Möglichen – und das Fenster sagt, woran und was hilft. */
    private static void worries(Deque<Step> steps, int ox, int oz) {
        int[] g = {Integer.MIN_VALUE};
        int[] who = new int[6];
        BlockPos[] chest = {null};
        ground(steps, ox, oz, g, "Lindenau");
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            Town town = town(level);
            int y = g[0];
            BlockPos house = new BlockPos(ox - 13, y, oz - 8);
            TownManager.buildInstantly(level, town, BuildingType.HOUSE, house, Rotation.CLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.FIELD, new BlockPos(ox + 14, y, oz - 10), Rotation.NONE);
            TownManager.buildInstantly(level, town, BuildingType.LUMBER_HUT, new BlockPos(ox + 1, y, oz - 16), Rotation.NONE);
            TownManager.buildInstantly(level, town, BuildingType.SMITHY, new BlockPos(ox - 14, y, oz + 9), Rotation.CLOCKWISE_90);
            Profession[] people = {Profession.BUILDER, Profession.FARMER, Profession.LUMBERJACK, Profession.SMITH, Profession.MERCHANT};
            for (int i = 0; i < people.length; i++) {
                CitizenEntity c = TownManager.spawnCitizen(level, town, people[i]);
                who[i] = c == null ? -1 : c.getId();
            }
            chest[0] = new BlockPos(ox + 3, y, oz);
            chest(level, chest[0], new ItemStack(Items.OAK_LOG, 5), new ItemStack(Items.COBBLESTONE, 20), new ItemStack(Items.BREAD, 9));
            long day = TownLife.day(level);
            town.life().brought(day - 1, 60);
            town.life().eaten(day - 1, 84);
            Coins.give(player, 640);
            ReignState.Rule rule = Reign.rule(level.getServer(), town.id());
            Reign.setTax(player, town, ReignState.Tax.HIGH.ordinal());
            rule.setMood(43);
            // ein Creeper war da: ein Loch im Haus, von oben bis unten
            hole(level, town.building(house), 70);
            TownManager.startProject(level, town, BuildingType.HOUSE, new BlockPos(ox + 1, y, oz + 13), Rotation.NONE);
            Upkeep.repair(player, town, house);
            // der Schmied ist noch angeschlagen
            if (level.getEntity(who[3]) instanceof CitizenEntity smith) {
                smith.setHealth(smith.getMaxHealth() * 0.4f);
            }
        }));
        steps.add(Step.waitTicks(900));
        open(steps, ox, oz, g);
        shot(steps, "life_worries_overview", -1, -1);
        shot(steps, "life_worries_tip_tier", 60, 62);
        shot(steps, "life_worries_tip_beds", 60, BEDS);
        shot(steps, "life_worries_tip_settlers", 60, SETTLERS);
        shot(steps, "life_worries_tip_mood", 60, MOOD);
        shot(steps, "life_worries_tip_food", 60, FOOD);
        shot(steps, "life_worries_tip_site", 200, 88);
        shot(steps, "life_worries_tip_lack", 200, 101);
        shot(steps, "life_worries_tip_second", 200, 133);
        shot(steps, "life_worries_tip_advice", 235, 60);
        tab(steps, 1);
        shot(steps, "life_worries_hire", -1, -1);
        shot(steps, "life_worries_hire_beds", 280, 59);
        shot(steps, "life_worries_hire_smith", 9 + 2 + 60, 52 + 15 + 2 * 26 + 12);
        tab(steps, 2);
        shot(steps, "life_worries_residents", -1, -1);
        for (int i = 0; i < 5; i++) {
            shot(steps, "life_worries_resident_" + i, 9 + 4 + 120, 52 + 16 + i * 17 + 8);
        }
        steps.add(Step.once(minecraft -> TownScreen.selectBuildPage(2)));
        tab(steps, 3);
        shot(steps, "life_worries_buildings", -1, -1);
        shot(steps, "life_worries_building", 9 + 60, 52 + 18 + 11 + 8);
        steps.add(Step.once(minecraft -> TownScreen.selectBuildPage(0)));
        tab(steps, 3);
        shot(steps, "life_worries_build_well", 9 + 2 + 4 * 60 + 25, 52 + 15 + 20);
        // dasselbe auf Englisch: Passen die Texte auch dort?
        language(steps, "en_us");
        tab(steps, 0);
        shot(steps, "life_en_overview", -1, -1);
        shot(steps, "life_en_tip_settlers", 60, SETTLERS);
        shot(steps, "life_en_tip_food", 60, FOOD);
        tab(steps, 1);
        shot(steps, "life_en_hire", -1, -1);
        tab(steps, 2);
        shot(steps, "life_en_residents", -1, -1);
        steps.add(Step.once(minecraft -> TownScreen.selectBuildPage(2)));
        tab(steps, 3);
        shot(steps, "life_en_buildings", -1, -1);
        steps.add(Step.once(minecraft -> TownScreen.selectBuildPage(0)));
        language(steps, "de_de");
        close(steps);
        // draußen: Bilder über den Köpfen. Das Brot ist alle, der Holzfäller hat keinen Baum, der Händler keinen Stand
        steps.add(Step.server(level -> {
            if (level.getBlockEntity(chest[0]) instanceof Container c) {
                for (int i = 0; i < c.getContainerSize(); i++) {
                    if (c.getItem(i).is(Items.BREAD)) {
                        c.setItem(i, ItemStack.EMPTY);
                    }
                }
            }
            long day = TownLife.day(level);
            for (int i = 0; i < 5; i++) {
                if (level.getEntity(who[i]) instanceof CitizenEntity c) {
                    c.setNoAi(true);
                    c.setFedDay(i == 1 || i == 3 ? day - 1 : day);
                    c.mealTick(level);
                    c.teleportTo(ox - 4 + i * 2 + 0.5, g[0], oz + 5.5);
                    c.setYRot(0.0f);
                    c.setYBodyRot(0.0f);
                    c.setYHeadRot(0.0f);
                }
            }
        }));
        view(steps, ox + 0.5, g, 1.1, oz + 11.0, 180.0f, 6.0f);
        steps.add(Step.waitTicks(90));
        steps.add(Step.waitForChunks(300));
        steps.add(Step.screenshot("life_worries_icons"));
        // auch der Baumeister hat nichts bekommen: Die Baustelle ruht – und das Fenster sagt, warum
        steps.add(Step.server(level -> {
            if (level.getEntity(who[0]) instanceof CitizenEntity c) {
                c.setFedDay(TownLife.day(level) - 1);
                c.mealTick(level);
            }
        }));
        steps.add(Step.waitTicks(10));
        open(steps, ox, oz, g);
        shot(steps, "life_worries_hungry", -1, -1);
        shot(steps, "life_worries_hungry_tip_site", 200, 88);
        close(steps);
        // nachts: wer kein Bett hat, friert am Banner
        steps.add(Step.command("time set 14000"));
        view(steps, ox + 0.5, g, 1.1, oz + 11.0, 180.0f, 6.0f);
        steps.add(Step.waitTicks(90));
        steps.add(Step.screenshot("life_worries_night"));
        steps.add(Step.command("time set 1500"));
    }

    /** Ein Dorf, in dem alles gut läuft: Brunnen, Garten, Taverne mit Wirt, Betten für alle, volle Speicher. */
    private static void happy(Deque<Step> steps, int ox, int oz) {
        int[] g = {Integer.MIN_VALUE};
        ground(steps, ox, oz, g, "Falkenstein");
        steps.add(Step.server(level -> {
            Town town = town(level);
            int y = g[0];
            TownManager.buildInstantly(level, town, BuildingType.HOUSE, 0, new BlockPos(ox - 13, y, oz - 8), Rotation.CLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.HOUSE, 1, new BlockPos(ox - 13, y, oz + 8), Rotation.CLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.FIELD, new BlockPos(ox + 15, y, oz - 12), Rotation.NONE);
            TownManager.buildInstantly(level, town, BuildingType.LUMBER_HUT, new BlockPos(ox + 1, y, oz - 17), Rotation.NONE);
            TownManager.buildInstantly(level, town, BuildingType.TAVERN, new BlockPos(ox + 15, y, oz + 8), Rotation.COUNTERCLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.WELL, new BlockPos(ox + 1, y, oz + 9), Rotation.NONE);
            TownManager.buildInstantly(level, town, BuildingType.HERB_GARDEN, new BlockPos(ox + 1, y, oz + 19), Rotation.NONE);
            TownManager.buildInstantly(level, town, BuildingType.SMITHY, new BlockPos(ox - 14, y, oz + 23), Rotation.CLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.MARKET, new BlockPos(ox + 17, y, oz + 23), Rotation.COUNTERCLOCKWISE_90);
            // ein paar Bäume hinter der Hütte: Der Holzfäller hat zu tun
            for (int i = 0; i < 7; i++) {
                BlockPos at = new BlockPos(ox - 18 + i * 6, y, oz - 27 + i % 2 * 2);
                level.setBlock(at, Blocks.OAK_SAPLING.defaultBlockState().setValue(net.minecraft.world.level.block.SaplingBlock.STAGE, 1), Block.UPDATE_ALL);
                if (level.getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.SaplingBlock sapling) {
                    sapling.advanceTree(level, at, level.getBlockState(at), level.getRandom());
                }
            }
            for (Profession p : new Profession[] {Profession.BUILDER, Profession.FARMER, Profession.LUMBERJACK, Profession.INNKEEPER, Profession.SMITH,
                    Profession.MERCHANT, Profession.MERCHANT, Profession.BUILDER}) {
                TownManager.spawnCitizen(level, town, p);
            }
            BlockPos chest = new BlockPos(ox + 3, y, oz);
            chest(level, chest, new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.IRON_INGOT, 12),
                    new ItemStack(Items.BREAD, 64), new ItemStack(Items.BREAD, 32));
            long day = TownLife.day(level);
            town.life().brought(day - 1, 96);
            town.life().eaten(day - 1, 56);
            town.life().toolsDay = day;
            Reign.setTax(player(level), town, ReignState.Tax.LOW.ordinal());
            Reign.rule(level.getServer(), town.id()).setMood(84);
        }));
        steps.add(Step.waitTicks(200));
        view(steps, ox - 2.0, g, 13.0, oz + 32.0, 184.0f, 28.0f);
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.screenshot("life_happy_village"));
        open(steps, ox, oz, g);
        shot(steps, "life_happy_overview", -1, -1);
        shot(steps, "life_happy_tip_mood", 60, MOOD);
        shot(steps, "life_happy_tip_settlers", 60, SETTLERS);
        shot(steps, "life_happy_tip_food", 60, FOOD);
        shot(steps, "life_happy_tip_advice", 200, 125);
        tab(steps, 2);
        shot(steps, "life_happy_residents", -1, -1);
        close(steps);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static Town town(ServerLevel level) {
        return Towns.of(level.getServer()).byOwner(player(level).getUUID());
    }

    /** Ebnet einen Platz ein und gründet dort die Siedlung (die vorige löst sich auf). */
    private static void ground(Deque<Step> steps, int ox, int oz, int[] g, String name) {
        steps.add(Step.command("tp @s " + ox + " 140 " + (oz + 30) + " 180 30"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int cx = (ox - 34) >> 4; cx <= (ox + 34) >> 4; cx++) {
                for (int cz = (oz - 34) >> 4; cz <= (oz + 34) >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
            for (int x = ox - 30; x <= ox + 30; x++) {
                for (int z = oz - 30; z <= oz + 30; z++) {
                    boolean path = (x - ox) * (x - ox) + (z - oz) * (z - oz) <= 22;
                    for (int dy = -4; dy <= 28; dy++) {
                        level.setBlock(new BlockPos(x, y + dy, z), dy < -1 ? Blocks.DIRT.defaultBlockState()
                                : dy == -1 ? (path ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState())
                                : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            for (Town old : Towns.of(level.getServer()).all()) {
                TownManager.disband(level.getServer(), old);
            }
            BlockPos banner = new BlockPos(ox, y, oz);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.FoundResult result = TownManager.placeBanner(player(level), level, banner);
            TownManager.rename(player(level), town(level), name);
            g[0] = y;
            KingdomsAtWar.LOGGER.info("[Showcase] {} auf Höhe {} ({})", name, y, result);
        }));
        steps.add(Step.until(() -> g[0] != Integer.MIN_VALUE, 900));
    }

    private static void chest(ServerLevel level, BlockPos pos, ItemStack... stacks) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof Container c) {
            for (int i = 0; i < stacks.length; i++) {
                c.setItem(i, stacks[i]);
            }
        }
    }

    /** Ein Loch im Gebäude: {@code most} Blöcke über dem Boden, von einer Ecke her. */
    private static void hole(ServerLevel level, Town.Building building, int most) {
        int broken = 0;
        for (Blueprint.Entry e : building.plan().blocks()) {
            if (broken < most && e.pos().getY() >= 1 && e.pos().getX() > 0 && !e.state().isAir() && !(e.state().getBlock() instanceof VegetationBlock)) {
                level.setBlock(building.world(e.pos()), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                broken++;
            }
        }
    }

    private static void view(Deque<Step> steps, double x, int[] g, double above, double z, float yaw, float pitch) {
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, g[0] + above,
                z, yaw, pitch))));
    }

    private static void open(Deque<Step> steps, int ox, int oz, int[] g) {
        view(steps, ox + 0.5, g, 0.5, oz + 5.0, 180.0f, 10.0f);
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> TownActions.open(player(level), town(level), new BlockPos(ox, g[0], oz))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TownScreen, 100));
        steps.add(Step.once(Showcase::parkMouse));
        tab(steps, 0);
    }

    /** Stellt die Sprache um (nur die Texte neu laden, nicht alle Ressourcen). */
    private static void language(Deque<Step> steps, String code) {
        steps.add(Step.once(minecraft -> {
            minecraft.getLanguageManager().setSelected(code);
            minecraft.getLanguageManager().onResourceManagerReload(minecraft.getResourceManager());
        }));
        steps.add(Step.waitTicks(5));
    }

    private static void close(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> {
            Showcase.parkMouse(minecraft);
            minecraft.gui.setScreen(null);
        }));
        steps.add(Step.waitTicks(5));
    }

    private static void tab(Deque<Step> steps, int index) {
        steps.add(Step.once(minecraft -> {
            Showcase.parkMouse(minecraft);
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                screen.selectTab(index);
            }
        }));
        steps.add(Step.waitTicks(8));
    }

    /** Ein Bild vom Fenster; mit einer Stelle (in Fensterkoordinaten) steht der Mauszeiger dort, und der Hinweis erscheint. */
    private static void shot(Deque<Step> steps, String name, int x, int y) {
        steps.add(Step.once(minecraft -> {
            if (x < 0) {
                Showcase.parkMouse(minecraft);
            } else {
                TownShowcase.hover(minecraft, x, y);
            }
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot(name));
    }
}
