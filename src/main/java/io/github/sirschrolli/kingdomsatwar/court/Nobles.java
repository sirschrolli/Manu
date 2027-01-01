package io.github.sirschrolli.kingdomsatwar.court;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.NobleViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.RealmNames;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import org.jspecify.annotations.Nullable;

/**
 * Adelshäuser (seit 2.0): In der Audienz bieten sie dem Herrn einer Siedlung ihre Treue an. Wer ihren Eid annimmt, bekommt ihre Truppen und jeden Tag eine Abgabe – und hört fortan alle paar Tage,
 * was ihnen nicht passt ({@link #DEMANDS}). Ihre Treue steigt und fällt mit den Antworten und den Siegen; ganz unten packen sie ihre Sachen, und vorher schmieden sie Ränke ({@link Plots}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Nobles {
    /** Was ein Haus jeden Tag schickt. */
    public enum Gift {WAR, TRADE, HUNT, CRAFT, LORE}

    /**
     * Ein Adelshaus: sein Wappen (Zeichen in der Mitte, Feld, Rand), was es schickt, wie sein Oberhaupt aussieht, was sein Eid kostet und wen es mitbringt.
     */
    public record House(String id, String emblem, DyeColor field, DyeColor charge, DyeColor border, Gift gift, String look, int price, List<SoldierType> men) {
        public MutableComponent title() {
            return Component.translatable("noble.kingdomsatwar.house." + this.id);
        }

        /** Sein Wappen als Banner. */
        public ItemStack banner(HolderLookup.Provider registries) {
            var patterns = registries.lookupOrThrow(Registries.BANNER_PATTERN);
            ItemStack stack = new ItemStack(Blocks.BANNER.pick(this.field).asItem());
            stack.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder().addIfRegistered(patterns, RealmNames.charge(this.emblem), this.charge)
                    .addIfRegistered(patterns, BannerPatterns.BORDER, this.border).build());
            return stack;
        }
    }

    public static final List<House> HOUSES = List.of(
            new House("falkenstein", "eagle", DyeColor.BLUE, DyeColor.WHITE, DyeColor.YELLOW, Gift.WAR, "steward_knight", 72, List.of(SoldierType.KNIGHT, SoldierType.KNIGHT, SoldierType.SPEARMAN, SoldierType.SPEARMAN)),
            new House("silberlinde", "moon", DyeColor.GREEN, DyeColor.WHITE, DyeColor.LIGHT_GRAY, Gift.TRADE, "steward_merchant", 54, List.of(SoldierType.CROSSBOWMAN, SoldierType.CROSSBOWMAN, SoldierType.SWORDSMAN)),
            new House("wolfsgrund", "wolf", DyeColor.LIGHT_GRAY, DyeColor.BLACK, DyeColor.GRAY, Gift.HUNT, "steward_knight", 54, List.of(SoldierType.ARCHER, SoldierType.ARCHER, SoldierType.ARCHER, SoldierType.ARCHER)),
            new House("hohenwart", "tower", DyeColor.RED, DyeColor.WHITE, DyeColor.BLACK, Gift.WAR, "steward_knight", 72, List.of(SoldierType.SHIELDBEARER, SoldierType.SHIELDBEARER, SoldierType.MAN_AT_ARMS)),
            new House("sturmau", "stag", DyeColor.CYAN, DyeColor.YELLOW, DyeColor.WHITE, Gift.WAR, "steward_merchant", 81, List.of(SoldierType.LANCER, SoldierType.LANCER)),
            new House("dornegg", "boar", DyeColor.ORANGE, DyeColor.BROWN, DyeColor.BROWN, Gift.HUNT, "steward_elder", 54, List.of(SoldierType.SPEARMAN, SoldierType.SPEARMAN, SoldierType.SPEARMAN, SoldierType.SPEARMAN)),
            new House("eichenbruch", "bear", DyeColor.BROWN, DyeColor.LIME, DyeColor.GREEN, Gift.CRAFT, "steward_builder", 45, List.of(SoldierType.ENGINEER, SoldierType.ENGINEER, SoldierType.SPEARMAN)),
            new House("nebelhain", "raven", DyeColor.PURPLE, DyeColor.BLACK, DyeColor.LIGHT_GRAY, Gift.LORE, "steward_elder", 45, List.of(SoldierType.FIELD_SURGEON, SoldierType.FIELD_SURGEON, SoldierType.ARCHER)),
            new House("goldbach", "key", DyeColor.YELLOW, DyeColor.BLUE, DyeColor.BLUE, Gift.TRADE, "steward_merchant", 63, List.of(SoldierType.SWORDSMAN, SoldierType.SWORDSMAN, SoldierType.SWORDSMAN)),
            new House("schwanau", "swan", DyeColor.LIGHT_BLUE, DyeColor.WHITE, DyeColor.BLUE, Gift.LORE, "steward_merchant", 54, List.of(SoldierType.FIELD_SURGEON, SoldierType.CROSSBOWMAN, SoldierType.CROSSBOWMAN)));

    /** Was eine Antwort auf eine Forderung an der Treue ändert: beim Haus, das fragt, beim Haus, von dem die Rede ist, und bei allen anderen. */
    record Turn(int own, int rival, int rest) {}

    /** Eine Forderung; {@code rival}: Sie handelt von einem zweiten Haus. */
    record Demand(String id, boolean rival, List<Turn> turns) {}

    static final String OATH = "noble_oath";
    static final List<Demand> DEMANDS = List.of(
            new Demand("noble_feast", false, List.of(new Turn(14, 0, 2), new Turn(3, 0, 0), new Turn(-14, 0, 0))),
            new Demand("noble_office", false, List.of(new Turn(16, 0, -7), new Turn(-6, 0, 2), new Turn(-13, 0, 1))),
            new Demand("noble_crest", true, List.of(new Turn(12, -12, 0), new Turn(4, -4, 0), new Turn(-5, -2, 0))),
            new Demand("noble_roof", false, List.of(new Turn(12, 0, 0), new Turn(2, 0, 0), new Turn(-11, 0, 0))),
            new Demand("noble_seat", true, List.of(new Turn(10, -10, 0), new Turn(3, 1, 0), new Turn(-9, 0, 0))),
            new Demand("noble_portrait", false, List.of(new Turn(9, 0, 0), new Turn(15, 0, -6), new Turn(-8, 0, 0))),
            new Demand("noble_war", false, List.of(new Turn(5, 0, 0), new Turn(4, 0, 0), new Turn(-7, 0, 0))),
            new Demand("noble_hunt", false, List.of(new Turn(9, 0, 0), new Turn(-6, 0, 0))),
            new Demand("noble_tax", false, List.of(new Turn(12, 0, 4), new Turn(1, 0, 0), new Turn(-9, 0, -3))),
            new Demand("noble_hat", true, List.of(new Turn(7, 2, 0), new Turn(-12, 6, 0), new Turn(3, -3, 0))));

    static {
        Pleas.noble(OATH).pays(0, 1).says(0);
        Pleas.noble("noble_feast").pays(24, 2).pays(9, 1).says(0);
        Pleas.noble("noble_office").says(-1).says(0).says(1);
        Pleas.noble("noble_crest").says(0).says(2).says(0);
        Pleas.noble("noble_roof").pays(36, 0).pays(12, 0).says(1);
        Pleas.noble("noble_seat").says(0).says(0).says(1);
        Pleas.noble("noble_portrait").says(-1).says(-2).says(1);
        Pleas.noble("noble_war").says(0).pays(9, 0).also(Pleas.Special.DRILL).says(1).fame(1);
        Pleas.noble("noble_hunt").says(1).gift(Items.COOKED_BEEF, 8).says(0);
        Pleas.noble("noble_tax").says(-5).says(-1).says(4);
        Pleas.noble("noble_hat").says(4).says(2).says(-5);
    }

    /** So viele Tage liegen zwischen zwei Forderungen eines Hauses. */
    private static final int RESTS = 4;
    /** So viele Abgaben sammeln sich höchstens an. */
    private static final int HOARD = 4;
    /** Ab dieser Treue schicken sie Ersatz für Gefallene; darunter wird geflüstert; ganz unten gehen sie. */
    private static final int CONTENT = 45;
    public static final int SULKY = 28;
    private static final int GONE = 4;
    private static final int START = 60;

    private Nobles() {}

    /** Lädt die Klasse (und damit ihre Forderungen). */
    static void init() {}

    // =====================================================================================
    // Was bleibt
    // =====================================================================================

    /** Ein Haus, das seinen Eid geleistet hat. */
    static final class Sworn {
        static final Codec<Sworn> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("house").forGetter(s -> s.house),
                Codec.STRING.optionalFieldOf("head", "?").forGetter(s -> s.head),
                Codec.BOOL.optionalFieldOf("female", false).forGetter(s -> s.female),
                Codec.INT.optionalFieldOf("loyalty", START).forGetter(s -> s.loyalty),
                Codec.LONG.optionalFieldOf("since", 0L).forGetter(s -> s.since),
                Codec.LONG.optionalFieldOf("next", 0L).forGetter(s -> s.next),
                Codec.LONG.optionalFieldOf("tribute", 0L).forGetter(s -> s.tribute),
                Codec.LONG.optionalFieldOf("war", -1L).forGetter(s -> s.war),
                UUIDUtil.CODEC.listOf().optionalFieldOf("men", List.of()).forGetter(s -> List.copyOf(s.men)),
                Codec.STRING.listOf().optionalFieldOf("asked", List.of()).forGetter(s -> List.copyOf(s.asked))
        ).apply(i, Sworn::new));

        final String house;
        String head;
        boolean female;
        int loyalty;
        long since;
        /** Wann sie wieder etwas wollen, und bis zu welchem Tag die Abgaben abgeholt sind. */
        long next;
        long tribute;
        /** Bis zu diesem Tag wollen sie einen Sieg sehen (−1: kein Versprechen). */
        long war;
        final List<UUID> men = new ArrayList<>();
        final List<String> asked = new ArrayList<>();

        Sworn(String house, String head, boolean female, int loyalty, long since, long next, long tribute, long war, List<UUID> men, List<String> asked) {
            this.house = house;
            this.head = head;
            this.female = female;
            this.loyalty = loyalty;
            this.since = since;
            this.next = next;
            this.tribute = tribute;
            this.war = war;
            this.men.addAll(men);
            this.asked.addAll(asked);
        }

        House info() {
            return Nobles.house(this.house);
        }

        /** „Frau Adelheid von Falkenstein“. */
        Component full() {
            return Component.translatable("noble.kingdomsatwar.head" + (this.female ? ".female" : ""), this.head, this.info().title());
        }
    }

    /** Die Häuser eines Spielers. */
    static final class Peers {
        static final Codec<Peers> CODEC = RecordCodecBuilder.create(i -> i.group(
                Sworn.CODEC.listOf().optionalFieldOf("sworn", List.of()).forGetter(p -> List.copyOf(p.sworn)),
                Codec.LONG.optionalFieldOf("offer", 0L).forGetter(p -> p.offer),
                Codec.LONG.optionalFieldOf("day", Long.MIN_VALUE).forGetter(p -> p.day),
                Codec.STRING.listOf().optionalFieldOf("refused", List.of()).forGetter(p -> List.copyOf(p.refused)),
                UUIDUtil.CODEC.listOf().optionalFieldOf("gone", List.of()).forGetter(p -> List.copyOf(p.gone)),
                Plots.Plot.CODEC.optionalFieldOf("plot").forGetter(p -> java.util.Optional.ofNullable(p.plot))
        ).apply(i, Peers::new));

        final List<Sworn> sworn = new ArrayList<>();
        /** Ab diesem Tag fragt wieder ein neues Haus an. */
        long offer;
        long day = Long.MIN_VALUE;
        final List<String> refused = new ArrayList<>();
        /** Soldaten abgezogener Häuser, die gerade nicht geladen waren: Sie gehen, sobald man sie wieder sieht. */
        final List<UUID> gone = new ArrayList<>();
        Plots.@Nullable Plot plot;

        Peers() {}

        private Peers(List<Sworn> sworn, long offer, long day, List<String> refused, List<UUID> gone, java.util.Optional<Plots.Plot> plot) {
            this.sworn.addAll(sworn);
            this.offer = offer;
            this.day = day;
            this.refused.addAll(refused);
            this.gone.addAll(gone);
            this.plot = plot.orElse(null);
        }

        @Nullable Sworn of(String house) {
            for (Sworn sworn : this.sworn) {
                if (sworn.house.equals(house)) {
                    return sworn;
                }
            }
            return null;
        }
    }

    /** An der Oberwelt. */
    public static final class Book {
        public static final Codec<Book> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Peers.CODEC).xmap(Book::new, b -> Map.copyOf(b.peers));
        final Map<UUID, Peers> peers = new HashMap<>();

        public Book() {}

        private Book(Map<UUID, Peers> peers) {
            this.peers.putAll(peers);
        }
    }

    private static Book book(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.NOBLES);
    }

    static Peers peers(MinecraftServer server, UUID lord) {
        return book(server).peers.computeIfAbsent(lord, id -> new Peers());
    }

    static @Nullable Peers known(MinecraftServer server, UUID lord) {
        return book(server).peers.get(lord);
    }

    static void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.NOBLES, book(server));
    }

    public static House house(String id) {
        for (House house : HOUSES) {
            if (house.id.equals(id)) {
                return house;
            }
        }
        return HOUSES.getFirst();
    }

    /** So viele Häuser passen an seinen Hof: Dorf eins, Stadt zwei, Großstadt drei. */
    static int room(MinecraftServer server, UUID lord) {
        Town town = Towns.of(server).ruledBy(lord);
        return town == null ? 0 : Math.min(3, town.tier().ordinal() + 1);
    }

    // =====================================================================================
    // In der Audienz
    // =====================================================================================

    /** Wer vom Adel heute etwas will, als Kennung für die Reihe ({@code noble_feast@falkenstein@goldbach}; {@code null}: niemand). */
    static @Nullable String due(Pleas.Scene scene) {
        MinecraftServer server = scene.level().getServer();
        UUID lord = scene.lord().getUUID();
        Peers peers = peers(server, lord);
        long day = PlayerRealms.day(server);
        RandomSource random = scene.level().getRandom();
        Sworn next = null;
        for (Sworn sworn : peers.sworn) {
            if (day >= sworn.next && (next == null || sworn.next < next.next)) {
                next = sworn;
            }
        }
        if (next != null) {
            String rival = null;
            List<Sworn> others = new ArrayList<>(peers.sworn);
            others.remove(next);
            if (!others.isEmpty()) {
                rival = others.get(random.nextInt(others.size())).house;
            }
            List<String> pool = new ArrayList<>();
            for (Demand demand : DEMANDS) {
                if (!next.asked.contains(demand.id) && (!demand.rival || rival != null)) {
                    pool.add(demand.id);
                }
            }
            if (pool.isEmpty()) {
                next.asked.clear();
                pool.add("noble_feast");
            }
            return pool.get(random.nextInt(pool.size())) + "@" + next.house + (rival == null ? "" : "@" + rival);
        }
        if (peers.sworn.size() < room(server, lord) && day >= peers.offer && Court.heard(server, lord) >= 3) {
            Set<String> taken = peers.sworn.stream().map(s -> s.house).collect(Collectors.toSet());
            List<House> free = new ArrayList<>(HOUSES);
            free.removeIf(house -> taken.contains(house.id) || peers.refused.contains(house.id));
            if (free.isEmpty()) {
                peers.refused.clear();
                return null;
            }
            return OATH + "@" + free.get(random.nextInt(free.size())).id;
        }
        return null;
    }

    /** Wer da kommt: Name und Aussehen des Oberhaupts ({@code null}: Dieses Haus gibt es an seinem Hof nicht mehr). */
    record Guest(String trade, String name, boolean female, List<Component> names) {}

    static @Nullable Guest guest(Pleas.Scene scene, String id) {
        String[] part = id.split("@");
        House house = house(part[1]);
        if (part[0].equals(OATH)) {
            // (derselbe Tag, dasselbe Gesicht: Der Name hängt am Haus und am Spieler)
            RandomSource fixed = RandomSource.create(scene.lord().getUUID().getLeastSignificantBits() ^ house.id.hashCode());
            boolean female = fixed.nextInt(5) < 2;
            return new Guest(house.look, TownNames.citizen(fixed, female), female, List.of(house.title(), Component.literal(String.valueOf(house.men.size())), gift(house)));
        }
        Sworn sworn = peers(scene.level().getServer(), scene.lord().getUUID()).of(part[1]);
        if (sworn == null) {
            return null;
        }
        return new Guest(house.look, sworn.head, sworn.female, part.length > 2 ? List.of(house.title(), house(part[2]).title()) : List.of(house.title()));
    }

    static Component gift(House house) {
        return Component.translatable("noble.kingdomsatwar.gift." + house.gift.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Was der Eid kostet, steht nicht bei den Bitten, sondern beim Haus. */
    static int price(String id, int option) {
        String[] part = id.split("@");
        return part[0].equals(OATH) && option == 0 ? house(part[1]).price : 0;
    }

    /** Der Herr hat geantwortet; gibt zurück, um wie viel sich die Treue dieses Hauses ändert. */
    static int answered(ServerPlayer lord, String id, int option, CourtierEntity who, Vec3 from) {
        String[] part = id.split("@");
        ServerLevel level = lord.level();
        MinecraftServer server = level.getServer();
        Peers peers = peers(server, lord.getUUID());
        long day = PlayerRealms.day(server);
        if (part[0].equals(OATH)) {
            House house = house(part[1]);
            if (option != 0) {
                peers.refused.add(house.id);
                peers.offer = day + 2;
                save(server);
                return 0;
            }
            Sworn sworn = new Sworn(house.id, who.personName(), who.isFeminine(), START, day, day + 3, day, -1L, List.of(), List.of());
            peers.sworn.add(sworn);
            peers.offer = day + 4;
            for (SoldierType type : house.men) {
                enlist(lord, sworn, type, from);
            }
            save(server);
            Achievements.grant(lord, "kingdoms/noble_oath");
            if (peers.sworn.size() >= 3) {
                Achievements.grant(lord, "kingdoms/three_houses");
            }
            lord.sendSystemMessage(Component.translatable("noble.kingdomsatwar.sworn", house.title(), house.men.size(), gift(house)).withStyle(ChatFormatting.GREEN));
            return START;
        }
        Sworn sworn = peers.of(part[1]);
        Demand demand = DEMANDS.stream().filter(d -> d.id.equals(part[0])).findFirst().orElse(null);
        if (sworn == null || demand == null || option >= demand.turns.size()) {
            return 0;
        }
        Turn turn = demand.turns.get(option);
        for (Sworn other : List.copyOf(peers.sworn)) {
            int by = other == sworn ? turn.own : part.length > 2 && other.house.equals(part[2]) ? turn.rival : turn.rest;
            other.loyalty = Mth.clamp(other.loyalty + by, 0, 100);
        }
        sworn.next = day + RESTS + level.getRandom().nextInt(3);
        sworn.asked.add(demand.id);
        if (demand.id.equals("noble_war") && option == 0) {
            sworn.war = day + 6;
        }
        save(server);
        return turn.own;
    }

    /** Ein Mann (oder eine Frau) des Hauses tritt in den Dienst des Spielers; er zählt nicht gegen die Grenze seines Heers. */
    private static void enlist(ServerPlayer lord, Sworn sworn, SoldierType type, Vec3 at) {
        ServerLevel level = lord.level();
        SoldierEntity man = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.EVENT);
        if (man == null) {
            return;
        }
        RandomSource random = level.getRandom();
        Vec3 spot = Court.ground(level, at.add(random.nextDouble() * 3.0 - 1.5, 0.0, random.nextDouble() * 3.0 - 1.5), 2);
        Vec3 to = spot == null ? at : spot;
        man.snapTo(to.x, to.y, to.z, random.nextFloat() * 360.0f, 0.0f);
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.EVENT, null);
        man.setRank(1);
        man.setHealth(man.getMaxHealth());
        man.setPersistenceRequired();
        level.addFreshEntity(man);
        man.hireBy(lord);
        man.setRations(7);
        man.setCustomName(Component.translatable("noble.kingdomsatwar.man", TownNames.citizen(random, false), sworn.info().title()));
        level.sendParticles(ParticleTypes.POOF, to.x, to.y + 0.8, to.z, 6, 0.3, 0.5, 0.3, 0.02);
        sworn.men.add(man.getUUID());
    }

    /** So viele Soldaten seines Heers gehören zu Adelshäusern. */
    public static int men(MinecraftServer server, UUID lord) {
        Peers peers = known(server, lord);
        return peers == null ? 0 : peers.sworn.stream().mapToInt(s -> s.men.size()).sum();
    }

    // =====================================================================================
    // Jeden Tag
    // =====================================================================================

    /** Die Abgaben der letzten Tage, wenn er sich auf den Thron setzt. */
    static void tribute(ServerPlayer lord) {
        MinecraftServer server = lord.level().getServer();
        Peers peers = known(server, lord.getUUID());
        if (peers == null || peers.sworn.isEmpty()) {
            return;
        }
        long day = PlayerRealms.day(server);
        int coins = 0;
        List<ItemStack> goods = new ArrayList<>();
        List<Component> from = new ArrayList<>();
        for (Sworn sworn : peers.sworn) {
            int days = (int) Mth.clamp(day - sworn.tribute, 0L, HOARD);
            sworn.tribute = Math.max(sworn.tribute, day);
            if (days <= 0 || sworn.loyalty < SULKY) {
                continue;
            }
            from.add(sworn.info().title());
            switch (sworn.info().gift) {
                case TRADE -> coins += 14 * days;
                case HUNT -> {
                    goods.add(new ItemStack(Items.COOKED_BEEF, 4 * days));
                    goods.add(new ItemStack(Items.LEATHER, days));
                }
                case CRAFT -> {
                    goods.add(new ItemStack(Items.OAK_PLANKS, Math.min(64, 24 * days)));
                    goods.add(new ItemStack(Items.STONE_BRICKS, 12 * days));
                }
                case LORE -> goods.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 2 * days));
                case WAR -> SoldierEntity.soldiersOf(lord, 64.0).forEach(man -> man.gainCombatExperience(5.0f * days));
            }
        }
        if (from.isEmpty()) {
            return;
        }
        save(server);
        if (coins > 0) {
            Coins.give(lord, coins);
        }
        goods.forEach(stack -> Court.hand(lord, stack));
        MutableComponent names = Component.empty();
        for (int i = 0; i < from.size(); i++) {
            names.append(i == 0 ? Component.empty() : Component.literal(", ")).append(from.get(i));
        }
        lord.sendSystemMessage(Component.translatable("noble.kingdomsatwar.tribute", names).withStyle(ChatFormatting.GOLD));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 100 != 63 || !server.tickRateManager().runsNormally()) {
            return;
        }
        long day = PlayerRealms.day(server);
        for (ServerPlayer lord : List.copyOf(server.getPlayerList().getPlayers())) {
            Peers peers = known(server, lord.getUUID());
            if (peers == null) {
                continue;
            }
            if (peers.day != day) {
                // (vergeht nur, solange er mitspielt: Wer eine Woche fort war, kommt nicht an einen leeren Hof zurück)
                peers.day = day;
                dawn(lord, peers, day);
                save(server);
            }
            Plots.pass(lord, peers);
        }
    }

    private static void dawn(ServerPlayer lord, Peers peers, long day) {
        ServerLevel level = lord.level();
        MinecraftServer server = level.getServer();
        Town town = Towns.of(server).ruledBy(lord.getUUID());
        for (Sworn sworn : List.copyOf(peers.sworn)) {
            sworn.men.removeIf(id -> !io.github.sirschrolli.kingdomsatwar.army.ArmyRoster.of(server).contains(lord.getUUID(), id));
            if (sworn.war >= 0 && day > sworn.war) {
                sworn.war = -1L;
                sworn.loyalty = Math.max(0, sworn.loyalty - 12);
                lord.sendSystemMessage(Component.translatable("noble.kingdomsatwar.no_war", sworn.info().title()).withStyle(ChatFormatting.YELLOW));
            }
            if (day > sworn.next + 3) {
                sworn.loyalty = Math.max(0, sworn.loyalty - 3);                                // (er lässt sie warten)
            }
            if (sworn.loyalty <= GONE) {
                leave(lord, peers, sworn);
                continue;
            }
            // Ersatz für einen Gefallenen, wenn sie zufrieden sind und er zu Hause ist
            if (sworn.loyalty >= CONTENT && town != null && level.dimension().equals(town.dimension()) && town.banner().distSqr(lord.blockPosition()) < 60.0 * 60.0) {
                List<SoldierType> missing = new ArrayList<>(sworn.info().men);
                for (UUID id : sworn.men) {
                    if (level.getEntity(id) instanceof SoldierEntity man) {
                        missing.remove(man.getSoldierType());
                    }
                }
                if (sworn.men.size() < sworn.info().men.size() && !missing.isEmpty()) {
                    enlist(lord, sworn, missing.getFirst(), Vec3.atBottomCenterOf(town.banner()));
                    lord.sendSystemMessage(Component.translatable("noble.kingdomsatwar.replacement", sworn.info().title()).withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    /** Ein Haus kündigt ihm den Eid auf und nimmt seine Leute mit. */
    static void leave(ServerPlayer lord, Peers peers, Sworn sworn) {
        ServerLevel level = lord.level();
        for (UUID id : sworn.men) {
            if (level.getEntity(id) instanceof SoldierEntity man) {
                depart(level, man);
            } else {
                peers.gone.add(id);
            }
        }
        peers.sworn.remove(sworn);
        peers.offer = Math.max(peers.offer, PlayerRealms.day(level.getServer()) + 3);
        lord.sendSystemMessage(Component.translatable("noble.kingdomsatwar.leaves", sworn.info().title()).withStyle(ChatFormatting.RED));
    }

    private static void depart(ServerLevel level, SoldierEntity man) {
        level.sendParticles(ParticleTypes.POOF, man.getX(), man.getY() + 0.8, man.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
        io.github.sirschrolli.kingdomsatwar.army.ArmyRoster.discharge(level.getServer(), man.getUUID());
        man.discard();
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof SoldierEntity man && man.getOwnerId() != null) {
            Peers peers = known(level.getServer(), man.getOwnerId());
            if (peers != null && peers.gone.remove(man.getUUID())) {
                save(level.getServer());
                io.github.sirschrolli.kingdomsatwar.army.ArmyRoster.discharge(level.getServer(), man.getUUID());
                event.setCanceled(true);
            }
        }
    }

    /** Ein Sieg (aus {@code Triumph}): Alle Häuser sind stolz, und wem ein Krieg versprochen war, der ist zufrieden. */
    public static void victory(MinecraftServer server, UUID lord) {
        Peers peers = known(server, lord);
        if (peers == null) {
            return;
        }
        for (Sworn sworn : peers.sworn) {
            sworn.loyalty = Math.min(100, sworn.loyalty + (sworn.war >= 0 ? 16 : 5));
            sworn.war = -1L;
        }
        save(server);
    }

    /** Ein Oberhaupt, das seinem Herrn geschworen hat: Haus, Aussehen, Name und voller Titel („Frau Adelheid von Falkenstein“). */
    public record Head(String house, String look, String name, boolean female, Component full) {}

    /** Die Oberhäupter aller Häuser, die ihm dienen (sie kommen zu seiner Krönung). */
    public static List<Head> heads(MinecraftServer server, UUID lord) {
        Peers peers = known(server, lord);
        return peers == null ? List.of() : peers.sworn.stream().map(s -> new Head(s.house, s.info().look, s.head, s.female, s.full())).toList();
    }

    /** Ein großer Tag bei Hof: Alle Häuser sind stolz auf ihren Herrn. */
    public static void proud(MinecraftServer server, UUID lord, int more) {
        Peers peers = known(server, lord);
        if (peers != null && !peers.sworn.isEmpty()) {
            peers.sworn.forEach(sworn -> sworn.loyalty = Math.min(100, sworn.loyalty + more));
            save(server);
        }
    }

    // =====================================================================================
    // Das Fenster
    // =====================================================================================

    /** Schickt die Liste seiner Häuser ({@code /kaw adel}). */
    public static void show(ServerPlayer lord) {
        MinecraftServer server = lord.level().getServer();
        Peers peers = peers(server, lord.getUUID());
        long day = PlayerRealms.day(server);
        List<NobleViewPayload.Row> rows = new ArrayList<>();
        for (Sworn sworn : peers.sworn) {
            rows.add(new NobleViewPayload.Row(sworn.house, sworn.head, sworn.female, sworn.loyalty, sworn.men.size(), (int) Math.max(0L, sworn.next - day), sworn.war >= 0 ? (int) Math.max(0L, sworn.war - day) : -1));
        }
        ModNetwork.send(lord, new NobleViewPayload(rows, room(server, lord.getUUID()), Plots.view(peers)));
    }

    // =====================================================================================
    // Für Befehle, Prüfungen und Vorführungen
    // =====================================================================================

    public static void reset(MinecraftServer server, UUID lord) {
        book(server).peers.remove(lord);
        save(server);
    }

    /** Dieses Haus dient ihm sofort (ohne Truppen, wenn {@code from} fehlt). */
    public static void swear(ServerPlayer lord, String id, @Nullable Vec3 from) {
        MinecraftServer server = lord.level().getServer();
        Peers peers = peers(server, lord.getUUID());
        if (peers.of(id) != null) {
            return;
        }
        RandomSource random = lord.level().getRandom();
        boolean female = random.nextInt(5) < 2;
        long day = PlayerRealms.day(server);
        Sworn sworn = new Sworn(id, TownNames.citizen(random, female), female, START, day, day + 3, day, -1L, List.of(), List.of());
        peers.sworn.add(sworn);
        if (from != null) {
            for (SoldierType type : house(id).men) {
                enlist(lord, sworn, type, from);
            }
        }
        save(server);
    }

    public static void loyalty(MinecraftServer server, UUID lord, String house, int loyalty) {
        Sworn sworn = peers(server, lord).of(house);
        if (sworn != null) {
            sworn.loyalty = Mth.clamp(loyalty, 0, 100);
            save(server);
        }
    }

    public static int loyalty(MinecraftServer server, UUID lord, String house) {
        Sworn sworn = peers(server, lord).of(house);
        return sworn == null ? -1 : sworn.loyalty;
    }

    public static List<String> demands() {
        List<String> out = new ArrayList<>(DEMANDS.stream().map(d -> d.id).toList());
        out.add(OATH);
        return out;
    }
}
