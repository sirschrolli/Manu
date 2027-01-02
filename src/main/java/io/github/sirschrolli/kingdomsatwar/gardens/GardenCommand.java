package io.github.sirschrolli.kingdomsatwar.gardens;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import java.util.List;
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

/** {@code /kaw gaerten} (seit 2.0, nur für Spielleiter): Die Hängenden Gärten sofort hinstellen und alles ausprobieren. */
public final class GardenCommand {
    private GardenCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("gaerten").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> build(context.getSource()))
                .then(Commands.literal("blume").then(Commands.argument("welche", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(Bloom.ALL.stream().map(Bloom::getSerializedName), builder))
                        .executes(context -> bloom(context.getSource(), StringArgumentType.getString(context, "welche")))))
                .then(Commands.literal("alle").executes(context -> all(context.getSource())))
                .then(Commands.literal("leer").executes(context -> empty(context.getSource())));
    }

    private static int fail(CommandSourceStack source, String key) {
        source.sendFailure(Component.translatable("gardens.kingdomsatwar.command." + key));
        return 0;
    }

    /** Ein Stück vor ihm, mit der Treppe zu ihm hin; steht er in seiner Siedlung, gehören sie ihr. */
    private static int build(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.level();
        Direction ahead = player.getDirection();
        Rotation rotation = switch (ahead) {                                                   // (gezeichnet sind sie mit der Treppe nach −z: Wer nach +z schaut, steht richtig)
            case NORTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.CLOCKWISE_90;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos origin = player.blockPosition().relative(ahead, 34);
        Town town = Towns.of(source.getServer()).managedAt(player.getUUID(), level.dimension(), player.blockPosition());
        if (town != null && town.count(BuildingType.HANGING_GARDENS) == 0) {
            TownManager.buildInstantly(level, town, BuildingType.HANGING_GARDENS, origin, rotation);
        } else {
            WonderPlans.blueprint(WonderPlans.GARDENS).placeAll(level, origin, rotation);
            GardenBook book = GardenBook.of(source.getServer());
            book.strays.add(new GardenBook.Stray(UUID.randomUUID(), level.dimension(), origin, rotation));
            book.save(source.getServer());
        }
        source.sendSuccess(() -> Component.translatable("gardens.kingdomsatwar.command.built"), true);
        return 1;
    }

    private static int bloom(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Garden garden = GardenSites.around(player);
        if (garden == null) {
            return fail(source, "none");
        }
        for (Bloom bloom : Bloom.ALL) {
            if (bloom.getSerializedName().equals(name)) {
                if (garden.has(bloom)) {
                    return fail(source, "there");
                }
                garden.receive(player, bloom);
                return 1;
            }
        }
        return fail(source, "which");
    }

    private static int all(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Garden garden = GardenSites.around(player);
        if (garden == null) {
            return fail(source, "none");
        }
        List<Bloom> missing = Bloom.ALL.stream().filter(b -> !garden.has(b)).toList();
        garden.fill(missing, new GardenBook.Giver(player.getUUID(), player.getGameProfile().name()));
        source.sendSuccess(() -> Component.translatable("gardens.kingdomsatwar.command.all"), true);
        return Math.max(1, missing.size());
    }

    private static int empty(CommandSourceStack source) throws CommandSyntaxException {
        Garden garden = GardenSites.around(source.getPlayerOrException());
        if (garden == null) {
            return fail(source, "none");
        }
        garden.clear();
        source.sendSuccess(() -> Component.translatable("gardens.kingdomsatwar.command.empty"), true);
        return 1;
    }
}
