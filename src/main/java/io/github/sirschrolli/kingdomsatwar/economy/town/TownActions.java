package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.item.BlueprintItem;
import io.github.sirschrolli.kingdomsatwar.network.OpenTownPayload;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import org.jspecify.annotations.Nullable;

/** Was im Stadtfenster angeklickt wurde – auf dem Server ausgeführt und noch einmal geprüft. */
public final class TownActions {
    public static final int HIRE = 0;
    public static final int BLUEPRINT = 1;
    public static final int RENAME = 2;
    public static final int QUEEN = 3;
    public static final int DISMISS = 4;
    public static final int CANCEL = 5;
    public static final int REFRESH = 6;
    /** Dragon Architect: die eigenen Baupläne schicken. */
    public static final int PLANS = 7;
    /** Dragon Architect: eine Abschrift eines eigenen Plans nehmen ({@code text} = Kennung). */
    public static final int TAKE_PLAN = 8;
    /** Dragon Architect: einen eigenen Plan löschen ({@code text} = Kennung). */
    public static final int DELETE_PLAN = 9;
    /** Dragon Architect: einen Vermessungsstab nehmen. */
    public static final int TAKE_ROD = 10;
    /** Bauweise einer Baustelle umschalten ({@code arg} = Nummer der Baustelle). */
    public static final int FAST = 11;
    /** Dragon Architect: die Schematiken in den Ordnern des Servers schicken. */
    public static final int IMPORT_LIST = 12;
    /** Dragon Architect: eine Schematik als eigenen Plan einlesen ({@code text} = Kennung der Datei). */
    public static final int IMPORT = 13;
    /** Dragon Architect: einen eigenen Plan als .litematic, .schem und .nbt ablegen ({@code text} = Kennung des Plans). */
    public static final int EXPORT = 14;
    /** Der Herr ernennt einen Spieler am Banner zum Mitregenten ({@code text} = sein Name). */
    public static final int APPOINT = 15;
    /** Der Herr setzt einen Mitregenten ab – oder ein Mitregent legt sein Amt nieder ({@code text} = sein Name). */
    public static final int DEPOSE = 16;
    /**
     * Seit 3.0.3: Der Herr verhandelt mit dem Reich eines anderen Spielers ({@code arg} = {@link
     * io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action}, {@code text} = Kennung von dessen Siedlung).
     */
    public static final int REALM = 17;
    /** Seit 3.0.4, Herrschaft: die Steuer festsetzen ({@code arg} = {@link io.github.sirschrolli.kingdomsatwar.war.ReignState.Tax}). */
    public static final int TAX = 18;
    /** Einen Erlass verkünden ({@code arg} = {@link io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree}). */
    public static final int DECREE = 19;
    /** Die Stadtkasse leeren. */
    public static final int TREASURY = 20;
    /** Den Heerbann rufen. */
    public static final int LEVY = 21;
    /** Einen Spion schicken ({@code arg} = {@link io.github.sirschrolli.kingdomsatwar.war.ReignState.Mission}, {@code text} = Reich). */
    public static final int SPY = 22;

    /** Wie weit man vom Banner weg sein darf, solange das Fenster offen ist. */
    public static final double RANGE = 16.0;

    private TownActions() {}

    /** Öffnet (oder erneuert) das Stadtfenster für einen Spieler. */
    public static void open(ServerPlayer player, Town town, BlockPos banner) {
        open(player, town, banner, null, true);
    }

    private static void open(ServerPlayer player, Town town, BlockPos banner, @Nullable Component notice, boolean good) {
        io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player, new OpenTownPayload(banner, TownView.of(player, town), Optional.ofNullable(notice), good));
    }

    public static void handle(ServerPlayer player, BlockPos banner, int action, int arg, String text) {
        Towns towns = Towns.of(player.level().getServer());
        Town town = towns.byBanner(player.level().dimension(), banner);
        if (town == null || player.distanceToSqr(banner.getX() + 0.5, banner.getY(), banner.getZ() + 0.5) > RANGE * RANGE) {
            return;
        }
        // Herr oder Mitregent: darf verwalten (anheuern, entlassen, bauen, Baustellen ändern)
        boolean owner = town.mayManage(player.getUUID());
        Component notice = null;
        boolean good = true;
        switch (action) {
            case HIRE -> {
                if (arg >= 0 && arg < Profession.values().length) {
                    Profession profession = Profession.values()[arg];
                    TownManager.HireResult result = TownManager.hire(player, town, profession);
                    good = result == TownManager.HireResult.HIRED;
                    notice = good ? Component.translatable("gui.kingdomsatwar.town.notice.hired", Component.translatable(profession.translationKey()))
                            : Component.translatable(result.key());
                }
            }
            case BLUEPRINT -> {
                if (owner && arg >= 0 && arg < BuildingType.values().length && !BuildingType.values()[arg].custom()) {
                    BuildingType type = BuildingType.values()[arg];
                    if (town.tier().ordinal() < type.tier().ordinal()) {
                        good = false;
                        notice = Component.translatable(TownManager.PlaceResult.TIER.key());
                    } else {
                        player.getInventory().placeItemBackInInventory(type.castle() ? BlueprintItem.castle(town, 0)
                                : BlueprintItem.random(type, player.getRandom()), Prediction.SERVER_ONLY);
                        notice = Component.translatable("message.kingdomsatwar.town.blueprint_taken", Component.translatable(type.translationKey()));
                    }
                }
            }
            case RENAME -> {
                String before = town.name();
                TownManager.rename(player, town, text);
                if (!before.equals(town.name())) {
                    notice = Component.translatable("gui.kingdomsatwar.town.notice.renamed", Component.literal(town.name()));
                }
            }
            case QUEEN -> TownManager.setQueen(player, town, arg == 1);
            case DISMISS -> {
                List<Town.Resident> residents = town.residents();
                if (owner && arg >= 0 && arg < residents.size()) {
                    Town.Resident r = residents.get(arg);
                    TownManager.dismiss(player, town, r.entity());
                    notice = Component.translatable("gui.kingdomsatwar.town.notice.dismissed", Component.literal(r.name()));
                }
            }
            case CANCEL -> {
                if (owner && arg >= 0 && arg < town.projects().size()) {
                    Component name = TownManager.name(town.projects().get(arg));
                    TownManager.cancelProject(player, town, arg);
                    notice = Component.translatable("gui.kingdomsatwar.town.notice.cancelled", name);
                }
            }
            case PLANS -> io.github.sirschrolli.kingdomsatwar.architect.Architect.sendList(player);
            case TAKE_PLAN -> {
                io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info =
                        io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.of(player.level().getServer()).info(text);
                good = info != null && io.github.sirschrolli.kingdomsatwar.architect.Architect.copy(player, text);
                notice = good ? Component.translatable("message.kingdomsatwar.town.blueprint_taken", Component.literal(info.name()))
                        : Component.translatable("gui.kingdomsatwar.town.plans.no_paper");
            }
            case DELETE_PLAN -> {
                io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info =
                        io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.of(player.level().getServer()).info(text);
                if (info != null && io.github.sirschrolli.kingdomsatwar.architect.Architect.delete(player, text)) {
                    notice = Component.translatable("gui.kingdomsatwar.town.plans.deleted", Component.literal(info.name()));
                }
                io.github.sirschrolli.kingdomsatwar.architect.Architect.sendList(player);
            }
            case TAKE_ROD -> {
                if (owner) {
                    io.github.sirschrolli.kingdomsatwar.architect.Architect.giveRod(player);
                    notice = Component.translatable("gui.kingdomsatwar.town.plans.rod_taken");
                }
            }
            case IMPORT_LIST -> io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player,
                    new io.github.sirschrolli.kingdomsatwar.network.ImportListPayload(
                            io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.list(player.level().getServer()),
                            "schematics"));
            case IMPORT -> {
                var result = io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.importFile(player, text);
                good = result.plan() != null;
                notice = good ? (result.unknown() > 0
                        ? Component.translatable("gui.kingdomsatwar.town.import.done_unknown", Component.literal(result.plan().name()), result.unknown())
                        : Component.translatable("gui.kingdomsatwar.town.import.done", Component.literal(result.plan().name())))
                        : Component.translatable("gui.kingdomsatwar.town.import.error." + result.error(),
                                io.github.sirschrolli.kingdomsatwar.architect.PlanScan.MAX_WIDTH,
                                io.github.sirschrolli.kingdomsatwar.architect.PlanScan.MAX_HEIGHT);
                io.github.sirschrolli.kingdomsatwar.architect.Architect.sendList(player);
            }
            case EXPORT -> {
                io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info =
                        io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.of(player.level().getServer()).info(text);
                if (info != null && info.author().equals(player.getUUID())) {
                    var files = io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.export(player, info);
                    good = !files.isEmpty();
                    notice = Component.translatable(good ? "gui.kingdomsatwar.town.export.done" : "gui.kingdomsatwar.town.export.failed",
                            Component.literal(info.name()));
                    if (good) {
                        java.nio.file.Path game = player.level().getServer().getServerDirectory().toAbsolutePath().normalize();
                        for (java.nio.file.Path f : files) {
                            java.nio.file.Path abs = f.toAbsolutePath().normalize();
                            String shown = abs.startsWith(game) ? game.relativize(abs).toString().replace('\\', '/') : abs.getFileName().toString();
                            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.architect.exported", shown)
                                    .withStyle(net.minecraft.ChatFormatting.GRAY));
                        }
                    }
                }
            }
            case APPOINT -> {
                ServerPlayer friend = player.level().getServer().getPlayerList().getPlayerByName(text);
                TownManager.CouncilResult result = friend == null ? TownManager.CouncilResult.NOT_NEAR : TownManager.appoint(player, town, friend);
                good = result == TownManager.CouncilResult.APPOINTED;
                notice = Component.translatable(result.key(), text);
            }
            case REALM -> {
                var actions = io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.values();
                java.util.UUID other;
                try {
                    other = java.util.UUID.fromString(text);
                } catch (IllegalArgumentException e) {
                    other = null;
                }
                if (other != null && arg >= 0 && arg < actions.length) {
                    var result = io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.act(player, town, other, actions[arg]);
                    good = result.success();
                    notice = result.message();
                }
            }
            case TAX, DECREE, TREASURY, LEVY, SPY -> {
                var result = switch (action) {
                    case TAX -> io.github.sirschrolli.kingdomsatwar.war.Reign.setTax(player, town, arg);
                    case DECREE -> io.github.sirschrolli.kingdomsatwar.war.Reign.setDecree(player, town, arg);
                    case TREASURY -> io.github.sirschrolli.kingdomsatwar.war.Reign.collect(player, town);
                    case LEVY -> io.github.sirschrolli.kingdomsatwar.war.Reign.levy(player, town);
                    default -> io.github.sirschrolli.kingdomsatwar.war.Reign.spy(player, town, text, arg);
                };
                good = result.success();
                notice = result.message();
            }
            case DEPOSE -> {
                Town.CoRuler ruler = town.coRulers().stream().filter(r -> r.name().equals(text)).findFirst().orElse(null);
                TownManager.CouncilResult result = ruler == null ? TownManager.CouncilResult.UNKNOWN
                        : TownManager.depose(player, town, ruler.id());
                good = result == TownManager.CouncilResult.DEPOSED;
                notice = Component.translatable(result == TownManager.CouncilResult.DEPOSED && ruler.id().equals(player.getUUID())
                        ? "gui.kingdomsatwar.town.council.resigned" : result.key(), text);
            }
            case FAST -> {
                if (owner && arg >= 0 && arg < town.projects().size()) {
                    TownManager.toggleFast(player, town, arg);
                    notice = Component.translatable(town.projects().get(arg).fast ? "gui.kingdomsatwar.town.notice.fast"
                            : "gui.kingdomsatwar.town.notice.slow", TownManager.name(town.projects().get(arg)));
                }
            }
            default -> {
            }
        }
        open(player, town, banner, notice, good);
    }
}
