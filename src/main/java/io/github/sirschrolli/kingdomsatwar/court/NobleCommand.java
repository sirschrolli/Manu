package io.github.sirschrolli.kingdomsatwar.court;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /kaw adel}: das Blatt mit den Adelshäusern (und der Verschwörung); mit Cheats ein Haus schwören lassen, seine Treue setzen, eine Verschwörung, ein Treffen oder Attentäter rufen. */
public final class NobleCommand {
    private static final SuggestionProvider<CommandSourceStack> HOUSES = (context, builder) -> SharedSuggestionProvider.suggest(Nobles.HOUSES.stream().map(Nobles.House::id), builder);

    private NobleCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> create() {
        return Commands.literal("adel").executes(context -> {
                    Nobles.show(context.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("schwur").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("haus", StringArgumentType.word()).suggests(HOUSES).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Nobles.swear(player, StringArgumentType.getString(context, "haus"), player.position());
                    Nobles.show(player);
                    return 1;
                })))
                .then(Commands.literal("treue").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("haus", StringArgumentType.word()).suggests(HOUSES)
                        .then(Commands.argument("wert", IntegerArgumentType.integer(0, 100)).executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            Nobles.loyalty(context.getSource().getServer(), player.getUUID(), StringArgumentType.getString(context, "haus"), IntegerArgumentType.getInteger(context, "wert"));
                            Nobles.show(player);
                            return 1;
                        }))))
                .then(Commands.literal("verschwoerung").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> tell(context.getSource(), Plots.force(context.getSource().getPlayerOrException()))))
                .then(Commands.literal("treffen").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> tell(context.getSource(), Plots.forceWhisper(context.getSource().getPlayerOrException()))))
                .then(Commands.literal("attentat").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> tell(context.getSource(), Plots.forceStrike(context.getSource().getPlayerOrException()))));
    }

    private static int tell(CommandSourceStack source, boolean done) {
        if (!done) {
            source.sendFailure(Component.translatable("plot.kingdomsatwar.command.failed").withStyle(ChatFormatting.RED));
        }
        return done ? 1 : 0;
    }
}
