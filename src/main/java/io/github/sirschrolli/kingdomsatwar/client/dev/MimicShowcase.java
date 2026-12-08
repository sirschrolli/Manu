package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Die Mimik im Bild ({@code mimik}, 3.4.1): drei Truhen an der Wand einer Höhlenhalle – welche beißt? –, der Spalt, durch den sie sich
 * verrät, wie sie erwacht und einem Wüstenzombie nachrennt, ihr offenes Maul, wie sie Gold aus der Hand frisst und zahm wird, ihr
 * Inneres, wie sie als Truhe auf Beinen läuft, und eine verfluchte Dungeontruhe, die aufspringt.
 */
final class MimicShowcase {
    /** Die Mitte der Halle (der erste freie Block über dem Boden). */
    private static final BlockPos HALL = new BlockPos(15500, 40, -14000);
    /** Die Kammer des Dungeons, ein Stück weiter. */
    private static final BlockPos VAULT = HALL.offset(0, 0, 40);
    private static final int REACH = 40;

    private MimicShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        volatile java.util.UUID mimic;
    }

    static void mimic(Deque<Step> steps) {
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
                "advancement grant @s from kingdomsatwar:adventure/mimic"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + HALL.getX() + " " + (HALL.getY() + 2) + " " + (HALL.getZ() + 20) + " 0 0"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Mimik: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (HALL.getX() - REACH) >> 4; cx <= (HALL.getX() + REACH) >> 4; cx++) {
                for (int cz = (HALL.getZ() - REACH) >> 4; cz <= (VAULT.getZ() + REACH) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.until(() -> stage.lit, 9000));
        steps.add(Step.waitTicks(40));

        Vec3 h = Vec3.atBottomCenterOf(HALL);
        // (einmal kurz im Überlebensmodus: das Biom ist entdeckt, die Anzeige der Heldenerfahrung verschwindet bis zu den Bildern)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            look(player, h.x, h.y, h.z - 4.0, h.x, h.y + 1.0, h.z);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        steps.add(Step.waitTicks(120));
        // ---- drei Truhen an der Wand: welche beißt? (die mittlere)
        steps.add(sync(level -> {
            self(level, stage).addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            Mimic mimic = Legends.MIMIC.get().create(level, EntitySpawnReason.COMMAND);
            mimic.snapTo(h.x, h.y, h.z + 7.0, 180.0f, 0.0f);
            mimic.setPersistenceRequired();
            level.addFreshEntity(mimic);
            mimic.settle();
            stage.mimic = mimic.getUUID();
        }));
        steps.add(Step.server(level -> tp(level, stage, h.add(0.8, 1.7, 3.0), h.add(0.0, 0.45, 7.0))));
        settle(steps, "mimik_truhen", 40);

        // ---- der Spalt: ab und zu hebt sie den Deckel, die Zungenspitze schaut heraus
        steps.add(Step.server(level -> tp(level, stage, h.add(-1.1, 1.25, 4.6), h.add(0.0, 0.55, 7.0))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> mimic(level, stage, m -> {
            level.broadcastEntityEvent(m, Mimic.EVENT_PEEK);
            ShowcaseRunner.freezeAt(level.getGameTime() + 10);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("mimik_spalt"));
        steps.add(Step.thaw());

        // ---- sie erwacht und rennt einem Wüstenzombie nach (von der Seite)
        steps.add(sync(level -> {
            Mob husk = ModEntities.HUSK.get().create(level, EntitySpawnReason.COMMAND);
            husk.snapTo(h.x - 5.5, h.y, h.z + 2.0, -60.0f, 0.0f);
            husk.setYHeadRot(-60.0f);
            husk.setYBodyRot(-60.0f);
            husk.setNoAi(true);
            level.addFreshEntity(husk);
            mimic(level, stage, m -> {
                m.wake();
                m.setTarget(husk);
            });
            ShowcaseRunner.freezeAt(level.getGameTime() + 18);
        }));
        steps.add(Step.server(level -> tp(level, stage, h.add(0.4, 1.4, 1.4), h.add(-2.8, 0.5, 4.3))));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("mimik_erwacht"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(30));

        // ---- das offene Maul: Zähne, Zunge und zwei gelbe Augen (sie schnappt gerade zu)
        steps.add(sync(level -> {
            for (Mob husk : level.getEntitiesOfClass(Mob.class, new AABB(HALL).inflate(20.0), m -> m.getType() == ModEntities.HUSK.get())) {
                husk.discard();
            }
            mimic(level, stage, m -> {
                m.setTarget(null);
                m.getNavigation().stop();
                m.snapTo(h.x, h.y, h.z + 4.0, 180.0f, 0.0f);
                m.setYBodyRot(180.0f);
                m.setYHeadRot(180.0f);
                m.setNoAi(true);
            });
        }));
        steps.add(Step.server(level -> tp(level, stage, h.add(0.0, 1.45, 2.15), h.add(0.0, 0.9, 4.0))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> mimic(level, stage, m -> {
            level.broadcastEntityEvent(m, Mimic.EVENT_BITE);
            ShowcaseRunner.freezeAt(level.getGameTime() + 3);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("mimik_maul"));
        steps.add(Step.thaw());

        // ---- Gold aus der Hand: sie frisst und wird zahm (eigene Sicht)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.CREATIVE);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT, 12));
            mimic(level, stage, m -> {
                m.setNoAi(false);
                m.snapTo(h.x, h.y, h.z + 5.0, 180.0f, 0.0f);
                m.settle();
            });
            look(player, h.x + 0.4, h.y, h.z + 1.8, h.x, h.y + 0.6, h.z + 5.0);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.waitTicks(15));
        steps.add(Step.server(level -> mimic(level, stage, m -> {
            ServerPlayer player = self(level, stage);
            for (int i = 0; i < 40 && !m.isTame(); i++) {
                m.mobInteract(player, InteractionHand.MAIN_HAND);
            }
            ShowcaseRunner.freezeAt(level.getGameTime() + 14);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot("mimik_gold"));
        steps.add(Step.thaw());

        // ---- ihr Inneres (ihr Herr sieht hinein)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            mimic(level, stage, m -> {
                var pack = m.pack();
                pack.clearContent();
                pack.setItem(0, new ItemStack(Items.GOLD_INGOT, 7));
                pack.setItem(1, new ItemStack(ModItems.GOLD_COIN.get(), 23));
                pack.setItem(2, new ItemStack(ModItems.GEMSTONE.get(), 3));
                pack.setItem(4, new ItemStack(Items.BREAD, 12));
                pack.setItem(9, new ItemStack(Items.TORCH, 48));
                pack.setItem(10, new ItemStack(Items.IRON_PICKAXE));
                pack.setItem(13, new ItemStack(Items.FILLED_MAP));
                pack.setItem(18, new ItemStack(Items.ARROW, 32));
                pack.setItem(22, new ItemStack(Items.EMERALD, 5));
                pack.setItem(26, new ItemStack(Items.BONE, 2));
                m.mobInteract(player, InteractionHand.MAIN_HAND);
            });
        }));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.screenshot("mimik_inneres"));
        steps.add(Step.once(minecraft -> minecraft.player.closeContainer()));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));

        // ---- die Truhe auf Beinen: sie trippelt durch die Halle (von der Seite)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SPECTATOR);
            mimic(level, stage, m -> {
                m.snapTo(h.x + 5.0, h.y, h.z - 4.0, 0.0f, 0.0f);
                m.setNoAi(false);
                m.setOrderedToSit(false);
                m.wake();
                m.getNavigation().moveTo(h.x - 6.0, h.y, h.z - 4.0, 1.25);
            });
            ShowcaseRunner.freezeAt(level.getGameTime() + 26);
        }));
        steps.add(Step.server(level -> tp(level, stage, h.add(-4.2, 1.35, -1.6), h.add(0.6, 0.5, -4.0))));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("mimik_laeuft"));
        steps.add(Step.thaw());

        // ---- im Dungeon: die verfluchte Truhe springt auf (eigene Sicht)
        Vec3 v = Vec3.atBottomCenterOf(VAULT);
        steps.add(sync(level -> {
            mimic(level, stage, Entity::discard);
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.CREATIVE);
            look(player, v.x + 0.3, v.y, v.z - 0.3, v.x, v.y + 0.6, v.z + 2.0);
        }));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> {
            BlockPos chest = VAULT.offset(0, 0, 2);
            if (level.getBlockEntity(chest) instanceof ChestBlockEntity box) {
                Mimic risen = Mimic.rise(level, chest, box, self(level, stage));
                if (risen != null) {
                    risen.setNoAi(true);
                }
            }
            ShowcaseRunner.freezeAt(level.getGameTime() + 4);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot("mimik_fluch"));
        steps.add(Step.thaw());
        steps.add(Step.hud(false));
        steps.add(Step.quit());
    }

    /** Tut etwas mit der Mimik der Halle. */
    private static void mimic(ServerLevel level, Stage stage, java.util.function.Consumer<Mimic> action) {
        if (stage.mimic != null && level.getEntity(stage.mimic) instanceof Mimic mimic && mimic.isAlive()) {
            action.accept(mimic);
            return;
        }
        KingdomsAtWar.LOGGER.warn("[Showcase] Mimik: keine Mimik in der Halle");
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.server(MimicShowcase::tidy));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    private static void tidy(ServerLevel level) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(HALL).inflate(REACH, 30.0, REACH))) {
            item.discard();
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3410L);
        hall(level, random);
        vault(level, random);
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:dripstone_caves",
                HALL.getX() - 20, HALL.getY() - 8, HALL.getZ() - 20, HALL.getX() + 20, HALL.getY() + 14, VAULT.getZ() + 12));
    }

    /** Fels mit Andesit- und Tuffadern. */
    private static BlockState rock(RandomSource random) {
        int r = random.nextInt(20);
        return (r < 12 ? Blocks.STONE : r < 15 ? Blocks.ANDESITE : r < 18 ? Blocks.TUFF : Blocks.COBBLESTONE).defaultBlockState();
    }

    /** Eine Höhlenhalle (21 × 17, sechs hoch) mit Pfeilern, Laternen, Moos, Spinnweben; an der Südwand drei Truhen und zwei Fässer. */
    private static void hall(ServerLevel level, RandomSource random) {
        BlockPos c = HALL;
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -12; dz <= 30; dz++) {
                for (int dy = -4; dy <= 10; dy++) {
                    boolean inside = Math.abs(dx) <= 10 && dz >= -8 && dz <= 8 && dy >= 0 && dy <= 5 + (Math.abs(dx) < 6 ? 1 : 0);
                    level.setBlock(c.offset(dx, dy, dz), inside ? Blocks.AIR.defaultBlockState() : rock(random), Block.UPDATE_CLIENTS);
                }
            }
        }
        // der Boden: Stein, Kies, grobe Erde, hier und da Moos
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                int r = random.nextInt(14);
                BlockState floor = (r < 6 ? Blocks.STONE : r < 8 ? Blocks.GRAVEL : r < 10 ? Blocks.COARSE_DIRT : r < 12 ? Blocks.COBBLESTONE
                        : Blocks.MOSS_BLOCK).defaultBlockState();
                level.setBlock(c.offset(dx, -1, dz), floor, Block.UPDATE_CLIENTS);
                if (r == 13 && random.nextBoolean()) {
                    level.setBlock(c.offset(dx, 0, dz), Blocks.MOSS_CARPET.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // Pfeiler aus Steinziegeln
        for (int px : new int[] {-6, 6}) {
            for (int pz : new int[] {-4, 4}) {
                for (int dy = 0; dy <= 6; dy++) {
                    BlockState s = random.nextInt(4) == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                    level.setBlock(c.offset(px, dy, pz), s, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Laternen an Ketten
        for (int[] at : new int[][] {{-3, 0}, {3, 0}, {0, -5}, {0, 6}, {-8, 5}, {8, -5}}) {
            int top = Math.abs(at[0]) < 6 ? 6 : 5;
            level.setBlock(c.offset(at[0], top, at[1]), Blocks.IRON_CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(c.offset(at[0], top - 1, at[1]), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true),
                    Block.UPDATE_CLIENTS);
        }
        // Spinnweben in den Ecken, Tropfsteine an der Decke
        for (int k = 0; k < 18; k++) {
            int dx = random.nextBoolean() ? -10 + random.nextInt(2) : 9 + random.nextInt(2);
            int dz = -8 + random.nextInt(17);
            level.setBlock(c.offset(dx, 4 + random.nextInt(2), dz), Blocks.COBWEB.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int k = 0; k < 14; k++) {
            int dx = -9 + random.nextInt(19);
            int dz = -7 + random.nextInt(15);
            int top = Math.abs(dx) < 6 ? 6 : 5;
            if (level.getBlockState(c.offset(dx, top, dz)).isAir() && !level.getBlockState(c.offset(dx, top + 1, dz)).isAir()) {
                level.setBlock(c.offset(dx, top, dz), Blocks.POINTED_DRIPSTONE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN), Block.UPDATE_CLIENTS);
            }
        }
        // an der Südwand: zwei echte Truhen (dazwischen steht die Mimik), Fässer, ein Schädel
        for (int dx : new int[] {-2, 2}) {
            level.setBlock(c.offset(dx, 0, 7), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
        }
        for (int dx : new int[] {-4, 4}) {
            level.setBlock(c.offset(dx, 0, 7), Blocks.BARREL.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(c.offset(-4, 1, 7), Blocks.SKELETON_SKULL.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(5, 0, 6), Blocks.CANDLE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true),
                Block.UPDATE_CLIENTS);
    }

    /** Eine Dungeonkammer aus Steinziegeln mit Seelenlaternen; hinten eine verfluchte Truhe (eine aus dem Fluch „Truhenmonster“). */
    private static void vault(ServerLevel level, RandomSource random) {
        BlockPos c = VAULT;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int dy = -2; dy <= 7; dy++) {
                    boolean inside = Math.abs(dx) <= 4 && Math.abs(dz) <= 3 && dy >= 0 && dy <= 4;
                    BlockState wall = switch (random.nextInt(6)) {
                        case 0 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                        case 1 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                        default -> Blocks.STONE_BRICKS.defaultBlockState();
                    };
                    level.setBlock(c.offset(dx, dy, dz), inside ? Blocks.AIR.defaultBlockState() : wall, Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockState floor = (dx + dz) % 2 == 0 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                level.setBlock(c.offset(dx, -1, dz), floor, Block.UPDATE_CLIENTS);
            }
        }
        for (int dx : new int[] {-3, 3}) {
            level.setBlock(c.offset(dx, 4, 2), Blocks.IRON_CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(c.offset(dx, 3, 2), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_CLIENTS);
            level.setBlock(c.offset(dx, 0, 3), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(c.offset(dx, 1, 3), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(c.offset(0, 4, -1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-2, 0, 3), Blocks.SKELETON_SKULL.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(4, 3, 3), Blocks.COBWEB.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-4, 3, -3), Blocks.COBWEB.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos chest = c.offset(0, 0, 2);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity box) {
            box.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 11L);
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
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Mimik: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }
}
