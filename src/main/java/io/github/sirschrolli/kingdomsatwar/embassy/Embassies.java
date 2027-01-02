package io.github.sirschrolli.kingdomsatwar.embassy;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Embassy;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableMenu;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Gesandtschaften mit Gaben (seit 2.0): Wem ein Reich freundlich gesinnt ist, zu dem kommt alle paar Tage am Morgen ein kleiner Zug in die Siedlung – ein Gesandter, dahinter zwei Träger mit einer
 * Prunktruhe an Stangen. Sie warten beim Banner auf den Burgherrn; er darf sich eine von drei Gaben aussuchen, dann ziehen sie wieder fort. Angekündigt werden sie nicht: Man sieht sie kommen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Embassies {
    /** So viele Tage liegen zwischen zwei Gesandtschaften desselben Reichs: wenn es einem freundlich, und wenn es einem herzlich gesinnt ist. */
    private static final int EVERY = 7;
    private static final int SOONER = 4;
    /** Zwischen diesen Tageszeiten machen sie sich auf, und dann wollen sie vor der Nacht wieder fort. */
    private static final long MORNING = 1_000L;
    private static final long NOON = 8_500L;
    private static final long DUSK = 12_300L;
    /** So weit (Blöcke) vom Banner tauchen sie höchstens auf (die Prüfungen nehmen weniger: Ihre Felder sind klein und ummauert). */
    public static double edge = 58.0;
    /** So nah muss der Burgherr sein, damit sie kommen; so nah, damit sie mit ihm reden. */
    private static final double HOME = 30.0;
    /** So lange (Ticks) ist die Truhe offen, wenn er gewählt hat. */
    private static final int SHOWN = 78;

    private enum Stage {COMES, WAITS, GIVES, LEAVES}

    /** Eine Gesandtschaft, die gerade unterwegs ist. */
    private static final class Visit {
        final UUID town;
        final ResourceKey<Level> dimension;
        final Realm realm;
        final Convoy convoy;
        final Vec3 start;
        final Vec3 spot;
        final List<ItemStack> gifts;
        final int coins;
        /** Sie kommen nicht aus Freundschaft: Ihr Reich gibt einer Handelssperre nach. */
        final boolean yields;
        Stage stage = Stage.COMES;
        int t;
        ItemStack chosen = ItemStack.EMPTY;

        Visit(Town town, Realm realm, Convoy convoy, Vec3 start, Vec3 spot, List<ItemStack> gifts, int coins, boolean yields) {
            this.town = town.id();
            this.dimension = town.dimension();
            this.realm = realm;
            this.convoy = convoy;
            this.start = start;
            this.spot = spot;
            this.gifts = gifts;
            this.coins = coins;
            this.yields = yields;
        }

        void stage(Stage stage) {
            this.stage = stage;
            this.t = 0;
        }

        boolean has(Entity who) {
            return who == this.convoy.chest || this.convoy.people().contains(who);
        }
    }

    private static final Map<UUID, Visit> RUNNING = new HashMap<>();

    private Embassies() {}

    static @Nullable Vec3 ground(ServerLevel level, Vec3 at) {
        return Court.ground(level, at.add(0.0, 0.2, 0.0), 4);
    }

    /** Unter freiem Himmel (oder unter Bäumen), auf dem Boden: weder in einem Haus noch auf einem Dach oder in einer Baumkrone. */
    public static boolean open(ServerLevel level, Vec3 at) {
        int x = Mth.floor(at.x);
        int z = Mth.floor(at.z);
        if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) > at.y + 0.6) {
            return false;
        }
        var below = level.getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
        if (below.is(net.minecraft.tags.BlockTags.LOGS) || below.is(net.minecraft.tags.BlockTags.LEAVES)) {
            return false;
        }
        Town town = Towns.of(level.getServer()).at(level.dimension(), BlockPos.containing(at));
        return town == null || !town.overlaps(new net.minecraft.world.level.levelgen.structure.BoundingBox(BlockPos.containing(at)));
    }

    // =====================================================================================
    // Wann jemand kommt
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 100 == 37) {
            morning(server);
        }
        for (Map.Entry<UUID, Visit> entry : List.copyOf(RUNNING.entrySet())) {
            ServerLevel level = server.getLevel(entry.getValue().dimension);
            Town town = Towns.of(server).byId(entry.getValue().town);
            if (level == null || town == null || !tick(level, town, entry.getKey(), entry.getValue())) {
                vanish(entry.getValue());
                RUNNING.remove(entry.getKey());
            }
        }
    }

    private static void morning(MinecraftServer server) {
        long hour = Math.floorMod(server.overworld().getOverworldClockTime(), 24_000L);
        if (hour < MORNING || hour > NOON) {
            return;
        }
        for (ServerPlayer host : server.getPlayerList().getPlayers()) {
            Town town = Towns.of(server).byOwner(host.getUUID());
            if (town == null || RUNNING.containsKey(host.getUUID()) || !home(host, town) || TownLife.alarm(host.level(), town)) {
                continue;
            }
            Realm realm = next(host);
            if (realm != null) {
                send(host, town, realm, true);
            }
        }
    }

    private static boolean home(ServerPlayer host, Town town) {
        return town.hasBanner() && host.isAlive() && !host.isSpectator() && host.level().dimension().equals(town.dimension())
                && town.banner().closerToCenterThan(host.position(), town.radius() + HOME) && host.level().isPositionEntityTicking(town.banner());
    }

    /** Welches Reich heute jemanden schickt ({@code null}: keins): von denen, die ihm freundlich gesinnt sind und lange keinen geschickt haben, das, dem er am liebsten ist. */
    private static @Nullable Realm next(ServerPlayer host) {
        ServerLevel level = host.level();
        MinecraftServer server = level.getServer();
        EmbassyBook book = EmbassyBook.of(server);
        long today = PlayerRealms.day(server);
        if (book.visits.getOrDefault(host.getUUID() + "/last", Long.MIN_VALUE) >= today) {
            return null;                                                                       // (höchstens eine am Tag)
        }
        RealmState state = RealmState.of(server.overworld());
        return state.known().stream().filter(realm -> Goodwill.friendly(level, realm, host.getUUID()) && !state.atWar(realm, host.getUUID()) && !state.isConquered(realm) && !state.isLordFallen(realm)
                && book.visits.getOrDefault(EmbassyBook.key(host.getUUID(), realm), Long.MIN_VALUE) <= today)
                .max(Comparator.comparingInt(realm -> Goodwill.of(level, realm, host.getUUID()))).orElse(null);
    }

    /** Ein Zug dieses Reichs macht sich auf ({@code note}: und der nächste kommt erst wieder in ein paar Tagen). {@code false}: Es gibt keinen Weg ins Dorf. */
    public static boolean send(ServerPlayer host, Town town, Realm realm, boolean note) {
        Vec3 banner = Vec3.atBottomCenterOf(town.banner());
        RealmMap.Site site = RealmMap.site(host.level().getServer().overworld(), realm);
        return send(host, town, realm, note, site == null ? host.getRandom().nextDouble() * Math.PI * 2.0 : Math.atan2(site.z() - banner.z, site.x() - banner.x));
    }

    /** {@code from}: aus dieser Richtung (Winkel vom Banner aus). */
    public static boolean send(ServerPlayer host, Town town, Realm realm, boolean note, double from) {
        return send(host, town, realm, note, from, false);
    }

    /** Ein Reich gibt der Handelssperre nach und schickt Gesandte, sobald der Burgherr am Tag zu Hause ist. */
    static void givesIn(ServerPlayer host, Realm realm) {
        long hour = Math.floorMod(host.level().getServer().overworld().getOverworldClockTime(), 24_000L);
        Town town = Towns.of(host.level().getServer()).byOwner(host.getUUID());
        if (town != null && hour >= MORNING && hour < DUSK - 1_500L && !RUNNING.containsKey(host.getUUID()) && home(host, town) && !TownLife.alarm(host.level(), town)) {
            send(host, town, realm, false, host.getRandom().nextDouble() * Math.PI * 2.0, true);
        }
    }

    private static boolean send(ServerPlayer host, Town town, Realm realm, boolean note, double from, boolean yields) {
        ServerLevel level = host.level();
        MinecraftServer server = level.getServer();
        Vec3 banner = Vec3.atBottomCenterOf(town.banner());
        Vec3 start = border(level, town, from);
        if (start == null) {
            return false;
        }
        Vec3 way = banner.subtract(start).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 spot = null;
        for (double d : new double[] {3.4, 4.2, 5.0, 2.6, 6.0}) {
            for (double side : new double[] {0.0, 1.0, -1.0, 2.0, -2.0}) {
                Vec3 at = ground(level, banner.subtract(way.scale(d)).add(-way.z * side, 0.0, way.x * side));
                if (spot == null && at != null && Math.abs(at.y - banner.y) < 2.5 && open(level, at)) {
                    spot = at;
                }
            }
        }
        if (spot == null) {
            return false;
        }
        RandomSource random = level.getRandom();
        String key = RealmState.of(server.overworld()).head(realm).key();
        RevellerEntity[] people = new RevellerEntity[3];
        for (int i = 0; i < people.length; i++) {
            boolean female = i == 0 && random.nextInt(3) == 0;
            people[i] = person(level, i == 0 ? "ball_guest" : "cupbearer", female, TownNames.citizen(random, female), start, host.getUUID());
            if (people[i] == null) {
                return false;
            }
        }
        people[0].garb(key + "|c");
        people[0].setCustomName(Component.translatable("embassy.kingdomsatwar.envoy", people[0].personName(), realm.shortName()).withStyle(ChatFormatting.GOLD));
        for (int i = 1; i < 3; i++) {
            people[i].setCustomName(Component.translatable("embassy.kingdomsatwar.bearer", people[i].personName()));
        }
        GiftChestEntity chest = chest(level, start, 0.0f);
        if (chest == null) {
            return false;
        }
        Convoy convoy = new Convoy(people[0], people[1], people[2], chest, way);
        convoy.lift(level);
        convoy.leader.send(spot, 0.44);
        boolean warm = Goodwill.warm(level, realm, host.getUUID());
        RUNNING.put(host.getUUID(), new Visit(town, realm, convoy, start, spot, yields ? List.of(ItemStack.EMPTY, new ItemStack(ModItems.SILVER_COIN.get(), 3), new ItemStack(Items.SHIELD)) : gifts(level, realm, warm),
                yields ? Embargoes.gold(realm) : coins(realm, warm), yields));
        if (note) {
            EmbassyBook book = EmbassyBook.of(server);
            long today = PlayerRealms.day(server);
            book.visits.put(host.getUUID() + "/last", today);
            book.visits.put(EmbassyBook.key(host.getUUID(), realm), today + (warm ? SOONER : EVERY));
            EmbassyBook.save(server);
        }
        KingdomsAtWar.LOGGER.info("[Gesandtschaft] {} schickt {} Gaben nach {}: {} Blöcke Weg", realm.id(), host.getName().getString(), town.name(), Math.round(start.distanceTo(spot)));
        return true;
    }

    /** Eine Stelle am Rand der Siedlung, aus dieser Richtung (oder so ähnlich). */
    public static @Nullable Vec3 border(ServerLevel level, Town town, double to) {
        for (double off : new double[] {0.0, 0.3, -0.3, 0.7, -0.7, 1.2, -1.2, 2.0, -2.0, 3.0}) {
            for (double r = Math.min(edge, town.radius() + 6.0); r > 9.0; r -= 5.0) {
                int x = Mth.floor(town.banner().getX() + Math.cos(to + off) * r);
                int z = Mth.floor(town.banner().getZ() + Math.sin(to + off) * r);
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                Vec3 at = Math.abs(y - town.banner().getY()) < 14 ? Court.ground(level, new Vec3(x + 0.5, y, z + 0.5), 1) : null;
                if (at != null && level.isPositionEntityTicking(BlockPos.containing(at)) && open(level, at)) {
                    return at;
                }
            }
        }
        return null;
    }

    static @Nullable RevellerEntity person(ServerLevel level, String trade, boolean female, String name, Vec3 at, UUID host) {
        RevellerEntity who = Fairground.REVELLER.get().create(level, EntitySpawnReason.EVENT);
        if (who == null) {
            return null;
        }
        who.become(trade, name, female, host);
        who.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(who);
        return who;
    }

    static @Nullable GiftChestEntity chest(ServerLevel level, Vec3 at, float yaw) {
        GiftChestEntity chest = Embassy.GIFT_CHEST.get().create(level, EntitySpawnReason.EVENT);
        if (chest != null) {
            chest.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            level.addFreshEntity(chest);
        }
        return chest;
    }

    // =====================================================================================
    // Die Gaben
    // =====================================================================================

    private static int coins(Realm realm, boolean warm) {
        int plain = switch (realm.kind()) {
            case KINGDOM -> 60;
            case DUCHY, PRINCIPALITY -> 48;
            case COUNTY, MARCH -> 36;
            case BARONY -> 24;
        };
        return warm ? plain * 3 / 2 : plain;
    }

    /** Drei Gaben zur Wahl: ein Beutel Münzen (leer), etwas, wofür das Reich bekannt ist, und ein Umhang mit seinem Wappen – oder sein Banner. */
    private static List<ItemStack> gifts(ServerLevel level, Realm realm, boolean warm) {
        RandomSource random = level.getRandom();
        List<ItemStack> out = new ArrayList<>();
        out.add(ItemStack.EMPTY);
        out.add(known(realm, random, warm));
        ItemStack banner = realm.banner(level.registryAccess());
        ItemStack cloak = TailorTableMenu.tailor(new ItemStack(Tailoring.get(random.nextBoolean() ? Garment.CLOAK : Garment.TABARD).get()), banner);
        out.add(cloak.isEmpty() || random.nextInt(4) == 0 ? banner.copyWithCount(2) : cloak);
        return out;
    }

    /** Wofür ein Reich bekannt ist. */
    private static ItemStack known(Realm realm, RandomSource random, boolean warm) {
        int more = warm ? 2 : 1;
        return switch (realm.strength()) {
            case RICH -> new ItemStack(Items.GOLD_INGOT, 4 * more);
            case STALWART -> new ItemStack(ModItems.STEEL_INGOT.get(), 4 * more);
            case MARKSMEN -> new ItemStack(Items.SPECTRAL_ARROW, 12 * more);
            case CAVALRY -> new ItemStack(random.nextBoolean() ? Items.SADDLE : Items.DIAMOND_HORSE_ARMOR);
            case HOST -> new ItemStack(Items.GOLDEN_APPLE, more);
            case TRADERS -> new ItemStack(Items.EMERALD, 5 * more);
            default -> new ItemStack(Items.DIAMOND, more);
        };
    }

    private static Component name(Visit visit, int number) {
        ItemStack gift = visit.gifts.get(number);
        if (visit.yields) {
            return number == 0 ? Component.translatable("embargo.kingdomsatwar.yield.gold", Coins.format(visit.coins))
                    : number == 1 ? Component.translatable("embargo.kingdomsatwar.yield.tribute", Coins.format(io.github.sirschrolli.kingdomsatwar.war.Diplomacy.tributePerDay(visit.realm)))
                    : Component.translatable("embargo.kingdomsatwar.yield.alliance");
        }
        return gift.isEmpty() ? Component.translatable("embassy.kingdomsatwar.purse", Coins.format(visit.coins))
                : gift.getCount() == 1 ? gift.getHoverName().copy() : Component.translatable("embassy.kingdomsatwar.many", gift.getCount(), gift.getHoverName());
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    /** {@code false}: Sie sind fort. */
    private static boolean tick(ServerLevel level, Town town, UUID id, Visit visit) {
        visit.t++;
        Convoy convoy = visit.convoy;
        ServerPlayer host = level.getServer().getPlayerList().getPlayer(id);
        if (convoy.leader.isRemoved() || convoy.chest.isRemoved()) {
            return false;
        }
        convoy.tick();
        long hour = Math.floorMod(level.getServer().overworld().getOverworldClockTime(), 24_000L);
        switch (visit.stage) {
            case COMES -> {
                if (convoy.leader.there(1.3)) {
                    convoy.set(level);
                    convoy.leader.send(null, 0.44);
                    convoy.leader.asks(true);
                    visit.stage(Stage.WAITS);
                    level.playSound(null, convoy.chest.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.9f, 0.7f);
                } else if (visit.t > 2_400) {
                    return false;                                                              // (sie finden nicht hinein)
                }
            }
            case WAITS -> {
                attend(convoy, host);
                if (hour > DUSK || visit.t > 14_000 || TownLife.alarm(level, town)) {
                    // sie können nicht länger warten und lassen ihre Gabe da (wer nachgibt, kommt morgen wieder)
                    if (host != null && !visit.yields) {
                        give(host, visit, 0);
                        host.sendSystemMessage(Component.translatable("embassy.kingdomsatwar.left", visit.realm.shortName(), name(visit, 0)).withStyle(ChatFormatting.YELLOW));
                    }
                    depart(level, visit);
                }
            }
            case GIVES -> {
                attend(convoy, host);
                if (visit.t == 18) {
                    convoy.chest.show(visit.chosen);
                    level.playSound(null, convoy.chest.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.5f, 1.5f);
                } else if (visit.t == 30) {
                    convoy.leader.act("verneigt");
                } else if (visit.t == SHOWN) {
                    convoy.chest.shut(level);
                } else if (visit.t > SHOWN + 24) {
                    depart(level, visit);
                }
            }
            case LEAVES -> {
                boolean seen = level.hasNearbyAlivePlayer(convoy.leader.getX(), convoy.leader.getY(), convoy.leader.getZ(), 26.0);
                return !convoy.leader.there(1.6) && visit.t < 1_800 && (seen || visit.t < 200);
            }
        }
        return true;
    }

    /** Der Gesandte schaut zum Burgherrn, wenn er in der Nähe ist; die Träger schauen zur Truhe. */
    private static void attend(Convoy convoy, @Nullable ServerPlayer host) {
        if (convoy.leader.tickCount % 4 != 0) {
            return;
        }
        boolean near = host != null && host.level() == convoy.leader.level() && host.distanceToSqr(convoy.leader) < 14.0 * 14.0;
        convoy.leader.face(near ? host.getEyePosition() : convoy.chest.position().add(0.0, 1.0, 0.0));
        for (RevellerEntity who : List.of(convoy.front, convoy.back)) {
            if (who.there(0.8)) {
                who.face(near ? host.getEyePosition() : convoy.chest.position().add(0.0, 1.0, 0.0));
            }
        }
    }

    private static void depart(ServerLevel level, Visit visit) {
        Convoy convoy = visit.convoy;
        convoy.chest.shut(level);
        convoy.leader.asks(false);
        Vec3 home = visit.start.subtract(convoy.leader.position());
        convoy.turn(level, home);
        convoy.leader.send(visit.start, 0.44);
        visit.stage(Stage.LEAVES);
    }

    private static void vanish(Visit visit) {
        List<Entity> all = new ArrayList<>(visit.convoy.people());
        all.add(visit.convoy.chest);
        for (Entity who : all) {
            if (!who.isRemoved() && who.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.POOF, who.getX(), who.getY() + 0.7, who.getZ(), 6, 0.25, 0.4, 0.25, 0.01);
                who.discard();
            }
        }
    }

    // =====================================================================================
    // Der Burgherr
    // =====================================================================================

    private static Map.@Nullable Entry<UUID, Visit> of(Entity who) {
        for (Map.Entry<UUID, Visit> entry : RUNNING.entrySet()) {
            if (entry.getValue().has(who)) {
                return entry;
            }
        }
        return null;
    }

    public static boolean knows(Entity who) {
        return of(who) != null;
    }

    /** Jemand klickt die Truhe an: Der Gesandte antwortet. */
    static void click(ServerPlayer player, GiftChestEntity chest) {
        Map.Entry<UUID, Visit> entry = of(chest);
        if (entry != null) {
            talk(player, entry.getValue().convoy.leader);
        }
    }

    public static boolean talk(ServerPlayer player, RevellerEntity who) {
        Map.Entry<UUID, Visit> entry = of(who);
        if (entry == null) {
            return false;
        }
        Visit visit = entry.getValue();
        RevellerEntity leader = visit.convoy.leader;
        if (!entry.getKey().equals(player.getUUID())) {
            line(player, leader, "other", Component.empty());
            return true;
        }
        if (visit.stage != Stage.WAITS) {
            line(player, leader, visit.stage == Stage.COMES ? "coming" : "going", Component.empty());
            return true;
        }
        leader.act("redet_" + List.of("a", "b", "c").get(player.getRandom().nextInt(3)));
        show(player, visit);
        return true;
    }

    private static void show(ServerPlayer player, Visit visit) {
        List<TalkPayload.Choice> choices = new ArrayList<>();
        for (int i = 0; i < visit.gifts.size(); i++) {
            choices.add(new TalkPayload.Choice(name(visit, i), 0, true));
        }
        if (visit.yields) {
            TalkPayload.say(player, visit.convoy.leader, Component.translatable("embargo.kingdomsatwar.title"), new ItemStack(Items.CHEST), visit.realm.shortName(),
                    Component.translatable("embargo.kingdomsatwar.yield.ask", RealmState.of(player.level().getServer().overworld()).head(visit.realm).name()), choices);
            return;
        }
        String mood = Goodwill.mood(player.level(), visit.realm, player.getUUID()).name().toLowerCase(Locale.ROOT);
        TalkPayload.say(player, visit.convoy.leader, Component.translatable("embassy.kingdomsatwar.title"), new ItemStack(Items.CHEST), visit.realm.shortName(),
                Component.translatable("embassy.kingdomsatwar.greet." + (mood.equals("warm") ? "warm" : "friendly"), RealmState.of(player.level().getServer().overworld()).head(visit.realm).name(), player.getName()), choices);
    }

    private static void line(ServerPlayer player, RevellerEntity who, String key, Component more) {
        player.sendOverlayMessage(Component.translatable("embassy.kingdomsatwar.line." + key, who.getDisplayName(), more).withStyle(ChatFormatting.GOLD));
    }

    public static void answered(ServerPlayer player, RevellerEntity who, int option) {
        Map.Entry<UUID, Visit> entry = of(who);
        if (entry == null || !entry.getKey().equals(player.getUUID()) || entry.getValue().stage != Stage.WAITS || option < 0 || option >= entry.getValue().gifts.size()) {
            return;
        }
        Visit visit = entry.getValue();
        ServerLevel level = player.level();
        visit.convoy.leader.asks(false);
        visit.convoy.chest.open(level);
        if (visit.yields) {
            Embargoes.yielded(player, visit.realm, option);
            visit.chosen = option == 0 ? Coins.stacks(visit.coins).getFirst() : visit.gifts.get(option);
            visit.stage(Stage.GIVES);
            player.sendSystemMessage(Component.translatable("embargo.kingdomsatwar.won." + option, visit.realm.displayName()).withStyle(ChatFormatting.GOLD));
            return;
        }
        ItemStack shown = give(player, visit, option);
        visit.chosen = shown;
        visit.stage(Stage.GIVES);
        line(player, visit.convoy.leader, "given", name(visit, option));
        Goodwill.add(level, visit.realm, player.getUUID(), 2);                                 // (wer die Gabe annimmt, ehrt den, der sie schickt)
        Achievements.grant(player, "kingdoms/embassy");
    }

    private static ItemStack give(ServerPlayer player, Visit visit, int option) {
        ItemStack gift = visit.gifts.get(option);
        if (gift.isEmpty()) {
            Coins.give(player, visit.coins);
            List<ItemStack> stacks = Coins.stacks(visit.coins);
            return stacks.isEmpty() ? new ItemStack(Items.GOLD_NUGGET) : stacks.getFirst();
        }
        ItemStack copy = gift.copy();
        if (!player.getInventory().add(copy)) {
            player.drop(copy, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        return gift;
    }

    // =====================================================================================
    // Abbrechen, prüfen, vorführen
    // =====================================================================================

    public static void stop() {
        RUNNING.values().forEach(Embassies::vanish);
        RUNNING.clear();
    }

    /** Dieses Reich ist untergegangen: Seine Gesandten ziehen ab, Sperren gegen es sind hinfällig, ein Pfand kommt frei – und sein Mündel hat kein Zuhause mehr. */
    public static void fell(ServerLevel level, Realm old, Realm now) {
        MinecraftServer server = level.getServer();
        for (Map.Entry<UUID, Visit> entry : List.copyOf(RUNNING.entrySet())) {
            if (entry.getValue().realm.equals(old)) {
                vanish(entry.getValue());
                RUNNING.remove(entry.getKey());
            }
        }
        Embargoes.fell(server, old);
        Pledges.fell(server, old);
        Wards.orphaned(server, old, now);
        EmbassyBook book = EmbassyBook.of(server);
        book.gifts.keySet().removeIf(key -> key.contains("/" + old.id()));
        book.visits.keySet().removeIf(key -> key.contains("/" + old.id()));
        EmbassyBook.save(server);
    }

    /** Vergisst, wer wann da war. */
    public static void reset(MinecraftServer server) {
        stop();
        EmbassyBook.of(server).visits.clear();
        EmbassyBook.save(server);
    }

    /** Für Vorführungen: Ein anderer sieht das Fenster, das der Burgherr sähe. */
    public static void peek(ServerPlayer player, UUID host) {
        Visit visit = RUNNING.get(host);
        if (visit != null) {
            show(player, visit);
        }
    }

    /** Wie weit die Gesandtschaft ist (leer: keine unterwegs). */
    public static String stage(UUID host) {
        Visit visit = RUNNING.get(host);
        return visit == null ? "" : visit.stage.name();
    }

    /** Der Gesandte, die beiden Träger und die Truhe. */
    public static List<Entity> cast(UUID host) {
        Visit visit = RUNNING.get(host);
        if (visit == null) {
            return List.of();
        }
        List<Entity> out = new ArrayList<>(visit.convoy.people());
        out.add(visit.convoy.chest);
        return out;
    }
}
