package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.town.TownScreen;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Coronation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung „Herrschen“ (3.0.4, {@code herrschen}): Der Spieler ist gekrönter Herr von Falkenstein. Das Stadtfenster mit dem Reiter
 * „Herrschaft“ (und Tipps zu Steuern, Erlass und Spionen), der Heerbann aus den Lehensdörfern, Herold und Spionbericht im Chat – dann
 * erdrückende Steuern: Ein Aufstand bricht los, die Aufständischen rotten sich am Banner zusammen, zwei geben besiegt auf, die Wachen
 * des Herrn stellen sich den übrigen.
 */
final class ReignShowcase {
    private ReignShowcase() {}

    /** Das Banner (0..2) und fertig (3). */
    private static final double[] B = new double[4];
    private static @Nullable Town town;
    /**
     * Die Bürger, die sich erheben werden (Bauer, Holzfäller, Händler, Schmied), und die übrigen – nach ihrer Kennung (wird ihr Land
     * zwischendurch entladen, sind es danach neue Wesen).
     */
    private static final List<java.util.UUID> REBELS = new ArrayList<>();
    private static final List<java.util.UUID> OTHERS = new ArrayList<>();
    /** Wohin die Kamera für die Gnade schaut: Auge (0..2), Ziel (3..5), fertig (6). */
    private static final double[] G = new double[7];

    private static @Nullable CitizenEntity citizen(ServerLevel level, java.util.UUID id) {
        return level.getEntity(id) instanceof CitizenEntity c ? c : null;
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static Reign.Result say(Reign.Result result) {
        if (!result.success()) {
            KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: {}", result.message().getString());
        }
        return result;
    }

    /** Das Fenster öffnen (Reiter „Herrschaft“) und die Maus fort. */
    private static void openReign(Deque<Step> steps) {
        steps.add(Step.server(level -> TownActions.open(player(level), town, BlockPos.containing(B[0], B[1], B[2]))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TownScreen, 200));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TownScreen screen) {
                screen.selectTab(7);   // Herrschaft
            }
        }));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 0, 400)));
        steps.add(Step.waitTicks(25));
    }

    /** Die Maus über eine Stelle des Fensters (von der Mitte aus) und kurz warten, bis der Tipp erscheint. */
    private static void hover(Deque<Step> steps, int x, int y) {
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, x, y)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, x, y)));
        steps.add(Step.waitTicks(3));
    }

    static void reign(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(8)));
        steps.add(Step.command("time set 2500"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("gamerule show_advancement_messages false"));
        steps.add(Step.server(ReignShowcase::build));
        steps.add(Step.until(() -> B[3] != 0, 6000));
        // vor dem Banner
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, B[0] + 0.5, B[1] + 1.62, B[2] + 6.5, B[0] + 0.5, B[1] + 1.4, B[2] + 0.5)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(100));

        // 1. der Reiter „Herrschaft“
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(ReignShowcase::rule));
        openReign(steps);
        steps.add(Step.screenshot("herrschen_fenster"));
        // 2. der Tipp zu den erdrückenden Steuern (fünfter Knopf oben links)
        hover(steps, -21, -28);
        steps.add(Step.screenshot("herrschen_steuern"));
        // 3. der Tipp zu den Festtagen (fünftes Bild unten links)
        hover(steps, -21, 50);
        steps.add(Step.screenshot("herrschen_erlass"));
        // 4. der Tipp zur Mission „Pläne“ (unten rechts)
        hover(steps, 30, 66);
        steps.add(Step.screenshot("herrschen_mission"));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, 0, 400)));
        steps.add(Step.screen(minecraft -> null));

        // 5. der Heerbann: sechs Mann aus drei Lehensdörfern
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, B[0] - 5.5, B[1] + 1.62, B[2] + 9.5, B[0] - 5.5, B[1] + 1.0, B[2] + 2.5)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Reign.rule(level.getServer(), town.id()).setFiefs(3, level.getGameTime());
            say(Reign.levy(player, town));
            // zur Musterung in zwei Reihen aufgestellt, Blick nach Süden (dort steht gleich der Zuschauer)
            List<SoldierEntity> levy = level.getEntitiesOfClass(SoldierEntity.class, new AABB(player.blockPosition()).inflate(10.0),
                    SoldierEntity::isLevy);
            levy.sort(java.util.Comparator.comparing(soldier -> soldier.getSoldierType() == SoldierType.ARCHER));
            for (int i = 0; i < levy.size(); i++) {
                SoldierEntity soldier = levy.get(i);
                int row = i / 3;
                double x = B[0] - 5.5 + (i % 3 - 1) * 1.8 + row * 0.9;
                double z = B[2] + 9.5 - row * 1.8;
                soldier.snapTo(x, ground(level, (int) Math.floor(x), (int) Math.floor(z)), z, 0.0f, 0.0f);
                soldier.setYHeadRot(0.0f);
                soldier.setYBodyRot(0.0f);
                soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
            }
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, B[0] - 4.2, B[1] + 2.6, B[2] + 16.5, B[0] - 5.0, B[1] + 1.2, B[2] + 8.0)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("herrschen_heerbann"));
        steps.add(Step.server(level -> {
            for (SoldierEntity soldier : level.getEntitiesOfClass(SoldierEntity.class, new AABB(BlockPos.containing(B[0], B[1], B[2])).inflate(40.0),
                    SoldierEntity::isLevy)) {
                soldier.setOwner(null);
                soldier.discard();
            }
        }));

        // 6. der Herold verkündet die Festtage, ein Spion bringt die Kriegspläne eines Reichs
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, B[0] + 0.5, B[1] + 1.62, B[2] + 8.5, B[0] + 0.5, B[1] + 2.0, B[2] + 0.5)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            MinecraftServer server = level.getServer();
            ServerPlayer player = player(level);
            ReignState.Rule rule = Reign.rule(server, town.id());
            rule.setDecree(ReignState.Decree.MARKET, Reign.day(server) - 1);
            say(Reign.setDecree(player, town, ReignState.Decree.FEAST.ordinal()));
            Realm target = Reign.spyTargets(player).getFirst();   // das Nachbarreich (steht vorn in der Liste)
            say(Reign.spy(player, town, target.id(), ReignState.Mission.PLANS.ordinal()));
            Reign.finishSpy(server.overworld(), town, ReignState.Outcome.SUCCESS);
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> minecraft.gui.openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod.MESSAGE)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("herrschen_bericht"));
        steps.add(Step.screen(minecraft -> null));

        // 7. erdrückende Steuern: Aufstand! Vier Bürger rotten sich vor dem Banner zusammen (der Zuschauer im Kreativmodus ist kein Ziel)
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.server(level -> {
            MinecraftServer server = level.getServer();
            ServerPlayer player = player(level);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.STEEL_SWORD.get()));
            ReignState.Rule rule = Reign.rule(server, town.id());
            rule.setTax(ReignState.Tax.CRUSHING);
            rule.setMood(3);
            // die vier vor das Banner (zur Seite des Zuschauers), die übrigen schauen am Rand zu
            List<CitizenEntity> rebels = new ArrayList<>();
            for (int i = 0; i < REBELS.size(); i++) {
                CitizenEntity rebel = citizen(level, REBELS.get(i));
                if (rebel == null) {
                    KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: Bürger {} nicht da", REBELS.get(i));
                    continue;
                }
                // links zwei, rechts zwei – in der Mitte bleibt der Blick auf das Banner frei
                double side = (i < 2 ? -1 : 1) * (i % 2 == 0 ? 4.2 : 1.9);
                rebel.snapTo(B[0] + 0.5 + side, B[1], B[2] + 4.8 + (i % 2) * 0.7, 180.0f, 0.0f);
                rebel.getNavigation().stop();
                rebels.add(rebel);
            }
            for (int i = 0; i < OTHERS.size(); i++) {
                CitizenEntity other = citizen(level, OTHERS.get(i));
                if (other == null) {
                    continue;
                }
                boolean left = i % 2 == 0;
                double x = B[0] + 0.5 + (left ? -8.0 : 8.0) + (i / 2) * (left ? -1.5 : 1.5);
                double z = B[2] + 6.5 + (i / 2) * 2.0;
                other.snapTo(x, ground(level, (int) Math.floor(x), (int) Math.floor(z)), z, left ? -90.0f : 90.0f, 0.0f);
                other.setYHeadRot(left ? -90.0f : 90.0f);
                other.setYBodyRot(left ? -90.0f : 90.0f);
                other.setNoAi(true);
            }
            if (!Reign.forceUprising(level, town, rebels)) {
                KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: kein Aufstand");
            }
        }));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, B[0] + 0.5, B[1] + 2.5, B[2] + 11.5, B[0] + 0.5, B[1] + 1.5, B[2] + 3.5)));
        steps.add(Step.waitTicks(110));
        steps.add(Step.screenshot("herrschen_aufstand"));

        // 8. zwei sind besiegt: Sie sitzen mit erhobenen Händen und bitten um Gnade
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            double mx = 0.0;
            double mz = 0.0;
            int n = 0;
            for (int i = 0; i < 2 && i < REBELS.size(); i++) {
                CitizenEntity rebel = citizen(level, REBELS.get(i));
                if (rebel != null) {
                    rebel.hurtServer(level, level.damageSources().playerAttack(player), 100.0f);
                    mx += rebel.getX();
                    mz += rebel.getZ();
                    n++;
                }
            }
            mx = n == 0 ? B[0] : mx / n;
            mz = n == 0 ? B[2] + 5.0 : mz / n;
            G[0] = mx + 1.2;
            G[1] = B[1] + 2.0;
            G[2] = mz + 4.6;
            G[3] = mx;
            G[4] = B[1] + 0.7;
            G[5] = mz;
            G[6] = 1;
        }));
        steps.add(Step.until(() -> G[6] != 0, 100));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, G[0], G[1], G[2], G[3], G[4], G[5])));
        steps.add(Step.waitTicks(30));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("herrschen_gnade"));

        // 9. die Wachen des Herrn stellen sich den übrigen
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            SoldierType[] types = {SoldierType.SWORDSMAN, SoldierType.SPEARMAN, SoldierType.SHIELDBEARER};
            for (int i = 0; i < types.length; i++) {
                double x = B[0] + 0.5 + (i - 1) * 3.0;
                double z = B[2] + 10.5;
                SoldierEntity soldier = ModEntities.SOLDIERS.get(types[i]).get().create(level, EntitySpawnReason.MOB_SUMMONED);
                soldier.snapTo(x, ground(level, (int) Math.floor(x), (int) Math.floor(z)), z, 180.0f, 0.0f);
                soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(soldier.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
                soldier.setOwner(player);
                level.addFreshEntity(soldier);
                soldier.setMode(SoldierEntity.MODE_HOLD, BlockPos.containing(B[0], B[1], B[2] + 6.0));
            }
        }));
        // von der Seite: links die Wachen, rechts die Aufständischen (das Fadenkreuz auf dem Boden, nicht auf einem Soldaten)
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, B[0] + 9.5, B[1] + 2.6, B[2] + 8.5, B[0] + 0.5, B[1] + 0.2, B[2] + 6.5)));
        steps.add(Step.waitTicks(34));
        steps.add(Step.screenshot("herrschen_kampf"));
        steps.add(Step.waitTicks(200));
        steps.add(Step.command("gamemode creative"));
    }

    /** Die Höhe des Bodens. */
    private static int ground(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Wie Falkenstein regiert wird (für den Reiter): gekrönt, gerechte Steuern, Marktrecht, drei Lehensdörfer, ein Spion war erfolgreich. */
    private static void rule(ServerLevel level) {
        MinecraftServer server = level.getServer();
        ServerPlayer player = player(level);
        Coronation.crownForTests(server, town, true);
        // zuerst das Reich, in dessen Land Falkenstein liegt (der Nachbar), dann die großen
        List<String> seen = new ArrayList<>();
        seen.add(io.github.sirschrolli.kingdomsatwar.war.RealmMap.owner(level, BlockPos.containing(B[0], B[1], B[2])).id());
        for (Realm realm : Realm.values()) {
            if (!seen.contains(realm.id())) {
                seen.add(realm.id());
            }
        }
        player.setData(ModAttachments.REALMS_SEEN, List.copyOf(seen));
        ReignState.Rule rule = Reign.rule(server, town.id());
        long day = Reign.day(server);
        rule.setDay(day);
        rule.setTax(ReignState.Tax.FAIR);
        rule.setMood(72);
        rule.setTreasury(58);
        rule.setFiefs(3, level.getGameTime());
        rule.setDecree(ReignState.Decree.MARKET, day - 1);
        rule.setReport(new ReignState.Report(Realm.values()[1].id(), ReignState.Mission.PLANS, ReignState.Outcome.SUCCESS, level.getGameTime()));
        ReignState.of(server).save(server);
    }

    /**
     * Falkenstein: in einer ebenen Gegend der Ebenen ein eingeebneter Platz, in der Mitte das Banner auf einem Rund aus Trampelpfad,
     * ringsum Wohnhaus, Schmiede, Markt, Bürgerhaus und Feld, dazu acht Bürger.
     */
    private static void build(ServerLevel level) {
        MinecraftServer server = level.getServer();
        BlockPos origin = new BlockPos(-14000, 80, 9000);
        var found = level.findClosestBiome3d(h -> h.is(Biomes.PLAINS), origin, 6400, 32, 24);
        BlockPos near = found == null ? origin : found.getFirst();
        List<BlockPos> candidates = new ArrayList<>();
        for (int dx = -160; dx <= 160; dx += 80) {
            for (int dz = -160; dz <= 160; dz += 80) {
                candidates.add(near.offset(dx, 0, dz));
            }
        }
        BlockPos center = DiplomacyShowcase.flattest(level, candidates);
        int cx = center.getX();
        int cz = center.getZ();
        for (int x = (cx - 40) >> 4; x <= (cx + 40) >> 4; x++) {
            for (int z = (cz - 40) >> 4; z <= (cz + 40) >> 4; z++) {
                level.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
            }
        }
        // auf die häufigste Höhe einebnen
        java.util.Map<Integer, Integer> heights = new java.util.HashMap<>();
        for (int dx = -24; dx <= 24; dx += 2) {
            for (int dz = -24; dz <= 24; dz += 2) {
                heights.merge(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz), 1, Integer::sum);
            }
        }
        int y = heights.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).orElseThrow().getKey();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int flags = Block.UPDATE_CLIENTS;
        for (int dx = -30; dx <= 30; dx++) {
            for (int dz = -30; dz <= 30; dz++) {
                // zum Rand hin weich in das Gelände übergehen
                int edge = Math.max(Math.abs(dx), Math.abs(dz));
                int natural = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz);
                int target = edge <= 24 ? y : (int) Math.round(y + (natural - y) * (edge - 24) / 7.0);
                for (int yy = target; yy <= Math.max(natural, target) + 16; yy++) {
                    level.setBlock(new BlockPos(cx + dx, yy, cz + dz), air, flags);
                }
                for (int yy = Math.min(natural, target) - 3; yy < target - 1; yy++) {
                    level.setBlock(new BlockPos(cx + dx, yy, cz + dz), dirt, flags);
                }
                level.setBlock(new BlockPos(cx + dx, target - 1, cz + dz), grass, flags);
            }
        }
        // ein Rund aus Trampelpfad um das Banner
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (dx * dx + dz * dz <= 22) {
                    level.setBlock(new BlockPos(cx + dx, y - 1, cz + dz), Blocks.DIRT_PATH.defaultBlockState(), flags);
                }
            }
        }
        ServerPlayer player = player(level);
        player.teleportTo(level, cx + 0.5, y, cz + 7.5, java.util.Set.of(), 180.0f, 0.0f, true);
        BlockPos banner = new BlockPos(cx, y, cz);
        BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
        level.setBlock(banner, lower, Block.UPDATE_ALL);
        level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        TownManager.FoundResult result = TownManager.placeBanner(player, level, banner);
        town = Towns.of(server).byOwner(player.getUUID());
        if (town == null) {
            KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: keine Siedlung ({})", result);
            return;
        }
        TownManager.rename(player, town, "Falkenstein");
        TownManager.buildInstantly(level, town, BuildingType.HOUSE, new BlockPos(cx - 13, y, cz - 8), Rotation.CLOCKWISE_90);
        TownManager.buildInstantly(level, town, BuildingType.FIELD, new BlockPos(cx + 14, y, cz - 10), Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.SMITHY, new BlockPos(cx - 14, y, cz + 8), Rotation.CLOCKWISE_90);
        TownManager.buildInstantly(level, town, BuildingType.MARKET, new BlockPos(cx + 1, y, cz - 16), Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.TOWNHOUSE, new BlockPos(cx + 13, y, cz + 6), Rotation.COUNTERCLOCKWISE_90);
        REBELS.clear();
        OTHERS.clear();
        for (Profession p : new Profession[] {Profession.FARMER, Profession.LUMBERJACK, Profession.MERCHANT, Profession.SMITH}) {
            CitizenEntity c = TownManager.spawnCitizen(level, town, p);
            if (c != null) {
                REBELS.add(c.getUUID());
            }
        }
        for (Profession p : new Profession[] {Profession.INNKEEPER, Profession.BUILDER, Profession.MINER, Profession.FARMER}) {
            CitizenEntity c = TownManager.spawnCitizen(level, town, p);
            if (c != null) {
                OTHERS.add(c.getUUID());
            }
        }
        B[0] = cx;
        B[1] = y;
        B[2] = cz;
        B[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Falkenstein bei {} {} {} ({})", cx, y, cz, result);
    }
}
