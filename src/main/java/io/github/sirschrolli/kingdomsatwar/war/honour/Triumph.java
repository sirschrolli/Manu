package io.github.sirschrolli.kingdomsatwar.war.honour;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Coronation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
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
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Triumphzug (seit 2.0, Teil 10): Nach einem Sieg will die Siedlung ihren Herrn feiern. Er stellt sich mit seinen Soldaten an den Rand der Siedlung und führt sie durch die Straßen:
 * vorn die Banner und Trommeln, dahinter die Hauptleute und alle anderen in Zweierreihen, immer auf seiner eigenen Spur. Die Bürger laufen an den Straßenrand, jubeln, klatschen und werfen
 * Blumen. Am Banner der Siedlung gibt es Fanfaren und Feuerwerk; danach sind alle ein paar Tage lang zufriedener und die Soldaten voller Mut.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Triumph {
    /** So viele Tage lang kann man einen Sieg feiern, und so viele Tage zehrt die Siedlung davon. */
    public static final int DAYS = 5;
    public static final int GLOW = 4;
    /** So viele Soldaten braucht es mindestens, und so viele ziehen höchstens mit. */
    public static final int LEAST = 4;
    private static final int MOST = 40;
    /** So weit (Blöcke) muss der Zug durch die Siedlung, und so nah ans Banner. */
    public static final double NEED = 60.0;
    private static final double GOAL = 9.0;
    /** So lange (Ticks) feiern sie am Banner; so lange darf der ganze Zug dauern. */
    public static final int FEAST = 260;
    private static final int LIMIT = 20 * 60 * 9;

    /** Ein Sieg, der noch nicht gefeiert ist. */
    private record Claim(Component foe, long day) {
        private static final Codec<Claim> CODEC = RecordCodecBuilder.create(i -> i.group(
                ComponentSerialization.CODEC.fieldOf("foe").forGetter(Claim::foe),
                Codec.LONG.fieldOf("day").forGetter(Claim::day)
        ).apply(i, Claim::new));
    }

    /** Was davon gespeichert wird (an der Oberwelt): offene Siege und wann zuletzt gefeiert wurde. */
    public static final class Book {
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Claim.CODEC).optionalFieldOf("claims", Map.of()).forGetter(b -> Map.copyOf(b.claims)),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("last", Map.of()).forGetter(b -> Map.copyOf(b.last))
        ).apply(i, Book::new));

        private final Map<UUID, Claim> claims = new HashMap<>();
        private final Map<UUID, Long> last = new HashMap<>();

        public Book() {}

        private Book(Map<UUID, Claim> claims, Map<UUID, Long> last) {
            this.claims.putAll(claims);
            this.last.putAll(last);
        }
    }

    /** Wo einer im Zug geht ({@code yaw}: wohin er schaut, wenn alles steht). */
    public record Place(Vec3 at, float yaw) {}

    /** Ein Platz am Straßenrand. */
    private record Spot(Vec3 at, int since) {}

    private static final class Parade {
        private final UUID lord;
        private final UUID town;
        private final Component foe;
        /** Kein Sieg, sondern eine Krönung ({@link Crownings}): Das Gefolge bringt sie selbst mit, von hier kommen der Weg und das Volk. */
        private final boolean crown;
        private final List<UUID> men = new ArrayList<>();
        private final LinkedList<Vec3> trail = new LinkedList<>();
        private final Map<UUID, Place> places = new HashMap<>();
        private final Map<UUID, Spot> crowd = new HashMap<>();
        private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        private double walked;
        private int age;
        private int still;
        private int feast = -1;

        private Parade(UUID lord, UUID town, Component foe, boolean crown) {
            this.lord = lord;
            this.town = town;
            this.foe = foe;
            this.crown = crown;
        }
    }

    /** Die ganze Siedlung steht abends um ihr Banner und schaut in den Himmel (das Feuerwerk zur Krönung). */
    private static final class Vigil {
        private final Map<UUID, Spot> crowd = new HashMap<>();
        /** Bis zu diesem Tick der Welt bleiben alle auf. */
        private long until;
        private @Nullable Vec3 sky;
    }

    private static final Map<UUID, Parade> RUNNING = new HashMap<>();
    /** Nach Siedlungen. */
    private static final Map<UUID, Vigil> VIGILS = new HashMap<>();

    private Triumph() {}

    private static Book book(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.TRIUMPHS);
    }

    private static void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.TRIUMPHS, book(server));
    }

    // =====================================================================================
    // Der Sieg
    // =====================================================================================

    /** {@code lord} hat gesiegt: Seine Siedlung will ihn feiern (hat er keine, bleibt es still). */
    public static void victory(MinecraftServer server, @Nullable UUID lord, Component foe) {
        if (lord == null || Towns.of(server).ruledBy(lord) == null) {
            return;
        }
        io.github.sirschrolli.kingdomsatwar.court.Heralds.tell(server, lord, "victory", foe);
        io.github.sirschrolli.kingdomsatwar.court.Nobles.victory(server, lord);
        boolean fresh = !book(server).claims.containsKey(lord);
        book(server).claims.put(lord, new Claim(foe, PlayerRealms.day(server)));
        save(server);
        ServerPlayer player = server.getPlayerList().getPlayer(lord);
        if (player != null && fresh) {
            invite(player, foe);
        }
    }

    private static void invite(ServerPlayer player, Component foe) {
        player.sendSystemMessage(Component.translatable("triumph.kingdomsatwar.invite", foe).withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(Component.translatable("triumph.kingdomsatwar.invite.hint", LEAST, DAYS).withStyle(ChatFormatting.GRAY).append(" ").append(
                Component.translatable("triumph.kingdomsatwar.begin").withStyle(style -> style.withColor(ChatFormatting.GREEN).withUnderlined(true)
                        .withClickEvent(new ClickEvent.RunCommand("/kaw triumph")).withHoverEvent(new HoverEvent.ShowText(Component.translatable("triumph.kingdomsatwar.begin.tip"))))));
    }

    private static @Nullable Claim claim(MinecraftServer server, UUID lord) {
        Claim claim = book(server).claims.get(lord);
        if (claim != null && PlayerRealms.day(server) > claim.day + DAYS) {
            book(server).claims.remove(lord);
            save(server);
            return null;
        }
        return claim;
    }

    public static boolean waits(MinecraftServer server, UUID lord) {
        return claim(server, lord) != null;
    }

    /** Zehrt diese Siedlung noch von der Feier? */
    public static boolean glows(MinecraftServer server, UUID lord) {
        Long last = book(server).last.get(lord);
        return last != null && PlayerRealms.day(server) < last + GLOW;
    }

    public static boolean running(UUID lord) {
        return RUNNING.containsKey(lord);
    }

    // =====================================================================================
    // Der Zug
    // =====================================================================================

    /** Der Herr ruft zum Triumphzug; die Antwort sagt, was fehlt ({@code null}: Er beginnt). */
    public static @Nullable Component start(ServerPlayer lord) {
        MinecraftServer server = lord.level().getServer();
        ServerLevel level = lord.level();
        Claim claim = claim(server, lord.getUUID());
        if (RUNNING.containsKey(lord.getUUID())) {
            return Component.translatable("triumph.kingdomsatwar.running");
        }
        if (claim == null) {
            return Component.translatable("triumph.kingdomsatwar.no_victory");
        }
        Town town = Towns.of(server).ruledBy(lord.getUUID());
        if (town == null || !town.hasBanner()) {
            return Component.translatable("triumph.kingdomsatwar.no_town");
        }
        if (!level.dimension().equals(town.dimension()) || Math.sqrt(town.banner().distSqr(lord.blockPosition())) > town.radius() + 40.0) {
            return Component.translatable("triumph.kingdomsatwar.far", town.name());
        }
        List<SoldierEntity> men = new ArrayList<>(SoldierEntity.soldiersOf(lord, 48.0));
        men.removeIf(man -> !man.isAlive() || man.isSleeping() || man.getTarget() != null || man.flees() || man.honoured() > 0);
        if (men.size() < LEAST) {
            return Component.translatable("triumph.kingdomsatwar.few", LEAST, men.size());
        }
        Parade parade = new Parade(lord.getUUID(), town.id(), claim.foe, false);
        line(parade, lord, men);
        RUNNING.put(lord.getUUID(), parade);
        parade.bar.addPlayer(lord);
        level.playSound(null, lord.blockPosition(), ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.NEUTRAL, 2.0f, 1.05f);
        lord.sendSystemMessage(Component.translatable("triumph.kingdomsatwar.forms", town.name()).withStyle(ChatFormatting.GOLD));
        KingdomsAtWar.LOGGER.info("Triumphzug von {} durch {}: {} Soldaten", lord.getName().getString(), town.name(), parade.men.size());
        return null;
    }

    /** Der frisch gekrönte König zieht durch seine Stadt; wer ihm folgt, weiß {@link Crownings}. */
    public static void coronation(ServerPlayer king, Town town) {
        Parade old = RUNNING.get(king.getUUID());
        if (old != null) {
            end(king.level().getServer(), old, null);
        }
        Parade parade = new Parade(king.getUUID(), town.id(), Component.empty(), true);
        parade.trail.addFirst(king.position());
        RUNNING.put(king.getUUID(), parade);
        parade.bar.addPlayer(king);
    }

    /** So viele Blöcke hinter ihm auf seiner eigenen Spur, und wohin es dort geht ({@code null}: Er zieht gerade nicht). */
    public static Vec3 @Nullable [] behind(ServerPlayer lord, double back) {
        Parade parade = RUNNING.get(lord.getUUID());
        if (parade == null || parade.trail.isEmpty()) {
            return null;
        }
        // (die Spur bekommt nur jeden halben Block einen Punkt: Das Stück bis zu seinen Füßen gehört noch dazu, sonst ruckte der ganze Zug)
        Vec3 here = lord.position();
        Vec3 last = parade.trail.getFirst();
        double gap = Math.hypot(here.x - last.x, here.z - last.z);
        if (gap > 1.0e-3 && back <= gap) {
            return new Vec3[] {here.lerp(last, back / gap), new Vec3(here.x - last.x, 0.0, here.z - last.z).normalize()};
        }
        return along(parade.trail, back - gap);
    }

    /** So weit (Blöcke) ist er schon durch seine Siedlung gezogen. */
    public static double walked(UUID lord) {
        Parade parade = RUNNING.get(lord);
        return parade == null ? 0.0 : parade.walked;
    }

    /**
     * So lange (Ticks) bleiben alle in dieser Siedlung auf und stehen um das Banner; {@code sky}: wohin sie schauen ({@code null}: Sie warten noch). Wer schon schläft, schläft weiter.
     */
    public static void gather(MinecraftServer server, Town town, int ticks, @Nullable Vec3 sky) {
        Vigil vigil = VIGILS.computeIfAbsent(town.id(), id -> new Vigil());
        vigil.until = server.overworld().getGameTime() + ticks;
        vigil.sky = sky;
    }

    /** Wer wo geht: erst zwei Banner, dann die Trommeln, dann die Hauptleute, dann alle anderen nach Rang; die Reiter zuletzt. */
    private static void line(Parade parade, ServerPlayer lord, List<SoldierEntity> men) {
        men.sort(Comparator.comparingInt((SoldierEntity man) -> man.getSoldierType() == SoldierType.CAPTAIN || man.quirk() != null ? 0 : man.isPassenger() || man.getSoldierType().mounted() ? 2 : 1)
                .thenComparingInt(man -> -Integer.bitCount(man.medals())).thenComparingInt(man -> -man.getRank()).thenComparing(man -> man.getUUID().toString()));
        while (men.size() > MOST) {
            men.removeLast();
        }
        int pairs = men.size() >= 8 ? 2 : 1;
        List<SoldierEntity> front = new ArrayList<>();
        for (int i = men.size() - 1; i >= 0 && front.size() < (men.size() >= 6 ? 2 * pairs : 2); i--) {
            SoldierEntity man = men.get(i);
            if (man.getSoldierType() != SoldierType.CAPTAIN && man.quirk() == null && !man.isPassenger() && !man.getSoldierType().mounted()) {
                front.add(man);
            }
        }
        men.removeAll(front);
        int banners = Math.min(2, (front.size() + 1) / 2);
        for (int i = 0; i < front.size(); i++) {
            front.get(i).parade(i < banners ? SoldierEntity.PARADE_BANNER : SoldierEntity.PARADE_DRUM);
            parade.men.add(front.get(i).getUUID());
        }
        for (SoldierEntity man : men) {
            man.parade(SoldierEntity.PARADE_MARCH);
            parade.men.add(man.getUUID());
        }
        // die Spur: erst einmal gerade nach hinten
        Vec3 back = Vec3.directionFromRotation(0.0f, lord.getYRot()).scale(-0.5);
        for (int i = 0; i < parade.men.size() * 2 + 16; i++) {
            parade.trail.addLast(lord.position().add(back.scale(i)));
        }
    }

    /** Der Platz dieses Soldaten im Zug ({@code null}: Er geht in keinem mit). */
    public static @Nullable Place place(SoldierEntity man) {
        Parade parade = man.getOwnerId() == null ? null : RUNNING.get(man.getOwnerId());
        return parade == null ? null : parade.places.get(man.getUUID());
    }

    /** Wohin dieser Bürger läuft, um den Zug zu sehen ({@code null}: Es gibt keinen). */
    public static @Nullable Vec3 spot(CitizenEntity citizen) {
        for (Parade parade : RUNNING.values()) {
            Spot spot = parade.crowd.get(citizen.getUUID());
            if (spot != null) {
                return spot.at;
            }
        }
        for (Vigil vigil : VIGILS.values()) {
            Spot spot = vigil.crowd.get(citizen.getUUID());
            if (spot != null) {
                return spot.at;
            }
        }
        return null;
    }

    /** Wen er dort ansieht. */
    public static @Nullable ServerPlayer hero(CitizenEntity citizen) {
        for (Parade parade : RUNNING.values()) {
            if (parade.crowd.containsKey(citizen.getUUID()) && citizen.level().getServer() != null) {
                return citizen.level().getServer().getPlayerList().getPlayer(parade.lord);
            }
        }
        return null;
    }

    /** Wohin er schaut, wenn er abends mit allen anderen am Banner steht ({@code null}: Er wartet noch, oder er steht gar nicht dort). */
    public static @Nullable Vec3 sky(CitizenEntity citizen) {
        for (Vigil vigil : VIGILS.values()) {
            if (vigil.crowd.containsKey(citizen.getUUID())) {
                return vigil.sky;
            }
        }
        return null;
    }

    private static void watch(MinecraftServer server) {
        for (UUID id : List.copyOf(VIGILS.keySet())) {
            Vigil vigil = VIGILS.get(id);
            Town town = Towns.of(server).byId(id);
            ServerLevel level = town == null ? null : server.getLevel(town.dimension());
            long now = server.overworld().getGameTime();
            if (level == null || !town.hasBanner() || now > vigil.until || now < vigil.until - 20 * 60 * 30) {
                VIGILS.remove(id);
                continue;
            }
            int number = 0;
            for (Town.Resident resident : town.residents()) {
                number++;
                if (!(level.getEntity(resident.entity()) instanceof CitizenEntity citizen) || !citizen.isAlive() || citizen.isSleeping() || citizen.rebelState() != 0) {
                    vigil.crowd.remove(resident.entity());
                } else if (!vigil.crowd.containsKey(citizen.getUUID())) {
                    circle(level, town, number, 5.2, server.getTickCount(), vigil.crowd, citizen.getUUID());
                }
            }
        }
    }

    /** Ein Platz im Kreis um das Banner; {@code number}: der wievielte er ist. */
    private static void circle(ServerLevel level, Town town, int number, double near, int now, Map<UUID, Spot> crowd, UUID who) {
        double a = number * 2.399963;
        for (int i = 0; i < 6; i++) {
            double r = near + (number % 3) * 1.1 + i * 0.5;
            Vec3 at = ground(level, Vec3.atBottomCenterOf(town.banner()).add(Math.cos(a + i * 0.3) * r, 0.0, Math.sin(a + i * 0.3) * r));
            if (stands(level, BlockPos.containing(at))) {
                crowd.put(who, new Spot(at, now));
                return;
            }
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 1200 == 300) {
            remind(server);
        }
        if (!VIGILS.isEmpty() && server.getTickCount() % 20 == 9) {
            watch(server);
        }
        if (RUNNING.isEmpty()) {
            return;
        }
        for (Parade parade : List.copyOf(RUNNING.values())) {
            ServerPlayer lord = server.getPlayerList().getPlayer(parade.lord);
            Town town = Towns.of(server).byId(parade.town);
            if (lord == null || town == null || !lord.isAlive() || !lord.level().dimension().equals(town.dimension())) {
                end(server, parade, null);
                continue;
            }
            tick(lord.level(), parade, lord, town);
        }
    }

    /** Jeden Morgen einmal: Der Sieg ist noch nicht gefeiert. */
    private static void remind(MinecraftServer server) {
        long time = Math.floorMod(server.overworld().getOverworldClockTime(), 24000L);
        if (time > 1200L || !io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Claim claim = claim(server, player.getUUID());
            if (claim != null && claim.day < PlayerRealms.day(server) && !RUNNING.containsKey(player.getUUID())) {
                invite(player, claim.foe);
            }
        }
    }

    private static void tick(ServerLevel level, Parade parade, ServerPlayer lord, Town town) {
        parade.age++;
        Vec3 here = lord.position();
        Vec3 last = parade.trail.peekFirst();
        double step = last == null ? 1.0 : Math.hypot(here.x - last.x, here.z - last.z);
        if (step > 24.0) {
            end(level.getServer(), parade, scattered(parade));                                // (er ist fort: Wegstein, Tod, Befehl)
            return;
        }
        if (step >= 0.5) {
            parade.trail.addFirst(here);
            if (parade.feast < 0 && town.contains(level.dimension(), lord.blockPosition())) {
                parade.walked += step;
            }
            while (parade.trail.size() > (parade.crown ? 130 : parade.men.size() * 2 + 60)) {
                parade.trail.removeLast();
            }
            parade.still = 0;
        } else {
            parade.still++;
        }
        if (parade.feast < 0) {
            // (eine Krönung lässt sich von keinem Räuber stören)
            boolean attacked = !parade.crown && lord.getLastHurtByMob() != null && lord.tickCount - lord.getLastHurtByMobTimestamp() < 30;
            if (attacked || parade.age > LIMIT || Math.sqrt(town.banner().distSqr(lord.blockPosition())) > town.radius() + 70.0) {
                end(level.getServer(), parade, attacked ? Component.translatable("triumph.kingdomsatwar.attacked") : scattered(parade));
                return;
            }
        }
        if (parade.age % 4 == 1) {
            arrange(level, parade);
        }
        if (parade.age % 10 == 3) {
            crowd(level, parade, lord, town);
        }
        music(level, parade, lord);
        boolean near = parade.walked >= NEED;
        if (parade.age % 10 == 0) {
            String bar = parade.crown ? "crown.kingdomsatwar.bar" : "triumph.kingdomsatwar.bar";
            parade.bar.setName(Component.translatable(parade.feast >= 0 ? bar + ".feast" : near ? bar + ".banner" : bar, town.name()).withStyle(ChatFormatting.GOLD));
            parade.bar.setProgress(parade.feast >= 0 ? 1.0f : Mth.clamp((float) (parade.walked / NEED), 0.0f, 1.0f));
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(lord) < 64.0 * 64.0) {
                    parade.bar.addPlayer(player);
                } else {
                    parade.bar.removePlayer(player);
                }
            }
        }
        if (parade.feast < 0 && near && lord.position().distanceToSqr(Vec3.atCenterOf(town.banner())) < GOAL * GOAL) {
            parade.feast = 0;
            arrive(level, parade, lord, town);
        } else if (parade.feast >= 0) {
            feast(level, parade, lord, town, ++parade.feast);
        }
    }

    private static Component scattered(Parade parade) {
        return Component.translatable(parade.crown ? "crown.kingdomsatwar.scattered" : "triumph.kingdomsatwar.scattered");
    }

    /** Jeder bekommt seinen Platz auf der Spur: Zweierreihen, die Reiter mit mehr Abstand. */
    private static void arrange(ServerLevel level, Parade parade) {
        parade.places.clear();
        parade.men.removeIf(id -> !(level.getEntity(id) instanceof SoldierEntity man) || !man.isAlive());
        double behind = 2.8;
        for (int i = 0; i < parade.men.size(); i += 2) {
            boolean riders = false;
            for (int k = i; k < Math.min(i + 2, parade.men.size()); k++) {
                riders |= level.getEntity(parade.men.get(k)) instanceof SoldierEntity man && man.isPassenger();
            }
            behind += riders && i > 0 ? 1.2 : 0.0;
            Vec3[] at = along(parade.trail, behind);
            Vec3 dir = at[1];
            Vec3 side = new Vec3(-dir.z, 0.0, dir.x).scale(riders ? 1.25 : 0.9);
            float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0f;
            boolean alone = i + 1 >= parade.men.size();
            for (int k = i; k < Math.min(i + 2, parade.men.size()); k++) {
                Vec3 spot = alone ? at[0] : at[0].add(side.scale(k == i ? 1.0 : -1.0));
                parade.places.put(parade.men.get(k), new Place(ground(level, spot), yaw));
            }
            behind += riders ? 3.1 : 1.9;
        }
    }

    /** Der Punkt {@code behind} Blöcke hinter dem Herrn auf seiner Spur, und wohin es dort geht. */
    private static Vec3[] along(List<Vec3> trail, double behind) {
        double way = 0.0;
        Vec3 last = null;
        for (Vec3 p : trail) {
            if (last != null) {
                double step = Math.hypot(p.x - last.x, p.z - last.z);
                if (way + step >= behind && step > 1.0e-4) {
                    double t = (behind - way) / step;
                    return new Vec3[] {last.add(p.subtract(last).scale(t)), new Vec3(last.x - p.x, 0.0, last.z - p.z).normalize()};
                }
                way += step;
            }
            last = p;
        }
        Vec3 first = trail.isEmpty() ? Vec3.ZERO : trail.getFirst();
        Vec3 end = last == null ? Vec3.ZERO : last;
        Vec3 dir = new Vec3(first.x - end.x, 0.0, first.z - end.z);
        dir = dir.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
        return new Vec3[] {end.subtract(dir.scale(behind - way)), dir};
    }

    /** Fester Boden an dieser Stelle (höchstens zwei Blöcke höher oder tiefer), sonst der Punkt selbst. */
    private static Vec3 ground(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        for (int dy : new int[] {0, 1, -1, 2, -2}) {
            BlockPos p = pos.above(dy);
            if (stands(level, p)) {
                return new Vec3(at.x, p.getY(), at.z);
            }
        }
        return at;
    }

    private static boolean stands(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && level.getFluidState(p).isEmpty();
    }

    // =====================================================================================
    // Die Bürger
    // =====================================================================================

    /** Wer in der Siedlung wohnt und wach ist, läuft an den Straßenrand – immer ein Stück voraus; am Ziel stehen alle im Kreis. */
    private static void crowd(ServerLevel level, Parade parade, ServerPlayer lord, Town town) {
        RandomSource random = level.getRandom();
        Vec3 dir = along(parade.trail, 3.0)[1];
        if (dir.lengthSqr() < 0.5 || parade.still > 60) {
            dir = Vec3.directionFromRotation(0.0f, lord.getYRot());
        }
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
        int number = 0;
        int right = 0;                                                                        // so viele mehr stehen rechts des Wegs als links
        for (Spot spot : parade.crowd.values()) {
            right += (spot.at.x - lord.getX()) * side.x + (spot.at.z - lord.getZ()) * side.z > 0.0 ? 1 : -1;
        }
        for (Town.Resident resident : town.residents()) {
            number++;
            if (!(level.getEntity(resident.entity()) instanceof CitizenEntity citizen) || !citizen.isAlive() || citizen.isSleeping() || citizen.rebelState() != 0
                    || citizen.distanceToSqr(lord) > 72.0 * 72.0) {
                parade.crowd.remove(resident.entity());
                continue;
            }
            Spot old = parade.crowd.get(citizen.getUUID());
            if (parade.feast >= 0) {
                if (old == null || old.at.distanceToSqr(Vec3.atCenterOf(town.banner())) > 12.0 * 12.0) {
                    circle(level, town, number, 6.2, parade.age, parade.crowd, citizen.getUUID());
                }
                continue;
            }
            // die einen laufen gleich wieder nach vorn, die anderen bleiben, bis der ganze Zug vorbei ist
            double lasts = number % 2 == 0 ? 5.0 : 4.0 + (parade.crown ? 20.0 : parade.men.size() * 0.95);
            if (old != null) {
                Vec3 to = old.at.subtract(lord.position());
                boolean passed = to.x * dir.x + to.z * dir.z < -lasts;
                if (!passed && old.at.distanceToSqr(lord.position()) < 30.0 * 30.0 && parade.age - old.since < 900) {
                    continue;
                }
            }
            // er bleibt auf seiner Straßenseite (niemand läuft dem Herrn vor die Füße), nur wer weit voraus ist, wechselt dorthin, wo weniger stehen
            Vec3 from = citizen.position().subtract(lord.position());
            double ahead = from.x * dir.x + from.z * dir.z;
            double which = ahead > 9.0 && Math.abs(right) > 2 ? -Math.signum(right) : from.x * side.x + from.z * side.z > 0.0 ? 1.0 : -1.0;
            for (int i = 0; i < 12; i++) {
                Vec3 at = ground(level, lord.position().add(dir.scale(4.0 + random.nextDouble() * 11.0)).add(side.scale((i < 9 ? which : -which) * (2.9 + random.nextDouble() * 1.7))));
                BlockPos pos = BlockPos.containing(at);
                if (stands(level, pos) && level.canSeeSky(pos.above()) && parade.crowd.values().stream().noneMatch(s -> s.at.distanceToSqr(at) < 1.25 * 1.25)) {
                    parade.crowd.put(citizen.getUUID(), new Spot(at, parade.age));
                    break;
                }
            }
        }
    }

    // =====================================================================================
    // Musik und Blüten
    // =====================================================================================

    private static void music(ServerLevel level, Parade parade, ServerPlayer lord) {
        int beat = parade.age % 20;
        if (beat == 0 || beat == 5 || beat == 10 || beat == 15) {
            int drummer = 0;
            for (UUID id : parade.men) {
                if (level.getEntity(id) instanceof SoldierEntity man && man.parade() == SoldierEntity.PARADE_DRUM && drummer++ < 2) {
                    level.playSound(null, man.blockPosition(), ModSounds.TROOP_DRUM.get(), SoundSource.RECORDS, beat == 0 ? 1.5f : 0.9f, beat == 10 ? 1.08f : 1.0f);
                }
            }
        }
        if (parade.age % 360 == 200 && parade.feast < 0 && !parade.crown) {
            level.playSound(null, lord.blockPosition(), ModSounds.TROOP_HORN_SCOUT.get(), SoundSource.RECORDS, 1.6f, 1.1f);
        }
        if (parade.age % 110 == 60 && parade.crowd.size() >= 3) {
            level.playSound(null, lord.blockPosition(), ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, Math.min(1.1f, 0.25f + 0.06f * parade.crowd.size()), 1.0f);
        }
        if (parade.age % 3 == 0 && parade.crowd.size() >= 2) {
            if (!parade.crown) {
                level.sendParticles(ParticleTypes.CHERRY_LEAVES, lord.getX(), lord.getY() + 4.2, lord.getZ(), 2, 2.6, 0.5, 2.6, 0.0);
            } else if (level.canSeeSky(lord.blockPosition().above(2))) {
                // (über ihm ist der Himmel aus Samt: Es regnet links und rechts davon)
                double a = lord.getRandom().nextDouble() * Math.PI * 2.0;
                double r = 2.8 + lord.getRandom().nextDouble() * 3.0;
                level.sendParticles(ParticleTypes.CHERRY_LEAVES, lord.getX() + Math.cos(a) * r, lord.getY() + 4.6, lord.getZ() + Math.sin(a) * r, 2, 0.6, 0.4, 0.6, 0.0);
            }
        }
    }

    // =====================================================================================
    // Am Banner
    // =====================================================================================

    private static void arrive(ServerLevel level, Parade parade, ServerPlayer lord, Town town) {
        if (parade.crown) {
            Crownings.arrived(level, lord, town);
            return;
        }
        Component title = Component.translatable("triumph.kingdomsatwar.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        Component sub = Component.translatable("triumph.kingdomsatwar.subtitle", town.name(), parade.foe).withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(lord) < 80.0 * 80.0) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(12, 90, 25));
                player.connection.send(new ClientboundSetTitleTextPacket(title));
                player.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            }
        }
        level.playSound(null, lord.blockPosition(), ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.RECORDS, 2.2f, 1.0f);
        level.playSound(null, lord.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    private static void feast(ServerLevel level, Parade parade, ServerPlayer lord, Town town, int t) {
        if (t % 70 == 20) {
            for (UUID id : parade.men) {
                if (level.getEntity(id) instanceof SoldierEntity man) {
                    man.cheer();
                }
            }
            level.playSound(null, lord.blockPosition(), ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 1.3f, 1.0f);
            level.playSound(null, lord.blockPosition(), ModSounds.MYSTIK_APPLAUSE.get(), SoundSource.NEUTRAL, 0.9f, 1.0f);
        }
        if (t > 20 && t < FEAST - 30 && t % 9 == 0 && !parade.crown) {
            Coronation.launchFirework(level, town.banner(), t, t % 36 == 0 ? 2 : 1);           // (das Feuerwerk zur Krönung kommt erst, wenn es dunkel ist)
        }
        if (t % 2 == 0 && !parade.crown) {
            level.sendParticles(ParticleTypes.CHERRY_LEAVES, lord.getX(), lord.getY() + 5.0, lord.getZ(), 4, 4.0, 0.6, 4.0, 0.0);
        }
        if (parade.crown && t % 36 == 10) {
            level.playSound(null, town.banner(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.6f, t % 72 == 10 ? 0.8f : 1.0f);
        }
        if (t >= FEAST) {
            if (parade.crown) {
                end(level.getServer(), parade, null);
                Crownings.honoured(level, lord, town);
            } else {
                complete(level, parade, lord, town);
            }
        }
    }

    private static void complete(ServerLevel level, Parade parade, ServerPlayer lord, Town town) {
        MinecraftServer server = level.getServer();
        Book book = book(server);
        book.claims.remove(parade.lord);
        book.last.put(parade.lord, PlayerRealms.day(server));
        save(server);
        Reputation.add(lord, 6);
        for (UUID id : parade.men) {
            if (level.getEntity(id) instanceof SoldierEntity man) {
                man.gainCombatExperience(25.0f);
                man.courage().gain(100.0f);
            }
        }
        Achievements.grant(lord, "kingdoms/triumph");
        end(server, parade, null);
        lord.sendSystemMessage(Component.translatable("triumph.kingdomsatwar.done", town.name(), GLOW).withStyle(ChatFormatting.GOLD));
    }

    /** Der Zug löst sich auf; der Sieg bleibt, wenn er noch nicht gefeiert ist. */
    private static void end(MinecraftServer server, Parade parade, @Nullable Component why) {
        RUNNING.remove(parade.lord);
        parade.bar.removeAllPlayers();
        for (ServerLevel level : server.getAllLevels()) {
            for (UUID id : parade.men) {
                if (level.getEntity(id) instanceof SoldierEntity man) {
                    man.parade(0);
                }
            }
        }
        ServerPlayer lord = server.getPlayerList().getPlayer(parade.lord);
        if (lord != null && why != null) {
            lord.sendSystemMessage(why.copy().withStyle(ChatFormatting.RED));
        }
        if (parade.crown && (why != null || lord == null)) {
            Crownings.finish(server, parade.lord, lord);
        }
    }

    /** Die Krönung ist vorbei oder wurde abgebrochen: Auch der Zug löst sich auf. */
    public static void disperse(MinecraftServer server, UUID king) {
        Parade parade = RUNNING.get(king);
        if (parade != null && parade.crown) {
            end(server, parade, null);
        }
    }

    // =====================================================================================
    // Für Prüfungen und Vorführungen
    // =====================================================================================

    /** Bricht jeden Zug ab und vergisst alle Siege. */
    public static void reset(MinecraftServer server) {
        for (Parade parade : List.copyOf(RUNNING.values())) {
            end(server, parade, null);
        }
        VIGILS.clear();
        book(server).claims.clear();
        book(server).last.clear();
        save(server);
    }

    /** So viele Bürger stehen gerade am Straßenrand oder laufen dorthin. */
    public static int watchers(UUID lord) {
        Parade parade = RUNNING.get(lord);
        return parade == null ? 0 : parade.crowd.size();
    }

    /** Wie weit der Zug schon durch die Siedlung ging (Blöcke), {@code -1}: keiner unterwegs, {@code 1000}: Sie feiern schon. */
    public static double progress(UUID lord) {
        Parade parade = RUNNING.get(lord);
        return parade == null ? -1.0 : parade.feast >= 0 ? 1000.0 : parade.walked;
    }
}
