package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse;
import io.github.sirschrolli.kingdomsatwar.knight.Bardings;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Rossharnische (2.5.1, {@code rossharnische}): drei Pferde auf der Koppel – im Kettenharnisch, im Stahlharnisch und
 * im Mithrilharnisch –, dann dieselben gefärbt mit Schabracke (grün, rot, blau), eines von vorn, eines bäumt sich auf; ein Ritter auf
 * seinem Schlachtross; die Harnische im Fenster und in der Hand.
 */
final class BardingShowcase {
    private BardingShowcase() {}

    private static final FarmHorse.Breed[] BREEDS = {FarmHorse.Breed.BRAUNER, FarmHorse.Breed.SCHIMMEL, FarmHorse.Breed.FRIESE};
    private static final String[] NAMES = {"kette", "stahl", "mithril"};
    /** Die Farben der Schabracken: Grün (Silberau), Rot (Rabenstein), Blau (das eigene Heer). */
    private static final int[] COLORS = {DyeColor.GREEN.getTextureDiffuseColor(), DyeColor.RED.getTextureDiffuseColor(), Bardings.ARMY_BLUE};

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Der Zuschauer schwebt mit dem Auge bei {@code eye} und schaut auf {@code at}. */
    private static void hover(ServerPlayer player, Vec3 eye, Vec3 at) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        CaravanShowcase.look(player, eye.x, eye.y - 1.62, eye.z, at.x, at.y, at.z);
    }

    private static Item barding(int i) {
        return Knights.bardings().get(i).get();
    }

    static void bardings(Deque<Step> steps) {
        Vec3[] base = new Vec3[1];
        FarmHorse[] horses = new FarmHorse[3];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 3500", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        // die Koppel: Rasen, ein Zaun dahinter, ein paar Heuballen
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
            base[0] = Vec3.atBottomCenterOf(at);
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-16, -1, -8), at.offset(16, -1, 20))) {
                level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-16, 0, -8), at.offset(16, 8, 20))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            for (int x = -12; x <= 12; x++) {
                level.setBlock(at.offset(x, 0, 11), Blocks.OAK_FENCE.defaultBlockState(), 3);
            }
            // der Reitplatz: festgetretene Erde (dort grasen die Pferde nicht – sie sollen den Kopf oben tragen)
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-10, -1, 3), at.offset(10, -1, 9))) {
                level.setBlock(pos, Blocks.COARSE_DIRT.defaultBlockState(), 2);
            }
            for (int x : new int[] {-9, -8, 8}) {
                level.setBlock(at.offset(x, 0, 9), Blocks.HAY_BLOCK.defaultBlockState(), 2);
            }
            level.setBlock(at.offset(-9, 1, 9), Blocks.HAY_BLOCK.defaultBlockState(), 2);
            for (int i = 0; i < 3; i++) {
                FarmHorse horse = ModEntities.FARM_HORSE.get().create(level, EntitySpawnReason.COMMAND);
                Vec3 pos = base[0].add(-5.0 + 5.0 * i, 0.0, 6.0);
                horse.snapTo(pos.x, pos.y, pos.z, 270.0f, 0.0f);
                horse.setYHeadRot(270.0f);
                horse.setYBodyRot(270.0f);
                horse.setBreed(BREEDS[i]);
                horse.setTamed(true);
                horse.setNoAi(true);
                horse.setPersistenceRequired();
                horse.setItemSlot(EquipmentSlot.BODY, new ItemStack(barding(i)));
                level.addFreshEntity(horse);
                horses[i] = horse;
            }
            player.getInventory().clearContent();
            for (int i = 0; i < 3; i++) {
                player.getInventory().setItem(i, new ItemStack(barding(i)));
                player.getInventory().setItem(3 + i, Bardings.caparisoned(barding(i), COLORS[i]));
            }
            player.getInventory().setSelectedSlot(4);
            KingdomsAtWar.LOGGER.info("[Showcase] Koppel bei {}", at);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        // 1–3: jeder Harnisch von der Seite
        for (int i = 0; i < 3; i++) {
            int index = i;
            steps.add(Step.server(any -> {
                Vec3 at = horses[index].position().add(0.0, 1.05, 0.0);
                hover(player(any), at.add(-0.6, 0.45, -3.3), at);
            }));
            steps.add(Step.waitTicks(15));
            steps.add(Step.screenshot("ross_" + (index + 1) + "_" + NAMES[index]));
        }
        // die Schabracken: gefärbt, dazu gesattelt
        steps.add(Step.server(any -> {
            for (int i = 0; i < 3; i++) {
                horses[i].setItemSlot(EquipmentSlot.BODY, Bardings.caparisoned(barding(i), COLORS[i]));
                horses[i].setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            }
            hover(player(any), base[0].add(0.0, 2.6, -2.6), base[0].add(0.0, 1.0, 6.0));
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("ross_4_schabracken"));
        for (int i = 0; i < 3; i++) {
            int index = i;
            steps.add(Step.server(any -> {
                Vec3 at = horses[index].position().add(0.0, 1.0, 0.0);
                hover(player(any), at.add(-0.4, 0.4, -3.4), at);
            }));
            steps.add(Step.waitTicks(15));
            steps.add(Step.screenshot("ross_" + (index + 5) + "_schabracke_" + NAMES[index]));
        }
        // von vorn: Stirnplatte und Brustbahn
        steps.add(Step.server(any -> {
            Vec3 at = horses[1].position().add(0.0, 1.35, 0.0);
            hover(player(any), at.add(2.9, 0.35, -1.9), at.add(0.4, 0.0, 0.0));
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("ross_8_vorn"));
        // es bäumt sich auf: die Schabracke geht mit
        steps.add(Step.server(any -> {
            FarmHorse horse = horses[2];
            horse.setNoAi(false);
            horse.setStanding(400);
            Vec3 at = horse.position().add(0.0, 1.5, 0.0);
            hover(player(any), at.add(-0.8, 0.2, -4.2), at);
            ShowcaseRunner.freezeAt(any.getServer().overworld().getGameTime() + 18);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("ross_9_steigen"));
        steps.add(Step.thaw());
        steps.add(Step.server(any -> {
            horses[2].clearStanding();
            horses[2].setNoAi(true);
        }));
        // ein Ritter auf seinem Schlachtross (Stahlharnisch, blaue Schabracke)
        SoldierEntity[] knight = new SoldierEntity[1];
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            for (FarmHorse horse : horses) {
                horse.discard();
            }
            SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
            Vec3 pos = base[0].add(0.0, 0.0, 6.0);
            soldier.snapTo(pos.x, pos.y, pos.z, 200.0f, 0.0f);
            soldier.setNoAi(true);
            soldier.setPersistenceRequired();
            level.addFreshEntity(soldier);
            Warhorse steed = Warhorse.saddleUp(level, soldier);
            if (steed != null) {
                steed.snapTo(pos.x, pos.y, pos.z, 200.0f, 0.0f);
                steed.setYBodyRot(200.0f);
                steed.setYHeadRot(200.0f);
                steed.setNoAi(true);
                soldier.startRiding(steed, true, true);
            }
            knight[0] = soldier;
            hover(player(any), pos.add(-2.3, 2.2, -3.1), pos.add(0.0, 1.5, 0.0));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("ross_10_ritter"));
        steps.add(Step.server(any -> {
            if (knight[0].getVehicle() != null) {
                knight[0].getVehicle().discard();
            }
            knight[0].discard();
        }));
        // im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        String[] tips = {"ross_11_kette", "ross_12_stahl", "ross_13_mithril", "ross_14_gefaerbt"};
        int[] slots = {0, 1, 2, 4};
        for (int i = 0; i < tips.length; i++) {
            int slot = slots[i];
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 * slot + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(tips[i]));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
        // in der Hand: aus eigener Sicht, von vorn und von hinten
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            CaravanShowcase.look(player, base[0].x, base[0].y, base[0].z + 2.0, base[0].x, base[0].y + 1.62, base[0].z + 10.0);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(20));
        for (int slot : new int[] {1, 4}) {
            String name = slot == 1 ? "stahl" : "gefaerbt";
            steps.add(Step.once(minecraft -> {
                minecraft.player.getInventory().setSelectedSlot(slot);
                minecraft.player.setYBodyRot(minecraft.player.getYRot());
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            }));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("ross_hand_" + name));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("ross_vorn_" + name));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("ross_hinten_" + name));
        }
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.waitTicks(10));
    }
}
