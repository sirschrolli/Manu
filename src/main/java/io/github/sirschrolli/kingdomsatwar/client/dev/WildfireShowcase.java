package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Wildfire;
import io.github.sirschrolli.kingdomsatwar.wildfire.ForestFires;
import io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code waldbrand}, seit 3.7.4): ein Sommerwald (Eichen, Birken, Fichten, Unterholz) mit einer Wiese davor und einer Hütte
 * am Waldrand, ringsum Hügel. Morgens die Warnung im Gespräch; am Nachmittag fährt ein Blitz in eine Eiche; von fern steigt über dem Wald
 * eine Rauchsäule auf; das Feuer frisst sich durch die Kronen, nachts glüht der Wald; neben der Hütte brennen die Bäume, die Hütte
 * bleibt; man löscht mit dem Wassereimer (aus eigener Sicht); danach stehen verkohlte Stämme auf Brandboden, und bald blüht das
 * Weidenröschen (mit einem Strauß in der Hand).
 */
final class WildfireShowcase {
    private static final int X = -38_600;
    private static final int Z = 31_900;
    private static final int BASE_Y = 100;
    private static final int REACH = 92;
    /** Der zwölfte Tag – mitten im Sommer (die Farben ganz sommerlich). */
    private static final long DAY = 12L * 24000L;
    /** Die Eiche, in die der Blitz fährt (vorn am Waldrand), und die Hütte am Ostrand. */
    private static final int[] STRIKE = {2, 8};
    private static final int[] HUT = {27, 2};
    /** Die Nummer des Blitzes, der für die Bilder stehen bleibt (nur beim Zuschauer, nie auf dem Server). */
    private static final int STILL_BOLT = -77_001;

    private WildfireShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile BlockPos struck;
    }

    /** Ein Blitz nur fürs Bild: Er steht, bis man ihn fortnimmt (ein echter steht nur ein, zwei Takte – zu kurz für ein Bild). */
    private static final class StillBolt extends LightningBolt {
        StillBolt(Level level) {
            super(EntityTypes.LIGHTNING_BOLT, level);
            setSilent(true);
        }

        @Override
        public void tick() {
            level().setSkyFlashTime(2);
        }
    }

    static void wildfire(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            // (frisch gebaute Abschnitte nicht erst einblenden – sonst schweben ferne Hügelkämme halb durchsichtig im Himmel)
            minecraft.options.chunkSectionFadeInTime().set(0.0);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "gamerule advance_time false",
                "gamerule advance_weather false", "gamerule max_block_modifications 4000000", "difficulty peaceful", "time set " + (DAY + 1500),
                "weather clear", "gamemode spectator", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (X + 2000) + " " + (BASE_Y + 20) + " " + Z + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.command("tp @s " + X + " " + (BASE_Y + 30) + " " + (Z + 60) + " 180 10"));
        steps.add(Step.waitForChunks(1600));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Waldbrand: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (X - REACH) >> 4; cx <= (X + REACH) >> 4; cx++) {
                for (int cz = (Z - REACH) >> 4; cz <= (Z + REACH) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 12000));
        steps.add(Step.waitTicks(40));

        // ---- morgens: der Wald im Sommer, im Gespräch die Warnung vor dem Hitzegewitter
        if (Step.wanted("waldbrand_hitze")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(-6.0, 6.5, 34.0), at(4.0, 5.0, 0.0))));
            steps.add(Step.waitTicks(40));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.once(minecraft -> {
                minecraft.gui.hud.getChat().clearMessages(false);
                minecraft.options.chatVisibility().set(ChatVisiblity.FULL);
            }));
            steps.add(Step.hud(true));
            // (erst muss der Server wissen, dass das Gespräch wieder zu sehen ist)
            steps.add(Step.waitTicks(8));
            steps.add(sync(ForestFires::warn));
            steps.add(Step.waitTicks(20));
            steps.add(clearToasts());
            steps.add(Step.screenshot("waldbrand_hitze"));
            steps.add(Step.hud(false));
        }

        // ---- am Nachmittag: der Blitz fährt in die Eiche vorn am Waldrand (über der Schnellleiste die Meldung, das Gespräch aus)
        steps.add(Step.command("time set " + (DAY + 8200)));
        steps.add(Step.server(level -> lookAt(level, stage, at(-7.0, 2.5, 30.0), at(STRIKE[0], 12.0, STRIKE[1]))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            minecraft.options.broadcastOptions();
        }));
        steps.add(Step.waitTicks(8));
        steps.add(clearHud());
        steps.add(sync(level -> {
            stage.struck = crown(level, STRIKE);
            ForestFires.strikeAt(level, stage.struck);
        }));
        if (Step.wanted("waldbrand_blitz")) {
            // (der echte Blitz ist fort, ehe ein Bild entsteht – an seiner Stelle steht einer, bis die Bilder gemacht sind; drei Formen,
            // die schönste kommt auf die Tafel)
            StillBolt[] bolt = new StillBolt[1];
            steps.add(Step.once(minecraft -> {
                bolt[0] = new StillBolt(minecraft.level);
                bolt[0].setId(STILL_BOLT);
                bolt[0].snapTo(Vec3.atBottomCenterOf(stage.struck.above()));
                minecraft.level.addEntity(bolt[0]);
            }));
            long[] seeds = {0x5EEDL, 0xB017L, 0xF1A5L};
            String[] shots = {"waldbrand_blitz", "waldbrand_blitz2", "waldbrand_blitz3"};
            for (int k = 0; k < shots.length; k++) {
                long seed = seeds[k];
                steps.add(Step.once(minecraft -> bolt[0].seed = seed));
                steps.add(Step.waitTicks(1));
                steps.add(clearToasts());
                steps.add(Step.screenshot(shots[k]));
            }
            steps.add(Step.once(minecraft -> minecraft.level.removeEntity(STILL_BOLT, Entity.RemovalReason.DISCARDED)));
        }
        steps.add(Step.waitTicks(20));
        steps.add(Step.hud(false));

        // ---- von fern: während sich das Feuer ausbreitet, steigt über dem Wald die Rauchsäule auf
        steps.add(Step.server(level -> lookAt(level, stage, at(-20.0, surface(-20, 50) + 7.0, 50.0), at(2.0, 16.0, 2.0))));
        for (int k = 0; k < 13; k++) {
            steps.add(sync(level -> simulate(level, 2)));
            steps.add(Step.waitTicks(20));
        }
        if (Step.wanted("waldbrand_rauch")) {
            settle(steps, "waldbrand_rauch", 10);
        }

        // ---- das Feuer frisst sich durch die Kronen
        steps.add(sync(level -> simulate(level, 10)));
        steps.add(Step.waitTicks(30));
        if (Step.wanted("waldbrand_feuer")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(-7.0, 4.0, 25.0), at(3.0, 6.0, 6.0))));
            settle(steps, "waldbrand_feuer", 30);
        }

        // ---- in der Dämmerung: der Wald glüht (der Blick dorthin, wo es gerade brennt)
        steps.add(sync(level -> simulate(level, 4)));
        if (Step.wanted("waldbrand_nacht")) {
            steps.add(Step.command("time set " + (DAY + 13700)));
            steps.add(Step.server(level -> {
                Vec3 fire = fireCenter(level);
                Vec3 eye = new Vec3(fire.x + 7.0, BASE_Y + 3.5, Math.max(fire.z + 20.0, Z + 18.5));
                lookAt(level, stage, eye, new Vec3(fire.x, BASE_Y + 5.0, fire.z));
            }));
            settle(steps, "waldbrand_nacht", 40);
            steps.add(Step.command("time set " + (DAY + 8800)));
        }

        // ---- an der Hütte: ringsum brennen die Bäume, die Hütte bleibt verschont
        steps.add(sync(level -> {
            // (die nächsten Wipfel westlich und nördlich der Hütte – nah daran wächst keiner, der brennen dürfte)
            for (int[] near : new int[][] {{HUT[0] - 8, HUT[1] - 3}, {HUT[0] + 1, HUT[1] - 10}}) {
                BlockPos top = ForestFires.nearestCrown(level, c().offset(near[0], 0, near[1]));
                if (top != null) {
                    ForestFires.strikeAt(level, top);
                }
            }
            simulate(level, 30);
        }));
        if (Step.wanted("waldbrand_huette")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(HUT[0] + 5.0, 3.0, HUT[1] + 15.0), at(HUT[0] - 2.0, 3.5, HUT[1] - 2.0))));
            settle(steps, "waldbrand_huette", 30);
        }

        // ---- löschen: mit dem Wassereimer in der Hand vor brennendem Unterholz (aus eigener Sicht, die Brandwache)
        if (Step.wanted("waldbrand_loeschen")) {
            steps.add(sync(level -> {
                // vor ihm brennt das Gras der Wiese
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = 11; dz <= 14; dz++) {
                        BlockPos p = c().offset(dx, 0, dz);
                        if (level.getBlockState(p).isAir() || level.getBlockState(p).is(Blocks.SHORT_GRASS)) {
                            level.setBlock(p, Wildfire.WILDFIRE.get().defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
                ServerPlayer player = equip(level, stage, new ItemStack(Items.WATER_BUCKET));
                Vec3 feet = Vec3.atBottomCenterOf(c().offset(0, 0, 20));
                player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), 180.0f, 20.0f, true);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.player.getInventory().setSelectedSlot(0);
                ShowcaseRunner.hideHand = false;
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
                minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                minecraft.options.broadcastOptions();
            }));
            // (bis die Anzeige des Heldenwegs wieder verschwunden ist – das neue Biom bringt ihm Erfahrung, sobald er kein Zuschauer mehr
            // ist)
            steps.add(Step.waitTicks(110));
            steps.add(clearHud());
            steps.add(Step.screenshot("waldbrand_loeschen"));
            steps.add(Step.once(minecraft -> {
                ShowcaseRunner.hideHand = true;
                minecraft.options.guiScale().set(0);
                minecraft.resizeGui();
            }));
            steps.add(Step.hud(false));
            steps.add(sync(level -> {
                ServerPlayer player = self(level, stage);
                player.getInventory().clearContent();
                player.setGameMode(GameType.SPECTATOR);
            }));
        }

        // ---- danach: verkohlte Stämme auf Brandboden (das Feuer brennt aus)
        steps.add(sync(level -> {
            simulate(level, 700);
            for (long packed : ForestFires.active()) {
                BlockPos p = BlockPos.of(packed);
                if (level.getBlockState(p).is(Wildfire.WILDFIRE.get())) {
                    ForestFires.scorch(level, p.below());
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }));
        steps.add(Step.command("time set " + (DAY + 24000 + 3000)));
        // (am nächsten Morgen hängt kein Rauch mehr in der Luft)
        steps.add(Step.once(minecraft -> minecraft.particleEngine.clearParticles()));
        if (Step.wanted("waldbrand_danach")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(-9.0, 4.5, 27.0), at(4.0, 4.0, 2.0))));
            settle(steps, "waldbrand_danach", 40);
        }

        // ---- bald darauf: das Weidenröschen blüht auf dem Brandboden (schnelle Zufallstakte), ein Strauß in der Hand
        if (Step.wanted("waldbrand_bluete")) {
            // (die schnellen Zufallstakte in der Nacht: Weidenröschen und Gras kommen, Setzlinge keimen – wachsen im Dunkeln aber nicht
            // gleich zu Bäumen heran, die vor der Kamera stünden)
            steps.add(Step.command("time set " + (DAY + 24000 + 18000)));
            steps.add(Step.command("gamerule random_tick_speed 300"));
            steps.add(Step.waitTicks(140));
            steps.add(Step.command("gamerule random_tick_speed 3"));
            steps.add(Step.command("time set " + (DAY + 2 * 24000 + 3000)));
            steps.add(sync(level -> {
                ServerPlayer player = equip(level, stage, new ItemStack(ModBlocks.FIREWEED.get(), 7));
                Vec3 feet = Vec3.atBottomCenterOf(c().offset(-2, 0, 13));
                player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), 172.0f, 14.0f, true);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.player.getInventory().setSelectedSlot(0);
                ShowcaseRunner.hideHand = false;
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
                minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                minecraft.options.broadcastOptions();
            }));
            // (bis die Anzeige des Heldenwegs wieder verschwunden ist)
            steps.add(Step.waitTicks(140));
            steps.add(clearHud());
            steps.add(Step.screenshot("waldbrand_bluete"));
            steps.add(Step.once(minecraft -> {
                ShowcaseRunner.hideHand = true;
                minecraft.options.guiScale().set(0);
                minecraft.resizeGui();
            }));
        }
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Der Wald
    // =====================================================================================

    private static BlockPos c() {
        return new BlockPos(X, BASE_Y, Z);
    }

    private static Vec3 at(double dx, double dy, double dz) {
        return new Vec3(X + dx + 0.5, BASE_Y + dy, Z + dz + 0.5);
    }

    /** Die Wiese vor dem Wald (dort steht die Kamera) und der Platz um die Hütte bis zur Wiese hin: dort wächst kein Baum. */
    private static boolean open(int dx, int dz) {
        boolean meadow = dz >= 13;
        boolean hut = Math.abs(dx - HUT[0]) <= 5 && dz >= HUT[1] - 5;
        return meadow || hut;
    }

    private static void build(ServerLevel level) {
        BlockPos center = c();
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(center).inflate(REACH + 32, 80, REACH + 32),
                e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        ForestFires.reset();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                int top = surface(dx, dz);
                for (int dy = -4; dy <= 40; dy++) {
                    pos.set(X + dx, BASE_Y + dy, Z + dz);
                    BlockState want = dy >= top ? air : dy == top - 1 ? grass : dirt;
                    BlockState old = level.getBlockState(pos);
                    if (old == want || dy >= top && old.isAir()) {
                        continue;
                    }
                    level.setBlock(pos, want, Block.UPDATE_CLIENTS);
                }
            }
        }
        // die Bäume: auf einem verwackelten Raster, gemischt; die Eiche des Blitzes vorn am Waldrand
        RandomSource random = RandomSource.create(17L);
        tree(level, center.offset(STRIKE[0], 0, STRIKE[1]), 0, random);
        for (int gx = -48; gx <= 48; gx += 6) {
            for (int gz = -48; gz <= 48; gz += 6) {
                int dx = gx + (int) Math.round((hash(gx, gz, 3) - 0.5) * 3.0);
                int dz = gz + (int) Math.round((hash(gx, gz, 5) - 0.5) * 3.0);
                if (dx * dx + dz * dz > 46 * 46 || open(dx, dz) || Math.abs(dx - STRIKE[0]) <= 3 && Math.abs(dz - STRIKE[1]) <= 3) {
                    continue;
                }
                double kind = hash(gx, gz, 7);
                tree(level, center.offset(dx, surface(dx, dz), dz), kind < 0.55 ? 0 : kind < 0.85 ? 1 : 2, random);
            }
        }
        // Unterholz: im Wald dicht (Gras, Farne, Laubstreu, ein paar Blumen und Büsche), auf der Wiese lichter
        for (int dx = -50; dx <= 50; dx++) {
            for (int dz = -50; dz <= 50; dz++) {
                if (dx * dx + dz * dz > 50 * 50) {
                    continue;
                }
                BlockPos ground = center.offset(dx, surface(dx, dz) - 1, dz);
                if (!level.getBlockState(ground).is(Blocks.GRASS_BLOCK) || !level.getBlockState(ground.above()).isAir()) {
                    continue;
                }
                boolean forest = !open(dx, dz);
                float roll = random.nextFloat();
                BlockState plant = null;
                if (forest) {
                    plant = roll < 0.36f ? Blocks.SHORT_GRASS.defaultBlockState() : roll < 0.44f ? Blocks.FERN.defaultBlockState()
                            : roll < 0.50f ? Blocks.LEAF_LITTER.defaultBlockState() : roll < 0.52f ? Blocks.BUSH.defaultBlockState()
                            : roll < 0.535f ? Blocks.POPPY.defaultBlockState() : null;
                    if (roll >= 0.535f && roll < 0.56f) {
                        tall(level, ground.above(), Blocks.TALL_GRASS);
                    }
                } else if (Math.abs(dx - HUT[0]) > 5 || Math.abs(dz - HUT[1]) > 5) {
                    plant = roll < 0.30f ? Blocks.SHORT_GRASS.defaultBlockState() : roll < 0.33f ? Blocks.DANDELION.defaultBlockState()
                            : roll < 0.35f ? Blocks.CORNFLOWER.defaultBlockState() : null;
                }
                if (plant != null) {
                    level.setBlock(ground.above(), plant, Block.UPDATE_CLIENTS);
                }
            }
        }
        hut(level, center.offset(HUT[0], surface(HUT[0], HUT[1]), HUT[1]));
        // das Biom: Wald (für das satte Grün von Gras und Laub), in Streifen
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        for (int x = X - REACH; x <= X + REACH; x += 32) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:forest", x, BASE_Y - 8, Z - REACH, Math.min(x + 31, X + REACH), BASE_Y + 48, Z + REACH));
        }
    }

    /**
     * Die Höhe des Bodens bei (dx, dz): im Wald und auf der Wiese eben, ab 56 Blöcken ein Kranz von Hügeln, der ungleichmäßig ansteigt und
     * am Rand die Leere verdeckt.
     */
    private static int surface(int dx, int dz) {
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r < 52.0) {
            return 0;
        }
        double t = (r - 52.0) / 40.0;
        double hills = Math.pow(t, 1.4) * 26.0 * (0.5 + noise(dx, dz, 22, 1)) + noise(dx, dz, 7, 2) * 3.0 * Math.min(1.0, t * 3.0);
        return (int) Math.round(Math.min(30.0, hills));
    }

    /** Ein Baum: 0 Eiche, 1 Birke, 2 Fichte – mit gewachsenem Laub (nicht gesetzt: so brennt er). */
    private static void tree(ServerLevel level, BlockPos base, int kind, RandomSource random) {
        Block log = kind == 0 ? Blocks.OAK_LOG : kind == 1 ? Blocks.BIRCH_LOG : Blocks.SPRUCE_LOG;
        Block leafBlock = kind == 0 ? Blocks.OAK_LEAVES : kind == 1 ? Blocks.BIRCH_LEAVES : Blocks.SPRUCE_LEAVES;
        BlockState leaves = leafBlock.defaultBlockState().setValue(LeavesBlock.PERSISTENT, false).setValue(LeavesBlock.DISTANCE, 1);
        int height = kind == 0 ? 5 + random.nextInt(2) : kind == 1 ? 6 + random.nextInt(2) : 7 + random.nextInt(3);
        for (int y = 0; y < height; y++) {
            level.setBlock(base.above(y), log.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (kind == 2) {
            // eine Fichte: Ringe aus Nadeln, nach oben schmaler, oben eine Spitze
            for (int y = 2; y <= height; y++) {
                int r = y >= height - 1 ? (y == height ? 0 : 1) : Math.max(1, (height - y + 1) / 2) - (y % 2 == 0 ? 0 : 1);
                ring(level, base.above(y), Math.max(0, r), leaves, r > 1);
            }
            level.setBlock(base.above(height), leaves, Block.UPDATE_CLIENTS);
            return;
        }
        // Eiche und Birke: zwei breite Ringe, darüber ein schmaler und eine Kuppe
        for (int y = height - 3; y <= height; y++) {
            int r = y >= height - 1 ? 1 : 2;
            ring(level, base.above(y), r, leaves, r > 1);
        }
        level.setBlock(base.above(height), leaves, Block.UPDATE_CLIENTS);
    }

    private static void ring(ServerLevel level, BlockPos center, int r, BlockState leaves, boolean cutCorners) {
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (cutCorners && Math.abs(x) == r && Math.abs(z) == r) {
                    continue;
                }
                BlockPos p = center.offset(x, 0, z);
                if (level.getBlockState(p).isAir()) {
                    level.setBlock(p, leaves, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Die Hütte am Waldrand: Ecken aus Stämmen, Wände aus Brettern, Fenster, eine Tür nach Süden, ein Dach, eine Laterne. */
    private static void hut(ServerLevel level, BlockPos origin) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 4; y++) {
                    BlockPos p = origin.offset(x, y, z);
                    boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                    boolean wall = Math.abs(x) == 2 || Math.abs(z) == 2;
                    BlockState state;
                    if (y == 3) {
                        state = Blocks.SPRUCE_PLANKS.defaultBlockState();
                    } else if (y == 4) {
                        state = Math.abs(x) <= 1 && Math.abs(z) <= 1 ? Blocks.SPRUCE_SLAB.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    } else if (corner) {
                        state = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
                    } else if (wall && y == 1 && (x == 0 || z == 0) && !(z == 2 && x == 0)) {
                        state = Blocks.GLASS_PANE.defaultBlockState();
                    } else if (wall) {
                        state = Blocks.OAK_PLANKS.defaultBlockState();
                    } else {
                        state = Blocks.AIR.defaultBlockState();
                    }
                    level.setBlock(p, state, Block.UPDATE_ALL);
                }
            }
        }
        // die Tür nach Süden, daneben eine Laterne an einem Pfosten
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        level.setBlock(origin.offset(0, 0, 2), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(0, 1, 2), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(2, 0, 4), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(origin.offset(2, 1, 4), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void tall(ServerLevel level, BlockPos pos, Block block) {
        BlockState lower = block.defaultBlockState();
        level.setBlock(pos, lower, Block.UPDATE_CLIENTS);
        level.setBlock(pos.above(), lower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }

    /** Der oberste Block (ein Blatt) über diesem Stamm. */
    private static BlockPos crown(ServerLevel level, int[] at) {
        BlockPos p = c().offset(at[0], surface(at[0], at[1]), at[1]);
        while (!level.getBlockState(p.above()).isAir() && p.getY() < BASE_Y + 40) {
            p = p.above();
        }
        return p;
    }

    /** Die Mitte der Flammen um den Wald (dort, wo es gerade brennt); brennt nichts mehr, die Eiche des Blitzes. */
    private static Vec3 fireCenter(ServerLevel level) {
        AABB area = new AABB(c()).inflate(REACH, 48, REACH);
        double x = 0.0;
        double y = 0.0;
        double z = 0.0;
        int n = 0;
        for (long packed : ForestFires.active()) {
            BlockPos p = BlockPos.of(packed);
            if (area.contains(Vec3.atCenterOf(p))) {
                x += p.getX() + 0.5;
                y += p.getY();
                z += p.getZ() + 0.5;
                n++;
            }
        }
        return n == 0 ? at(STRIKE[0], 4.0, STRIKE[1]) : new Vec3(x / n, y / n, z / n);
    }

    /** {@code rounds} Schritte aller Flammen um den Wald (schneller, als das Spiel sie von selbst gehen ließe). */
    private static void simulate(ServerLevel level, int rounds) {
        WildfireBlock fire = Wildfire.WILDFIRE.get();
        RandomSource random = level.getRandom();
        AABB area = new AABB(c()).inflate(REACH, 48, REACH);
        for (int round = 0; round < rounds; round++) {
            for (long packed : ForestFires.active()) {
                BlockPos p = BlockPos.of(packed);
                if (!area.contains(Vec3.atCenterOf(p))) {
                    continue;
                }
                BlockState state = level.getBlockState(p);
                if (state.is(fire)) {
                    fire.step(state, level, p, random);
                }
            }
        }
    }

    /** Weiches Rauschen (0 bis 1) mit Gitterweite {@code cell}. */
    private static double noise(int x, int z, int cell, int salt) {
        int x0 = Math.floorDiv(x, cell);
        int z0 = Math.floorDiv(z, cell);
        double fx = (x - x0 * cell) / (double) cell;
        double fz = (z - z0 * cell) / (double) cell;
        fx = fx * fx * (3.0 - 2.0 * fx);
        fz = fz * fz * (3.0 - 2.0 * fz);
        double a = hash(x0, z0, salt);
        double b = hash(x0 + 1, z0, salt);
        double c = hash(x0, z0 + 1, salt);
        double d = hash(x0 + 1, z0 + 1, salt);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
    }

    private static double hash(int x, int z, int salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 11) / (double) (1L << 53);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Was er bei sich hat (im Überlebensmodus, unverwundbar): das eine Ding in der Hand, dazu Brot und eine Axt. */
    private static ServerPlayer equip(ServerLevel level, Stage stage, ItemStack hand) {
        ServerPlayer player = self(level, stage);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().flying = false;
        player.getAbilities().invulnerable = true;
        player.onUpdateAbilities();
        var inv = player.getInventory();
        inv.clearContent();
        inv.setItem(0, hand);
        inv.setItem(1, new ItemStack(Items.IRON_AXE));
        inv.setItem(2, new ItemStack(Items.BREAD, 5));
        inv.setSelectedSlot(0);
        player.clearFire();
        return player;
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static Step clearToasts() {
        return Step.once(minecraft -> minecraft.gui.toastManager().clear());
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Waldbrand: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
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

    /** Die Kamera (Zuschauer) mit dem Auge an {@code eye}, den Blick auf {@code target}. */
    private static void lookAt(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        ServerPlayer player = self(level, stage);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }
}
