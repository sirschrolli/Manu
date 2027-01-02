package io.github.sirschrolli.kingdomsatwar.event;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.army.Formation;
import io.github.sirschrolli.kingdomsatwar.block.ElementalDragonEggBlock;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.item.DragonScaleArmorItem;
import io.github.sirschrolli.kingdomsatwar.network.StartIntroPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Spielereignisse auf dem Server. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class ModGameEvents {
    /** Wie weit ein Blitzeinschlag Blitzdrachen-Eier erreicht. */
    private static final int LIGHTNING_EGG_RADIUS = 6;

    private ModGameEvents() {}

    /**
     * Beim ersten Betreten der Welt bekommt der Spieler das Erzähl-Intro zu sehen – seit 1.0 Beta 17 erst, wenn er sich entschieden hat, ob er
     * allein oder gemeinsam spielt ({@link io.github.sirschrolli.kingdomsatwar.group.Lobby}; beim gemeinsamen Start zeigt es der Warteraum
     * allen zugleich, dann kennt er es hier schon).
     */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.group.Lobby.greet(player, ModGameEvents::introduce);
        }
    }

    private static void introduce(ServerPlayer player) {
        if (!player.getData(ModAttachments.INTRO_SEEN)) {
            player.setData(ModAttachments.INTRO_SEEN, true);
            io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player, new StartIntroPayload(false));
        }
    }

    /**
     * Befehle der Mod: {@code /kaw intro} zeigt das Erzähl-Intro noch einmal; {@code /kaw army <Art> [Anzahl]}
     * (nur für Operatoren) stellt sofort Soldaten in den Dienst des Spielers. Seit 1.1.2 nach Art geordnet:
     * {@code /kaw dim <Dimension>}, {@code /kaw boss <Boss>} und {@code /kaw structure <Bauwerk>} (siehe
     * {@link io.github.sirschrolli.kingdomsatwar.command.KawLocate}).
     */
    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        var army = Commands.literal("army").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        for (SoldierType type : SoldierType.values()) {
            army.then(Commands.literal(type.id())
                    .executes(context -> summonArmy(context.getSource().getPlayerOrException(), type, 1))
                    .then(Commands.argument("count", IntegerArgumentType.integer(1, 32))
                            .executes(context -> summonArmy(context.getSource().getPlayerOrException(), type,
                                    IntegerArgumentType.getInteger(context, "count")))));
        }
        army.then(Commands.literal("xp").then(Commands.argument("amount", IntegerArgumentType.integer(1,
                io.github.sirschrolli.kingdomsatwar.army.Veterancy.total(io.github.sirschrolli.kingdomsatwar.army.Veterancy.MAX_LEVEL)))
                .executes(context -> armyExperience(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "amount")))));
        event.getDispatcher().register(Commands.literal("kaw")
                .then(Commands.literal("intro").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player, new StartIntroPayload(true));
                    return 1;
                }))
                .then(army)
                .then(io.github.sirschrolli.kingdomsatwar.command.KawLocate.bossCommand())
                .then(io.github.sirschrolli.kingdomsatwar.command.KawLocate.structureCommand())
                .then(io.github.sirschrolli.kingdomsatwar.command.DimensionCommand.command())
                .then(storyCommand())
                .then(sealCommand())
                .then(io.github.sirschrolli.kingdomsatwar.war.RealmWar.command())
                .then(io.github.sirschrolli.kingdomsatwar.war.RealmRaids.command())
                .then(io.github.sirschrolli.kingdomsatwar.war.WarCommand.command())
                .then(io.github.sirschrolli.kingdomsatwar.war.holding.HoldingCommand.command())
                .then(io.github.sirschrolli.kingdomsatwar.war.honour.HonourCommand.triumph())
                .then(io.github.sirschrolli.kingdomsatwar.war.honour.HonourCommand.medal())
                .then(io.github.sirschrolli.kingdomsatwar.court.CourtCommand.create())
                .then(io.github.sirschrolli.kingdomsatwar.court.NobleCommand.create())
                .then(io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhalePods.command())
                .then(io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.command())
                .then(io.github.sirschrolli.kingdomsatwar.group.Groups.command())
                .then(io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.command())
                .then(bloodMoonCommand())
                .then(eclipseCommand())
                .then(eruptionCommand())
                .then(constellationCommand())
                .then(wildfireCommand())
                .then(seasonCommand())
                .then(meteorCommand())
                .then(festivalCommand())
                .then(marketCommand())
                .then(crownCommand())
                .then(io.github.sirschrolli.kingdomsatwar.festival.ball.BallCommand.create())
                .then(io.github.sirschrolli.kingdomsatwar.embassy.EmbassyCommand.create())
                .then(io.github.sirschrolli.kingdomsatwar.war.fall.FallCommand.command())
                .then(io.github.sirschrolli.kingdomsatwar.magpie.MagpieCommand.command())
                .then(io.github.sirschrolli.kingdomsatwar.games.ArenaCommand.command())
                .then(io.github.sirschrolli.kingdomsatwar.gardens.GardenCommand.command())
                .then(io.github.sirschrolli.kingdomsatwar.iridia.IridiaCall.command())
                .then(fishingContestCommand())
                .then(campfireCommand()));
    }

    /**
     * {@code /kaw lagerfeuer} (seit 3.7.9, mit Cheats): Ein Wanderer schlägt gleich in der Nähe sein Lager auf (16 bis 28 Blöcke entfernt, auf
     * ebenem Boden) – nachts; am Tag zieht er sofort weiter.
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> campfireCommand() {
        return Commands.literal("lagerfeuer").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            var level = context.getSource().getLevel();
            var wanderer = io.github.sirschrolli.kingdomsatwar.campfire.Campfires.campNear(level,
                    net.minecraft.core.BlockPos.containing(context.getSource().getPosition()), level.getRandom());
            if (wanderer == null) {
                context.getSource().sendFailure(Component.translatable("command.kingdomsatwar.campfire.none"));
                return 0;
            }
            var fire = wanderer.fire();
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.campfire.camp", wanderer.getName(),
                    fire == null ? 0 : fire.getX(), fire == null ? 0 : fire.getY(), fire == null ? 0 : fire.getZ()), true);
            return 1;
        });
    }

    /**
     * {@code /kaw angelwettbewerb} (seit 3.7.8): ob heute Angelwettbewerb ist oder wann der nächste kommt; mit Cheats springt
     * {@code /kaw angelwettbewerb start} zum Morgen des nächsten (läuft heute einer, bleibt alles, wie es ist), und
     * {@code /kaw angelwettbewerb ende} beendet die laufenden gleich – mit Siegerehrung.
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> fishingContestCommand() {
        var node = Commands.literal("angelwettbewerb").executes(context -> {
            var level = context.getSource().getServer().overworld();
            if (io.github.sirschrolli.kingdomsatwar.fishing.FishingContest.open(level)) {
                context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.fishing_contest.today"), false);
                return 1;
            }
            long day = io.github.sirschrolli.kingdomsatwar.season.Seasons.day(level);
            long time = io.github.sirschrolli.kingdomsatwar.fishing.FishingContest.time(level);
            long until = io.github.sirschrolli.kingdomsatwar.fishing.FishingContest.contestDay(day)
                    && time < io.github.sirschrolli.kingdomsatwar.fishing.FishingContest.FROM ? 0
                    : io.github.sirschrolli.kingdomsatwar.fishing.FishingContest.daysUntil(day + 1) + 1;
            context.getSource().sendSuccess(() -> until == 0 ? Component.translatable("command.kingdomsatwar.fishing_contest.morning")
                    : until == 1 ? Component.translatable("command.kingdomsatwar.fishing_contest.tomorrow")
                    : Component.translatable("command.kingdomsatwar.fishing_contest.next", until), false);
            return 1;
        });
        node.then(Commands.literal("start").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            io.github.sirschrolli.kingdomsatwar.fishing.FishingContest.jump(context.getSource().getServer().overworld());
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.fishing_contest.set"), true);
            return 1;
        }));
        node.then(Commands.literal("ende").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            io.github.sirschrolli.kingdomsatwar.fishing.FishingContest.close(context.getSource().getServer().overworld());
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.fishing_contest.ended"), true);
            return 1;
        }));
        return node;
    }

    /**
     * {@code /kaw meteor [an|aus|einschlag]}: ruft für diese (oder die kommende) Nacht Sternschnuppen herbei, schickt sie fort
     * oder lässt gleich einen Meteoriten in der Nähe einschlagen (24 bis 48 Blöcke entfernt).
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> meteorCommand() {
        return Commands.literal("meteor").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> meteorShower(context.getSource(), true))
                .then(Commands.literal("an").executes(context -> meteorShower(context.getSource(), true)))
                .then(Commands.literal("aus").executes(context -> meteorShower(context.getSource(), false)))
                .then(Commands.literal("einschlag").executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    boolean falls = io.github.sirschrolli.kingdomsatwar.sky.Meteorites.fall(context.getSource().getServer().overworld(), player, 24, 48);
                    context.getSource().sendSuccess(() -> Component.translatable(falls ? "command.kingdomsatwar.meteor.fall"
                            : "command.kingdomsatwar.meteor.none"), true);
                    return falls ? 1 : 0;
                }));
    }

    /**
     * {@code /kaw fest}: welches Fest heute ist oder wann das nächste kommt; mit Cheats {@code /kaw fest an|aus} lässt die Dörfer
     * heute feiern (das Fest der Jahreszeit) oder beendet das, und {@code /kaw fest maifest|sonnwendfest|erntedankfest|lichterfest}
     * springt zum Morgen des nächsten solchen Festtags (seit 2.4.3).
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> festivalCommand() {
        var node = Commands.literal("fest").executes(context -> {
            var level = context.getSource().getServer().overworld();
            var today = io.github.sirschrolli.kingdomsatwar.festival.Festivals.today(level);
            if (today != null && io.github.sirschrolli.kingdomsatwar.festival.Festivals.time(level) < io.github.sirschrolli.kingdomsatwar.festival.Festivals.UNTIL) {
                context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.festival.today", Component.translatable(today.key())), false);
                return 1;
            }
            long day = io.github.sirschrolli.kingdomsatwar.season.Seasons.day(level);
            long until = io.github.sirschrolli.kingdomsatwar.festival.Festivals.daysUntil(day + 1) + 1;
            var next = io.github.sirschrolli.kingdomsatwar.festival.Festival.of(io.github.sirschrolli.kingdomsatwar.season.Seasons.of(day + until));
            context.getSource().sendSuccess(() -> until == 1
                    ? Component.translatable("command.kingdomsatwar.festival.tomorrow", Component.translatable(next.key()))
                    : Component.translatable("command.kingdomsatwar.festival.next", Component.translatable(next.key()), until), false);
            return 1;
        });
        node.then(Commands.literal("an").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            var level = context.getSource().getServer().overworld();
            io.github.sirschrolli.kingdomsatwar.festival.Festivals.force(level, true);
            var festival = io.github.sirschrolli.kingdomsatwar.festival.Festival.of(io.github.sirschrolli.kingdomsatwar.season.Seasons.current(level));
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.festival.on", Component.translatable(festival.key())), true);
            return 1;
        }));
        node.then(Commands.literal("aus").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            io.github.sirschrolli.kingdomsatwar.festival.Festivals.force(context.getSource().getServer().overworld(), false);
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.festival.off"), true);
            return 1;
        }));
        for (var festival : io.github.sirschrolli.kingdomsatwar.festival.Festival.values()) {
            node.then(Commands.literal(festival.command()).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                io.github.sirschrolli.kingdomsatwar.festival.Festivals.jump(context.getSource().getServer().overworld(), festival);
                context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.festival.set", Component.translatable(festival.key())), true);
                return 1;
            }));
        }
        return node;
    }

    /**
     * {@code /kaw kroenung} (seit 2.0): Wer schon König ist und auf seinem Thron sitzt, beginnt seine Feier; mit Cheats {@code an} (ohne zu warten, auch wenn noch etwas fehlt),
     * {@code nacht} (gleich das große Feuerwerk) und {@code aus}.
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> crownCommand() {
        var node = Commands.literal("kroenung").executes(context -> crowning(context.getSource(), false));
        node.then(Commands.literal("an").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> crowning(context.getSource(), true)));
        node.then(Commands.literal("nacht").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            if (!io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings.call(context.getSource().getPlayerOrException())) {
                context.getSource().sendFailure(Component.translatable("command.kingdomsatwar.crown.no_town"));
                return 0;
            }
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.crown.night"), true);
            return 1;
        }));
        node.then(Commands.literal("aus").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings.stop(context.getSource().getServer());
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.crown.off"), true);
            return 1;
        }));
        return node;
    }

    private static int crowning(net.minecraft.commands.CommandSourceStack source, boolean force) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Component why = io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings.again(source.getPlayerOrException(), force);
        if (why != null) {
            source.sendFailure(why);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.crown.on"), force);
        return 1;
    }

    /** {@code /kaw jahrmarkt}: ob heute einer ist oder wann der nächste kommt; mit Cheats {@code an|aus} sofort (wenn nötig wird es dafür Morgen) oder nicht mehr (seit 2.0). */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> marketCommand() {
        var node = Commands.literal("jahrmarkt").executes(context -> {
            var level = context.getSource().getServer().overworld();
            long until = io.github.sirschrolli.kingdomsatwar.festival.fair.Markets.daysUntil(io.github.sirschrolli.kingdomsatwar.season.Seasons.day(level) + 1) + 1;
            context.getSource().sendSuccess(() -> io.github.sirschrolli.kingdomsatwar.festival.fair.Markets.active(level) ? Component.translatable("command.kingdomsatwar.market.today")
                    : until == 1 ? Component.translatable("command.kingdomsatwar.market.tomorrow") : Component.translatable("command.kingdomsatwar.market.next", until), false);
            return 1;
        });
        node.then(Commands.literal("an").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            io.github.sirschrolli.kingdomsatwar.festival.fair.Markets.call(context.getSource().getServer().overworld());
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.market.on"), true);
            return 1;
        }));
        node.then(Commands.literal("aus").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            io.github.sirschrolli.kingdomsatwar.festival.fair.Markets.force(context.getSource().getServer().overworld(), false);
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.market.off"), true);
            return 1;
        }));
        return node;
    }

    private static int meteorShower(net.minecraft.commands.CommandSourceStack source, boolean on) {
        io.github.sirschrolli.kingdomsatwar.sky.Meteorites.force(source.getServer().overworld(), on);
        source.sendSuccess(() -> Component.translatable(on ? "command.kingdomsatwar.meteor.on" : "command.kingdomsatwar.meteor.off"), true);
        return 1;
    }

    /**
     * {@code /kaw jahreszeit}: welche Jahreszeit ist und der wievielte Tag; mit Cheats {@code /kaw jahreszeit
     * fruehling|sommer|herbst|winter} springt zum ersten Tag der nächsten solchen Jahreszeit (die Tageszeit bleibt).
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> seasonCommand() {
        var node = Commands.literal("jahreszeit").executes(context -> {
            var level = context.getSource().getServer().overworld();
            long day = io.github.sirschrolli.kingdomsatwar.season.Seasons.day(level);
            var season = io.github.sirschrolli.kingdomsatwar.season.Seasons.of(day);
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.season.now",
                    Component.translatable("season.kingdomsatwar." + season.id()), io.github.sirschrolli.kingdomsatwar.season.Seasons.dayOf(day) + 1,
                    io.github.sirschrolli.kingdomsatwar.season.Seasons.days()), false);
            return 1;
        });
        for (var season : io.github.sirschrolli.kingdomsatwar.season.Season.values()) {
            node.then(Commands.literal(season.command()).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                io.github.sirschrolli.kingdomsatwar.season.Seasons.jump(context.getSource().getServer().overworld(), season);
                context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.season.set",
                        Component.translatable("season.kingdomsatwar." + season.id())), true);
                return 1;
            }));
        }
        return node;
    }

    /** {@code /kaw blutmond [an|aus]}: ruft für diese (oder die kommende) Nacht den Blutmond herbei oder schickt ihn fort. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> bloodMoonCommand() {
        return Commands.literal("blutmond").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> bloodMoon(context.getSource(), true))
                .then(Commands.literal("an").executes(context -> bloodMoon(context.getSource(), true)))
                .then(Commands.literal("aus").executes(context -> bloodMoon(context.getSource(), false)));
    }

    /** {@code /kaw finsternis [an|aus]} (seit 3.7.0): ruft für heute (oder, ist der Vormittag vorbei, für morgen) eine Sonnenfinsternis. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> eclipseCommand() {
        return Commands.literal("finsternis").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> eclipse(context.getSource(), true))
                .then(Commands.literal("an").executes(context -> eclipse(context.getSource(), true)))
                .then(Commands.literal("aus").executes(context -> eclipse(context.getSource(), false)));
    }

    private static int eclipse(net.minecraft.commands.CommandSourceStack source, boolean on) {
        io.github.sirschrolli.kingdomsatwar.sky.Eclipse.force(source.getServer().overworld(), on);
        source.sendSuccess(() -> Component.translatable(on ? "command.kingdomsatwar.eclipse.on" : "command.kingdomsatwar.eclipse.off"), true);
        return 1;
    }

    /** {@code /kaw ausbruch} (seit 3.7.1): lässt den nächsten Vulkan (in den geladenen Chunks um die Spieler) jetzt ausbrechen. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> eruptionCommand() {
        return Commands.literal("ausbruch").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> eruption(context.getSource()));
    }

    private static int eruption(net.minecraft.commands.CommandSourceStack source) {
        net.minecraft.server.level.ServerLevel level = source.getServer().overworld();
        net.minecraft.core.BlockPos crater = io.github.sirschrolli.kingdomsatwar.volcano.Volcanoes.nearest(level,
                net.minecraft.core.BlockPos.containing(source.getPosition()));
        if (crater == null) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.volcano.none"));
            return 0;
        }
        io.github.sirschrolli.kingdomsatwar.volcano.Volcanoes.force(level, crater);
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.volcano.on", crater.getX(), crater.getY(), crater.getZ()), true);
        return 1;
    }

    /**
     * {@code /kaw sternbilder} (seit 3.7.3): welche Sternbilder heute Nacht am Himmel stehen; mit Cheats {@code /kaw sternbilder <Name>}
     * stellt eines dazu, {@code /kaw sternbilder keins} leert den Himmel, {@code /kaw sternbilder kalender} lässt wieder den Kalender
     * entscheiden (alles nur für diese Nacht).
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> constellationCommand() {
        var node = Commands.literal("sternbilder").executes(context -> {
            var level = context.getSource().getServer().overworld();
            var up = io.github.sirschrolli.kingdomsatwar.sky.Stargazing.of(io.github.sirschrolli.kingdomsatwar.sky.Stargazing.tonight(level));
            if (up.isEmpty()) {
                context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.constellations.none"), false);
            } else {
                net.minecraft.network.chat.MutableComponent names = Component.empty();
                for (int i = 0; i < up.size(); i++) {
                    names.append(i == 0 ? Component.empty() : Component.literal(", ")).append(up.get(i).displayName().withColor(up.get(i).color()));
                }
                context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.constellations.tonight", names), false);
            }
            return up.size();
        });
        for (var constellation : io.github.sirschrolli.kingdomsatwar.sky.Constellation.values()) {
            node.then(Commands.literal(constellation.command()).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                var level = context.getSource().getServer().overworld();
                io.github.sirschrolli.kingdomsatwar.sky.Stargazing.force(level,
                        io.github.sirschrolli.kingdomsatwar.sky.Stargazing.tonight(level) | constellation.bit());
                context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.constellations.added",
                        constellation.displayName()), true);
                return 1;
            }));
        }
        node.then(Commands.literal("keins").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            io.github.sirschrolli.kingdomsatwar.sky.Stargazing.force(context.getSource().getServer().overworld(), 0);
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.constellations.cleared"), true);
            return 1;
        }));
        node.then(Commands.literal("kalender").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            io.github.sirschrolli.kingdomsatwar.sky.Stargazing.force(context.getSource().getServer().overworld(), -1);
            context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.constellations.calendar"), true);
            return 1;
        }));
        return node;
    }

    /**
     * {@code /kaw waldbrand} (seit 3.7.4): ruft gleich ein Hitzegewitter herbei (eine Minute Blitze rings um die Spieler, zu jeder
     * Jahreszeit); {@code /kaw waldbrand blitz} lässt den Blitz in den nächsten Baum fahren (bis 48 Blöcke um den Rufenden).
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> wildfireCommand() {
        return Commands.literal("waldbrand").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> {
                    io.github.sirschrolli.kingdomsatwar.wildfire.ForestFires.storm(context.getSource().getServer().overworld());
                    context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.wildfire.storm"), true);
                    return 1;
                })
                .then(Commands.literal("blitz").executes(context -> {
                    net.minecraft.server.level.ServerLevel level = context.getSource().getServer().overworld();
                    net.minecraft.core.BlockPos crown = io.github.sirschrolli.kingdomsatwar.wildfire.ForestFires.nearestCrown(level,
                            net.minecraft.core.BlockPos.containing(context.getSource().getPosition()));
                    if (crown == null) {
                        context.getSource().sendFailure(Component.translatable("command.kingdomsatwar.wildfire.none"));
                        return 0;
                    }
                    io.github.sirschrolli.kingdomsatwar.wildfire.ForestFires.strikeAt(level, crown);
                    context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.wildfire.strike", crown.getX(),
                            crown.getY(), crown.getZ()), true);
                    return 1;
                }));
    }

    private static int bloodMoon(net.minecraft.commands.CommandSourceStack source, boolean on) {
        io.github.sirschrolli.kingdomsatwar.sky.BloodMoon.force(source.getServer().overworld(), on);
        source.sendSuccess(() -> Component.translatable(on ? "command.kingdomsatwar.blood_moon.on" : "command.kingdomsatwar.blood_moon.off"), true);
        return 1;
    }

    /** {@code /kaw story reset|card <Kapitel>|chronicle}: Geschichte zurücksetzen, Titelkarte zeigen, Chronik geben. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> storyCommand() {
        return Commands.literal("story").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("reset").executes(context -> {
                    io.github.sirschrolli.kingdomsatwar.story.Story.reset(context.getSource().getPlayerOrException());
                    context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.story.reset"), false);
                    return 1;
                }))
                .then(Commands.literal("card").then(Commands.argument("chapter", IntegerArgumentType.integer(0,
                        io.github.sirschrolli.kingdomsatwar.story.Chapter.values().length - 1)).executes(context -> {
                    io.github.sirschrolli.kingdomsatwar.story.Story.sendCard(context.getSource().getPlayerOrException(),
                            io.github.sirschrolli.kingdomsatwar.story.Chapter.byIndex(IntegerArgumentType.getInteger(context, "chapter")), -1);
                    return 1;
                })))
                .then(Commands.literal("chronicle").executes(context -> {
                    io.github.sirschrolli.kingdomsatwar.story.Story.giveChronicle(context.getSource().getPlayerOrException());
                    return 1;
                }));
    }

    /**
     * {@code /kaw seal}: Zustand des Siegels und Lage des Siegelkreises (anklickbar); {@code shard <Element>} gibt einen
     * Siegelsplitter, {@code insert <Element>} setzt ihn direkt ein, {@code break} lässt das Siegel brechen,
     * {@code reset} stellt alles wieder her.
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> sealCommand() {
        var shard = Commands.literal("shard");
        var insert = Commands.literal("insert");
        for (DragonType type : DragonType.values()) {
            shard.then(Commands.literal(type.id()).executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(
                        io.github.sirschrolli.kingdomsatwar.registry.ModItems.SEAL_SHARDS.get(type).get());
                player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
                return 1;
            }));
            insert.then(Commands.literal(type.id()).executes(context -> {
                boolean ok = io.github.sirschrolli.kingdomsatwar.world.SealCircle.insert(context.getSource().getLevel().getServer().overworld(), type);
                if (!ok) {
                    context.getSource().sendFailure(Component.translatable("command.kingdomsatwar.seal.insert_failed"));
                }
                return ok ? 1 : 0;
            }));
        }
        return Commands.literal("seal").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> sealStatus(context.getSource()))
                .then(shard)
                .then(insert)
                .then(Commands.literal("break").executes(context -> {
                    ServerLevel overworld = context.getSource().getServer().overworld();
                    io.github.sirschrolli.kingdomsatwar.world.SealState seal = io.github.sirschrolli.kingdomsatwar.world.SealState.of(overworld);
                    BlockPos center = io.github.sirschrolli.kingdomsatwar.world.SealCircle.center(overworld);
                    if (center == null || seal.isBroken() || seal.isBreaking()) {
                        context.getSource().sendFailure(Component.translatable("command.kingdomsatwar.seal.insert_failed"));
                        return 0;
                    }
                    seal.setCenter(center);
                    for (DragonType type : DragonType.values()) {
                        seal.insert(type);
                    }
                    seal.setBreakTicks(0);
                    seal.save(overworld);
                    return 1;
                }))
                .then(Commands.literal("reset").executes(context -> {
                    io.github.sirschrolli.kingdomsatwar.world.SealCircle.reset(context.getSource().getServer().overworld());
                    context.getSource().sendSuccess(() -> Component.translatable("command.kingdomsatwar.seal.reset"), false);
                    return 1;
                }));
    }

    private static int sealStatus(net.minecraft.commands.CommandSourceStack source) {
        ServerLevel overworld = source.getServer().overworld();
        BlockPos center = io.github.sirschrolli.kingdomsatwar.world.SealCircle.center(overworld);
        if (center == null) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.seal.none"));
            return 0;
        }
        io.github.sirschrolli.kingdomsatwar.world.SealState seal = io.github.sirschrolli.kingdomsatwar.world.SealState.of(overworld);
        Component coords = io.github.sirschrolli.kingdomsatwar.command.KawLocate.coordinates(overworld,
                io.github.sirschrolli.kingdomsatwar.command.KawPlaces.SEAL_CIRCLE,
                new io.github.sirschrolli.kingdomsatwar.command.KawPlaces.Spot(center, seal.center() != null, null));
        Component state = Component.translatable(seal.isBroken() ? "command.kingdomsatwar.seal.state.broken"
                : seal.isBreaking() ? "command.kingdomsatwar.seal.state.breaking" : "command.kingdomsatwar.seal.state.intact");
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.seal.status", coords, seal.insertedCount(), state)
                .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), false);
        return 1;
    }

    /** {@code /kaw army xp <Menge>}: Alle eigenen Soldaten in der Nähe (128 Blöcke) bekommen so viel Kampferfahrung. */
    private static int armyExperience(ServerPlayer player, int amount) {
        ServerLevel level = player.level();
        List<io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity> soldiers = level.getEntitiesOfClass(
                io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity.class, player.getBoundingBox().inflate(128.0),
                soldier -> soldier.isAlive() && soldier.isOwnedBy(player));
        for (var soldier : soldiers) {
            soldier.gainCombatExperience(amount);
        }
        player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("commands.kingdomsatwar.army.xp", amount, soldiers.size()));
        return soldiers.size();
    }

    private static int summonArmy(ServerPlayer player, SoldierType type, int count) {
        ServerLevel level = player.level();
        List<BlockPos> posts = Formation.around(level, player.blockPosition(), count + 1);
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            BlockPos pos = posts.get(Math.min(i + 1, posts.size() - 1));
            SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.COMMAND);
            if (soldier == null) {
                continue;
            }
            soldier.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0.0f);
            EventHooks.finalizeMobSpawn(soldier, level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.COMMAND, null);
            level.addFreshEntity(soldier);
            soldier.recruitIntoField(player);
            spawned++;
        }
        int result = spawned;
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.army_summoned", result,
                Component.translatable(type.translationKey())));
        return result;
    }

    /** Soldaten verletzen weder ihren Besitzer noch dessen Drachen, Tiere oder andere Soldaten (auch nicht mit Pfeilen); hungrige treffen schwächer. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof SoldierEntity soldier && soldier != event.getEntity()) {
            if (soldier.isAlliedTo(event.getEntity())) {
                event.setCanceled(true);
            } else if (soldier.isHungry()) {
                // wer hungert, schlägt (und schießt) schwächer zu
                event.setAmount(event.getAmount() * io.github.sirschrolli.kingdomsatwar.army.Provisions.HUNGRY_DAMAGE);
            }
        }
    }

    /** Voller Satz Drachenschuppen-Rüstung: jede Sekunde die Kraft des Elements erneuern. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 20 != 0 || !player.isAlive()) {
            return;
        }
        DragonScaleArmorItem.applySetBonus(player, DragonScaleArmorItem.fullSet(player));
    }

    /** Blitzeinschläge in der Nähe lassen Blitzdrachen-Eier schneller schlüpfen. */
    @SubscribeEvent
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof LightningBolt bolt) || event.loadedFromDisk()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos center = bolt.blockPosition();
        int r = LIGHTNING_EGG_RADIUS;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof ElementalDragonEggBlock egg && egg.getDragonType() == DragonType.LIGHTNING) {
                egg.advance(level, pos.immutable(), state, 1);
            }
        }
    }
}
