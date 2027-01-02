package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Mummy;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Revenant;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Habits;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Minds;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Senses;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Vorführung der klügeren Monster (2.0): Sie hören und folgen, umzingeln, gehen um den Schild herum, werfen Steine auf den Pfeiler und lauern vor der Tür. */
final class MindShowcase {
    private MindShowcase() {}

    /** Was in jedem Bild der Folge auf dem Server geschieht. */
    private interface Script extends BiConsumer<ServerLevel, Integer> {}

    private static ServerPlayer guest;

    static void film(Deque<Step> steps, String scene) {
        Stage stage = new Stage();
        steps.add(Step.once(minecraft -> NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof Mob mob && mob.isOnFire()) {
                mob.clearFire();
            }
        })));
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("time set 12600"));
        steps.add(Step.once(minecraft -> minecraft.options.gamma().set(1.0)));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            meadow(level, stage);
        }));
        switch (scene) {
            case "film_mobs_spur" -> trail(steps, stage);
            case "film_mobs_ring" -> ring(steps, stage);
            case "film_mobs_schild" -> shield(steps, stage);
            case "film_mobs_pfeiler" -> pillar(steps, stage);
            case "film_mobs_lauern" -> lurk(steps, stage);
            default -> throw new IllegalArgumentException(scene);
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Eine Lichtung am Waldrand: Gras, ein paar Trampelpfade, Blumen, hohes Gras, Bäume ringsum und Laternen auf Pfählen. */
    private static void meadow(ServerLevel level, Stage stage) {
        java.util.Random random = new java.util.Random(20L);
        for (int x = -26; x <= 26; x++) {
            for (int z = -22; z <= 20; z++) {
                boolean inside = Math.abs(x) <= 18 && z >= -12 && z <= 14;
                double way = Math.abs(z - 2.0 - Math.sin(x * 0.25) * 1.6);
                BlockState floor = way < 1.1 && inside ? Blocks.DIRT_PATH.defaultBlockState() : random.nextInt(9) == 0 ? Blocks.COARSE_DIRT.defaultBlockState()
                        : random.nextInt(7) == 0 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
                soft(level, stage, x, -1, z, floor);
                for (int y = 0; y < 13; y++) {
                    soft(level, stage, x, y, z, Blocks.AIR.defaultBlockState());
                }
                if (floor.is(Blocks.GRASS_BLOCK) && (!inside || Math.abs(x) > 13 || z < -10 || z > 11)) {
                    int plant = random.nextInt(14);
                    if (plant < 5) {
                        soft(level, stage, x, 0, z, Blocks.SHORT_GRASS.defaultBlockState());
                    } else if (plant == 5) {
                        soft(level, stage, x, 0, z, (random.nextBoolean() ? Blocks.CORNFLOWER : Blocks.OXEYE_DAISY).defaultBlockState());
                    }
                }
            }
        }
        for (int[] tree : new int[][] {{-22, -15}, {-17, -17}, {-12, -16}, {-6, -18}, {0, -16}, {6, -18}, {12, -16}, {18, -17}, {23, -14}, {-23, -8}, {23, -6}, {-24, 0}, {24, 3}, {-22, 8}, {22, 11}}) {
            tree(level, stage, tree[0], tree[1], 5 + random.nextInt(3), random);
        }
        for (int[] post : new int[][] {{-11, 0}, {11, 5}, {-4, -10}, {9, -9}}) {
            soft(level, stage, post[0], 0, post[1], Blocks.SPRUCE_FENCE.defaultBlockState());
            soft(level, stage, post[0], 1, post[1], Blocks.SPRUCE_FENCE.defaultBlockState());
            soft(level, stage, post[0], 2, post[1], Blocks.LANTERN.defaultBlockState());
        }
    }

    private static void tree(ServerLevel level, Stage stage, int x, int z, int height, java.util.Random random) {
        for (int y = height - 3; y <= height + 2; y++) {
            int r = y >= height + 1 ? 1 : y == height - 3 ? 2 : 3;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz <= r * r + 1 && random.nextInt(11) > 0) {
                        soft(level, stage, x + dx, y, z + dz, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                    }
                }
            }
        }
        for (int y = 0; y <= height; y++) {
            soft(level, stage, x, y, z, Blocks.OAK_LOG.defaultBlockState());
        }
    }

    /** Ohne die Nachbarn zu benachrichtigen (viele Blöcke auf einmal). */
    private static void soft(ServerLevel level, Stage stage, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), state, Block.UPDATE_CLIENTS);
    }

    private static Vec3 at(Stage stage, double x, double z) {
        return new Vec3(OX + x, stage.y, OZ + z);
    }

    private static void block(ServerLevel level, Stage stage, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), state, Block.UPDATE_ALL);
    }

    private static void wall(ServerLevel level, Stage stage, int x1, int z1, int x2, int z2, int height) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int y = 0; y < height; y++) {
                    boolean top = y == height - 1;
                    block(level, stage, x, y, z, top ? Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState()
                            : (switch (Math.floorMod(x * 5 + y * 3 + z * 7, 5)) {
                                case 0 -> Blocks.CRACKED_STONE_BRICKS;
                                case 1, 2 -> Blocks.MOSSY_STONE_BRICKS;
                                default -> Blocks.STONE_BRICKS;
                            }).defaultBlockState());
                }
            }
        }
    }

    private static void join(ServerLevel level, Stage stage, double x, double z, float yaw, Item hand, Item off) {
        guest = ShowcaseGuest.join(level, "Ritter", at(stage, x, z), yaw, new ItemStack(hand), GameType.SURVIVAL);
        guest.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        guest.setHealth(400.0f);
        guest.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
        guest.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(off));
        guest.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        guest.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        guest.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        guest.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
    }

    private static void face(ServerPlayer player, Vec3 to) {
        Vec3 d = to.subtract(player.position());
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
    }

    /** Der Gast geht ein Stück (Blöcke je Bild). */
    private static void stride(ServerPlayer player, Vec3 to, double step) {
        Vec3 d = to.subtract(player.position()).multiply(1.0, 0.0, 1.0);
        if (d.length() < 0.05) {
            return;
        }
        face(player, to);
        Vec3 next = player.position().add(d.normalize().scale(Math.min(step, d.length())));
        player.setPos(next.x, player.getY(), next.z);
        player.setOnGround(true);
    }

    private static Mob spawn(ServerLevel level, Stage stage, Mob mob, double x, double z, float yaw) {
        RulerShowcase.place(level, mob, at(stage, x, z), yaw, false);
        Combat.pause(mob, 100000);
        return mob;
    }

    private static Zombie revenant(ServerLevel level, int look) {
        Revenant zombie = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
        zombie.setLook(Revenant.Look.values()[look % Revenant.Look.values().length]);
        return zombie;
    }

    private static Zombie mummy(ServerLevel level, int look) {
        Mummy mummy = ModEntities.HUSK.get().create(level, EntitySpawnReason.COMMAND);
        mummy.setLook(Mummy.Look.values()[look % Mummy.Look.values().length]);
        return mummy;
    }

    private static void record(Deque<Step> steps, String name, int frames, Script script, BiConsumer<Minecraft, Integer> camera) {
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        int[] frame = {0};
        steps.add(Step.record(name, frames, minecraft -> {
            int now = frame[0]++;
            var server = minecraft.getSingleplayerServer();
            server.execute(() -> {
                if (guest != null) {
                    guest.setHealth(Math.max(guest.getHealth(), 300.0f));
                    guest.doTick();
                }
                script.accept(server.overworld(), now);
            });
            camera.accept(minecraft, now);
        }));
        steps.add(Step.server(level -> {
            if (guest != null) {
                ShowcaseGuest.leave(level, guest);
                guest = null;
            }
        }));
    }

    private static void view(Minecraft minecraft, Stage stage, double x, double y, double z, double tx, double ty, double tz) {
        RulerShowcase.look(minecraft, new Vec3(OX + x, stage.y + y, OZ + z), new Vec3(OX + tx, stage.y + ty, OZ + tz));
    }

    // =====================================================================================
    // Eine ganze Nacht (Dauerprobe, ohne Bilder)
    // =====================================================================================

    private static final String[] FOES = {"zombie", "zombie", "zombie", "husk", "zombie_villager", "skeleton", "skeleton", "stray", "bogged", "spider", "spider", "cave_spider", "creeper",
            "creeper", "witch", "pillager", "vindicator", "bandit", "werewolf", "rift_hound", "thorn_wight", "mire_shambler", "shade_stalker", "crystal_crawler", "vampire", "enderman",
            "cave_troll", "lindworm", "distortling", "night_ram"};

    /** Vier Minuten in der Nacht, auf schwer, mit bis zu 24 Monstern aller Art ringsum: Er rennt, geht, schleicht, isst und kämpft. Das Protokoll sagt, was los ist. */
    static void night(Deque<Step> steps) {
        Stage stage = new Stage();
        for (String command : new String[] {"gamerule spawn_monsters true", "difficulty hard", "gamerule advance_time false", "time set 18000", "weather clear",
                "gamemode spectator", "tp @s " + OX + " 90 " + OZ}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            stage.y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, OX, OZ);
            join(level, stage, 0.5, 0.5, 0.0f, Items.IRON_SWORD, Items.SHIELD);
        }));
        steps.add(Step.waitTicks(20));
        int[] tick = {0};
        java.util.Map<String, Integer> seen = new java.util.TreeMap<>();
        steps.add(Step.once(minecraft -> NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.LevelTickEvent.Post.class, event -> {
            if (!(event.getLevel() instanceof ServerLevel level) || level != level.getServer().overworld() || guest == null) {
                return;
            }
            int t = tick[0]++;
            guest.setHealth(Math.max(guest.getHealth(), t / 800 % 2 == 1 ? 120.0f : 260.0f));     // jede zweite Runde blutet er
            int part = t / 400 % 4;
            double a = t * 0.012;
            Vec3 to = new Vec3(OX + Math.cos(a) * 26.0, guest.getY(), OZ + Math.sin(a) * 26.0);
            double step = switch (part) {
                case 0 -> 0.28;
                case 1 -> 0.2;
                case 2 -> 0.07;
                default -> 0.0;
            };
            guest.setSprinting(part == 0);
            guest.setShiftKeyDown(part == 2);
            if (step > 0.0) {
                stride(guest, to, step);
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, guest.getBlockX(), guest.getBlockZ());
                guest.setPos(guest.getX(), y, guest.getZ());
            }
            guest.setOnGround(true);
            if (part < 2 && t % 7 == 0) {
                Senses.noise(level, guest, guest.position(), part == 0 ? 12.0f : 5.5f);
            }
            if (part == 3 && t % 400 == 330) {
                guest.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));
                guest.startUsingItem(InteractionHand.MAIN_HAND);
            }
            guest.doTick();
            List<Mob> near = level.getEntitiesOfClass(Mob.class, guest.getBoundingBox().inflate(48.0), m -> Minds.of(m) != null);
            if (t % 40 == 0 && near.size() < 24) {
                var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(
                        io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id(FOES[level.getRandom().nextInt(FOES.length)]));
                double b = level.getRandom().nextDouble() * Math.PI * 2.0;
                BlockPos where = BlockPos.containing(guest.getX() + Math.cos(b) * 28.0, guest.getY(), guest.getZ() + Math.sin(b) * 28.0);
                where = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, where);
                if (type.isPresent()) {
                    type.get().spawn(level, where, EntitySpawnReason.NATURAL);
                }
            }
            for (Mob mob : near) {
                if (mob.getTarget() == guest && mob.distanceTo(guest) < 3.2f && t % 16 == 0) {
                    mob.hurtServer(level, guest.damageSources().playerAttack(guest), 5.0f);
                }
                var held = Minds.step(mob);
                seen.merge(mob.getTarget() == guest ? held == null ? "greift an" : held.name() : Minds.mood(mob).name(), 1, Integer::sum);
            }
            if (t % 200 == 199) {
                long hunting = near.stream().filter(m -> m.getTarget() == guest).count();
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] MESSUNG mobs_nacht {} s: {} Monster, {} jagen ihn, Leben {}, {} ms je Tick, {}", t / 20, near.size(), hunting, Math.round(guest.getHealth()),
                        Math.round(level.getServer().getAverageTickTimeNanos() / 100000.0) / 10.0, seen);
                seen.clear();
            }
        })));
        steps.add(Step.until(() -> tick[0] >= 4800, 9000));
    }

    // =====================================================================================
    // Szenen
    // =====================================================================================

    /** Er rennt an der Mauer entlang und dahinter: Zwei hören ihn, einer folgt seiner Spur um die Ecke. */
    private static void trail(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            wall(level, stage, -5, 0, 3, 0, 4);
            join(level, stage, -9.5, 2.6, -90.0f, Items.IRON_SWORD, Items.TORCH);
            all.add(spawn(level, stage, revenant(level, 0), -4.0, 6.4, 0.0f));
            all.add(spawn(level, stage, mummy(level, 1), 0.0, 8.0, 30.0f));
        }));
        record(steps, "film_mobs_spur", 270, (level, frame) -> {
            Vec3[] way = {at(stage, 5.2, 2.4), at(stage, 5.4, -2.8), at(stage, -3.4, -3.4)};
            Vec3 next = frame < 58 ? way[0] : frame < 80 ? way[1] : way[2];
            stride(guest, next, 0.27);
            if (frame < 110 && frame % 9 == 0) {
                Senses.noise(level, guest, guest.position(), 14.0f);
            }
        }, (minecraft, frame) -> {
            double t = Mth.smoothstep(Math.min(1.0f, frame / 190.0f));
            view(minecraft, stage, -2.0 + 7.0 * t, 7.6 + 1.6 * t, 11.0 - 5.0 * t, -1.6 + 1.6 * t, 0.4, 1.4 - 2.8 * t);
        });
    }

    /** Neun gegen einen: Sie umzingeln ihn und wechseln sich ab. */
    private static void ring(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            join(level, stage, 0.0, 1.0, 180.0f, Items.IRON_SWORD, Items.SHIELD);
            for (int i = 0; i < 8; i++) {
                Mob mob = i % 3 == 2 ? mummy(level, i) : revenant(level, i);
                all.add(spawn(level, stage, mob, i % 4 * 1.7 - 2.5, -9.5 - i / 4 * 1.6, 0.0f));
            }
        }));
        record(steps, "film_mobs_ring", 300, (level, frame) -> {
            Mob near = null;
            for (Mob mob : all) {
                if (mob.isAlive() && (near == null || mob.distanceToSqr(guest) < near.distanceToSqr(guest))) {
                    near = mob;
                }
            }
            if (near != null) {
                face(guest, near.position());
                if (frame % 24 == 12 && near.distanceTo(guest) < 3.0f) {
                    guest.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                    near.hurtServer(level, guest.damageSources().playerAttack(guest), 2.0f);
                }
            }
        }, (minecraft, frame) -> {
            double a = 0.9 + frame * 0.004;
            view(minecraft, stage, Math.cos(a) * 7.9, 5.6, 1.0 + Math.sin(a) * 7.9, 0.0, 0.4, 0.8 - Math.max(0.0, 2.0 - frame * 0.02));
        });
    }

    /** Er hält den Schild vor sich: Erst geht einer außen herum, und als sie den Schild kennen, schlägt ihn einer beiseite. */
    private static void shield(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            join(level, stage, 0.0, 1.0, 180.0f, Items.IRON_SWORD, Items.SHIELD);
            all.add(spawn(level, stage, revenant(level, 2), 0.0, -6.0, 0.0f));
        }));
        record(steps, "film_mobs_schild", 300, (level, frame) -> {
            if (frame < 150) {
                guest.setYRot(180.0f);
                guest.setYHeadRot(180.0f);
            } else if (!all.isEmpty()) {
                face(guest, all.getFirst().position());
            }
            if (frame == 150) {
                Minds.habits(guest).teach(Habits.Trick.SHIELD, level.getGameTime());
            }
            if (!guest.isUsingItem() && !guest.getCooldowns().isOnCooldown(guest.getOffhandItem())) {
                guest.startUsingItem(InteractionHand.OFF_HAND);
            }
        }, (minecraft, frame) -> view(minecraft, stage, 5.4, 2.9, 5.2, 0.0, 0.9, 0.2));
    }

    /** Er steht auf einem Pfeiler: Zwei werfen Steine, der Jagdhund verschwindet hinter der Mauer. */
    private static void pillar(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            wall(level, stage, 6, -7, 7, 0, 4);
            for (int y = 0; y < 4; y++) {
                block(level, stage, 0, y, 0, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
            join(level, stage, 0.5, 0.5, 180.0f, Items.BOW, Items.AIR);
            guest.setPos(OX + 0.5, stage.y + 4.0, OZ + 0.5);
            all.add(spawn(level, stage, revenant(level, 1), -1.0, -7.0, 0.0f));
            all.add(spawn(level, stage, mummy(level, 0), 2.0, -8.0, 0.0f));
            all.add(spawn(level, stage, ModEntities.RIFT_HOUND.get().create(level, EntitySpawnReason.COMMAND), 3.5, -5.0, 0.0f));
        }));
        record(steps, "film_mobs_pfeiler", 330, (level, frame) -> {
            guest.setPos(OX + 0.5, stage.y + 4.0, OZ + 0.5);
            guest.setOnGround(true);
            if (!all.isEmpty()) {
                face(guest, all.get(frame / 60 % 2).position());
            }
        }, (minecraft, frame) -> view(minecraft, stage, -8.6, 5.4, 6.8, 1.6, 1.4, -1.8));
    }

    /** Zwei lauern neben der Haustür. Er kommt heraus … */
    private static void lurk(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            for (int x = -3; x <= 3; x++) {
                for (int z = -9; z <= -4; z++) {
                    for (int y = 0; y <= 4; y++) {
                        boolean edge = x == -3 || x == 3 || z == -9 || z == -4;
                        boolean corner = (x == -3 || x == 3) && (z == -9 || z == -4);
                        BlockState state = y == 4 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : corner ? Blocks.OAK_LOG.defaultBlockState()
                                : edge ? (y == 0 ? Blocks.COBBLESTONE : Blocks.SPRUCE_PLANKS).defaultBlockState() : Blocks.AIR.defaultBlockState();
                        block(level, stage, x, y, z, state);
                    }
                }
            }
            for (int x : new int[] {-2, 2}) {
                block(level, stage, x, 2, -4, Blocks.GLASS_PANE.defaultBlockState());
            }
            BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
            block(level, stage, 0, 0, -4, door);
            block(level, stage, 0, 1, -4, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            block(level, stage, 0, 3, -7, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
            join(level, stage, 0.5, -6.5, 0.0f, Items.IRON_SWORD, Items.AIR);
            all.add(spawn(level, stage, revenant(level, 0), 2.6, -2.4, 90.0f));
            all.add(spawn(level, stage, mummy(level, 1), -1.8, -2.3, -90.0f));
            Vec3 watch = at(stage, 0.5, -3.0);
            all.forEach(mob -> Minds.lurk(mob, guest, mob.position(), watch));
        }));
        record(steps, "film_mobs_lauern", 190, (level, frame) -> {
            if (frame == 62) {
                BlockPos pos = new BlockPos(OX, stage.y, OZ - 4);
                ((DoorBlock) Blocks.SPRUCE_DOOR).setOpen(guest, level, level.getBlockState(pos), pos, true);
            }
            if (frame > 74 && frame < 118) {
                stride(guest, at(stage, 0.5, 0.6), 0.16);
            }
        }, (minecraft, frame) -> {
            double t = Math.min(1.0, frame / 120.0);
            view(minecraft, stage, 5.6 - 1.2 * t, 3.4, 5.4 - 0.4 * t, 0.4, 0.9, -2.6 + 0.8 * t);
        });
    }
}
