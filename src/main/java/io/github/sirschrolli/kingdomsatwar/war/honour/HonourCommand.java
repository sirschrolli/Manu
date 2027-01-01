package io.github.sirschrolli.kingdomsatwar.war.honour;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import java.util.Comparator;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /kaw triumph} beginnt den Triumphzug nach einem Sieg (seit 2.0, Teil 10). Mit Cheats: {@code /kaw triumph sieg} schenkt einen Sieg, den man feiern kann, und
 * {@code /kaw orden krone|schild|baer|schwerter|turm} lässt den nächsten eigenen Soldaten eine Heldentat vollbringen.
 */
public final class HonourCommand {
    private static final String[] NAMES = {"krone", "schild", "baer", "schwerter", "turm"};

    private HonourCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> triumph() {
        return Commands.literal("triumph").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Component missing = Triumph.start(player);
                    if (missing != null) {
                        player.sendSystemMessage(missing.copy().withStyle(ChatFormatting.RED));
                        return 0;
                    }
                    return 1;
                })
                .then(Commands.literal("sieg").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Triumph.victory(context.getSource().getServer(), player.getUUID(), io.github.sirschrolli.kingdomsatwar.war.Realm.RABENSTEIN.shortName());
                    if (!Triumph.waits(context.getSource().getServer(), player.getUUID())) {
                        context.getSource().sendFailure(Component.translatable("triumph.kingdomsatwar.no_town"));
                        return 0;
                    }
                    return 1;
                }));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> medal() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("orden").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        for (Deed deed : Deed.values()) {
            root.then(Commands.literal(NAMES[deed.ordinal()]).executes(context -> earn(context.getSource(), deed)));
        }
        return root;
    }

    private static int earn(CommandSourceStack source, Deed deed) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        SoldierEntity man = SoldierEntity.soldiersOf(player, 24.0).stream().filter(s -> ((s.medals() | s.deeds()) & deed.bit()) == 0)
                .min(Comparator.comparingDouble(s -> s.distanceToSqr(player))).orElse(null);
        if (man == null) {
            source.sendFailure(Component.translatable("honour.kingdomsatwar.command.nobody"));
            return 0;
        }
        Honours.earned(player.level(), man, deed, "");
        return 1;
    }
}
