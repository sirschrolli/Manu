package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import com.mojang.authlib.GameProfile;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/** Vorführung der neuen Bewegungen der Spieler (2.0): Puppen, die gehen, rennen, springen und kämpfen, und dieselben Hiebe aus der eigenen Sicht. */
final class HeroMovesShowcase {
    private HeroMovesShowcase() {}

    /** Ein Spieler, den die Vorführung führt: Er läuft auf der Stelle oder wirklich, je nachdem, wohin sie ihn setzt. */
    static final class Puppet extends RemotePlayer {
        private static int count;
        Vec3 way = Vec3.ZERO;

        Puppet(ClientLevel level, int skin, Vec3 at, float yaw) {
            super(level, new GameProfile(new UUID(0L, skin), "Held" + skin));
            this.setId(-1_400_000_000 - count++);           // (kein Wesen des Servers hat so eine Nummer)
            this.getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 127);
            this.setPos(at);
            this.turn(yaw, 0.0f);
            this.setOnGround(true);
            this.step();
        }

        void turn(float yaw, float pitch) {
            this.setYRot(yaw);
            this.yRotO = yaw;
            this.setXRot(pitch);
            this.xRotO = pitch;
            this.yBodyRot = yaw;
            this.yBodyRotO = yaw;
            this.yHeadRot = yaw;
            this.yHeadRotO = yaw;
        }

        /** Läuft auf der Stelle: {@code way} ist sein Weg je Tick. */
        void step() {
            this.xo = this.getX() - this.way.x;
            this.yo = this.getY() - this.way.y;
            this.zo = this.getZ() - this.way.z;
            this.xOld = this.getX();
            this.yOld = this.getY();
            this.zOld = this.getZ();
            this.tickCount++;
        }

        /** Geht wirklich dorthin. */
        void go(Vec3 to) {
            this.way = to.subtract(this.position());
            this.setPos(to);
            this.step();
        }

        /** Wo er ist (die Vorführung braucht dafür kein Wasser und keine Leiter). */
        boolean water;
        boolean swims;
        boolean climbs;
        int used = -1;

        @Override
        public boolean isInWater() {
            return this.water;
        }

        @Override
        public boolean isVisuallySwimming() {
            return this.swims;
        }

        @Override
        public float getSwimAmount(float partial) {
            return this.swims ? 1.0f : 0.0f;
        }

        @Override
        public boolean onClimbable() {
            return this.climbs;
        }

        void glide() {
            this.setSharedFlag(7, true);
            this.fallFlyTicks = 40;
        }

        /** Benutzt, was er in dieser Hand hat, seit {@code ticks} Ticks. */
        void use(InteractionHand hand, int ticks) {
            this.startUsingItem(hand);
            this.setLivingEntityFlag(1, true);
            this.setLivingEntityFlag(2, hand == InteractionHand.OFF_HAND);
            this.useItemRemaining = this.getItemInHand(hand).getUseDuration(this) - ticks;
        }

        void wear(String... items) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < items.length; i++) {
                if (!items[i].isEmpty()) {
                    this.setItemSlot(slots[i], item(items[i]));
                }
            }
        }

        void hold(ItemStack main, float attackSpeed) {
            this.setItemSlot(EquipmentSlot.MAINHAND, main);
            this.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(attackSpeed);
        }

        @Override
        public void tick() {
            // (nur step() bewegt ihn)
        }
    }

    /** Ein Hieb, wie ein Klick ihn auslöst. */
    static void swing(LivingEntity who) {
        who.swing(InteractionHand.MAIN_HAND, who.getMainHandItem().getOrDefault(DataComponents.ATTACK_ANIMATION, SwingAnimation.DEFAULT), false);
    }

    static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(id.indexOf(':') < 0 ? KingdomsAtWar.id(id) : Identifier.parse(id)));
    }

    /** Vorwärts je Tick bei diesem Blick (Grad daneben: {@code off}). */
    private static Vec3 along(float yaw, float off, double speed) {
        double a = Math.toRadians(yaw + off);
        return new Vec3(-Math.sin(a) * speed, 0.0, Math.cos(a) * speed);
    }

    private static void enter(Deque<Step> steps, Stage stage) {
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.once(minecraft -> HeroMoves.devClock = 100.0f));
    }

    private static void leave(Deque<Step> steps, List<Puppet> cast) {
        steps.add(Step.once(minecraft -> {
            cast.forEach(Puppet::discard);
            cast.clear();
        }));
        steps.add(Step.waitTicks(4));
    }

    private static Puppet add(Minecraft minecraft, List<Puppet> cast, Stage stage, int skin, double x, double z, float yaw) {
        Puppet puppet = new Puppet(minecraft.level, skin, new Vec3(OX + x, stage.y, OZ + z), yaw);
        minecraft.level.addEntity(puppet);
        cast.add(puppet);
        return puppet;
    }

    /** Lässt {@code frames} Ticks vergehen, jeder wird ein Bild. */
    private static void film(Deque<Step> steps, String name, int frames, List<Puppet> cast, IntConsumer script, Consumer<Minecraft> camera) {
        int[] frame = {0};
        steps.add(Step.record("film_" + name, frames, minecraft -> {
            script.accept(frame[0]++);
            cast.forEach(Puppet::step);
            HeroMoves.devClock += 1.0f;
            camera.accept(minecraft);
        }));
    }

    /** Lässt die Uhr ein paar Ticks laufen, ohne Bilder (jeden aber zeichnen: Die Haltung entsteht beim Zeichnen). */
    private static void run(Deque<Step> steps, int ticks, List<Puppet> cast, IntConsumer script) {
        int[] frame = {0};
        steps.add((minecraft, t) -> {
            if (t % 2 == 0) {
                return false;
            }
            script.accept(frame[0]++);
            cast.forEach(Puppet::step);
            HeroMoves.devClock += 1.0f;
            return frame[0] >= ticks;
        });
    }

    // =====================================================================================
    // Gang
    // =====================================================================================

    static void gaits(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Puppet> cast = new ArrayList<>();
        enter(steps, stage);
        // die Puppen laufen auf der Stelle, Blick zur Seite: schlendern, laufen, rennen, rückwärts, schleichen, springen
        steps.add(Step.once(minecraft -> {
            for (int i = 0; i < 6; i++) {
                add(minecraft, cast, stage, new int[] {15, 1, 9, 4, 12, 7}[i], i * 2.0 - 5.0, 0.0, 90.0f);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.5, 8.6, 0.0, 0.95, 0.0));
        IntConsumer script = f -> {
            double[] speed = {0.07, 0.216, 0.281, 0.16, 0.065, 0.281};
            for (int i = 0; i < 6; i++) {
                Puppet p = cast.get(i);
                p.setSprinting(i == 2 || i == 5);
                p.way = along(90.0f, i == 3 ? 180.0f : 0.0f, speed[i]);
                if (i == 4) {
                    p.setPose(Pose.CROUCHING);
                }
                if (i == 5) {
                    double[] hop = {0.42, 0.333, 0.248, 0.165, 0.083, 0.0, -0.078, -0.155, -0.230, -0.304, -0.375, -0.10};
                    int t = f % 18;
                    double y = 0.0;
                    for (int k = 0; k <= Math.min(t, 11); k++) {
                        y += hop[k];
                    }
                    y = t >= 11 ? 0.0 : Math.max(0.0, y);
                    p.way = new Vec3(p.way.x, stage.y + y - p.getY(), p.way.z);
                    p.setPos(p.getX(), stage.y + y, p.getZ());
                    p.setOnGround(y <= 0.0);
                }
            }
        };
        run(steps, 20, cast, script);
        film(steps, "helden_gang", 90, cast, script, minecraft -> { });
        steps.add(RulerShowcase.at(stage, 6.0, 1.7, 5.4, -0.4, 0.85, 0.0));
        run(steps, 4, cast, script);
        steps.add(Step.screenshot("helden_gang_schraeg"));
        leave(steps, cast);
    }

    // =====================================================================================
    // Waffen
    // =====================================================================================

    private record Arm(String item, float speed, int every) {}

    private static final Arm[] ARMS = {
            new Arm("steel_sword", 1.6f, 11), new Arm("nightsteel_dagger", 2.6f, 8), new Arm("abyssite_greatsword", 0.9f, 17), new Arm("draconium_warhammer", 0.8f, 20),
            new Arm("steel_axe", 0.9f, 16), new Arm("steel_halberd", 1.1f, 14), new Arm("shepherd_crook", 1.4f, 12), new Arm("aetherit_staff", 1.4f, 14)};

    /** Vier Kämpfer nebeneinander, jeder führt seine ganze Folge vor. */
    static void combos(Deque<Step> steps, int from, String name) {
        Stage stage = new Stage();
        List<Puppet> cast = new ArrayList<>();
        enter(steps, stage);
        steps.add(Step.once(minecraft -> {
            for (int i = 0; i < 4; i++) {
                Arm arm = ARMS[from + i];
                add(minecraft, cast, stage, new int[] {15, 1, 9, 4, 12, 7, 14, 2}[from + i], i * 3.4 - 5.1, 0.0, 25.0f).hold(item(arm.item), arm.speed);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.9, 8.4, 0.0, 1.0, 0.0));
        IntConsumer script = f -> {
            for (int i = 0; i < cast.size(); i++) {
                if (f >= 8 && (f - 8) % ARMS[from + i].every == 0) {
                    swing(cast.get(i));
                }
            }
        };
        run(steps, 12, cast, f -> { });
        film(steps, name, 110, cast, script, minecraft -> { });
        leave(steps, cast);
    }

    /** Jede Waffe ruhig, kampfbereit und im Lauf, von vorn und von hinten. */
    static void holding(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Puppet> cast = new ArrayList<>();
        enter(steps, stage);
        String[][] sets = {
                {"steel_sword", "minecraft:diamond_sword", "nightsteel_dagger", "abyssite_greatsword", "draconium_warhammer", "steel_axe", "minecraft:iron_axe", "steel_double_axe"},
                {"steel_halberd", "minecraft:trident", "minecraft:iron_spear", "shepherd_crook", "aetherit_staff", "soul_scythe", "minecraft:mace", "minecraft:diamond_pickaxe"}};
        for (int set = 0; set < sets.length; set++) {
            String[] items = sets[set];
            int number = set;
            steps.add(Step.once(minecraft -> {
                for (int i = 0; i < items.length; i++) {
                    add(minecraft, cast, stage, (i * 5 + number * 3) % 18, i * 1.9 - 6.65, 0.0, 20.0f).hold(item(items[i]), 1.6f);
                }
            }));
            for (int look = 0; look < 3; look++) {
                int kind = look;
                String what = look == 0 ? "steht" : look == 1 ? "wacht" : "laeuft";
                IntConsumer script = f -> {
                    for (Puppet p : cast) {
                        p.way = kind == 2 ? along(20.0f, 0.0f, 0.216) : Vec3.ZERO;
                        if (kind == 1 && f == 0) {
                            swing(p);
                        }
                    }
                };
                steps.add(RulerShowcase.at(stage, 0.0, 1.6, 9.6, 0.0, 0.95, 0.0));
                run(steps, kind == 1 ? 26 : 14, cast, script);
                steps.add(Step.screenshot("halten_" + (number + 1) + "_" + what));
                if (look < 2) {
                    steps.add(RulerShowcase.at(stage, 0.0, 1.6, -9.6, 0.0, 0.95, 0.0));
                    steps.add(Step.waitTicks(4));
                    steps.add(Step.screenshot("halten_" + (number + 1) + "_" + what + "_hinten"));
                }
            }
            leave(steps, cast);
        }
    }

    // =====================================================================================
    // Klettern, schwimmen, schießen, Rüstung, reiten
    // =====================================================================================

    /** Ein Bild von vier Puppen nebeneinander (nah), von schräg vorn und von der Seite. */
    private static void four(Deque<Step> steps, Stage stage, List<Puppet> cast, String name, float yaw, Consumer<Puppet>... looks) {
        steps.add(Step.once(minecraft -> {
            for (int i = 0; i < looks.length; i++) {
                looks[i].accept(add(minecraft, cast, stage, (i * 7 + name.length() * 5) % 18, i * 2.1 - 3.15, 0.0, yaw));
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.7, 6.2, 0.0, 1.0, 0.0));
        run(steps, 18, cast, f -> { });
        steps.add(Step.screenshot(name));
        leave(steps, cast);
    }

    @SuppressWarnings("unchecked")
    static void other(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Puppet> cast = new ArrayList<>();
        enter(steps, stage);
        four(steps, stage, cast, "sonst_1", 60.0f, p -> {
            p.climbs = true;
            p.setOnGround(false);
            p.way = new Vec3(0.0, 0.11, 0.0);
        }, p -> {
            p.setPos(p.getX(), p.getY() + 0.8, p.getZ());
            p.water = true;
            p.swims = true;
            p.setOnGround(false);
            p.way = along(60.0f, 0.0f, 0.2);
        }, p -> {
            p.swims = true;
            p.way = along(60.0f, 0.0f, 0.08);
        }, p -> {
            p.water = true;
            p.setOnGround(false);
        });
        four(steps, stage, cast, "sonst_2", 60.0f, p -> {
            p.setPos(p.getX(), p.getY() + 1.0, p.getZ());
            p.wear("", "minecraft:elytra");
            p.glide();
            p.setOnGround(false);
        }, p -> {
            p.setOnGround(false);
            p.way = new Vec3(0.0, -0.8, 0.0);
        }, p -> p.setOnGround(false), p -> p.setPose(Pose.CROUCHING));
        four(steps, stage, cast, "fern_bogen", 55.0f, p -> {
            p.hold(item("minecraft:bow"), 4.0f);
            p.use(InteractionHand.MAIN_HAND, 4);
        }, p -> {
            p.hold(item("minecraft:bow"), 4.0f);
            p.use(InteractionHand.MAIN_HAND, 21);
        }, p -> {
            p.hold(item("star_bow"), 4.0f);
            p.use(InteractionHand.MAIN_HAND, 21);
            p.turn(55.0f, -30.0f);
        }, p -> p.hold(item("minecraft:bow"), 4.0f));
        four(steps, stage, cast, "fern_bogen_vorn", 0.0f, p -> {
            p.hold(item("minecraft:bow"), 4.0f);
            p.use(InteractionHand.MAIN_HAND, 4);
        }, p -> {
            p.hold(item("minecraft:bow"), 4.0f);
            p.use(InteractionHand.MAIN_HAND, 21);
        }, p -> {
            p.hold(charged(), 4.0f);
        }, p -> {
            p.hold(item("minecraft:crossbow"), 4.0f);
            p.use(InteractionHand.MAIN_HAND, 14);
        });
        four(steps, stage, cast, "fern_armbrust", 60.0f, p -> p.hold(item("minecraft:crossbow"), 4.0f), p -> {
            p.hold(item("minecraft:crossbow"), 4.0f);
            p.use(InteractionHand.MAIN_HAND, 14);
        }, p -> p.hold(charged(), 4.0f), p -> {
            p.hold(item("minecraft:trident"), 1.1f);
            p.use(InteractionHand.MAIN_HAND, 14);
        });
        four(steps, stage, cast, "fern_hand", 30.0f, p -> {
            p.hold(item("steel_sword"), 1.6f);
            p.setItemSlot(EquipmentSlot.OFFHAND, item("minecraft:shield"));
            p.use(InteractionHand.OFF_HAND, 10);
        }, p -> {
            p.hold(item("minecraft:bread"), 4.0f);
            p.use(InteractionHand.MAIN_HAND, 12);
        }, p -> {
            p.hold(item("abyssite_greatsword"), 0.9f);
            p.setItemSlot(EquipmentSlot.OFFHAND, item("minecraft:torch"));
        }, p -> p.hold(item("minecraft:oak_log"), 4.0f));
        four(steps, stage, cast, "ruestung_steht", 25.0f, p -> {
            p.wear("minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots");
            p.hold(item("steel_sword"), 1.6f);
        }, p -> {
            p.wear("draconium_helmet", "draconium_chestplate", "draconium_leggings", "draconium_boots");
            p.hold(item("draconium_warhammer"), 0.8f);
        }, p -> {
            p.wear("abyssite_helmet", "abyssite_chestplate", "abyssite_leggings", "abyssite_boots");
            p.hold(item("abyssite_greatsword"), 0.9f);
        }, p -> {
            p.wear("steel_helmet", "steel_chestplate", "steel_leggings", "steel_boots");
            p.hold(item("steel_halberd"), 1.1f);
        });
        four(steps, stage, cast, "ruestung_rennt", 65.0f, p -> {
            p.wear("minecraft:netherite_helmet", "minecraft:netherite_chestplate", "minecraft:netherite_leggings", "minecraft:netherite_boots");
            p.way = along(65.0f, 0.0f, 0.281);
            p.setSprinting(true);
        }, p -> {
            p.wear("draconium_helmet", "draconium_chestplate", "draconium_leggings", "draconium_boots");
            p.way = along(65.0f, 0.0f, 0.281);
            p.setSprinting(true);
            p.hold(item("steel_sword"), 1.6f);
        }, p -> {
            p.wear("minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots");
            p.setPose(Pose.CROUCHING);
            p.hold(item("minecraft:bow"), 4.0f);
        }, p -> {
            p.wear("nightsteel_helmet", "nightsteel_chestplate", "nightsteel_leggings", "nightsteel_boots");
            p.way = along(65.0f, 0.0f, 0.216);
            p.hold(item("steel_double_axe"), 0.9f);
        });
    }

    private static ItemStack charged() {
        ItemStack crossbow = item("minecraft:crossbow");
        crossbow.set(DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.ofNonEmpty(List.of(item("minecraft:arrow"))));
        return crossbow;
    }

    /** Im Sattel, im Boot, in der Lore, auf dem Stuhl. */
    static void seats(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Puppet> cast = new ArrayList<>();
        enter(steps, stage);
        int[] ids = new int[4];
        steps.add(Step.server(level -> {
            String[] types = {"minecraft:horse", "minecraft:oak_boat", "minecraft:minecart"};
            level.setBlock(net.minecraft.core.BlockPos.containing(OX + 3.6, stage.y, OZ), net.minecraft.world.level.block.Blocks.OAK_SLAB.defaultBlockState(), 2);
            for (int i = 1; i < 3; i++) {
                net.minecraft.world.entity.Entity vehicle = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(types[i])).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                vehicle.snapTo(OX + i * 2.4 - 3.6, stage.y + (i == 3 ? 0.55 : 0.0), OZ, 55.0f, 0.0f);
                if (vehicle instanceof net.minecraft.world.entity.Mob mob) {
                    mob.setNoAi(true);
                    mob.setYBodyRot(55.0f);
                    mob.setYHeadRot(55.0f);
                    if (mob instanceof net.minecraft.world.entity.animal.equine.AbstractHorse horse) {
                        horse.setTamed(true);
                        horse.setItemSlot(EquipmentSlot.SADDLE, item("minecraft:saddle"));
                    }
                }
                level.addFreshEntity(vehicle);
                ids[i] = vehicle.getId();
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> {
            for (int i = 1; i < 4; i++) {                                           // (der Reiter zu Pferd: helden_ritt)
                Puppet puppet = add(minecraft, cast, stage, i * 4 + 1, i * 2.4 - 3.6, 0.0, 55.0f);
                net.minecraft.world.entity.Entity vehicle = i < 3 ? minecraft.level.getEntity(ids[i]) : chair(minecraft, stage);
                if (vehicle != null) {
                    puppet.startRiding(vehicle, true, false);
                    vehicle.positionRider(puppet);
                    puppet.turn(55.0f, 0.0f);
                }
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.9, 6.6, 0.0, 1.0, 0.0));
        run(steps, 16, cast, f -> cast.forEach(p -> {
            if (p.getVehicle() != null) {
                p.getVehicle().positionRider(p);
            }
        }));
        steps.add(Step.screenshot("sitz_vorn"));
        steps.add(RulerShowcase.at(stage, 6.4, 2.1, 1.0, -0.5, 1.0, 0.0));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("sitz_seite"));
        leave(steps, cast);
    }

    /** Der eigene Spieler im Sattel: auf einem Pferd und auf einem Drachen, von außen gesehen. */
    static void ride(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode creative"));
        steps.add(RulerShowcase.at(stage, 0.0, 1.62, 0.0, 6.0, 1.62, 0.0));
        steps.add(Step.waitTicks(20));
        for (int kind = 0; kind < 3; kind++) {
            boolean dragon = kind > 0;
            boolean fly = kind == 2;
            steps.add(Step.server(level -> {
                net.minecraft.server.level.ServerPlayer player = level.players().getFirst();
                net.minecraft.world.entity.Mob mount;
                if (dragon) {
                    var d = DragonLooksShowcase.put(level, stage, io.github.sirschrolli.kingdomsatwar.dragon.DragonType.FIRE, io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage.ADULT,
                            0.0, 0.0, 0.0, -90.0f);
                    DragonLooksShowcase.dress(d, false, false, true, false);
                    if (fly) {
                        d.setPos(OX, stage.y + 9.0, OZ);
                        d.setFlying(true);
                    }
                    mount = d;
                } else {
                    var horse = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.FARM_HORSE.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    horse.snapTo(OX, stage.y, OZ, -90.0f, 0.0f);
                    horse.setTamed(true);
                    horse.setItemSlot(EquipmentSlot.SADDLE, item("minecraft:saddle"));
                    horse.setNoAi(true);
                    level.addFreshEntity(horse);
                    mount = horse;
                }
                mount.setYBodyRot(-90.0f);
                mount.setYHeadRot(-90.0f);
                player.setItemSlot(EquipmentSlot.MAINHAND, item("steel_sword"));
                player.startRiding(mount, true, true);
            }));
            steps.add(Step.waitTicks(40));
            for (int side = 0; side < 4; side++) {
                // von schräg vorn, von der Seite, von schräg hinten und von oben hinten (Winkel gegen die Blickrichtung des Reiters)
                double turn = Math.toRadians(new double[] {40.0, 92.0, 150.0, 180.0}[side]);
                double far = dragon ? 5.6 : 3.4;
                double high = side == 3 ? 3.4 : dragon ? 1.7 : 0.9;
                steps.add(Step.once(minecraft -> {
                    minecraft.player.setYRot(-90.0f);
                    minecraft.player.setXRot(6.0f);
                    Vec3 at = minecraft.player.position().add(0.0, 1.0, 0.0);
                    double x = at.x + Math.cos(turn) * far;
                    double z = at.z + Math.sin(turn) * far;
                    var eye = new net.minecraft.world.entity.Marker(net.minecraft.world.entity.EntityTypes.MARKER, minecraft.level);
                    double flat = Math.sqrt((at.x - x) * (at.x - x) + (at.z - z) * (at.z - z));
                    eye.snapTo(x, at.y + high, z, (float) (-Math.toDegrees(Math.atan2(at.x - x, at.z - z))), (float) Math.toDegrees(Math.atan2(high, flat)));
                    eye.setOldPosAndRot();
                    minecraft.setCameraEntity(eye);
                }));
                steps.add(Step.waitTicks(3));
                steps.add(Step.screenshot("ritt_" + (fly ? "flug_" : dragon ? "drache_" : "pferd_") + side));
            }
            steps.add(Step.once(minecraft -> minecraft.setCameraEntity(minecraft.player)));
            steps.add(Step.server(level -> level.players().getFirst().stopRiding()));
            steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
            steps.add(Step.waitTicks(10));
            steps.add(RulerShowcase.at(stage, 0.0, 1.62, 0.0, 6.0, 1.62, 0.0));
            steps.add(Step.waitTicks(10));
        }
    }

    /** Ein Sitz auf der Stufe rechts – nur in diesem Spiel, der Server weiß nichts von ihm. */
    private static net.minecraft.world.entity.Entity chair(Minecraft minecraft, Stage stage) {
        var seat = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.SEAT.get().create(minecraft.level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        seat.setId(-1_500_000_000);
        seat.snapTo(OX + 3.6, stage.y + 0.5, OZ, 55.0f, 0.0f);
        minecraft.level.addEntity(seat);
        return seat;
    }

    // =====================================================================================
    // Aus der eigenen Sicht
    // =====================================================================================

    private static void eyes(Deque<Step> steps, Stage stage) {
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.once(minecraft -> {
            HeroMoves.devClock = 100.0f;
            ShowcaseRunner.hideHand = false;
            minecraft.options.fov().set(70);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(true));
        steps.add(RulerShowcase.at(stage, 0.0, 1.62, 6.0, 0.0, 1.3, -6.0));
        steps.add(Step.waitTicks(10));
    }

    static void own(Deque<Step> steps) {
        Stage stage = new Stage();
        eyes(steps, stage);
        String[] items = {"steel_sword", "minecraft:diamond_sword", "nightsteel_dagger", "abyssite_greatsword", "draconium_warhammer", "steel_axe", "steel_halberd", "shepherd_crook",
                "aetherit_staff", "minecraft:diamond_pickaxe", "minecraft:air"};
        for (String id : items) {
            String name = id.substring(id.indexOf(':') + 1);
            steps.add(Step.server(level -> level.players().getFirst().setItemSlot(EquipmentSlot.MAINHAND, item(id))));
            steps.add(Step.waitTicks(16));
            steps.add(clock(14));
            steps.add(Step.screenshot("ich_" + name));
            for (int hit = 1; hit <= 2; hit++) {
                steps.add(Step.once(minecraft -> swing(minecraft.player)));
                steps.add(clock(2));
                steps.add(Step.screenshot("ich_" + name + "_" + hit));
                steps.add(clock(10));
            }
            steps.add(clock(20));
        }
    }

    /** Lässt nur die Uhr der Bewegungen laufen, einen Tick nach dem anderen (jeder wird gezeichnet). */
    private static Step clock(int ticks) {
        int[] left = {ticks};
        return (minecraft, t) -> {
            if (t % 2 == 0) {
                return false;
            }
            HeroMoves.devClock += 1.0f;
            return --left[0] <= 0;
        };
    }

    static void ownFilm(Deque<Step> steps, int from, int to) {
        String[] items = {"steel_sword", "abyssite_greatsword", "draconium_warhammer", "steel_halberd", "nightsteel_dagger", "minecraft:air"};
        int[] every = {11, 17, 20, 14, 8, 8};
        Stage stage = new Stage();
        eyes(steps, stage);
        for (int i = from; i < to; i++) {
            int number = i;
            steps.add(Step.server(level -> level.players().getFirst().setItemSlot(EquipmentSlot.MAINHAND, item(items[number]))));
            steps.add(Step.waitTicks(16));
            steps.add(clock(12));
            int[] frame = {0};
            steps.add(Step.record("film_helden_ich" + (i + 1), every[i] * 4 + 14, minecraft -> {
                if (frame[0] >= 6 && (frame[0] - 6) % every[number] == 0) {
                    swing(minecraft.player);
                }
                frame[0]++;
                HeroMoves.devClock += 1.0f;
            }));
        }
    }
}
