package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.town.TradeScreen;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.fletching.ArrowKind;
import io.github.sirschrolli.kingdomsatwar.fletching.CraftedArrowEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fletching;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des Pfeilmachers ({@code pfeilmacher}, seit 3.7.5): seine Werkstatt im Dorf (die vier Pfeile in Rahmen an der Wand, der
 * Bognertisch), sein Laden mit den neuen Pfeilen, die vier im Fenster mit ihrem Hinweis, der gespannte Bogen aus eigener Sicht; dann auf
 * dem Schießplatz der Stahlbolzen im Flug, der Silberpfeil, der einen Werwolf in der Nacht silbern aufleuchten lässt, der Bandit, der nach
 * den Widerhaken blutet, der Brandpfeil im Flug und die drei Banditen, die er in Brand setzt, und ein Lagerfeuer, das ein Brandpfeil in der
 * Dämmerung entzündet.
 */
final class FletchingShowcase {
    /** Der zwölfte Tag – mitten im Sommer (das Gras grün). */
    private static final long DAY = 12L * 24000L;

    private FletchingShowcase() {}

    private static final class Stage {
        volatile Vec3 base;
        volatile int fletcher = -1;
        volatile long hitAt;
    }

    static void fletching(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            minecraft.options.chunkSectionFadeInTime().set(0.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set " + (DAY + 3000), "gamerule advance_time false", "gamerule advance_weather false",
                "weather clear", "gamerule spawn_mobs false", "gamerule spawn_monsters false", "gamerule max_block_modifications 4000000",
                "difficulty easy", "gamemode creative", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(sync(level -> build(level, stage)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));

        // ---- 1: die Werkstatt des Pfeilmachers – die vier Pfeile in Rahmen an der Wand, der Bognertisch, der Meister
        steps.add(sync(level -> look(level, at(stage, -3.3, 1.55, 2.3), at(stage, -3.6, 1.5, -2.5))));
        settle(steps, "pfeile_werkstatt", 30);

        // ---- 2: sein Laden: die neuen Pfeile (die Maus auf dem Silberpfeil)
        steps.add(sync(level -> {
            if (level.getEntity(stage.fletcher) instanceof VillagerEntity fletcher) {
                Trading.open(player(level), fletcher);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TradeScreen, 100));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TradeScreen trade) {
                for (int k = 0; k < 5; k++) {
                    trade.mouseScrolled(0.0, 0.0, 0.0, -1.0);
                }
            }
        }));
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -53, -51 + 20 * 3)));
        }
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("pfeile_handel"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));

        // ---- 3: die vier im Fenster, mit ihrem Hinweis (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            var inv = player.getInventory();
            inv.clearContent();
            inv.setItem(0, new ItemStack(Fletching.STEEL_ARROW.get(), 24));
            inv.setItem(1, new ItemStack(Fletching.SILVER_ARROW.get(), 16));
            inv.setItem(2, new ItemStack(Fletching.BARBED_ARROW.get(), 20));
            inv.setItem(3, new ItemStack(Fletching.FIRE_ARROW.get(), 12));
            inv.setItem(4, new ItemStack(Items.BOW));
            inv.setItem(5, new ItemStack(Items.CROSSBOW));
            inv.setItem(6, new ItemStack(Items.ARROW, 32));
            inv.setItem(7, new ItemStack(Items.BREAD, 6));
            inv.setSelectedSlot(4);
        }));
        // (bis die Meldung „Pfeilmacher“ und die Anzeige des Heldenwegs verschwunden sind)
        steps.add(Step.waitTicks(100));
        steps.add(clearHud());
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        String[] tips = {"pfeile_fenster_stahl", "pfeile_fenster_silber", "pfeile_fenster_widerhaken", "pfeile_fenster_brand"};
        for (int i = 0; i < tips.length; i++) {
            int slot = i;
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 * slot + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(tips[i]));
        }
        steps.add(Step.screen(minecraft -> null));

        // ---- 4: der gespannte Bogen aus eigener Sicht, auf die Zielscheibe (unten die Pfeile)
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            look(level, at(stage, 2.0, 1.62, 4.0), at(stage, 2.0, 1.55, 14.0));
        }));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.player.getInventory().setSelectedSlot(4);
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.screenshot("pfeile_bogen"));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = true;
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            clear(level, stage);
        }));

        // ---- 5: der Stahlbolzen im Flug, von der Seite
        steps.add(Step.server(any -> any.getServer().tickRateManager().setFrozen(true)));
        steps.add(Step.frozen());
        steps.add(sync(level -> {
            Vec3 at = at(stage, 2.0, 1.55, 9.2);
            pose(level, ArrowKind.STEEL, at, new Vec3(0.0, 0.02, 3.0));
            look(level, at.add(1.0, 0.16, -0.3), at.add(0.0, 0.0, 0.1));
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("pfeile_stahl"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(10));
        steps.add(sync(level -> clear(level, stage)));

        // ---- 6: in der Nacht – der Silberpfeil trifft einen Werwolf, er leuchtet silbern auf
        steps.add(Step.command("time set " + (DAY + 18000)));
        steps.add(sync(level -> {
            Mob wolf = stand(level, ModEntities.WEREWOLF.get(), at(stage, 2.0, 0.0, 11.5), 180.0f);
            wolf.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
            wolf.setHealth(200.0f);
            look(level, at(stage, -0.6, 2.0, 7.6), at(stage, 2.0, 1.3, 11.5));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(400));
        steps.add(sync(level -> {
            fly(level, ArrowKind.SILVER, at(stage, 2.0, 1.4, 7.0), new Vec3(0.0, 0.0, 2.0));
            // (erst wenn das Rot des Treffers verblasst ist – der Zuschauer hinkt ein, zwei Takte hinterher)
            ShowcaseRunner.freezeAt(level.getGameTime() + 22);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("pfeile_silber"));
        steps.add(Step.thaw());
        steps.add(sync(level -> clear(level, stage)));

        // ---- 7: am Tag – der Bandit blutet nach den Widerhaken
        steps.add(Step.command("time set " + (DAY + 5000)));
        steps.add(sync(level -> {
            Mob bandit = stand(level, ModEntities.BANDIT.get(), at(stage, 2.0, 0.0, 11.5), 180.0f);
            bandit.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
            bandit.setHealth(200.0f);
            look(level, at(stage, 0.3, 2.0, 8.6), at(stage, 2.0, 1.2, 11.5));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(sync(level -> {
            fly(level, ArrowKind.BARBED, at(stage, 2.0, 1.3, 8.0), new Vec3(0.0, 0.0, 2.0));
            // (die ersten Tropfen fallen gut eine Sekunde nach dem Treffer; das Rot des Treffers ist dann verblasst)
            ShowcaseRunner.freezeAt(level.getGameTime() + 29);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("pfeile_blutung"));
        steps.add(Step.thaw());
        steps.add(sync(level -> clear(level, stage)));

        // ---- 8: der Brandpfeil im Flug auf drei Banditen …
        Mob[] bandits = new Mob[3];
        steps.add(sync(level -> {
            for (int i = 0; i < 3; i++) {
                bandits[i] = stand(level, ModEntities.BANDIT.get(), at(stage, 1.0 + i, 0.0, 12.0 + (i == 1 ? 0.4 : 0.0)), 180.0f + (i - 1) * 25.0f);
                bandits[i].getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
                bandits[i].setHealth(200.0f);
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(any -> any.getServer().tickRateManager().setFrozen(true)));
        steps.add(Step.frozen());
        steps.add(sync(level -> {
            Vec3 at = at(stage, 2.0, 1.45, 8.6);
            CraftedArrowEntity arrow = pose(level, ArrowKind.FIRE, at, new Vec3(0.0, 0.0, 2.0));
            arrow.setSharedFlagOnFire(true);
            look(level, at.add(-1.9, 0.35, -1.2), at.add(0.0, 0.0, 0.6));
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("pfeile_brand"));
        // ---- 9: … der Brandsatz flammt auf: alle drei brennen
        steps.add(sync(level -> {
            look(level, at(stage, -0.8, 2.1, 7.2), at(stage, 2.0, 1.1, 12.0));
            stage.hitAt = level.getGameTime();
            ShowcaseRunner.freezeAt(level.getGameTime() + 16);
        }));
        steps.add(Step.thaw());
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("pfeile_feuer"));
        steps.add(Step.thaw());
        steps.add(sync(level -> {
            for (Mob bandit : bandits) {
                if (bandit != null) {
                    bandit.discard();
                }
            }
            clear(level, stage);
        }));

        // ---- 10: in der Dämmerung entzündet ein Brandpfeil ein Lagerfeuer
        steps.add(Step.command("time set " + (DAY + 12900)));
        steps.add(sync(level -> {
            BlockPos fire = BlockPos.containing(at(stage, 6.0, 0.0, 8.0));
            level.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
            look(level, at(stage, 8.3, 1.5, 5.6), at(stage, 6.0, 0.55, 8.0));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(sync(level -> {
            Vec3 from = at(stage, 5.2, 2.8, 6.4);
            Vec3 to = at(stage, 6.0, 0.35, 8.0);
            fly(level, ArrowKind.FIRE, from, to.subtract(from).normalize().scale(1.6));
        }));
        steps.add(Step.waitTicks(36));
        steps.add(clearHud());
        steps.add(Step.screenshot("pfeile_lagerfeuer"));
        steps.add(Step.command("time set " + (DAY + 3000)));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Der Platz
    // =====================================================================================

    private static Vec3 at(Stage stage, double dx, double dy, double dz) {
        return stage.base.add(dx, dy, dz);
    }

    /**
     * Der Platz: Rasen; links hinten die offene Werkstatt des Pfeilmachers (Fachwerk aus Fichte, ein Dach aus Stufen, an der Rückwand die
     * vier Pfeile in Rahmen, der Bognertisch, ein Fass, Heu, eine Laterne), davor der Meister; vorn der Schießplatz mit drei Zielscheiben
     * auf Strohballen vor einer Bretterwand, Zäune an den Seiten.
     */
    private static void build(ServerLevel level, Stage stage) {
        ServerPlayer player = player(level);
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
        for (Entity old : level.getEntitiesOfClass(Entity.class, new AABB(at).inflate(48.0), e -> !(e instanceof Player))) {
            old.discard();
        }
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        // (weit genug, dass am Horizont kein Sand der flachen Welt mehr zu sehen ist)
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-60, -1, -50), at.offset(60, -1, 80))) {
            level.setBlock(pos, grass, Block.UPDATE_CLIENTS);
        }
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-20, 0, -14), at.offset(20, 10, 30))) {
            level.setBlock(pos, air, Block.UPDATE_CLIENTS);
        }
        // das Biom: Wald (für das satte Grün des Grases)
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        level.getServer().getCommands().performPrefixedCommand(source, String.format(java.util.Locale.ROOT,
                "fillbiome %d %d %d %d %d %d minecraft:forest", at.getX() - 60, at.getY() - 4, at.getZ() - 50, at.getX() + 60, at.getY() + 12,
                at.getZ() + 80));
        workshop(level, at.offset(-6, 0, -4));
        // der Schießplatz: drei Zielscheiben auf Strohballen, dahinter eine Bretterwand, Zäune an den Seiten
        for (int x = -4; x <= 9; x++) {
            for (int y = 0; y <= 3; y++) {
                level.setBlock(at.offset(x, y, 16), (y == 3 ? Blocks.SPRUCE_SLAB : Blocks.SPRUCE_PLANKS).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(at.offset(x, 0, 17), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x : new int[] {-2, 2, 6}) {
            level.setBlock(at.offset(x, 0, 14), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(at.offset(x, 1, 14), Blocks.TARGET.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int z = 3; z <= 15; z++) {
            level.setBlock(at.offset(-5, 0, z), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(at.offset(10, 0, z), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        }
        // zwei Laternen auf Pfosten am Platz (für die Nacht)
        for (int x : new int[] {-2, 5}) {
            level.setBlock(at.offset(x, 0, 11), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(at.offset(x, 1, 11), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        }
        player.getInventory().clearContent();
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        stage.base = Vec3.atBottomCenterOf(at);
        // der Pfeilmacher in seiner Werkstatt
        VillagerEntity fletcher = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
        if (fletcher != null) {
            Vec3 spot = Vec3.atBottomCenterOf(at.offset(-3, 0, -2));
            fletcher.setup(VillageProfession.FLETCHER, 1, "Wendelin", at, "Eschenbach", null, at.offset(-4, 0, -2), 4711L);
            fletcher.snapTo(spot.x, spot.y, spot.z, 20.0f, 0.0f);
            fletcher.setYHeadRot(20.0f);
            fletcher.setYBodyRot(20.0f);
            fletcher.setNoAi(true);
            fletcher.setPersistenceRequired();
            level.addFreshEntity(fletcher);
            stage.fletcher = fletcher.getId();
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Pfeilmacher bei {}", at);
    }

    /**
     * Die Werkstatt ({@code origin} ist die Ecke vorn links): sechs breit, drei tief, vorn offen; Rückwand und Seiten aus Brettern zwischen
     * Pfosten, ein Dach aus Stufen; an der Rückwand die vier Pfeile in Rahmen, davor der Bognertisch, ein Fass und Heu, eine Laterne.
     */
    private static void workshop(ServerLevel level, BlockPos origin) {
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState beam = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int x = 0; x <= 5; x++) {
            for (int z = 0; z <= 3; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int y = 0; y <= 2; y++) {
            for (int x = 0; x <= 5; x++) {
                boolean corner = x == 0 || x == 5;
                level.setBlock(origin.offset(x, y, 0), corner ? post : planks, Block.UPDATE_CLIENTS);
            }
            for (int z = 1; z <= 3; z++) {
                for (int x : new int[] {0, 5}) {
                    level.setBlock(origin.offset(x, y, z), z == 3 ? post : planks, Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int x = 0; x <= 5; x++) {
            level.setBlock(origin.offset(x, 3, 3), beam, Block.UPDATE_CLIENTS);
            level.setBlock(origin.offset(x, 3, 0), beam, Block.UPDATE_CLIENTS);
        }
        BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        for (int x = -1; x <= 6; x++) {
            for (int z = -1; z <= 4; z++) {
                if (level.getBlockState(origin.offset(x, 3, z)).isAir()) {
                    level.setBlock(origin.offset(x, 3, z), slab, Block.UPDATE_CLIENTS);
                }
            }
        }
        level.setBlock(origin.offset(2, 0, 2), Blocks.FLETCHING_TABLE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(4, 0, 1), Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING,
                Direction.UP), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(1, 0, 1), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(1, 1, 1), Blocks.TARGET.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(1, 2, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_CLIENTS);
        // die vier Pfeile in Rahmen an der Rückwand
        int x = 1;
        for (var arrow : Fletching.arrows()) {
            ItemFrame frame = new ItemFrame(level, origin.offset(x++, 2, 1), Direction.SOUTH);
            frame.setItem(new ItemStack(arrow.get()), false);
            level.addFreshEntity(frame);
        }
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

    /** Ein Wesen ohne eigenen Willen bei {@code at}, mit Blick in Richtung {@code yaw}. */
    private static <T extends Mob> T stand(ServerLevel level, EntityType<T> type, Vec3 at, float yaw) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    /** Ein Pfeil, der von {@code from} mit {@code velocity} geradeaus fliegt (ohne zu fallen). */
    private static CraftedArrowEntity fly(ServerLevel level, ArrowKind kind, Vec3 from, Vec3 velocity) {
        CraftedArrowEntity arrow = new CraftedArrowEntity(level, from.x, from.y, from.z, new ItemStack(kind.item()), null, kind);
        arrow.shoot(velocity.x, velocity.y, velocity.z, (float) velocity.length(), 0.0f);
        arrow.setNoGravity(true);
        arrow.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
        level.addFreshEntity(arrow);
        return arrow;
    }

    /** Ein Pfeil, der (bei angehaltener Welt) genau bei {@code at} hängt – mit Flugrichtung und Tempo. */
    private static CraftedArrowEntity pose(ServerLevel level, ArrowKind kind, Vec3 at, Vec3 velocity) {
        CraftedArrowEntity arrow = fly(level, kind, at, velocity);
        arrow.yRotO = arrow.getYRot();
        arrow.xRotO = arrow.getXRot();
        return arrow;
    }

    /** Pfeile und Wesen vom Schießplatz räumen (der Meister und die Rahmen bleiben). */
    private static void clear(ServerLevel level, Stage stage) {
        Vec3 base = stage.base;
        AABB range = new AABB(base.add(-6.0, -1.0, 3.0), base.add(11.0, 6.0, 18.0));
        for (Entity e : level.getEntitiesOfClass(Entity.class, range, e -> !(e instanceof Player) && !(e instanceof ItemFrame))) {
            e.discard();
        }
        for (CraftedArrowEntity arrow : level.getEntitiesOfClass(CraftedArrowEntity.class, new AABB(base, base).inflate(30.0))) {
            arrow.discard();
        }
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Pfeilmacher: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
