package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.Kobold;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Der Kobold im Bild ({@code kobold}, 3.4.2): ein alter Stollen mit Stützbalken, Gleis und Fackeln – einer holt sich die Fackel vom
 * Balken, einer schlägt Gold aus der Wand, einer trägt eine gestohlene Fackel herbei –, sein Gesicht im Schein der Fackel, die Hacke
 * am Erz, einer, der sich von hinten angeschlichen hat (und erstarrt, als man sich umdreht), wie er mit vollem Sack davonrennt, die
 * Beute, die aus seinem Sack fällt, und in einer finsteren Kammer nur ihre Augen und die gestohlenen Flammen.
 */
final class KoboldShowcase {
    /** Die Mitte des Stollens (der erste freie Block über dem Boden). */
    private static final BlockPos MINE = new BlockPos(16500, 30, -14000);
    /** Die finstere Kammer, ein Stück abseits. */
    private static final BlockPos DARK = MINE.offset(0, 0, 18);
    private static final int REACH = 32;
    /** Das Golderz, an dem einer gräbt. */
    private static final BlockPos GOLD = MINE.offset(2, 1, -3);

    private KoboldShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        final Map<String, UUID> kobolds = new ConcurrentHashMap<>();
    }

    static void kobold(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "gamerule max_block_modifications 2000000", "time set 6000", "weather clear", "difficulty normal", "gamemode spectator",
                "advancement grant @s only minecraft:adventure/root", "advancement grant @s only minecraft:adventure/kill_a_mob",
                "advancement grant @s only kingdomsatwar:adventure/root"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + MINE.getX() + " " + (MINE.getY() + 2) + " " + MINE.getZ() + " 0 0"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Kobold: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (MINE.getX() - REACH) >> 4; cx <= (MINE.getX() + REACH) >> 4; cx++) {
                for (int cz = (MINE.getZ() - REACH) >> 4; cz <= (DARK.getZ() + REACH) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.until(() -> stage.lit, 9000));
        steps.add(Step.waitTicks(40));

        Vec3 m = Vec3.atBottomCenterOf(MINE);
        // (einmal kurz im Überlebensmodus: das Biom ist entdeckt, die Anzeige der Heldenerfahrung verschwindet bis zu den Bildern)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            look(player, m.x - 5.0, m.y, m.z, m.x, m.y + 1.0, m.z);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        steps.add(Step.waitTicks(120));

        // ---- der Stollen: einer holt sich die Fackel vom Balken, einer schlägt Gold aus der Wand, einer trägt eine Fackel herbei
        steps.add(sync(level -> {
            self(level, stage).addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            Kobold a = kobold(level, stage, "a", m.add(-2.0, 0.0, -1.0), 180.0f);
            a.setXRot(-35.0f);
            a.xRotO = -35.0f;
            a.stash(new ItemStack(Items.COAL, 5));
            Kobold b = kobold(level, stage, "b", m.add(2.0, 0.0, -1.55), 180.0f);
            b.setDigging(true);
            b.stash(new ItemStack(Items.RAW_IRON, 6));
            b.stash(new ItemStack(Items.TORCH, 4));
            Kobold c = kobold(level, stage, "c", m.add(0.2, 0.0, 0.1), 100.0f);
            c.stash(new ItemStack(Items.TORCH, 7));
            c.stash(new ItemStack(Items.RAW_COPPER, 5));
            c.stash(new ItemStack(Items.COAL, 4));
            level.destroyBlockProgress(b.getId(), GOLD, 6);
        }));
        steps.add(Step.server(level -> tp(level, stage, m.add(-6.2, 1.45, -0.5), m.add(0.6, 0.75, 0.1))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> with(level, stage, "b", b -> level.broadcastEntityEvent(b, Kobold.EVENT_HIT))));
        steps.add(Step.waitTicks(4));
        steps.add(Step.server(level -> with(level, stage, "a", a -> {
            level.broadcastEntityEvent(a, Kobold.EVENT_SNATCH);
            ShowcaseRunner.freezeAt(level.getGameTime() + 3);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("kobold_stollen"));
        steps.add(Step.thaw());

        // ---- sein Gesicht im Schein der gestohlenen Fackel
        steps.add(sync(level -> with(level, stage, "c", c -> {
            c.setYHeadRot(80.0f);
            c.yHeadRotO = 80.0f;
        })));
        steps.add(Step.server(level -> tp(level, stage, m.add(-1.15, 0.78, 0.45), m.add(0.2, 0.58, 0.1))));
        settle(steps, "kobold_fackel", 30);

        // ---- die Hacke am Erz: er holt aus, das Gold hat schon Risse
        steps.add(Step.server(level -> tp(level, stage, m.add(3.9, 1.15, 0.35), m.add(2.2, 0.75, -2.2))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> with(level, stage, "b", b -> {
            level.broadcastEntityEvent(b, Kobold.EVENT_HIT);
            ShowcaseRunner.freezeAt(level.getGameTime() + 7);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("kobold_erz"));
        steps.add(Step.thaw());

        // ---- ertappt: man dreht sich um, und da steht er, geduckt, die Hände schon ausgestreckt (eigene Sicht)
        steps.add(sync(level -> {
            with(level, stage, "b", b -> level.destroyBlockProgress(b.getId(), GOLD, -1));
            for (String key : List.of("a", "b", "c")) {
                with(level, stage, key, net.minecraft.world.entity.Entity::discard);
            }
            ServerPlayer player = self(level, stage);
            player.removeEffect(MobEffects.NIGHT_VISION);
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
            player.getInventory().setItem(1, new ItemStack(Items.TORCH, 23));
            player.getInventory().setItem(2, new ItemStack(Items.RAW_IRON, 9));
            player.getInventory().setItem(3, new ItemStack(Items.COAL, 14));
            player.getInventory().setItem(4, new ItemStack(Items.BREAD, 6));
            player.getInventory().setSelectedSlot(0);
            look(player, m.x - 6.0, m.y, m.z + 0.4, m.x - 4.4, m.y + 0.45, m.z + 0.3);
            Kobold d = kobold(level, stage, "d", m.add(-4.45, 0.0, 0.3), 90.0f);
            d.setProwling(true);
            d.stash(new ItemStack(Items.TORCH, 9));
            d.stash(new ItemStack(Items.RAW_GOLD, 6));
            d.stash(new ItemStack(Items.COAL, 8));
            d.stash(new ItemStack(Items.RAW_IRON, 3));
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.waitTicks(40));
        steps.add(clearHud());
        steps.add(Step.screenshot("kobold_dieb"));

        // ---- er greift doch zu – und rennt mit vollem Sack davon (die Meldung unten)
        steps.add(sync(level -> with(level, stage, "d", d -> {
            ServerPlayer player = self(level, stage);
            look(player, m.x - 6.0, m.y, m.z + 0.4, m.x + 2.0, m.y + 0.5, m.z + 0.2);
            d.snapTo(m.x - 5.0, m.y, m.z + 0.4, -90.0f, 0.0f);
            d.setYHeadRot(-90.0f);
            d.setYBodyRot(-90.0f);
            d.setProwling(false);
            d.setNoAi(false);
            d.rob(level, player);
            ShowcaseRunner.freezeAt(level.getGameTime() + 16);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("kobold_flucht"));
        steps.add(Step.thaw());

        // ---- erwischt: Alles fällt aus seinem Sack (und die Errungenschaft)
        steps.add(sync(level -> with(level, stage, "d", d -> {
            ServerPlayer player = self(level, stage);
            d.setNoAi(true);
            d.snapTo(m.x - 3.6, m.y, m.z + 0.3, 90.0f, 0.0f);
            look(player, m.x - 6.0, m.y, m.z + 0.4, m.x - 3.4, m.y, m.z + 0.3);
            d.hurtServer(level, level.damageSources().playerAttack(player), 100.0f);
        })));
        steps.add(Step.waitTicks(36));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 2)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("kobold_beute"));
        steps.add(Step.thaw());
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));

        // ---- in der finsteren Kammer: nur ihre Augen und die gestohlenen Flammen
        Vec3 k = Vec3.atBottomCenterOf(DARK);
        steps.add(sync(level -> {
            tidy(level);
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SPECTATOR);
            player.removeEffect(MobEffects.NIGHT_VISION);
            Kobold e = kobold(level, stage, "e", k.add(-1.6, 0.0, 1.4), 160.0f);
            e.stash(new ItemStack(Items.SOUL_TORCH, 3));
            Kobold f = kobold(level, stage, "f", k.add(0.2, 0.0, 2.3), 180.0f);
            f.stash(new ItemStack(Items.TORCH, 6));
            f.stash(new ItemStack(Items.RAW_GOLD, 12));
            f.stash(new ItemStack(Items.COAL, 9));
            Kobold g = kobold(level, stage, "g", k.add(1.9, 0.0, 1.1), 205.0f);
            g.stash(new ItemStack(Items.COPPER_TORCH, 4));
            g.setProwling(true);
        }));
        steps.add(Step.once(minecraft -> minecraft.options.gamma().set(0.0)));
        steps.add(Step.server(level -> tp(level, stage, k.add(0.0, 1.05, -2.6), k.add(0.1, 0.55, 1.6))));
        settle(steps, "kobold_dunkel", 60);
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Kobolde
    // =====================================================================================

    /** Ein Kobold für das Bild (ohne eigenen Willen – die Bilder stellen ihn), nach {@code yaw} gewandt. */
    private static Kobold kobold(ServerLevel level, Stage stage, String key, Vec3 at, float yaw) {
        Kobold kobold = Legends.KOBOLD.get().create(level, EntitySpawnReason.COMMAND);
        kobold.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        kobold.setYHeadRot(yaw);
        kobold.setYBodyRot(yaw);
        kobold.yHeadRotO = yaw;
        kobold.yBodyRotO = yaw;
        kobold.setNoAi(true);
        kobold.setPersistenceRequired();
        level.addFreshEntity(kobold);
        stage.kobolds.put(key, kobold.getUUID());
        return kobold;
    }

    /** Tut etwas mit dem Kobold {@code key}. */
    private static void with(ServerLevel level, Stage stage, String key, Consumer<Kobold> action) {
        UUID id = stage.kobolds.get(key);
        if (id != null && level.getEntity(id) instanceof Kobold kobold && kobold.isAlive()) {
            action.accept(kobold);
            return;
        }
        KingdomsAtWar.LOGGER.warn("[Showcase] Kobold: kein Kobold {}", key);
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    private static void tidy(ServerLevel level) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(MINE).inflate(REACH, 20.0, REACH))) {
            item.discard();
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3420L);
        mine(level, random);
        dark(level, random);
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                "fillbiome %d %d %d %d %d %d minecraft:dripstone_caves", MINE.getX() - 20, MINE.getY() - 8, MINE.getZ() - 14,
                MINE.getX() + 20, MINE.getY() + 12, DARK.getZ() + 12));
    }

    /** Fels mit Andesit-, Tuff- und Tiefenschieferadern. */
    private static BlockState rock(RandomSource random) {
        int r = random.nextInt(22);
        return (r < 12 ? Blocks.STONE : r < 15 ? Blocks.ANDESITE : r < 18 ? Blocks.TUFF : r < 20 ? Blocks.COBBLESTONE : Blocks.DEEPSLATE)
                .defaultBlockState();
    }

    /**
     * Ein alter Stollen (29 lang, 5 breit, 4 hoch): alle fünf Blöcke ein Türstock aus Fichtenholz, an manchen eine Fackel, in der
     * Mitte ein Gleis; in den Wänden Erz – Kohle, Eisen, Kupfer, Gold, Redstone, Lapis und ein Diamant.
     */
    private static void mine(ServerLevel level, RandomSource random) {
        BlockPos c = MINE;
        for (int dx = -17; dx <= 17; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                for (int dy = -3; dy <= 8; dy++) {
                    boolean inside = Math.abs(dx) <= 14 && Math.abs(dz) <= 2 && dy >= 0 && dy <= 3;
                    level.setBlock(c.offset(dx, dy, dz), inside ? Blocks.AIR.defaultBlockState() : rock(random), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int r = random.nextInt(10);
                BlockState floor = (r < 5 ? Blocks.STONE : r < 7 ? Blocks.GRAVEL : r < 9 ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT).defaultBlockState();
                level.setBlock(c.offset(dx, -1, dz), floor, Block.UPDATE_CLIENTS);
            }
            level.setBlock(c.offset(dx, 0, 0), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST),
                    Block.UPDATE_CLIENTS);
        }
        // die Türstöcke: zwei Stempel und eine Kappe
        for (int dx = -12; dx <= 13; dx += 5) {
            for (int dy = 0; dy <= 2; dy++) {
                level.setBlock(c.offset(dx, dy, -2), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(c.offset(dx, dy, 2), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(c.offset(dx, 3, dz), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), Block.UPDATE_CLIENTS);
            }
        }
        // Fackeln an den Stempeln (abwechselnd links und rechts)
        boolean north = true;
        for (int dx = -12; dx <= 13; dx += 5) {
            if (north) {
                level.setBlock(c.offset(dx, 2, -1), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH),
                        Block.UPDATE_CLIENTS);
            } else {
                level.setBlock(c.offset(dx, 2, 1), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.NORTH),
                        Block.UPDATE_CLIENTS);
            }
            north = !north;
        }
        // Erz in den Wänden (und eine Laterne am Ende)
        BlockState[] ores = {Blocks.COAL_ORE.defaultBlockState(), Blocks.IRON_ORE.defaultBlockState(), Blocks.COPPER_ORE.defaultBlockState(),
                Blocks.REDSTONE_ORE.defaultBlockState(), Blocks.LAPIS_ORE.defaultBlockState(), Blocks.COAL_ORE.defaultBlockState()};
        for (int k = 0; k < 26; k++) {
            int dx = -14 + random.nextInt(29);
            int dy = random.nextInt(4);
            int dz = random.nextBoolean() ? -3 : 3;
            level.setBlock(c.offset(dx, dy, dz), ores[random.nextInt(ores.length)], Block.UPDATE_CLIENTS);
        }
        level.setBlock(GOLD, Blocks.GOLD_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(3, 0, -3), Blocks.GOLD_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(9, 1, 3), Blocks.DIAMOND_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-1, 2, -3), Blocks.IRON_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(14, 3, 0), Blocks.IRON_CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(14, 2, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_CLIENTS);
        // Spinnweben in den Winkeln
        for (int k = 0; k < 10; k++) {
            int dx = -14 + random.nextInt(29);
            int dz = random.nextBoolean() ? -2 : 2;
            if (level.getBlockState(c.offset(dx, 3, dz)).isAir()) {
                level.setBlock(c.offset(dx, 3, dz), Blocks.COBWEB.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Eine finstere Kammer ohne Licht; nur ein paar Flecken Leuchtflechte schimmern am Boden. */
    private static void dark(ServerLevel level, RandomSource random) {
        BlockPos c = DARK;
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                for (int dy = -3; dy <= 7; dy++) {
                    boolean inside = Math.abs(dx) <= 6 && Math.abs(dz) <= 4 && dy >= 0 && dy <= 3 + (Math.abs(dx) < 3 ? 1 : 0);
                    level.setBlock(c.offset(dx, dy, dz), inside ? Blocks.AIR.defaultBlockState() : rock(random), Block.UPDATE_CLIENTS);
                }
            }
        }
        BlockState lichen = Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        for (int[] at : new int[][] {{-5, 3}, {-4, 4}, {5, 2}, {4, 4}, {-1, 4}}) {
            level.setBlock(c.offset(at[0], 0, at[1]), lichen, Block.UPDATE_CLIENTS);
        }
    }

    // =====================================================================================
    // Kamera
    // =====================================================================================

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = self(level, stage);
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f",
                player.getScoreboardName(), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
    private static Step sync(Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Kobold: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }
}
