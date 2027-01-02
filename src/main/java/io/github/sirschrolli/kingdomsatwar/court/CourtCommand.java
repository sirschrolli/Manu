package io.github.sirschrolli.kingdomsatwar.court;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /kaw hof}: das Gespräch wieder öffnen oder nachsehen, wie es um den eigenen Hof steht; mit Cheats neue Gäste, eine bestimmte Bitte, einen Streit oder den Herold rufen. */
public final class CourtCommand {
    private CourtCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> create() {
        return Commands.literal("hof").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (!Court.reopen(player)) {
                        Court.status(player).forEach(player::sendSystemMessage);
                    }
                    return 1;
                })
                .then(Commands.literal("neu").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Court.renew(context.getSource().getServer(), player.getUUID());
                    player.sendSystemMessage(Component.translatable("court.kingdomsatwar.command.new").withStyle(ChatFormatting.GREEN));
                    return 1;
                }))
                .then(Commands.literal("bitte").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("id", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(Pleas.ALL.stream().map(plea -> plea.id), builder))
                        .executes(context -> call(context.getSource().getPlayerOrException(), "plea:" + StringArgumentType.getString(context, "id")))))
                .then(Commands.literal("streit").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("id", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(Trials.ALL.stream().map(Trials.Trial::id), builder))
                        .executes(context -> call(context.getSource().getPlayerOrException(), "trial:" + StringArgumentType.getString(context, "id")))))
                .then(Commands.literal("herold").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Heralds.force(player.level(), player, player.blockPosition(), Component.translatable("court.kingdomsatwar.command.here"), "castle",
                            io.github.sirschrolli.kingdomsatwar.war.Realm.RABENSTEIN.shortName());
                    return 1;
                }));
    }

    private static int call(ServerPlayer player, String id) {
        Court.renew(player.level().getServer(), player.getUUID(), id);
        player.sendSystemMessage(Component.translatable("court.kingdomsatwar.command.new").withStyle(ChatFormatting.GREEN));
        return 1;
    }
}
