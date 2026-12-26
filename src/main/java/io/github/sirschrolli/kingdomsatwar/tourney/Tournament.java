package io.github.sirschrolli.kingdomsatwar.tourney;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenTourneyPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Turnier (seit 3.0.5): Wer sich an der Turniertafel meldet (Startgeld {@value #FEE} Bronze, einmal am Tag), reitet nacheinander
 * gegen drei Ritter der Reiche – einen aus dem schwächeren Drittel der Rangliste, einen aus der Mitte, im Finale einen der besten.
 * Reiche, die mit ihm im Krieg liegen, schicken keine Ritter. Wer eine Tjost verliert, scheidet aus; wer das Finale erreicht, bekommt
 * das Startgeld zurück, wer es gewinnt, {@value #PRIZE} Bronze (ein Gold) und einen Turniersieg in der Rangliste. Jede Tjost
 * verschiebt den Ruhm. Wer die Schranken verlässt, hat aufgegeben.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.MODID)
public final class Tournament {
    public static final int FEE = 18;
    public static final int PRIZE = 81;
    public static final int RUNNER_UP = 18;
    /** So weit hören die Leute den Herold (Blöcke von der Mitte der Schranken). */
    static final double HERALD_RANGE = 48.0;

    private Tournament() {}

    /** Antwort auf eine Meldung im Fenster. */
    public record Result(boolean success, Component message) {}

    // =====================================================================================
    // Das Fenster
    // =====================================================================================

    /** Das Fenster des Herolds für diesen Spieler (mit der Antwort {@code feedback}, oder ohne). */
    public static void open(ServerLevel level, ServerPlayer player, TourneyBoardBlockEntity board, @Nullable Component feedback, boolean good) {
        Ranking ranking = Ranking.of(level.getServer());
        ranking.ensureRoster(seen(player));
        ranking.save(level.getServer());
        ModNetwork.send(player, OpenTourneyPayload.of(level, player, board, feedback, good));
    }

    /** Die kleineren Reiche, die der Spieler kennt. */
    static List<Realm> seen(ServerPlayer player) {
        List<Realm> out = new ArrayList<>();
        for (String id : player.getData(ModAttachments.REALMS_SEEN)) {
            Realm realm = Realm.byId(id);
            if (realm.id().equals(id) && !realm.great() && !out.contains(realm)) {
                out.add(realm);
            }
        }
        return out;
    }

    /** Die Ritter, die gegen den Spieler reiten würden (nach Ruhm, schwächster zuerst) – ohne die Reiche im Krieg mit ihm. */
    static List<Ranking.Entry> candidates(ServerLevel level, ServerPlayer player, Ranking ranking) {
        ServerLevel overworld = level.getServer().overworld();
        List<Ranking.Entry> out = new ArrayList<>();
        for (Ranking.Entry entry : ranking.knights()) {
            Realm realm = entry.realm();
            if (realm != null && Diplomacy.standing(overworld, realm, player.getUUID()) != Diplomacy.Standing.WAR) {
                out.add(entry);
            }
        }
        out.sort(Comparator.comparingInt(Ranking.Entry::rating).thenComparing(Ranking.Entry::key));
        return out;
    }

    /** Je einer aus dem schwächeren Drittel, der Mitte und dem stärksten Drittel. */
    static List<String> pick(List<Ranking.Entry> candidates, RandomSource random) {
        int n = candidates.size();
        List<String> out = new ArrayList<>();
        for (int tier = 0; tier < Tourney.ROUNDS; tier++) {
            int from = n * tier / Tourney.ROUNDS;
            int to = Math.max(from + 1, n * (tier + 1) / Tourney.ROUNDS);
            out.add(candidates.get(from + random.nextInt(to - from)).key());
        }
        return out;
    }

    /** Warum sich der Spieler hier nicht melden kann ({@code null}: er kann). */
    public static @Nullable Component refusal(ServerLevel level, ServerPlayer player, TourneyBoardBlockEntity board) {
        Tourney running = board.tourney();
        if (running != null) {
            return Component.translatable(running.player.equals(player.getUUID()) ? "tourney.kingdomsatwar.refused.riding"
                    : "tourney.kingdomsatwar.refused.running");
        }
        Lists lists = Lists.find(level, board.getBlockPos());
        if (lists == null) {
            return Component.translatable("tourney.kingdomsatwar.refused.no_lists", Lists.MIN_LENGTH);
        }
        if (!lists.longEnough()) {
            return lists.count() < Lists.MIN_LENGTH
                    ? Component.translatable("tourney.kingdomsatwar.refused.short", lists.count(), Lists.MIN_LENGTH)
                    : Component.translatable("tourney.kingdomsatwar.refused.long", lists.count(), Lists.MAX_LENGTH);
        }
        BlockPos blocked = lists.obstruction(level);
        if (blocked != null) {
            return Component.translatable("tourney.kingdomsatwar.refused.blocked", blocked.getX(), blocked.getY(), blocked.getZ());
        }
        Ranking ranking = Ranking.of(level.getServer());
        ranking.ensureRoster(seen(player));
        if (!ranking.mayRide(player.getUUID(), PlayerRealms.day(level.getServer()))) {
            return Component.translatable("tourney.kingdomsatwar.refused.today");
        }
        if (!player.hasInfiniteMaterials() && !Coins.canAfford(player, FEE)) {
            return Component.translatable("tourney.kingdomsatwar.refused.poor", Coins.format(FEE));
        }
        if (candidates(level, player, ranking).size() < Tourney.ROUNDS) {
            return Component.translatable("tourney.kingdomsatwar.refused.feud");
        }
        return null;
    }

    /** Der Spieler meldet sich zum Turnier: Startgeld, drei Gegner, der erste reitet ein. */
    public static Result join(ServerLevel level, ServerPlayer player, TourneyBoardBlockEntity board) {
        MinecraftServer server = level.getServer();
        Ranking ranking = Ranking.of(server);
        ranking.ensureRoster(seen(player));
        Component refusal = refusal(level, player, board);
        if (refusal != null) {
            return new Result(false, refusal);
        }
        Lists lists = Lists.find(level, board.getBlockPos());
        if (lists == null) {
            return new Result(false, Component.translatable("tourney.kingdomsatwar.refused.no_lists", Lists.MIN_LENGTH));
        }
        List<String> opponents = pick(candidates(level, player, ranking), level.getRandom());
        int fee = player.hasInfiniteMaterials() ? 0 : FEE;
        if (fee > 0) {
            Coins.pay(player, fee);
        }
        ranking.player(player);
        ranking.rode(player.getUUID(), PlayerRealms.day(server));
        ranking.save(server);
        Tourney tourney = new Tourney(player.getUUID(), opponents, lists, fee);
        board.setTourney(tourney);
        herald(level, tourney, Component.translatable("tourney.kingdomsatwar.herald.start", player.getName()));
        return new Result(true, Component.translatable("tourney.kingdomsatwar.joined"));
    }

    /** Der Spieler gibt auf (im Fenster). */
    public static Result leave(ServerLevel level, ServerPlayer player, TourneyBoardBlockEntity board) {
        Tourney tourney = board.tourney();
        if (tourney == null || !tourney.player.equals(player.getUUID())) {
            return new Result(false, Component.translatable("tourney.kingdomsatwar.refused.not_riding"));
        }
        forfeit(level, board, tourney, player);
        return new Result(true, Component.translatable("tourney.kingdomsatwar.gave_up"));
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    /** Die Tjost ist entschieden: Ruhm, Verkündung, Jubel – dann {@link Tourney.Phase#RESULT}. */
    static void boutOver(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player,
            @Nullable TourneyKnightEntity knight, boolean won, boolean judges) {
        MinecraftServer server = level.getServer();
        Ranking ranking = Ranking.of(server);
        Ranking.Entry foe = ranking.get(t.opponent());
        Ranking.Entry me = player != null ? ranking.player(player) : ranking.get(t.player.toString());
        if (foe != null && me != null) {
            if (won) {
                ranking.bout(me, foe, Ranking.K);
            } else {
                ranking.bout(foe, me, Ranking.K);
            }
            ranking.save(server);
        }
        Component foeName = foe == null ? Component.literal("?") : foe.displayName();
        Component myName = player != null ? player.getName() : Component.literal(me == null ? "?" : me.name());
        Component line;
        if (won && t.knightUnhorsed) {
            line = Component.translatable("tourney.kingdomsatwar.herald.unhorse", myName, foeName);
        } else if (!won && t.playerUnhorsed) {
            line = Component.translatable("tourney.kingdomsatwar.herald.unhorse", foeName, myName);
        } else if (judges) {
            line = Component.translatable("tourney.kingdomsatwar.herald.judges", t.pass + 1, foeName);
        } else if (won) {
            line = Component.translatable("tourney.kingdomsatwar.herald.won", myName, foeName, t.scorePlayer, t.scoreKnight);
        } else {
            line = Component.translatable("tourney.kingdomsatwar.herald.won", foeName, myName, t.scoreKnight, t.scorePlayer);
        }
        herald(level, t, line);
        if (player != null) {
            Joust.title(player, Component.translatable(won ? "tourney.kingdomsatwar.victory" : "tourney.kingdomsatwar.defeat")
                            .withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED),
                    Component.translatable("tourney.kingdomsatwar.score", t.scorePlayer, t.scoreKnight, foeName), 5, 60, 15);
            if (won) {
                Achievements.grant(player, "kingdoms/joust");
            }
        }
        Vec3 center = t.lists.center();
        level.playSound(null, center.x, center.y + 2.0, center.z, ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 1.2f, won ? 1.05f : 0.9f);
        if (knight != null && knight.isPassenger() && !knight.fallen()) {
            if (won) {
                knight.salute();
            } else {
                knight.cheer();
            }
        }
        t.won = won;
        t.phase = Tourney.Phase.RESULT;
        t.timer = 0;
        t.route = null;
    }

    /** Nach der Verkündung: der nächste Gegner – oder das Ende des Turniers. */
    static void nextRound(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player) {
        if (t.won && t.round < Tourney.ROUNDS - 1) {
            t.round++;
            t.pass = 0;
            t.scorePlayer = 0;
            t.scoreKnight = 0;
            t.passPlayer = -1;
            t.passKnight = -1;
            t.knightUnhorsed = false;
            t.playerUnhorsed = false;
            t.crossed = false;
            t.won = false;
            t.phase = Tourney.Phase.ENTER;
            t.timer = 0;
            return;
        }
        finish(level, board, t, player, t.won);
    }

    /** Das Turnier ist aus: Preisgeld, Turniersieg, Verkündung. */
    static void finish(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player, boolean champion) {
        MinecraftServer server = level.getServer();
        Ranking ranking = Ranking.of(server);
        Ranking.Entry me = ranking.get(t.player.toString());
        Component name = player != null ? player.getName() : Component.literal(me == null ? "?" : me.name());
        if (champion) {
            if (me != null) {
                me.addTitle();
            }
            if (player != null) {
                Coins.give(player, PRIZE);
                Achievements.grant(player, "kingdoms/tourney");
            }
            herald(level, t, Component.translatable("tourney.kingdomsatwar.herald.champion", name, Coins.format(PRIZE)));
            fireworks(level, t.lists);
        } else if (t.round == Tourney.ROUNDS - 1) {
            if (player != null) {
                Coins.give(player, RUNNER_UP);
            }
            herald(level, t, Component.translatable("tourney.kingdomsatwar.herald.runner_up", name, Coins.format(RUNNER_UP)));
        } else {
            herald(level, t, Component.translatable("tourney.kingdomsatwar.herald.out", name));
        }
        if (player != null && me != null && ranking.rank(me.key()) == 1) {
            Achievements.grant(player, "kingdoms/first_knight");
        }
        ranking.save(server);
        end(level, board, t);
    }

    /** Der Spieler ist fort (oder gibt auf): Die Tjost zählt als verloren, das Turnier ist aus. */
    static void forfeit(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player) {
        MinecraftServer server = level.getServer();
        Ranking ranking = Ranking.of(server);
        Ranking.Entry foe = ranking.get(t.opponent());
        Ranking.Entry me = ranking.get(t.player.toString());
        if (foe != null && me != null && t.phase != Tourney.Phase.RESULT) {
            ranking.bout(foe, me, Ranking.K);
            ranking.save(server);
        }
        Component name = player != null ? player.getName() : Component.literal(me == null ? "?" : me.name());
        herald(level, t, Component.translatable("tourney.kingdomsatwar.herald.forfeit", name));
        end(level, board, t);
    }

    /** Das Turnier bricht ab (Tafel fort, Schranke zerbrochen) – ohne Wertung. */
    static void abort(ServerLevel level, TourneyBoardBlockEntity board, String key) {
        Tourney t = board.tourney();
        if (t == null) {
            return;
        }
        herald(level, t, Component.translatable(key));
        end(level, board, t);
    }

    private static void end(ServerLevel level, TourneyBoardBlockEntity board, Tourney t) {
        ServerBossEvent bar = BARS.remove(GlobalPos.of(level.dimension(), board.getBlockPos()));
        if (bar != null) {
            bar.removeAllPlayers();
        }
        if (t.bar != null) {
            t.bar.removeAllPlayers();
            t.bar = null;
        }
        if (t.knight != null && level.getEntity(t.knight) instanceof TourneyKnightEntity knight) {
            knight.vanish(level);
        } else if (t.horse != null && level.getEntity(t.horse) instanceof Entity horse) {
            horse.discard();
        }
        board.setTourney(null);
    }

    // =====================================================================================
    // Herold und Leiste
    // =====================================================================================

    /** Der Herold ruft aus: an den Turnierreiter und an alle in der Nähe der Schranken. */
    static void herald(ServerLevel level, Tourney t, Component line) {
        Component text = Component.literal("⚜ ").withStyle(ChatFormatting.GOLD).append(line.copy().withStyle(ChatFormatting.YELLOW));
        Vec3 center = t.lists.center();
        for (ServerPlayer player : level.players()) {
            if (player.getUUID().equals(t.player) || player.position().distanceTo(center) < HERALD_RANGE) {
                player.sendSystemMessage(text);
            }
        }
        ServerPlayer rider = level.getServer().getPlayerList().getPlayer(t.player);
        if (rider != null && rider.level() != level) {
            rider.sendSystemMessage(text);
        }
    }

    /**
     * Die Leisten der laufenden Turniere, je Tafel – nicht im Turnier selbst: Wird die Tafel entladen und wieder geladen, ist es ein neues
     * Turnier-Objekt, die Leiste beim Spieler aber noch dieselbe.
     */
    private static final Map<GlobalPos, ServerBossEvent> BARS = new HashMap<>();

    /** Die Leiste oben: Runde, Gang, Punkte und der Gegner – gefüllt mit dem Anteil des Spielers an den Punkten. */
    static void bar(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, ServerPlayer player) {
        Ranking.Entry foe = Ranking.of(level.getServer()).get(t.opponent());
        Realm realm = foe == null ? null : foe.realm();
        String key = t.round + "/" + t.pass + "/" + t.scorePlayer + "/" + t.scoreKnight + "/" + t.opponent();
        if (t.bar == null) {
            t.bar = BARS.computeIfAbsent(GlobalPos.of(level.dimension(), board.getBlockPos()), pos -> new ServerBossEvent(UUID.randomUUID(),
                    Component.empty(), realm == null ? BossEvent.BossBarColor.YELLOW : realm.barColor(), BossEvent.BossBarOverlay.PROGRESS));
            t.barText = null;
        }
        if (!key.equals(t.barText)) {
            t.barText = key;
            t.bar.setName(Component.translatable("tourney.kingdomsatwar.bar", t.round + 1, t.pass + 1, t.scorePlayer, t.scoreKnight,
                    foe == null ? Component.literal("?") : foe.displayName()));
            if (realm != null) {
                t.bar.setColor(realm.barColor());
            }
            t.bar.setProgress((t.scorePlayer + 1.0f) / (t.scorePlayer + t.scoreKnight + 2.0f));
        }
        if (!t.bar.getPlayers().contains(player)) {
            t.bar.removeAllPlayers();
            t.bar.addPlayer(player);
        }
    }

    /** Für den Turniersieger: Feuerwerk über den Schranken. */
    /** Fünf Raketen längs der Schranken, abwechselnd zu beiden Seiten – die niedrigen zerplatzen zuerst, die hohen danach. */
    private static void fireworks(ServerLevel level, Lists lists) {
        int[][] colors = {{0xF2C23A, 0xFFFFFF}, {0xC0392B, 0xF2C23A}, {0x2E5CB8, 0xFFFFFF}, {0xFFFFFF, 0xF2C23A}, {0x3A9D4F, 0xF2C23A}};
        FireworkExplosion.Shape[] shapes = {FireworkExplosion.Shape.STAR, FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.BURST,
                FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.STAR};
        for (int i = 0; i < colors.length; i++) {
            ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
            FireworkExplosion explosion = new FireworkExplosion(shapes[i], IntList.of(colors[i][0]), IntList.of(colors[i][1]), true, true);
            rocket.set(DataComponents.FIREWORKS, new Fireworks(1 + i % 2, List.of(explosion)));
            Vec3 at = lists.at(lists.from() + (lists.count() + 1.0) * (i + 1) / (colors.length + 1.0), i % 2 == 0 ? -3.5 : 3.5);
            level.addFreshEntity(new FireworkRocketEntity(level, at.x, at.y + 0.5, at.z, rocket));
        }
    }

    // =====================================================================================
    // Für Tests und Vorführungen
    // =====================================================================================

    /** Entscheidet die laufende Tjost sofort ({@code won}: für den Spieler) und geht zur nächsten Runde (oder zum Ende). */
    public static void decideForTests(ServerLevel level, TourneyBoardBlockEntity board, boolean won) {
        decideForTests(level, board, won, won ? 1 : 0, won ? 0 : 1);
    }

    /** Wie oben, mit diesen Punkten (Spieler, Ritter). */
    public static void decideForTests(ServerLevel level, TourneyBoardBlockEntity board, boolean won, int scorePlayer, int scoreKnight) {
        Tourney t = board.tourney();
        if (t == null) {
            return;
        }
        t.scorePlayer = scorePlayer;
        t.scoreKnight = scoreKnight;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(t.player);
        TourneyKnightEntity knight = t.knight != null && level.getEntity(t.knight) instanceof TourneyKnightEntity k ? k : null;
        boutOver(level, board, t, player, knight, won, false);
        if (knight != null) {
            knight.vanish(level);
        }
        t.knight = null;
        t.horse = null;
        nextRound(level, board, t, player);
    }

    /** Springt in die Runde {@code round} (0 bis 2). */
    public static void roundForTests(TourneyBoardBlockEntity board, int round) {
        Tourney t = board.tourney();
        if (t != null) {
            t.round = Math.clamp(round, 0, Tourney.ROUNDS - 1);
        }
    }

    /** Der Server hält an: Die Leisten gehören zu ihm. */
    @net.neoforged.bus.api.SubscribeEvent
    static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        BARS.clear();
    }

    // =====================================================================================
    // Jeden Tag
    // =====================================================================================

    /** Ein neuer Tag: Die Ritter der Reiche reiten ihre Tjoste untereinander (aus {@code RealmWar}, alle fünf Sekunden). */
    public static void daily(ServerLevel overworld) {
        MinecraftServer server = overworld.getServer();
        Ranking ranking = Ranking.of(server);
        if (ranking.newDay(PlayerRealms.day(server), overworld.getRandom())) {
            ranking.save(server);
        }
    }
}
