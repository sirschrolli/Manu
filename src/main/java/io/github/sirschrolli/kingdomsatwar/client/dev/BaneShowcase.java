package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.dungeon.DungeonClient;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMap;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShifts;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Die Flüche und Segen der Dungeons im Bild ({@code dungeon_flueche}, Ende 3.2.5): eine Heilquelle, eine falsche Tür (zu und offen,
 * mit hervorgeschnellten Stacheln), ein versiegelter Bogen, bröckelnder Boden, der Kobold mit seiner Beute, der Verfolger, das Irrlicht,
 * der graue Schleier, dichter Nebel, erloschene Lichter und die Karte des Kartographen in der Hand.
 */
final class BaneShowcase {
    private static final int SPRINGS = 940;
    private static final int DOORS = 941;
    private static final String DIM = DungeonTheme.CRYPT.level().identifier().toString();

    private BaneShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        /** Je Bild der Befehl, der die Kamera stellt (erst beim Bauen bekannt). */
        final Map<String, String> cams = new ConcurrentHashMap<>();
        volatile DungeonWorlds.Dungeon springs;
        volatile BlockPos door;
        volatile Direction doorFacing;
        volatile BlockPos crumble;
    }

    static void banes(Deque<Step> steps) {
        Stage stage = new Stage();
        long seed = pick();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule advance_time false", "time set 6000", "weather clear", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> {
            try {
                build(level, seed, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Flüche: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(20));
        for (String name : new String[] {"segen_quelle", "fluch_falsche_tuer", "fluch_versiegelt", "fluch_kobold", "fluch_verfolger", "segen_irrlicht"}) {
            shot(steps, stage, name);
        }
        // die falsche Tür, geöffnet: dahinter die Stachelkammer mit dem Köder
        steps.add(Step.server(level -> {
            ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CRYPT);
            BlockPos door = stage.door;
            if (realm == null || door == null) {
                return;
            }
            for (BlockPos pos : new BlockPos[] {door, door.above()}) {
                BlockState state = realm.getBlockState(pos);
                if (state.getBlock() instanceof DoorBlock) {
                    realm.setBlock(pos, state.setValue(DoorBlock.OPEN, true), Block.UPDATE_CLIENTS);
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(door.offset(-4, 0, -4), door.offset(4, 0, 4))) {
                BlockState state = realm.getBlockState(pos);
                if (state.getBlock() instanceof DungeonSpikesBlock) {
                    realm.setBlock(pos, state.setValue(DungeonSpikesBlock.EXTENDED, true), Block.UPDATE_CLIENTS);
                }
            }
        }));
        shot(steps, stage, "fluch_falsche_tuer_offen");
        // bröckelnder Boden: eine Grube, kurz nachdem die Platten wegbrachen
        steps.add(Step.server(level -> {
            ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CRYPT);
            BlockPos at = stage.crumble;
            if (realm != null && at != null) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        DungeonShifts.breakPlate(realm, at.offset(dx, 0, dz));
                    }
                }
            }
        }));
        steps.add(Step.waitTicks(DungeonShifts.CRUMBLE_DELAY + 6));
        shot(steps, stage, "fluch_broeckeln");
        // der graue Schleier, dichter Nebel, erloschene Lichter – in der Halle
        steps.add(Step.server(level -> player(level).addPostEffect(KingdomsAtWar.id("grey_veil"))));
        shot(steps, stage, "fluch_grau");
        steps.add(Step.server(level -> {
            player(level).removePostEffect(KingdomsAtWar.id("grey_veil"));
            player(level).setData(ModAttachments.DUNGEON_BANE, DungeonBane.THICK_FOG.id());
        }));
        shot(steps, stage, "fluch_nebel");
        steps.add(Step.server(level -> player(level).setData(ModAttachments.DUNGEON_BANE, DungeonBane.FLICKERING_LIGHTS.id())));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.cams.getOrDefault("fluch_flackern", "say ?"))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.until(() -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            return level != null && DungeonClient.blackout(level.getGameTime(), false) > 0.9f;
        }, 1400));
        steps.add(Step.screenshot("fluch_flackern"));
        steps.add(Step.server(level -> player(level).setData(ModAttachments.DUNGEON_BANE, "")));
        // die Karte des Kartographen (in einem Rahmen an der Wand der Ankunft)
        shot(steps, stage, "segen_karte");
        steps.add(Step.quit());
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void shot(Deque<Step> steps, Stage stage, String name) {
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.cams.getOrDefault(name, "say kein Bild " + name))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    /** Ein Gruftsamen, dessen oberste Ebene eine Halle, zwei Kammern und zwei Gänge hat. */
    private static long pick() {
        for (int k = 0; k < 20000; k++) {
            long seed = 0xBA4E0000L + k * 7919L;
            DungeonPlan plan = DungeonPlan.of(seed);
            int halls = 0;
            int chambers = 0;
            int passages = 0;
            for (Room room : plan.rooms(0)) {
                halls += room.kind == Kind.HALL ? 1 : 0;
                chambers += room.kind == Kind.CHAMBER || room.kind == Kind.GUARD ? 1 : 0;
                passages += room.kind == Kind.PASSAGE ? 1 : 0;
            }
            if (halls >= 1 && chambers >= 3 && passages >= 2) {
                return seed;
            }
        }
        return 0xBA4E0000L;
    }

    // =====================================================================================
    // Bauen und die Kameras stellen
    // =====================================================================================

    private static String cam(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f %.1f %.1f", DIM, eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    /** Die Mitte eines Felds (auf Bodenhöhe). */
    private static Vec3 center(int index, Room room, int i, int j) {
        BlockPos corner = DungeonRealm.corner(index);
        return new Vec3(corner.getX() + i * DungeonRealm.CELL + 7.5, DungeonRealm.floorY(room.floor), corner.getZ() + j * DungeonRealm.CELL + 7.5);
    }

    private static List<Room> rooms(DungeonPlan plan, Kind... kinds) {
        List<Room> out = new ArrayList<>();
        for (Room room : plan.rooms(0)) {
            for (Kind kind : kinds) {
                if (room.kind == kind) {
                    out.add(room);
                }
            }
        }
        return out;
    }

    private static void build(ServerLevel overworld, long seed, Stage stage) {
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), DungeonTheme.CRYPT);
        if (realm == null) {
            stage.lit = true;
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        BlockPos gate = new BlockPos(0, 100, 0);
        DungeonWorlds.Dungeon springs = worlds.createAt(SPRINGS, overworld.dimension(), gate, DungeonTheme.CRYPT, seed, DungeonBane.HEALING_SPRINGS);
        DungeonWorlds.build(realm, springs, 0);
        DungeonWorlds.Dungeon doors = worlds.createAt(DOORS, overworld.dimension(), gate.east(30), DungeonTheme.CRYPT, seed, DungeonBane.FALSE_DOORS);
        DungeonWorlds.build(realm, doors, 0);
        worlds.save(overworld.getServer());
        stage.springs = springs;
        DungeonPlan plan = springs.plan();
        int y0 = DungeonRealm.floorY(0);
        BlockPos corner = DungeonRealm.corner(SPRINGS);
        int size = plan.grid * DungeonRealm.CELL;
        // die Gegner der obersten Ebene gehen (sie sollen nicht durchs Bild laufen)
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(corner.getX(), y0 - 2, corner.getZ(),
                corner.getX() + size, y0 + 12, corner.getZ() + size), m -> m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
            mob.discard();
        }
        // die Heilquelle
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(0, y0, 0), corner.offset(size, y0, size))) {
            if (realm.getBlockState(pos).is(Blocks.BUBBLE_COLUMN) && realm.getBlockState(pos.below()).is(Blocks.SOUL_SAND)) {
                Vec3 at = Vec3.atBottomCenterOf(pos);
                stage.cams.put("segen_quelle", cam(at.add(3.2, 2.6, 3.2), at.add(0.0, 0.3, 0.0)));
                break;
            }
        }
        // die falsche Tür
        BlockPos doorCorner = DungeonRealm.corner(DOORS);
        for (BlockPos pos : BlockPos.betweenClosed(doorCorner.offset(0, y0, 0), doorCorner.offset(size, y0, size))) {
            BlockState state = realm.getBlockState(pos);
            // (nur die falschen Türen – die Drehregale der Geheimgänge sind auch Türen)
            if ((state.is(Blocks.DARK_OAK_DOOR) || state.is(Blocks.IRON_DOOR)) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                Direction facing = state.getValue(DoorBlock.FACING);
                BlockPos door = pos.immutable();
                // auf welcher Seite der Raum liegt: dort, wo keine Stacheln sind
                Direction room = realm.getBlockState(door.relative(facing)).getBlock() instanceof DungeonSpikesBlock ? facing.getOpposite() : facing;
                stage.door = door;
                stage.doorFacing = room;
                Vec3 at = Vec3.atBottomCenterOf(door);
                stage.cams.put("fluch_falsche_tuer", cam(at.add(room.getStepX() * 4.5 + room.getClockWise().getStepX() * 1.5, 1.9,
                        room.getStepZ() * 4.5 + room.getClockWise().getStepZ() * 1.5), at.add(0.0, 1.1, 0.0)));
                stage.cams.put("fluch_falsche_tuer_offen", cam(at.add(room.getStepX() * 1.6, 2.2, room.getStepZ() * 1.6),
                        at.add(-room.getStepX() * 3.0, 0.0, -room.getStepZ() * 3.0)));
                break;
            }
        }
        // ein versiegelter Bogen: Gitter darin, davor ein Gegner
        List<Room> chambers = rooms(plan, Kind.CHAMBER, Kind.GUARD);
        for (Room room : chambers) {
            int[] arch = null;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (plan.link(0, room.i0, room.j0, dir) == Link.ARCH && !room.covers(room.i0 + dir.getStepX(), room.j0 + dir.getStepZ())) {
                    arch = new int[] {room.i0, room.j0, dir.get3DDataValue()};
                    break;
                }
            }
            if (arch == null) {
                continue;
            }
            Direction dir = Direction.from3DDataValue(arch[2]);
            for (BlockPos pos : DungeonBuilder.opening(SPRINGS, 0, arch[0], arch[1], dir, Link.ARCH)) {
                realm.setBlock(pos, Block.updateFromNeighbourShapes(Blocks.IRON_BARS.defaultBlockState(), realm, pos), Block.UPDATE_ALL);
            }
            Vec3 mid = center(SPRINGS, room, arch[0], arch[1]);
            Vec3 bars = mid.add(dir.getStepX() * 7.0, 0.0, dir.getStepZ() * 7.0);
            var zombie = ModEntities.ZOMBIE.get().create(realm, EntitySpawnReason.MOB_SUMMONED);
            if (zombie != null) {
                Vec3 at = bars.subtract(dir.getStepX() * 2.2, 0.0, dir.getStepZ() * 2.2).add(dir.getClockWise().getStepX() * 1.2, 0.0,
                        dir.getClockWise().getStepZ() * 1.2);
                zombie.snapTo(at.x, at.y, at.z, dir.getOpposite().toYRot(), 0.0f);
                zombie.setNoAi(true);
                zombie.setPersistenceRequired();
                realm.addFreshEntity(zombie);
            }
            stage.cams.put("fluch_versiegelt", cam(mid.subtract(dir.getStepX() * 2.0, -2.0, dir.getStepZ() * 2.0)
                    .add(dir.getCounterClockWise().getStepX() * 1.5, 0.0, dir.getCounterClockWise().getStepZ() * 1.5), bars.add(0.0, 1.5, 0.0)));
            chambers.remove(room);
            break;
        }
        // bröckelnder Boden in einer anderen Kammer
        if (!chambers.isEmpty()) {
            Room room = chambers.getFirst();
            Vec3 mid = center(SPRINGS, room, room.i0, room.j0);
            BlockPos at = null;
            for (int r = 0; r <= 4 && at == null; r++) {
                for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(mid).offset(-r, -1, -r), BlockPos.containing(mid).offset(r, -1, r))) {
                    boolean all = true;
                    for (int dx = -1; dx <= 1 && all; dx++) {
                        for (int dz = -1; dz <= 1 && all; dz++) {
                            all = DungeonShifts.plate(realm, pos.offset(dx, 0, dz));
                        }
                    }
                    if (all) {
                        at = pos.immutable();
                        break;
                    }
                }
            }
            if (at != null) {
                stage.crumble = at;
                Vec3 pit = Vec3.atCenterOf(at);
                stage.cams.put("fluch_broeckeln", cam(pit.add(2.8, 3.4, 2.8), pit.add(0.0, -0.3, 0.0)));
            }
            chambers.remove(room);
        }
        // der Kobold mit seiner Beute (in einer Kammer), der Verfolger und das Irrlicht (in den Gängen)
        Room thiefRoom = chambers.isEmpty() ? rooms(plan, Kind.HALL).getFirst() : chambers.getFirst();
        Vec3 thiefAt = center(SPRINGS, thiefRoom, thiefRoom.i0, thiefRoom.j0).add(0.0, 1.7, 0.0);
        var sprite = ModEntities.ALLAY.get().create(realm, EntitySpawnReason.EVENT);
        if (sprite != null) {
            sprite.snapTo(thiefAt.x, thiefAt.y, thiefAt.z, 200.0f, 0.0f);
            sprite.finalizeSpawn(realm, realm.getCurrentDifficultyAt(BlockPos.containing(thiefAt)), EntitySpawnReason.EVENT, null);
            sprite.setNoAi(true);
            sprite.setNoGravity(true);
            sprite.setPersistenceRequired();
            sprite.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
            realm.addFreshEntity(sprite);
            stage.cams.put("fluch_kobold", cam(thiefAt.add(1.1, 0.25, 1.7), thiefAt.add(0.0, 0.05, 0.0)));
        }
        List<Room> passages = rooms(plan, Kind.PASSAGE);
        if (!passages.isEmpty()) {
            Room passage = passages.getFirst();
            Direction along = Direction.SOUTH;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (plan.link(0, passage.i0, passage.j0, dir) != null) {
                    along = dir;
                    break;
                }
            }
            Vec3 mid = center(SPRINGS, passage, passage.i0, passage.j0);
            var stalker = ModEntities.SHADE_STALKER.get().create(realm, EntitySpawnReason.EVENT);
            if (stalker != null) {
                Vec3 at = mid.add(along.getStepX() * 3.0, 0.0, along.getStepZ() * 3.0);
                stalker.snapTo(at.x, at.y, at.z, along.getOpposite().toYRot(), 0.0f);
                stalker.setNoAi(true);
                stalker.setPersistenceRequired();
                realm.addFreshEntity(stalker);
                stage.cams.put("fluch_verfolger", cam(mid.subtract(along.getStepX() * 2.5, -1.7, along.getStepZ() * 2.5), at.add(0.0, 1.5, 0.0)));
            }
        }
        if (passages.size() > 1) {
            Room passage = passages.get(1);
            Direction along = Direction.SOUTH;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (plan.link(0, passage.i0, passage.j0, dir) != null) {
                    along = dir;
                    break;
                }
            }
            Vec3 mid = center(SPRINGS, passage, passage.i0, passage.j0);
            var wisp = ModEntities.WILL_O_WISP.get().create(realm, EntitySpawnReason.EVENT);
            if (wisp != null) {
                Vec3 at = mid.add(along.getStepX() * 3.5, 2.0, along.getStepZ() * 3.5);
                wisp.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
                wisp.setNoAi(true);
                wisp.setNoGravity(true);
                wisp.setPersistenceRequired();
                realm.addFreshEntity(wisp);
                stage.cams.put("segen_irrlicht", cam(mid.subtract(along.getStepX() * 2.5, -1.6, along.getStepZ() * 2.5), at));
            }
        }
        // die Halle: grauer Schleier, Nebel, erloschene Lichter
        List<Room> halls = rooms(plan, Kind.HALL);
        if (!halls.isEmpty()) {
            Room hall = halls.getFirst();
            Vec3 a = center(SPRINGS, hall, hall.i0, hall.j0);
            Vec3 b = center(SPRINGS, hall, hall.i1, hall.j1);
            Vec3 axis = b.subtract(a).normalize();
            String view = cam(a.subtract(axis.scale(4.5)).add(0.0, 3.2, 0.0), b.add(axis.scale(3.0)).add(0.0, 1.2, 0.0));
            stage.cams.put("fluch_grau", view);
            stage.cams.put("fluch_nebel", view);
            stage.cams.put("fluch_flackern", view);
        }
        // die Karte: in einem Rahmen an einer Seitenwand der Ankunft
        Room start = plan.first(Kind.START);
        if (start != null) {
            for (Direction dir : new Direction[] {Direction.EAST, Direction.WEST, Direction.SOUTH}) {
                if (plan.link(0, start.i0, start.j0, dir) != null) {
                    continue;
                }
                Vec3 mid = center(SPRINGS, start, start.i0, start.j0);
                BlockPos at = BlockPos.containing(mid.add(dir.getStepX() * 6.0, 2.0, dir.getStepZ() * 6.0));
                if (!realm.getBlockState(at).isAir() || realm.getBlockState(at.relative(dir)).isAir()) {
                    continue;
                }
                net.minecraft.world.entity.decoration.ItemFrame frame = new net.minecraft.world.entity.decoration.ItemFrame(realm, at, dir.getOpposite());
                frame.setItem(DungeonMap.mapFor(realm, springs, 0), false);
                realm.addFreshEntity(frame);
                Vec3 face = Vec3.atCenterOf(at);
                stage.cams.put("segen_karte", cam(face.add(-dir.getStepX() * 1.45, 0.05, -dir.getStepZ() * 1.45), face));
                break;
            }
        }
        List<CompletableFuture<?>> pending = new ArrayList<>();
        var light = realm.getChunkSource().getLightEngine();
        for (int index : new int[] {SPRINGS, DOORS}) {
            BlockPos c = DungeonRealm.corner(index);
            for (int cx = (c.getX() - 8) >> 4; cx <= (c.getX() + size + 8) >> 4; cx++) {
                for (int cz = (c.getZ() - 8) >> 4; cz <= (c.getZ() + size + 8) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }
}
