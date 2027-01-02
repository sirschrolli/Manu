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
                .then(Commands.literal("reiche").executes(context -> feud(context.getSource())))
                .then(Commands.literal("schlacht").executes(context -> battle(context.getSource())))
                .then(Commands.literal("pluendern").executes(context -> plunder(context.getSource())))
                .then(Commands.literal("fluechtlinge").executes(context -> refugees(context.getSource())))
                .then(Commands.literal("ring").executes(context -> start(context.getSource(), Stage.SIEGE)))
                .then(Commands.literal("belagern").executes(context -> besiege(context.getSource(), ""))
                        .then(Commands.literal("zug").executes(context -> besiege(context.getSource(), "zug")))
                        .then(Commands.literal("ausfall").executes(context -> besiege(context.getSource(), "ausfall")))
                        .then(Commands.literal("hunger").executes(context -> besiege(context.getSource(), "hunger")))
                        .then(Commands.literal("fahne").executes(context -> besiege(context.getSource(), "fahne"))))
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
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.war." + (stage == Stage.COUNCIL ? "council" : stage == Stage.CAMP || stage == Stage.SIEGE ? "camp" : "assault")), true);
        return 1;
    }

    /** Das nächste Dorf geht in Flammen auf, auch wenn man es schon kennt (seit Teil 10). */
    private static int plunder(CommandSourceStack source) throws CommandSyntaxException {
        io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins.force(source.getServer().overworld(), source.getPlayerOrException().blockPosition());
        source.sendSuccess(() -> Component.translatable("ruin.kingdomsatwar.command.raid"), false);
        return 1;
    }

    /** Flüchtlinge kommen in die Siedlung des Spielers (seit Teil 10). */
    private static int refugees(CommandSourceStack source) throws CommandSyntaxException {
        Town town = io.github.sirschrolli.kingdomsatwar.economy.town.Towns.of(source.getServer()).ruledBy(source.getPlayerOrException().getUUID());
        if (town == null || !io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees.force(source.getServer().overworld(), town)) {
            source.sendFailure(Component.translatable("ruin.kingdomsatwar.command.town"));
            return 0;
        }
        return 1;
    }

    /** Die nächste fremde Burg belagern, auch ohne Zelte und Soldaten (seit Teil 10) – oder dort gleich etwas geschehen lassen. */
    public static int besiege(CommandSourceStack source, String what) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguer mine = null;
        for (io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguer leaguer : io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.all(level)) {
            mine = leaguer.player().equals(player.getUUID()) ? leaguer : mine;
        }
        if (mine == null && what.isEmpty()) {
            mine = io.github.sirschrolli.kingdomsatwar.war.leaguer.LeaguerTestAccess.begin(level, player, player.blockPosition());
            if (mine != null) {
                Component name = mine.realm().displayName();
                source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.leaguer.begin", name), true);
                return 1;
            }
        }
        if (mine == null) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.leaguer.none"));
            return 0;
        }
        switch (what) {
            case "zug" -> io.github.sirschrolli.kingdomsatwar.war.leaguer.LeaguerTestAccess.train(level, mine, player, null, 0.0f);
            case "ausfall" -> io.github.sirschrolli.kingdomsatwar.war.leaguer.LeaguerTestAccess.sortie(level, mine, player);
            case "hunger" -> io.github.sirschrolli.kingdomsatwar.war.leaguer.LeaguerTestAccess.stores(mine, Math.max(0.01f, mine.stores() - 1.0f));
            case "fahne" -> io.github.sirschrolli.kingdomsatwar.war.leaguer.LeaguerTestAccess.flag(level, mine, player);
            default -> {
            }
        }
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.leaguer.done"), true);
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

    /** Zwei Reiche in der Nähe geraten sofort aneinander (seit Teil 10): Boten, Aufmarsch, Feldschlacht. */
    public static int feud(CommandSourceStack source) throws CommandSyntaxException {
        io.github.sirschrolli.kingdomsatwar.war.feud.Feud feud = io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.begin(source.getServer().overworld(), source.getPlayerOrException());
        if (feud == null) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.war.no_neighbours"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.war.feud", feud.a().displayName(), feud.b().displayName()), true);
        return 1;
    }

    /** Eine Feldschlacht gleich hier vor dem Spieler (seit Teil 10). */
    public static int battle(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        Realm a = RealmMap.owner(level, player.blockPosition());
        Realm b = Realm.EISENMARK.equals(a) ? Realm.RABENSTEIN : Realm.EISENMARK;
        for (RealmMap.Site site : RealmMap.around(level, player.blockPosition(), 2)) {
            if (!site.realm().equals(a)) {
                b = site.realm();
                break;
            }
        }
        net.minecraft.world.phys.Vec3 ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0.0f, player.getYRot());
        net.minecraft.core.BlockPos field = net.minecraft.core.BlockPos.containing(player.position().add(ahead.scale(34.0)));
        io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.force(level, a, b, field, player.getYRot());
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.war.battle"), true);
        return 1;
    }

    public static int stop(CommandSourceStack source) {
        io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.reset(source.getServer().overworld());
        io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.reset(source.getServer().overworld());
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
