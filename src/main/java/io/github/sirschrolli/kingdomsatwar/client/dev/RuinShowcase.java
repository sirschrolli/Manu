package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.army.RefugeeScreen;
import io.github.sirschrolli.kingdomsatwar.client.army.RuinScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.network.RefugeeViewPayload;
import io.github.sirschrolli.kingdomsatwar.network.RuinViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.ruin.DisplacedEntity;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Ruin;
import io.github.sirschrolli.kingdomsatwar.war.ruin.RuinTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Flüchtlinge und ein geplündertes Dorf im Bild (seit 2.0, Teil 10). */
final class RuinShowcase {
    private RuinShowcase() {}

    private static void eye(Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static void film(Deque<Step> steps, String name, int ticks, IntConsumer before, DoubleFunction<Vec3[]> path) {
        steps.add(Step.record(name, ticks, before, f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(now[0], now[1]);
        }));
    }

    private static Vec3 around(Vec3 middle, double degrees, double far, double high) {
        double a = Math.toRadians(degrees);
        return middle.add(Math.cos(a) * far, high, Math.sin(a) * far);
    }

    /** Fällt alle Bäume in einer Reihe von Chunks rund um das Dorf (nicht das Holz der Häuser). */
    private static void clear(ServerLevel level, BlockPos center, int row) {
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> houses = new ArrayList<>();
        VillageLocator.pieces(level, center).forEach(piece -> houses.add(piece.getBoundingBox()));
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int z0 = ((center.getZ() >> 4) + row) << 4;
        for (int x = center.getX() - 112; x < center.getX() + 112; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top; y > top - 34; y--) {
                    BlockState state = level.getBlockState(at.set(x, y, z));
                    boolean wood = state.is(net.minecraft.tags.BlockTags.LOGS);
                    if (!wood && !state.is(net.minecraft.tags.BlockTags.LEAVES) && !state.is(Blocks.VINE)) {
                        continue;
                    }
                    if (wood && houses.stream().anyMatch(box -> box.isInside(at))) {
                        continue;
                    }
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    /** Eine Stelle rund um {@code target}, von der aus man es frei sieht, möglichst nahe an {@code degrees}. */
    private static Vec3 view(Vec3 target, double degrees, double far, double high) {
        var level = Minecraft.getInstance().level;
        for (int i = 0; i < 24; i++) {
            Vec3 from = around(target, degrees + (i % 2 == 0 ? 1 : -1) * 15.0 * ((i + 1) / 2), far, high);
            var hit = level.clip(new net.minecraft.world.level.ClipContext(from, target, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE,
                    Minecraft.getInstance().player));
            if (level.getBlockState(BlockPos.containing(from)).isAir() && (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().distanceTo(target) < 0.8)) {
                return from;
            }
        }
        return around(target, degrees, far, high);
    }

    /** Der Winkel nahe {@code degrees}, von dem aus man {@code target} frei sieht, auch wenn die Kamera um {@code sweep} Grad zurückschwenkt. */
    private static double open(Vec3 target, double degrees, double sweep, double far, double high) {
        double best = degrees;
        int most = -1;
        for (int i = 0; i < 36; i++) {
            double a = degrees + (i % 2 == 0 ? 1 : -1) * 10.0 * ((i + 1) / 2);
            int free = 0;
            for (int k = 0; k <= 6; k++) {
                Vec3 from = around(target, a - sweep * k / 6.0, far, high);
                var hit = Minecraft.getInstance().level.clip(new net.minecraft.world.level.ClipContext(from, target, net.minecraft.world.level.ClipContext.Block.VISUAL,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, Minecraft.getInstance().player));
                free += Minecraft.getInstance().level.getBlockState(BlockPos.containing(from)).isAir()
                        && (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().distanceTo(target) < 6.0) ? 1 : 0;
            }
            if (free > most) {
                most = free;
                best = a;
            }
        }
        return best;
    }

    // =====================================================================================
    // Das Dorf
    // =====================================================================================

    static void village(Deque<Step> steps) {
        VillageLocator.Found[] found = {null};
        Ruin[] ruin = {null};
        Vec3[] middle = {Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO};                          // das Dorf, das erste Haus, der Älteste, die Kamera
        double[] best = {0.0};
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(11);
            minecraft.options.gamma().set(0.6);
            minecraft.options.fov().set(55);
            ShowcaseRunner.hideHand = true;
            CitizenRenderer.quiet = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty normal", "gamerule advance_time false", "time set 3400", "weather clear 999999", "gamerule show_advancement_messages false",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> {
            // ein Dorf auf offenem Land
            double bestVillage = -1.0;
            VillageLocator.Found choice = null;                                                // (erst am Ende eintragen: Der andere Faden wartet nur darauf, dass hier etwas steht)
            for (int i = 0; i < 60 && bestVillage < 3.0; i++) {
                double a = i * 2.399963;
                double r = 400.0 + i * 110.0;
                VillageLocator.Found village = VillageLocator.nearest(level, BlockPos.containing(Math.cos(a) * r, 64.0, Math.sin(a) * r), null, 2);
                if (village == null || village.night()) {
                    continue;
                }
                BlockPos c = village.center();
                int open = 0;
                for (int[] d : new int[][] {{0, 0}, {48, 0}, {-48, 0}, {0, 48}, {0, -48}}) {
                    var biome = level.getUncachedNoiseBiome(c.getX() + d[0] >> 2, c.getY() >> 2, c.getZ() + d[1] >> 2);
                    open += biome.is(net.minecraft.world.level.biome.Biomes.PLAINS) || biome.is(net.minecraft.world.level.biome.Biomes.SUNFLOWER_PLAINS)
                            || biome.is(net.minecraft.world.level.biome.Biomes.MEADOW) ? 1 : 0;
                }
                double rank = open * 0.5 + (village.style() == io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle.TIMBER ? 0.6 : 0.0);
                if (rank > bestVillage) {
                    bestVillage = rank;
                    choice = village;
                }
            }
            found[0] = choice;
            KingdomsAtWar.LOGGER.info("[Showcase] Dorf: {} (offen {})", found[0], bestVillage);
        }));
        steps.add(Step.until(() -> found[0] != null, 6000));
        steps.add((minecraft, t) -> {
            BlockPos c = found[0].center();
            middle[0] = Vec3.atCenterOf(c);
            minecraft.player.connection.sendCommand("tp @s " + c.getX() + " " + (c.getY() + 30) + " " + (c.getZ() + 30));
            return true;
        });
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            BlockPos c = found[0].center();
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    level.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, true);
                }
            }
        }));
        steps.add((minecraft, t) -> {
            eye(around(middle[0], 60.0, 52.0, 30.0), middle[0]);
            return t > 80;
        });
        steps.add(Step.waitForChunks(3000));
        // Bäume vor der Kamera fort
        for (int part = 0; part < 15; part++) {
            int row = part - 7;
            steps.add(Step.server(level -> clear(level, found[0].center(), row)));
        }
        steps.add(Step.waitTicks(30));
        film(steps, "film_dorf_vorher", 60, f -> { }, t -> new Vec3[] {around(middle[0], 60.0 + 14.0 * t, 52.0, 30.0), middle[0]});
        steps.add(Step.server(level -> {
            Realm owner = RealmMap.owner(level, found[0].center());
            ruin[0] = RuinTestAccess.strike(level, found[0], owner, Realm.values()[(owner.ordinal() + 1) % Realm.values().length]);
        }));
        steps.add(Step.until(() -> ruin[0] != null && !ruin[0].houses().isEmpty() && ruin[0].houses().stream().allMatch(Ruin.House::burnt), 2400));
        steps.add(Step.waitTicks(160));
        steps.add(Step.server(level -> {
            // das Haus, das am freiesten steht
            for (Ruin.House house : ruin[0].houses()) {
                double near = 1000.0;
                for (Ruin.House other : ruin[0].houses()) {
                    near = other == house ? near : Math.min(near, Math.sqrt(other.middle().distSqr(house.middle())));
                }
                double rank = house.size() * 0.02 + Math.min(near, 30.0);
                if (rank > best[0]) {
                    best[0] = rank;
                    middle[1] = Vec3.atCenterOf(house.middle());
                }
            }
            for (DisplacedEntity who : level.getEntitiesOfClass(DisplacedEntity.class, new AABB(found[0].center()).inflate(60.0))) {
                if (who.role() == DisplacedEntity.Role.ELDER) {
                    middle[2] = who.position();
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] {} Häuser brannten, der Älteste steht bei {}", ruin[0].houses().size(), middle[2]);
        }));
        steps.add(Step.waitTicks(10));
        film(steps, "film_dorf_ruine", 190, f -> { }, t -> new Vec3[] {around(middle[0], 74.0 + 70.0 * t, 52.0 - 14.0 * t, 30.0 - 9.0 * t), middle[0].add(middle[1].subtract(middle[0]).scale(0.4 * t))});
        steps.add(Step.screenshot("dorf_ruine"));
        film(steps, "film_haus_ruine", 130, f -> { }, t -> new Vec3[] {around(middle[1], 20.0 + 60.0 * t, 17.0 - 2.0 * t, 9.0 - 1.5 * t), middle[1].add(0.0, 1.0, 0.0)});
        steps.add(Step.screenshot("haus_ruine"));
        for (int i = 0; i < 3; i++) {
            int turn = i;
            steps.add((minecraft, t) -> {
                if (t == 1) {
                    middle[3] = view(middle[1].add(0.0, 3.0, 0.0), 120.0 * turn + 150.0, 12.0, 4.5);
                }
                eye(t < 1 ? around(middle[1], 120.0 * turn + 150.0, 12.0, 7.5) : middle[3], middle[1].add(0.0, 0.5, 0.0));
                return t > 12;
            });
            steps.add(Step.screenshot("haus_ruine_" + i));
        }
        steps.add((minecraft, t) -> {
            for (var entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof DisplacedEntity who && who.role() == DisplacedEntity.Role.ELDER) {
                    if (t == 1) {
                        middle[2] = view(who.position().add(0.0, 1.3, 0.0), who.getYHeadRot() + 105.0, 3.1, 0.5);
                    }
                    eye(middle[2], who.position().add(0.0, 1.25, 0.0));
                }
            }
            return t > 30;
        });
        steps.add(Step.screenshot("dorfaeltester"));
        // das Fenster
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screen(minecraft -> {
            List<RuinViewPayload.House> rows = new ArrayList<>();
            int i = 0;
            for (Ruin.House house : ruin[0].houses()) {
                int[] need = {house.need(0), house.need(1), house.need(2)};
                rows.add(new RuinViewPayload.House(house.kind, need, i == 0 ? need : i == 1 ? need : i == 2 ? new int[] {need[0] / 2, need[1] / 4, 0} : new int[3], i == 0 ? 100 : i == 1 ? 62 : 0, 2));
                i++;
            }
            return new RuinScreen(new RuinViewPayload(ruin[0].center, ruin[0].name, ruin[0].realm, ruin[0].foe, rows, new int[] {120, 64, 3}, 42, 2, 1));
        }));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("fenster_dorf"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.command("gamemode spectator"));
        // der Wiederaufbau im Zeitraffer
        Ruin.House[] site = {null};
        steps.add(Step.server(level -> {
            for (Ruin.House house : ruin[0].houses()) {
                if (Vec3.atCenterOf(house.middle()).distanceTo(middle[1]) < 1.0) {
                    site[0] = house;
                }
            }
            RuinTestAccess.supply(ruin[0], site[0], new UUID(1L, 2L));
        }));
        double[] turn = {62.0};
        steps.add((minecraft, t) -> {
            if (t == 1) {
                turn[0] = open(middle[1].add(0.0, 4.0, 0.0), 62.0, 36.0, 16.5, 5.5);
            }
            eye(around(middle[1], turn[0], 16.5, 8.5), middle[1].add(0.0, 1.5, 0.0));
            return t > 30;
        });
        film(steps, "film_haus_aufbau", 260, f -> Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            ServerLevel level = Minecraft.getInstance().getSingleplayerServer().overworld();
            // (er soll erst kurz vor Schluss fertig werden; die Hälfte eines Blocks je Tick bauen die Zimmerleute ohnehin)
            if (site[0] != null && !site[0].stands() && f % 2 == 0) {
                RuinTestAccess.build(level, ruin[0], site[0], Math.max(0, Math.round((site[0].size() / 205.0f - 0.5f) * 2.0f)));
            }
        }), t -> new Vec3[] {around(middle[1], turn[0] - 36.0 * t, 16.5, 8.5), middle[1].add(0.0, 1.5 + 1.5 * t, 0.0)});
        steps.add(Step.screenshot("haus_wieder"));
        // alles steht: das Fest
        steps.add(Step.command("time set 12700"));
        steps.add(Step.server(level -> {
            for (Ruin.House house : ruin[0].houses()) {
                RuinTestAccess.supply(house);
                for (int i = 0; i < 4000 && !house.stands(); i++) {
                    RuinTestAccess.build(level, ruin[0], house, 16);
                }
            }
        }));
        double[] feast = {130.0};
        steps.add((minecraft, t) -> {
            if (t == 1) {
                feast[0] = open(middle[0].add(0.0, 2.5, 0.0), 130.0, -30.0, 19.0, 5.5);
            }
            eye(around(middle[0], feast[0], 19.0, 8.0), middle[0].add(0.0, 4.0, 0.0));
            return t > 26;
        });
        film(steps, "film_dorf_fest", 150, f -> { }, t -> new Vec3[] {around(middle[0], feast[0] + 30.0 * t, 19.0 + 3.0 * t, 8.0 + 2.0 * t), middle[0].add(0.0, 4.0 + 3.0 * t, 0.0)});
        steps.add(Step.screenshot("dorf_fest"));
    }

    // =====================================================================================
    // Die Flüchtlinge
    // =====================================================================================


    private static Vec3 group() {
        Vec3 sum = Vec3.ZERO;
        int n = 0;
        for (var entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof DisplacedEntity) {
                sum = sum.add(entity.position());
                n++;
            }
        }
        return n == 0 ? Vec3.ZERO : sum.scale(1.0 / n);
    }

    /** Das Kind, das der Kamera zuletzt am nächsten war (ohne Kinder: die Mitte der Gruppe). */
    private static Vec3 child(Vec3 last) {
        Vec3 best = null;
        for (var entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof DisplacedEntity who && who.trade().equals("child") && (best == null || who.position().distanceToSqr(last) < best.distanceToSqr(last))) {
                best = who.position();
            }
        }
        return best == null ? group() : best;
    }

    /** Die Mitte zwischen den Kindern, die gerade Fangen spielen (sonst das nächste Kind). */
    private static Vec3 play(Vec3 last) {
        Vec3 sum = Vec3.ZERO;
        int n = 0;
        for (var entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof DisplacedEntity who && who.trade().equals("child")) {
                sum = sum.add(who.position());
                n++;
            }
        }
        return n == 0 ? child(last) : sum.scale(1.0 / n);
    }

    static void refugees(Deque<Step> steps) {
        int[] y = new int[1];
        ServerPlayer[] guest = {null};
        Town[] home = {null};
        Vec3[] last = {Vec3.ZERO};
        int ox = HonourShowcase.OX;
        int oz = HonourShowcase.OZ;
        HonourShowcase.land(steps, y, 10_400, true);
        steps.add(HonourShowcase.look(y, 0.0, 26.0, 52.0, 0.0, 0.0, 0.0));
        double[][] trees = {{-7, -19}, {8, -20}, {-20, -24}, {21, -25}, {-34, 2}, {35, 0}, {-30, 22}, {31, 24}, {-27, 40}, {28, 42}, {-29, 56}, {27, 58}};
        for (int i = 0; i < trees.length; i++) {
            double[] at = trees[i];
            boolean big = i % 3 == 0;
            steps.add((minecraft, t) -> {
                minecraft.player.connection.sendCommand("place feature minecraft:" + (big ? "fancy_oak" : "birch") + " " + (int) (ox + at[0]) + " " + y[0] + " " + (int) (oz + at[1]));
                return true;
            });
        }
        steps.add(Step.server(level -> {
            Refugees.reset(level);
            guest[0] = ShowcaseGuest.join(level, "SirSchrolli", new Vec3(ox + 1.0, y[0], oz + 6.5), 0.0f, ItemStack.EMPTY, GameType.SURVIVAL, HonourShowcase::crown);
            BlockPos banner = new BlockPos(ox, y[0], oz);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.SOUTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(guest[0], level, banner);
            Town town = Towns.of(level.getServer()).byOwner(guest[0].getUUID());
            home[0] = town;
            int z = 20;
            for (BuildingType type : new BuildingType[] {BuildingType.TOWNHOUSE, BuildingType.HOUSE, BuildingType.TAVERN}) {
                z = HonourShowcase.lot(level, y[0], town, type, -1, 7, z);
            }
            z = 20;
            for (BuildingType type : new BuildingType[] {BuildingType.HOUSE, BuildingType.TOWNHOUSE, BuildingType.HOUSE, BuildingType.HOUSE}) {
                z = HonourShowcase.lot(level, y[0], town, type, 1, 7, z);
            }
            HonourShowcase.lot(level, y[0], town, BuildingType.TOWNHOUSE, -1, 20, 2);
            HonourShowcase.lot(level, y[0], town, BuildingType.HOUSE, -1, 20, -10);
            HonourShowcase.lot(level, y[0], town, BuildingType.SMITHY, 1, 20, 3);
            HonourShowcase.lot(level, y[0], town, BuildingType.TOWNHOUSE, 1, 20, -9);
            for (int i = 0; i < 9; i++) {
                HonourShowcase.post(level, y[0], -5.0, 18.5 + i * 5.0, false);
                HonourShowcase.post(level, y[0], 5.0, 18.5 + i * 5.0, false);
            }
            level.setBlock(new BlockPos(ox, y[0], oz + 16), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> RuinTestAccess.refugees(level, home[0], "Erlenbach", home[0].banner().offset(0, 0, 900))));
        steps.add(Step.waitTicks(70));
        steps.add(Step.once(minecraft -> last[0] = group()));
        film(steps, "film_flucht_weg", 220, f -> last[0] = last[0].add(group().subtract(last[0]).scale(0.12)), t -> new Vec3[] {last[0].add(1.6 - 2.8 * t, 1.75, -6.2), last[0].add(0.0, 0.95, 0.0)});
        steps.add(Step.screenshot("flucht_weg"));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Flüchtlinge: {}", Refugees.first(level))));
        // am Banner
        steps.add((minecraft, t) -> {
            Vec3 at = group();
            eye(at.add(0.0, 3.0, -7.0), at.add(0.0, 1.0, 0.0));
            return t > 2200 || t > 60 && asking();
        });
        steps.add(Step.waitTicks(50));
        steps.add(Step.server(level -> {
            DisplacedEntity who = Refugees.speaker(level);
            if (who != null && guest[0] != null) {
                Vec3 d = who.position().subtract(Vec3.atBottomCenterOf(home[0].banner()));
                Vec3 at = who.position().add(d.normalize().scale(1.9));
                float yaw = (float) Math.toDegrees(Math.atan2(-d.z, -d.x)) - 90.0f;
                guest[0].snapTo(at.x, who.getY(), at.z, yaw, 0.0f);
                guest[0].setYHeadRot(yaw);
                guest[0].setYBodyRot(yaw);
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> last[0] = group()));
        // (über die Schulter des Grafen: So sieht man allen ins Gesicht)
        film(steps, "film_flucht_bitte", 130, f -> { }, t -> {
            Vec3 lord = guest[0].position();
            double side = Math.toRadians(guest[0].getYRot());
            Vec3 ahead = new Vec3(-Math.sin(side), 0.0, Math.cos(side));
            Vec3 aside = new Vec3(ahead.z, 0.0, -ahead.x);
            return new Vec3[] {lord.add(aside.scale(1.9 - 0.7 * t)).add(ahead.scale(-2.3 + 0.7 * t)).add(0.0, 2.35 - 0.25 * t, 0.0), lord.add(ahead.scale(2.6)).add(aside.scale(-0.3)).add(0.0, 0.95, 0.0)};
        });
        steps.add(Step.screenshot("flucht_bitte"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screen(minecraft -> new RefugeeScreen(new RefugeeViewPayload(new UUID(3L, 4L), "Gerhild", true, "Erlenbach", Realm.DORNFELS.id(), Realm.EISENMARK.id(), 3, 2, 4, 10, 16, false, 1,
                Ruins.where(BlockPos.ZERO, new BlockPos(880, 64, -640))))));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("fenster_flucht"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.command("gamemode spectator"));
        // aufgenommen: Die Kinder spielen am Banner
        steps.add(Step.command("time set 2400"));
        steps.add(Step.server(level -> {
            Refugees.answerFirst(guest[0], Refugees.TAKE_IN);
            KingdomsAtWar.LOGGER.info("[Showcase] Aufgenommen: {} Bürger, {} Kinder", home[0].residents().size(), Refugees.kids(level));
            guest[0].snapTo(ox + 4.0, y[0], oz - 4.0, 30.0f, 0.0f);
        }));
        steps.add(Step.waitTicks(120));
        steps.add(Step.once(minecraft -> last[0] = child(group())));
        film(steps, "film_flucht_kinder", 260, f -> last[0] = last[0].add(play(last[0]).subtract(last[0]).scale(0.10)), t -> new Vec3[] {around(last[0], 60.0 + 60.0 * t, 4.9, 1.7), last[0].add(0.0, 0.6, 0.0)});
        steps.add(Step.screenshot("flucht_kinder"));
        steps.add(Step.server(level -> ShowcaseGuest.leave(level, guest[0])));
    }

    private static boolean asking() {
        for (var entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof DisplacedEntity who && who.asks()) {
                return true;
            }
        }
        return false;
    }
}
