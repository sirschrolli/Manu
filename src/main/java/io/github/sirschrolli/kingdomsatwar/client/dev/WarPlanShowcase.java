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
        steps.add(force(war, Stage.CAMP));
        steps.add(Step.until(() -> war[0] != null, 400));
        steps.add(Step.waitTicks(60));
        // das Lager
        for (int i = 0; i < 4; i++) {
            double[] shot = new double[][] {{0.0, 34.0, 15.0}, {150.0, 17.0, 5.0}, {250.0, 9.0, 2.2}, {60.0, 12.0, 3.0}}[i];
            steps.add(look(() -> war[0].camp() == null ? war[0].banner() : war[0].camp(), shot[0], shot[1], shot[2], 1.5));
            steps.add(Step.waitTicks(30));
            steps.add(Step.waitForChunks(600));
            steps.add(Step.screenshot("lager_" + (i + 1)));
        }
        steps.add(Step.command("time set 18000"));
        steps.add(look(() -> war[0].camp() == null ? war[0].banner() : war[0].camp(), 200.0, 24.0, 8.0, 1.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lager_nacht"));
        steps.add(Step.command("time set 1000"));
        steps.add(Step.server(level -> WarPlans.dismiss(level, war[0])));
        steps.add(Step.waitTicks(20));
        // der Angriff
        steps.add(Step.once(minecraft -> war[0] = null));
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
        steps.add(look(() -> war[0].banner(), 30.0, 17.0, 7.0, 1.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("angriff_3"));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Angriff mit {} Kriegern im Feld: {} Bilder je Sekunde", war[0].men().size(), minecraft.getFps())));
        steps.add(look(() -> war[0].banner(), 200.0, 10.0, 2.5, 1.2));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("angriff_4"));
        steps.add(look(() -> war[0].banner(), 110.0, 26.0, 14.0, 1.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("angriff_5"));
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
