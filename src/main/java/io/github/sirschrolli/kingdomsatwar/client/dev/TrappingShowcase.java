package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.town.TradeScreen;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildFox;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Trapping;
import io.github.sirschrolli.kingdomsatwar.trapping.AnimalTrapBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.Prey;
import io.github.sirschrolli.kingdomsatwar.trapping.SnareBlock;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des Fallenstellers ({@code fallensteller}, seit 3.7.6): das Lager am Waldrand (die Blockhütte, das Lagerfeuer, die
 * Gerberin, Schlingen und Kastenfallen entlang des Waldes), die Schlinge leer und mit einem Hasen, die Kastenfalle mit Karotte und mit
 * Beeren, Feldhase, Rotfuchs und Silberfuchs hinter der Gittertür, ein Fuchs, der eben freigelassen davonläuft, die Fellteppiche in der
 * Hütte, der Laden der Gerberin, die Falle im Fenster und in der Hand, das Lager in der Abenddämmerung; zuletzt weit im Osten der
 * Polarfuchs und der Schneehase im Schnee, weit im Westen Wüstenfuchs und Wüstenhase im Sand (dorthin erst am Ende: wer so weit weg war,
 * findet die Gerberin danach unter einer neuen Nummer).
 */
final class TrappingShowcase {
    /** Der zwölfte Tag – mitten im Sommer (das Gras grün). */
    private static final long DAY = 12L * 24000L;
    /** So weit (Blöcke in x) liegen das Schneefeld und die Wüste vom Lager entfernt – jedes mit eigenem Horizont. */
    private static final int FAR = 400;

    private TrappingShowcase() {}

    private static final class Stage {
        volatile Vec3 base;
        volatile int tanner = -1;
    }

    static void trapping(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            minecraft.options.chunkSectionFadeInTime().set(0.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set " + (DAY + 4000), "gamerule advance_time false", "gamerule advance_weather false",
                "weather clear", "gamerule spawn_mobs false", "gamerule spawn_monsters false", "gamerule random_tick_speed 0",
                "gamerule max_block_modifications 4000000", "difficulty easy", "gamemode creative", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(sync(level -> build(level, stage)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));

        // ---- 1: das Lager am Waldrand – vorn die Fallen, dahinter die Schlingen, links das Feuer, die Gerberin und die Hütte
        steps.add(sync(level -> look(level, at(stage, 7.5, 5.0, 4.5), at(stage, -0.5, 0.0, -7.0))));
        settle(steps, "fallen_lager", 40);

        // ---- 2: die Schlinge – leer, und eine mit einem Feldhasen
        steps.add(sync(level -> look(level, at(stage, 2.0, 0.95, -8.15), at(stage, 2.0, 0.3, -9.6))));
        settle(steps, "fallen_schlinge", 10);

        // ---- 3: der Köder – Karotte und Beeren in den offenen Fallen (unter der hochgezogenen Tür hindurch)
        steps.add(sync(level -> look(level, at(stage, 7.0, 0.95, -7.9), at(stage, 7.0, 0.3, -9.6))));
        settle(steps, "fallen_koeder", 10);

        // ---- 4: hinter der Gittertür – ein Feldhase, ein Rotfuchs und ein Silberfuchs
        steps.add(sync(level -> look(level, at(stage, 11.5, 1.1, -7.3), at(stage, 11.5, 0.35, -9.6))));
        settle(steps, "fallen_fuchs", 10);

        // ---- 5: freigelassen – der Fuchs springt aus der offenen Falle davon
        steps.add(sync(level -> {
            WildFox fox = ModEntities.FOX.get().create(level, EntitySpawnReason.COMMAND);
            if (fox != null) {
                fox.setBreed(WildFox.Breed.ROT);
                Vec3 spot = at(stage, 14.8, 0.0, -8.0);
                fox.snapTo(spot.x, spot.y, spot.z, -30.0f, 0.0f);
                fox.setYHeadRot(-15.0f);
                fox.setYBodyRot(-30.0f);
                fox.setNoAi(true);
                fox.setPersistenceRequired();
                level.addFreshEntity(fox);
            }
            look(level, at(stage, 16.4, 1.45, -6.0), at(stage, 14.6, 0.4, -8.8));
        }));
        settle(steps, "fallen_frei", 20);

        // ---- 6: in der Hütte – die vier Fellteppiche, Felle an der Wand
        steps.add(sync(level -> look(level, at(stage, -5.35, 2.25, -5.3), at(stage, -7.6, 0.0, -7.4))));
        settle(steps, "fallen_teppich", 20);

        // ---- 7: der Laden der Gerberin: sie kauft die Felle (die Maus auf dem Silberfuchsfell)
        steps.add(sync(level -> look(level, at(stage, -1.0, 1.62, 1.5), at(stage, -2.5, 1.4, -1.5))));
        steps.add(Step.waitTicks(10));
        steps.add(sync(level -> {
            if (level.getEntity(stage.tanner) instanceof VillagerEntity tanner) {
                Trading.open(player(level), tanner);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TradeScreen, 100));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -128, -51 + 20 * 6)));
        }
        steps.add(Step.waitTicks(4));
        steps.add(clearHud());
        steps.add(Step.screenshot("fallen_handel"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));

        // ---- 8: Falle, Schlingen, Köder und Felle im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            var inv = player.getInventory();
            inv.clearContent();
            inv.setItem(0, new ItemStack(Trapping.ANIMAL_TRAP.get(), 3));
            inv.setItem(1, new ItemStack(Trapping.SNARE.get(), 12));
            inv.setItem(2, new ItemStack(Items.CARROT, 16));
            inv.setItem(3, new ItemStack(Items.SWEET_BERRIES, 24));
            inv.setItem(4, new ItemStack(Trapping.FOX_PELT.get(), 3));
            inv.setItem(5, new ItemStack(Trapping.SILVER_FOX_PELT.get(), 1));
            inv.setItem(6, new ItemStack(Trapping.ARCTIC_FOX_PELT.get(), 2));
            inv.setItem(7, new ItemStack(Trapping.DESERT_FOX_PELT.get(), 2));
            inv.setItem(8, new ItemStack(Items.RABBIT, 5));
            inv.setItem(9, new ItemStack(Items.RABBIT_HIDE, 4));
            inv.setItem(10, new ItemStack(Items.RABBIT_FOOT, 1));
            inv.setItem(11, new ItemStack(Trapping.FOX_RUG.get(), 1));
            inv.setItem(12, new ItemStack(Trapping.SILVER_FOX_RUG.get(), 1));
            inv.setItem(13, new ItemStack(Trapping.ARCTIC_FOX_RUG.get(), 1));
            inv.setItem(14, new ItemStack(Trapping.DESERT_FOX_RUG.get(), 1));
            inv.setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(100));
        steps.add(clearHud());
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        String[] tips = {"fallen_fenster_falle", "fallen_fenster_schlinge", "", "", "", "fallen_fenster_silber"};
        for (int i = 0; i < tips.length; i++) {
            if (tips[i].isEmpty()) {
                continue;
            }
            int slot = i;
            // (mehrmals: gleich nach dem Öffnen setzt das Fenster die Maus noch einmal in die Mitte)
            for (int k = 0; k < 3; k++) {
                steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 * slot + 8, -83 + 142 + 8)));
                steps.add(Step.waitTicks(4));
            }
            steps.add(Step.screenshot(tips[i]));
        }
        steps.add(Step.screen(minecraft -> null));

        // ---- 9: die Falle in der Hand – aus eigener Sicht, von hinten und von vorn; das Fell in der Hand
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            look(level, at(stage, 6.0, 1.62, -5.0), at(stage, 6.0, 0.5, -9.5));
        }));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.player.getInventory().setSelectedSlot(0);
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.screenshot("fallen_hand"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.screenshot("fallen_hand_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.screenshot("fallen_hand_vorn"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.player.getInventory().setSelectedSlot(5);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.screenshot("fallen_hand_fell"));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = true;
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));

        // ---- 10: in der Abenddämmerung – das Lagerfeuer brennt, in der Hütte Licht
        steps.add(Step.command("time set " + (DAY + 12700)));
        steps.add(sync(level -> look(level, at(stage, 2.2, 1.5, 1.6), at(stage, -5.5, 1.4, -5.0))));
        settle(steps, "fallen_abend", 30);
        steps.add(Step.command("time set " + (DAY + 4000)));

        // ---- 11: weit im Osten im Schnee – der Polarfuchs und der Schneehase
        steps.add(sync(level -> look(level, at(stage, FAR + 1.5, 6.0, 2.0), at(stage, FAR + 1.5, 0.3, -2.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(sync(level -> snowField(level, BlockPos.containing(at(stage, FAR, 0.0, 0.0)))));
        steps.add(Step.waitTicks(20));
        steps.add(sync(level -> look(level, at(stage, FAR + 2.0, 0.8, -0.35), at(stage, FAR + 2.0, 0.35, -1.6))));
        settle(steps, "fallen_schnee", 30);

        // ---- 12: weit im Westen im Sand – der Wüstenfuchs mit den großen Ohren und der Wüstenhase
        steps.add(sync(level -> look(level, at(stage, -FAR + 1.5, 6.0, 2.0), at(stage, -FAR + 1.5, 0.3, -2.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(sync(level -> desertField(level, BlockPos.containing(at(stage, -FAR, 0.0, 0.0)))));
        steps.add(Step.waitTicks(20));
        steps.add(sync(level -> look(level, at(stage, -FAR + 2.0, 0.8, -0.35), at(stage, -FAR + 2.0, 0.35, -1.6))));
        settle(steps, "fallen_wueste", 30);
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Der Platz
    // =====================================================================================

    private static Vec3 at(Stage stage, double dx, double dy, double dz) {
        return stage.base.add(dx, dy, dz);
    }

    /**
     * Das Lager: Rasen im Wald (Sommer), nach Norden der Waldrand; davor links die Blockhütte des Fallenstellers, vor ihr das Lagerfeuer mit
     * zwei Bänken und die Gerberin, rechts entlang des Waldes die Schlingen und Fallen.
     */
    private static void build(ServerLevel level, Stage stage) {
        ServerPlayer player = player(level);
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
        clearEntities(level, at);
        platform(level, at, Blocks.GRASS_BLOCK.defaultBlockState(), "forest");

        RandomSource random = RandomSource.create(3706L);
        // der Waldrand im Norden: Fichten, Eichen und Birken, dahinter dichter; links hinter der Hütte auch
        String[] kinds = {"spruce", "oak", "birch", "fancy_oak", "spruce", "oak"};
        int k = 0;
        for (int x = -28; x <= 30; x += 3 + random.nextInt(3)) {
            int z = x < -2 ? -13 - random.nextInt(3) : -14 - random.nextInt(4);
            tree(level, kinds[k++ % kinds.length], at.offset(x, 0, z), 31L * x + z);
            tree(level, kinds[(k + 3) % kinds.length], at.offset(x + 1, 0, z - 6 - random.nextInt(4)), 17L * x - z);
            if (random.nextBoolean()) {
                tree(level, kinds[(k + 1) % kinds.length], at.offset(x + 2, 0, z - 13 - random.nextInt(5)), 13L * x + 7 * z);
            }
        }
        for (int z = -8; z <= 6; z += 4 + random.nextInt(3)) {
            tree(level, kinds[k++ % kinds.length], at.offset(-17 - random.nextInt(4), 0, z), 41L * z + 5);
        }
        // Gras und Farn am Waldrand (nicht vor den Fallen), Beerensträucher bei der Falle mit den Beeren
        for (int i = 0; i < 160; i++) {
            int x = -28 + random.nextInt(59);
            int z = -17 + random.nextInt(11);
            BlockPos p = at.offset(x, 0, z);
            boolean nearTrap = z >= -12 && x >= -1 && x <= 16;
            if (!nearTrap && level.getBlockState(p).isAir() && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
                level.setBlock(p, (random.nextInt(3) == 0 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int x : new int[] {-1, 3, 9, 13, 16}) {
            level.setBlock(at.offset(x, 0, -12), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(at.offset(4, 0, -11), Blocks.FERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int x : new int[] {6, 8}) {
            level.setBlock(at.offset(x, 0, -12), Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3),
                    Block.UPDATE_CLIENTS);
        }

        cabin(level, at.offset(-10, 0, -9));
        campfire(level, at.offset(-3, 0, 0));

        // die Fallen am Waldrand (alle mit der Tür, der Schlaufe nach Süden)
        snare(level, at.offset(1, 0, -10), Prey.NONE);
        snare(level, at.offset(2, 0, -10), Prey.FIELD_HARE);
        trap(level, at.offset(6, 0, -10), AnimalTrapBlock.Bait.GREENS, Prey.NONE);
        trap(level, at.offset(7, 0, -10), AnimalTrapBlock.Bait.BERRIES, Prey.NONE);
        trap(level, at.offset(10, 0, -10), AnimalTrapBlock.Bait.NONE, Prey.FIELD_HARE);
        trap(level, at.offset(11, 0, -10), AnimalTrapBlock.Bait.NONE, Prey.RED_FOX);
        trap(level, at.offset(12, 0, -10), AnimalTrapBlock.Bait.NONE, Prey.SILVER_FOX);
        trap(level, at.offset(14, 0, -10), AnimalTrapBlock.Bait.NONE, Prey.NONE);

        player.getInventory().clearContent();
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        stage.base = Vec3.atBottomCenterOf(at);

        // die Gerberin am Feuer
        VillagerEntity tanner = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
        if (tanner != null) {
            Vec3 spot = Vec3.atBottomCenterOf(at.offset(-2, 0, -2));
            tanner.setup(VillageProfession.TANNER, 2, "Gerda", at, "Tannengrund", null, at.offset(-7, 0, -6), 3706L);
            tanner.snapTo(spot.x, spot.y, spot.z, 150.0f, 0.0f);
            tanner.setYHeadRot(150.0f);
            tanner.setYBodyRot(150.0f);
            tanner.setNoAi(true);
            tanner.setPersistenceRequired();
            level.addFreshEntity(tanner);
            stage.tanner = tanner.getId();
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Fallensteller bei {}", at);
    }

    /** Das Schneefeld weit im Osten: Schnee, Fichten im Norden; eine Schlinge mit dem Schneehasen, der Polarfuchs. */
    private static void snowField(ServerLevel level, BlockPos center) {
        clearEntities(level, center);
        platform(level, center, Blocks.SNOW_BLOCK.defaultBlockState(), "snowy_taiga");
        RandomSource random = RandomSource.create(1912L);
        for (int x = -26; x <= 28; x += 3 + random.nextInt(3)) {
            for (int row = 0; row < 3; row++) {
                int z = -5 - row * 6 - random.nextInt(4);
                BlockPos base = center.offset(x + row, 0, z);
                level.setBlock(base.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                tree(level, random.nextInt(3) == 0 ? "pine" : "spruce", base, 7L * x + 13L * z);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-50, -1, -50), center.offset(50, -1, 40))) {
            if (level.getBlockState(pos).is(Blocks.DIRT)) {
                level.setBlock(pos, Blocks.SNOW_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        snare(level, center.offset(1, 0, -2), Prey.SNOW_HARE);
        trap(level, center.offset(2, 0, -2), AnimalTrapBlock.Bait.NONE, Prey.ARCTIC_FOX);
    }

    /** Die Wüste weit im Westen: Sand, Kakteen und tote Büsche; eine Schlinge mit dem Wüstenhasen, der Wüstenfuchs. */
    private static void desertField(ServerLevel level, BlockPos center) {
        clearEntities(level, center);
        platform(level, center, Blocks.SAND.defaultBlockState(), "desert");
        RandomSource random = RandomSource.create(1883L);
        for (int i = 0; i < 70; i++) {
            BlockPos p = center.offset(-36 + random.nextInt(73), 0, -40 + random.nextInt(36));
            if (Math.abs(p.getX() - center.getX() - 1) <= 3 && p.getZ() - center.getZ() >= -6) {
                continue;
            }
            if (random.nextInt(3) == 0) {
                int h = 1 + random.nextInt(3);
                for (int y = 0; y < h; y++) {
                    level.setBlock(p.above(y), Blocks.CACTUS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            } else {
                level.setBlock(p, Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(center.offset(-2, 0, -4), Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(5, 0, -5), Blocks.CACTUS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(5, 1, -5), Blocks.CACTUS.defaultBlockState(), Block.UPDATE_CLIENTS);
        snare(level, center.offset(1, 0, -2), Prey.DESERT_HARE);
        trap(level, center.offset(2, 0, -2), AnimalTrapBlock.Bait.NONE, Prey.DESERT_FOX);
    }

    /** Ein ebener Boden aus {@code ground} (weit genug, dass am Horizont nichts anderes zu sehen ist), darüber Luft, das Biom. */
    private static void platform(ServerLevel level, BlockPos at, BlockState ground, String biome) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-90, -1, -90), at.offset(90, -1, 70))) {
            level.setBlock(pos, ground, Block.UPDATE_CLIENTS);
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-60, 0, -50), at.offset(60, 16, 40))) {
            level.setBlock(pos, air, Block.UPDATE_CLIENTS);
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                "fillbiome %d %d %d %d %d %d minecraft:%s", at.getX() - 90, at.getY() - 4, at.getZ() - 90, at.getX() + 90, at.getY() + 20,
                at.getZ() + 70, biome));
    }

    private static void clearEntities(ServerLevel level, BlockPos at) {
        for (Entity old : level.getEntitiesOfClass(Entity.class, new AABB(at).inflate(96.0), e -> !(e instanceof Player))) {
            old.discard();
        }
    }

    private static void tree(ServerLevel level, String name, BlockPos at, long seed) {
        Feature feature = level.registryAccess().lookupOrThrow(Registries.FEATURE)
                .getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace(name))).value();
        for (int attempt = 0; attempt < 6; attempt++) {
            if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed + attempt * 97L), at)) {
                return;
            }
        }
    }

    private static void snare(ServerLevel level, BlockPos pos, Prey prey) {
        level.setBlock(pos, Trapping.SNARE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH)
                .setValue(SnareBlock.PREY, prey), Block.UPDATE_CLIENTS);
    }

    private static void trap(ServerLevel level, BlockPos pos, AnimalTrapBlock.Bait bait, Prey prey) {
        level.setBlock(pos, Trapping.ANIMAL_TRAP.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH)
                .setValue(AnimalTrapBlock.BAIT, bait).setValue(AnimalTrapBlock.PREY, prey), Block.UPDATE_CLIENTS);
    }

    /** Das Lagerfeuer ({@code at}) mit zwei Bänken aus Stämmen, südlich und westlich davon. */
    private static void campfire(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.CAMPFIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockState alongX = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState alongZ = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int d = -1; d <= 1; d++) {
            level.setBlock(at.offset(d, 0, 2), alongX, Block.UPDATE_CLIENTS);
        }
        for (int d = -1; d <= 0; d++) {
            level.setBlock(at.offset(-2, 0, d), alongZ, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Die Blockhütte ({@code origin} ist die Ecke hinten links, Norden-Westen): sieben breit, sechs tief, aus liegenden Fichtenstämmen mit
     * Eckpfosten, die Tür nach Süden, Fenster an den Seiten und vorn, ein Satteldach aus Stufen mit Schornstein; innen die vier
     * Fellteppiche, ein Strohbett, ein Fass, eine Werkbank, eine Laterne am Querbalken, eine Falle, an der Rückwand Felle in Rahmen; neben
     * der Hütte Holz, ein Fass und eine Falle, an der Tür eine Laterne.
     */
    private static void cabin(ServerLevel level, BlockPos origin) {
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState alongX = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState alongZ = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        int w = 6;
        int d = 5;
        for (int x = 0; x <= w; x++) {
            for (int z = 0; z <= d; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 3; y++) {
                    boolean xWall = x == 0 || x == w;
                    boolean zWall = z == 0 || z == d;
                    BlockState state;
                    if (xWall && zWall) {
                        state = post;
                    } else if (zWall) {
                        state = alongX;
                    } else if (xWall) {
                        state = alongZ;
                    } else {
                        continue;
                    }
                    level.setBlock(origin.offset(x, y, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Fenster: vorn links und rechts und an beiden Seiten; die Tür vorn in der Mitte (offen)
        for (BlockPos window : new BlockPos[] {origin.offset(1, 1, d), origin.offset(5, 1, d), origin.offset(0, 1, 2), origin.offset(w, 1, 3)}) {
            level.setBlock(window, Blocks.GLASS_PANE.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.OPEN, true);
        level.setBlock(origin.offset(3, 0, d), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(3, 1, d), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        // das Dach: Stufen von beiden Seiten zum First (der First in x-Richtung), die Giebel aus Brettern, innen ein Querbalken
        for (int x = -1; x <= w + 1; x++) {
            for (int step = 0; step <= 3; step++) {
                BlockState south = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
                BlockState north = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
                level.setBlock(origin.offset(x, 3 + step, -1 + step), north, Block.UPDATE_CLIENTS);
                level.setBlock(origin.offset(x, 3 + step, d + 1 - step), south, Block.UPDATE_CLIENTS);
            }
        }
        for (int x : new int[] {0, w}) {
            for (int step = 1; step <= 2; step++) {
                for (int z = step; z <= d - step; z++) {
                    BlockPos p = origin.offset(x, 3 + step, z);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        for (int x = 1; x < w; x++) {
            level.setBlock(origin.offset(x, 3, 2), alongX, Block.UPDATE_CLIENTS);
        }
        // der Schornstein mit einem Rauchfeuer
        for (int y = 3; y <= 7; y++) {
            level.setBlock(origin.offset(1, y, 1), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(origin.offset(1, 8, 1), Blocks.CAMPFIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
        // innen: die Teppiche, das Strohbett, Fass, Werkbank, Laterne, eine Falle
        rug(level, origin.offset(2, 0, 3), Trapping.FOX_RUG.get(), Direction.NORTH);
        rug(level, origin.offset(3, 0, 3), Trapping.SILVER_FOX_RUG.get(), Direction.EAST);
        rug(level, origin.offset(2, 0, 2), Trapping.ARCTIC_FOX_RUG.get(), Direction.WEST);
        rug(level, origin.offset(4, 0, 3), Trapping.DESERT_FOX_RUG.get(), Direction.NORTH);
        BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        level.setBlock(origin.offset(5, 0, 1), bed.setValue(BedBlock.PART, BedPart.HEAD), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(5, 0, 2), bed.setValue(BedBlock.PART, BedPart.FOOT), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(1, 0, 4), Blocks.BARREL.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(1, 0, 3), Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(3, 2, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(1, 0, 1), Trapping.ANIMAL_TRAP.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
        // die Felle an der Rückwand
        int x = 2;
        for (var pelt : Trapping.pelts()) {
            ItemFrame frame = new ItemFrame(level, origin.offset(x++, 1, 1), Direction.SOUTH);
            frame.setItem(new ItemStack(pelt.get()), false);
            level.addFreshEntity(frame);
        }
        // draußen: ein Holzstapel, ein Hackklotz, ein Fass, eine Falle; an der Tür eine Laterne
        for (int z = 1; z <= 4; z++) {
            level.setBlock(origin.offset(w + 1, 0, z), alongZ, Block.UPDATE_CLIENTS);
            if (z <= 3) {
                level.setBlock(origin.offset(w + 1, 1, z), alongZ, Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(origin.offset(w + 2, 0, d + 2), Blocks.STRIPPED_OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(-1, 0, d + 1), Trapping.ANIMAL_TRAP.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(-1, 0, d), Blocks.BARREL.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(4, 0, d + 1), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(origin.offset(4, 1, d + 1), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void rug(ServerLevel level, BlockPos pos, Block rug, Direction facing) {
        level.setBlock(pos, rug.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing), Block.UPDATE_CLIENTS);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Die Kamera: das Auge bei {@code eye}, der Blick auf {@code target} (schwebend, damit sie nicht fällt). */
    private static void look(ServerLevel level, Vec3 eye, Vec3 target) {
        ServerPlayer player = player(level);
        if (player.isCreative()) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        CaravanShowcase.look(player, eye.x, eye.y - 1.62, eye.z, target.x, target.y, target.z);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot(name));
    }

    private static Step sync(Consumer<ServerLevel> action) {
        AtomicBoolean queued = new AtomicBoolean();
        AtomicBoolean done = new AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Fallensteller: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
