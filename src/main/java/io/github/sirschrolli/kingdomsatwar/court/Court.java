package io.github.sirschrolli.kingdomsatwar.court;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.army.Recruitment;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Coronation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.network.CourtViewPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Courtiers;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import io.github.sirschrolli.kingdomsatwar.war.TownLand;
import io.github.sirschrolli.kingdomsatwar.war.captain.Captains;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import org.jspecify.annotations.Nullable;

/**
 * Hof halten (seit 2.0): Setzt sich der Herr einer Siedlung bei Tag auf seinen Thron, kommen zwei bis vier Leute durch die Tür, stellen sich vor ihm an, verbeugen sich und sagen, was sie wollen
 * ({@link Pleas}) – oder zwei streiten sich, und er soll richten ({@link Trials}). Jede Antwort kostet oder bringt etwas, und das Volk merkt sich, was für ein Herr er ist ({@link Ledger#epithet}).
 * Manches zeigt sich erst am nächsten Tag ({@link Promise}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Court {
    /** So spät am Tag kommt niemand mehr. */
    private static final long DUSK = 12_600L;
    /** So weit vor dem Thron steht der Erste (in Blöcken), und so viel Abstand halten die anderen. */
    private static final double FIRST = 2.75;
    private static final double ROW = 1.35;
    /** So lange (Ticks) warten sie, wenn er aufsteht. */
    private static final int PATIENCE = 900;
    /** So viele Bitten merkt sich das Buch, damit nicht gleich wieder dieselben kommen. */
    private static final int KEEP = 16;
    /** Gleichzeitig stehen höchstens so viele an. */
    private static final int QUEUE = 3;
    private static final String PLEA = "plea:";
    private static final String TRIAL = "trial:";
    /** Ein Adelshaus ({@code noble:noble_feast@falkenstein@goldbach}). */
    private static final String NOBLE = "noble:";

    /** Was der Spieler im Fenster tut. */
    public static final int CHOOSE = 0;
    public static final int ASK = 1;
    public static final int JUDGE = 2;
    public static final int NEXT = 3;

    /** Wer gerade Hof hält (nicht gespeichert: Nach einem Neustart setzt er sich eben wieder hin). */
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private Court() {}

    // =====================================================================================
    // Was bleibt
    // =====================================================================================

    /** Was eine Antwort am nächsten Tag bringt. */
    record Promise(String plea, int option, boolean good, long day, List<Component> names) {
        static final Codec<Promise> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("plea").forGetter(Promise::plea), Codec.INT.fieldOf("option").forGetter(Promise::option), Codec.BOOL.fieldOf("good").forGetter(Promise::good),
                Codec.LONG.fieldOf("day").forGetter(Promise::day), ComponentSerialization.CODEC.listOf().optionalFieldOf("names", List.of()).forGetter(Promise::names)
        ).apply(i, Promise::new));
    }

    /** Das Hofbuch eines Spielers. */
    static final class Ledger {
        static final Codec<Ledger> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("day", Long.MIN_VALUE).forGetter(l -> l.day),
                Codec.STRING.listOf().optionalFieldOf("today", List.of()).forGetter(l -> List.copyOf(l.today)),
                Codec.STRING.listOf().optionalFieldOf("seen", List.of()).forGetter(l -> List.copyOf(l.seen)),
                Promise.CODEC.listOf().optionalFieldOf("promises", List.of()).forGetter(l -> List.copyOf(l.promises)),
                Codec.INT.optionalFieldOf("heard", 0).forGetter(l -> l.heard),
                Codec.INT.optionalFieldOf("right", 0).forGetter(l -> l.right),
                Codec.INT.optionalFieldOf("wrong", 0).forGetter(l -> l.wrong),
                Codec.INT.optionalFieldOf("mercy", 0).forGetter(l -> l.mercy),
                Codec.INT.optionalFieldOf("stern", 0).forGetter(l -> l.stern),
                Codec.INT.optionalFieldOf("spent", 0).forGetter(l -> l.spent),
                Codec.INT.optionalFieldOf("cold", 0).forGetter(l -> l.cold),
                Codec.STRING.optionalFieldOf("name", "").forGetter(l -> l.name)
        ).apply(i, Ledger::new));

        long day = Long.MIN_VALUE;
        final List<String> today = new ArrayList<>();
        final List<String> seen = new ArrayList<>();
        final List<Promise> promises = new ArrayList<>();
        /** Wie viele er angehört hat; wie oft er richtig und falsch geurteilt hat; wie oft milde und wie oft hart; was er hergegeben und wie oft er jemanden kalt abgewiesen hat. */
        int heard;
        int right;
        int wrong;
        int mercy;
        int stern;
        int spent;
        int cold;
        /** Der Beiname, den ihm das Volk zuletzt gegeben hat. */
        String name = "";

        Ledger() {}

        private Ledger(long day, List<String> today, List<String> seen, List<Promise> promises, int heard, int right, int wrong, int mercy, int stern, int spent, int cold, String name) {
            this.day = day;
            this.today.addAll(today);
            this.seen.addAll(seen);
            this.promises.addAll(promises);
            this.heard = heard;
            this.right = right;
            this.wrong = wrong;
            this.mercy = mercy;
            this.stern = stern;
            this.spent = spent;
            this.cold = cold;
            this.name = name;
        }

        /** Wie das Volk ihn nennt (leer: noch gar nicht). */
        String epithet() {
            if (this.heard < 6) {
                return "";
            }
            if (this.cold >= 5 && this.cold * 5 >= this.heard * 2) {
                return "cold";
            }
            if (this.right >= 4 && this.right >= 3 * this.wrong) {
                return "just";
            }
            if (this.wrong >= 4 && this.wrong > this.right) {
                return "fickle";
            }
            if (this.stern >= 3 && this.stern > this.mercy) {
                return "stern";
            }
            if (this.mercy >= 3) {
                return "mild";
            }
            return this.spent >= 120 ? "generous" : "";
        }
    }

    /** Die Hofbücher aller Spieler (an der Oberwelt). */
    public static final class Book {
        public static final Codec<Book> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Ledger.CODEC).xmap(Book::new, b -> Map.copyOf(b.ledgers));
        final Map<UUID, Ledger> ledgers = new HashMap<>();

        public Book() {}

        private Book(Map<UUID, Ledger> ledgers) {
            this.ledgers.putAll(ledgers);
        }
    }

    static Ledger ledger(MinecraftServer server, UUID lord) {
        return server.overworld().getData(ModAttachments.COURT).ledgers.computeIfAbsent(lord, id -> new Ledger());
    }

    private static void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.COURT, server.overworld().getData(ModAttachments.COURT));
    }

    /** Der Beiname eines Spielers als Text („der Gerechte“); leer, solange er keinen hat. */
    public static Component epithet(MinecraftServer server, UUID lord) {
        return epithet(ledger(server, lord).name, queen(server, lord));
    }

    static Component epithet(String name, boolean queen) {
        return name.isEmpty() ? Component.empty() : Component.translatable("court.kingdomsatwar.epithet." + name + (queen ? ".female" : ""));
    }

    private static boolean queen(MinecraftServer server, UUID lord) {
        Town town = Towns.of(server).ruledBy(lord);
        return town != null && town.queen();
    }

    // =====================================================================================
    // Wer gerade da ist
    // =====================================================================================

    private enum Stage {COMES, BOWS, ASKS, TOLD}

    /** Einer mit einer Bitte, oder zwei, die sich streiten. */
    private static final class Party {
        final String id;
        final Pleas.@Nullable Plea plea;
        final Trials.@Nullable Trial trial;
        final List<Component> names;
        final List<CourtierEntity> people = new ArrayList<>();
        Vec3 home = Vec3.ZERO;
        Stage stage = Stage.COMES;
        int since;
        int place = -1;
        /** Vor Gericht: welche Zeugen er schon gehört hat (Bits). */
        int asked;
        int answer = -1;
        boolean right;
        int coins;
        int mood;
        int fame;
        /** Vom Adel: wer da kommt, und um wie viel sich seine Treue geändert hat. */
        final Nobles.@Nullable Guest guest;
        int loyalty;

        Party(String id, Pleas.@Nullable Plea plea, Trials.@Nullable Trial trial, List<Component> names, Nobles.@Nullable Guest guest) {
            this.id = id;
            this.plea = plea;
            this.trial = trial;
            this.names = names;
            this.guest = guest;
        }

        /** Die Kennung ohne {@code noble:}. */
        String noble() {
            return this.id.substring(NOBLE.length());
        }

        CourtierEntity first() {
            return this.people.getFirst();
        }

        boolean whole() {
            return !this.people.isEmpty() && this.people.stream().allMatch(p -> p.isAlive() && !p.isRemoved());
        }

        void stage(Stage stage) {
            this.stage = stage;
            this.since = 0;
        }
    }

    private static final class Session {
        final UUID lord;
        final ResourceKey<Level> dimension;
        final BlockPos throne;
        final Direction facing;
        final List<Party> row = new ArrayList<>();
        final List<Party> leaving = new ArrayList<>();
        /** So lange (Ticks) sitzt er schon nicht mehr. */
        int away;
        /** Bis der Nächste losgeht, und wie oft schon vergeblich ein Weg für ihn gesucht wurde. */
        int next = 24;
        int search;
        int heard;
        int mood;
        boolean closed;

        Session(UUID lord, ResourceKey<Level> dimension, BlockPos throne, Direction facing) {
            this.lord = lord;
            this.dimension = dimension;
            this.throne = throne;
            this.facing = facing;
        }
    }

    static boolean knows(CourtierEntity who) {
        for (Session session : SESSIONS.values()) {
            for (List<Party> list : List.of(session.row, session.leaving)) {
                for (Party party : list) {
                    if (party.people.contains(who)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // =====================================================================================
    // Er setzt sich
    // =====================================================================================

    /** Ob hier sein Hof ist: in seiner Siedlung oder in einer Burg, die er erobert hat. */
    private static boolean own(ServerLevel level, ServerPlayer player, BlockPos throne) {
        Town land = TownLand.at(level, throne);
        if (land != null) {
            return land.mayManage(player.getUUID());
        }
        // (ein Lager hat noch kaum Land: Dann genügt es, dass der Thron in der Nähe des eigenen Banners steht)
        Town home = Towns.of(level.getServer()).ruledBy(player.getUUID());
        if (home != null && home.hasBanner() && level.dimension().equals(home.dimension()) && home.banner().distSqr(throne) < 64.0 * 64.0) {
            return true;
        }
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        var castle = RealmWar.castleAt(level, throne);
        return castle != null && RealmState.of(level).isConquered(castle.realm()) && player.getUUID().equals(RealmState.of(level).conqueror(castle.realm()));
    }

    private static boolean bright(ServerLevel level) {
        return Math.floorMod(level.getOverworldClockTime(), 24_000L) < DUSK;
    }

    /** Ein Spieler hat sich auf einen Thron gesetzt (aus {@code SeatBlock}). */
    public static void onSit(ServerPlayer player, BlockPos throne, Direction facing) {
        ServerLevel level = player.level();
        if (player.isSpectator() || Coronation.running(player.getUUID()) || !own(level, player, throne)) {
            return;
        }
        Session running = SESSIONS.get(player.getUUID());
        if (running != null && running.dimension == level.dimension() && running.throne.equals(throne) && !running.closed) {
            running.away = 0;
            return;
        }
        if (running != null) {
            dismiss(level.getServer(), running);
        }
        if (!bright(level)) {
            player.sendOverlayMessage(Component.translatable("court.kingdomsatwar.night").withStyle(ChatFormatting.GRAY));
            return;
        }
        Ledger ledger = ledger(level.getServer(), player.getUUID());
        long day = PlayerRealms.day(level.getServer());
        if (ledger.day != day) {
            ledger.day = day;
            ledger.today.clear();
            ledger.today.addAll(roll(new Pleas.Scene(player, TownLand.at(level, throne)), ledger));
            save(level.getServer());
        }
        Nobles.tribute(player);
        if (ledger.today.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("court.kingdomsatwar.nobody").withStyle(ChatFormatting.GRAY));
            return;
        }
        SESSIONS.put(player.getUUID(), new Session(player.getUUID(), level.dimension(), throne.immutable(), facing));
        int count = ledger.today.size();
        player.sendSystemMessage(Component.translatable(count == 1 ? "court.kingdomsatwar.opens.one" : "court.kingdomsatwar.opens", count).withStyle(ChatFormatting.GOLD));
        level.playSound(null, throne, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.9f, 0.92f);
        Achievements.grant(player, "kingdoms/court");
    }

    /** Ob er gerade auf einem Thron sitzt, auf dem er Hof halten darf. */
    public static boolean enthroned(ServerPlayer lord) {
        ServerLevel level = lord.level();
        return lord.getVehicle() instanceof SeatEntity seat && level.getBlockState(seat.blockPosition()).is(ModBlocks.THRONE.get()) && own(level, lord, seat.blockPosition());
    }

    /** Wer heute kommt: zwei oder drei Bitten, an jedem dritten Tag ein Streit – und wer vom Adel gerade etwas will. */
    private static List<String> roll(Pleas.Scene scene, Ledger ledger) {
        RandomSource random = scene.level().getRandom();
        List<String> out = new ArrayList<>();
        List<String> pool = new ArrayList<>();
        for (Pleas.Plea plea : Pleas.ALL) {
            if (!ledger.seen.contains(PLEA + plea.id) && plea.names.apply(scene) != null) {
                pool.add(PLEA + plea.id);
            }
        }
        int count = 2 + random.nextInt(2);
        while (out.size() < count && !pool.isEmpty()) {
            out.add(pool.remove(random.nextInt(pool.size())));
        }
        if (ledger.heard >= 2 && random.nextInt(5) < 2) {
            List<String> trials = new ArrayList<>();
            for (Trials.Trial trial : Trials.ALL) {
                if (!ledger.seen.contains(TRIAL + trial.id())) {
                    trials.add(TRIAL + trial.id());
                }
            }
            if (!trials.isEmpty()) {
                out.add(random.nextInt(out.size() + 1), trials.get(random.nextInt(trials.size())));
            }
        }
        String noble = Nobles.due(scene);
        if (noble != null) {
            out.add(Math.min(1, out.size()), NOBLE + noble);                                   // (lange lässt sich der Adel nicht warten)
        }
        return out;
    }

    /** Wer zuletzt aufgenommen wurde, aus welchem Dorf ({@code null}: niemand in den letzten Tagen). */
    static @Nullable List<Component> newcomers(Pleas.Scene scene) {
        return Heralds.lately(scene.level().getServer(), scene.lord().getUUID(), "refuge", 6);
    }

    /** Ein Reich, das noch niemand erobert hat. */
    static @Nullable Realm foe(ServerLevel level) {
        List<Realm> free = new ArrayList<>();
        RealmState state = RealmState.of(level.getServer().overworld());
        for (Realm realm : Realm.values()) {
            if (!state.isConquered(realm)) {
                free.add(realm);
            }
        }
        return free.isEmpty() ? null : free.get(level.getRandom().nextInt(free.size()));
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 100 == 31) {
            deliver(server);
        }
        if (SESSIONS.isEmpty()) {
            return;
        }
        for (Iterator<Session> it = SESSIONS.values().iterator(); it.hasNext(); ) {
            Session session = it.next();
            ServerLevel level = server.getLevel(session.dimension);
            if (level == null || !tick(level, session)) {
                for (List<Party> list : List.of(session.row, session.leaving)) {
                    for (Party party : list) {
                        party.people.forEach(CourtierEntity::discard);
                    }
                }
                it.remove();
            }
        }
    }

    private static boolean tick(ServerLevel level, Session session) {
        leave(level, session);
        ServerPlayer lord = level.getServer().getPlayerList().getPlayer(session.lord);
        if (session.closed || lord == null || lord.level() != level || !lord.isAlive() || lord.distanceToSqr(Vec3.atCenterOf(session.throne)) > 48.0 * 48.0) {
            if (!session.closed) {
                dismiss(level.getServer(), session);
            }
            return !session.leaving.isEmpty();
        }
        boolean sits = lord.getVehicle() instanceof SeatEntity seat && seat.blockPosition().equals(session.throne);
        session.away = sits ? 0 : session.away + 1;
        if (session.away == 30 && !session.row.isEmpty()) {
            lord.sendOverlayMessage(Component.translatable("court.kingdomsatwar.pause").withStyle(ChatFormatting.GRAY));
        }
        Ledger ledger = ledger(level.getServer(), session.lord);
        session.row.removeIf(party -> {
            if (party.whole()) {
                return false;
            }
            party.people.forEach(CourtierEntity::discard);                                     // (einer von ihnen ist verschwunden: dann kommt er eben noch einmal)
            return true;
        });
        if (session.away > PATIENCE || session.row.isEmpty() && (ledger.today.isEmpty() || !bright(level))) {
            finish(level, session, lord);
            return !session.leaving.isEmpty();
        }
        if (sits && session.row.size() < QUEUE && bright(level) && --session.next <= 0) {
            invite(level, session, lord, ledger);
        }
        for (int i = 0; i < session.row.size(); i++) {
            Party party = session.row.get(i);
            party.since++;
            if (party.place != i) {
                party.place = i;
                place(level, session, party, i);
            }
            Vec3 throne = Vec3.atBottomCenterOf(session.throne).add(0.0, 1.5, 0.0);
            for (CourtierEntity who : party.people) {
                if (who.there(1.0)) {
                    who.face(sits ? lord.getEyePosition() : throne);
                }
            }
            if (i == 0 && sits) {
                attend(level, session, party, lord);
            }
        }
        return true;
    }

    /** Der Erste in der Reihe: Er kommt an, verbeugt sich und bringt sein Anliegen vor. */
    private static void attend(ServerLevel level, Session session, Party party, ServerPlayer lord) {
        switch (party.stage) {
            case COMES -> {
                if (party.people.stream().allMatch(who -> who.there(1.0))) {
                    for (CourtierEntity who : party.people) {
                        who.act(who.trade().equals("child") ? "winkt" : "verneigt");
                    }
                    party.stage(Stage.BOWS);
                } else if (party.since > 700) {
                    for (CourtierEntity who : party.people) {
                        if (who.way() != null && !who.there(1.0)) {
                            who.teleportTo(who.way().x, who.way().y, who.way().z);
                        }
                    }
                }
            }
            case BOWS -> {
                if (party.since == 38) {
                    if (party.trial != null) {
                        party.people.getLast().accuse(true);
                    }
                    party.first().asks(true);
                    party.first().playSound(ModSounds.humanYes(party.first().isFeminine()), 0.8f, party.first().getVoicePitch());
                    party.stage(Stage.ASKS);
                    show(lord, session, party);
                }
            }
            case ASKS -> {
                if (party.since % 110 == 70) {
                    CourtierEntity who = party.people.get(party.trial == null || (party.since / 110) % 2 == 0 ? 0 : party.people.size() - 1);
                    if (who.posture() == null) {
                        who.act(List.of("redet_a", "redet_b", "redet_c").get(level.getRandom().nextInt(3)));
                    }
                }
                if (party.since == 420) {
                    // (das Fenster ist vielleicht zu: Auf einem hohen Thron reicht der Arm nicht bis zu ihm hinunter)
                    lord.sendSystemMessage(Component.translatable("court.kingdomsatwar.waits", party.first().personName()).withStyle(ChatFormatting.GOLD).append(" ").append(
                            Component.translatable("court.kingdomsatwar.listen").withStyle(style -> style.withColor(ChatFormatting.GREEN).withUnderlined(true)
                                    .withClickEvent(new ClickEvent.RunCommand("/kaw hof")).withHoverEvent(new HoverEvent.ShowText(Component.translatable("court.kingdomsatwar.listen.tip"))))));
                }
            }
            case TOLD -> {
                if (party.since > 500) {
                    next(level, session);
                }
            }
        }
    }

    // =====================================================================================
    // Kommen und gehen
    // =====================================================================================

    /** Der Nächste macht sich auf den Weg: von dort, wo ihn der Graf nicht stehen sieht, und nur auf einem Weg, den er gehen kann. */
    private static void invite(ServerLevel level, Session session, ServerPlayer lord, Ledger ledger) {
        String id = null;
        for (String one : ledger.today) {
            if (session.row.stream().noneMatch(p -> p.id.equals(one))) {
                id = one;
                break;
            }
        }
        if (id == null) {
            session.next = 40;
            return;
        }
        Party party = party(new Pleas.Scene(lord, TownLand.at(level, session.throne)), id);
        if (party == null) {
            ledger.today.remove(id);                                                            // (diese Sorge hat gerade niemand mehr)
            return;
        }
        Vec3 from = entrance(level, session, lord, session.search);
        if (from == null && ++session.search < 48) {
            return;
        }
        boolean walks = from != null;
        int place = session.row.size();
        party.home = walks ? from : spot(level, session, place, 0.0);
        session.search = 0;
        session.next = 46 + level.getRandom().nextInt(30);
        RandomSource random = level.getRandom();
        List<Trials.Who> who = party.trial != null ? List.of(party.trial.accuser(), party.trial.accused())
                : party.guest != null ? List.of(new Trials.Who(party.guest.trade(), party.guest.female()))
                : List.of(new Trials.Who(party.plea.trade, party.plea.female == null ? random.nextBoolean() : party.plea.female));
        for (int i = 0; i < who.size(); i++) {
            CourtierEntity one = Courtiers.COURTIER.get().create(level, EntitySpawnReason.EVENT);
            if (one == null) {
                return;
            }
            one.become(who.get(i).trade(), party.guest != null ? party.guest.name() : TownNames.citizen(random, who.get(i).female()), who.get(i).female(), session.lord);
            Vec3 at = party.home;
            if (i > 0) {
                Vec3 beside = ground(level, at.add(0.9, 0.0, 0.4), 1);
                at = beside == null ? at : beside;
            }
            one.snapTo(at.x, at.y, at.z, random.nextFloat() * 360.0f, 0.0f);
            level.addFreshEntity(one);
            if (!walks) {
                level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.9, at.z, 8, 0.25, 0.5, 0.25, 0.01);
            }
            party.people.add(one);
        }
        session.row.add(party);
    }

    private static @Nullable Party party(Pleas.Scene scene, String id) {
        if (id.startsWith(TRIAL)) {
            Trials.Trial trial = Trials.of(id.substring(TRIAL.length()));
            return trial == null ? null : new Party(id, null, trial, List.of(), null);
        }
        if (id.startsWith(NOBLE)) {
            String of = id.substring(NOBLE.length());
            Nobles.Guest guest = Nobles.guest(scene, of);
            Pleas.Plea demand = Pleas.of(of.split("@")[0]);
            return guest == null || demand == null ? null : new Party(id, demand, null, guest.names(), guest);
        }
        Pleas.Plea plea = Pleas.of(id.substring(PLEA.length()));
        List<Component> names = plea == null ? null : plea.names.apply(scene);
        return names == null ? null : new Party(id, plea, null, names, null);
    }

    /** Woher der Nächste kommt: erst durch die Tür gegenüber, dann von irgendwo, zuletzt auch von ganz nah ({@code null}: dieser Versuch ging daneben). */
    private static @Nullable Vec3 entrance(ServerLevel level, Session session, ServerPlayer lord, int attempt) {
        RandomSource random = level.getRandom();
        boolean near = attempt >= 30;
        double wide = attempt < 12 ? 1.1 : attempt < 24 ? 2.2 : Math.PI;
        double far = near ? 5.0 + random.nextDouble() * 7.0 : 11.0 + random.nextDouble() * 11.0;
        return entrance(level, spot(level, session, 0, 0.0), Math.toRadians(session.facing.toYRot()), wide, far, attempt < 20 ? lord : null);
    }

    /**
     * Ein Ort {@code far} Blöcke vor {@code target}, von dem aus man zu Fuß dorthin kommt ({@code null}: dieser Versuch ging daneben).
     *
     * @param yaw in welcher Richtung (Bogenmaß), höchstens {@code wide} daneben
     * @param unseen wer ihn dort nicht stehen sehen soll
     */
    static @Nullable Vec3 entrance(ServerLevel level, Vec3 target, double yaw, double wide, double far, @Nullable ServerPlayer unseen) {
        double turn = yaw + (level.getRandom().nextDouble() * 2.0 - 1.0) * wide;
        Vec3 at = ground(level, target.add(-Math.sin(turn) * far, 0.0, Math.cos(turn) * far), 7);
        if (at == null) {
            return null;
        }
        if (unseen != null) {
            HitResult seen = level.clip(new ClipContext(unseen.getEyePosition(), at.add(0.0, 1.3, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, unseen));
            if (seen.getType() == HitResult.Type.MISS) {
                return null;
            }
        }
        CourtierEntity probe = Courtiers.COURTIER.get().create(level, EntitySpawnReason.EVENT);
        if (probe == null) {
            return null;
        }
        probe.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        probe.setOnGround(true);
        Path path = probe.getNavigation().createPath(BlockPos.containing(target), 1);
        return path != null && path.canReach() ? at : null;
    }

    /** Fester Boden an dieser Stelle, höchstens {@code deep} Blöcke tiefer oder drei höher; draußen auch auf der Oberfläche. */
    public static @Nullable Vec3 ground(ServerLevel level, Vec3 at, int deep) {
        int x = Mth.floor(at.x);
        int z = Mth.floor(at.z);
        int y = Mth.floor(at.y + 0.01);
        if (!level.hasChunkAt(new BlockPos(x, y, z))) {
            return null;
        }
        for (int dy = 0; dy <= deep; dy++) {
            if (stands(level, new BlockPos(x, y - dy, z))) {
                return new Vec3(at.x, y - dy, at.z);
            }
            if (dy > 0 && dy <= 3 && stands(level, new BlockPos(x, y + dy, z))) {
                return new Vec3(at.x, y + dy, at.z);
            }
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return deep > 5 && Math.abs(top - y) < 20 && stands(level, new BlockPos(x, top, z)) ? new Vec3(at.x, top, at.z) : null;
    }

    private static boolean stands(ServerLevel level, BlockPos p) {
        var below = level.getBlockState(p.below()).getCollisionShape(level, p.below());
        // (ein Teppich trägt niemanden: Wer darauf steht, steht in seinem Block – bis Vorschau 27 maß der Thronsaal sich dort einen Block zu hoch)
        return free(level, p) && free(level, p.above()) && !below.isEmpty() && below.max(Direction.Axis.Y) > 0.26 && below.max(Direction.Axis.Y) <= 1.0 && level.getFluidState(p).isEmpty();
    }

    /** Leer oder nur ein Teppich. */
    private static boolean free(ServerLevel level, BlockPos p) {
        var shape = level.getBlockState(p).getCollisionShape(level, p);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) < 0.26;
    }

    /** Der Platz {@code row} in der Reihe vor dem Thron, {@code side} Blöcke neben der Mitte. */
    private static Vec3 spot(ServerLevel level, Session session, int row, double side) {
        Vec3 ahead = new Vec3(session.facing.getStepX(), 0.0, session.facing.getStepZ());
        Vec3 beside = new Vec3(-ahead.z, 0.0, ahead.x);
        Vec3 throne = Vec3.atBottomCenterOf(session.throne);
        double far = FIRST + (row == 0 ? 0.0 : 0.9 + ROW * row);
        for (double more : new double[] {0.0, 0.5, 1.0, -0.6, 1.8}) {
            Vec3 at = ground(level, throne.add(ahead.scale(far + more)).add(beside.scale(side)), 5);
            if (at != null) {
                return at;
            }
        }
        return throne.add(ahead.scale(far));
    }

    private static void place(ServerLevel level, Session session, Party party, int row) {
        boolean two = party.people.size() > 1;
        for (int i = 0; i < party.people.size(); i++) {
            double side = two ? (i == 0 ? -1.0 : 1.0) : row == 0 ? 0.0 : (row % 2 == 0 ? -0.7 : 0.7);
            party.people.get(i).send(spot(level, session, row, side), 0.40);
        }
        if (row > 0 && party.stage == Stage.COMES) {
            party.since = 0;
        }
    }

    /** Der Erste ist fertig: Er verbeugt sich, geht, und die anderen rücken auf. */
    private static void next(ServerLevel level, Session session) {
        if (session.row.isEmpty()) {
            return;
        }
        Party party = session.row.removeFirst();
        party.since = 0;
        for (CourtierEntity who : party.people) {
            who.asks(false);
            who.accuse(false);
            who.cheer(false);
            if (party.stage == Stage.TOLD && party.mood > 0 && party.trial == null) {
                who.act("verneigt");
            }
        }
        session.leaving.add(party);
    }

    private static void leave(ServerLevel level, Session session) {
        for (Iterator<Party> it = session.leaving.iterator(); it.hasNext(); ) {
            Party party = it.next();
            party.since++;
            if (party.since == (party.mood > 0 && party.trial == null ? 30 : 4)) {
                party.people.forEach(who -> who.send(party.home, 0.44));
            }
            boolean gone = true;
            for (CourtierEntity who : party.people) {
                if (who.isRemoved()) {
                    continue;
                }
                if (party.since > 60 && who.there(1.6) || party.since > 620) {
                    CourtierEntity.vanish(level, who);
                } else {
                    gone = false;
                }
            }
            if (gone) {
                it.remove();
            }
        }
    }

    /** Alle heute Angehörten zusammengefasst; wer noch wartet, kommt beim nächsten Mal. */
    private static void finish(ServerLevel level, Session session, ServerPlayer lord) {
        if (session.heard > 0) {
            lord.sendSystemMessage(Component.translatable("court.kingdomsatwar.closes", session.heard, signed(session.mood)).withStyle(ChatFormatting.GOLD));
        }
        dismiss(level.getServer(), session);
    }

    private static void dismiss(MinecraftServer server, Session session) {
        while (!session.row.isEmpty()) {
            Party party = session.row.removeFirst();
            party.since = 0;
            party.mood = 0;
            party.people.forEach(who -> {
                who.asks(false);
                who.accuse(false);
            });
            session.leaving.add(party);
        }
        session.closed = true;
    }

    /** Heute ist anderes wichtiger (die Krönung): Wer wartet, geht, und der Saal ist frei; ihre Bitten bleiben bis zum nächsten Mal. */
    public static void rest(ServerPlayer lord) {
        Session session = SESSIONS.remove(lord.getUUID());
        if (session != null) {
            for (List<Party> list : List.of(session.row, session.leaving)) {
                list.forEach(party -> party.people.forEach(who -> {
                    if (!who.isRemoved() && who.level() instanceof ServerLevel level) {
                        CourtierEntity.vanish(level, who);
                    }
                }));
            }
        }
    }

    static Component signed(int amount) {
        return Component.literal(amount > 0 ? "+" + amount : String.valueOf(amount)).withStyle(amount > 0 ? ChatFormatting.GREEN : amount < 0 ? ChatFormatting.RED : ChatFormatting.GRAY);
    }

    // =====================================================================================
    // Das Gespräch
    // =====================================================================================

    /** Ein Spieler spricht jemanden bei Hof an. */
    static boolean talk(ServerPlayer player, CourtierEntity who) {
        if (Heralds.knows(who)) {
            return Heralds.talk(player, who);
        }
        for (Session session : SESSIONS.values()) {
            for (int i = 0; i < session.row.size(); i++) {
                Party party = session.row.get(i);
                if (!party.people.contains(who)) {
                    continue;
                }
                if (!session.lord.equals(player.getUUID())) {
                    ServerPlayer lord = player.level().getServer().getPlayerList().getPlayer(session.lord);
                    player.sendOverlayMessage(Component.translatable("court.kingdomsatwar.not_you", who.personName(), lord == null ? "?" : lord.getName()).withStyle(ChatFormatting.GRAY));
                    return true;
                }
                if (i == 0 && (party.stage == Stage.ASKS || party.stage == Stage.TOLD)) {
                    show(player, session, party);
                } else {
                    player.sendOverlayMessage(Component.translatable(i == 0 ? "court.kingdomsatwar.soon" : "court.kingdomsatwar.queue", who.personName()).withStyle(ChatFormatting.GRAY));
                }
                return true;
            }
        }
        return false;
    }

    private static void show(ServerPlayer lord, Session session, Party party) {
        Ledger ledger = ledger(lord.level().getServer(), session.lord);
        CourtierEntity first = party.first();
        CourtierEntity last = party.people.getLast();
        int waiting = Math.max(0, ledger.today.size() - (party.stage == Stage.TOLD ? 0 : 1));
        ModNetwork.send(lord, new CourtViewPayload(party.trial != null ? party.trial.id() : party.plea.id, party.trial != null, first.getId(), last.getId(), first.personName(), last.personName(),
                first.trade(), first.isFeminine(), party.names, lord.hasInfiniteMaterials() ? Integer.MAX_VALUE : Coins.total(lord), waiting, ledger.name, queen(lord.level().getServer(), session.lord),
                party.asked, party.answer, party.right, party.coins, party.mood, party.fame, party.guest == null ? "" : party.noble().split("@")[1],
                party.guest == null ? 0 : Nobles.price(party.noble(), 0), party.loyalty));
    }

    /** Was der Spieler im Fenster angeklickt hat ({@link #CHOOSE} …). */
    public static void answer(ServerPlayer lord, int kind, int value) {
        Session session = SESSIONS.get(lord.getUUID());
        if (session == null || session.closed || session.row.isEmpty() || session.dimension != lord.level().dimension()) {
            return;
        }
        Party party = session.row.getFirst();
        switch (kind) {
            case CHOOSE -> choose(lord, session, party, value);
            case ASK -> {
                if (party.trial != null && party.stage == Stage.ASKS && value >= 0 && value < party.trial.witnesses().size() && Integer.bitCount(party.asked) < Trials.QUESTIONS) {
                    party.asked |= 1 << value;
                    show(lord, session, party);
                }
            }
            case JUDGE -> judge(lord, session, party, value);
            case NEXT -> {
                if (party.stage == Stage.TOLD) {
                    next(lord.level(), session);
                }
            }
            default -> {}
        }
    }

    private static void choose(ServerPlayer lord, Session session, Party party, int option) {
        if (party.plea == null || party.stage != Stage.ASKS || option < 0 || option >= party.plea.choices.size()) {
            return;
        }
        Pleas.Choice choice = party.plea.choices.get(option);
        int oath = party.guest == null ? 0 : Nobles.price(party.noble(), option);
        int coins = oath > 0 ? -oath : choice.coins;
        if (coins < 0 && !lord.hasInfiniteMaterials() && !Coins.pay(lord, -coins)) {
            lord.sendOverlayMessage(Component.translatable("court.kingdomsatwar.poor", Coins.format(-coins)).withStyle(ChatFormatting.RED));
            return;
        }
        ServerLevel level = lord.level();
        Ledger ledger = ledger(level.getServer(), session.lord);
        if (choice.coins < 0) {
            ledger.spent -= choice.coins;
        }
        if (party.guest != null) {
            party.loyalty = Nobles.answered(lord, party.noble(), option, party.first(), party.home);
        } else if (choice.mood <= -3) {
            ledger.cold++;
        }
        if (choice.item != null) {
            hand(lord, choice.item.get());
        }
        switch (choice.special) {
            case RECRUIT -> recruit(lord, party);
            case DRILL -> SoldierEntity.soldiersOf(lord, 64.0).forEach(man -> man.gainCombatExperience(14.0f));
            case RUMOUR -> {
                Realm foe = foe(level);
                var captain = foe == null ? null : Captains.rumour(level.getServer().overworld(), foe, lord, level.getRandom().nextFloat() < 0.75f);
                lord.sendSystemMessage(captain == null ? Component.translatable("court.kingdomsatwar.rumour.none").withStyle(ChatFormatting.GRAY)
                        : Component.translatable("court.kingdomsatwar.rumour", captain.fullName().withStyle(ChatFormatting.WHITE), captain.title()).withStyle(ChatFormatting.GRAY));
            }
            default -> {}
        }
        if (choice.later != null) {
            ledger.promises.add(new Promise(party.plea.id, option, level.getRandom().nextFloat() < choice.later.chance(), ledger.day + 1, party.names));
        }
        if (party.plea.id.equals("cat") && option == 0) {
            Achievements.grant(lord, "kingdoms/cat_knight");
        }
        tell(lord, session, party, option, Math.max(0, coins), coins, choice.mood, choice.fame, true);
    }

    private static void judge(ServerPlayer lord, Session session, Party party, int verdict) {
        if (party.trial == null || party.stage != Stage.ASKS || verdict < Trials.FINE || verdict > Trials.ACQUIT) {
            return;
        }
        Ledger ledger = ledger(lord.level().getServer(), session.lord);
        Trials.Effect effect = Trials.judge(party.trial, verdict);
        if (effect.right()) {
            ledger.right++;
        } else {
            ledger.wrong++;
        }
        if (verdict == Trials.MERCY) {
            ledger.mercy++;
        } else if (verdict == Trials.JAIL) {
            ledger.stern++;
        }
        if (ledger.right >= 5) {
            Achievements.grant(lord, "kingdoms/judge");
        }
        tell(lord, session, party, verdict, effect.coins(), effect.coins(), effect.mood(), effect.fame(), effect.right());
    }

    /** Die Antwort ist gegeben: Geld, Stimmung und Ansehen ändern sich, die Leute zeigen, was sie davon halten, und im Fenster steht, was daraus wird. */
    private static void tell(ServerPlayer lord, Session session, Party party, int answer, int earned, int coins, int mood, int fame, boolean right) {
        ServerLevel level = lord.level();
        MinecraftServer server = level.getServer();
        Ledger ledger = ledger(server, session.lord);
        if (earned > 0) {
            Coins.give(lord, earned);
        }
        Town town = town(level, session);
        if (town != null && mood != 0) {
            mood(server, town.id(), mood);
        }
        if (fame != 0) {
            Reputation.add(lord, fame);
        }
        party.answer = answer;
        party.coins = coins;
        party.mood = mood;
        party.fame = fame;
        party.right = right;
        party.stage(Stage.TOLD);
        ledger.today.remove(party.id);
        if (party.guest == null) {
            ledger.seen.add(party.id);
        }
        while (ledger.seen.size() > KEEP) {
            ledger.seen.removeFirst();
        }
        ledger.heard++;
        session.heard++;
        session.mood += mood;
        String name = ledger.epithet();
        if (!name.equals(ledger.name)) {
            ledger.name = name;
            if (!name.isEmpty()) {
                lord.sendSystemMessage(Component.translatable("court.kingdomsatwar.called", epithet(name, queen(server, session.lord)).copy().withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.YELLOW));
            }
        }
        save(server);
        // wie sie es aufnehmen
        if (coins != 0) {
            level.playSound(null, session.throne, SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 0.6f, 1.7f);
        }
        CourtierEntity glad = party.trial == null ? party.first() : party.trial.guilty() == (answer != Trials.ACQUIT) ? party.first() : party.people.getLast();
        for (CourtierEntity who : party.people) {
            who.asks(false);
            boolean happy = party.guest != null ? party.loyalty > 0 : party.trial == null ? mood > 0 : who == party.people.getLast() ? answer >= Trials.MERCY : answer != Trials.ACQUIT;
            who.playSound(happy ? ModSounds.humanYes(who.isFeminine()) : ModSounds.humanNo(who.isFeminine()), 0.8f, who.getVoicePitch());
            level.sendParticles(happy ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SMOKE, who.getX(), who.getY() + who.getBbHeight() * 0.8, who.getZ(), happy ? 9 : 5, 0.35, 0.35, 0.35, 0.01);
            if (party.guest != null && oath(party) && answer == 0) {
                who.kneel(true);                                                               // (der Eid: auf ein Knie)
            } else if (happy && mood >= 5 && who == glad) {
                who.accuse(false);
                who.cheer(true);
            } else if (happy) {
                who.accuse(false);
                who.act(mood > 1 ? "lacht" : "nickt");
            } else {
                who.act(mood < -2 ? "schaut" : "kratzt");
            }
        }
        show(lord, session, party);
    }

    private static boolean oath(Party party) {
        return party.noble().startsWith(Nobles.OATH);
    }

    private static @Nullable Town town(ServerLevel level, Session session) {
        Town land = TownLand.at(level, session.throne);
        return land != null ? land : Towns.of(level.getServer()).ruledBy(session.lord);
    }

    /** Die Stimmung einer Siedlung hebt oder senkt sich. */
    static void mood(MinecraftServer server, UUID town, int by) {
        ReignState.Rule rule = Reign.rule(server, town);
        rule.setMood(rule.mood() + by);
        ReignState.of(server).save(server);
    }

    static void hand(ServerPlayer lord, ItemStack stack) {
        if (!lord.getInventory().add(stack)) {
            lord.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** Aus dem Bittsteller wird ein Speerträger (ist das Heer schon voll, kommt das Geld zurück). */
    private static void recruit(ServerPlayer lord, Party party) {
        ServerLevel level = lord.level();
        if (Recruitment.armySize(level, lord.getUUID()) >= Recruitment.armyLimit(lord)) {
            lord.sendSystemMessage(Component.translatable("court.kingdomsatwar.recruit.full", party.first().personName()).withStyle(ChatFormatting.GRAY));
            Coins.give(lord, 18);
            return;
        }
        SoldierEntity man = ModEntities.SOLDIERS.get(SoldierType.SPEARMAN).get().create(level, EntitySpawnReason.EVENT);
        if (man == null) {
            return;
        }
        Vec3 at = party.first().position();
        man.equip();
        man.setVariant(level.getRandom().nextInt(SoldierType.SPEARMAN.variants()));
        man.setHealth(man.getMaxHealth());
        man.snapTo(party.home.x, party.home.y, party.home.z, 0.0f, 0.0f);
        level.addFreshEntity(man);
        man.hireBy(lord);
        man.setCustomName(Component.literal(party.first().personName()));
        level.playSound(null, BlockPos.containing(at), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        lord.sendSystemMessage(Component.translatable("court.kingdomsatwar.recruit", party.first().personName()).withStyle(ChatFormatting.GREEN));
    }

    // =====================================================================================
    // Am Tag danach
    // =====================================================================================

    /** Was gestern versprochen wurde, zeigt sich heute: eine Nachricht vom Hof. */
    private static void deliver(MinecraftServer server) {
        long day = PlayerRealms.day(server);
        long time = Math.floorMod(server.overworld().getOverworldClockTime(), 24_000L);
        Collection<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (ServerPlayer player : players) {
            Ledger ledger = server.overworld().getData(ModAttachments.COURT).ledgers.get(player.getUUID());
            if (ledger == null || ledger.promises.isEmpty() || player.isSpectator() || !player.isAlive()) {
                continue;
            }
            for (Promise promise : List.copyOf(ledger.promises)) {
                if (day > promise.day || day == promise.day && time > 900L) {
                    ledger.promises.remove(promise);
                    save(server);
                    keep(player, promise);
                    break;                                                                     // (eine nach der anderen)
                }
            }
        }
    }

    private static void keep(ServerPlayer player, Promise promise) {
        Pleas.Plea plea = Pleas.of(promise.plea);
        Pleas.Later later = plea == null || promise.option >= plea.choices.size() ? null : plea.choices.get(promise.option).later;
        if (later == null) {
            return;
        }
        Pleas.Fate fate = promise.good ? later.good() : later.bad();
        int coins = fate.coins();
        if (coins > 0) {
            Coins.give(player, coins);
        } else if (coins < 0 && !player.hasInfiniteMaterials() && Coins.canAfford(player, -coins)) {
            Coins.pay(player, -coins);
        }
        if (fate.item() != null) {
            hand(player, fate.item().get());
        }
        MinecraftServer server = player.level().getServer();
        Town town = Towns.of(server).ruledBy(player.getUUID());
        if (town != null && fate.mood() != 0) {
            mood(server, town.id(), fate.mood());
        }
        String key = "court.kingdomsatwar.plea." + promise.plea + "." + (promise.option + 1) + ".later" + (later.chance() >= 1.0f ? "" : promise.good ? ".good" : ".bad");
        player.sendSystemMessage(Component.translatable("court.kingdomsatwar.news", Component.translatable(key, promise.names.toArray()).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GOLD));
        if (coins != 0) {
            player.sendSystemMessage(Component.translatable(coins > 0 ? "court.kingdomsatwar.news.coins" : "court.kingdomsatwar.news.lost", Coins.format(Math.abs(coins))).withStyle(ChatFormatting.GRAY));
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 1.0f, 1.0f);
    }

    /** Das Gespräch, das gerade wartet, noch einmal öffnen; {@code false}: Es wartet keins. */
    static boolean reopen(ServerPlayer lord) {
        Session session = SESSIONS.get(lord.getUUID());
        if (session == null || session.closed || session.row.isEmpty()) {
            return false;
        }
        Party party = session.row.getFirst();
        if (party.stage != Stage.ASKS && party.stage != Stage.TOLD) {
            return false;
        }
        show(lord, session, party);
        return true;
    }

    /** Wie es um seinen Hof steht. */
    static List<Component> status(ServerPlayer lord) {
        MinecraftServer server = lord.level().getServer();
        Ledger ledger = ledger(server, lord.getUUID());
        List<Component> out = new ArrayList<>();
        Component name = epithet(server, lord.getUUID());
        out.add(Component.translatable("court.kingdomsatwar.status", ledger.heard, ledger.right, ledger.wrong).withStyle(ChatFormatting.GOLD));
        if (!name.getString().isEmpty()) {
            out.add(Component.translatable("court.kingdomsatwar.called", name.copy().withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.YELLOW));
        }
        boolean fresh = ledger.day != PlayerRealms.day(server);
        out.add(Component.translatable(fresh || !ledger.today.isEmpty() ? "court.kingdomsatwar.status.sit" : "court.kingdomsatwar.nobody").withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** So viele Antworten hat diese Bitte. */
    public static int options(String plea) {
        Pleas.Plea one = Pleas.of(plea);
        return one == null ? 0 : one.choices.size();
    }

    /** Was diese Antwort bringt (unter null: kostet). */
    public static int coins(String plea, int option) {
        Pleas.Plea one = Pleas.of(plea);
        return one == null || option < 0 || option >= one.choices.size() ? 0 : one.choices.get(option).coins;
    }

    // =====================================================================================
    // Für Befehle, Prüfungen und Vorführungen
    // =====================================================================================

    public static List<String> pleas() {
        return Pleas.ALL.stream().map(plea -> plea.id).toList();
    }

    /** Welche Texte zum nächsten Tag diese Antwort braucht (Anhängsel des Schlüssels). */
    public static List<String> later(String plea, int option) {
        Pleas.Plea one = Pleas.of(plea);
        Pleas.Later later = one == null ? null : one.choices.get(option).later;
        return later == null ? List.of() : later.chance() >= 1.0f ? List.of("") : List.of(".good", ".bad");
    }

    /** Morgen ist heute: Es kommen neue Leute (mit {@code ids} genau diese, etwa {@code plea:well}). */
    public static void renew(MinecraftServer server, UUID lord, String... ids) {
        Ledger ledger = ledger(server, lord);
        ledger.day = ids.length == 0 ? Long.MIN_VALUE : PlayerRealms.day(server);
        ledger.today.clear();
        ledger.today.addAll(List.of(ids));
        if (ids.length == 0) {
            ledger.seen.clear();
            ledger.promises.replaceAll(p -> new Promise(p.plea, p.option, p.good, Long.MIN_VALUE, p.names));
        }
        save(server);
    }

    public static void reset(MinecraftServer server, UUID lord) {
        Session session = SESSIONS.remove(lord);
        if (session != null) {
            for (List<Party> list : List.of(session.row, session.leaving)) {
                list.forEach(party -> party.people.forEach(CourtierEntity::discard));
            }
        }
        server.overworld().getData(ModAttachments.COURT).ledgers.remove(lord);
        save(server);
    }

    /** Wie weit der Erste in der Reihe ist („-“: niemand da), für Prüfungen. */
    public static String stage(UUID lord) {
        Session session = SESSIONS.get(lord);
        return session == null ? "zu" : session.row.isEmpty() ? "-" : session.row.getFirst().stage + " " + session.row.getFirst().id;
    }

    public static @Nullable CourtierEntity first(UUID lord) {
        Session session = SESSIONS.get(lord);
        return session == null || session.row.isEmpty() ? null : session.row.getFirst().first();
    }

    public static @Nullable CourtierEntity second(UUID lord) {
        Session session = SESSIONS.get(lord);
        return session == null || session.row.isEmpty() ? null : session.row.getFirst().people.getLast();
    }

    public static int heard(MinecraftServer server, UUID lord) {
        return ledger(server, lord).heard;
    }

    public static int promises(MinecraftServer server, UUID lord) {
        return ledger(server, lord).promises.size();
    }

    /** Ein Gast tut etwas (Vorführungen). */
    public static void gesture(Townsfolk who, String act) {
        if (who instanceof CourtierEntity courtier) {
            courtier.act(act);
        }
    }
}
