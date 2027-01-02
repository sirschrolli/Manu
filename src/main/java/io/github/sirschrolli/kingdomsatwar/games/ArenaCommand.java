package io.github.sirschrolli.kingdomsatwar.games;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import org.jspecify.annotations.Nullable;

/** {@code /kaw arena} (seit 2.0, nur für Spielleiter): Die Große Arena sofort hinstellen und ihre Spiele ausprobieren. */
public final class ArenaCommand {
    private ArenaCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("arena").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> build(context.getSource()))
                .then(Commands.literal("kampf").then(Commands.argument("wer", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(Fighter.LADDER.stream().map(who -> who.id), builder))
                        .executes(context -> fight(context.getSource(), StringArgumentType.getString(context, "wer")))))
                .then(Commands.literal("hatz").executes(context -> start(context.getSource(), "hunt")))
                .then(Commands.literal("turnier").executes(context -> start(context.getSource(), "joust")))
                .then(Commands.literal("zuschauen").executes(context -> start(context.getSource(), "tourney")))
                .then(Commands.literal("fertig").executes(context -> done(context.getSource())))
                .then(Commands.literal("neu").executes(context -> anew(context.getSource())));
    }

    private static int fail(CommandSourceStack source, String key) {
        source.sendFailure(Component.translatable("games.kingdomsatwar.command." + key));
        return 0;
    }

    /** Ein Stück vor ihm, mit dem Tor zu ihm hin; steht er in seiner Siedlung, gehört sie ihr. */
    private static int build(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.level();
        Direction ahead = player.getDirection();
        Rotation rotation = switch (ahead) {                                                   // (gezeichnet ist sie mit dem Tor nach −z: Wer nach +z schaut, steht richtig)
            case NORTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.CLOCKWISE_90;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos origin = player.blockPosition().relative(ahead, 38);
        Town town = Towns.of(source.getServer()).managedAt(player.getUUID(), level.dimension(), player.blockPosition());
        if (town != null && town.count(BuildingType.GRAND_ARENA) == 0) {
            TownManager.buildInstantly(level, town, BuildingType.GRAND_ARENA, origin, rotation);
        } else {
            WonderPlans.blueprint(WonderPlans.ARENA).placeAll(level, origin, rotation);
            ArenaBook book = ArenaBook.of(source.getServer());
            book.strays.add(new ArenaBook.Stray(UUID.randomUUID(), level.dimension(), origin, rotation));
            book.save(source.getServer());
        }
        source.sendSuccess(() -> Component.translatable("games.kingdomsatwar.command.built"), true);
        return 1;
    }

    private static @Nullable Arena here(ServerPlayer player) {
        return Arenas.around(player);
    }

    private static int fight(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Arena arena = here(player);
        if (arena == null) {
            return fail(source, "none");
        }
        for (Fighter who : Fighter.LADDER) {
            if (who.id.equals(name)) {
                return arena.start(new Duel(arena, player, who)) ? 1 : fail(source, "busy");
            }
        }
        return fail(source, "who");
    }

    private static int start(CommandSourceStack source, String what) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Arena arena = here(player);
        if (arena == null) {
            return fail(source, "none");
        }
        Bout bout = switch (what) {
            case "hunt" -> new BeastHunt(arena, player);
            case "joust" -> new Joust(arena, player);
            default -> new Tourney(arena);
        };
        return arena.start(bout) ? 1 : fail(source, "busy");
    }

    private static int done(CommandSourceStack source) throws CommandSyntaxException {
        Arena arena = here(source.getPlayerOrException());
        if (arena == null || arena.bout() == null) {
            return fail(source, "none");
        }
        arena.bout().end();
        return 1;
    }

    private static int anew(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ArenaBook.of(source.getServer()).player(source.getServer(), player.getUUID(), ArenaBook.Record.NEW);
        source.sendSuccess(() -> Component.translatable("games.kingdomsatwar.command.anew"), true);
        return 1;
    }
}
