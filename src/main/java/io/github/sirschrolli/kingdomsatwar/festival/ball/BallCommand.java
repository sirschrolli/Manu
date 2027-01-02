package io.github.sirschrolli.kingdomsatwar.festival.ball;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /kaw hofball}: zum Ball laden (auf dem eigenen Thron). Mit Cheats: {@code an} sofort und ohne Preis, {@code tanz} alle tanzen gleich, {@code gift|wein|streit} ein Zwischenfall,
 * {@code aus} alle gehen, {@code wohlwollen <reich> <zahl>} wie gern ein Reich den Spieler hat.
 */
public final class BallCommand {
    private BallCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> create() {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal("hofball").executes(context -> invite(context.getSource(), false));
        node.then(Commands.literal("an").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> invite(context.getSource(), true)));
        node.then(Commands.literal("tanz").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            ServerPlayer host = context.getSource().getPlayerOrException();
            return answer(context.getSource(), Balls.running(host.getUUID()) ? () -> Balls.hurry(host, 0.0) : null);
        }));
        for (String kind : List.of(BallTrouble.POISON, BallTrouble.HARMLESS, BallTrouble.QUARREL)) {
            node.then(Commands.literal(kind).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .executes(context -> answer(context.getSource(), Balls.trouble(context.getSource().getPlayerOrException(), kind) ? () -> {} : null)));
        }
        node.then(Commands.literal("aus").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            Balls.stop(context.getSource().getServer());
            context.getSource().sendSuccess(() -> Component.translatable("ball.kingdomsatwar.command.off"), true);
            return 1;
        }));
        node.then(Commands.literal("wohlwollen").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("reich", StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(RealmState.of(context.getSource().getServer().overworld()).known().stream().map(Realm::id), builder))
                .then(Commands.argument("zahl", IntegerArgumentType.integer(-Goodwill.MOST, Goodwill.MOST)).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Realm realm = Realm.byId(StringArgumentType.getString(context, "reich"));
                    Goodwill.set(player.level(), realm, player.getUUID(), IntegerArgumentType.getInteger(context, "zahl"));
                    context.getSource().sendSuccess(() -> Component.translatable("goodwill.kingdomsatwar.now", realm.shortName(), Goodwill.mood(player.level(), realm, player.getUUID()).displayName()), true);
                    return 1;
                }))));
        return node;
    }

    private static int invite(CommandSourceStack source, boolean force) throws CommandSyntaxException {
        Component why = Balls.invite(source.getPlayerOrException(), force);
        if (why != null) {
            source.sendFailure(why);
            return 0;
        }
        return 1;
    }

    private static int answer(CommandSourceStack source, @org.jspecify.annotations.Nullable Runnable what) {
        if (what == null) {
            source.sendFailure(Component.translatable("ball.kingdomsatwar.command.none"));
            return 0;
        }
        what.run();
        return 1;
    }
}
