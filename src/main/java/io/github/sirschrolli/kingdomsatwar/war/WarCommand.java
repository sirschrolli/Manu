package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Stage;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * {@code /kaw krieg} (seit 2.0, nur mit Cheats): die geplanten Kriege ausprobieren, ohne erst mächtig zu werden. {@code rat} ruft die Herrscher
 * zusammen, {@code lager} schlägt gleich das Heerlager auf, {@code angriff} lässt sie sofort anrücken, {@code weiter} bringt den laufenden
 * Krieg zur nächsten Stufe, {@code stop} sagt ihn ab. Die Reiche, die mitmachen, erklären dafür den Krieg.
 */
public final class WarCommand {
    /** So viele Krieger kommen, wenn der Befehl sie ruft. */
    private static final int MEN = 160;

    private WarCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("krieg").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> start(context.getSource(), Stage.COUNCIL))
                .then(Commands.literal("rat").executes(context -> start(context.getSource(), Stage.COUNCIL)))
                .then(Commands.literal("lager").executes(context -> start(context.getSource(), Stage.CAMP)))
                .then(Commands.literal("angriff").executes(context -> start(context.getSource(), Stage.ASSAULT)))
                .then(Commands.literal("weiter").executes(context -> next(context.getSource())))
                .then(Commands.literal("stop").executes(context -> stop(context.getSource())));
    }

    /** Beginnt einen Krieg gegen die Siedlung des Spielers, gleich in dieser Stufe. */
    public static int start(CommandSourceStack source, Stage stage) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        Town town = town(source, player);
        if (town == null) {
            return 0;
        }
        if (WarPlans.against(level, town.id()) != null) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.war.running"));
            return 0;
        }
        List<Realm> allies = allies(level, player);
        if (allies.isEmpty()) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.raid.conquered"));
            return 0;
        }
        War war = stage == Stage.COUNCIL ? WarPlans.call(level, player, town, Math.max(Threat.COUNCIL + 40, Threat.of(level, player, town)))
                : WarPlans.force(level, player.getUUID(), town, allies, stage, MEN);
        if (war == null) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.raid.no_room"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.war." + (stage == Stage.COUNCIL ? "council" : stage == Stage.CAMP ? "camp" : "assault")), true);
        return 1;
    }

    /** Der Krieg gegen die eigene Siedlung kommt sofort in die nächste Stufe. */
    public static int next(CommandSourceStack source) throws CommandSyntaxException {
        Town town = town(source, source.getPlayerOrException());
        War war = town == null ? null : WarPlans.against(source.getServer().overworld(), town.id());
        if (war == null) {
            if (town != null) {
                source.sendFailure(Component.translatable("command.kingdomsatwar.war.none"));
            }
            return 0;
        }
        WarPlans.hurry(source.getServer().overworld(), war);
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.war.next"), true);
        return 1;
    }

    public static int stop(CommandSourceStack source) {
        WarPlans.reset(source.getServer().overworld());
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.war.stopped"), true);
        return 1;
    }

    private static @Nullable Town town(CommandSourceStack source, ServerPlayer player) {
        Town town = Towns.of(source.getServer()).byOwner(player.getUUID());
        if (town == null || !town.hasBanner() || town.dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.raid.no_town"));
            return null;
        }
        return town;
    }

    /** Wer mitmacht: die verfeindeten Reiche, dazu so viele der vier großen, dass es drei sind (sie erklären den Krieg). */
    private static List<Realm> allies(ServerLevel level, ServerPlayer player) {
        RealmState realms = RealmState.of(level);
        List<Realm> out = new ArrayList<>(WarPlans.hostile(level, player.getUUID()));
        while (out.size() > 3) {
            out.removeLast();
        }
        boolean declared = false;
        for (Realm realm : List.of(Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS, Realm.SILBERAU)) {
            if (out.size() < 3 && !out.contains(realm) && !realms.isConquered(realm) && !realms.isLordFallen(realm)) {
                realms.declareWar(realm, player.getUUID());
                declared = true;
                out.add(realm);
            }
        }
        if (declared) {
            realms.save(level);
        }
        return out;
    }
}
