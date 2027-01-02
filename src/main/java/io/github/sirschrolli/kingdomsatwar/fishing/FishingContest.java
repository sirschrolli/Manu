package io.github.sirschrolli.kingdomsatwar.fishing;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Angling;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Angelwettbewerb (seit 3.7.8): Alle acht Tage, drei Tage nach dem Dorffest, lädt in jedem Dorf der Fischer zum Wettangeln – von sieben
 * Uhr früh bis Sonnenuntergang. Wer in der Nähe des Dorfs ({@link #RADIUS}) angelt, ist dabei: Es zählt der größte Fisch, den er dort fängt (die
 * Größe würfelt das Angeln ohnehin, {@link FishSpecies#rollSize}). Mit ihm angeln der Fischer und bis zu zwei Nachbarn; ihr Fang des
 * Tages steht schon am Morgen fest und wird nach und nach bekannt. Oben zeigt eine Leiste, wer vorn liegt und wie lange es noch geht.
 * Bei Sonnenuntergang wird verkündet: Die ersten drei Angler bekommen den goldenen, silbernen oder bronzenen Angelpokal (mit Dorf, Fisch
 * und Größe darauf) und ein paar Münzen; wer gewinnt, hat „Der größte Fisch“, und wer in allen vier Jahreszeiten gewonnen hat, ist
 * „Anglerkönig“.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class FishingContest {
    /** So viele Tage nach Vollmond, also drei Tage nach dem Dorffest ({@link Seasons#monthly}). */
    public static final int DAY = 6;
    /** Von sieben Uhr früh … */
    public static final long FROM = 1000L;
    /** … bis Sonnenuntergang. */
    public static final long UNTIL = 12000L;
    /** So weit (waagrecht) vom Dorfplatz zählt ein Fang. */
    public static final double RADIUS = 80.0;
    /** So weit um einen Spieler herum laden die Dörfer zum Wettbewerb. */
    static final double REACH = 96.0;

    /** Die Wettbewerbe des Tages, je Dorfplatz. */
    private static final Map<BlockPos, Contest> CONTESTS = new LinkedHashMap<>();
    /** Der Tag, zu dem die Wettbewerbe gehören. */
    private static long running = Long.MIN_VALUE;
    private static long announced = Long.MIN_VALUE;
    /** Heute ist Wettbewerb, auch außer der Reihe (Befehl, Tests); -1: nur nach dem Kalender. */
    private static long forcedDay = -1L;
    /** An diesem Tag ist der Wettbewerb schon vorbei (der Befehl hat ihn vorzeitig beendet). */
    private static long closedDay = Long.MIN_VALUE;
    /** Für Tests: diese Tageszeit gilt; -1: die der Welt. */
    public static long testTime = -1L;

    private FishingContest() {}

    // =====================================================================================
    // Der Kalender
    // =====================================================================================

    /** Ist der Tag {@code day} ein Wettbewerbstag (nach dem Kalender)? */
    public static boolean contestDay(long day) {
        return Seasons.monthly(day, DAY);
    }

    /** Wird an diesem Tag zu dieser Tageszeit geangelt (nach dem Kalender)? */
    public static boolean open(long day, long time) {
        return contestDay(day) && time >= FROM && time < UNTIL;
    }

    /** Die Tageszeit der Oberwelt (0 = Sonnenaufgang; für Tests überschreibbar). */
    public static long time(Level level) {
        return testTime >= 0 ? testTime : Math.floorMod(level.getOverworldClockTime(), 24000L);
    }

    /** Läuft gerade ein Wettbewerb (heute, in den Stunden des Wettbewerbs)? */
    public static boolean open(Level level) {
        long day = Seasons.day(level);
        long time = time(level);
        if (closedDay == day) {
            return false;
        }
        if (forcedDay >= 0 && forcedDay == day) {
            return time >= FROM && time < UNTIL;
        }
        return Seasons.enabled(level.getServer()) && open(day, time);
    }

    /** In wie vielen Tagen der nächste Wettbewerb ist (0: heute) – nach dem Kalender. */
    public static long daysUntil(long day) {
        long next = day;
        while (!contestDay(next)) {
            next++;
        }
        return next - day;
    }

    /** Für Befehl und Vorführung: springt zum Morgen des nächsten Wettbewerbs (halb acht); läuft heute einer, bleibt alles, wie es ist. */
    public static long jump(ServerLevel level) {
        long day = Seasons.day(level);
        if (contestDay(day) && time(level) < UNTIL && closedDay != day) {
            if (time(level) < FROM) {
                setClock(level, day * 24000L + FROM + 500L);
            }
            return day;
        }
        long target = day + daysUntil(day + 1) + 1;
        setClock(level, target * 24000L + FROM + 500L);
        return target;
    }

    private static void setClock(ServerLevel level, long ticks) {
        level.registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD)
                .ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    /** Für Befehl und Tests: heute ist Wettbewerb, auch außer der Reihe – oder nicht mehr. */
    public static void force(Level level, boolean on) {
        forcedDay = on ? Seasons.day(level) : -1L;
        if (on && closedDay == Seasons.day(level)) {
            closedDay = Long.MIN_VALUE;
        }
    }

    /** Für den Befehl: Die Wettbewerbe von heute enden gleich (mit Siegerehrung) – heute gibt es keinen mehr. */
    public static void close(ServerLevel level) {
        finishAll(level);
        closedDay = Seasons.day(level);
    }

    /** Für Tests: alles zurück (die Leisten weg, kein Wettbewerb mehr). */
    public static void reset() {
        for (Contest contest : CONTESTS.values()) {
            contest.bar.removeAllPlayers();
        }
        CONTESTS.clear();
        running = Long.MIN_VALUE;
        announced = Long.MIN_VALUE;
        forcedDay = -1L;
        closedDay = Long.MIN_VALUE;
        testTime = -1L;
    }

    // =====================================================================================
    // Ein Wettbewerb
    // =====================================================================================

    /** Ein Fang im Wettbewerb: wer (ein Spieler oder ein Dorfbewohner), welcher Fisch, wie groß, wann (Tageszeit). */
    public record Entry(String name, @Nullable UUID player, FishSpecies species, int cm, long time) {
        public Component fish() {
            return new ItemStack(this.species.item()).getHoverName();
        }
    }

    /** Ein Dorfbewohner, der mitangelt: Sein Fang des Tages steht am Morgen fest und wird nach und nach bekannt. */
    public static final class Rival {
        final String name;
        final List<Entry> catches = new ArrayList<>();

        Rival(String name) {
            this.name = name;
        }

        /** Sein größter Fisch bis zur Tageszeit {@code time} (oder {@code null}). */
        public @Nullable Entry best(long time) {
            Entry best = null;
            for (Entry entry : this.catches) {
                if (entry.time() <= time && (best == null || entry.cm() > best.cm())) {
                    best = entry;
                }
            }
            return best;
        }

        public String name() {
            return this.name;
        }
    }

    public static final class Contest {
        final BlockPos center;
        final String village;
        final long day;
        final List<Rival> rivals = new ArrayList<>();
        final Map<UUID, Entry> anglers = new LinkedHashMap<>();
        final ServerBossEvent bar;
        /** Wer zuletzt als Führender verkündet wurde. */
        @Nullable Entry leader;
        boolean over;

        Contest(BlockPos center, String village, long day) {
            this.center = center.immutable();
            this.village = village;
            this.day = day;
            this.bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        }

        public BlockPos center() {
            return this.center;
        }

        public String village() {
            return this.village;
        }

        public List<Rival> rivals() {
            return this.rivals;
        }

        /** Das Dorf in Meldungen: „in Birkenau“ (oder „im Dorf“, wenn es keinen Namen hat). */
        Component where() {
            return this.village.isEmpty() ? Component.translatable("message.kingdomsatwar.fishing_contest.village")
                    : Component.translatable("message.kingdomsatwar.fishing_contest.in", this.village);
        }

        /** Für Tests und Vorführung: Dieser Dorfbewohner fängt um {@code time} diesen Fisch (zusätzlich zu seinem übrigen Fang). */
        public void plant(String name, FishSpecies species, int cm, long time) {
            Rival rival = this.rivals.stream().filter(r -> r.name.equals(name)).findFirst().orElse(null);
            if (rival == null) {
                rival = new Rival(name);
                this.rivals.add(rival);
            }
            rival.catches.add(new Entry(name, null, species, cm, time));
        }

        /** Für Tests und Vorführung: Die Dorfbewohner fangen nichts (nur, was man ihnen danach {@link #plant pflanzt}). */
        public void clearRivals() {
            this.rivals.clear();
        }

        /** Die Rangliste zur Tageszeit {@code time}: der größte Fisch zuerst, bei gleicher Größe der frühere. */
        public List<Entry> ranking(long time) {
            List<Entry> all = new ArrayList<>(this.anglers.values());
            for (Rival rival : this.rivals) {
                Entry best = rival.best(time);
                if (best != null) {
                    all.add(best);
                }
            }
            all.sort(Comparator.comparingInt(Entry::cm).reversed().thenComparingLong(Entry::time));
            return all;
        }

        /** Der wievielte ist dieser Spieler (ab 1; 0: nicht dabei)? */
        public int place(UUID player, long time) {
            List<Entry> ranking = this.ranking(time);
            for (int i = 0; i < ranking.size(); i++) {
                if (player.equals(ranking.get(i).player())) {
                    return i + 1;
                }
            }
            return 0;
        }

        public @Nullable Entry angler(UUID player) {
            return this.anglers.get(player);
        }

        /** Ist dieser Ort nah genug am Dorfplatz (waagrecht)? */
        boolean near(Vec3 pos) {
            double dx = pos.x - (this.center.getX() + 0.5);
            double dz = pos.z - (this.center.getZ() + 0.5);
            return dx * dx + dz * dz <= RADIUS * RADIUS;
        }

        /** Die Spieler am Wasser des Dorfs (in der Oberwelt, keine Zuschauer). */
        List<ServerPlayer> audience(ServerLevel level) {
            List<ServerPlayer> list = new ArrayList<>();
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && this.near(player.position())) {
                    list.add(player);
                }
            }
            return list;
        }

        /** Die Leiste oben: das Dorf, wer vorn liegt – und wie lange es noch geht. */
        void updateBar(long time) {
            List<Entry> ranking = this.ranking(time);
            MutableComponent name = Component.translatable("bossbar.kingdomsatwar.fishing_contest", this.where());
            if (ranking.isEmpty()) {
                name.append(Component.translatable("bossbar.kingdomsatwar.fishing_contest.none"));
            } else {
                Entry lead = ranking.getFirst();
                name.append(Component.translatable("bossbar.kingdomsatwar.fishing_contest.lead", lead.name(), lead.fish(), lead.cm()));
            }
            this.bar.setName(name);
            this.bar.setProgress(Math.clamp(1.0f - (float) (time - FROM) / (UNTIL - FROM), 0.0f, 1.0f));
        }
    }

    /** Der Wettbewerb am Dorfplatz {@code center} (oder {@code null}). */
    public static @Nullable Contest at(BlockPos center) {
        return CONTESTS.get(center);
    }

    /** Der Wettbewerb, zu dessen Dorf dieser Ort gehört (der nächste Dorfplatz; oder {@code null}). */
    public static @Nullable Contest near(Vec3 pos) {
        Contest best = null;
        double distance = Double.MAX_VALUE;
        for (Contest contest : CONTESTS.values()) {
            double d = pos.distanceToSqr(Vec3.atCenterOf(contest.center));
            if (!contest.over && contest.near(pos) && d < distance) {
                best = contest;
                distance = d;
            }
        }
        return best;
    }

    /**
     * Ein Dorf lädt zum Wettbewerb (wenn es nicht schon dabei ist): mit dem Fischer und bis zu zwei weiteren Bewohnern – den nächsten am
     * Dorfplatz. Ihr Fang des Tages wird am Morgen ausgewürfelt (fest nach Dorf und Tag).
     */
    public static Contest open(ServerLevel level, BlockPos center, String village) {
        Contest contest = CONTESTS.get(center);
        if (contest != null) {
            return contest;
        }
        long day = Seasons.day(level);
        contest = new Contest(center, village, day);
        List<VillagerEntity> residents = new ArrayList<>(level.getEntitiesOfClass(VillagerEntity.class,
                new AABB(center).inflate(VillagerEntity.VILLAGE_RADIUS + 16.0, 32.0, VillagerEntity.VILLAGE_RADIUS + 16.0),
                v -> center.equals(v.getVillageCenter()) && !v.isVampire() && v.hasCustomName()));
        residents.sort(Comparator.comparingInt((VillagerEntity v) -> v.getProfession() == VillageProfession.FISHER ? 0 : 1)
                .thenComparingDouble(v -> v.distanceToSqr(Vec3.atCenterOf(center))));
        RandomSource random = RandomSource.create(center.asLong() * 31L + day * 0x9E3779B97F4A7C15L);
        FishSpecies[] pool = pool(level, center);
        for (VillagerEntity resident : residents) {
            if (contest.rivals.size() >= 3) {
                break;
            }
            boolean fisher = resident.getProfession() == VillageProfession.FISHER;
            Rival rival = new Rival(resident.getName().getString());
            int casts = fisher ? 4 : 2 + random.nextInt(2);
            for (int i = 0; i < casts; i++) {
                long time = FROM + 300L + random.nextInt((int) (UNTIL - FROM - 600L));
                FishSpecies species = pool[random.nextInt(pool.length)];
                rival.catches.add(new Entry(rival.name, null, species, species.rollSize(random, fisher && random.nextInt(3) > 0), time));
            }
            contest.rivals.add(rival);
        }
        CONTESTS.put(contest.center, contest);
        KingdomsAtWar.LOGGER.info("[Angelwettbewerb] {} bei {} (Tag {}): {} Bewohner angeln mit", village, center, day, contest.rivals.size());
        return contest;
    }

    /**
     * Was die Bewohner fangen: die Allerweltsfische ihrer Gegend – im Kalten Forellen, Saiblinge, Hechte und Lachse, im Warmen Karpfen,
     * Schlammspringer und Piranhas, sonst Karpfen, Barsche, Forellen, Hechte und Lachse; selten ein Stör (im Warmen ein Arapaima).
     */
    static FishSpecies[] pool(ServerLevel level, BlockPos center) {
        float temperature = level.getBiome(center).value().getBaseTemperature();
        if (temperature < 0.3f) {
            return new FishSpecies[] {FishSpecies.BROOK_TROUT, FishSpecies.BROOK_TROUT, FishSpecies.ARCTIC_CHAR, FishSpecies.ARCTIC_CHAR,
                    FishSpecies.PIKE, FishSpecies.SALMON, FishSpecies.SALMON, FishSpecies.RIVER_PERCH, FishSpecies.STURGEON};
        }
        if (temperature >= 1.0f) {
            return new FishSpecies[] {FishSpecies.CARP, FishSpecies.CARP, FishSpecies.MUDSKIPPER, FishSpecies.PIRANHA, FishSpecies.PIRANHA,
                    FishSpecies.RIVER_PERCH, FishSpecies.CARP, FishSpecies.PIKE, FishSpecies.ARAPAIMA};
        }
        return new FishSpecies[] {FishSpecies.CARP, FishSpecies.CARP, FishSpecies.RIVER_PERCH, FishSpecies.RIVER_PERCH, FishSpecies.BROOK_TROUT,
                FishSpecies.BROOK_TROUT, FishSpecies.PIKE, FishSpecies.PIKE, FishSpecies.SALMON, FishSpecies.STURGEON};
    }

    // =====================================================================================
    // Der Fang
    // =====================================================================================

    /** Ein Fisch ist gefangen (aus {@link Fishing}): Läuft am Wasser eines Dorfs der Wettbewerb, zählt er dort. */
    public static void caught(ServerPlayer player, FishSpecies species, int cm, Vec3 where) {
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !open(level)) {
            return;
        }
        invite(level, player);
        Contest contest = near(where);
        if (contest != null) {
            enter(level, contest, player, species, cm, time(level));
        }
    }

    /** Der Fang zählt im Wettbewerb: Ist er größer als der bisher beste des Spielers, rückt er damit auf. */
    public static void enter(ServerLevel level, Contest contest, ServerPlayer player, FishSpecies species, int cm, long time) {
        UUID id = player.getUUID();
        Entry before = contest.anglers.get(id);
        if (before != null && before.cm() >= cm) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.fishing_contest.smaller", contest.where(), before.fish(),
                    before.cm(), contest.place(id, time)).withStyle(ChatFormatting.GRAY));
            return;
        }
        Entry entry = new Entry(player.getName().getString(), id, species, cm, time);
        contest.anglers.put(id, entry);
        List<Entry> ranking = contest.ranking(time);
        int place = contest.place(id, time);
        player.sendSystemMessage(Component.translatable(before == null ? "message.kingdomsatwar.fishing_contest.joined"
                : "message.kingdomsatwar.fishing_contest.better", contest.where(), entry.fish(), cm, place, ranking.size())
                .withStyle(ChatFormatting.AQUA));
        if (place == 1 && (contest.leader == null || !id.equals(contest.leader.player()))) {
            contest.leader = entry;
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.fishing_contest.you_lead", contest.where())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
            for (ServerPlayer other : contest.audience(level)) {
                if (other != player) {
                    other.sendSystemMessage(leads(contest, entry));
                }
            }
        } else if (place == 1) {
            contest.leader = entry;
        }
        contest.updateBar(time);
    }

    private static Component leads(Contest contest, Entry lead) {
        return Component.translatable("message.kingdomsatwar.fishing_contest.leads", lead.name(), lead.fish(), lead.cm(), contest.where())
                .withStyle(ChatFormatting.YELLOW);
    }

    // =====================================================================================
    // Der Tag
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20L != 13L) {
            return;
        }
        long day = Seasons.day(level);
        if (!open(level)) {
            if (!CONTESTS.isEmpty()) {
                finishAll(level);
            }
            // ein Tag, ein Wettbewerb: Wer danach die Uhr zurückdreht, angelt nicht noch einmal um den Pokal
            if (running == day && time(level) >= UNTIL) {
                closedDay = day;
            }
            return;
        }
        if (running != day) {
            if (!CONTESTS.isEmpty()) {
                finishAll(level);
            }
            running = day;
        }
        if (announced != day) {
            announced = day;
            for (ServerPlayer player : level.players()) {
                announce(player);
            }
            KingdomsAtWar.LOGGER.info("[Angelwettbewerb] Tag {}", day);
        }
        if (level.getGameTime() % 100L == 13L) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    invite(level, player);
                }
            }
        }
        long time = time(level);
        for (Contest contest : CONTESTS.values()) {
            tick(level, contest, time);
        }
    }

    /** Die Dörfer um den Spieler laden zum Wettbewerb – jedes, in dem ein Fischer wohnt. */
    static void invite(ServerLevel level, ServerPlayer player) {
        Map<BlockPos, String> villages = new LinkedHashMap<>();
        for (VillagerEntity villager : level.getEntitiesOfClass(VillagerEntity.class, player.getBoundingBox().inflate(REACH, 32.0, REACH),
                v -> v.getProfession() == VillageProfession.FISHER && !v.isVampire() && v.getVillageCenter() != null)) {
            villages.putIfAbsent(villager.getVillageCenter(), villager.getVillageName());
        }
        for (Map.Entry<BlockPos, String> village : villages.entrySet()) {
            if (!CONTESTS.containsKey(village.getKey())) {
                open(level, village.getKey(), village.getValue());
            }
        }
    }

    /** Jede Sekunde: Was die Bewohner fangen, wird bekannt; die Leiste zeigt den Stand und wer am Wasser ist, sieht sie. */
    static void tick(ServerLevel level, Contest contest, long time) {
        List<Entry> ranking = contest.ranking(time);
        Entry lead = ranking.isEmpty() ? null : ranking.getFirst();
        if (lead != null && lead.player() == null && !lead.equals(contest.leader)) {
            contest.leader = lead;
            for (ServerPlayer player : contest.audience(level)) {
                player.sendSystemMessage(leads(contest, lead));
            }
        }
        contest.updateBar(time);
        List<ServerPlayer> audience = contest.audience(level);
        for (ServerPlayer player : List.copyOf(contest.bar.getPlayers())) {
            if (!audience.contains(player)) {
                contest.bar.removePlayer(player);
            }
        }
        for (ServerPlayer player : audience) {
            contest.bar.addPlayer(player);
        }
    }

    // =====================================================================================
    // Sonnenuntergang: die Sieger
    // =====================================================================================

    /** Alle Wettbewerbe gehen zu Ende (Sonnenuntergang, ein neuer Tag oder der Befehl). */
    public static void finishAll(ServerLevel level) {
        for (Contest contest : List.copyOf(CONTESTS.values())) {
            finish(level, contest);
        }
        CONTESTS.clear();
    }

    /**
     * Ein Wettbewerb geht zu Ende: Die Rangliste wird verkündet (wer am Wasser ist und wer mitgeangelt hat, hört sie); die ersten drei
     * Angler bekommen ihren Pokal und ein paar Münzen.
     */
    public static void finish(ServerLevel level, Contest contest) {
        if (contest.over) {
            return;
        }
        contest.over = true;
        contest.bar.removeAllPlayers();
        CONTESTS.remove(contest.center);
        List<Entry> ranking = contest.ranking(UNTIL);
        if (contest.anglers.isEmpty()) {
            return;
        }
        List<ServerPlayer> told = new ArrayList<>(contest.audience(level));
        for (UUID id : contest.anglers.keySet()) {
            ServerPlayer angler = level.getServer().getPlayerList().getPlayer(id);
            if (angler != null && !told.contains(angler)) {
                told.add(angler);
            }
        }
        for (ServerPlayer player : told) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.fishing_contest.over", contest.where())
                    .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
            for (int i = 0; i < Math.min(3, ranking.size()); i++) {
                Entry entry = ranking.get(i);
                int color = color(i);
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.fishing_contest.rank", i + 1, entry.name(), entry.fish(),
                        entry.cm()).withStyle(style -> style.withColor(color)));
            }
        }
        for (int i = 0; i < ranking.size(); i++) {
            Entry entry = ranking.get(i);
            ServerPlayer angler = entry.player() == null ? null : level.getServer().getPlayerList().getPlayer(entry.player());
            if (angler == null) {
                continue;
            }
            if (i < 3) {
                award(level, angler, contest, entry, i);
            } else {
                angler.sendSystemMessage(Component.translatable("message.kingdomsatwar.fishing_contest.placed", i + 1, ranking.size())
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        KingdomsAtWar.LOGGER.info("[Angelwettbewerb] {} vorbei: {}", contest.village, ranking.isEmpty() ? "-" : ranking.getFirst());
    }

    /** Der Pokal (mit Dorf, Fisch und Größe), die Münzen, der Titel; dem Sieger der Erfolg. */
    static void award(ServerLevel level, ServerPlayer player, Contest contest, Entry entry, int place) {
        ItemStack trophy = trophy(place, contest, entry);
        give(player, trophy);
        switch (place) {
            case 0 -> give(player, new ItemStack(ModItems.SILVER_COIN.get(), 3));
            case 1 -> give(player, new ItemStack(ModItems.SILVER_COIN.get(), 1));
            default -> give(player, new ItemStack(ModItems.BRONZE_COIN.get(), 4));
        }
        int color = color(place);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 25));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.kingdomsatwar.fishing_contest.place." + (place + 1))
                .withStyle(style -> style.withColor(color))));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.kingdomsatwar.fishing_contest.catch",
                contest.where(), entry.fish(), entry.cm()).withStyle(ChatFormatting.GRAY)));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                place == 0 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9f, 1.0f);
        if (place == 0) {
            victory(player, Seasons.of(contest.day));
        }
    }

    /** Die Farbe eines Platzes: Gold, Silber, Bronze. */
    static int color(int place) {
        return place == 0 ? 0xF2C230 : place == 1 ? 0xD8DCE4 : 0xD08A4E;
    }

    /** Der Pokal für den Platz {@code place} (0: Gold), beschriftet mit dem Wettbewerb und dem Fang. */
    public static ItemStack trophy(int place, Contest contest, Entry entry) {
        ItemLike item = place == 0 ? Angling.GOLD_TROPHY.get() : place == 1 ? Angling.SILVER_TROPHY.get() : Angling.BRONZE_TROPHY.get();
        ItemStack trophy = new ItemStack(item);
        trophy.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable("lore.kingdomsatwar.angler_trophy.contest", contest.where())
                        .withStyle(style -> style.withColor(0xA0A0A0).withItalic(false)),
                Component.translatable("lore.kingdomsatwar.angler_trophy.catch", entry.name(), entry.fish(), entry.cm())
                        .withStyle(style -> style.withColor(0xA0A0A0).withItalic(false)))));
        return trophy;
    }

    /** Ins Inventar – was nicht passt, fällt ihm vor die Füße. */
    private static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }

    /** Merkt sich, in welchen Jahreszeiten der Spieler gewonnen hat: „Der größte Fisch“, und in allen vieren „Anglerkönig“. */
    public static void victory(ServerPlayer player, Season season) {
        Achievements.grant(player, "adventure/fishing_contest");
        CompoundTag persisted = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        int seen = persisted.getIntOr("kingdomsatwar.fishing_contests", 0);
        int now = seen | 1 << season.ordinal();
        if (now != seen) {
            persisted.putInt("kingdomsatwar.fishing_contests", now);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        }
        if (now == 15) {
            Achievements.grant(player, "adventure/angler_king");
        }
    }

    /** In welchen Jahreszeiten ein Spieler gewonnen hat (Bit je Jahreszeit). */
    public static int won(Player player) {
        return player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG).getIntOr("kingdomsatwar.fishing_contests", 0);
    }

    // =====================================================================================
    // Ansage
    // =====================================================================================

    static void announce(ServerPlayer player) {
        io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.fishing_contest.today",
                Component.translatable("message.kingdomsatwar.fishing_contest.name").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                .withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.group.Lobby.greet(player, FishingContest::greet);
        }
    }

    private static void greet(ServerPlayer player) {
        if (open(player.level().getServer().overworld())) {
            announce(player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (Contest contest : CONTESTS.values()) {
                contest.bar.removePlayer(player);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        reset();
    }
}
