package io.github.sirschrolli.kingdomsatwar.embassy;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownTier;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Mündel (seit 2.0): Wie im Mittelalter schickt ein Reich einen jungen Verwandten seines Herrschers als Pfand für den Frieden an den Hof eines Spielers. Zehn Tage lebt er in der Siedlung, geht umher,
 * schaut den Leuten zu und hat Wünsche. Solange er da ist, greift sein Reich nicht an. Wie wohl er sich gefühlt hat, erzählt er zu Hause – wer Lösegeld für ihn verlangt, macht sich viele Feinde.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Wards {
    /** So viele Tage bleibt er, so viele können zugleich da sein, und so lange danach schickt dasselbe Reich keinen mehr. */
    public static final int DAYS = 10;
    private static final int MOST = 2;
    private static final int AGAIN = 12;
    /** So lange wartet er auf einen Wunsch, und so viele Tage vergehen danach bis zum nächsten. */
    private static final int PATIENCE = 2;
    /** Was ein erfüllter Wunsch bewirkt, was ein vergessener, und was jeder Tag im Dorf. */
    private static final int GRANTED = 16;
    private static final int FORGOTTEN = -13;
    /** Jeden Tag wächst das Wohlwollen um so viel (einen Punkt verliert es ohnehin). */
    private static final int DAILY = 2;
    /** Ab und bis wann er auf den Beinen ist, und ab wann er am Abend in der Stube sitzt (Tageszeit). */
    private static final long UP = 600L;
    private static final long EVENING = 12_300L;
    private static final long BED = 15_600L;
    private static final double NEAR = 84.0;

    /** Was für ein Mensch er ist: Davon hängt ab, was er sich wünscht und welche Geschichte ihm gefällt. */
    enum Heart {
        BRAVE, CLEVER, MERRY;

        static Heart of(int number) {
            return values()[Math.floorMod(number, values().length)];
        }

        String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** Was sich jemand wünschen kann, je nachdem, wie er ist. */
    private static final Map<Heart, List<Item>> THINGS = Map.of(
            Heart.BRAVE, List.of(Items.WOODEN_SWORD, Items.SHIELD, Items.BOW, Items.GOLDEN_HELMET),
            Heart.CLEVER, List.of(Items.BOOK, Items.INK_SAC, Items.CANDLE, Items.AMETHYST_SHARD),
            Heart.MERRY, List.of(Items.HONEY_BOTTLE, Items.CAKE, Items.POPPY, Items.COOKIE));
    /** Was er sich gern ansieht. */
    private static final List<BuildingType> SIGHTS = List.of(BuildingType.SMITHY, BuildingType.MARKET, BuildingType.TAVERN, BuildingType.GLASSWORKS, BuildingType.MAP_HOUSE, BuildingType.DRAGON_ROOST,
            BuildingType.THRONE_HALL, BuildingType.ROSE_GARDEN, BuildingType.HEDGE_GARDEN, BuildingType.MINE, BuildingType.WELL, BuildingType.BARRACKS);

    /** Wer gerade auf den Beinen ist. */
    private static final Map<UUID, Stay> LIVE = new HashMap<>();

    private static final class Stay {
        final RevellerEntity who;
        /** So lange (Ticks) bleibt er noch, wo er ist; und wem oder was er zuschaut. */
        int rest;
        @Nullable Vec3 watches;
        /** Er folgt dem Burgherrn zu einem Haus (bis wann). */
        int follows;
        /** Er geht schlafen oder reist ab: Ist er dort, verschwindet er im Haus. */
        boolean leaves;
        int leaving;
        /** Welche Seite des Gesprächs offen ist. */
        String page = "";

        Stay(RevellerEntity who) {
            this.who = who;
        }
    }

    private Wards() {}

    // =====================================================================================
    // Nachsehen
    // =====================================================================================

    private static @Nullable Ward of(MinecraftServer server, UUID host, Realm realm) {
        return EmbassyBook.of(server).wards.stream().filter(ward -> ward.host.equals(host) && ward.realm.equals(realm.id())).findFirst().orElse(null);
    }

    /** Lebt jemand aus diesem Reich an seinem Hof (oder einer der Seinen an ihrem)? Dann greift es ihn nicht an. */
    public static boolean binds(ServerLevel level, Realm realm, UUID host) {
        MinecraftServer server = level.getServer();
        return of(server, host, realm) != null || Pledges.of(server, host, realm) != null;
    }

    /** Warum dieses Reich niemanden schickt ({@code null}: Es schickt gern jemanden). */
    public static @Nullable Component why(ServerLevel level, ServerPlayer player, Realm realm) {
        MinecraftServer server = level.getServer();
        EmbassyBook book = EmbassyBook.of(server);
        Town town = Towns.of(server).byOwner(player.getUUID());
        if (town == null || !town.hasBanner() || town.tier().compareTo(TownTier.VILLAGE) < 0) {
            return Component.translatable("ward.kingdomsatwar.no.town");
        }
        if (of(server, player.getUUID(), realm) != null) {
            return Component.translatable("ward.kingdomsatwar.no.here");
        }
        if (book.wards.stream().filter(ward -> ward.host.equals(player.getUUID())).count() >= MOST) {
            return Component.translatable("ward.kingdomsatwar.no.many", MOST);
        }
        long wait = book.visits.getOrDefault(EmbassyBook.key(player.getUUID(), realm) + "/ward", Long.MIN_VALUE) - PlayerRealms.day(server);
        if (wait > 0L) {
            return Component.translatable("ward.kingdomsatwar.no.wait", wait);
        }
        return Goodwill.of(level, realm, player.getUUID()) < 0 ? Component.translatable("ward.kingdomsatwar.no.trust") : null;
    }

    /** Das Reich schickt jemanden: Er macht sich gleich auf den Weg. Gibt seinen Namen zurück. */
    public static String take(ServerLevel level, UUID host, Realm realm) {
        MinecraftServer server = level.getServer();
        RandomSource random = level.getRandom();
        boolean female = random.nextBoolean();
        long today = PlayerRealms.day(server);
        Ward ward = new Ward(UUID.randomUUID(), host, realm.id(), TownNames.citizen(random, female), female, random.nextInt(Heart.values().length), today, false, 50, "", today, today);
        EmbassyBook.of(server).wards.add(ward);
        EmbassyBook.save(server);
        return ward.name;
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 3 || !server.tickRateManager().runsNormally()) {
            return;
        }
        EmbassyBook book = EmbassyBook.of(server);
        LIVE.entrySet().removeIf(entry -> {
            boolean gone = entry.getValue().who.isRemoved() || book.wards.stream().noneMatch(ward -> ward.id.equals(entry.getKey())) && !entry.getValue().leaves;
            if (gone && !entry.getValue().who.isRemoved()) {
                entry.getValue().who.discard();
            }
            return gone;
        });
        for (Stay stay : List.copyOf(LIVE.values())) {
            if (stay.leaves) {
                leaves(stay);
            }
        }
        for (Ward ward : List.copyOf(book.wards)) {
            live(server, ward);
        }
    }

    private static void live(MinecraftServer server, Ward ward) {
        Town town = Towns.of(server).byOwner(ward.host);
        Realm realm = Realm.byId(ward.realm);
        ServerLevel level = town == null ? null : server.getLevel(town.dimension());
        if (town == null || level == null || !town.hasBanner()) {
            remove(server, ward);                                                              // (die Siedlung gibt es nicht mehr: Er ist längst wieder zu Hause)
            return;
        }
        long today = PlayerRealms.day(server);
        if (ward.counted < today) {
            // ein neuer Tag
            ward.counted = today;
            Goodwill.add(level, realm, ward.host, DAILY);
            if (!ward.wish.isEmpty() && today - ward.wished >= PATIENCE) {
                ward.wish = "";
                ward.wished = today;
                ward.cheer(FORGOTTEN);
            } else if (ward.wish.isEmpty() && ward.arrived && today - ward.wished >= 1L && ward.from + DAYS - today > 1L) {
                wish(level, town, ward);
            }
            EmbassyBook.save(server);
        }
        ServerPlayer host = server.getPlayerList().getPlayer(ward.host);
        boolean home = host != null && host.level() == level && host.isAlive() && town.banner().closerToCenterThan(host.position(), NEAR);
        Stay stay = LIVE.get(ward.id);
        if (today >= ward.from + DAYS) {
            if (host != null) {
                farewell(level, town, ward, host, stay);
            }
            return;
        }
        long hour = Math.floorMod(server.overworld().getOverworldClockTime(), 24_000L);
        boolean up = hour >= UP && hour < BED;
        if (stay == null) {
            if (up && home && level.isPositionEntityTicking(town.banner()) && !TownLife.alarm(level, town)) {
                appear(level, town, ward, realm);
            }
            return;
        }
        if (!up) {
            stay.leaves = true;
            stay.who.loop("", 0L);
            stay.who.send(door(level, town), 0.44);
            return;
        }
        stroll(level, town, ward, stay, host, hour >= EVENING);
    }

    /** Wer schlafen geht oder abreist, ist verschwunden, sobald er angekommen ist. */
    private static void leaves(Stay stay) {
        stay.leaving += 10;
        boolean seen = stay.who.level() instanceof ServerLevel level && level.hasNearbyAlivePlayer(stay.who.getX(), stay.who.getY(), stay.who.getZ(), 20.0);
        if (stay.who.there(1.6) || stay.leaving > 1_200 || !seen && stay.leaving > 200) {
            stay.who.discard();
        }
    }

    private static void remove(MinecraftServer server, Ward ward) {
        EmbassyBook.of(server).wards.remove(ward);
        EmbassyBook.save(server);
    }

    /** Vor der Tür des Thronsaals (oder des schönsten Hauses, das es gibt). */
    private static Vec3 door(ServerLevel level, Town town) {
        Vec3 banner = Vec3.atBottomCenterOf(town.banner());
        for (BuildingType type : List.of(BuildingType.THRONE_HALL, BuildingType.INN, BuildingType.TOWNHOUSE, BuildingType.TAVERN, BuildingType.HOUSE)) {
            for (Town.Building building : town.buildings()) {
                Vec3 at = building.type() == type ? before(level, building) : null;
                if (at != null) {
                    return at;
                }
            }
        }
        Vec3 at = Embassies.ground(level, banner.add(2.5, 0.0, 1.5));
        return at == null ? banner : at;
    }

    private static @Nullable Vec3 before(ServerLevel level, Town.Building building) {
        if (building.type() == BuildingType.CUSTOM || building.type() == BuildingType.FIELD) {
            return null;
        }
        BlockPos at = Blueprint.world(building.origin(), building.rotation(), building.type().blueprint(building.design()).entrance());
        return level.isLoaded(at) ? Embassies.ground(level, Vec3.atBottomCenterOf(at)) : null;
    }

    private static void appear(ServerLevel level, Town town, Ward ward, Realm realm) {
        Vec3 at = ward.arrived ? door(level, town) : Embassies.border(level, town, level.getRandom().nextDouble() * Math.PI * 2.0);
        RevellerEntity who = at == null ? null : Embassies.person(level, "ball_guest", ward.female, ward.name, at, ward.host);
        if (who == null) {
            return;
        }
        who.garb(RealmState.of(level.getServer().overworld()).head(realm).key() + "|c");
        who.setCustomName(Component.translatable("ward.kingdomsatwar.name", ward.name, realm.shortName()).withStyle(ChatFormatting.GOLD));
        Stay stay = new Stay(who);
        LIVE.put(ward.id, stay);
        if (!ward.arrived) {
            ward.arrived = true;
            EmbassyBook.save(level.getServer());
            Vec3 banner = Embassies.ground(level, Vec3.atBottomCenterOf(town.banner()).add(2.0, 0.0, 2.0));
            who.send(banner == null ? door(level, town) : banner, 0.44);
            stay.rest = 60;
        }
    }

    // ---------------------------------------------------------------- was er den Tag über macht

    private static void stroll(ServerLevel level, Town town, Ward ward, Stay stay, @Nullable ServerPlayer host, boolean evening) {
        RevellerEntity who = stay.who;
        who.asks(!ward.wish.isEmpty());
        if (stay.follows > 0) {
            stay.follows -= 10;
            follow(level, town, ward, stay, host);
            return;
        }
        if (!who.there(1.4)) {
            return;
        }
        if (stay.watches != null && who.loop().isEmpty()) {
            who.face(stay.watches);
        }
        stay.rest -= 10;
        RandomSource random = level.getRandom();
        if (stay.rest > 0) {
            if (who.loop().isEmpty() && random.nextInt(14) == 0) {
                who.act(List.of("redet_a", "redet_b", "nickt", "lacht", "staunt", "winkt").get(random.nextInt(6)));
            }
            return;
        }
        who.loop("", 0L);
        who.tool("");
        if (evening) {
            // am Abend: mit einem Becher vor der Tür, oder mit einem Buch
            who.send(door(level, town), 0.42);
            stay.watches = null;
            if (who.there(1.6)) {
                boolean reads = Heart.of(ward.heart) == Heart.CLEVER || random.nextInt(3) == 0;
                who.tool(reads ? "k_book" : "k_cup");
                who.loop(reads ? "liest_buch" : "haelt_kelch", level.getGameTime());
            }
            stay.rest = 400;
            return;
        }
        int dice = random.nextInt(10);
        List<Entity> folk = new ArrayList<>();
        for (Town.Resident resident : town.residents()) {
            Entity citizen = level.getEntity(resident.entity());
            if (citizen != null && citizen.isAlive() && citizen.distanceToSqr(who) < 52.0 * 52.0) {
                folk.add(citizen);
            }
        }
        if (dice < 6 && !folk.isEmpty()) {
            Entity citizen = folk.get(random.nextInt(folk.size()));
            Vec3 away = who.position().subtract(citizen.position()).multiply(1.0, 0.0, 1.0);
            Vec3 to = Embassies.ground(level, citizen.position().add((away.lengthSqr() < 0.1 ? new Vec3(1.0, 0.0, 0.0) : away.normalize()).scale(1.9)));
            who.send(to == null ? citizen.position() : to, 0.42);
            stay.watches = citizen.getEyePosition();
        } else if (dice < 9 && !town.buildings().isEmpty()) {
            Town.Building building = town.buildings().get(random.nextInt(town.buildings().size()));
            Vec3 to = before(level, building);
            if (to != null) {
                who.send(to, 0.42);
                stay.watches = Vec3.atCenterOf(building.origin()).add(0.0, 2.0, 0.0);
            }
        } else {
            who.tool("k_book");
            who.loop("liest_buch", level.getGameTime());
            stay.watches = null;
        }
        stay.rest = 240 + random.nextInt(360);
    }

    /** Er geht dem Burgherrn nach, bis sie vor dem Haus stehen, das er sehen wollte. */
    private static void follow(ServerLevel level, Town town, Ward ward, Stay stay, @Nullable ServerPlayer host) {
        RevellerEntity who = stay.who;
        if (host == null || host.level() != level || !ward.kind().equals("sight") || host.distanceToSqr(who) > 40.0 * 40.0) {
            stay.follows = 0;
            return;
        }
        for (Town.Building building : town.buildings()) {
            Vec3 at = building.type().name().equals(ward.object()) ? before(level, building) : null;
            if (at != null && at.distanceTo(who.position()) < 6.5) {
                stay.follows = 0;
                stay.watches = Vec3.atCenterOf(building.origin()).add(0.0, 2.0, 0.0);
                who.send(null, 0.42);
                who.face(stay.watches);
                who.act("staunt");
                stay.rest = 160;
                granted(level, ward, host, who);
                return;
            }
        }
        if (host.distanceToSqr(who) > 3.0 * 3.0) {
            who.send(host.position(), host.isSprinting() ? 0.62 : 0.5);
        } else if (who.there(1.0)) {
            who.face(host.getEyePosition());
        }
    }

    // =====================================================================================
    // Wünsche
    // =====================================================================================

    private static void wish(ServerLevel level, Town town, Ward ward) {
        RandomSource random = level.getRandom();
        int dice = random.nextInt(3);
        List<BuildingType> sights = SIGHTS.stream().filter(type -> town.count(type) > 0).toList();
        if (dice == 0 && !sights.isEmpty()) {
            ward.wish = "sight:" + sights.get(random.nextInt(sights.size())).name();
        } else if (dice == 1) {
            ward.wish = "story:";
        } else {
            List<Item> things = THINGS.get(Heart.of(ward.heart));
            ward.wish = "item:" + BuiltInRegistries.ITEM.getKey(things.get(random.nextInt(things.size())));
        }
        ward.wished = PlayerRealms.day(level.getServer());
    }

    private static Item thing(Ward ward) {
        Identifier id = Identifier.tryParse(ward.object());
        return id == null ? Items.BOOK : BuiltInRegistries.ITEM.getValue(id);
    }

    private static void granted(ServerLevel level, Ward ward, ServerPlayer host, RevellerEntity who) {
        cheered(level, ward, host, who, GRANTED, "granted");
        Achievements.grant(host, "kingdoms/ward_wish");
    }

    private static void cheered(ServerLevel level, Ward ward, ServerPlayer host, RevellerEntity who, int by, String line) {
        ward.cheer(by);
        ward.wish = "";
        ward.wished = PlayerRealms.day(level.getServer());
        who.asks(false);
        EmbassyBook.save(level.getServer());
        host.sendOverlayMessage(Component.translatable("ward.kingdomsatwar.line." + line, who.getDisplayName()).withStyle(by > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (by > 0) {
            level.sendParticles(ParticleTypes.HEART, who.getX(), who.getY() + 2.1, who.getZ(), 5, 0.35, 0.2, 0.35, 0.0);
        }
    }

    // =====================================================================================
    // Gespräche
    // =====================================================================================

    private static Map.@Nullable Entry<UUID, Stay> stay(Entity who) {
        return LIVE.entrySet().stream().filter(entry -> entry.getValue().who == who).findFirst().orElse(null);
    }

    public static boolean knows(Entity who) {
        return stay(who) != null;
    }

    private static @Nullable Ward ward(MinecraftServer server, UUID id) {
        return EmbassyBook.of(server).wards.stream().filter(ward -> ward.id.equals(id)).findFirst().orElse(null);
    }

    public static boolean talk(ServerPlayer player, RevellerEntity who) {
        Map.Entry<UUID, Stay> entry = stay(who);
        Ward ward = entry == null ? null : ward(player.level().getServer(), entry.getKey());
        if (ward == null) {
            return false;
        }
        who.face(player.getEyePosition());
        if (!ward.host.equals(player.getUUID()) || entry.getValue().leaves) {
            player.sendOverlayMessage(Component.translatable("ward.kingdomsatwar.line." + (entry.getValue().leaves ? "tired" : "other"), who.getDisplayName()).withStyle(ChatFormatting.GOLD));
            return true;
        }
        entry.getValue().page = "";
        show(player, ward, entry.getValue());
        return true;
    }

    private static boolean has(ServerPlayer player, Item item) {
        return player.hasInfiniteMaterials() || player.getInventory().contains(stack -> stack.is(item));
    }

    private static Component mood(Ward ward) {
        return Component.translatable("ward.kingdomsatwar.mood." + (ward.mood >= 75 ? "happy" : ward.mood >= 45 ? "fine" : ward.mood >= 20 ? "sad" : "miserable"));
    }

    private static void show(ServerPlayer player, Ward ward, Stay stay) {
        List<TalkPayload.Choice> choices = new ArrayList<>();
        Component text;
        if (stay.page.equals("ransom")) {
            text = Component.translatable("ward.kingdomsatwar.ransom.ask");
            choices.add(new TalkPayload.Choice(Component.translatable("ward.kingdomsatwar.ransom.yes", Coins.format(ransom(Realm.byId(ward.realm)))), 0, true));
            choices.add(new TalkPayload.Choice(Component.translatable("ward.kingdomsatwar.ransom.no"), 0, true));
        } else {
            switch (ward.kind()) {
                case "item" -> {
                    ItemStack thing = new ItemStack(thing(ward));
                    text = Component.translatable("ward.kingdomsatwar.wish.item." + Heart.of(ward.heart).id(), thing.getHoverName());
                    choices.add(new TalkPayload.Choice(Component.translatable("ward.kingdomsatwar.answer.item", thing.getHoverName()), 0, has(player, thing.getItem())));
                }
                case "sight" -> {
                    Component house = Component.translatable("building.kingdomsatwar." + BuildingType.valueOf(ward.object()).id());
                    text = Component.translatable("ward.kingdomsatwar.wish.sight", house);
                    choices.add(new TalkPayload.Choice(Component.translatable("ward.kingdomsatwar.answer.sight"), 0, true));
                }
                case "story" -> {
                    text = Component.translatable("ward.kingdomsatwar.wish.story." + Heart.of(ward.heart).id());
                    for (Heart heart : Heart.values()) {
                        choices.add(new TalkPayload.Choice(Component.translatable("ward.kingdomsatwar.answer.story." + heart.id()), 0, true));
                    }
                }
                default -> text = mood(ward);
            }
            choices.add(new TalkPayload.Choice(Component.translatable("ward.kingdomsatwar.answer.ransom").withStyle(ChatFormatting.DARK_RED), 0, true));
        }
        long left = ward.from + DAYS - PlayerRealms.day(player.level().getServer());
        TalkPayload.say(player, stay.who, Component.translatable("ward.kingdomsatwar.title"), new ItemStack(Items.WRITABLE_BOOK), Component.translatable("ward.kingdomsatwar.left", left), text, choices);
    }

    public static void answered(ServerPlayer player, RevellerEntity who, int option) {
        Map.Entry<UUID, Stay> entry = stay(who);
        Ward ward = entry == null ? null : ward(player.level().getServer(), entry.getKey());
        if (ward == null || !ward.host.equals(player.getUUID()) || entry.getValue().leaves || option < 0) {
            return;
        }
        Stay stay = entry.getValue();
        ServerLevel level = player.level();
        if (stay.page.equals("ransom")) {
            stay.page = "";
            if (option == 0) {
                sell(level, player, ward, stay);
            }
            return;
        }
        int last = switch (ward.kind()) {
            case "item", "sight" -> 1;
            case "story" -> Heart.values().length;
            default -> 0;
        };
        if (option == last) {
            stay.page = "ransom";
            show(player, ward, stay);
            return;
        }
        if (option > last) {
            return;
        }
        switch (ward.kind()) {
            case "item" -> {
                Item thing = thing(ward);
                if (!has(player, thing)) {
                    return;
                }
                if (!player.hasInfiniteMaterials()) {
                    Gifts.take(player, thing, 1);
                }
                who.act("verneigt");
                granted(level, ward, player, who);
                if (thing == Items.BOOK) {
                    who.tool("k_book");
                    who.loop("liest_buch", level.getGameTime());
                    stay.rest = 300;
                }
            }
            case "sight" -> {
                stay.follows = 2_400;
                who.loop("", 0L);
                who.tool("");
                player.sendOverlayMessage(Component.translatable("ward.kingdomsatwar.line.follows", who.getDisplayName()).withStyle(ChatFormatting.GOLD));
            }
            case "story" -> {
                // (wem man zuhört, dem merkt man an, welche Geschichte ihm gefällt)
                boolean right = option == ward.heart;
                who.act(right ? "lacht" : "nickt");
                cheered(level, ward, player, who, right ? GRANTED + 4 : 3, right ? "story" : "bored");
            }
            default -> {
            }
        }
    }

    // =====================================================================================
    // Abschied
    // =====================================================================================

    /** Was die Zeit am Hof dem Reich wert ist. */
    static int worth(int mood) {
        return mood >= 75 ? 30 : mood >= 45 ? 16 : mood >= 20 ? 0 : -14;
    }

    /** Sein Reich gibt es nicht mehr: Er bleibt für immer und wird ein Bürger wie jeder andere. */
    static void orphaned(MinecraftServer server, Realm old, Realm now) {
        for (Ward ward : List.copyOf(EmbassyBook.of(server).wards)) {
            if (!ward.realm.equals(old.id())) {
                continue;
            }
            Town town = Towns.of(server).byOwner(ward.host);
            ServerLevel level = town == null ? null : server.getLevel(town.dimension());
            ServerPlayer host = server.getPlayerList().getPlayer(ward.host);
            Stay stay = LIVE.remove(ward.id);
            remove(server, ward);
            if (town == null || level == null || !town.hasBanner() || !level.isLoaded(town.banner())) {
                continue;
            }
            Vec3 at = stay == null || stay.who.isRemoved() ? door(level, town) : stay.who.position();
            if (stay != null) {
                stay.who.discard();
            }
            io.github.sirschrolli.kingdomsatwar.economy.town.TownManager.spawnCitizen(level, town, io.github.sirschrolli.kingdomsatwar.economy.town.Profession.MERCHANT, at, ward.name, ward.female);
            if (host != null) {
                host.sendSystemMessage(Component.translatable("ward.kingdomsatwar.orphan", ward.name, old.shortName(), now.shortName()).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    private static void farewell(ServerLevel level, Town town, Ward ward, ServerPlayer host, @Nullable Stay stay) {
        MinecraftServer server = level.getServer();
        Realm realm = Realm.byId(ward.realm);
        int worth = worth(ward.mood);
        remove(server, ward);
        EmbassyBook.of(server).visits.put(EmbassyBook.key(ward.host, realm) + "/ward", PlayerRealms.day(server) + AGAIN);
        EmbassyBook.save(server);
        Goodwill.add(level, realm, ward.host, worth);
        host.sendSystemMessage(Component.translatable("ward.kingdomsatwar.home." + (worth >= 30 ? "happy" : worth > 0 ? "fine" : worth == 0 ? "sad" : "miserable"), ward.name, realm.shortName(),
                Goodwill.mood(level, realm, ward.host).displayName()).withStyle(worth > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (worth >= 30) {
            ItemStack gift = realm.banner(level.registryAccess()).copyWithCount(2);
            Coins.give(host, 45);
            if (!host.getInventory().add(gift)) {
                host.drop(gift, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            Achievements.grant(host, "kingdoms/ward_home");
        }
        if (stay != null) {
            stay.who.asks(false);
            stay.who.loop("", 0L);
            stay.who.tool("");
            stay.who.act("winkt");
            goes(level, town, stay);
        }
    }

    private static void goes(ServerLevel level, Town town, Stay stay) {
        Vec3 away = stay.who.position().subtract(Vec3.atBottomCenterOf(town.banner()));
        Vec3 to = Embassies.border(level, town, Math.atan2(away.z, away.x));
        stay.leaves = true;
        stay.who.send(to == null ? door(level, town) : to, 0.46);
    }

    /** So viel zahlt ein Reich, um den Seinen zurückzubekommen. */
    static int ransom(Realm realm) {
        return 3 * Diplomacy.alliancePrice(realm);
    }

    /** Der Burgherr verlangt Lösegeld: Das Reich zahlt – und alle hören davon. */
    private static void sell(ServerLevel level, ServerPlayer host, Ward ward, Stay stay) {
        MinecraftServer server = level.getServer();
        Realm realm = Realm.byId(ward.realm);
        int price = ransom(realm);
        remove(server, ward);
        EmbassyBook.of(server).visits.put(EmbassyBook.key(ward.host, realm) + "/ward", PlayerRealms.day(server) + 5L * AGAIN);
        EmbassyBook.save(server);
        Coins.give(host, price);
        outrage(level, realm, host.getUUID(), -75, -15);
        host.sendSystemMessage(Component.translatable("ward.kingdomsatwar.sold", realm.displayName(), Coins.format(price), ward.name).withStyle(ChatFormatting.RED));
        level.playSound(null, stay.who.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.NEUTRAL, 1.0f, 0.8f);
        Town town = Towns.of(server).byOwner(host.getUUID());
        if (town != null) {
            goes(level, town, stay);
        }
    }

    private static void outrage(ServerLevel level, Realm realm, UUID host, int there, int others) {
        Goodwill.add(level, realm, host, there);
        for (Realm other : RealmState.of(level.getServer().overworld()).known()) {
            if (other != realm) {
                Goodwill.add(level, other, host, others);
            }
        }
    }

    /** Er beginnt einen Krieg gegen das Reich, dessen Mündel bei ihm lebt: Es flieht, und alle sind empört. */
    public static void betrayed(ServerLevel level, Realm realm, UUID host) {
        MinecraftServer server = level.getServer();
        Ward ward = of(server, host, realm);
        if (ward != null) {
            remove(server, ward);
            outrage(level, realm, host, -40, -12);
            ServerPlayer player = server.getPlayerList().getPlayer(host);
            if (player != null) {
                player.sendSystemMessage(Component.translatable("ward.kingdomsatwar.fled", ward.name, realm.displayName()).withStyle(ChatFormatting.RED));
            }
            Stay stay = LIVE.get(ward.id);
            Town town = Towns.of(server).byOwner(host);
            if (stay != null && town != null && stay.who.level() instanceof ServerLevel there) {
                stay.who.loop("", 0L);
                goes(there, town, stay);
                stay.who.send(stay.who.way(), 0.7);
            }
        }
        Pledges.broken(level, realm, host);
    }

    /** Sein Reich beginnt selbst einen Krieg und holt ihn vorher heim; wer als Pfand dort war, kommt frei. */
    public static void recalled(ServerLevel level, Realm realm, UUID host) {
        MinecraftServer server = level.getServer();
        Ward ward = of(server, host, realm);
        if (ward != null) {
            remove(server, ward);
            ServerPlayer player = server.getPlayerList().getPlayer(host);
            if (player != null) {
                player.sendSystemMessage(Component.translatable("ward.kingdomsatwar.recalled", ward.name, realm.displayName()).withStyle(ChatFormatting.GRAY));
            }
            Stay stay = LIVE.get(ward.id);
            Town town = Towns.of(server).byOwner(host);
            if (stay != null && town != null && stay.who.level() instanceof ServerLevel there) {
                stay.who.loop("", 0L);
                goes(there, town, stay);
            }
        }
        Pledges.hurry(server, host, realm);
    }

    // =====================================================================================
    // Abbrechen, prüfen, vorführen
    // =====================================================================================

    /** Wer aus diesem Reich gerade da ist ({@code null}: niemand, oder er schläft). */
    public static @Nullable RevellerEntity here(MinecraftServer server, UUID host, Realm realm) {
        Ward ward = of(server, host, realm);
        Stay stay = ward == null ? null : LIVE.get(ward.id);
        return stay == null ? null : stay.who;
    }

    /** Für Vorführungen: Ein anderer sieht das Fenster, das der Burgherr sähe. */
    public static void peek(ServerPlayer player, UUID host, Realm realm) {
        Ward ward = of(player.level().getServer(), host, realm);
        Stay stay = ward == null ? null : LIVE.get(ward.id);
        if (stay != null) {
            show(player, ward, stay);
        }
    }

    /** Für Prüfungen und Vorführungen: Er wünscht sich das. */
    public static boolean want(MinecraftServer server, UUID host, Realm realm, String wish) {
        Ward ward = of(server, host, realm);
        if (ward != null) {
            ward.wish = wish;
            ward.wished = PlayerRealms.day(server);
        }
        return ward != null;
    }

    public static int mood(MinecraftServer server, UUID host, Realm realm) {
        Ward ward = of(server, host, realm);
        return ward == null ? -1 : ward.mood;
    }

    public static int heart(MinecraftServer server, UUID host, Realm realm) {
        Ward ward = of(server, host, realm);
        return ward == null ? -1 : ward.heart;
    }

    /** Alle sind auf der Stelle fort, und die Welt weiß nichts mehr von ihnen. */
    public static void reset(MinecraftServer server) {
        LIVE.values().forEach(stay -> stay.who.discard());
        LIVE.clear();
        EmbassyBook.of(server).wards.clear();
        EmbassyBook.save(server);
    }

    /** Für Prüfungen: So viele Tage ist er schon da. */
    public static void age(MinecraftServer server, UUID host, Realm realm, int days) {
        EmbassyBook book = EmbassyBook.of(server);
        Ward old = of(server, host, realm);
        if (old != null) {
            book.wards.set(book.wards.indexOf(old), new Ward(old.id, old.host, old.realm, old.name, old.female, old.heart, old.from - days, old.arrived, old.mood, old.wish, old.wished, old.counted));
        }
    }

    public static Set<String> hearts() {
        return Set.of("brave", "clever", "merry");
    }

    static Comparator<Ward> oldest() {
        return Comparator.comparingLong(ward -> ward.from);
    }
}
