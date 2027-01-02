package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Belastungsprobe ({@code tools/werkstatt/umzug/getuemmel.sh}, Szene {@code handprobe}): Ein echter Spieler nimmt von jeder Art Gegenstand einige in die Hand und benutzt sie – auf einen Block,
 * in die Luft, gehalten, an einem Tier, als Waffe. Danach kommt jeder Block an die Reihe: gesetzt, angeklickt, angeschlagen, gealtert, abgebaut. Wer einen Fehler wirft, steht im Protokoll.
 */
final class TouchShowcase {
    private static final int BX = 60;
    private static volatile int ground;
    private static volatile boolean ready;
    private static volatile int beast;
    private static final Map<String, Integer> SEEN = new HashMap<>();

    private TouchShowcase() {}

    static void scene(Deque<Step> steps) {
        steps.add(Step.command("difficulty normal"));
        steps.add(Step.command("gamerule mob_griefing false"));
        server(steps, "Anfang", level -> {
            ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, 0, 0);
            net.neoforged.neoforge.common.config.NeoForgeSyncedConfig.INSTANCE.removeErroringEntities.set(true);
            net.neoforged.neoforge.common.config.NeoForgeSyncedConfig.INSTANCE.removeErroringBlockEntities.set(true);
        });
        List<Item> items = items();
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: {} Gegenstände werden benutzt", items.size())));
        for (Item item : items) {
            use(steps, item);
        }
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: Gegenstände fertig")));
        server(steps, "Räumen", TouchShowcase::tidy);
        List<Block> blocks = BuiltInRegistries.BLOCK.stream().filter(b -> BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals(KingdomsAtWar.MODID)).toList();
        for (int i = 0; i < blocks.size(); i += 24) {
            touch(steps, blocks.subList(i, Math.min(blocks.size(), i + 24)));
        }
        steps.add(Step.once(minecraft -> {
            KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: {} Blöcke fertig, {} verschiedene Fehler", blocks.size(), SEEN.size());
            SEEN.forEach((what, n) -> KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: FEHLER {}× {}", n, what));
            KingdomsAtWar.LOGGER.info("[Showcase] Getümmel überstanden");
        }));
    }

    /** Von jeder Art (Klasse und was sie kann) bis zu vier, über das ganze Verzeichnis verteilt. */
    private static List<Item> items() {
        Map<String, List<Item>> kinds = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(KingdomsAtWar.MODID)) {
                continue;
            }
            String block = item instanceof BlockItem b ? b.getBlock().getClass().getSimpleName() : "";
            kinds.computeIfAbsent(item.getClass().getName() + block + item.components().has(DataComponents.CONSUMABLE) + item.components().has(DataComponents.EQUIPPABLE)
                    + item.components().has(DataComponents.BLOCKS_ATTACKS) + item.components().has(DataComponents.WEAPON), k -> new ArrayList<>()).add(item);
        }
        Set<Item> out = new java.util.LinkedHashSet<>();
        for (List<Item> kind : kinds.values()) {
            for (int i = 0; i < 4; i++) {
                out.add(kind.get(Math.min(kind.size() - 1, i * (kind.size() - 1) / 3)));
            }
        }
        return List.copyOf(out);
    }

    // ------------------------------------------------------------------ Gegenstände

    private static void use(Deque<Step> steps, Item item) {
        String name = BuiltInRegistries.ITEM.getKey(item).getPath();
        server(steps, name, level -> {
            ServerPlayer player = player(level);
            if (player.level() != level || player.distanceToSqr(0.5, ground, 0.5) > 9.0) {
                player.teleportTo(level, 0.5, ground, 0.5, Set.of(), 0.0f, 20.0f, true);
            }
            player.setGameMode(GameType.SURVIVAL);
            player.stopRiding();
            player.removeAllEffects();
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(12);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            player.getInventory().setItem(20, new ItemStack(Items.ARROW, 16));
            player.getCooldowns().removeCooldown(BuiltInRegistries.ITEM.getKey(item));
            for (Entity e : all(level)) {
                e.discard();
            }
            for (int x = -2; x <= 2; x++) {
                for (int y = 0; y <= 3; y++) {
                    for (int z = -2; z <= 3; z++) {
                        level.setBlock(new BlockPos(x, ground + y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            level.setBlock(new BlockPos(0, ground, 2), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            Mob pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.snapTo(1.9, ground, 1.3, 0.0f, 0.0f);
            pig.setNoAi(true);
            level.addFreshEntity(pig);
            beast = pig.getId();
        });
        steps.add(Step.waitTicks(1));
        steps.add(client(name + " am Block", minecraft -> {
            BlockPos at = new BlockPos(0, ground, 2);
            minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(0.5, ground + 1.0, 2.5), Direction.UP, at, false));
        }));
        steps.add(Step.waitTicks(1));
        steps.add(client(name + " in der Luft", minecraft -> {
            minecraft.gui.setScreen(null);
            minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(client(name + " losgelassen", minecraft -> {
            if (minecraft.player.isUsingItem()) {
                minecraft.gameMode.releaseUsingItem(minecraft.player);
            }
            minecraft.gui.setScreen(null);
        }));
        steps.add(client(name + " am Tier", minecraft -> {
            Entity pig = minecraft.level.getEntity(beast);
            if (pig != null && pig.distanceTo(minecraft.player) < 4.0f) {
                minecraft.gameMode.interact(minecraft.player, pig, new EntityHitResult(pig, pig.position().add(0.0, 0.4, 0.0)), InteractionHand.MAIN_HAND);
                minecraft.gameMode.attack(minecraft.player, pig);
            }
            minecraft.gui.setScreen(null);
        }));
        steps.add(Step.waitTicks(1));
    }

    // ------------------------------------------------------------------ Blöcke

    private static void touch(Deque<Step> steps, List<Block> blocks) {
        server(steps, "Blöcke setzen", level -> {
            ServerPlayer player = player(level);
            player.teleportTo(level, BX + 12.5, ground + 6.0, 20.5, Set.of(), 0.0f, 50.0f, true);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            for (int i = 0; i < blocks.size(); i++) {
                for (int k = 0; k < 4; k++) {
                    BlockPos at = spot(i, k);
                    BlockState state = state(blocks.get(i), k);
                    attempt(name(blocks.get(i)) + " setzen", () -> level.setBlock(at, state, Block.UPDATE_ALL));
                }
            }
        });
        steps.add(Step.waitTicks(6));
        server(steps, "Blöcke anfassen", level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            for (int i = 0; i < blocks.size(); i++) {
                String name = name(blocks.get(i));
                for (int k = 0; k < 4; k++) {
                    BlockPos at = spot(i, k);
                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
                    BlockState before = state(blocks.get(i), k);
                    if (level.getBlockState(at).getBlock() != before.getBlock()) {
                        attempt(name + " noch einmal setzen", () -> level.setBlock(at, before, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
                    }
                    for (int n = 0; n < 3; n++) {
                        attempt(name + " altern", () -> level.getBlockState(at).randomTick(level, at, level.getRandom()));
                        attempt(name + " Takt", () -> level.getBlockState(at).tick(level, at, level.getRandom()));
                    }
                    for (Item tool : List.of(Items.AIR, Items.WATER_BUCKET, Items.BONE_MEAL, Items.SHEARS, Items.IRON_AXE, Items.FLINT_AND_STEEL, Items.BOWL, Items.GLASS_BOTTLE, Items.COAL, Items.BREAD)) {
                        ItemStack stack = new ItemStack(tool);
                        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                        if (!stack.isEmpty()) {
                            attempt(name + " mit " + tool, () -> level.getBlockState(at).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit));
                        }
                        attempt(name + " anklicken", () -> level.getBlockState(at).useWithoutItem(level, player, hit));
                        attempt(name + " Fenster zu", player::closeContainer);
                    }
                    attempt(name + " anschlagen", () -> level.getBlockState(at).attack(level, at, player));
                    attempt(name + " Nachbar", () -> level.setBlock(at.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
                    attempt(name + " Nachbar fort", () -> level.setBlock(at.east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
                }
            }
        });
        steps.add(Step.waitTicks(3));
        server(steps, "Blöcke abbauen", level -> {
            ServerPlayer player = player(level);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            for (int i = 0; i < blocks.size(); i++) {
                String name = name(blocks.get(i));
                for (int k = 0; k < 4; k++) {
                    BlockPos at = spot(i, k);
                    if (k % 2 == 0) {
                        attempt(name + " abbauen", () -> player.gameMode.destroyBlock(at));
                    } else {
                        attempt(name + " zerstören", () -> level.destroyBlock(at, true));
                    }
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            tidy(level);
        });
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(1));
    }

    private static BlockPos spot(int block, int state) {
        return new BlockPos(BX + block % 12 * 3, ground, 10 + block / 12 * 14 + state * 3);
    }

    private static BlockState state(Block block, int k) {
        List<BlockState> all = block.getStateDefinition().getPossibleStates();
        return k == 0 ? block.defaultBlockState() : all.get((int) ((long) (all.size() - 1) * k / 3));
    }

    private static String name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    // ------------------------------------------------------------------ Hilfen

    private static void attempt(String what, Runnable run) {
        try {
            run.run();
        } catch (RuntimeException | LinkageError e) {
            problem(what, e);
        }
    }

    private static void problem(String what, Throwable e) {
        StackTraceElement[] trace = e.getStackTrace();
        String where = "";
        for (StackTraceElement line : trace) {
            if (line.getClassName().contains("sirschrolli") && !line.getClassName().contains("TouchShowcase")) {
                where = " bei " + line.getFileName() + ":" + line.getLineNumber();
                break;
            }
        }
        synchronized (SEEN) {
            if (SEEN.merge(what + ": " + e + where, 1, Integer::sum) == 1) {
                KingdomsAtWar.LOGGER.error("[Showcase] Getümmel: FEHLER {}", what, e);
            }
        }
    }

    private static void tidy(ServerLevel level) {
        all(level).forEach(Entity::discard);
    }

    private static List<Entity> all(ServerLevel level) {
        List<Entity> out = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (!(e instanceof Player)) {
                out.add(e);
            }
        });
        return out;
    }

    private static Step client(String what, Consumer<net.minecraft.client.Minecraft> run) {
        return Step.once(minecraft -> attempt(what, () -> run.accept(minecraft)));
    }

    private static void server(Deque<Step> steps, String what, Consumer<ServerLevel> run) {
        steps.add(Step.once(minecraft -> ready = false));
        steps.add(Step.server(level -> {
            attempt(what, () -> run.accept(level));
            ready = true;
        }));
        steps.add(Step.until(() -> ready, 1200));
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }
}
