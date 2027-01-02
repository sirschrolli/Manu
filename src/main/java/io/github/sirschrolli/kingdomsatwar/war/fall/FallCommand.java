package io.github.sirschrolli.kingdomsatwar.war.fall;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feud;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Zum Ausprobieren, nur mit Cheats: {@code /kaw thronstreit} – das nächste kleinere Reich zerbricht, und vor seiner Burg kommt es gleich zur Schlacht; {@code /kaw thronstreit sturz} – der Anwärter hat
 * schon gewonnen und hält Einzug, sobald jemand in die Burg kommt; {@code /kaw thronstreit halt [0 bis 100]} – wie fest es steht.
 */
public final class FallCommand {
    private FallCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("thronstreit").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> strife(context.getSource()))
                .then(Commands.literal("sturz").executes(context -> fall(context.getSource())))
                .then(Commands.literal("halt").executes(context -> hold(context.getSource(), -1))
                        .then(Commands.argument("wert", IntegerArgumentType.integer(0, 100)).executes(context -> hold(context.getSource(), IntegerArgumentType.getInteger(context, "wert")))));
    }

    /** Das nächste kleinere Reich, dessen Burg schon einmal jemand gesehen hat. */
    private static @Nullable Realm nearest(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        if (player.level() == level) {
            for (RealmMap.Site site : RealmMap.around(level, player.blockPosition(), 2)) {
                if (RealmState.of(level).castle(site.realm()) != null) {
                    return site.realm();
                }
            }
        }
        source.sendFailure(Component.translatable("fall.kingdomsatwar.command.none"));
        return null;
    }

    private static int strife(CommandSourceStack source) throws CommandSyntaxException {
        Realm realm = nearest(source);
        ServerLevel level = source.getServer().overworld();
        if (realm == null) {
            return 0;
        }
        Feud feud = Strifes.ready(level, realm) ? Strifes.begin(level, realm) : null;
        if (feud == null || feud.field() == null) {
            source.sendFailure(Component.translatable("fall.kingdomsatwar.command.busy", realm.shortName()));
            return 0;
        }
        Feuds.hasten(level, feud, 900L);
        source.sendSuccess(() -> Component.translatable("fall.kingdomsatwar.command.begins", realm.shortName(), feud.a().shortName(), feud.field().getX() + " / " + feud.field().getZ()), true);
        return 1;
    }

    private static int fall(CommandSourceStack source) throws CommandSyntaxException {
        Realm realm = nearest(source);
        ServerLevel level = source.getServer().overworld();
        if (realm == null) {
            return 0;
        }
        if (!Strifes.ready(level, realm)) {
            source.sendFailure(Component.translatable("fall.kingdomsatwar.command.busy", realm.shortName()));
            return 0;
        }
        Realm now = Successions.pretender(level, realm);
        Successions.fall(level, realm, now, Hold.trouble(level, realm).ordinal());
        source.sendSuccess(() -> Component.translatable("fall.kingdomsatwar.command.fallen", realm.shortName(), now.displayName()), true);
        return 1;
    }

    private static int hold(CommandSourceStack source, int value) throws CommandSyntaxException {
        Realm realm = nearest(source);
        ServerLevel level = source.getServer().overworld();
        if (realm == null) {
            return 0;
        }
        if (value >= 0) {
            Hold.set(level, realm, value, Hold.trouble(level, realm));
        }
        source.sendSuccess(() -> Component.translatable("fall.kingdomsatwar.command.hold", realm.shortName(), Hold.of(level, realm),
                Component.translatable("fall.kingdomsatwar.hold." + Hold.mood(level, realm).id())), false);
        return Math.max(1, Hold.of(level, realm));
    }
}
