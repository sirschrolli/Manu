package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Vorführung der Drachen von 2.0: jede Art ausgewachsen in ihrer Gegend, dazu alle Altersstufen nebeneinander und am Hang. */
final class DragonLooksShowcase {
    private DragonLooksShowcase() {}

    private static Block[] ground(DragonType type) {
        return switch (type) {
            case FIRE -> new Block[] {Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE};
            case ICE -> new Block[] {Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.SNOW_BLOCK};
            case LIGHTNING -> new Block[] {Blocks.DEEPSLATE, Blocks.TUFF, Blocks.COBBLED_DEEPSLATE, Blocks.STONE};
            case NATURE -> new Block[] {Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL};
            case EARTH -> new Block[] {Blocks.STONE, Blocks.ANDESITE, Blocks.COARSE_DIRT, Blocks.GRAVEL};
            case WATER -> new Block[] {Blocks.SAND, Blocks.SAND, Blocks.PRISMARINE, Blocks.GRAVEL};
        };
    }

    private static void floor(ServerLevel level, Stage stage, Block[] blocks, int wide, boolean hills) {
        for (int x = -wide; x <= wide; x++) {
            for (int z = -wide; z <= wide; z++) {
                double r = Math.sqrt(x * x + z * z);
                int rise = !hills || r < 9 ? 0 : (int) Math.max(0, (r - 9) * 0.35 + 1.6 * Math.sin(x * 0.37 + z * 0.11) + 1.2 * Math.cos(z * 0.31 - x * 0.17));
                int pick = Math.floorMod((x * 73856093) ^ (z * 19349663) ^ (x * z * 83492791) >> 3, 7);
                Block block = blocks[pick < 3 ? 0 : pick < 5 ? 1 : pick < 6 ? 3 : r > 5 ? 2 : 0];
                for (int y = -1; y < rise; y++) {
                    level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    static DragonEntity put(ServerLevel level, Stage stage, DragonType type, DragonStage age, double x, double y, double z, float yaw) {
        DragonEntity d = ModEntities.DRAGONS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        d.setNoAi(true);
        d.setPersistenceRequired();
        d.applyStage(age, false);
        RulerShowcase.place(level, d, new Vec3(OX + x, stage.y + y, OZ + z), yaw, true);
        return d;
    }

    static void kinds(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (DragonType type : DragonType.values()) {
            String id = type.id();
            if (!Step.wanted("drache_" + id)) {
                continue;
            }
            DragonEntity[] who = {null};
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(type), 26, true);
                who[0] = put(level, stage, type, DragonStage.ADULT, 0.0, 0.0, 0.0, 0.0f);
            }));
            steps.add(RulerShowcase.at(stage, 6.5, 3.0, 8.5, 0.0, 2.7, 1.2));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("drache_" + id));
            steps.add(RulerShowcase.at(stage, 11.5, 3.4, -0.5, 0.0, 2.2, -0.5));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_" + id + "_seite"));
            steps.add(RulerShowcase.at(stage, 3.0, 4.6, 7.2, 0.3, 4.2, 3.6));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_" + id + "_kopf"));
            steps.add(RulerShowcase.at(stage, 7.5, 5.0, 10.5, 0.0, 3.4, 0.5));
            steps.add(Step.server(level -> who[0].roar()));
            steps.add(Step.waitTicks(26));
            steps.add(Step.screenshot("drache_" + id + "_bruellt"));
            steps.add(Step.waitTicks(40));
        }
    }

    static void ages(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (DragonType type : DragonType.values()) {
            if (!Step.wanted("drache_alter_" + type.id())) {
                continue;
            }
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(type), 26, false);
                double[] at = {-10.0, -7.4, -3.6, 1.8, 9.4};
                for (DragonStage age : DragonStage.values()) {
                    put(level, stage, type, age, at[age.ordinal()], 0.0, 0.0, -38.0f);
                }
            }));
            steps.add(RulerShowcase.at(stage, -1.0, 4.4, 17.0, 0.0, 2.2, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("drache_alter_" + type.id()));
            steps.add(RulerShowcase.at(stage, -8.6, 1.3, 3.2, -9.0, 0.6, 0.0));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_junge_" + type.id()));
        }
    }

    // =====================================================================================
    // Was er trägt, wer auf ihm sitzt, wie er zuschlägt
    // =====================================================================================

    private static void dress(DragonEntity d, boolean steel, boolean draconium, boolean saddle, boolean bags) {
        d.setTame(true, false);
        if (steel || draconium) {
            d.setItemSlot(EquipmentSlot.BODY, new ItemStack(steel ? ModItems.STEEL_DRAGON_ARMOR.get() : ModItems.DRACONIUM_DRAGON_ARMOR.get()));
        }
        if (saddle) {
            d.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(ModItems.DRAGON_SADDLE.get()));
        }
        if (bags) {
            d.attachBags();
        }
    }

    static void gear(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        record Look(String name, DragonType type, DragonStage age, boolean steel, boolean draconium, boolean saddle, boolean bags) {}
        for (Look look : new Look[] {new Look("stahl", DragonType.WATER, DragonStage.ADULT, true, false, true, true),
                new Look("drakonium", DragonType.ICE, DragonStage.ADULT, false, true, false, false),
                new Look("sattel", DragonType.NATURE, DragonStage.ADULT, false, false, true, true),
                new Look("uralt", DragonType.EARTH, DragonStage.ELDER, false, true, true, true)}) {
            if (!Step.wanted("drache_zeug_" + look.name())) {
                continue;
            }
            float f = look.age().scale();
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(look.type()), 26, true);
                dress(put(level, stage, look.type(), look.age(), 0.0, 0.0, 0.0, 0.0f), look.steel(), look.draconium(), look.saddle(), look.bags());
            }));
            steps.add(RulerShowcase.at(stage, 6.5 * f, 3.4 * f, 8.0 * f, 0.0, 2.6 * f, 1.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("drache_zeug_" + look.name()));
            steps.add(RulerShowcase.at(stage, 7.0 * f, 6.4 * f, -5.0 * f, 0.0, 2.4 * f, 0.6));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_zeug_" + look.name() + "_hinten"));
        }
    }

    private static Mannequin rider(ServerLevel level, DragonEntity dragon) {
        Mannequin m = Mannequin.create(EntityTypes.MANNEQUIN, level);
        m.snapTo(dragon.getX(), dragon.getY(), dragon.getZ(), dragon.getYRot(), 0.0f);
        level.addFreshEntity(m);
        m.startRiding(dragon, true, false);
        return m;
    }

    /** Zu zweit im Drachensattel: abheben, eine Kurve fliegen, wieder landen. */
    static void ride(Deque<Step> steps, boolean bare) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        String name = bare ? "film_drache_ritt_ohne" : "film_drache_ritt";
        DragonEntity[] who = {null};
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, ground(DragonType.ICE), 26, false);
            DragonEntity d = put(level, stage, bare ? DragonType.FIRE : DragonType.ICE, DragonStage.ADULT, -14.0, 0.0, -8.0, -90.0f);
            dress(d, false, false, !bare, !bare);
            rider(level, d);
            if (!bare) {
                rider(level, d);
            }
            who[0] = d;
        }));
        int[] tick = {0};
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.record(name, 120, minecraft -> {
            DragonEntity d = who[0];
            if (d == null) {
                return;
            }
            int t = tick[0]++;
            minecraft.getSingleplayerServer().execute(() -> {
                if (t == 8) {
                    d.setFlying(true);
                }
                double speed = t < 14 ? 0.0 : Math.min(0.42, (t - 14) * 0.03);
                double climb = t < 16 ? 0.0 : t < 46 ? 0.16 : t > 92 ? -0.10 : 0.0;
                float yaw = d.getYRot() + (t > 34 && t < 88 ? 3.6f : 0.0f);
                d.setYRot(yaw);
                d.setYBodyRot(yaw);
                d.setYHeadRot(yaw);
                Vec3 dir = Vec3.directionFromRotation(0, yaw);
                d.setPos(d.getX() + dir.x * speed, d.getY() + climb, d.getZ() + dir.z * speed);
                for (net.minecraft.world.entity.Entity p : d.getPassengers()) {
                    p.setYRot(yaw);
                    p.setYHeadRot(yaw);
                    p.setYBodyRot(yaw);
                    d.positionRider(p);
                }
            });
            Vec3 fwd = Vec3.directionFromRotation(0, d.getYRot());
            Vec3 right = Vec3.directionFromRotation(0, d.getYRot() + 90.0f);
            double turn = t * 0.035;
            Vec3 cam = d.position().add(right.scale(8.4 * Math.cos(turn))).add(fwd.scale(1.0 - 8.4 * Math.sin(turn))).add(0.0, 4.6, 0.0);
            Vec3 look = d.position().add(fwd.scale(1.0)).add(0.0, 2.7, 0.0).subtract(cam);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", cam.x, cam.y - 1.62, cam.z, yaw, pitch));
        }));
    }

    /** Das Drachenfenster: mit Sattel und Taschen, dazu ein Schlüpfling. */
    static void window(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonEntity[] held = {null};
        for (int i = 0; i < 2; i++) {
            boolean young = i == 1;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(DragonType.LIGHTNING), 26, false);
                DragonEntity d = put(level, stage, young ? DragonType.WATER : DragonType.LIGHTNING, young ? DragonStage.HATCHLING : DragonStage.ADULT, 0.0, 0.0, 0.0, 20.0f);
                net.minecraft.server.level.ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
                d.tame(player);
                dress(d, !young, false, !young, !young);
                if (!young) {
                    d.setHealth(96.0f);
                    d.bags().setItem(0, new ItemStack(ModItems.STEEL_INGOT.get(), 41));
                    d.bags().setItem(1, new ItemStack(net.minecraft.world.item.Items.ARROW, 64));
                    d.bags().setItem(11, new ItemStack(ModItems.DRAGON_FOOD.get(), 17));
                    d.bags().setItem(12, new ItemStack(ModItems.DRAGON_HORN.get()));
                }
                held[0] = d;
            }));
            steps.add(RulerShowcase.at(stage, 6.0, 3.0, 8.0, 0.0, 2.0, 0.0));
            steps.add(Step.waitTicks(50));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonMenu.open(
                    level.getServer().getPlayerList().getPlayers().getFirst(), held[0])));
            steps.add(Step.waitTicks(24));
            steps.add(Step.screenshot("fenster_drache" + (young ? "_jung" : "")));
            steps.add(Step.server(level -> level.getServer().getPlayerList().getPlayers().getFirst().closeContainer()));
            steps.add(Step.waitTicks(6));
        }
    }

    /** Biss nach vorn, Pranke dicht vor der Brust, Schwanz nach hinten, dann der Odem. */
    static void blows(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonEntity[] who = {null};
        net.minecraft.world.entity.LivingEntity[] foe = {null};
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, ground(DragonType.FIRE), 26, false);
            who[0] = put(level, stage, DragonType.FIRE, DragonStage.ADULT, 0.0, 0.0, 0.0, 90.0f);
            foe[0] = WildSpiderShowcase.dummy(level, stage, -5.2, 0.2, -90.0f);
        }));
        steps.add(RulerShowcase.at(stage, -1.0, 3.2, 12.5, -0.6, 2.2, 0.0));
        List<WildSpiderShowcase.Cue> cues = List.of(
                new WildSpiderShowcase.Cue(6, level -> who[0].strike(level, foe[0])),
                new WildSpiderShowcase.Cue(26, level -> foe[0].teleportTo(OX - 2.6, stage.y, OZ + 1.0)),
                new WildSpiderShowcase.Cue(30, level -> who[0].strike(level, foe[0])),
                new WildSpiderShowcase.Cue(54, level -> foe[0].teleportTo(OX + 4.2, stage.y, OZ + 1.4)),
                new WildSpiderShowcase.Cue(60, level -> who[0].strike(level, foe[0])),
                new WildSpiderShowcase.Cue(94, level -> foe[0].teleportTo(OX - 11.0, stage.y, OZ)),
                new WildSpiderShowcase.Cue(98, level -> who[0].startBreath(foe[0].getEyePosition().subtract(who[0].headPosition()).normalize())));
        WildSpiderShowcase.film(steps, "film_drache_hiebe", 156, cues, minecraft -> { });
    }

    /** Auf Stufen und am Hang: Jeder Fuß steht auf seinem Block. */
    static void slopes(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, ground(DragonType.EARTH), 24, false);
            for (int x = -12; x <= 12; x++) {
                for (int z = -10; z <= 10; z++) {
                    int rise = x < 0 ? Math.max(0, z + 4) / 2 : (x > 4 ? (z + 20) % 3 : 0);
                    for (int y = 0; y < Math.min(rise, 5); y++) {
                        level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            put(level, stage, DragonType.ICE, DragonStage.ADULT, -6.0, 2.0, 0.0, 0.0f);
            put(level, stage, DragonType.FIRE, DragonStage.ADULT, 7.5, 2.0, 0.0, 20.0f);
        }));
        steps.add(RulerShowcase.at(stage, 1.0, 5.0, 14.0, 0.5, 2.6, 0.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("drache_hang"));
        steps.add(RulerShowcase.at(stage, -16.0, 4.0, 1.0, -6.0, 3.0, 0.0));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("drache_hang_seite"));
    }
}
