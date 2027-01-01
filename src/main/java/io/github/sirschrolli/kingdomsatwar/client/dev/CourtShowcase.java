package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.army.CourtScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.court.CourtierEntity;
import io.github.sirschrolli.kingdomsatwar.court.Heralds;
import io.github.sirschrolli.kingdomsatwar.court.Trials;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.network.CourtViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** Audienz, Gericht und Herold im Bild (seit 2.0). */
final class CourtShowcase {
    /** Der Thronsaal: Mitte 40 Blöcke südlich des Banners, der Eingang zum Platz hin. */
    private static final int HALL = 40;

    private CourtShowcase() {}

    static final ServerPlayer[] LORD = {null};
    static final Town[] HOME = {null};

    /** Die Siedlung mit Banner, Thronsaal und ein paar Häusern; der Graf ist da. */
    static void town(Deque<Step> steps, int[] y, boolean hall) {
        town(steps, y, hall, 0, HonourShowcase::crown);
    }

    /** Mit diesem Entwurf des Thronsaals (0: der schlichte aus den ersten Fassungen, 1: die Königshalle, die man heute baut); {@code dress}: was der Burgherr trägt. */
    static void town(Deque<Step> steps, int[] y, boolean hall, int design, java.util.function.Consumer<ServerPlayer> dress) {
        HonourShowcase.land(steps, y, 2_600, true);
        steps.add(HonourShowcase.look(y, 0.0, 26.0, 52.0, 0.0, 0.0, 0.0));
        double[][] trees = {{-7, -19}, {8, -20}, {-20, -24}, {21, -25}, {-34, 2}, {35, 0}, {-30, 24}, {31, 26}, {-31, 44}, {32, 46}};
        for (int i = 0; i < trees.length; i++) {
            double[] at = trees[i];
            boolean big = i % 3 == 0;
            steps.add((minecraft, t) -> {
                minecraft.player.connection.sendCommand("place feature minecraft:" + (big ? "fancy_oak" : "birch") + " " + (int) (HonourShowcase.OX + at[0]) + " " + y[0] + " " + (int) (HonourShowcase.OZ + at[1]));
                return true;
            });
        }
        steps.add(Step.server(level -> {
            LORD[0] = ShowcaseGuest.join(level, "SirSchrolli", new Vec3(HonourShowcase.OX + 1.0, y[0], HonourShowcase.OZ + 6.5), 0.0f, ItemStack.EMPTY, GameType.SURVIVAL, dress);
            BlockPos banner = new BlockPos(HonourShowcase.OX, y[0], HonourShowcase.OZ);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(LORD[0], level, banner);
            Town town = Towns.of(level.getServer()).byOwner(LORD[0].getUUID());
            HOME[0] = town;
            if (hall) {
                TownManager.buildInstantly(level, town, BuildingType.THRONE_HALL, design, new BlockPos(HonourShowcase.OX, y[0], HonourShowcase.OZ + HALL), Rotation.NONE);
            }
            HonourShowcase.lot(level, y[0], town, BuildingType.TOWNHOUSE, -1, 20, 2);
            HonourShowcase.lot(level, y[0], town, BuildingType.HOUSE, -1, 20, -10);
            HonourShowcase.lot(level, y[0], town, BuildingType.SMITHY, 1, 20, 3);
            HonourShowcase.lot(level, y[0], town, BuildingType.TOWNHOUSE, 1, 20, -9);
            Coins.give(LORD[0], 400);
            // ein paar Leute, damit es ein Dorf ist
            Profession[] trades = {Profession.FARMER, Profession.SMITH, Profession.MERCHANT, Profession.INNKEEPER, Profession.LUMBERJACK, Profession.BUILDER};
            for (int i = 0; i < 10; i++) {
                double a = i * 0.6283;
                TownManager.spawnCitizen(level, town, trades[i % trades.length], new Vec3(HonourShowcase.OX + 0.5 + Math.cos(a) * 12.0, y[0], HonourShowcase.OZ + 0.5 + Math.sin(a) * 12.0), null, null);
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
    }

    /** Eine Stelle im Thronsaal (Maße des Bauplans). */
    static Vec3 hall(double x, double y, double z) {
        return new Vec3(x + 0.5, y, HALL + z + 0.5);
    }

    static void film(Deque<Step> steps, int[] y, String name, int ticks, java.util.function.DoubleFunction<Vec3[]> path) {
        HonourShowcase.film(steps, y, name, ticks, f -> { }, path);
    }

    /** Wo der Erste (oder Zweite) vor dem Thron gerade ist, in den Maßen der Vorführung. */
    static Vec3 where(int[] y, int id, Vec3 last) {
        Entity who = Minecraft.getInstance().level.getEntity(id);
        return who == null ? last : who.position().subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ);
    }

    static void sit(ServerLevel level, int y, String... cases) {
        BlockPos throne = new BlockPos(HonourShowcase.OX, y + 4, HonourShowcase.OZ + HALL + 8);
        LORD[0].stopRiding();
        Court.renew(level.getServer(), LORD[0].getUUID(), cases);
        SeatEntity.sit(level, throne, ModBlocks.THRONE.get().seatHeight(), Direction.NORTH, LORD[0]);
        Court.onSit(LORD[0], throne, Direction.NORTH);
    }

    static Step stage(String stage, int most) {
        return (minecraft, t) -> t > most || Court.stage(LORD[0].getUUID()).startsWith(stage);
    }

    static Step answer(int kind, int value) {
        return Step.server(level -> Court.answer(LORD[0], kind, value));
    }

    static void window(Deque<Step> steps, String name, java.util.function.Supplier<? extends net.minecraft.client.gui.screens.Screen> screen) {
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screen(minecraft -> screen.get()));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot(name));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(4));
    }

    private static CourtViewPayload view(String id, boolean trial, int[] who, int waiting, String epithet, int asked, int answer, boolean right, int coins, int mood, int fame) {
        var level = Minecraft.getInstance().level;
        CourtierEntity first = level.getEntity(who[0]) instanceof CourtierEntity one ? one : null;
        CourtierEntity second = level.getEntity(who[1]) instanceof CourtierEntity one ? one : first;
        // (den Namen kennt nur der Server; auf dem Client steht er im Namensschild)
        return new CourtViewPayload(id, trial, who[0], who[1], first == null ? "?" : name(first), second == null ? "?" : name(second), first == null ? "peasant" : first.trade(),
                first != null && first.isFeminine(), List.of(), 90, waiting, epithet, false, asked, answer, right, coins, mood, fame, "", 0, 0);
    }

    static String name(CourtierEntity who) {
        return who.getCustomName() == null ? "?" : who.getCustomName().getString();
    }

    // =====================================================================================
    // Audienz und Gericht
    // =====================================================================================

    static void court(Deque<Step> steps) {
        int[] y = new int[1];
        int[] who = {0, 0};
        Vec3[] last = {hall(0.0, 1.0, -8.0)};
        town(steps, y, true);
        steps.add(HonourShowcase.look(y, 0.5, 5.0, HALL - 8.0, 0.5, 5.0, HALL + 8.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> sit(level, y[0], "plea:cat", "plea:bard", "plea:harvest")));
        steps.add(Step.waitTicks(6));
        steps.add(HonourShowcase.look(y, 0.5, 3.4, HALL - 7.0, 0.5, 5.4, HALL + 8.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("hof_thron"));
        steps.add((minecraft, t) -> t > 400 || Court.first(LORD[0].getUUID()) != null);
        steps.add(Step.once(minecraft -> {
            CourtierEntity first = Court.first(LORD[0].getUUID());
            who[0] = who[1] = first == null ? 0 : first.getId();
        }));
        // sie kommen herein
        steps.add((minecraft, t) -> {
            Vec3 at = where(y, who[0], last[0]);
            HonourShowcase.eye(y, hall(1.7, 2.5, -1.5), hall(0.0, 2.0, -9.0));
            return t > 900 || at.z > HALL - 10.0 && at.distanceTo(hall(0.0, 1.0, 0.0)) < 11.0;
        });
        film(steps, y, "film_hof_einzug", 150, t -> {
            last[0] = last[0].add(where(y, who[0], last[0]).subtract(last[0]).scale(0.09));
            return new Vec3[] {HonourShowcase.mix(hall(1.7, 2.5, -1.5), hall(1.9, 2.7, 1.2), t), last[0].add(0.0, 1.2 + 0.9 * t, 0.0)};
        });
        steps.add(stage("BOWS", 900));
        film(steps, y, "film_hof_verneigung", 60, t -> new Vec3[] {HonourShowcase.mix(hall(-1.7, 3.1, 6.5), hall(-1.2, 2.8, 6.2), t), hall(0.1, 1.9, 4.7)});
        steps.add(stage("ASKS", 300));
        steps.add(Step.waitTicks(20));
        steps.add(HonourShowcase.look(y, 2.4, 2.9, HALL + 1.6, 0.2, 2.8, HALL + 8.0));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("hof_bitte"));
        window(steps, "fenster_hof", () -> new CourtScreen(view("cat", false, who, 2, "", 0, -1, true, 0, 0, 0)));
        window(steps, "fenster_hof_antwort", () -> new CourtScreen(view("cat", false, who, 2, "just", 0, 0, true, 0, 6, 0)));
        steps.add(answer(Court.CHOOSE, 0));
        steps.add(Step.waitTicks(4));
        film(steps, y, "film_hof_freude", 80, t -> new Vec3[] {HonourShowcase.mix(hall(1.7, 3.1, 6.5), hall(0.8, 2.7, 6.2), t), hall(0.0, 1.8, 4.7)});
        steps.add(Step.screenshot("hof_freude"));
        steps.add(answer(Court.NEXT, 0));
        steps.add(stage("ASKS plea:bard", 900));
        steps.add(Step.once(minecraft -> {
            CourtierEntity first = Court.first(LORD[0].getUUID());
            who[0] = who[1] = first == null ? 0 : first.getId();
        }));
        film(steps, y, "film_hof_spielmann", 90, t -> new Vec3[] {HonourShowcase.mix(hall(-1.9, 3.8, 7.3), hall(-1.1, 3.3, 7.0), t), hall(0.1, 2.25, 4.7)});
        window(steps, "fenster_hof_spielmann", () -> new CourtScreen(view("bard", false, who, 1, "just", 0, -1, true, 0, 0, 0)));
        // das Gericht
        steps.add(Step.server(level -> {
            Court.reset(level.getServer(), LORD[0].getUUID());
            sit(level, y[0], "trial:hens");
        }));
        steps.add(stage("ASKS", 1400));
        steps.add(Step.once(minecraft -> {
            CourtierEntity first = Court.first(LORD[0].getUUID());
            CourtierEntity second = Court.second(LORD[0].getUUID());
            who[0] = first == null ? 0 : first.getId();
            who[1] = second == null ? 0 : second.getId();
            KingdomsAtWar.LOGGER.info("[Showcase] Gericht: {} gegen {}", first, second);
        }));
        film(steps, y, "film_hof_gericht", 110, t -> new Vec3[] {HonourShowcase.mix(hall(1.7, 3.9, 6.9), hall(0.0, 3.4, 6.7), t), hall(0.0, 1.9, 4.6)});
        steps.add(Step.screenshot("hof_gericht"));
        window(steps, "fenster_gericht", () -> new CourtScreen(view("hens", true, who, 0, "just", 0, -1, true, 0, 0, 0)));
        window(steps, "fenster_gericht_zeuge", () -> {
            CourtScreen screen = new CourtScreen(view("hens", true, who, 0, "just", 3, -1, true, 0, 0, 0));
            screen.listen(0);
            return screen;
        });
        window(steps, "fenster_gericht_urteil", () -> new CourtScreen(view("hens", true, who, 0, "just", 3, Trials.ACQUIT, true, 0, 5, 1)));
        window(steps, "fenster_gericht_reh", () -> new CourtScreen(view("deer", true, who, 0, "just", 1, -1, true, 0, 0, 0)));
        steps.add(Step.server(level -> {
            Court.reset(level.getServer(), LORD[0].getUUID());
            ShowcaseGuest.leave(level, LORD[0]);
        }));
    }

    // =====================================================================================
    // Der Herold
    // =====================================================================================

    static void herald(Deque<Step> steps) {
        int[] y = new int[1];
        int[] who = {0};
        Vec3[] last = {Vec3.ZERO};
        town(steps, y, false);
        steps.add(Step.server(level -> {
            LORD[0].snapTo(HonourShowcase.OX + 3.5, y[0], HonourShowcase.OZ + 6.5, 150.0f, 0.0f);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> Heralds.force(level, LORD[0], HOME[0].banner(), Component.literal("Falkenau"), "castle", Realm.RABENSTEIN.shortName())));
        steps.add((minecraft, t) -> {
            HonourShowcase.eye(y, new Vec3(9.0, 5.0, 13.0), new Vec3(0.5, 1.0, 0.5));
            return t > 1400 || Heralds.crier(LORD[0].getUUID()) != null && Heralds.stage(LORD[0].getUUID()).startsWith("BLOWS");
        });
        steps.add(Step.once(minecraft -> {
            CourtierEntity crier = Heralds.crier(LORD[0].getUUID());
            who[0] = crier == null ? 0 : crier.getId();
            last[0] = where(y, who[0], Vec3.ZERO);
        }));
        film(steps, y, "film_herold_fanfare", 62, t -> {
            Entity crier = Minecraft.getInstance().level.getEntity(who[0]);
            double yaw = Math.toRadians(crier == null ? 0.0 : crier.getYRot());
            Vec3 ahead = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
            Vec3 beside = new Vec3(ahead.z, 0.0, -ahead.x);
            return new Vec3[] {last[0].add(ahead.scale(3.1 - 0.3 * t)).add(beside.scale(1.3 - 1.0 * t)).add(0.0, 1.9, 0.0), last[0].add(ahead.scale(0.5)).add(0.0, 1.45, 0.0)};
        });
        steps.add(Step.screenshot("herold_fanfare"));
        film(steps, y, "film_herold_rede", 150, t -> {
            double a = Math.toRadians(40.0 + 60.0 * t);
            return new Vec3[] {last[0].add(Math.cos(a) * 9.5, 4.2, Math.sin(a) * 9.5), last[0].add(0.0, 1.0, 0.0)};
        });
        steps.add((minecraft, t) -> t > 400 || Heralds.stage(LORD[0].getUUID()).startsWith("CHEERS"));
        film(steps, y, "film_herold_jubel", 110, t -> {
            double a = Math.toRadians(100.0 + 50.0 * t);
            return new Vec3[] {last[0].add(Math.cos(a) * (8.6 - 1.4 * t), 3.4 - 0.9 * t, Math.sin(a) * (8.6 - 1.4 * t)), last[0].add(0.0, 1.0, 0.0)};
        });
        steps.add(Step.screenshot("herold_jubel"));
        steps.add(Step.server(level -> {
            Heralds.reset(level.getServer(), LORD[0].getUUID());
            ShowcaseGuest.leave(level, LORD[0]);
        }));
    }
}
