package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.Puppet;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Revenant;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.function.IntConsumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Der Film zu den neuen Bewegungen (2.0): eine Wiese vor einer Burgmauer, darauf Läufer, Kämpfer und Untote; am Ende dasselbe aus der eigenen Sicht. */
final class HeroFilmShowcase {
    private HeroFilmShowcase() {}

    private static final class Set {
        final Stage stage = new Stage();
        final List<Puppet> cast = new ArrayList<>();
        final int[] foes = new int[8];
        int frame;
        Vec3 eye = Vec3.ZERO;
        Vec3 aim = Vec3.ZERO;
    }

    // =====================================================================================
    // Kulisse
    // =====================================================================================

    private static void meadow(ServerLevel level, Stage stage) {
        Random random = new Random(7);
        int y = stage.y;
        for (int x = -34; x <= 34; x++) {
            for (int z = -24; z <= 16; z++) {
                BlockPos pos = new BlockPos(OX + x, y - 1, OZ + z);
                double way = Math.abs(z + 0.6 * Math.sin(x * 0.35));
                boolean path = way < 1.7 || way < 2.4 && random.nextInt(3) == 0;
                set(level, pos, path ? random.nextInt(7) == 0 ? Blocks.GRAVEL.defaultBlockState() : Blocks.DIRT_PATH.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
                for (int h = 0; h < 18; h++) {
                    set(level, pos.above(1 + h), Blocks.AIR.defaultBlockState());
                }
                if (!path && z > -16) {
                    int r = random.nextInt(26);
                    BlockState plant = r < 9 ? Blocks.SHORT_GRASS.defaultBlockState() : r == 9 ? Blocks.POPPY.defaultBlockState() : r == 10 ? Blocks.CORNFLOWER.defaultBlockState()
                            : r == 11 ? Blocks.OXEYE_DAISY.defaultBlockState() : null;
                    if (plant != null) {
                        set(level, pos.above(), plant);
                    }
                }
            }
        }
        // ein Zaun am Weg, dahinter Bäume und die Mauer der Burg
        for (int x = -30; x <= 30; x++) {
            if (Math.floorMod(x, 11) < 8) {
                set(level, new BlockPos(OX + x, y, OZ - 5), Blocks.OAK_FENCE.defaultBlockState().setValue(net.minecraft.world.level.block.FenceBlock.EAST, Math.floorMod(x, 11) < 7)
                        .setValue(net.minecraft.world.level.block.FenceBlock.WEST, Math.floorMod(x, 11) > 0));
            }
        }
        for (int[] at : new int[][] {{-25, -9, 5}, {-15, -11, 6}, {-6, -9, 5}, {8, -10, 6}, {18, -9, 5}, {27, -11, 6}}) {
            tree(level, new BlockPos(OX + at[0], y, OZ + at[1]), at[2], random);
        }
        BlockState[] stone = {Blocks.STONE_BRICKS.defaultBlockState(), Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState()};
        for (int x = -34; x <= 34; x++) {
            boolean tower = Math.abs(Math.abs(x) - 20) <= 4;
            int top = tower ? 15 : 10;
            for (int z = tower ? -21 : -19; z <= (tower ? -15 : -17); z++) {
                for (int h = 0; h < top; h++) {
                    int r = random.nextInt(12);
                    set(level, new BlockPos(OX + x, y + h, OZ + z), stone[r == 0 ? 1 : r < 3 ? 2 : 0]);
                }
                if (Math.floorMod(x, 2) == 0) {
                    set(level, new BlockPos(OX + x, y + top, OZ + z), stone[0]);
                }
            }
        }
        for (int[] at : new int[][] {{-11, 3}, {-10, 3}, {12, -4}}) {
            set(level, new BlockPos(OX + at[0], y, OZ + at[1]), Blocks.HAY_BLOCK.defaultBlockState());
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void tree(ServerLevel level, BlockPos foot, int height, Random random) {
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -2; dy <= 3; dy++) {
                    double r = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.5);
                    if (r < 2.7 + random.nextDouble() * 0.6) {
                        set(level, foot.offset(dx, height + dy, dz), leaves);
                    }
                }
            }
        }
        for (int h = 0; h <= height; h++) {
            set(level, foot.above(h), Blocks.OAK_LOG.defaultBlockState());
        }
    }

    // =====================================================================================
    // Handwerk
    // =====================================================================================

    private static void open(Deque<Step> steps, Set set) {
        ZombieShowcase.shade(steps);
        RulerShowcase.prepare(steps, set.stage);
        steps.add(Step.command("gamerule block_drops false"));
        steps.add(Step.server(level -> {
            // (frisches Gras statt der dürren Farbe der flachen Welt)
            var source = level.getServer().createCommandSourceStack().withSuppressedOutput();
            int y = (int) Math.floor(set.stage.y);
            for (int x = OX - 48; x < OX + 48; x += 16) {
                level.getServer().getCommands().performPrefixedCommand(source, String.format(java.util.Locale.ROOT,
                        "fillbiome %d %d %d %d %d %d minecraft:flower_forest", x, y - 8, OZ - 32, x + 15, y + 23, OZ + 31));
            }
            meadow(level, set.stage);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> RulerShowcase.clear(level, set.stage)));
        steps.add(Step.once(minecraft -> HeroMoves.devClock = 100.0f));
        steps.add(RulerShowcase.at(set.stage, 0.0, 3.0, 9.0, 0.0, 1.0, 0.0));
        steps.add(Step.waitForChunks(200));
    }

    private static Puppet add(Minecraft minecraft, Set set, int skin, double x, double z, float yaw) {
        Puppet puppet = new Puppet(minecraft.level, skin, new Vec3(OX + x, set.stage.y, OZ + z), yaw);
        minecraft.level.addEntity(puppet);
        set.cast.add(puppet);
        return puppet;
    }

    private static void close(Deque<Step> steps, Set set) {
        steps.add(Step.once(minecraft -> {
            set.cast.forEach(Puppet::discard);
            set.cast.clear();
        }));
        steps.add(Step.server(level -> RulerShowcase.clear(level, set.stage)));
        steps.add(Step.waitTicks(4));
    }

    /** Ein paar Ticks Vorlauf ohne Bild (die Haltung entsteht beim Zeichnen), dann {@code frames} Bilder. */
    private static void shot(Deque<Step> steps, Set set, String name, int before, int frames, IntConsumer script) {
        int[] frame = {-before};
        steps.add((minecraft, t) -> {
            if (t % 3 != 0) {
                return false;
            }
            script.accept(frame[0]++);
            HeroMoves.devClock += 1.0f;
            RulerShowcase.look(minecraft, at(set, set.eye), at(set, set.aim));
            return frame[0] >= 0;
        });
        steps.add(Step.waitTicks(6));
        steps.add(Step.record("film_" + name, frames, minecraft -> {
            script.accept(frame[0]++);
            HeroMoves.devClock += 1.0f;
            RulerShowcase.look(minecraft, at(set, set.eye), at(set, set.aim));
        }));
    }

    private static Vec3 at(Set set, Vec3 p) {
        return new Vec3(OX + p.x, set.stage.y + p.y, OZ + p.z);
    }

    private static void foe(Deque<Step> steps, Set set, int number, double x, double z, float yaw, float life) {
        steps.add(Step.server(level -> {
            Revenant zombie = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
            zombie.setLook(Revenant.Look.values()[number % Revenant.Look.values().length]);
            zombie.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            RulerShowcase.place(level, zombie, new Vec3(OX + x, set.stage.y, OZ + z), yaw, false);
            zombie.removeFreeWill();
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(life);
            zombie.setHealth(life);
            set.foes[number] = zombie.getId();
        }));
    }

    /** Der Hieb sitzt: Der Untote taumelt (oder fällt). */
    private static void hit(Set set, int number, float damage, Puppet by) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        Vec3 from = by.position();
        server.execute(() -> {
            if (server.overworld().getEntity(set.foes[number]) instanceof LivingEntity foe && foe.isAlive()) {
                foe.setInvulnerableTime(0);
                foe.hurtServer(server.overworld(), server.overworld().damageSources().generic(), damage);
                Vec3 away = foe.position().subtract(from).multiply(1.0, 0.0, 1.0).normalize();
                foe.setDeltaMovement(away.scale(0.16));
            }
        });
    }

    // =====================================================================================
    // Szenen
    // =====================================================================================

    /** Er rennt den Weg entlang, springt über zwei Strohballen und zieht am Ende das Schwert. */
    static void run(Deque<Step> steps) {
        Set set = new Set();
        open(steps, set);
        steps.add(Step.server(level -> {
            for (int[] p : new int[][] {{-9, 0}, {-9, 1}, {-9, -1}, {1, 0}, {1, 1}, {1, -1}}) {
                set(level, new BlockPos(OX + p[0], set.stage.y, OZ + p[1]), Blocks.HAY_BLOCK.defaultBlockState());
            }
        }));
        steps.add(Step.once(minecraft -> add(minecraft, set, 15, -20.0, 0.5, -90.0f)));
        double[] motion = {-20.0, 0.0, 0.0};                                        // x, y, vy
        shot(steps, set, "lauf", 12, 128, f -> {
            Puppet hero = set.cast.getFirst();
            double x = motion[0];
            boolean stops = x > 10.5;
            double speed = f < -4 ? 0.0 : stops ? Math.max(0.0, 0.281 - (x - 10.5) * 0.16) : f < 6 ? 0.216 : 0.281;
            x += speed;
            // Sprung kurz vor den Ballen (bei −8,5 und 1,5)
            for (double bale : new double[] {-8.5, 1.5}) {
                if (motion[0] < bale - 1.55 && x >= bale - 1.55 && motion[1] == 0.0) {
                    motion[2] = 0.42;
                }
            }
            double y = motion[1] + motion[2];
            double ground = 0.0;
            for (double bale : new double[] {-8.5, 1.5}) {
                if (x > bale - 0.8 && x < bale + 0.8 && motion[1] >= 0.95) {
                    ground = 1.0;
                }
            }
            motion[2] = (motion[2] - 0.08) * 0.98;
            boolean grounded = y <= ground;
            if (grounded) {
                y = ground;
                motion[2] = 0.0;
            }
            motion[0] = x;
            motion[1] = y;
            hero.setOnGround(grounded);
            hero.setSprinting(speed > 0.25);
            if (speed < 0.1 && x > 11.0 && hero.getMainHandItem().isEmpty()) {
                hero.hold(HeroMovesShowcase.item("steel_sword"), 1.6f);
            }
            hero.go(new Vec3(OX + x, set.stage.y + y, OZ + 0.5));
            set.eye = new Vec3(x + 2.6, 1.7, 5.2);
            set.aim = new Vec3(x - 0.1, 1.0, 0.5);
        });
        close(steps, set);
    }

    /** Fünf Hiebe und ein Sprung gegen einen Untoten, der zweite kommt von der Seite. */
    static void duel(Deque<Step> steps) {
        Set set = new Set();
        open(steps, set);
        foe(steps, set, 0, 1.9, 0.4, 90.0f, 60.0f);
        steps.add(Step.once(minecraft -> {
            Puppet hero = add(minecraft, set, 15, 0.0, 0.4, -90.0f);
            hero.hold(HeroMovesShowcase.item("steel_sword"), 1.6f);
        }));
        steps.add(Step.waitTicks(10));
        double[] far = {0.0};
        shot(steps, set, "duell", 14, 96, f -> {
            Puppet hero = set.cast.getFirst();
            for (int i = 0; i < 6; i++) {
                int start = 6 + i * 13;
                if (f == start) {
                    HeroMovesShowcase.swing(hero);
                }
                if (f == start + 2) {
                    hit(set, 0, i == 5 ? 200.0f : 6.0f, hero);
                }
            }
            // er rückt nach
            double step = f > 6 && f % 13 < 7 ? 0.05 : 0.0;
            far[0] += step;
            hero.go(new Vec3(OX + far[0], set.stage.y, OZ + 0.4));
            set.eye = new Vec3(far[0] + 0.5 - f * 0.006, 1.7, 3.9);
            set.aim = new Vec3(far[0] + 0.8, 1.10, 0.4);
        });
        close(steps, set);
    }

    private record Arm(String item, float speed, int every, int skin) {}

    /** Je zwei Waffen nebeneinander, nah. */
    static void weapons(Deque<Step> steps, int from, int to) {
        Arm[] arms = {
                new Arm("abyssite_greatsword", 0.9f, 17, 9), new Arm("draconium_warhammer", 0.8f, 20, 4),
                new Arm("steel_halberd", 1.1f, 15, 7), new Arm("nightsteel_dagger", 2.6f, 9, 1),
                new Arm("steel_axe", 0.9f, 16, 12), new Arm("shepherd_crook", 1.4f, 12, 14),
                new Arm("aetherit_staff", 1.4f, 14, 16), new Arm("minecraft:air", 4.0f, 9, 10)};
        Set set = new Set();
        open(steps, set);
        for (int pair = from; pair < to; pair++) {
            Arm[] two = {arms[pair * 2], arms[pair * 2 + 1]};
            steps.add(Step.once(minecraft -> {
                for (int i = 0; i < 2; i++) {
                    add(minecraft, set, two[i].skin, i * 3.0 - 1.5, 0.4, i == 0 ? 40.0f : 10.0f).hold(HeroMovesShowcase.item(two[i].item), two[i].speed);
                }
            }));
            shot(steps, set, "waffen" + (pair + 1), 14, 74, f -> {
                for (int i = 0; i < 2; i++) {
                    if (f >= 4 + i * 5 && (f - 4 - i * 5) % two[i].every == 0) {
                        HeroMovesShowcase.swing(set.cast.get(i));
                    }
                    set.cast.get(i).step();
                }
                set.eye = new Vec3(0.0, 1.7, 4.7);
                set.aim = new Vec3(0.0, 1.12, 0.4);
            });
            close(steps, set);
        }
    }

    /** Aus der eigenen Sicht gegen Untote. */
    static void own(Deque<Step> steps, int from, int to) {
        String[] items = {"steel_sword", "abyssite_greatsword", "draconium_warhammer", "steel_halberd", "nightsteel_dagger", "minecraft:air"};
        int[] every = {12, 18, 21, 15, 9, 9};
        Set set = new Set();
        open(steps, set);
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.options.fov().set(70);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(true));                                                  // (ohne Anzeige zeichnet Minecraft auch keine Hand)
        steps.add(Step.waitTicks(260));                                             // (bis der Name des Fürstentums wieder verschwunden ist)
        for (int i = from; i < to; i++) {
            int number = i;
            foe(steps, set, 0, 2.4, -0.3, 90.0f, 60.0f);
            foe(steps, set, 1, 4.6, 1.6, 100.0f, 60.0f);
            steps.add(Step.server(level -> level.players().getFirst().setItemSlot(EquipmentSlot.MAINHAND, HeroMovesShowcase.item(items[number]))));
            steps.add(RulerShowcase.at(set.stage, 0.0, 1.62, 0.4, 2.6, 1.25, 0.1));
            steps.add(Step.waitTicks(20));
            int[] frame = {-10};
            steps.add((minecraft, t) -> {
                if (t % 3 != 0) {
                    return false;
                }
                HeroMoves.devClock += 1.0f;
                return ++frame[0] >= 0;
            });
            steps.add(Step.record("film_ich" + (i + 1), every[i] * 3 + 16, minecraft -> {
                quiet(minecraft);
                int f = frame[0]++;
                for (int k = 0; k < 3; k++) {
                    int start = 5 + k * every[number];
                    if (f == start) {
                        HeroMovesShowcase.swing(minecraft.player);
                    }
                    if (f == start + 2) {
                        strike(set, k == 2 ? 200.0f : 6.0f);
                    }
                }
                HeroMoves.devClock += 1.0f;
            }));
            steps.add(Step.server(level -> RulerShowcase.clear(level, set.stage)));
            steps.add(Step.waitTicks(6));
        }
    }

    /** Titel, Hinweise und Nachrichten gehören nicht in den Film. */
    private static void quiet(Minecraft minecraft) {
        minecraft.gui.toastManager().clear();
        minecraft.gui.hud.clearTitles();
        minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        minecraft.gui.hud.getChat().clearMessages(false);
    }

    private static void strike(Set set, float damage) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        Vec3 from = Minecraft.getInstance().player.position();
        server.execute(() -> {
            if (server.overworld().getEntity(set.foes[0]) instanceof LivingEntity foe && foe.isAlive()) {
                foe.setInvulnerableTime(0);
                foe.hurtServer(server.overworld(), server.overworld().damageSources().generic(), damage);
                Vec3 away = foe.position().subtract(from).multiply(1.0, 0.0, 1.0).normalize();
                foe.setDeltaMovement(away.scale(0.08));
            }
        });
    }

    /** Im Galopp den Weg entlang, über einen Ballen und mit dem Schwert an einem Untoten vorbei. */
    static void ride(Deque<Step> steps) {
        Set set = new Set();
        open(steps, set);
        foe(steps, set, 0, 6.6, 2.1, 100.0f, 20.0f);
        LivingEntity[] who = new LivingEntity[2];
        steps.add(Step.server(level -> {
            for (int dz = -1; dz <= 1; dz++) {
                set(level, new BlockPos(OX - 5, set.stage.y, OZ + dz), Blocks.HAY_BLOCK.defaultBlockState());
            }
            // (Pferde von Minecraft tauscht die Mod beim Erscheinen gegen ihre eigenen)
            var horse = ModEntities.FARM_HORSE.get().create(level, EntitySpawnReason.COMMAND);
            RulerShowcase.place(level, horse, new Vec3(OX - 24.0, set.stage.y, OZ + 0.5), -90.0f, false);
            horse.setTamed(true);
            horse.setItemSlot(EquipmentSlot.SADDLE, HeroMovesShowcase.item("minecraft:saddle"));
            horse.setItemSlot(EquipmentSlot.BODY, HeroMovesShowcase.item("minecraft:iron_horse_armor"));
            horse.setNoAi(true);
            var rider = DragonLooksShowcase.rider(level, horse);
            rider.setItemSlot(EquipmentSlot.MAINHAND, HeroMovesShowcase.item("steel_sword"));
            rider.setItemSlot(EquipmentSlot.CHEST, HeroMovesShowcase.item("steel_chestplate"));
            rider.setItemSlot(EquipmentSlot.LEGS, HeroMovesShowcase.item("steel_leggings"));
            rider.setItemSlot(EquipmentSlot.FEET, HeroMovesShowcase.item("steel_boots"));
            who[0] = horse;
            who[1] = rider;
        }));
        steps.add(RulerShowcase.at(set.stage, -18.0, 2.0, 6.0, -22.0, 1.4, 0.5));
        steps.add(Step.waitTicks(30));
        double[] motion = {-24.0, 0.0, 0.0};
        steps.add(Step.record("film_ritt", 92, minecraft -> {
            int f = set.frame++;
            double x = motion[0] + (f < 4 ? 0.12 * f : 0.46);
            if (motion[0] < -7.4 && x >= -7.4) {
                motion[2] = 0.50;
            }
            double y = Math.max(0.0, motion[1] + motion[2]);
            motion[2] = y <= 0.0 ? 0.0 : (motion[2] - 0.08) * 0.98;
            motion[0] = x;
            motion[1] = y;
            minecraft.getSingleplayerServer().execute(() -> {
                who[0].setPos(OX + x, set.stage.y + y, OZ + 0.5);
                who[0].setOnGround(y <= 0.0);
                who[0].setYBodyRot(-90.0f);
                who[1].setYRot(-90.0f);
                who[1].setYHeadRot(-90.0f + (x > 0.0 && x < 7.0 ? 24.0f : 0.0f));
                who[1].setYBodyRot(-90.0f);
                if (f == 8 || f == 63) {
                    who[1].swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                }
                if (f == 65 && who[1].level() instanceof ServerLevel level && level.getEntity(set.foes[0]) instanceof LivingEntity foe) {
                    foe.hurtServer(level, level.damageSources().generic(), 200.0f);
                    foe.setDeltaMovement(0.42, 0.24, 0.10);
                }
            });
            HeroMoves.devClock += 1.0f;
            RulerShowcase.look(minecraft, at(set, new Vec3(x + 2.8, 1.9, 6.2)), at(set, new Vec3(x + 0.5, 1.45, 0.5)));
        }));
        close(steps, set);
    }

    /** Neben dem Reiter her, hoch über der Wiese: Er beugt sich in den Steigflug und legt sich mit dem Drachen in die Kurve. */
    static void dragon(Deque<Step> steps) {
        Set set = new Set();
        open(steps, set);
        DragonEntity[] who = {null};
        steps.add(Step.server(level -> {
            DragonEntity d = DragonLooksShowcase.put(level, set.stage, DragonType.ICE, DragonStage.ADULT, -36.0, 12.0, -4.0, -90.0f);
            DragonLooksShowcase.dress(d, false, false, true, false);
            d.setFlying(true);
            var rider = DragonLooksShowcase.rider(level, d);
            rider.setItemSlot(EquipmentSlot.CHEST, HeroMovesShowcase.item("steel_chestplate"));
            rider.setItemSlot(EquipmentSlot.LEGS, HeroMovesShowcase.item("steel_leggings"));
            rider.setItemSlot(EquipmentSlot.FEET, HeroMovesShowcase.item("steel_boots"));
            rider.setItemSlot(EquipmentSlot.MAINHAND, HeroMovesShowcase.item("steel_sword"));
            who[0] = d;
        }));
        steps.add(RulerShowcase.at(set.stage, -36.0, 14.0, 6.0, -36.0, 14.0, -4.0));
        steps.add(Step.waitTicks(40));
        Vec3[] eye = {null};
        steps.add(Step.record("film_drachenritt", 110, minecraft -> {
            int f = set.frame++;
            minecraft.getSingleplayerServer().execute(() -> {
                DragonEntity d = who[0];
                float turn = f > 58 && f < 92 ? 2.4f : 0.0f;
                double climb = f > 16 && f < 52 ? 0.30 : f >= 58 ? -0.06 : 0.0;
                float yaw = d.getYRot() + turn;
                Vec3 way = Vec3.directionFromRotation(0.0f, yaw).scale(Math.min(0.55, 0.1 + f * 0.03));
                d.setYRot(yaw);
                d.setYBodyRot(yaw);
                d.setYHeadRot(yaw);
                d.setDeltaMovement(way.x, climb, way.z);
                d.setPos(d.getX() + way.x, d.getY() + climb, d.getZ() + way.z);
                for (var e : d.getPassengers()) {
                    e.setYRot(yaw);
                    e.setYHeadRot(yaw);
                    e.setYBodyRot(yaw);
                    d.positionRider(e);
                }
            });
            HeroMoves.devClock += 1.0f;
            if (minecraft.level.getEntity(who[0].getId()) instanceof DragonEntity shown && shown.getFirstPassenger() != null) {
                Vec3 at = shown.getFirstPassenger().position().add(0.0, 1.0, 0.0);
                Vec3 ahead = Vec3.directionFromRotation(0.0f, shown.getYRot());
                Vec3 wanted = at.add(ahead.scale(3.2)).add(new Vec3(-ahead.z, 0.0, ahead.x).scale(6.4)).add(0.0, 1.5, 0.0);
                eye[0] = eye[0] == null ? wanted : eye[0].lerp(wanted, 0.22).add(ahead.scale(0.40));
                RulerShowcase.look(minecraft, eye[0], at.add(ahead.scale(0.6)));
            }
        }));
        close(steps, set);
    }

    /** Sechs Gefährten in Rüstung laufen der Kamera entgegen. */
    static void band(Deque<Step> steps) {
        Set set = new Set();
        open(steps, set);
        String[][] gear = {
                {"steel", "steel_sword", "15"}, {"nightsteel", "steel_halberd", "9"}, {"abyssite", "abyssite_greatsword", "4"},
                {"minecraft:netherite", "draconium_warhammer", "12"}, {"minecraft:diamond", "minecraft:bow", "7"}, {"", "aetherit_staff", "2"}};
        steps.add(Step.once(minecraft -> {
            for (int i = 0; i < 6; i++) {
                Puppet p = add(minecraft, set, Integer.parseInt(gear[i][2]), -16.0 - (i % 2) * 1.9 - (i / 2) * 0.6, i * 1.15 - 2.6, -90.0f);
                String a = gear[i][0];
                if (!a.isEmpty()) {
                    p.wear(i % 2 == 0 ? "" : a + "_helmet", a + "_chestplate", a + "_leggings", a + "_boots");
                }
                p.hold(HeroMovesShowcase.item(gear[i][1]), 1.4f);
            }
        }));
        shot(steps, set, "schar", 10, 84, f -> {
            double x = 0.0;
            for (int i = 0; i < 6; i++) {
                Puppet p = set.cast.get(i);
                double speed = f < 0 ? 0.216 : f < 60 ? 0.281 : Math.max(0.0, 0.281 - (f - 60) * 0.03);
                p.setSprinting(speed > 0.25);
                p.go(p.position().add(speed, 0.0, 0.0));
                x = Math.max(x, p.getX() - OX);
                if (f == 72 + i % 3) {
                    HeroMovesShowcase.swing(p);
                }
            }
            double lead = set.cast.getFirst().getX() - OX;
            set.eye = new Vec3(lead + 5.4, 1.5, 2.6);
            set.aim = new Vec3(lead - 0.8, 1.15, -0.1);
        });
        close(steps, set);
    }
}
