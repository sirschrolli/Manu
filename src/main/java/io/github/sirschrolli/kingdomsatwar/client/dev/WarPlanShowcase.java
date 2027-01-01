package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarPlans;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Stage;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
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
import net.minecraft.world.phys.Vec3;

/** Vorführung der geplanten Kriege (seit 2.0): das Heerlager dreier Reiche vor einer Siedlung, dann der Angriff in Kolonnen aus mehreren Richtungen. */
final class WarPlanShowcase {
    private static final int OX = 900;
    private static final int OZ = -900;
    private static final int WIDE = 92;

    private WarPlanShowcase() {}

    static void war(Deque<Step> steps) {
        int[] g = {Integer.MIN_VALUE};
        War[] war = {null};
        town(steps, g);
        steps.add(force(war, Stage.CAMP));
        steps.add(Step.until(() -> war[0] != null, 400));
        steps.add(Step.waitTicks(60));
        camp(steps, war);
    }

    /** Das Heer liegt vor der Siedlung (Teil 10): der Ring aus Lager und Posten, dann der Herold. */
    static void ring(Deque<Step> steps) {
        int[] g = {Integer.MIN_VALUE};
        War[] war = {null};
        town(steps, g);
        steps.add(Step.command("gamemode creative"));
        steps.add(force(war, Stage.SIEGE));
        steps.add(Step.until(() -> war[0] != null, 400));
        steps.add(Step.command("time set 11300"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Belagert: Stufe {}, Lager {}, Posten {}, Krieger {}", war[0].stage(), war[0].camp(), war[0].posts(), war[0].men().size())));
        steps.add(view(minecraft -> {
            Vec3 camp = Vec3.atBottomCenterOf(war[0].camp() == null ? war[0].banner() : war[0].camp());
            Vec3 banner = Vec3.atBottomCenterOf(war[0].banner());
            Vec3 way = camp.subtract(banner).multiply(1.0, 0.0, 1.0).normalize();
            return new Vec3[] {banner.add(way.scale(-20.0)).add(0.0, 21.0, 0.0), banner.add(way.scale(26.0))};
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("ring_ueberblick"));
        for (int i = 0; i < 3; i++) {
            int which = i;
            steps.add(view(minecraft -> {
                List<BlockPos> posts = war[0].posts();
                Vec3 post = Vec3.atBottomCenterOf(posts.isEmpty() ? war[0].banner() : posts.get(which % posts.size()));
                Vec3 way = post.subtract(Vec3.atBottomCenterOf(war[0].banner())).multiply(1.0, 0.0, 1.0).normalize();
                return new Vec3[] {post.add(way.scale(9.0)).add(-way.z * 3.0, 3.2, way.x * 3.0), post.add(way.scale(-6.0)).add(0.0, 1.0, 0.0)};
            }));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("ring_posten_" + (i + 1)));
        }
        steps.add(gate(war, 25.0, 25.0, 10.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("ring_lager"));
        // vom Banner der Siedlung aus über die Dächer zum ersten Posten
        steps.add(Step.record("film_ring", 190, f -> { }, f -> 2, t -> {
            Vec3 banner = Vec3.atBottomCenterOf(war[0].banner());
            List<BlockPos> posts = war[0].posts();
            Vec3 post = Vec3.atBottomCenterOf(posts.isEmpty() ? war[0].camp() : posts.getFirst());
            Vec3 way = post.subtract(banner).multiply(1.0, 0.0, 1.0).normalize();
            double s = Math.clamp(t / 190.0, 0.0, 1.0);
            s = s * s * (3.0 - 2.0 * s);
            Vec3 from = banner.add(way.scale(-15.0)).add(way.z * 4.0, 15.0, -way.x * 4.0);
            Vec3 to = post.add(way.scale(-13.0)).add(way.z * 5.0, 4.2, -way.x * 5.0);
            Vec3 eye = from.add(to.subtract(from).scale(s));
            Vec3 look = banner.add(way.scale(20.0)).add(0.0, 2.0, 0.0).lerp(post.add(0.0, 1.0, 0.0), s);
            var player = Minecraft.getInstance().player;
            Vec3 d = look.subtract(eye);
            float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
            player.setDeltaMovement(Vec3.ZERO);
            player.snapTo(eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
            player.setOldPosAndRot();
            player.yHeadRot = player.yHeadRotO = yaw;
        }));
        // der Herold am zweiten Tag
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %d %d %d", OX + 3, g[0], OZ - 4))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            var herald = WarPlans.devHerald(level, war[0]);
            KingdomsAtWar.LOGGER.info("[Showcase] Herold: {}", herald == null ? "keiner" : herald.blockPosition().toShortString());
        }));
        steps.add(Step.waitTicks(260));
        steps.add(Step.screenshot("ring_herold"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> WarPlans.dismiss(level, war[0])));
    }

    private static void town(Deque<Step> steps, int[] g) {
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 1000"));
        steps.add(Step.command("tp @s " + OX + " 140 " + (OZ + 30) + " 180 30"));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int cx = (OX - WIDE) >> 4; cx <= (OX + WIDE) >> 4; cx++) {
                for (int cz = (OZ - WIDE) >> 4; cz <= (OZ + WIDE) >> 4; cz++) {
                    level.getChunk(cx, cz);
                    level.setChunkForced(cx, cz, true);
                }
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, OX, OZ);
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            BlockState dirt = Blocks.DIRT.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = OX - WIDE; x <= OX + WIDE; x++) {
                for (int z = OZ - WIDE; z <= OZ + WIDE; z++) {
                    for (int dy = -3; dy <= 30; dy++) {
                        level.setBlock(new BlockPos(x, y + dy, z), dy < -1 ? dirt : dy == -1 ? grass : air, Block.UPDATE_CLIENTS);
                    }
                    int plant = level.getRandom().nextInt(100);
                    if (plant < 17) {
                        level.setBlock(new BlockPos(x, y, z), (plant < 15 ? Blocks.SHORT_GRASS : plant == 15 ? Blocks.OXEYE_DAISY : Blocks.DANDELION).defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            for (int x = -96; x < 96; x += 32) {
                for (int z = -96; z < 96; z += 32) {
                    level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                            "fillbiome " + (OX + x) + " " + (y - 8) + " " + (OZ + z) + " " + (OX + x + 31) + " " + (y + 23) + " " + (OZ + z + 31) + " minecraft:meadow");
                }
            }
            g[0] = y;
        }));
        steps.add(Step.until(() -> g[0] != Integer.MIN_VALUE, 1200));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos banner = new BlockPos(OX, g[0], OZ);
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.NORTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(player, level, banner);
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            if (town == null) {
                KingdomsAtWar.LOGGER.error("[Showcase] Keine Siedlung");
                return;
            }
            TownManager.buildInstantly(level, town, BuildingType.HOUSE, new BlockPos(OX - 13, g[0], OZ + 6), Rotation.CLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.SMITHY, new BlockPos(OX + 12, g[0], OZ + 8), Rotation.COUNTERCLOCKWISE_90);
            TownManager.buildInstantly(level, town, BuildingType.TOWNHOUSE, new BlockPos(OX - 14, g[0], OZ - 10), Rotation.CLOCKWISE_90);
            SoldierType[] types = {SoldierType.KNIGHT, SoldierType.SWORDSMAN, SoldierType.CAPTAIN, SoldierType.SWORDSMAN, SoldierType.ARCHER, SoldierType.KNIGHT, SoldierType.SWORDSMAN,
                    SoldierType.ARCHER, SoldierType.KNIGHT, SoldierType.SWORDSMAN, SoldierType.ARCHER, SoldierType.KNIGHT};
            for (int i = 0; i < types.length; i++) {
                SoldierEntity soldier = ModEntities.SOLDIERS.get(types[i]).get().create(level, EntitySpawnReason.COMMAND);
                if (soldier == null) {
                    continue;
                }
                double a = i * Math.PI * 2 / types.length;
                BlockPos post = banner.offset((int) Math.round(Math.cos(a) * 6), 0, (int) Math.round(Math.sin(a) * 6));
                soldier.snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.0f, 0.0f);
                level.addFreshEntity(soldier);
                soldier.recruitBy(player);
                soldier.setMode(SoldierEntity.MODE_HOLD, post);
                soldier.setPersistenceRequired();
            }
            RealmState.of(level).declareWar(Realm.EISENMARK, player.getUUID());
            RealmState.of(level).save(level);
        }));
        steps.add(Step.waitTicks(40));
    }

    private static void camp(Deque<Step> steps, War[] war) {
        // das Lager
        // (Winkel vom Tor aus gemessen)
        double[][] shots = {{0.0, 26.0, 9.0}, {35.0, 24.0, 13.0}, {8.0, 12.5, 2.6}, {150.0, 27.0, 12.0}, {-20.0, 5.5, 2.4}};
        for (int i = 0; i < shots.length; i++) {
            double[] shot = shots[i];
            steps.add(gate(war, shot[0], shot[1], shot[2]));
            steps.add(Step.waitTicks(30));
            steps.add(Step.waitForChunks(600));
            steps.add(Step.screenshot("lager_" + (i + 1)));
        }
        steps.add(Step.command("time set 18000"));
        steps.add(gate(war, -30.0, 24.0, 9.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lager_nacht"));
        steps.add(Step.command("time set 1000"));
        steps.add(Step.server(level -> WarPlans.dismiss(level, war[0])));
        steps.add(Step.waitTicks(20));
        // der Angriff
        steps.add(Step.once(minecraft -> war[0] = null));
        // (Zuschauer zählen nicht als Verteidiger)
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
        steps.add(force(war, Stage.ASSAULT));
        steps.add(Step.until(() -> war[0] != null, 400));
        steps.add(Step.hud(true));
        steps.add(column(war, -7.0, 2.6, 2.5));
        steps.add(Step.until(() -> !men(war).isEmpty(), 200));
        steps.add(column(war, -7.0, 2.6, 2.5));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("angriff_1"));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(60));
        steps.add(column(war, 9.0, 2.4, 4.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("angriff_2"));
        steps.add(Step.until(() -> near(war, 14.0), 1000));
        steps.add(look(() -> war[0].banner(), 300.0, 13.0, 5.0, 1.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("angriff_3"));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Angriff mit {} Kriegern im Feld: {} Bilder je Sekunde", war[0].men().size(), minecraft.getFps())));
        steps.add(look(() -> war[0].banner(), 265.0, 8.0, 2.2, 1.2));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("angriff_4"));
        steps.add(look(() -> war[0].banner(), 90.0, 24.0, 13.0, 1.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("angriff_5"));
        steps.add(Step.server(level -> WarPlans.dismiss(level, war[0])));
    }

    /** Die Kamera am Lager: {@code angle} Grad neben dem Tor, Abstand von der Mitte und Höhe; sie blickt über die Mitte hinweg. */
    private static Step gate(War[] war, double angle, double distance, double height) {
        return view(minecraft -> {
            BlockPos camp = war[0].camp() == null ? war[0].banner() : war[0].camp();
            Vec3 center = Vec3.atBottomCenterOf(camp);
            double a = Math.atan2(war[0].banner().getZ() - camp.getZ(), war[0].banner().getX() - camp.getX()) + Math.toRadians(angle);
            Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            return new Vec3[] {center.add(dir.scale(distance)).add(0.0, height, 0.0), center.add(dir.scale(-3.0)).add(0.0, 1.8, 0.0)};
        });
    }

    /** Der Rat der Herrscher im Thronsaal von Rabenstein (die Burg steht dort, wo das Spiel sie sucht). */
    static void council(Deque<Step> steps) {
        DisguiseShowcase.Stage castle = new DisguiseShowcase.Stage();
        net.minecraft.world.level.ChunkPos[] seat = {null};
        War[] war = {null};
        BlockPos[] throne = {null};
        steps.add(Step.hud(false));
        for (String command : new String[] {"time set 6000", "gamerule spawn_monsters false", "gamerule max_block_modifications 4000000", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> seat[0] = io.github.sirschrolli.kingdomsatwar.war.RealmWar.seatChunk(level, Realm.RABENSTEIN)));
        steps.add(Step.until(() -> seat[0] != null, 400));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(
                "tp @s " + seat[0].getMiddleBlockX() + " 120 " + (seat[0].getMiddleBlockZ() + 60) + " 180 20")));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            DisguiseShowcase.build(level, castle);
            var structure = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                    .getValue(io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures.REALM_CASTLE_STRUCTURE);
            var piece = new io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece(Realm.RABENSTEIN, castle.center, Rotation.NONE, 377L,
                    io.github.sirschrolli.kingdomsatwar.war.CastleStyle.Climate.TEMPERATE);
            level.getChunkAt(castle.center).setStartForStructure(structure, new net.minecraft.world.level.levelgen.structure.StructureStart(structure,
                    net.minecraft.world.level.ChunkPos.containing(castle.center), 0, new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(List.of(piece))));
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            BlockPos banner = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, castle.center.offset(0, 0, 104));
            BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState().setValue(TownBannerBlock.FACING, Direction.NORTH);
            level.setBlock(banner, lower, Block.UPDATE_ALL);
            level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            TownManager.placeBanner(player, level, banner);
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            throne[0] = piece.world(piece.plan().throne());
            war[0] = WarPlans.force(level, player.getUUID(), town, List.of(Realm.RABENSTEIN, Realm.EISENMARK, Realm.DORNFELS, Realm.SILBERAU), Stage.COUNCIL, 200);
            WarPlans.delay(level, war[0], 4000L);
        }));
        steps.add(Step.until(() -> war[0] != null, 1200));
        steps.add(view(minecraft -> new Vec3[] {Vec3.atBottomCenterOf(throne[0]).add(4.5, 3.4, 11.5), Vec3.atBottomCenterOf(throne[0]).add(0.0, 1.3, 2.5)}));
        steps.add(Step.waitTicks(120));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.hud(true));
        for (int i = 0; i < 4; i++) {
            double[] eye = new double[][] {{4.5, 3.4, 11.5}, {-3.2, 2.2, 8.8}, {0.0, 2.1, 9.5}, {5.2, 2.6, 1.0}}[i];
            double[] at = new double[][] {{0.0, 1.3, 2.5}, {0.6, 1.4, 3.0}, {0.0, 1.5, 1.0}, {-0.6, 1.2, 4.6}}[i];
            steps.add(view(minecraft -> new Vec3[] {Vec3.atBottomCenterOf(throne[0]).add(eye[0], eye[1], eye[2]), Vec3.atBottomCenterOf(throne[0]).add(at[0], at[1], at[2])}));
            steps.add(Step.waitTicks(60));
            steps.add(Step.screenshot("rat_" + (i + 1)));
        }
        steps.add(Step.server(level -> WarPlans.dismiss(level, war[0])));
    }

    private static Step force(War[] war, Stage stage) {
        return Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            if (town != null) {
                war[0] = WarPlans.force(level, player.getUUID(), town, List.of(Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS), stage, 168);
            }
        });
    }

    private static List<RealmWarriorEntity> men(War[] war) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        List<RealmWarriorEntity> out = new ArrayList<>();
        if (server != null && war[0] != null) {
            ServerLevel level = server.overworld();
            for (UUID id : List.copyOf(war[0].men())) {
                if (level.getEntity(id) instanceof RealmWarriorEntity man) {
                    out.add(man);
                }
            }
        }
        return out;
    }

    private static boolean near(War[] war, double radius) {
        return war[0] != null && men(war).stream().anyMatch(man -> man.distanceToSqr(Vec3.atCenterOf(war[0].banner())) < radius * radius);
    }

    /** Die Kamera um einen Ort: Winkel, Abstand, Höhe; sie blickt auf {@code up} Blöcke über ihm. */
    private static Step look(java.util.function.Supplier<BlockPos> at, double angle, double distance, double height, double up) {
        return view(minecraft -> {
            Vec3 center = Vec3.atBottomCenterOf(at.get());
            double a = Math.toRadians(angle);
            return new Vec3[] {center.add(Math.cos(a) * distance, height, Math.sin(a) * distance), center.add(0.0, up, 0.0)};
        });
    }

    /** Die Kamera an der ersten Kolonne: {@code ahead} Blöcke vor ihr (zum Banner hin; negativ: dahinter). */
    private static Step column(War[] war, double ahead, double height, double side) {
        return view(minecraft -> {
            List<RealmWarriorEntity> men = men(war);
            Vec3 banner = Vec3.atBottomCenterOf(war[0].banner());
            Vec3 at = men.isEmpty() ? banner : men.getFirst().position();
            Vec3 dir = banner.subtract(at).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 eye = at.add(dir.scale(ahead)).add(-dir.z * side, height, dir.x * side);
            return new Vec3[] {eye, ahead > 0.0 ? at.add(0.0, 1.2, 0.0) : at.add(dir.scale(12.0)).add(0.0, 1.0, 0.0)};
        });
    }

    private static Step view(Function<Minecraft, Vec3[]> eyes) {
        return Step.once(minecraft -> {
            Vec3[] v = eyes.apply(minecraft);
            Vec3 d = v[1].subtract(v[0]);
            double yaw = Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0;
            double pitch = -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.2f %.2f", v[0].x, v[0].y - 1.62, v[0].z, yaw, pitch));
        });
    }
}
