package io.github.sirschrolli.kingdomsatwar.embassy;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Zum Ausprobieren, nur mit Cheats: {@code /kaw gesandte <reich>} schickt gleich eine Gesandtschaft, {@code /kaw gesandte muendel <reich>} ein Mündel, {@code /kaw gesandte sperre <reich>} verhängt eine
 * Handelssperre (noch einmal: Sie drückt mehr), {@code /kaw gesandte schmuggler <reich>} schickt Schmuggler los, {@code /kaw gesandte aus}: Alle sind fort.
 */
public final class EmbassyCommand {
    private EmbassyCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> create() {
        return Commands.literal("gesandte").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("aus").executes(context -> {
                    Embassies.reset(context.getSource().getServer());
                    Wards.reset(context.getSource().getServer());
                    Gifts.reset(context.getSource().getServer());
                    Smugglers.stop();
                    Embargoes.reset(context.getSource().getServer());
                    context.getSource().sendSuccess(() -> Component.translatable("embassy.kingdomsatwar.command.off"), true);
                    return 1;
                }))
                .then(Commands.literal("sperre").then(realm().executes(context -> {
                    // (gibt es sie schon, drückt sie gleich um 40 mehr)
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    Realm realm = Realm.byId(StringArgumentType.getString(context, "reich"));
                    if (town(host) == null) {
                        return no(context);
                    }
                    if (Embargoes.pressure(host.level().getServer(), host.getUUID(), realm) < 0) {
                        Embargoes.impose(host.level(), host.getUUID(), realm);
                    } else {
                        Embargoes.press(host.level().getServer(), host.getUUID(), realm, 40);
                    }
                    context.getSource().sendSuccess(() -> Component.translatable("embassy.kingdomsatwar.command.embargo", realm.shortName(),
                            Embargoes.pressure(host.level().getServer(), host.getUUID(), realm)), true);
                    return 1;
                })))
                .then(Commands.literal("schmuggler").then(realm().executes(context -> {
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    Town town = town(host);
                    if (town == null || !Smugglers.cast(host.getUUID()).isEmpty()
                            || !Smugglers.send(host, town, Realm.byId(StringArgumentType.getString(context, "reich")), host.getRandom().nextDouble() * Math.PI * 2.0)) {
                        return no(context);
                    }
                    context.getSource().sendSuccess(() -> Component.translatable("embassy.kingdomsatwar.command.smugglers"), true);
                    return 1;
                })))
                .then(Commands.literal("muendel").then(realm().executes(context -> {
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    Realm realm = Realm.byId(StringArgumentType.getString(context, "reich"));
                    if (town(host) == null || Wards.binds(host.level(), realm, host.getUUID())) {
                        return no(context);
                    }
                    String name = Wards.take(host.level(), host.getUUID(), realm);
                    context.getSource().sendSuccess(() -> Component.translatable("embassy.kingdomsatwar.command.ward", name, realm.shortName()), true);
                    return 1;
                })))
                .then(realm().executes(context -> {
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    Realm realm = Realm.byId(StringArgumentType.getString(context, "reich"));
                    Town town = town(host);
                    if (town == null || !Embassies.stage(host.getUUID()).isEmpty() || !Embassies.send(host, town, realm, false)) {
                        return no(context);
                    }
                    context.getSource().sendSuccess(() -> Component.translatable("embassy.kingdomsatwar.command.sent", realm.shortName()), true);
                    return 1;
                }));
    }

    private static int no(CommandContext<CommandSourceStack> context) {
        context.getSource().sendFailure(Component.translatable("embassy.kingdomsatwar.command.no"));
        return 0;
    }

    private static @org.jspecify.annotations.Nullable Town town(ServerPlayer host) throws CommandSyntaxException {
        Town town = Towns.of(host.level().getServer()).byOwner(host.getUUID());
        return town != null && town.hasBanner() && host.level().dimension().equals(town.dimension()) ? town : null;
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> realm() {
        return Commands.argument("reich", StringArgumentType.word()).suggests((context, builder) ->
                SharedSuggestionProvider.suggest(RealmState.of(context.getSource().getServer().overworld()).known().stream().map(Realm::id), builder));
    }
}
