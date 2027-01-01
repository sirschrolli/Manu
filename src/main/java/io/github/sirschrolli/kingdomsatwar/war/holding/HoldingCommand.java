package io.github.sirschrolli.kingdomsatwar.war.holding;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.Comparator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * {@code /kaw burg} (seit 2.0, Teil 10): die eigenen Burgen zum Anklicken. Mit Cheats: {@code nehmen} gibt dem Spieler die Burg, in der er steht, {@code tag} rechnet einen Tag ab,
 * {@code aufstand} und {@code verrat} lassen es gleich losgehen.
 */
public final class HoldingCommand {
    private HoldingCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("burg").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    player.sendSystemMessage(Holdings.list(player));
                    return 1;
                })
                .then(Commands.literal("nehmen").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> take(context.getSource())))
                .then(Commands.literal("tag").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> act(context.getSource(), 0)))
                .then(Commands.literal("aufstand").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> act(context.getSource(), 1)))
                .then(Commands.literal("verrat").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> act(context.getSource(), 2)))
                .then(Commands.argument("reich", StringArgumentType.greedyString()).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Realm realm = Realm.byId(StringArgumentType.getString(context, "reich"));
                    if (realm == null || !Holdings.open(player, realm)) {
                        context.getSource().sendFailure(Component.translatable("holding.kingdomsatwar.none"));
                        return 0;
                    }
                    return 1;
                }));
    }

    private static int take(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        RealmCastlePiece piece = player.level() == level ? RealmWar.castleAt(level, player.blockPosition()) : null;
        if (piece == null) {
            source.sendFailure(Component.translatable("holding.kingdomsatwar.command.no_castle"));
            return 0;
        }
        RealmState.of(level).lordFallen(piece.realm());
        RealmWar.conquer(level, player, piece);
        return 1;
    }

    private static @Nullable Holding nearest(ServerLevel level, ServerPlayer player) {
        RealmState state = RealmState.of(level);
        return Holdings.by(level, player.getUUID()).stream().min(Comparator.comparingDouble(holding -> {
            BlockPos center = state.castle(holding.realm);
            return center == null ? Double.MAX_VALUE : center.distSqr(player.blockPosition());
        })).orElse(null);
    }

    private static int act(CommandSourceStack source, int what) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        Holding holding = nearest(level, player);
        if (holding == null) {
            source.sendFailure(Component.translatable("holding.kingdomsatwar.none"));
            return 0;
        }
        if (what == 0) {
            holding.day--;
            holding.since--;
            Holdings.newDay(level, holding, Holdings.day(level));
            Holdings.open(player, holding.realm);
        } else if (!holding.risen) {
            if (what == 2 && (holding.steward == null || holding.steward.kind() != StewardKind.LORD)) {
                if (holding.steward != null) {
                    Holdings.obey(level, holding, player, Holdings.DISMISS, 0);
                }
                RealmState.of(level).throne(holding.realm).fate = RealmState.Fate.PARDONED;
                Holdings.obey(level, holding, player, Holdings.APPOINT, StewardKind.LORD.ordinal());
            }
            Uprisings.rise(level, holding, what == 2);
        }
        Holdings.save(level);
        return 1;
    }
}
