package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.renderer.knight.QuintainRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse;
import io.github.sirschrolli.kingdomsatwar.knight.Bardings;
import io.github.sirschrolli.kingdomsatwar.knight.KnightLance;
import io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des berittenen Kampfs (2.5.2, {@code berittener_kampf}): ein Turnierplatz mit Bahn, Schranken und Bannern, am Ende die
 * Stechpuppe; aus eigener Sicht im Sattel mit eingelegter Lanze vor dem Schild und gleich nach dem Meisterstoß (Splitter, der Balken
 * kreist, die Wertung über der Schnellleiste); die Puppe kreisend mit fliegendem Sandsack; ein Lanzenreiter des Heeres im Ansturm;
 * drei Ritter mit Wimpeln in Rot, Blau und Grün; der Reiter von hinten und von vorn; die Lanze und die Puppe im Fenster und die Lanze
 * in der Hand – ruhend und eingelegt, gefärbt und schlicht, rechts und links.
 */
final class LanceShowcase {
    private LanceShowcase() {}

    private static final int RED = DyeColor.RED.getTextureDiffuseColor() & 0xFFFFFF;
    private static final int GREEN = DyeColor.GREEN.getTextureDiffuseColor() & 0xFFFFFF;

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Der Zuschauer schwebt mit dem Auge bei {@code eye} und schaut auf {@code at}. */
    private static void hover(ServerPlayer player, Vec3 eye, Vec3 at) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        CaravanShowcase.look(player, eye.x, eye.y - 1.62, eye.z, at.x, at.y, at.z);
    }

    /** Der Spieler schaut (auf dem Client, auch im Sattel) auf {@code at}. */
    private static void aim(Minecraft minecraft, Vec3 at) {
        Vec3 eye = minecraft.player.getEyePosition();
        Vec3 d = at.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
        minecraft.player.setYHeadRot(yaw);
        minecraft.player.setYBodyRot(yaw);
    }

    /** Ein Pferd ohne eigenen Willen, gesattelt (wer aufsitzt, lenkt es nicht – es steht still). */
    private static FarmHorse horse(ServerLevel level, Vec3 at, float yaw, FarmHorse.Breed breed, ItemStack body) {
        FarmHorse horse = ModEntities.FARM_HORSE.get().create(level, EntitySpawnReason.COMMAND);
        horse.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        horse.setYHeadRot(yaw);
        horse.setYBodyRot(yaw);
        horse.setBreed(breed);
        horse.setTamed(true);
        horse.setNoAi(true);
        horse.setPersistenceRequired();
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        horse.setItemSlot(EquipmentSlot.BODY, body);
        level.addFreshEntity(horse);
        return horse;
    }

    /** Ein Lanzenreiter auf seinem Schlachtross (Stahlharnisch mit Schabracke und Lanze mit Wimpel in {@code color}). */
    private static SoldierEntity lancer(ServerLevel level, Vec3 at, float yaw, int color, boolean ai) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.LANCER).get().create(level, EntitySpawnReason.COMMAND);
        soldier.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        soldier.setYHeadRot(yaw);
        soldier.setYBodyRot(yaw);
        soldier.setNoAi(!ai);
        soldier.setPersistenceRequired();
        level.addFreshEntity(soldier);
        soldier.setItemSlot(EquipmentSlot.MAINHAND, KnightLance.withPennant(color));
        Warhorse steed = Warhorse.saddleUp(level, soldier);
        if (steed != null) {
            steed.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            steed.setYBodyRot(yaw);
            steed.setYHeadRot(yaw);
            steed.setNoAi(!ai);
            steed.setItemSlot(EquipmentSlot.BODY, Bardings.caparisoned(Knights.STEEL_BARDING.get(), color));
            soldier.startRiding(steed, true, true);
        }
        return soldier;
    }

    /** Das Ross, das gerade die Bahn entlang geführt wird, wie weit (Blöcke je Tick) und bis wohin (z); dann hält die Welt an. */
    private static volatile Mob led;
    private static double ledSpeed;
    private static double ledUntil;
    private static boolean ledHooked;

    /**
     * Führt das Ross des Reiters gleichmäßig nach Süden (+z), {@code speed} Blöcke je Tick – beim Zuschauer bewegen sich die Beine
     * wie im Galopp –, und hält die Welt an, sobald es {@code untilZ} erreicht.
     */
    private static void gallop(SoldierEntity rider, double speed, double untilZ) {
        led = rider.getVehicle() instanceof Mob horse ? horse : rider;
        ledSpeed = speed;
        ledUntil = untilZ;
        if (!ledHooked) {
            ledHooked = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre.class, event -> {
                Mob horse = led;
                if (horse == null || horse.isRemoved()) {
                    return;
                }
                Vec3 next = horse.position().add(0.0, 0.0, ledSpeed);
                horse.setDeltaMovement(0.0, 0.0, ledSpeed);
                horse.setPos(next);
                horse.needsSync = true;
                if (next.z >= ledUntil) {
                    led = null;
                    event.getServer().tickRateManager().setFrozen(true);
                }
            });
        }
    }

    static void tournament(Deque<Step> steps) {
        Vec3[] base = new Vec3[1];
        QuintainEntity[] quintain = new QuintainEntity[1];
        FarmHorse[] mount = new FarmHorse[1];
        SoldierEntity[] knights = new SoldierEntity[3];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 4000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        // der Turnierplatz: Rasen, die Bahn aus festgetretener Erde zwischen zwei Schranken, am Ende die Stechpuppe; Banner, Heu
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
            base[0] = Vec3.atBottomCenterOf(at);
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-18, -1, -14), at.offset(18, -1, 26))) {
                level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-18, 0, -14), at.offset(18, 9, 26))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(0, -1, -10), at.offset(5, -1, 20))) {
                level.setBlock(pos, Blocks.COARSE_DIRT.defaultBlockState(), 2);
            }
            for (int z = -9; z <= 19; z++) {
                level.setBlock(at.offset(-1, 0, z), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                level.setBlock(at.offset(6, 0, z), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
            }
            // Banner an den Ecken der Bahn
            int[][] banners = {{-1, 20}, {6, 20}, {-1, -10}, {6, -10}};
            for (int i = 0; i < banners.length; i++) {
                BlockPos foot = at.offset(banners[i][0], 0, banners[i][1]);
                level.setBlock(foot, Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                level.setBlock(foot.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                level.setBlock(foot.above(2), (i % 2 == 0 ? Blocks.BANNER.red() : Blocks.BANNER.blue()).defaultBlockState()
                        .setValue(BannerBlock.ROTATION, 8), 3);
            }
            for (int[] hay : new int[][] {{-4, 15}, {-5, 15}, {-4, 16}, {9, 4}, {9, 5}}) {
                level.setBlock(at.offset(hay[0], 0, hay[1]), Blocks.HAY_BLOCK.defaultBlockState(), 2);
            }
            level.setBlock(at.offset(-4, 1, 15), Blocks.HAY_BLOCK.defaultBlockState(), 2);
            // die Stechpuppe am Ende der Bahn, den Schild den Reitern zu (sie reiten nach Süden und haben sie zur Rechten)
            QuintainEntity q = Knights.QUINTAIN_ENTITY.get().create(level, EntitySpawnReason.COMMAND);
            Vec3 qpos = base[0].add(1.5, 0.0, 14.0);
            q.snapTo(qpos.x, qpos.y, qpos.z, 180.0f, 0.0f);
            level.addFreshEntity(q);
            quintain[0] = q;
            // drei Ritter am Rand: Wimpel und Schabracken in Rot, Blau und Grün
            int[] colors = {RED, Bardings.ARMY_BLUE, GREEN};
            for (int i = 0; i < 3; i++) {
                knights[i] = lancer(level, base[0].add(-4.5, 0.0, 1.5 + 3.0 * i), 250.0f, colors[i], false);
            }
            player.getInventory().clearContent();
            player.getInventory().setItem(0, KnightLance.withPennant(RED));
            player.getInventory().setItem(1, new ItemStack(Knights.KNIGHT_LANCE.get()));
            player.getInventory().setItem(2, KnightLance.withPennant(Bardings.ARMY_BLUE));
            player.getInventory().setItem(3, new ItemStack(Knights.QUINTAIN.get(), 4));
            player.getInventory().setSelectedSlot(0);
            KingdomsAtWar.LOGGER.info("[Showcase] Turnierplatz bei {}", at);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        // 1: der Platz von oben
        steps.add(Step.server(any -> hover(player(any), base[0].add(2.4, 2.6, -3.5), base[0].add(-1.2, 1.3, 8.5))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kampf_1_platz"));
        // 2: die Stechpuppe aus der Nähe
        steps.add(Step.server(any -> {
            Vec3 q = quintain[0].position();
            hover(player(any), q.add(2.6, 2.3, -3.4), q.add(0.4, 1.6, 0.0));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kampf_2_stechpuppe"));
        // 3: im Sattel, die Lanze eingelegt, vor dem Schild (das Pferd steht – die Bilder zeigen keine Bewegung)
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            Vec3 shield = quintain[0].position().add(quintain[0].shieldOffset(0.0f)).add(0.0, 2.15, 0.0);
            Vec3 at = base[0].add(3.4, 0.0, 9.2);
            float yaw = (float) (-Math.atan2(shield.x - at.x, shield.z - at.z) * 180.0 / Math.PI);
            mount[0] = horse(level, at, yaw, FarmHorse.Breed.SCHIMMEL, Bardings.caparisoned(Knights.STEEL_BARDING.get(), RED));
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            CaravanShowcase.look(player, at.x, at.y + 1.0, at.z, shield.x, shield.y, shield.z);
            player.startRiding(mount[0], true, true);
            player.getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, quintain[0].position().add(quintain[0].shieldOffset(0.0f)).add(0.0, 2.15, 0.0));
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = false;
            minecraft.options.keyUse.setDown(true);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        // (bis der Hinweis zum Absteigen verblasst ist)
        steps.add(Step.waitTicks(90));
        steps.add(Step.screenshot("kampf_3_ansturm"));
        // 4: der Meisterstoß – Splitter, der Balken setzt sich in Bewegung, die Wertung über der Schnellleiste (angehalten)
        steps.add(Step.command("tick rate 4"));
        steps.add(Step.waitTicks(4));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            quintain[0].hurtServer(level, level.damageSources().playerAttack(player(any)), 19.0f);
            ShowcaseRunner.freezeAt(level.getGameTime() + 2);
        }));
        steps.add(Step.frozen());
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("kampf_4_meisterstoss"));
        steps.add(Step.thaw());
        steps.add(Step.command("tick rate 20"));
        // 8/9: der Reiter von hinten und von vorn (die Lanze bleibt eingelegt)
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(minecraft -> {
            aim(minecraft, quintain[0].position().add(0.0, 1.6, 0.0));
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            minecraft.options.keyUse.setDown(false);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kampf_8_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("kampf_9_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("kampf_9_vorn_ruhend"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("kampf_8_hinten_ruhend"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("kampf_3_ruhend"));
        steps.add(Step.hud(false));
        steps.add(Step.server(any -> {
            player(any).stopRiding();
            mount[0].discard();
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        // 7: drei Ritter mit Wimpeln
        steps.add(Step.server(any -> {
            Vec3 mid = knights[1].position();
            hover(player(any), mid.add(5.6, 2.4, -3.3), mid.add(0.0, 1.8, 0.3));
        }));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("kampf_7_turnier"));
        // 5: die Puppe kreist, der Sandsack fliegt nach außen (fest gestellt)
        steps.add(Step.server(any -> {
            for (SoldierEntity knight : knights) {
                if (knight.getVehicle() != null) {
                    knight.getVehicle().discard();
                }
                knight.discard();
            }
        }));
        steps.add(Step.once(minecraft -> QuintainRenderer.DEV_POSE.put(quintain[0].getUUID(), new float[] {104.0f, 34.0f, 3.0f})));
        steps.add(Step.server(any -> {
            Vec3 q = quintain[0].position();
            hover(player(any), q.add(3.6, 2.4, -1.2), q.add(0.0, 2.0, -0.2));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kampf_5_kreisen"));
        steps.add(Step.once(minecraft -> QuintainRenderer.DEV_POSE.clear()));
        // 6: ein Lanzenreiter des Heeres reitet an – die Lanze eingelegt, das Ross im Galopp (die Bahn entlang geführt, vor der
        // Kamera angehalten, von der Seite)
        SoldierEntity[] rider = new SoldierEntity[1];
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            quintain[0].discard();
            BlockPos at = BlockPos.containing(base[0]);
            level.setBlock(at.offset(9, 0, 4), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(at.offset(9, 0, 5), Blocks.AIR.defaultBlockState(), 2);
            rider[0] = lancer(level, base[0].add(2.5, 0.0, -8.0), 0.0f, Bardings.ARMY_BLUE, false);
            hover(player(any), base[0].add(8.6, 2.5, 4.4), base[0].add(2.5, 1.9, 4.4));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(any -> {
            rider[0].startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
            gallop(rider[0], 0.62, base[0].z + 5.0);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("kampf_6_lanzenreiter"));
        steps.add(Step.thaw());
        steps.add(Step.server(any -> {
            if (rider[0].getVehicle() != null) {
                rider[0].getVehicle().discard();
            }
            rider[0].discard();
        }));
        // 10/11: im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        String[] tips = {"kampf_10_lanze", "kampf_10_lanze_schlicht", "kampf_11_stechpuppe"};
        int[] slots = {0, 1, 3};
        for (int i = 0; i < tips.length; i++) {
            int slot = slots[i];
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 * slot + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(tips[i]));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
        // in der Hand, zu Fuß: ruhend und eingelegt, aus eigener Sicht, von vorn und von hinten – gefärbt, schlicht und mit links
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            CaravanShowcase.look(player, base[0].x + 2.5, base[0].y, base[0].z - 2.0, base[0].x + 2.5, base[0].y + 1.62, base[0].z + 10.0);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(20));
        for (String[] hold : new String[][] {{"0", "rechts", "R"}, {"1", "schlicht", "R"}, {"0", "links", "L"}}) {
            int slot = Integer.parseInt(hold[0]);
            String name = hold[1];
            boolean left = hold[2].equals("L");
            steps.add(Step.once(minecraft -> {
                minecraft.options.mainHand().set(left ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
                minecraft.options.broadcastOptions();
                minecraft.player.getInventory().setSelectedSlot(slot);
                minecraft.player.setYBodyRot(minecraft.player.getYRot());
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            }));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("kampf_hand_" + name + "_ruhend"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("kampf_vorn_" + name + "_ruhend"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("kampf_hinten_" + name + "_ruhend"));
            steps.add(Step.once(minecraft -> {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.options.keyUse.setDown(true);
            }));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("kampf_hand_" + name + "_eingelegt"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot("kampf_vorn_" + name + "_eingelegt"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot("kampf_hinten_" + name + "_eingelegt"));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
            steps.add(Step.waitTicks(20));
        }
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.mainHand().set(HumanoidArm.RIGHT);
            minecraft.options.broadcastOptions();
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.waitTicks(10));
    }
}
