package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCurses;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShape;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Die neuen Flüche im Bild ({@code fluche}, 3.2.10) – was man von ihnen sieht: ein Abgrund im Gang (unten die Leiter, an der Wand der
 * Sims), Falltüren über Stacheln (weggeklappt), Dornenranken in einem Bogen, die Nische mit eiserner Tür und Hebel, zäher Schlamm, ein
 * Totenpriester zwischen gepanzerten Gegnern (sein Faden aus Seelenlicht heilt sie), die Flut hinter Gittern und der Schatten im Rücken
 * (von vorn gesehen: der Spieler ahnt nichts).
 */
final class CurseShowcase {
    /** Die Nummern der beiden vorgeführten Dungeons: eine Gruft mit allen Flüchen, die am Bau etwas ändern, und eine mit der Flut. */
    private static final int BUILT = 960;
    private static final int FLOODED = 961;
    private static final String DIM = DungeonTheme.CRYPT.level().identifier().toString();
    private static final List<DungeonBane> BANES = List.of(DungeonBane.CHASMS, DungeonBane.TRAPDOORS, DungeonBane.THORN_VINES,
            DungeonBane.SWAPPED_LEVERS, DungeonBane.TOUGH_MUD, DungeonBane.DEATH_PRIEST, DungeonBane.ARMORED_FOES);
    /** Der Blick des Spielers beim Schatten im Rücken: ein wenig nach unten (so steht die Kamera vor ihm etwas tiefer). */
    private static final float PITCH = 8.0f;

    private CurseShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        /** Je Bild der Befehl, der die Kamera stellt (erst beim Bauen bekannt). */
        final Map<String, String> cams = new ConcurrentHashMap<>();
        /** (nur auf dem Server-Faden berührt) */
        final List<BlockPos> hatches = new ArrayList<>();
        final List<BlockPos> door = new ArrayList<>();
        /** (nach der Kennung: wird der Chunk entladen und wieder geladen, sind es neue Wesen mit neuen Nummern) */
        final List<java.util.UUID> wounded = new ArrayList<>();
        volatile DungeonWorlds.@Nullable Dungeon flooded;
        volatile @Nullable Room floodRoom;
        volatile @Nullable Vec3 feet;
        volatile float yaw;
        volatile @Nullable Vec3 shadow;
    }

    static void curses(Deque<Step> steps) {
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
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty normal", "gamerule advance_time false", "time set 6000",
                "weather clear", "gamemode spectator"}) {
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
        shot(steps, stage, "fluche_abgrund");
        // die Falltüren, weggeklappt: darunter Stufen hinab, Stacheln, Stufen hinauf
        steps.add(Step.server(level -> {
            ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CRYPT);
            for (BlockPos pos : stage.hatches) {
                BlockState state = realm.getBlockState(pos);
                if (state.is(Blocks.IRON_TRAPDOOR)) {
                    realm.setBlock(pos, state.setValue(TrapDoorBlock.OPEN, true), Block.UPDATE_CLIENTS);
                }
            }
        }));
        shot(steps, stage, "fluche_falltueren");
        shot(steps, stage, "fluche_ranken");
        // die Nische: die eiserne Tür offen (dahinter die Truhe), der Hebel daneben
        steps.add(Step.server(level -> {
            ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CRYPT);
            for (BlockPos pos : stage.door) {
                BlockState state = realm.getBlockState(pos);
                if (state.getBlock() instanceof DoorBlock) {
                    realm.setBlock(pos, state.setValue(DoorBlock.OPEN, true), Block.UPDATE_CLIENTS);
                }
            }
        }));
        shot(steps, stage, "fluche_hebel");
        shot(steps, stage, "fluche_schlamm");
        // der Totenpriester: die Gegner um ihn verwundet – alle zwei Sekunden heilt er sie, ein Faden aus Seelenlicht zu jedem
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.cams.getOrDefault("fluche_priester", "say kein Bild"))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> {
            ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CRYPT);
            for (java.util.UUID id : stage.wounded) {
                if (realm.getEntity(id) instanceof Mob mob) {
                    mob.setHealth(mob.getMaxHealth() * 0.25f);
                }
            }
        }));
        steps.add(Step.waitTicks(41));
        steps.add(Step.until(() -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            int phase = server == null ? 4 : server.getTickCount() % 40;
            return phase >= 3 && phase <= 7;
        }, 200));
        steps.add(Step.screenshot("fluche_priester"));
        // die Flut: Gitter fallen in die Bögen, dann steigt das Wasser
        steps.add(Step.server(level -> {
            ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CRYPT);
            if (realm != null && stage.flooded != null && stage.floodRoom != null) {
                DungeonCurses.floodNow(realm, stage.flooded, stage.floodRoom);
            }
        }));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.cams.getOrDefault("fluche_flut", "say kein Bild"))));
        steps.add(Step.waitTicks(170));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.screenshot("fluche_flut"));
        // der Schatten im Rücken – von vorn gesehen
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> shadow(level, stage)));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            // (enger: so füllen er und sein Schatten das Bild)
            minecraft.options.fov().set(50);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("fluche_schatten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.quit());
    }

    private static void shot(Deque<Step> steps, Stage stage, String name) {
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.cams.getOrDefault(name, "say kein Bild " + name))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    /** Eine Gruft, deren oberste Ebene von allem etwas hat: zwei Hebelräume, Gänge für Abgründe und Falltüren, Schlamm, Priester, Flut. */
    private static long pick() {
        for (int k = 0; k < 40000; k++) {
            long seed = 0x3210C0DEL + k * 7919L;
            DungeonPlan plan = DungeonPlan.of(seed);
            if (plan.shape == DungeonShape.ISLANDS) {
                continue;
            }
            List<Room> rooms = plan.rooms(0);
            long levers = rooms.stream().filter(DungeonFurnisher::leverRoom).count();
            long chasms = rooms.stream().filter(r -> r.kind == Kind.PASSAGE && r.id % 2 == 0).count();
            boolean pit = rooms.stream().anyMatch(r -> r.kind == Kind.PASSAGE && r.id % 2 == 1);
            boolean mud = rooms.stream().anyMatch(r -> (r.kind == Kind.CHAMBER || r.kind == Kind.GUARD || r.kind == Kind.HALL) && r.id % 3 == 0);
            boolean priest = rooms.stream().anyMatch(r -> (r.kind == Kind.GUARD || r.kind == Kind.HALL) && r.id % 3 != 2);
            boolean flood = rooms.stream().anyMatch(r -> (r.kind == Kind.CHAMBER || r.kind == Kind.GUARD || r.kind == Kind.HALL)
                    && Math.floorMod(r.id * 7 + 2, 3) == 0);
            long big = rooms.stream().filter(r -> r.kind == Kind.CHAMBER || r.kind == Kind.HALL || r.kind == Kind.GUARD).count();
            if (levers >= 2 && chasms >= 2 && pit && mud && priest && flood && big >= 5) {
                return seed;
            }
        }
        return 0x3210C0DEL;
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static String cam(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f %.1f %.1f", DIM, eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    private static Vec3 flat(Direction dir) {
        return new Vec3(dir.getStepX(), 0.0, dir.getStepZ());
    }

    /** Die Mitte der Mauer zwischen Feld (i, j) und seinem Nachbarn in Richtung {@code dir} (Bodenhöhe) – dort sitzt der Bogen. */
    private static Vec3 line(int index, int floor, int i, int j, Direction dir) {
        BlockPos corner = DungeonRealm.corner(index);
        int x = i * DungeonRealm.CELL + DungeonRealm.CELL / 2 + dir.getStepX() * (DungeonRealm.CELL / 2);
        int z = j * DungeonRealm.CELL + DungeonRealm.CELL / 2 + dir.getStepZ() * (DungeonRealm.CELL / 2);
        return new Vec3(corner.getX() + x + 0.5, DungeonRealm.floorY(floor), corner.getZ() + z + 0.5);
    }

    /** Der erste Bogen eines Raums – in derselben Reihe wie beim Einrichten (Feld i, Feld j, Richtung). */
    private static int @Nullable [] firstArch(DungeonPlan plan, Room room) {
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (!room.covers(i + dir.getStepX(), j + dir.getStepZ()) && plan.link(room.floor, i, j, dir) == Link.ARCH) {
                        return new int[] {i, j, dir.get2DDataValue()};
                    }
                }
            }
        }
        return null;
    }

    /** Hat die Kamera hier Luft (kein fester Block, kein Wasser im Umkreis von einem Drittel Block)? */
    private static boolean air(ServerLevel level, Vec3 eye) {
        BlockPos pos = BlockPos.containing(eye);
        return level.noCollision(new AABB(eye, eye).inflate(0.3)) && level.getFluidState(pos).isEmpty();
    }

    /** Freie Sicht von {@code from} nach {@code to}? */
    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType()
                == HitResult.Type.MISS;
    }

    /** Kann hier jemand stehen (zwei Blöcke frei, darunter Boden – auch Schlamm, der etwas nachgibt)? */
    private static boolean standable(ServerLevel level, Vec3 feet) {
        BlockPos pos = BlockPos.containing(feet.x, feet.y + 0.1, feet.z);
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getFluidState(pos).isEmpty() && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    private static int height(DungeonPlan plan, int index, Vec3 at) {
        Room room = DungeonRealm.room(plan, index, at.x, at.y + 0.5, at.z);
        return room == null ? 5 : DungeonBuilder.height(room);
    }

    /** Die erste Kamera unter den Vorschlägen, die Luft hat und freie Sicht auf {@code sight}. */
    private static @Nullable Vec3 first(ServerLevel level, List<Vec3> eyes, Vec3 sight) {
        for (Vec3 eye : eyes) {
            if (air(level, eye) && clear(level, eye, sight)) {
                return eye;
            }
        }
        return null;
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        return (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
    }

    private static void pose(Mob mob, Vec3 at, float yaw) {
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
    }

    /** Ein Untoter in Eisen, wie ihn die Gepanzerten Feinde schicken. */
    private static @Nullable Mob armored(ServerLevel realm) {
        Mob mob = ModEntities.ZOMBIE.get().create(realm, EntitySpawnReason.MOB_SUMMONED);
        if (mob == null) {
            return null;
        }
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        mob.setSilent(true);
        return mob;
    }

    // =====================================================================================
    // Bauen und die Kameras stellen
    // =====================================================================================

    private static void build(ServerLevel overworld, long seed, Stage stage) {
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), DungeonTheme.CRYPT);
        if (realm == null) {
            stage.lit = true;
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        BlockPos gate = new BlockPos(0, 100, 0);
        DungeonWorlds.Dungeon built = worlds.createAt(BUILT, overworld.dimension(), gate, DungeonTheme.CRYPT, seed, BANES);
        DungeonWorlds.build(realm, built, 0);
        DungeonWorlds.Dungeon flooded = worlds.createAt(FLOODED, overworld.dimension(), gate.east(30), DungeonTheme.CRYPT, seed, DungeonBane.FLOOD);
        DungeonWorlds.build(realm, flooded, 0);
        worlds.save(overworld.getServer());
        DungeonPlan plan = built.plan();
        int y0 = DungeonRealm.floorY(0);
        int size = plan.grid * DungeonRealm.CELL;
        BlockPos corner = DungeonRealm.corner(BUILT);
        AABB area = new AABB(corner.getX(), y0 - 12, corner.getZ(), corner.getX() + size + 1, y0 + 16, corner.getZ() + size + 1);

        // was die Flüche gebaut haben
        Map<Long, Integer> ladders = new HashMap<>();
        List<BlockPos> hatches = new ArrayList<>();
        List<BlockPos> doors = new ArrayList<>();
        List<BlockPos> mud = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(corner.getX(), y0 - 9, corner.getZ(), corner.getX() + size, y0 + 1, corner.getZ() + size)) {
            BlockState state = realm.getBlockState(pos);
            if (state.is(Blocks.LADDER) && pos.getY() < y0 - 1) {
                ladders.merge(BlockPos.asLong(pos.getX(), 0, pos.getZ()), 1, Integer::sum);
            } else if (state.is(Blocks.IRON_TRAPDOOR) && pos.getY() == y0 - 1) {
                hatches.add(pos.immutable());
            } else if (state.is(Blocks.IRON_DOOR) && pos.getY() == y0 && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                doors.add(pos.immutable());
            } else if (state.is(Blocks.MUD) && pos.getY() == y0 - 1) {
                mud.add(pos.immutable());
            }
        }

        // die Gegner: alle fort bis auf einen Totenpriester und zwei aus seinem Raum
        List<Mob> mobs = realm.getEntitiesOfClass(Mob.class, area, m -> m.isAlive() && m.entityTags().contains(DungeonFurnisher.MOB_TAG));
        Mob priest = mobs.stream().filter(m -> m.entityTags().contains(DungeonCurses.PRIEST_TAG)).findFirst().orElse(null);
        Room priestRoom = priest == null ? null : DungeonRealm.room(plan, BUILT, priest.getX(), priest.getY() + 0.5, priest.getZ());
        List<Mob> followers = new ArrayList<>();
        if (priestRoom != null) {
            for (Mob mob : mobs) {
                if (mob != priest && followers.size() < 2 && !mob.entityTags().contains(DungeonCurses.PRIEST_TAG)
                        && DungeonRealm.room(plan, BUILT, mob.getX(), mob.getY() + 0.5, mob.getZ()) == priestRoom
                        && mob.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)) {
                    followers.add(mob);
                }
            }
        }
        for (Mob mob : mobs) {
            if (mob != priest && !followers.contains(mob)) {
                mob.discard();
            }
        }

        chasm(realm, plan, ladders, stage);
        pit(realm, plan, hatches, stage);
        thorns(realm, plan, hatches, stage);
        lever(realm, plan, doors, stage);
        Room mudRoom = mud(realm, plan, mud, stage);
        if (priest != null && priestRoom != null) {
            priest(realm, plan, priest, priestRoom, followers, stage);
        }
        flood(realm, flooded, stage);
        shadowSpot(realm, plan, priestRoom, mudRoom, hatches, stage);

        List<CompletableFuture<?>> pending = new ArrayList<>();
        var light = realm.getChunkSource().getLightEngine();
        for (int index : new int[] {BUILT, FLOODED}) {
            BlockPos c = DungeonRealm.corner(index);
            for (int cx = (c.getX() - 8) >> 4; cx <= (c.getX() + size + 8) >> 4; cx++) {
                for (int cz = (c.getZ() - 8) >> 4; cz <= (c.getZ() + size + 8) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** Der Abgrund: von hinten im Gang steil hinab – das Loch mit der Leiter, an der Seite der Sims, oben der Bogen. */
    private static void chasm(ServerLevel realm, DungeonPlan plan, Map<Long, Integer> ladders, Stage stage) {
        int y0 = DungeonRealm.floorY(0);
        List<Long> keys = new ArrayList<>(ladders.keySet());
        keys.sort(Comparator.naturalOrder());
        // (erst ein Abgrund ohne Stachelplatten davor; gibt es keinen, dann doch einer mit)
        for (int pass = 0; pass < 2 * keys.size(); pass++) {
            long key = keys.get(pass % keys.size());
            boolean picky = pass < keys.size();
            if (ladders.get(key) < 6) {
                continue;
            }
            BlockPos ladder = BlockPos.of(key).atY(y0 - 2);
            BlockState state = realm.getBlockState(ladder);
            if (!state.is(Blocks.LADDER)) {
                continue;
            }
            Direction in = state.getValue(LadderBlock.FACING);
            Direction side = in.getOpposite().getClockWise();
            Vec3 line = new Vec3(ladder.getX() + 0.5 - in.getStepX() * 3, y0, ladder.getZ() + 0.5 - in.getStepZ() * 3);
            Vec3 hole = line.add(flat(in).scale(3.5)).add(flat(side).scale(-0.5));
            // (wirklich ein Abgrund – oben offen, unten Grund; kein Schacht zur nächsten Ebene)
            BlockPos far = BlockPos.containing(line.x + in.getStepX() * 4 - side.getStepX(), y0 - 1, line.z + in.getStepZ() * 4 - side.getStepZ());
            if (!realm.getBlockState(far).isAir() || realm.getBlockState(far.atY(y0 - 9)).isAir()) {
                continue;
            }
            // (kein Gang mit Stachelplatten davor: die nähmen dem Abgrund das Bild)
            boolean spikes = false;
            for (int d = 5; d <= 10 && !spikes; d++) {
                for (int w = -1; w <= 1 && !spikes; w++) {
                    BlockPos floor = BlockPos.containing(line.x + in.getStepX() * d + side.getStepX() * w, y0 - 1, line.z + in.getStepZ() * d
                            + side.getStepZ() * w);
                    spikes = realm.getBlockState(floor).getBlock() instanceof DungeonSpikesBlock
                            || realm.getBlockState(floor.above()).getBlock() instanceof DungeonSpikesBlock;
                }
            }
            if (spikes && picky) {
                continue;
            }
            // (wie einer, der sich über den Rand beugt: der Schacht hinab bis zum Grund, an der Wand gegenüber die Leiter, rechts der Sims)
            List<Vec3> eyes = new ArrayList<>();
            for (double d : new double[] {4.4, 4.8, 4.0}) {
                for (double w : new double[] {-0.5, 0.0, -1.0}) {
                    eyes.add(line.add(flat(in).scale(d)).add(flat(side).scale(w)).add(0.0, 2.2, 0.0));
                }
            }
            Vec3 eye = first(realm, eyes, hole.add(0.0, -1.0, 0.0));
            if (eye != null) {
                stage.cams.put("fluche_abgrund", cam(eye, line.add(flat(in).scale(3.0)).add(flat(side).scale(-0.5)).add(0.0, -6.0, 0.0)));
                return;
            }
        }
    }

    /** Die Falltüren: aus dem Raum schräg hinab auf die Grube (die Türen werden vor dem Bild weggeklappt). */
    private static void pit(ServerLevel realm, DungeonPlan plan, List<BlockPos> hatches, Stage stage) {
        int y0 = DungeonRealm.floorY(0);
        for (BlockPos hatch : hatches) {
            Room room = DungeonRealm.room(plan, BUILT, hatch.getX() + 0.5, y0 + 0.5, hatch.getZ() + 0.5);
            int[] arch = room == null ? null : firstArch(plan, room);
            if (arch == null) {
                continue;
            }
            Direction dir = Direction.from2DDataValue(arch[2]);
            Direction in = dir.getOpposite();
            Direction side = dir.getClockWise();
            Vec3 line = line(BUILT, 0, arch[0], arch[1], dir);
            Vec3 center = line.add(flat(in).scale(3.0));
            if (!realm.getBlockState(BlockPos.containing(center.x, y0 - 1, center.z)).is(Blocks.IRON_TRAPDOOR)) {
                continue;
            }
            // (steil von oben, längs der weggeklappten Türen: zwischen ihnen Stufen und Stacheln)
            List<Vec3> eyes = new ArrayList<>();
            double up = Math.min(3.1, DungeonBuilder.height(room) - 1.2);
            for (double d : new double[] {4.8, 5.3, 4.3}) {
                for (double w : new double[] {0.0, 0.8, -0.8}) {
                    eyes.add(line.add(flat(in).scale(d)).add(flat(side).scale(w)).add(0.0, up, 0.0));
                }
            }
            Vec3 eye = first(realm, eyes, center.add(0.0, 0.6, 0.0));
            if (eye == null) {
                continue;
            }
            for (int d = 2; d <= 4; d++) {
                for (int w = -1; w <= 1; w++) {
                    stage.hatches.add(BlockPos.containing(line.x + in.getStepX() * d + side.getStepX() * w, y0 - 1,
                            line.z + in.getStepZ() * d + side.getStepZ() * w));
                }
            }
            stage.cams.put("fluche_falltueren", cam(eye, center.add(0.0, -2.3, 0.0)));
            return;
        }
    }

    /** Die Dornenranken: aus einem großen Raum auf einen überwucherten Bogen (die Sträucher auf beiden Seiten; keine Falltüren davor). */
    private static void thorns(ServerLevel realm, DungeonPlan plan, List<BlockPos> hatches, Stage stage) {
        int y0 = DungeonRealm.floorY(0);
        List<Room> rooms = new ArrayList<>(plan.rooms(0));
        // (zuerst die großen Räume: aus ihnen ist mehr zu sehen)
        rooms.sort(Comparator.comparingInt(r -> r.kind == Kind.HALL || r.kind == Kind.CHAMBER || r.kind == Kind.GUARD ? 0 : 1));
        for (Room room : rooms) {
            for (int i = room.i0; i <= room.i1; i++) {
                for (int j = room.j0; j <= room.j1; j++) {
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        if (room.covers(i + dir.getStepX(), j + dir.getStepZ()) || plan.link(0, i, j, dir) != Link.ARCH) {
                            continue;
                        }
                        Direction in = dir.getOpposite();
                        Direction side = dir.getClockWise();
                        Vec3 line = line(BUILT, 0, i, j, dir);
                        BlockPos bush = BlockPos.containing(line.x + in.getStepX(), y0, line.z + in.getStepZ());
                        BlockPos far = BlockPos.containing(line.x + dir.getStepX(), y0, line.z + dir.getStepZ());
                        if (!realm.getBlockState(bush).is(Blocks.SWEET_BERRY_BUSH) || !realm.getBlockState(far).is(Blocks.SWEET_BERRY_BUSH)
                                || hatches.stream().anyMatch(h -> h.closerThan(bush, 8.0))) {
                            continue;
                        }
                        List<Vec3> eyes = new ArrayList<>();
                        for (double d : new double[] {6.0, 5.0, 7.0}) {
                            for (double w : new double[] {1.3, -1.3, 0.0}) {
                                eyes.add(line.add(flat(in).scale(d)).add(flat(side).scale(w)).add(0.0, 2.0, 0.0));
                            }
                        }
                        Vec3 eye = first(realm, eyes, line.add(0.0, 1.5, 0.0));
                        if (eye != null) {
                            stage.cams.put("fluche_ranken", cam(eye, line.add(flat(dir).scale(0.5)).add(0.0, 0.8, 0.0)));
                            return;
                        }
                    }
                }
            }
        }
    }

    /** Die Nische: vor der eisernen Tür (sie steht beim Bild offen, dahinter die Truhe), der Hebel rechts daneben. */
    private static void lever(ServerLevel realm, DungeonPlan plan, List<BlockPos> doors, Stage stage) {
        for (BlockPos door : doors) {
            Direction dir = realm.getBlockState(door).getValue(DoorBlock.FACING).getOpposite();
            Direction side = dir.getClockWise();
            BlockPos lever = door.relative(dir.getOpposite()).relative(side, 2).above();
            if (!realm.getBlockState(lever).is(Blocks.LEVER)) {
                continue;
            }
            Vec3 base = Vec3.atBottomCenterOf(door);
            List<Vec3> eyes = new ArrayList<>();
            for (double d : new double[] {3.6, 4.1, 3.1}) {
                for (double w : new double[] {0.7, 1.0, 0.4}) {
                    eyes.add(base.subtract(flat(dir).scale(d)).add(flat(side).scale(w)).add(0.0, 1.75, 0.0));
                }
            }
            Vec3 eye = first(realm, eyes, base.subtract(flat(dir).scale(0.6)).add(flat(side).scale(1.0)).add(0.0, 1.0, 0.0));
            if (eye == null) {
                continue;
            }
            stage.door.add(door);
            stage.door.add(door.above());
            stage.cams.put("fluche_hebel", cam(eye, base.add(flat(side).scale(1.0)).add(flat(dir).scale(0.6)).add(0.0, 1.0, 0.0)));
            return;
        }
    }

    /**
     * Der Schlamm: ein gepanzerter Untoter, der mitten in einem Schlammfleck steckt – die Kamera schräg von oben auf ihn, rundum der
     * Schlamm. Gibt den Raum zurück.
     */
    private static @Nullable Room mud(ServerLevel realm, DungeonPlan plan, List<BlockPos> mud, Stage stage) {
        int y0 = DungeonRealm.floorY(0);
        java.util.Set<Long> wet = new java.util.HashSet<>();
        for (BlockPos pos : mud) {
            wet.add(pos.asLong());
        }
        // die Stelle mit dem meisten Schlamm ringsum (fünf mal fünf)
        List<BlockPos> spots = new ArrayList<>(mud);
        spots.sort(Comparator.comparingInt(p -> {
            int n = 0;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    n += wet.contains(p.offset(dx, 0, dz).asLong()) ? 1 : 0;
                }
            }
            return -n;
        }));
        for (BlockPos spot : spots) {
            Vec3 feet = Vec3.atBottomCenterOf(spot.above());
            Room room = DungeonRealm.room(plan, BUILT, feet.x, feet.y + 0.5, feet.z);
            if (room == null || !standable(realm, feet)) {
                continue;
            }
            double up = Math.min(2.8, DungeonBuilder.height(room) - 1.3);
            for (int k = 0; k < 8; k++) {
                double angle = Math.PI * k / 4.0 + Math.PI / 8.0;
                Vec3 eye = feet.add(Math.sin(angle) * 4.6, up, Math.cos(angle) * 4.6);
                if (!air(realm, eye) || !clear(realm, eye, feet.add(0.0, 1.0, 0.0))) {
                    continue;
                }
                Mob mob = armored(realm);
                if (mob != null) {
                    pose(mob, feet, yawTo(feet, eye) + 25.0f);
                    realm.addFreshEntity(mob);
                }
                stage.cams.put("fluche_schlamm", cam(eye, feet.add(0.0, 0.5, 0.0)));
                return room;
            }
        }
        return null;
    }

    /** Der Totenpriester: von vorn, zwei gepanzerte Gegner aus seinem Raum links und rechts hinter ihm. */
    private static void priest(ServerLevel realm, DungeonPlan plan, Mob priest, Room room, List<Mob> followers, Stage stage) {
        BlockPos corner = DungeonRealm.corner(BUILT);
        Vec3 at = priest.position();
        Vec3 middle = new Vec3(corner.getX() + (DungeonBuilder.x0(room) + DungeonBuilder.x1(room)) / 2.0 + 0.5, at.y,
                corner.getZ() + (DungeonBuilder.z0(room) + DungeonBuilder.z1(room)) / 2.0 + 0.5);
        List<Vec3> fronts = new ArrayList<>();
        if (middle.distanceToSqr(at) > 1.0) {
            fronts.add(middle.subtract(at).normalize());
        }
        for (int k = 0; k < 8; k++) {
            double angle = Math.PI * k / 4.0;
            fronts.add(new Vec3(Math.sin(angle), 0.0, Math.cos(angle)));
        }
        Vec3 chest = at.add(0.0, 1.4, 0.0);
        // (zwei Gegner um ihn – fehlen sie im Raum, kommen zwei gepanzerte dazu)
        List<Mob> guards = new ArrayList<>(followers);
        while (guards.size() < 2) {
            Mob mob = guards.isEmpty() ? armored(realm) : ModEntities.SKELETON.get().create(realm, EntitySpawnReason.MOB_SUMMONED);
            if (mob == null) {
                break;
            }
            if (!guards.isEmpty()) {
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            }
            mob.addTag(DungeonFurnisher.MOB_TAG);
            mob.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
            realm.addFreshEntity(mob);
            guards.add(mob);
        }
        for (Vec3 front : fronts) {
            Vec3 eye = at.add(front.scale(4.4)).add(0.0, 1.9, 0.0);
            if (!air(realm, eye) || !clear(realm, eye, chest)) {
                continue;
            }
            Vec3 side = new Vec3(front.z, 0.0, -front.x);
            float yaw = yawTo(at, eye);
            pose(priest, at, yaw);
            int placed = 0;
            for (Mob mob : guards) {
                Vec3 spot = null;
                double sign = placed == 0 ? 1.0 : -1.0;
                // (links und rechts etwas hinter ihm; ist dort kein Platz, schräg davor)
                for (double[] o : new double[][] {{-0.8, 1.9}, {-0.8, 1.5}, {-0.8, 2.4}, {-1.6, 1.3}, {0.6, 2.0}, {0.6, 1.6}}) {
                    Vec3 candidate = at.add(front.scale(o[0])).add(side.scale(sign * o[1]));
                    if (standable(realm, candidate) && clear(realm, eye, candidate.add(0.0, 1.2, 0.0))) {
                        spot = candidate;
                        break;
                    }
                }
                if (spot == null) {
                    mob.discard();
                    continue;
                }
                pose(mob, spot, yawTo(spot, eye));
                stage.wounded.add(mob.getUUID());
                placed++;
            }
            stage.cams.put("fluche_priester", cam(eye, at.add(0.0, 1.3, 0.0)));
            return;
        }
    }

    /** Die Flut: in einem Raum, der volllaufen wird, vor einem seiner Bögen (beim Bild Gitter darin, das Wasser zwei Blöcke hoch). */
    private static void flood(ServerLevel realm, DungeonWorlds.Dungeon dungeon, Stage stage) {
        DungeonPlan plan = dungeon.plan();
        int y0 = DungeonRealm.floorY(0);
        BlockPos corner = DungeonRealm.corner(FLOODED);
        int size = plan.grid * DungeonRealm.CELL;
        // (die Gegner gehen: sie sollen nicht im Wasser treiben)
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, new AABB(corner.getX(), y0 - 12, corner.getZ(), corner.getX() + size + 1, y0 + 16,
                corner.getZ() + size + 1), m -> m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
            mob.discard();
        }
        if (plan.shape == DungeonShape.ISLANDS) {
            return;
        }
        for (Room room : plan.rooms(0)) {
            if (!(room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.HALL) || Math.floorMod(room.id * 7 + 2, 3) != 0) {
                continue;
            }
            for (int i = room.i0; i <= room.i1; i++) {
                for (int j = room.j0; j <= room.j1; j++) {
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        if (room.covers(i + dir.getStepX(), j + dir.getStepZ()) || plan.link(0, i, j, dir) != Link.ARCH) {
                            continue;
                        }
                        List<BlockPos> hole = DungeonBuilder.opening(FLOODED, 0, i, j, dir, Link.ARCH);
                        if (hole.isEmpty()) {
                            continue;
                        }
                        double x = 0.0;
                        double z = 0.0;
                        for (BlockPos pos : hole) {
                            x += pos.getX() + 0.5;
                            z += pos.getZ() + 0.5;
                        }
                        Vec3 arch = new Vec3(x / hole.size(), y0, z / hole.size());
                        Direction side = dir.getClockWise();
                        List<Vec3> eyes = new ArrayList<>();
                        for (double d : new double[] {5.5, 5.0, 6.5}) {
                            for (double w : new double[] {1.0, -1.0, 0.0}) {
                                eyes.add(arch.subtract(flat(dir).scale(d)).add(flat(side).scale(w)).add(0.0, 2.75, 0.0));
                            }
                        }
                        Vec3 eye = first(realm, eyes, arch.add(0.0, 1.5, 0.0));
                        if (eye == null) {
                            continue;
                        }
                        stage.flooded = dungeon;
                        stage.floodRoom = room;
                        stage.cams.put("fluche_flut", cam(eye, arch.add(0.0, 1.3, 0.0)));
                        return;
                    }
                }
            }
        }
    }

    /**
     * Der Schatten im Rücken: ein Platz in einem großen Raum, an dem der Spieler steht (vor ihm vier Blöcke frei – dort ist in der Sicht
     * von vorn die Kamera), und gut zwei Blöcke hinter ihm Platz für den Schatten.
     */
    private static void shadowSpot(ServerLevel realm, DungeonPlan plan, @Nullable Room priestRoom, @Nullable Room mudRoom, List<BlockPos> hatches,
            Stage stage) {
        int y0 = DungeonRealm.floorY(0);
        BlockPos corner = DungeonRealm.corner(BUILT);
        List<Room> rooms = new ArrayList<>();
        for (Room room : plan.rooms(0)) {
            if ((room.kind == Kind.CHAMBER || room.kind == Kind.HALL || room.kind == Kind.GUARD) && room != priestRoom && room != mudRoom) {
                rooms.add(room);
            }
        }
        rooms.sort(Comparator.comparingInt(r -> -(r.i1 - r.i0 + 1) * (r.j1 - r.j0 + 1)));
        double cos = Math.cos(Math.toRadians(PITCH));
        double sin = Math.sin(Math.toRadians(PITCH));
        for (Room room : rooms) {
            int x0 = corner.getX() + DungeonBuilder.x0(room) + 3;
            int x1 = corner.getX() + DungeonBuilder.x1(room) - 3;
            int z0 = corner.getZ() + DungeonBuilder.z0(room) + 3;
            int z1 = corner.getZ() + DungeonBuilder.z1(room) - 3;
            Vec3 middle = new Vec3((x0 + x1) / 2.0 + 0.5, y0, (z0 + z1) / 2.0 + 0.5);
            List<BlockPos> spots = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y0, z1)) {
                if (hatches.stream().noneMatch(h -> h.closerThan(pos, 4.0))) {
                    spots.add(pos.immutable());
                }
            }
            spots.sort(Comparator.comparingDouble(p -> Vec3.atBottomCenterOf(p).distanceToSqr(middle)));
            for (BlockPos spot : spots) {
                Vec3 feet = Vec3.atBottomCenterOf(spot);
                if (!standable(realm, feet)) {
                    continue;
                }
                for (Direction face : Direction.Plane.HORIZONTAL) {
                    Vec3 look = flat(face);
                    Vec3 eye = feet.add(0.0, 1.62, 0.0);
                    Vec3 camera = eye.add(look.scale(4.0 * cos)).add(0.0, -4.0 * sin, 0.0);
                    Vec3 beyond = eye.add(look.scale(5.0 * cos)).add(0.0, -5.0 * sin, 0.0);
                    if (!air(realm, camera) || !air(realm, beyond) || !clear(realm, eye, beyond)) {
                        continue;
                    }
                    Vec3 shadow = feet.subtract(look.scale(2.3)).add(flat(face.getClockWise()).scale(0.7));
                    if (!standable(realm, shadow) || !clear(realm, camera, shadow.add(0.0, 1.6, 0.0))) {
                        continue;
                    }
                    stage.feet = feet;
                    stage.yaw = face.toYRot();
                    stage.shadow = shadow;
                    return;
                }
            }
        }
    }

    /** Der Spieler an seinen Platz (das Schwert in der Hand), hinter ihm der Schatten – ein Untoter, den Blick auf seinen Rücken. */
    private static void shadow(ServerLevel overworld, Stage stage) {
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), DungeonTheme.CRYPT);
        Vec3 feet = stage.feet;
        Vec3 behind = stage.shadow;
        if (realm == null || feet == null || behind == null) {
            return;
        }
        ServerPlayer player = overworld.getServer().getPlayerList().getPlayers().getFirst();
        player.teleport(new TeleportTransition(realm, feet, Vec3.ZERO, stage.yaw, PITCH, TeleportTransition.DO_NOTHING));
        player.setYHeadRot(stage.yaw);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Mob mob = ModEntities.ZOMBIE.get().create(realm, EntitySpawnReason.EVENT);
        if (mob != null) {
            pose(mob, behind, stage.yaw);
            mob.setSilent(true);
            realm.addFreshEntity(mob);
        }
    }
}
