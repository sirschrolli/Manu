package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Belastungsproben ({@code tools/werkstatt/umzug/getuemmel.sh}): {@code weltprobe_terrain} baut in jeder Dimension einige hundert Chunks und setzt jedes Bauwerk der Mod einmal,
 * {@code befehlsprobe} führt jeden Befehl unter {@code /kaw} einmal aus. Wer einen Fehler wirft, steht im Protokoll.
 */
final class WorldProbeShowcase {
    private static volatile boolean ready;
    private static final Map<String, Integer> SEEN = new LinkedHashMap<>();
    private static final List<String> COMMANDS = new ArrayList<>();

    private WorldProbeShowcase() {}

    // ------------------------------------------------------------------ Welten und Bauwerke

    static void worlds(Deque<Step> steps) {
        safe(steps);
        server(steps, "Welten", level -> {
            Deque<Step> more = new java.util.ArrayDeque<>();
            for (ServerLevel world : level.getServer().getAllLevels()) {
                more.add(Step.server(any -> {}));
                for (int part = 0; part < 6; part++) {
                    int p = part;
                    server(more, "Chunks in " + world.dimension().identifier(), any -> chunks(world, p));
                }
            }
            List<Identifier> structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).keySet().stream().filter(id -> id.getNamespace().equals(KingdomsAtWar.MODID)).sorted().toList();
            KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: {} Bauwerke", structures.size());
            for (int i = 0; i < structures.size(); i++) {
                Identifier id = structures.get(i);
                int x = 4000 + i % 8 * 400;
                int z = 4000 + i / 8 * 400;
                more.add(Step.server(any -> {}));
                server(more, "Bauwerk " + id, any -> place(level, id, x, z));
                more.add(Step.waitTicks(4));
                server(more, "Räumen", WorldProbeShowcase::tidy);
            }
            more.add(done("Weltprobe"));
            MORE.clear();
            MORE.addAll(more);
        });
        steps.add(Step.once(minecraft -> ShowcaseRunner.insertSteps(new java.util.ArrayDeque<>(MORE))));
    }

    private static final Deque<Step> MORE = new java.util.ArrayDeque<>();

    private static void chunks(ServerLevel world, int part) {
        long start = System.nanoTime();
        int cx = part % 3 * 90 - 90;
        int cz = part / 3 * 90 - 45;
        int n = 0;
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                int ax = cx + x;
                int az = cz + z;
                attempt("Chunk in " + world.dimension().identifier(), () -> world.getChunk(ax, az, ChunkStatus.FULL, true));
                n++;
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: {} Teil {}: {} Chunks, je {} ms", world.dimension().identifier(), part + 1, n, (System.nanoTime() - start) / 1_000_000L / n);
    }

    private static void place(ServerLevel level, Identifier id, int x, int z) {
        // die Gegend muss geladen sein, sonst setzt der Befehl nichts
        for (int cx = -5; cx <= 5; cx++) {
            for (int cz = -5; cz <= 5; cz++) {
                level.getChunk((x >> 4) + cx, (z >> 4) + cz, ChunkStatus.FULL, true);
            }
        }
        int[] worked = new int[1];
        CommandSourceStack source = level.getServer().createCommandSourceStack().withSuppressedOutput().withCallback((success, result) -> worked[0] = success ? 1 : -1);
        String command = "place structure " + id + " " + x + " " + level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) + " " + z;
        level.getServer().getCommands().performPrefixedCommand(source, command);
        KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: Bauwerk {}: {} ({}/{})", id.getPath(), worked[0] > 0 ? "steht" : "ging hier nicht", x, z);
    }

    // ------------------------------------------------------------------ Befehle

    static void commands(Deque<Step> steps) {
        safe(steps);
        server(steps, "Befehle sammeln", level -> {
            COMMANDS.clear();
            CommandNode<CommandSourceStack> root = level.getServer().getCommands().getDispatcher().getRoot().getChild("kaw");
            collect(root, "kaw", 0);
            KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: {} Befehle", COMMANDS.size());
            MORE.clear();
            for (String command : COMMANDS) {
                server(MORE, "/" + command, any -> {
                    ServerPlayer player = player(level);
                    player.setHealth(player.getMaxHealth());
                    player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    try {
                        level.getServer().getCommands().getDispatcher().execute(command, player.createCommandSourceStack().withSuppressedOutput());
                    } catch (CommandSyntaxException e) {
                        KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: /{} – {}", command, e.getMessage());
                    }
                });
                MORE.add(Step.waitTicks(25));
                MORE.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
                server(MORE, "nach /" + command, any -> {
                    ServerPlayer player = player(level);
                    if (player.level() != level || player.distanceToSqr(0.5, Showcase.ground, 0.5) > 60.0 * 60.0) {
                        player.teleportTo(level, 0.5, Showcase.ground + 1.0, 0.5, Set.of(), 0.0f, 20.0f, true);
                    }
                    if (COMMANDS.indexOf(command) % 6 == 5) {
                        tidy(level);
                    }
                });
            }
            MORE.add(done("Befehlsprobe"));
        });
        steps.add(Step.once(minecraft -> ShowcaseRunner.insertSteps(new java.util.ArrayDeque<>(MORE))));
    }

    private static void collect(CommandNode<CommandSourceStack> node, String path, int depth) {
        if (node.getCommand() != null) {
            COMMANDS.add(path);
        }
        if (depth > 5) {
            return;
        }
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            String word = child.getName();
            if (child instanceof ArgumentCommandNode<CommandSourceStack, ?> argument) {
                word = sample(argument.getType());
                if (word == null) {
                    continue;
                }
            }
            collect(child, path + " " + word, depth + 1);
        }
    }

    private static String sample(ArgumentType<?> type) {
        if (type instanceof IntegerArgumentType t) {
            return Integer.toString(Math.max(t.getMinimum(), Math.min(t.getMaximum(), 2)));
        }
        if (type instanceof LongArgumentType t) {
            return Long.toString(Math.max(t.getMinimum(), Math.min(t.getMaximum(), 2L)));
        }
        if (type instanceof DoubleArgumentType t) {
            return Double.toString(Math.max(t.getMinimum(), Math.min(t.getMaximum(), 2.0)));
        }
        if (type instanceof FloatArgumentType t) {
            return Float.toString(Math.max(t.getMinimum(), Math.min(t.getMaximum(), 2.0f)));
        }
        return type instanceof BoolArgumentType ? "true" : null;
    }

    // ------------------------------------------------------------------ Hilfen

    private static void safe(Deque<Step> steps) {
        steps.add(Step.command("gamemode creative"));
        server(steps, "Anfang", level -> {
            net.neoforged.neoforge.common.config.NeoForgeSyncedConfig.INSTANCE.removeErroringEntities.set(true);
            net.neoforged.neoforge.common.config.NeoForgeSyncedConfig.INSTANCE.removeErroringBlockEntities.set(true);
        });
    }

    private static Step done(String what) {
        return Step.once(minecraft -> {
            SEEN.forEach((e, n) -> KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: FEHLER {}× {}", n, e));
            KingdomsAtWar.LOGGER.info("[Showcase] Getümmel überstanden: {}, {} verschiedene Fehler", what, SEEN.size());
        });
    }

    private static void attempt(String what, Runnable run) {
        try {
            run.run();
        } catch (RuntimeException | LinkageError e) {
            Throwable deep = e;
            while (deep.getCause() != null && deep.getCause() != deep) {
                deep = deep.getCause();
            }
            String where = "";
            for (StackTraceElement line : deep.getStackTrace()) {
                if (line.getClassName().contains("sirschrolli") && !line.getClassName().contains("WorldProbeShowcase")) {
                    where = " bei " + line.getFileName() + ":" + line.getLineNumber();
                    break;
                }
            }
            if (SEEN.merge(what + ": " + deep + where, 1, Integer::sum) == 1) {
                KingdomsAtWar.LOGGER.error("[Showcase] Getümmel: FEHLER {}", what, e);
            }
        }
    }

    private static void tidy(ServerLevel level) {
        List<Entity> out = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (!(e instanceof Player)) {
                out.add(e);
            }
        });
        out.forEach(Entity::discard);
    }

    private static void server(Deque<Step> steps, String what, Consumer<ServerLevel> run) {
        steps.add(Step.once(minecraft -> ready = false));
        steps.add(Step.server(level -> {
            attempt(what, () -> run.accept(level));
            ready = true;
        }));
        steps.add(Step.until(() -> ready, 12_000));
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }
}
