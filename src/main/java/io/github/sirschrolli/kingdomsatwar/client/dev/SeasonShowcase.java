package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.Deque;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Vorführung der Jahreszeiten (2.4.1, {@code jahreszeiten}): dasselbe Dorf im Frühling, Sommer, Herbst und Winter (von oben), der
 * Titel zum Herbstanfang, Bäume und Gras im Herbst und im Winter aus der Nähe und ein zugefrorener See.
 */
final class SeasonShowcase {
    private SeasonShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void look(ServerPlayer player, double x, double y, double z, float yaw, float pitch) {
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    /** Springt in die Jahreszeit – an den ersten Tag, an dem Gras und Laub ganz umgefärbt sind (die Tageszeit bleibt). */
    private static void season(ServerLevel level, Season season) {
        Seasons.jump(level, season);
        level.registryAccess().get(WorldClocks.OVERWORLD).ifPresent(clock -> level.getServer().clockManager().addTicks(clock,
                (Seasons.turnDays() - 1) * 24000));
        // das Klima gleich mit (sonst erst beim nächsten Schlag des Servers)
        Seasons.climate(Seasons.day(level));
        KingdomsAtWar.LOGGER.info("[Showcase] Jahreszeit {}: Tag {}", season.id(), Seasons.day(level));
    }

    /**
     * Ein Wintertag wie nach einem Tag Schneefall: Für jede Stelle ringsum geschieht, was Minecraft beim Schneien Stelle für Stelle
     * tut – Schnee, wo es schneit, Eis auf dem Wasser, wo es friert.
     */
    private static void snowfall(ServerLevel level, double[] c, int radius) {
        int snow = 0;
        int ice = 0;
        int cx = (int) Math.floor(c[0]);
        int cz = (int) Math.floor(c[1]);
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                level.getChunk(x >> 4, z >> 4);
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
                Holder<Biome> biome = level.getBiome(top);
                if (biome.value().shouldFreeze(level, top.below())) {
                    level.setBlockAndUpdate(top.below(), Blocks.ICE.defaultBlockState());
                    ice++;
                }
                if (biome.value().shouldSnow(level, top)) {
                    level.setBlockAndUpdate(top, Blocks.SNOW.defaultBlockState());
                    snow++;
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Schnee auf {} Stellen, Eis auf {}", snow, ice);
    }

    /** Das Eis eines zugefrorenen Sees am Dorf (die Mitte einer großen Eisfläche), oder {@code null}. */
    private static BlockPos lake(ServerLevel level, double[] c, int radius) {
        int cx = (int) Math.floor(c[0]);
        int cz = (int) Math.floor(c[1]);
        BlockPos best = null;
        int most = 0;
        for (int x = cx - radius; x <= cx + radius; x += 3) {
            for (int z = cz - radius; z <= cz + radius; z += 3) {
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z)).below();
                if (!level.getBlockState(top).is(Blocks.ICE)) {
                    continue;
                }
                int around = 0;
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        if (level.getBlockState(top.offset(dx, 0, dz)).is(Blocks.ICE)) {
                            around++;
                        }
                    }
                }
                if (around > most) {
                    most = around;
                    best = top;
                }
            }
        }
        return most >= 20 ? best : null;
    }

    private static Step overview(double[] c, float pitch) {
        return Step.server(any -> {
            ServerPlayer player = player(any);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(player, c[0] - 26.0, c[2] + 14.0, c[1] + 6.0, -100.0f, pitch);
        });
    }

    static void seasons(Deque<Step> steps) {
        double[] c = new double[6];
        BlockPos[] strip = new BlockPos[1];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 5000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> VillageShowcase.locate(level, VillageStyle.TIMBER, c)));
        steps.add(Step.until(() -> c[3] != 0, 4000));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            // aus der Nähe nur dort, wo die Jahreszeiten zu sehen sind (nicht in der Savanne nebenan)
            strip[0] = BloodMoonShowcase.strip(level, c, pos -> Seasons.seasonal(level.getBiome(pos).value()));
            KingdomsAtWar.LOGGER.info("[Showcase] Freier Streifen bei {} ({})", strip[0], level.getBiome(strip[0]).getRegisteredName());
        }));
        steps.add(overview(c, -8.0f));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        // das Dorf in den vier Jahreszeiten (von oben)
        String[] names = {"1_fruehling", "2_sommer", "3_herbst", "4_winter"};
        for (Season season : Season.values()) {
            steps.add(Step.server(any -> {
                ServerLevel level = any.getServer().overworld();
                season(level, season);
                if (season == Season.WINTER) {
                    snowfall(level, c, 96);
                }
            }));
            steps.add(Step.waitTicks(60));
            if (season == Season.WINTER) {
                // nach dem ersten Schnee (den der Server zu Winterbeginn fallen lässt): klar und weiß
                steps.add(Step.command("weather clear"));
                steps.add(Step.waitTicks(40));
            }
            steps.add(Step.waitForChunks(1500));
            steps.add(Step.waitTicks(60));
            steps.add(Step.screenshot("jahreszeiten_" + names[season.ordinal()]));
            if (season == Season.AUTUMN) {
                // der Titel zum Herbstanfang (wie ihn der Server schickt) und wer fragt, welche Jahreszeit ist
                steps.add(Step.hud(true));
                steps.add(Step.command("title @a times 20 60 30"));
                steps.add(Step.command("title @a subtitle {\"translate\":\"title.kingdomsatwar.season.autumn\",\"color\":\"gray\"}"));
                steps.add(Step.command("title @a title {\"translate\":\"season.kingdomsatwar.autumn\",\"color\":\"gold\"}"));
                steps.add(Step.command("gamerule send_command_feedback true"));
                steps.add(Step.waitTicks(8));
                steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
                steps.add(Step.command("kaw jahreszeit"));
                steps.add(Step.waitTicks(36));
                steps.add(Step.screenshot("jahreszeiten_5_titel"));
                steps.add(Step.hud(false));
                steps.add(Step.command("gamerule send_command_feedback false"));
                steps.add(Step.waitTicks(100));
                // Bäume und Gras im Herbst aus der Nähe
                steps.add(Step.server(any -> {
                    ServerPlayer player = player(any);
                    look(player, strip[0].getX() + 0.5, strip[0].getY() + 0.1, strip[0].getZ() + 0.5, -90.0f, -6.0f);
                }));
                steps.add(Step.waitTicks(40));
                steps.add(Step.waitForChunks(1200));
                steps.add(Step.waitTicks(30));
                steps.add(Step.screenshot("jahreszeiten_6_herbst_nah"));
                steps.add(overview(c, -8.0f));
                steps.add(Step.waitTicks(40));
                steps.add(Step.waitForChunks(1200));
            }
        }
        // der Winter aus der Nähe: Schnee auf Gras und Laub, es schneit; dann ein zugefrorener See
        steps.add(Step.command("weather rain"));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            look(player, strip[0].getX() + 0.5, strip[0].getY() + 0.1, strip[0].getZ() + 0.5, -90.0f, -6.0f);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("jahreszeiten_7_winter_nah"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            BlockPos ice = lake(level, c, 96);
            KingdomsAtWar.LOGGER.info("[Showcase] Zugefrorener See: {}", ice);
            if (ice != null) {
                ServerPlayer player = player(any);
                CaravanShowcase.look(player, ice.getX() - 9.5, ice.getY() + 5.0, ice.getZ() + 3.5, ice.getX() + 0.5, ice.getY(), ice.getZ() + 0.5);
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("jahreszeiten_8_eis"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.server(any -> KingdomsAtWar.LOGGER.info("[Showcase] Klima am Ende: {}", Seasons.climate())));
        steps.add(Step.waitTicks(10));
    }
}
