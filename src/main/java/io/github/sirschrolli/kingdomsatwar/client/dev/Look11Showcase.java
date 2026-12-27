package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.lock.BarrelPinScreen;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Boneman;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.lock.BarrelLock;
import io.github.sirschrolli.kingdomsatwar.registry.Backpacks;
import io.github.sirschrolli.kingdomsatwar.registry.Foes;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Die Bilder zur Fassung 1.1 (Szene {@code bilder11}): junge Drachen mit gleichmäßig großem Kopf, sitzende Drachen mit dem
 * Schwanz auf dem Gras, ein Drachenboss beim Aufbäumen, die Riemen des Rucksacks über einem Brustpanzer, die Wesen und Soldaten, die
 * kein Kreuz mehr tragen, und das Fassschloss.
 */
final class Look11Showcase {
    private static final int X = 21000;
    private static final int Z = 21000;
    /** Abstand der Wiesen voneinander. */
    private static final int STAGE = 96;

    private Look11Showcase() {}

    static void looks(Deque<Step> steps) {
        steps.add(Step.hud(false));
        for (String command : new String[] {"gamemode spectator", "time set 6000", "gamerule advance_time false", "weather clear",
                "gamerule spawn_mobs false"}) {
            steps.add(Step.command(command));
        }
        dragons(steps, X);
        boss(steps, X + STAGE);
        beings(steps, X + 2 * STAGE);
        schrolli(steps, X + 3 * STAGE);
        army(steps, X + 5 * STAGE);
        lock(steps, X + 6 * STAGE);
        backpacks(steps, X + 4 * STAGE);          // (zuletzt: hier spielt der Spieler selbst mit)
    }

    // =====================================================================================
    // Drachen
    // =====================================================================================

    private static void dragons(Deque<Step> steps, int x) {
        meadow(steps, x);
        steps.add(Step.server(level -> {
            // zwei Schlüpflinge vorn, dahinter mit Abstand die größeren, alle halb zur Kamera gedreht
            dragon(level, DragonType.FIRE, DragonStage.HATCHLING, x - 1.6, Z + 10, -35, false);
            dragon(level, DragonType.ICE, DragonStage.HATCHLING, x + 1.6, Z + 10, -120, true);
            dragon(level, DragonType.WATER, DragonStage.JUVENILE, x - 10, Z, -120, true);
            dragon(level, DragonType.NATURE, DragonStage.ADOLESCENT, x - 2, Z - 1, -120, true);
            dragon(level, DragonType.LIGHTNING, DragonStage.ADULT, x + 9, Z - 3, -120, true)
                    .setItemSlot(EquipmentSlot.BODY, new ItemStack(ModItems.STEEL_DRAGON_ARMOR.get()));
        }));
        steps.add(Step.waitTicks(60));
        steps.add(camera(x, 1.5, Z + 14.2, x, 0.6, Z + 10));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_1_schluepflinge"));
        steps.add(camera(x + 0.5, 4.5, Z + 14, x + 0.5, 1.2, Z - 2));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_2_sitzen"));
        // von hinten: der Schwanz des Großen
        steps.add(camera(x + 1, 3.6, Z - 12, x + 7, 1.0, Z - 3));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_3_schwanz"));
    }

    private static DragonEntity dragon(ServerLevel level, DragonType type, DragonStage stage, double x, double z, float yaw, boolean sits) {
        DragonEntity d = ModEntities.DRAGONS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        d.snapTo(x, Showcase.ground, z, yaw, 0.0f);
        d.setYBodyRot(yaw);
        d.setYHeadRot(yaw);
        d.setNoAi(true);
        d.setPersistenceRequired();
        d.applyStage(stage, false);
        level.addFreshEntity(d);
        if (sits) {
            d.setOrderedToSit(true);
            d.setInSittingPose(true);
        }
        return d;
    }

    private static void boss(Deque<Step> steps, int x) {
        meadow(steps, x);
        DragonBossEntity[] boss = new DragonBossEntity[1];
        steps.add(Step.server(level -> {
            DragonBossEntity b = ModEntities.NYXAR.get().create(level, EntitySpawnReason.COMMAND);
            b.snapTo(x + 0.5, Showcase.ground, Z + 0.5, -90.0f, 0.0f);
            b.setYBodyRot(-90.0f);
            b.setYHeadRot(-90.0f);
            b.setHome(new BlockPos(x, Showcase.ground, Z));
            level.addFreshEntity(b);
            b.cinematic(DragonBossEntity.MoveMode.GROUND, 1);
            boss[0] = b;
        }));
        steps.add(camera(x - 1, 5.5, Z + 24, x - 1, 4.0, Z));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> boss[0].cinematicAnim(BossAnims.STOMP)));
        steps.add(Step.waitTicks(13));
        steps.add(Step.screenshot("bilder11_4_stampfen"));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> boss[0].cinematicAnim(BossAnims.RAIN)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("bilder11_5_regen"));
        steps.add(Step.server(level -> boss[0].discard()));
    }

    // =====================================================================================
    // Wesen, die kein Kreuz mehr tragen
    // =====================================================================================

    private static void beings(Deque<Step> steps, int x) {
        meadow(steps, x);
        steps.add(Step.server(level -> {
            Showcase.spawnCreature(level, ModEntities.GRAVE_WARDEN.get(), x - 5, Z, 0, m -> { });
            Showcase.spawnCreature(level, ModEntities.SKELETON.get(), x - 2, Z, 0, m -> m.setLook(Boneman.Look.RITTER));
            Showcase.spawnCreature(level, ModEntities.RUNE_WARDEN.get(), x + 2, Z, 0, m -> { });
            Showcase.spawnCreature(level, Foes.WILD_HUNTSMAN.get(), x - 4, Z + 14, -90, m -> { });
            Showcase.spawnCreature(level, Foes.GHOST_RIDER.get(), x + 3, Z + 14, -90, m -> { });
        }));
        steps.add(Step.waitTicks(40));
        steps.add(camera(x - 1.2, 2.2, Z + 6, x - 1.2, 1.4, Z));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_6_wesen"));
        steps.add(camera(x, 2.4, Z + 21, x, 1.6, Z + 14));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_7_jagd"));
    }

    private static void schrolli(Deque<Step> steps, int x) {
        meadow(steps, x);
        steps.add(Step.server(level -> Showcase.<SchrolliEntity>spawnCreature(level, ModEntities.SCHROLLI.get(), x, Z, 0,
                m -> m.bindTo(null, new Vec3(x + 0.5, Showcase.ground, Z + 0.5)))));
        steps.add(Step.waitTicks(40));
        steps.add(camera(x + 0.5, 3.5, Z + 11, x + 0.5, 3.0, Z));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_8_schrolli"));
    }

    /** Das Heer mit der Krone im Wappen, der Feldscher mit dem Heilkraut; dahinter Kuno und Sordin. */
    private static void army(Deque<Step> steps, int x) {
        meadow(steps, x);
        steps.add(Step.server(level -> {
            SoldierType[] types = {SoldierType.SWORDSMAN, SoldierType.KNIGHT, SoldierType.SHIELDBEARER, SoldierType.MAN_AT_ARMS,
                    SoldierType.FIELD_SURGEON};
            for (int i = 0; i < types.length; i++) {
                SoldierEntity s = ModEntities.SOLDIERS.get(types[i]).get().create(level, EntitySpawnReason.COMMAND);
                s.equip();
                s.snapTo(x - 3 + i * 1.6, Showcase.ground, Z + 6, 0, 0);
                s.setYBodyRot(0.0f);
                s.setYHeadRot(0.0f);
                s.setNoAi(true);
                s.setPersistenceRequired();
                level.addFreshEntity(s);
            }
            Showcase.spawnCreature(level, ModEntities.ROBBER_KNIGHT.get(), x - 3, Z - 6, 20, m -> { });
            Showcase.spawnCreature(level, ModEntities.SORDIN.get(), x + 3, Z - 6, 0, m -> { });
        }));
        steps.add(Step.waitTicks(40));
        steps.add(camera(x + 0.2, 1.7, Z + 11.2, x + 0.2, 1.0, Z + 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_9_heer"));
        steps.add(camera(x + 0.5, 2.6, Z + 2, x + 0.5, 1.9, Z - 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_10_kuno_sordin"));
    }

    /** Zwei verschlossene Fässer (eines liegt, eines steht) und die beiden Fenster für die PIN. */
    private static void lock(Deque<Step> steps, int x) {
        meadow(steps, x);
        BlockPos[] barrel = new BlockPos[1];
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            barrel[0] = new BlockPos(x, Showcase.ground, Z);
            Direction[] facings = {Direction.SOUTH, Direction.UP};
            for (int i = 0; i < facings.length; i++) {
                BlockPos pos = barrel[0].east(2 * i);
                level.setBlock(pos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facings[i]), Block.UPDATE_ALL);
                level.getBlockEntity(pos).setData(ModAttachments.BARREL_LOCK, new BarrelLock(player.getUUID(), 1234));
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(camera(x + 1.3, 1.9, Z + 3.4, x + 1.3, 0.6, Z + 0.5));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("bilder11_11_fass"));
        for (boolean fresh : new boolean[] {true, false}) {
            steps.add(Step.once(minecraft -> {
                minecraft.gui.setScreen(new BarrelPinScreen(barrel[0], fresh));
                Showcase.parkMouse(minecraft);
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot(fresh ? "bilder11_12_pin_waehlen" : "bilder11_13_pin_eingeben"));
        }
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }

    // =====================================================================================
    // Rucksack
    // =====================================================================================

    private static void backpacks(Deque<Step> steps, int x) {
        meadow(steps, x);
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("clear @s"));
        int shot = 14;
        for (Item bag : new Item[] {Backpacks.BACKPACK.get(), Backpacks.LARGE_BACKPACK.get()}) {
            steps.add(Step.server(any -> {
                ServerPlayer player = any.getServer().getPlayerList().getPlayers().getFirst();
                WornAccessories.set(player, Worn.EMPTY.with(AccessorySlot.BACK.first(), new ItemStack(bag)));
                player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                player.getAttribute(Attributes.CAMERA_DISTANCE).setBaseValue(2.2);
            }));
            for (CameraType view : new CameraType[] {CameraType.THIRD_PERSON_FRONT, CameraType.THIRD_PERSON_BACK}) {
                steps.add(Step.once(minecraft -> {
                    minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %d %.2f 200 0", x + 0.5, Showcase.ground, Z + 0.5));
                    minecraft.options.setCameraType(view);
                }));
                steps.add(Step.waitTicks(30));
                steps.add(Step.screenshot("bilder11_" + shot++ + (bag == Backpacks.BACKPACK.get() ? "_rucksack" : "_rucksack_gross")
                        + (view == CameraType.THIRD_PERSON_FRONT ? "_vorn" : "_hinten")));
            }
        }
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.server(any -> {
            ServerPlayer player = any.getServer().getPlayerList().getPlayers().getFirst();
            WornAccessories.set(player, Worn.EMPTY);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.getAttribute(Attributes.CAMERA_DISTANCE).setBaseValue(4.0);
        }));
    }

    // =====================================================================================
    // Bühne und Kamera
    // =====================================================================================

    private static void meadow(Deque<Step> steps, int x) {
        steps.add(Showcase.tp(x + 0.5, 6, Z + 20.5, 180, 10));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            Showcase.fill(level, new BlockPos(x - 28, g - 1, Z - 28), new BlockPos(x + 28, g - 1, Z + 28), Blocks.GRASS_BLOCK.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 28, g, Z - 28), new BlockPos(x + 28, g + 18, Z + 28), Blocks.AIR.defaultBlockState());
        }));
        steps.add(Step.waitTicks(10));
    }

    /** Kamera an eine Stelle ({@code up}: Blöcke über dem Boden), Blick auf eine andere. */
    private static Step camera(double x, double up, double z, double toX, double toUp, double toZ) {
        Vec3 look = new Vec3(toX - x, toUp - up, toZ - z);
        float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
        return Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x,
                Showcase.ground + up - 1.62, z, yaw, pitch)));
    }
}
