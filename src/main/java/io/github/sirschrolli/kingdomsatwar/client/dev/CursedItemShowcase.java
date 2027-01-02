package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.rune.RuneForgeScreen;
import io.github.sirschrolli.kingdomsatwar.curse.Curse;
import io.github.sirschrolli.kingdomsatwar.curse.Curses;
import io.github.sirschrolli.kingdomsatwar.curse.PriestEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Cursed;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Runes;
import io.github.sirschrolli.kingdomsatwar.rune.Rune;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code verflucht}, seit 3.6.3): eine Dorfkapelle auf einer Wiese, drinnen der Priester mit gefalteten Händen vor dem Pult,
 * wie er einen Fluch löst (die Hände erhoben, Seelen fahren aus, Licht), die drei Gesichter vor der Kapelle; dazu der Blick auf die
 * verfluchte Klinge in der Hand (die Fluchmale in der Schnellleiste), eine Truhe aus der Gruft mit einem verfluchten Schwert, das Inventar
 * mit dem Tooltip des Blutzolls und dem eines geläuterten Harnischs, und die Runenschmiede, die auf Verfluchtem keine Rune hält.
 */
final class CursedItemShowcase {
    /** Die Mitte der Wiese (der erste freie Block über dem Boden). */
    private static final BlockPos C = new BlockPos(-26900, 120, 18900);
    /** Der Fußboden der Kapelle (Ursprung des Bauteils, ungedreht: vorn links an der Turmseite). */
    private static final BlockPos CHAPEL = C.offset(-4, -1, -6);
    /** Truhe und Runenschmiede stehen hinter den Kameras der Außenbilder. */
    private static final BlockPos CHEST = C.offset(-6, 0, -22);
    private static final BlockPos FORGE = C.offset(-9, 0, -22);

    private CursedItemShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile int priest = -1;
        final List<Integer> extras = new ArrayList<>();
    }

    static void cursed(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "gamerule advance_time false",
                "gamerule advance_weather false", "difficulty peaceful", "time set 7600", "weather clear", "gamemode spectator", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (C.getX() + 2000) + " " + (C.getY() + 10) + " " + C.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.command("tp @s " + C.getX() + " " + (C.getY() + 4) + " " + (C.getZ() - 20) + " 0 10"));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Verflucht: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (C.getX() - 24) >> 4; cx <= (C.getX() + 24) >> 4; cx++) {
                for (int cz = (C.getZ() - 24) >> 4; cz <= (C.getZ() + 24) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.until(() -> stage.lit, 8000));
        steps.add(Step.waitTicks(60));
        steps.add((minecraft, ticks) -> {
            if (stage.priest < 0 && ticks % 10 == 0) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> find(server.overworld(), stage));
            }
            return stage.priest >= 0 || ticks > 600;
        });

        // ---- die Kapelle von außen: schräg von vorn, der Glockenturm
        if (Step.wanted("verflucht_kapelle")) {
            steps.add(Step.server(level -> tp(level, stage, chapel(-9.5, 5.0, -6.5), chapel(4.0, 4.2, 6.5))));
            settle(steps, "verflucht_kapelle", 40);
        }
        // ---- drinnen: den Mittelgang entlang, vor dem Pult der Priester mit gefalteten Händen
        if (Step.wanted("verflucht_priester")) {
            steps.add(Step.server(level -> tp(level, stage, chapel(4.5, 2.7, 5.6), chapel(4.5, 2.2, 11.5))));
            settle(steps, "verflucht_priester", 40);
        }
        // ---- er löst einen Fluch: die Hände erhoben, der Fluch fährt als Seelen aus, Licht
        if (Step.wanted("verflucht_segen")) {
            steps.add(Step.server(level -> {
                ArmorStand stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
                if (stand == null) {
                    return;
                }
                Vec3 at = chapel(4.5, 1.0, 9.6);
                stand.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
                stand.setShowArms(true);
                stand.setNoBasePlate(true);
                stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                stand.setItemSlot(EquipmentSlot.MAINHAND, cursed(level, Items.IRON_SWORD, Curse.BLOOD));
                level.addFreshEntity(stand);
                stage.extras.add(stand.getId());
                if (level.getEntity(stage.priest) instanceof PriestEntity priest) {
                    priest.bless(stand);
                }
                tp(level, stage, chapel(7.2, 2.55, 9.3), chapel(4.4, 1.9, 10.7));
            }));
            for (int k = 0; k < 6; k++) {
                steps.add(Step.server(level -> {
                    Vec3 at = chapel(4.5, 1.7, 9.6);
                    level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 2, 0.25, 0.45, 0.25, 0.03);
                    level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.2, at.z, 2, 0.25, 0.35, 0.25, 0.05);
                    level.sendParticles(ParticleTypes.WAX_OFF, at.x, at.y, at.z, 4, 0.45, 0.65, 0.45, 0.0);
                }));
                steps.add(Step.waitTicks(3));
            }
            steps.add(Step.waitTicks(2));
            steps.add(clearHud());
            steps.add(Step.screenshot("verflucht_segen"));
            steps.add(Step.server(level -> discardExtras(level, stage)));
        }
        // ---- die drei Gesichter vor der Kapelle
        if (Step.wanted("verflucht_gesichter")) {
            steps.add(Step.server(level -> trio(level, stage)));
            steps.add(Step.server(level -> tp(level, stage, chapel(4.5, 2.75, -7.8), chapel(4.5, 2.25, -2.6))));
            settle(steps, "verflucht_gesichter", 30);
            steps.add(Step.server(level -> discardExtras(level, stage)));
        }
        // ---- die verfluchte Klinge in der Hand (in der Schnellleiste die Fluchmale), der Priester vor dem Pult
        if (Step.wanted("verflucht_hand")) {
            hand(steps, stage);
        }
        // ---- die Fenster: eine Truhe aus der Gruft, das Inventar, die Runenschmiede
        if (Step.wanted("verflucht_fenster")) {
            windows(steps, stage);
        }
        steps.add(Step.quit());
    }

    private static void hand(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            ServerPlayer player = equip(level, stage);
            Vec3 feet = chapel(4.5, 1.0, 8.4);
            player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), yawTo(feet, chapel(4.5, 1.0, 11.5)), 14.0f, true);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.waitTicks(15));
        steps.add(clearHud());
        steps.add(Step.screenshot("verflucht_hand"));
        // von vorn (dritte Person): der Spieler mit der verfluchten Klinge in der Hand, ein violetter Hauch steigt auf, hinter ihm der
        // Priester am Altar
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            // schräg zur Tür gewandt – so steht der Priester neben ihm im Bild statt hinter ihm
            Vec3 feet = chapel(4.5, 1.0, 8.6);
            player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), yawTo(feet, chapel(1.5, 1.0, 3.0)), -20.0f, true);
        }));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(50));
        steps.add(clearHud());
        steps.add(Step.screenshot("verflucht_dritte"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
    }

    private static void windows(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            ServerPlayer player = equip(level, stage);
            Vec3 feet = Vec3.atBottomCenterOf(C.offset(-6, 0, -19));
            player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), yawTo(feet, Vec3.atCenterOf(CHEST)), 30.0f, true);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        // die Truhe aus der Gruft: Knochen, Kerzen, Gold – und ein verfluchtes Schwert (der Tooltip)
        steps.add(sync(level -> {
            if (level.getBlockEntity(CHEST) instanceof ChestBlockEntity chest) {
                self(level, stage).openMenu(chest);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof ContainerScreen, 100));
        hover(steps, -88 + 8 + 4 * 18 + 8, -84 + 18 + 18 + 8);
        steps.add(clearHud());
        steps.add(Step.screenshot("verflucht_truhe"));
        steps.add(sync(level -> self(level, stage).closeContainer()));
        steps.add(Step.waitTicks(5));
        // das Inventar: die Fluchmale; der Tooltip der Blutzoll-Klinge
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        hover(steps, -88 + 8 + 8, -83 + 142 + 8);
        steps.add(clearHud());
        steps.add(Step.screenshot("verflucht_inventar"));
        // der geläuterte Harnisch
        hover(steps, -88 + 8 + 18 + 8, -83 + 84 + 8);
        steps.add(clearHud());
        steps.add(Step.screenshot("verflucht_gelaeutert"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(5));
        // die Runenschmiede: auf Verfluchtem hält keine Rune
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.openMenu(level.getBlockState(FORGE).getMenuProvider(level, FORGE));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof RuneForgeScreen, 100));
        steps.add(sync(level -> {
            if (self(level, stage).containerMenu instanceof RuneForgeMenu menu) {
                menu.getSlot(RuneForgeMenu.ITEM).set(cursed(level, Items.DIAMOND_SWORD, Curse.DARKNESS));
                menu.getSlot(RuneForgeMenu.RUNE).set(new ItemStack(Runes.stone(Rune.THURISAZ).get(), 2));
                menu.broadcastChanges();
            }
        }));
        hover(steps, -180, -100);
        steps.add(clearHud());
        steps.add(Step.screenshot("verflucht_schmiede"));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            if (player.containerMenu instanceof RuneForgeMenu menu) {
                menu.getSlot(RuneForgeMenu.ITEM).set(ItemStack.EMPTY);
                menu.getSlot(RuneForgeMenu.RUNE).set(ItemStack.EMPTY);
            }
            player.closeContainer();
        }));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.hud(false));
    }

    // =====================================================================================
    // Die Wiese, die Kapelle, die Truhe, die Schmiede
    // =====================================================================================

    private static void build(ServerLevel level) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(C).inflate(28.0), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -24; dx <= 24; dx++) {
            for (int dz = -24; dz <= 24; dz++) {
                for (int dy = -5; dy <= 26; dy++) {
                    pos.set(C.getX() + dx, C.getY() + dy, C.getZ() + dz);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int[] t : new int[][] {{-15, 8}, {14, 9}, {-17, -4}, {16, -6}, {11, -15}, {-4, 17}}) {
            tree(level, C.offset(t[0], 0, t[1]));
        }
        KingdomVillagePiece piece = KingdomVillagePiece.single(VillageStyle.TIMBER, 0, VillageBuilding.CHAPEL, CHAPEL, Rotation.NONE, 11L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(CHAPEL), CHAPEL);
        // die Truhe aus der Gruft
        level.setBlock(CHEST, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(CHEST) instanceof ChestBlockEntity chest) {
            chest.setItem(1, new ItemStack(Items.BONE, 3));
            chest.setItem(4, new ItemStack(Items.CANDLE, 2));
            chest.setItem(7, new ItemStack(Items.GOLD_NUGGET, 5));
            chest.setItem(10, new ItemStack(Items.ROTTEN_FLESH, 2));
            ItemStack sword = cursed(level, Items.IRON_SWORD, Curse.BLOOD);
            sword.setDamageValue(sword.getMaxDamage() / 3);
            chest.setItem(13, sword);
            chest.setItem(16, new ItemStack(ModItems.SILVER_COIN.get(), 2));
            chest.setItem(20, new ItemStack(Items.BOOK));
            chest.setItem(24, new ItemStack(Items.BONE, 2));
        }
        level.setBlock(FORGE, Runes.RUNE_FORGE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Der Priester der Kapelle (eben erschienene Wesen findet man erst nach ein paar Takten): der alte mit dem grauen Bart. */
    private static void find(ServerLevel level, Stage stage) {
        for (PriestEntity priest : level.getEntitiesOfClass(PriestEntity.class, new AABB(CHAPEL).inflate(16.0), Entity::isAlive)) {
            if (!stage.extras.contains(priest.getId())) {
                BlockPos home = priest.home() != null ? priest.home() : priest.blockPosition();
                priest.setup(0, "Anselm", home);
                stage.priest = priest.getId();
            }
        }
    }

    private static void tree(ServerLevel level, BlockPos base) {
        for (int y = 0; y < 5; y++) {
            level.setBlock(base.above(y), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = 3; y <= 6; y++) {
                    double d = Math.sqrt(x * x + z * z + (y - 4.5) * (y - 4.5));
                    BlockPos p = base.offset(x, y, z);
                    if (d < 2.6 && level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true),
                                Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Die drei Gesichter nebeneinander vor der Kapelle. */
    private static void trio(ServerLevel level, Stage stage) {
        String[] names = {"Anselm", "Matthis", "Hildegard"};
        for (int i = 0; i < 3; i++) {
            PriestEntity priest = Cursed.PRIEST.get().create(level, EntitySpawnReason.COMMAND);
            if (priest == null) {
                continue;
            }
            Vec3 at = chapel(3.0 + i * 1.5, 1.0, -2.6);
            float yaw = yawTo(at, chapel(4.5, 1.0, -9.0));
            priest.setup(i, names[i], BlockPos.containing(at));
            priest.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            priest.setYHeadRot(yaw);
            priest.setYBodyRot(yaw);
            priest.setNoAi(true);
            level.addFreshEntity(priest);
            stage.extras.add(priest.getId());
        }
    }

    /** Was der Spieler für die Fenster und die Hand trägt: verfluchte, geläuterte und gewöhnliche Stücke, ein paar Münzen. */
    private static ServerPlayer equip(ServerLevel level, Stage stage) {
        ServerPlayer player = self(level, stage);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().invulnerable = true;
        player.onUpdateAbilities();
        player.removeAllEffects();
        player.getInventory().clearContent();
        var inv = player.getInventory();
        inv.setItem(0, cursed(level, Items.IRON_SWORD, Curse.BLOOD));
        inv.setItem(1, cursed(level, Items.DIAMOND_AXE, Curse.DARKNESS));
        inv.setItem(2, new ItemStack(Items.BREAD, 8));
        inv.setItem(3, new ItemStack(Items.TORCH, 16));
        inv.setItem(4, new ItemStack(ModItems.GOLD_COIN.get(), 3));
        inv.setItem(5, Curses.lift(cursed(level, ModItems.STEEL_SWORD.get(), Curse.HUNGER)));
        inv.setItem(6, new ItemStack(Items.SHIELD));
        inv.setItem(9, cursed(level, Items.IRON_HELMET, Curse.BINDING));
        inv.setItem(10, Curses.lift(cursed(level, Items.DIAMOND_CHESTPLATE, Curse.RESTLESS)));
        inv.setItem(11, cursed(level, Items.IRON_LEGGINGS, Curse.HUNGER));
        inv.setItem(12, cursed(level, Items.CHAINMAIL_BOOTS, Curse.RESTLESS));
        inv.setItem(13, new ItemStack(Items.IRON_SWORD));
        inv.setItem(14, new ItemStack(Items.GOLDEN_APPLE, 2));
        inv.setSelectedSlot(0);
        return player;
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ItemStack cursed(ServerLevel level, Item item, Curse curse) {
        return Curses.curse(new ItemStack(item), curse, level.registryAccess());
    }

    /** Ein Punkt in den Koordinaten der Kapelle (ungedreht; x quer, z vom Turm zum Altar). */
    private static Vec3 chapel(double x, double y, double z) {
        return new Vec3(CHAPEL.getX() + x, CHAPEL.getY() + y, CHAPEL.getZ() + z);
    }

    private static void discardExtras(ServerLevel level, Stage stage) {
        for (int id : stage.extras) {
            if (level.getEntity(id) instanceof Entity e) {
                e.discard();
            }
        }
        stage.extras.clear();
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) (-Math.atan2(to.x - from.x, to.z - from.z) * 180.0 / Math.PI);
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.waitTicks(10));
        steps.add(clearHud());
        steps.add(Step.screenshot(name));
    }

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Die Kamera (Zuschauer) an {@code eye}, Blick auf {@code target}. */
    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = self(level, stage);
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Die Maus auf eine Stelle im Fenster (GUI-Punkte von der Mitte), ein paar Mal, damit es sicher ankommt. */
    private static void hover(Deque<Step> steps, int fromCenterX, int fromCenterY) {
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> {
                double scale = minecraft.getWindow().getGuiScale();
                double x = (minecraft.getWindow().getGuiScaledWidth() / 2.0 + fromCenterX) * scale;
                double y = (minecraft.getWindow().getGuiScaledHeight() / 2.0 + fromCenterY) * scale;
                try {
                    for (String name : new String[] {"xpos", "ypos"}) {
                        java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                        field.setAccessible(true);
                        field.setDouble(minecraft.mouseHandler, name.equals("xpos") ? x : y);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        steps.add(Step.waitTicks(4));
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static Step sync(java.util.function.Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Verflucht: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
