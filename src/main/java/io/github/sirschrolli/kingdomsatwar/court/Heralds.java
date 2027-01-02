package io.github.sirschrolli.kingdomsatwar.court;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.hero.KillCredit;
import io.github.sirschrolli.kingdomsatwar.registry.Courtiers;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.honour.Triumph;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import org.jspecify.annotations.Nullable;

/**
 * Der Herold (seit 2.0): Hat ein Spieler eine große Tat vollbracht – eine Burg genommen, ein Heer geschlagen, ein Dorf aufgebaut, Flüchtlinge aufgenommen, ein Ungeheuer besiegt –, zieht ein Herold
 * durch die Lande. In der eigenen Siedlung und in jedem Dorf, das der Spieler in den nächsten Tagen betritt, bläst er seine Trompete, ruft die Tat aus, und die Leute laufen zusammen und jubeln.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Heralds {
    static final String TRADE = "crier";
    /** So viele Tage redet man von einer Tat. */
    private static final int DAYS = 5;
    private static final int KEEP = 5;
    /** So viel Nachlass geben die Händler eines Dorfs an dem Tag, an dem sie davon hören (in Prozent). */
    public static final int DISCOUNT = 5;
    /** So weit hört man ihn. */
    private static final double EARSHOT = 40.0;
    private static final int CROWD = 14;
    /** Takte (Ticks): nach dem Fanfarenstoß die erste Zeile, dann jede weitere; am Ende jubeln alle. */
    private static final int BLOW = 50;
    private static final int LINE = 74;
    private static final int CHEER = 120;

    /** Wer gerade ausruft (nicht gespeichert). */
    private static final Map<UUID, Cry> CRIES = new HashMap<>();

    private Heralds() {}

    /** Eine Tat und wo man schon davon gehört hat. */
    record News(String deed, List<Component> names, long day, boolean home, List<BlockPos> places) {
        static final Codec<News> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("deed").forGetter(News::deed), ComponentSerialization.CODEC.listOf().optionalFieldOf("names", List.of()).forGetter(News::names),
                Codec.LONG.fieldOf("day").forGetter(News::day), Codec.BOOL.optionalFieldOf("home", false).forGetter(News::home),
                BlockPos.CODEC.listOf().optionalFieldOf("places", List.of()).forGetter(News::places)
        ).apply(i, News::new));

        News heard(@Nullable BlockPos place) {
            List<BlockPos> all = new ArrayList<>(this.places);
            if (place != null) {
                all.add(place);
            }
            return new News(this.deed, this.names, this.day, this.home || place == null, List.copyOf(all));
        }
    }

    /** Was von jedem Spieler erzählt wird, die neueste Tat zuerst (an der Oberwelt). */
    public static final class Book {
        public static final Codec<Book> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, News.CODEC.listOf()).xmap(Book::new, b -> Map.copyOf(b.news));
        final Map<UUID, List<News>> news = new HashMap<>();

        public Book() {}

        private Book(Map<UUID, List<News>> news) {
            news.forEach((lord, list) -> this.news.put(lord, new ArrayList<>(list)));
        }
    }

    private static Book book(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.HERALDS);
    }

    private static void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.HERALDS, book(server));
    }

    // =====================================================================================
    // Eine Tat
    // =====================================================================================

    /** Davon soll man reden: {@code deed} ist {@code victory}, {@code castle}, {@code rebuilt}, {@code refuge}, {@code beast} oder {@code crown}. */
    public static void tell(MinecraftServer server, @Nullable UUID lord, String deed, Component... names) {
        if (lord == null) {
            return;
        }
        List<News> list = book(server).news.computeIfAbsent(lord, id -> new ArrayList<>());
        List<Component> who = List.of(names);
        if (deed.equals("castle")) {
            list.removeIf(news -> news.deed.equals("victory") && news.names.equals(who));          // (die Burg ist die größere Nachricht)
        } else if (deed.equals("victory") && list.stream().anyMatch(news -> news.deed.equals("castle") && news.names.equals(who) && news.day == PlayerRealms.day(server))) {
            return;
        }
        list.removeIf(news -> news.deed.equals(deed) && news.names.equals(who));
        list.addFirst(new News(deed, who, PlayerRealms.day(server), false, List.of()));
        while (list.size() > KEEP) {
            list.removeLast();
        }
        save(server);
    }

    /** Die Namen der letzten Tat dieser Art, wenn sie nicht länger als {@code days} Tage her ist. */
    static @Nullable List<Component> lately(MinecraftServer server, UUID lord, String deed, int days) {
        for (News news : book(server).news.getOrDefault(lord, List.of())) {
            if (news.deed.equals(deed) && PlayerRealms.day(server) - news.day <= days) {
                return news.names;
            }
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity boss = event.getEntity();
        if (boss.level() instanceof ServerLevel level && Hardness.isBoss(boss) && !(boss instanceof MiniBoss) && !(boss instanceof RealmLordEntity)) {
            for (ServerPlayer victor : KillCredit.victors(event)) {
                tell(level.getServer(), victor.getUUID(), "beast", boss.getType().getDescription());
            }
        }
    }

    // =====================================================================================
    // Der Ausruf
    // =====================================================================================

    private enum Stage {SEARCHES, COMES, BLOWS, SPEAKS, CHEERS, LEAVES}

    private static final class Cry {
        final UUID lord;
        final ResourceKey<Level> dimension;
        final BlockPos center;
        final Vec3 spot;
        final List<Component> lines;
        /** Zu welcher Siedlung oder welchem Dorf er spricht. */
        final @Nullable UUID town;
        final Map<UUID, Vec3> crowd = new HashMap<>();
        @Nullable CourtierEntity crier;
        Vec3 home = Vec3.ZERO;
        Stage stage = Stage.SEARCHES;
        int since;
        int search;
        int said;

        Cry(UUID lord, ResourceKey<Level> dimension, BlockPos center, Vec3 spot, List<Component> lines, @Nullable UUID town) {
            this.lord = lord;
            this.dimension = dimension;
            this.center = center;
            this.spot = spot;
            this.lines = lines;
            this.town = town;
        }

        void stage(Stage stage) {
            this.stage = stage;
            this.since = 0;
        }
    }

    static boolean knows(CourtierEntity who) {
        for (Cry cry : CRIES.values()) {
            if (cry.crier == who) {
                return true;
            }
        }
        return false;
    }

    static boolean talk(ServerPlayer player, CourtierEntity who) {
        player.sendOverlayMessage(Component.translatable("court.kingdomsatwar.herald.talk." + (1 + Math.floorMod(who.getUUID().hashCode() + who.tickCount / 200, 3)), who.personName())
                .withStyle(ChatFormatting.GRAY));
        return true;
    }

    /** Wohin dieser Zuhörer läuft ({@code null}: Niemand ruft etwas aus). */
    public static @Nullable Vec3 spot(Entity listener) {
        if (CRIES.isEmpty()) {
            return null;
        }
        for (Cry cry : CRIES.values()) {
            Vec3 spot = cry.crowd.get(listener.getUUID());
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    /** Wen er dort ansieht. */
    public static @Nullable CourtierEntity crier(Entity listener) {
        for (Cry cry : CRIES.values()) {
            if (cry.crowd.containsKey(listener.getUUID())) {
                return cry.crier;
            }
        }
        return null;
    }

    /** Jubeln sie gerade? */
    public static boolean cheers(Entity listener) {
        for (Cry cry : CRIES.values()) {
            if (cry.stage == Stage.CHEERS && cry.crowd.containsKey(listener.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** Der Spieler betritt ein Dorf (aus {@code RealmVillages}): Wer dort noch nichts von seinen Taten weiß, erfährt es jetzt. */
    public static void enter(ServerLevel level, ServerPlayer lord, VillageLocator.Found village) {
        if (CRIES.containsKey(lord.getUUID()) || lord.isSpectator() || !day(level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        List<News> list = book(server).news.getOrDefault(lord.getUUID(), List.of());
        for (int i = 0; i < list.size(); i++) {
            News news = list.get(i);
            if (PlayerRealms.day(server) - news.day > DAYS || news.places.contains(village.center())) {
                continue;
            }
            list.set(i, news.heard(village.center()));
            save(server);
            begin(level, lord, village.center(), Component.literal(village.name().isEmpty() ? "?" : village.name()), news, null);
            Reputation.add(lord, 1);
            if (news.places.size() >= 2) {
                Achievements.grant(lord, "kingdoms/herald");
            }
            return;
        }
    }

    /** Wie viel billiger die Händler dieses Dorfs dem Spieler heute verkaufen, weil sie von seinen Taten gehört haben. */
    public static int discount(ServerLevel level, BlockPos pos, Player player) {
        for (News news : book(level.getServer()).news.getOrDefault(player.getUUID(), List.of())) {
            if (PlayerRealms.day(level.getServer()) - news.day <= DAYS) {
                for (BlockPos place : news.places) {
                    if (place.distSqr(pos) < 80.0 * 80.0) {
                        return DISCOUNT;
                    }
                }
            }
        }
        return 0;
    }

    private static boolean day(ServerLevel level) {
        long time = Math.floorMod(level.getOverworldClockTime(), 24_000L);
        return time > 300L && time < 12_200L;
    }

    /** In der eigenen Siedlung: sobald der Herr in der Nähe seines Banners ist. */
    private static void home(MinecraftServer server) {
        for (ServerPlayer lord : server.getPlayerList().getPlayers()) {
            List<News> list = book(server).news.get(lord.getUUID());
            if (list == null || lord.isSpectator() || !lord.isAlive() || CRIES.containsKey(lord.getUUID()) || Triumph.running(lord.getUUID())) {
                continue;
            }
            list.removeIf(news -> PlayerRealms.day(server) - news.day > DAYS + 3);
            Town town = Towns.of(server).ruledBy(lord.getUUID());
            ServerLevel level = lord.level();
            if (town == null || !town.hasBanner() || !level.dimension().equals(town.dimension()) || !day(level) || town.banner().distSqr(lord.blockPosition()) > EARSHOT * EARSHOT) {
                continue;
            }
            for (int i = 0; i < list.size(); i++) {
                News news = list.get(i);
                if (!news.home && PlayerRealms.day(server) - news.day <= DAYS) {
                    list.set(i, news.heard(null));
                    save(server);
                    begin(level, lord, town.banner(), Component.literal(town.name()), news, town.id());
                    break;
                }
            }
        }
    }

    private static void begin(ServerLevel level, ServerPlayer lord, BlockPos center, Component place, News news, @Nullable UUID town) {
        RandomSource random = level.getRandom();
        Component name = lord.getName().copy().withStyle(ChatFormatting.GOLD);
        Component epithet = Court.epithet(level.getServer(), lord.getUUID());
        Component full = epithet.getString().isEmpty() ? name : name.copy().append(" ").append(epithet.copy().withStyle(ChatFormatting.GOLD));
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("court.kingdomsatwar.herald.hear", place));
        Object[] args = new Object[news.names.size() + 1];
        args[0] = full;
        for (int i = 0; i < news.names.size(); i++) {
            args[i + 1] = news.names.get(i).copy().withStyle(ChatFormatting.WHITE);
        }
        lines.add(Component.translatable("court.kingdomsatwar.herald.deed." + news.deed, args));
        lines.add(Component.translatable("court.kingdomsatwar.herald.end." + (1 + random.nextInt(4)), name));
        Vec3 spot = null;
        for (int i = 0; i < 40 && spot == null; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = 2.2 + random.nextDouble() * (i < 20 ? 3.0 : 9.0);
            spot = Court.ground(level, Vec3.atBottomCenterOf(center).add(Math.cos(a) * r, 0.0, Math.sin(a) * r), 3);
        }
        CRIES.put(lord.getUUID(), new Cry(lord.getUUID(), level.dimension(), center, spot == null ? Vec3.atBottomCenterOf(center.above()) : spot, lines, town));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 60 == 17) {
            home(server);
        }
        for (Iterator<Cry> it = CRIES.values().iterator(); it.hasNext(); ) {
            Cry cry = it.next();
            ServerLevel level = server.getLevel(cry.dimension);
            if (level == null || !tick(level, cry)) {
                if (cry.crier != null && !cry.crier.isRemoved() && level != null) {
                    CourtierEntity.vanish(level, cry.crier);
                }
                it.remove();
            }
        }
    }

    private static boolean tick(ServerLevel level, Cry cry) {
        cry.since++;
        ServerPlayer lord = level.getServer().getPlayerList().getPlayer(cry.lord);
        if (cry.stage != Stage.LEAVES && (lord == null || lord.level() != level || lord.distanceToSqr(Vec3.atCenterOf(cry.center)) > 90.0 * 90.0)) {
            cry.crowd.clear();
            return false;
        }
        CourtierEntity crier = cry.crier;
        if (crier == null) {
            return search(level, cry, lord);
        }
        if (crier.isRemoved() || !crier.isAlive()) {
            return false;
        }
        switch (cry.stage) {
            case COMES -> {
                if (cry.since % 40 == 10 && cry.crowd.size() < CROWD) {
                    gather(level, cry);
                }
                if (crier.there(1.0) || cry.since > 700) {
                    crier.face(lord.getEyePosition());
                    if (crier.there(1.0) && cry.since > 60 || cry.since > 700) {
                        crier.act("blaest");
                        cry.stage(Stage.BLOWS);
                    }
                }
            }
            case BLOWS -> {
                crier.face(lord.getEyePosition());
                if (cry.since == 11) {
                    level.playSound(null, crier, ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.NEUTRAL, 1.9f, 1.22f);
                }
                if (cry.since > 10 && cry.since < 34 && cry.since % 5 == 0) {
                    Vec3 bell = crier.getEyePosition().add(Vec3.directionFromRotation(-18.0f, crier.yBodyRot).scale(1.2));
                    level.sendParticles(ParticleTypes.NOTE, bell.x, bell.y, bell.z, 1, 0.15, 0.1, 0.15, 1.0);
                }
                if (cry.since >= BLOW) {
                    cry.stage(Stage.SPEAKS);
                }
            }
            case SPEAKS -> {
                crier.face(cry.said == 2 ? lord.getEyePosition() : cry.since % 90 < 45 ? lord.getEyePosition() : Vec3.atCenterOf(cry.center).add(0.0, 1.0, 0.0));
                if (cry.since % LINE == 1) {
                    if (cry.said >= cry.lines.size()) {
                        cheer(level, cry, lord);
                        cry.stage(Stage.CHEERS);
                    } else {
                        say(level, cry, crier, cry.lines.get(cry.said));
                        crier.act(cry.said == 0 ? "redet_a" : cry.said == 1 ? "redet_c" : "redet_b");
                        cry.said++;
                    }
                }
            }
            case CHEERS -> {
                crier.face(lord.getEyePosition());
                if (cry.since == 6) {
                    crier.act("verneigt");
                }
                if (cry.since > CHEER) {
                    cry.crowd.clear();
                    crier.send(cry.home, 0.46);
                    cry.stage(Stage.LEAVES);
                }
            }
            case LEAVES -> {
                return !(cry.since > 60 && crier.there(1.6)) && cry.since < 700;
            }
            default -> {}
        }
        return true;
    }

    /** Woher er kommt: ein Ort in der Nähe, von dem aus er zu Fuß hierher findet (sonst steht er eben schon da). */
    private static boolean search(ServerLevel level, Cry cry, ServerPlayer lord) {
        RandomSource random = level.getRandom();
        Vec3 from = Court.entrance(level, cry.spot, random.nextDouble() * Math.PI * 2.0, 0.5, 13.0 + random.nextDouble() * 10.0, cry.search < 16 ? lord : null);
        if (from == null && ++cry.search < 40) {
            return true;
        }
        CourtierEntity crier = Courtiers.COURTIER.get().create(level, EntitySpawnReason.EVENT);
        if (crier == null) {
            return false;
        }
        cry.home = from == null ? cry.spot : from;
        boolean female = random.nextInt(4) == 0;
        crier.become(TRADE, TownNames.citizen(random, female), female, cry.lord);
        crier.snapTo(cry.home.x, cry.home.y, cry.home.z, random.nextFloat() * 360.0f, 0.0f);
        level.addFreshEntity(crier);
        crier.send(cry.spot, 0.5);
        cry.crier = crier;
        cry.stage(Stage.COMES);
        return true;
    }

    /** Wer in der Nähe ist und wach, läuft zusammen und stellt sich im Halbkreis auf. */
    private static void gather(ServerLevel level, Cry cry) {
        List<PathfinderMob> folk = level.getEntitiesOfClass(PathfinderMob.class, new AABB(cry.center).inflate(30.0, 8.0, 30.0),
                mob -> mob instanceof ListenGoal.Listener listener && listener.listens() && !cry.crowd.containsKey(mob.getUUID()));
        folk.sort(java.util.Comparator.comparingDouble(mob -> mob.distanceToSqr(cry.spot)));
        for (PathfinderMob mob : folk) {
            if (cry.crowd.size() >= CROWD) {
                return;
            }
            int number = cry.crowd.size();
            for (int i = 0; i < 8; i++) {
                double a = number * 2.399963 + i * 0.37;
                double r = 3.3 + (number % 3) * 1.15 + i * 0.25;
                Vec3 at = Court.ground(level, cry.spot.add(Math.cos(a) * r, 0.0, Math.sin(a) * r), 2);
                if (at != null && cry.crowd.values().stream().noneMatch(other -> other.distanceToSqr(at) < 1.1 * 1.1)) {
                    cry.crowd.put(mob.getUUID(), at);
                    break;
                }
            }
        }
    }

    private static void say(ServerLevel level, Cry cry, CourtierEntity crier, Component line) {
        Component text = Component.translatable("court.kingdomsatwar.herald.says", crier.personName(), line.copy().withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.GRAY);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(crier) < EARSHOT * EARSHOT) {
                player.sendSystemMessage(text);
            }
        }
        crier.playSound(ModSounds.humanYes(crier.isFeminine()), 1.2f, crier.getVoicePitch());
    }

    private static void cheer(ServerLevel level, Cry cry, ServerPlayer lord) {
        if (!cry.crowd.isEmpty()) {
            level.playSound(null, cry.center, ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 0.9f, 1.05f);
            level.playSound(null, cry.center, ModSounds.MYSTIK_APPLAUSE.get(), SoundSource.NEUTRAL, 0.7f, 1.0f);
        }
        for (UUID id : cry.crowd.keySet()) {
            if (level.getEntity(id) instanceof LivingEntity one) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, one.getX(), one.getY() + one.getBbHeight() * 0.9, one.getZ(), 3, 0.3, 0.25, 0.3, 0.0);
            }
        }
        if (cry.town != null) {
            Court.mood(level.getServer(), cry.town, 3);
            Reputation.add(lord, 1);
            lord.sendSystemMessage(Component.translatable("court.kingdomsatwar.herald.town", Court.signed(3)).withStyle(ChatFormatting.GRAY));
        } else {
            lord.sendSystemMessage(Component.translatable("court.kingdomsatwar.herald.village", DISCOUNT).withStyle(ChatFormatting.GRAY));
        }
    }

    // =====================================================================================
    // Für Befehle, Prüfungen und Vorführungen
    // =====================================================================================

    /** Er ruft sofort hier etwas aus. */
    public static void force(ServerLevel level, ServerPlayer lord, BlockPos center, Component place, String deed, Component... names) {
        Cry old = CRIES.remove(lord.getUUID());
        if (old != null && old.crier != null) {
            old.crier.discard();
        }
        Town town = Towns.of(level.getServer()).ruledBy(lord.getUUID());
        begin(level, lord, center, place, new News(deed, List.of(names), PlayerRealms.day(level.getServer()), false, List.of()), town == null ? null : town.id());
    }

    public static void reset(MinecraftServer server, UUID lord) {
        Cry old = CRIES.remove(lord);
        if (old != null && old.crier != null) {
            old.crier.discard();
        }
        book(server).news.remove(lord);
        save(server);
    }

    /** Wie weit er ist („-“: Niemand ruft etwas aus), und wie viele zuhören. */
    public static String stage(UUID lord) {
        Cry cry = CRIES.get(lord);
        return cry == null ? "-" : cry.stage + " " + cry.crowd.size();
    }

    public static @Nullable CourtierEntity crier(UUID lord) {
        Cry cry = CRIES.get(lord);
        return cry == null ? null : cry.crier;
    }

    public static int news(MinecraftServer server, UUID lord) {
        return book(server).news.getOrDefault(lord, List.of()).size();
    }
}
