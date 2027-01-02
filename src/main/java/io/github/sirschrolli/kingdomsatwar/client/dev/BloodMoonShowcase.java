package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.sky.BloodMoonSky;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.Deque;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Vorführung des Blutmonds (2.4.0, {@code blutmond}): Über einem echten Dorf geht der Blutmond auf (mit dem Titel), der rote Himmel
 * über den Dächern, der Mond selbst aus der Nähe, Monster des Blutmonds im roten Dunst, ein Bett, in dem niemand Schlaf findet,
 * Splitter und Amulett (im Fenster und in der Hand – aus eigener Sicht, von vorn und von hinten) und der Morgen danach.
 */
final class BloodMoonShowcase {
    private BloodMoonShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void look(ServerPlayer player, double x, double y, double z, float yaw, float pitch) {
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    /**
     * Ein freier, ebener Streifen am Dorf, nach Osten offen (dort steht der Mond): vorn eben für Spieler und Bett, dahinter
     * höchstens eine Stufe, fester Boden, kein Wasser, kein Laub darüber.
     */
    static BlockPos strip(ServerLevel level, double[] c) {
        return strip(level, c, pos -> true);
    }

    /** Wie {@link #strip(ServerLevel, double[])}, nur an Stellen, die {@code where} gefallen (an beiden Enden). */
    static BlockPos strip(ServerLevel level, double[] c, java.util.function.Predicate<BlockPos> where) {
        int cx = Mth.floor(c[0]);
        int cz = Mth.floor(c[1]);
        for (int r = 4; r < 90; r++) {
            for (int k = 0; k < 8 * r; k++) {
                double a = k * Math.PI * 2.0 / (8 * r);
                int x = cx + (int) Math.round(Math.cos(a) * r);
                int z = cz + (int) Math.round(Math.sin(a) * r);
                int y = height(level, x, z);
                if (open(level, x, y, z) && where.test(new BlockPos(x, y, z)) && where.test(new BlockPos(x + 11, y, z))) {
                    return new BlockPos(x, y, z);
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Kein freier Streifen nach Osten – nur ein freier Platz");
        return CaravanShowcase.spot(level, c);
    }

    /** Die Höhe der Oberfläche (mit Laub) – der Abschnitt wird dafür geladen, falls er es gerade nicht ist. */
    private static int height(ServerLevel level, int x, int z) {
        return level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
    }

    private static boolean open(ServerLevel level, int x, int y, int z) {
        for (int dx = -1; dx <= 11; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int h = height(level, x + dx, z + dz);
                if (Math.abs(h - y) > (dx <= 4 ? 0 : 1)) {
                    return false;
                }
                BlockPos ground = new BlockPos(x + dx, h - 1, z + dz);
                BlockState below = level.getBlockState(ground);
                if (!below.isFaceSturdy(level, ground, Direction.UP) || below.is(BlockTags.LEAVES) || !level.getFluidState(ground).isEmpty()
                        || !level.getBlockState(ground.above()).getCollisionShape(level, ground.above()).isEmpty()
                        || !level.getBlockState(ground.above(2)).isAir()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Die Kamera blickt (vom Spieler aus, also hier auf dem Client) genau auf den Mond. */
    private static void atMoon(Minecraft minecraft) {
        float angle = minecraft.gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.MOON_ANGLE, 0.0f) * Mth.DEG_TO_RAD;
        double x = -Math.sin(angle);
        double y = Math.cos(angle);
        float yaw = x >= 0.0 ? -90.0f : 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(y, Math.abs(x)));
        KingdomsAtWar.LOGGER.info("[Showcase] Der Mond steht {} Grad hoch im {}", Math.round(-pitch), x >= 0.0 ? "Osten" : "Westen");
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
    }

    private static Step clearChat() {
        return Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false));
    }

    static void bloodMoon(Deque<Step> steps) {
        double[] c = new double[6];
        BlockPos[] strip = new BlockPos[1];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 14600", "gamerule advance_time false", "weather clear", "gamerule spawn_mobs false",
                "difficulty normal", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        // Splitter und Amulett gleich am Anfang (der Fortschritt dafür ist vorbei, bis die Bilder entstehen)
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Sky.BLOOD_MOON_SHARD.get(), 3));
            player.getInventory().setItem(1, new ItemStack(AccessoryItems.ITEMS.get(Accessory.BLOOD_MOON_AMULET).get()));
            player.getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.server(level -> VillageShowcase.locate(level, VillageStyle.TIMBER, c)));
        steps.add(Step.until(() -> c[3] != 0, 4000));
        // über dem Dorf, der Mond darüber
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            strip[0] = strip(level, c);
            KingdomsAtWar.LOGGER.info("[Showcase] Freier Streifen nach Osten bei {}", strip[0]);
            ServerPlayer player = player(any);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(player, c[0] - 26.0, c[2] + 14.0, c[1] + 6.0, -100.0f, -14.0f);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(60));
        // der Blutmond geht auf – mit dem Titel
        steps.add(Step.hud(true));
        steps.add(clearChat());
        steps.add(Step.command("kaw blutmond"));
        steps.add(Step.waitTicks(50));
        steps.add(Step.screenshot("blutmond_1_titel"));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(140));
        steps.add(Step.screenshot("blutmond_2_dorf"));
        // der Mond aus der Nähe (ohne Wolken davor)
        CloudStatus[] clouds = {CloudStatus.FANCY};
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(30);
            clouds[0] = minecraft.options.cloudStatus().get();
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
        }));
        steps.add(Step.once(BloodMoonShowcase::atMoon));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("blutmond_3_mond"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(clouds[0]);
        }));
        // Monster des Blutmonds im roten Dunst (stillgehalten, mit Blick zur Kamera), der Mond über ihnen
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            BlockPos at = strip[0];
            double[][] offsets = {{5.5, 0.0}, {7.0, -2.2}, {6.8, 2.0}, {9.5, 0.9}, {10.5, -1.4}};
            for (int i = 0; i < offsets.length; i++) {
                var type = i == 3 ? ModEntities.SKELETON.get() : ModEntities.ZOMBIE.get();
                if (!(type.create(level, EntitySpawnReason.COMMAND) instanceof Mob mob)) {
                    continue;
                }
                double x = at.getX() + 0.5 + offsets[i][0];
                double z = at.getZ() + 0.5 + offsets[i][1];
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
                mob.snapTo(x, y, z, 90.0f, 0.0f);
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, y, z)), EntitySpawnReason.COMMAND, null);
                BloodMoon.empower(mob);
                mob.setNoAi(true);
                mob.setYHeadRot(90.0f + (i - 2) * 6.0f);
                mob.setYBodyRot(90.0f);
                mob.setPersistenceRequired();
                level.addFreshEntity(mob);
            }
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(player, at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, -90.0f, -9.0f);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("blutmond_4_monster"));
        // kein Schlaf: ein Bett vor dem Spieler, Kopfende nach Osten
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(strip[0]).inflate(20.0), m -> m.entityTags().contains(BloodMoon.TAG))) {
                mob.discard();
            }
            ServerPlayer player = player(any);
            BlockPos foot = strip[0].east(3);
            BlockState bed = Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
            level.setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT), 3);
            level.setBlock(foot.east(), bed.setValue(BedBlock.PART, BedPart.HEAD), 3);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            look(player, strip[0].getX() + 0.5, strip[0].getY(), strip[0].getZ() + 0.5, -90.0f, 6.0f);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(20));
        steps.add(Step.hud(true));
        steps.add(clearChat());
        // wie ein Klick aufs Bett
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            BlockPos head = strip[0].east(4);
            BlockState state = level.getBlockState(head);
            if (state.getBlock() instanceof BedBlock bed) {
                var result = player.startSleepInBed(bed, state, bed.getBedRule(level, head), head);
                result.ifLeft(problem -> {
                    if (problem.message() != null) {
                        player.sendOverlayMessage(problem.message());
                    }
                });
                KingdomsAtWar.LOGGER.info("[Showcase] Schlafen unter dem Blutmond (Blutmond: {}): {}", BloodMoon.active(level),
                        result.left().map(p -> p.message() == null ? "kein Schlaf (ohne Text)" : p.message().getString()).orElse("schläft"));
            } else {
                KingdomsAtWar.LOGGER.info("[Showcase] Kein Bett bei {}: {}", head, state);
            }
        }));
        // bis die Antwort angekommen ist (der Hinweis über der Leiste; „Wiedereinstiegspunkt gesetzt“ im Chat bleibt weg)
        steps.add(Step.waitTicks(30));
        steps.add(clearChat());
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("blutmond_5_schlaf"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            // ohne dass das Bett als Gegenstand liegen bleibt
            level.setBlock(strip[0].east(4), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.setBlock(strip[0].east(3), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(strip[0]).inflate(8.0))) {
                item.discard();
            }
        }));
        // Splitter und Amulett im Fenster
        steps.add(clearChat());
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 8, -83 + 142 + 8)));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("blutmond_6_splitter"));
        steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 + 8, -83 + 142 + 8)));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("blutmond_7_amulett"));
        steps.add(Step.screen(minecraft -> null));
        // in der Hand – Splitter und Amulett, aus eigener Sicht, von vorn und von hinten (Blick nach Osten, zum Mond)
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.setGameMode(GameType.CREATIVE);
            look(player, strip[0].getX() + 0.5, strip[0].getY(), strip[0].getZ() + 0.5, -90.0f, -6.0f);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(clearChat());
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        String[] names = {"splitter", "amulett"};
        for (int slot = 0; slot < 2; slot++) {
            int s = slot;
            steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(s)));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("blutmond_8_hand_" + names[s]));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("blutmond_9_vorn_" + names[s]));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("blutmond_10_hinten_" + names[s]));
        }
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        // der Morgen danach
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(player, c[0] - 26.0, c[2] + 14.0, c[1] + 6.0, -100.0f, -10.0f);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(clearChat());
        steps.add(Step.command("time set 23500"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("blutmond_11_morgen"));
        steps.add(Step.hud(false));
        steps.add(Step.server(any -> KingdomsAtWar.LOGGER.info("[Showcase] Blutmond am Ende: {}", BloodMoon.active(any.getServer().overworld()))));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Himmel rot: {}", BloodMoonSky.active())));
        steps.add(Step.waitTicks(10));
    }
}
