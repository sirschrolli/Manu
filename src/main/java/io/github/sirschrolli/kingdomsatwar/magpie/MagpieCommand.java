package io.github.sirschrolli.kingdomsatwar.magpie;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Zum Ausprobieren, nur mit Cheats: {@code /kaw diebe} – jetzt gleich schleichen sie in die eigene Siedlung; {@code /kaw diebe nest} – wo ihr Nest ist (oder sein wird); {@code /kaw diebe hier} –
 * es entsteht an Ort und Stelle; {@code /kaw diebe fertig} – der Auftrag ist erledigt; {@code /kaw diebe neu} – alles, was man mit ihnen erlebt hat, ist vergessen.
 */
public final class MagpieCommand {
    private MagpieCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("diebe").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> come(context.getSource()))
                .then(Commands.literal("nest").executes(context -> where(context.getSource())))
                .then(Commands.literal("hier").executes(context -> here(context.getSource())))
                .then(Commands.literal("fertig").executes(context -> done(context.getSource())))
                .then(Commands.literal("neu").executes(context -> anew(context.getSource())));
    }

    private static int fail(CommandSourceStack source, String key) {
        source.sendFailure(Component.translatable("magpie.kingdomsatwar.command." + key));
        return 0;
    }

    private static int come(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Town town = Towns.of(source.getServer()).byOwner(player.getUUID());
        if (town == null || !town.hasBanner() || !town.dimension().equals(player.level().dimension()) || !town.banner().closerToCenterThan(player.position(), town.radius() + 40.0)) {
            return fail(source, "no_town");
        }
        if (!Heists.crew(player.getUUID()).isEmpty()) {
            return fail(source, "busy");
        }
        if (!Heists.send(player.level(), player.getUUID(), town, player.getRandom().nextDouble() * Math.PI * 2.0)) {
            return fail(source, "nothing");
        }
        source.sendSuccess(() -> Component.translatable("magpie.kingdomsatwar.command.come"), true);
        return 1;
    }

    private static int where(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        Guild guild = Guild.of(source.getServer(), player.getUUID());
        if (player.level() != level || !Nest.seek(level, guild, player.blockPosition())) {
            return fail(source, "no_place");
        }
        Guild.save(source.getServer());
        BlockPos nest = guild.nest;
        source.sendSuccess(() -> Component.translatable("magpie.kingdomsatwar.command.nest", nest.getX(), nest.getZ()), false);
        return 1;
    }

    private static int here(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        // ein Stück vor ihm, damit er nicht im Stamm steht
        BlockPos planned = player.blockPosition().offset(0, 0, -26);
        BlockPos root = player.level() != level || !NestSite.loaded(level, planned) ? null : Nest.settle(level, planned);
        if (root == null) {
            return fail(source, "no_place");
        }
        Nest.build(level, player.getUUID(), root);
        source.sendSuccess(() -> Component.translatable("magpie.kingdomsatwar.command.nest", root.getX(), root.getZ()), true);
        return 1;
    }

    private static int done(CommandSourceStack source) throws CommandSyntaxException {
        Guild guild = Guild.of(source.getServer(), source.getPlayerOrException().getUUID());
        if (guild.job == null) {
            return fail(source, "no_job");
        }
        guild.job = new Guild.Job(guild.job.kind(), guild.job.realm(), PlayerRealms.day(source.getServer()), guild.job.works(), guild.job.reward());
        Guild.save(source.getServer());
        source.sendSuccess(() -> Component.translatable("magpie.kingdomsatwar.job.back"), false);
        return 1;
    }

    private static int anew(CommandSourceStack source) throws CommandSyntaxException {
        Guild.book(source.getServer()).guilds.remove(source.getPlayerOrException().getUUID());
        Guild.save(source.getServer());
        source.sendSuccess(() -> Component.translatable("magpie.kingdomsatwar.command.anew"), true);
        return 1;
    }
}
