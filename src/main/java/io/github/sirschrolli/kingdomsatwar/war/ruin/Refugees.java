package io.github.sirschrolli.kingdomsatwar.war.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.RefugeeViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.captain.Captains;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import org.jspecify.annotations.Nullable;

/**
 * Flüchtlinge (seit 2.0, Teil 10): Brennt irgendwo ein Dorf ({@link Ruins}), machen sich ein paar Leute mit Kindern und Bündeln auf den Weg zur nächsten Siedlung eines Spielers. Am Banner
 * bitten sie um Aufnahme. Nimmt er sie auf, werden sie Bürger, sobald ein Bett frei ist, und ihre Kinder spielen in der Siedlung; gibt er ihnen zu essen, ziehen sie gestärkt zurück und helfen
 * beim Wiederaufbau ihres Dorfs; schickt er sie fort, spricht sich das herum.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Refugees {
    /** Brechen bald auf · sind auf dem Weg · bitten um Aufnahme · sind Gäste, bis ein Bett frei ist · gehen wieder. */
    public enum Stage { SOON, ROAD, ASKING, GUESTS, LEAVING }

    public static final int TAKE_IN = 0;
    public static final int FEED = 1;
    public static final int SEND_AWAY = 2;

    /** So weit weg darf das Dorf höchstens liegen. */
    private static final double FAR = 4200.0;
    private static final int ROAD_LIMIT = 2600;
    /** So lange (Ticks der Uhr) warten sie auf eine Antwort, und so lange auf ein Bett. */
    private static final long PATIENCE = 36_000L;
    private static final long GUEST = 7 * 24_000L;
    private static final int LEAVE_LIMIT = 1600;
    /** So viel Essen braucht jeder. */
    public static final int RATION = 2;

    private Refugees() {}

    /** Einer von ihnen. */
    record Person(UUID entity, String name, boolean female, boolean child) {
        static final Codec<Person> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("entity").forGetter(Person::entity),
                Codec.STRING.fieldOf("name").forGetter(Person::name),
                Codec.BOOL.optionalFieldOf("female", false).forGetter(Person::female),
                Codec.BOOL.optionalFieldOf("child", false).forGetter(Person::child)
        ).apply(i, Person::new));
    }

    static final class Group {
        static final Codec<Group> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(g -> g.id),
                UUIDUtil.CODEC.fieldOf("town").forGetter(g -> g.town),
                Codec.STRING.fieldOf("village").forGetter(g -> g.village),
                BlockPos.CODEC.fieldOf("origin").forGetter(g -> g.origin),
                Codec.STRING.fieldOf("realm").forGetter(g -> g.realm),
                Codec.STRING.fieldOf("foe").forGetter(g -> g.foe),
                Codec.STRING.xmap(Stage::valueOf, Stage::name).fieldOf("stage").forGetter(g -> g.stage),
                Codec.LONG.fieldOf("since").forGetter(g -> g.since),
                Person.CODEC.listOf().optionalFieldOf("people", List.of()).forGetter(g -> List.copyOf(g.people)),
                Codec.BOOL.optionalFieldOf("fed", false).forGetter(g -> g.fed),
                UUIDUtil.CODEC.optionalFieldOf("parent").forGetter(g -> java.util.Optional.ofNullable(g.parent))
        ).apply(i, Group::new));

        final UUID id;
        final UUID town;
        final String village;
        final BlockPos origin;
        final String realm;
        final String foe;
        Stage stage = Stage.SOON;
        /** Wann dieser Abschnitt begann (bei {@link Stage#SOON}: wann sie ankommen). */
        long since;
        final List<Person> people = new ArrayList<>();
        boolean fed;
        /** Der erste von ihnen, der Bürger wurde: Bei ihm schlafen die Kinder. */
        @Nullable UUID parent;

        Group(UUID id, UUID town, String village, BlockPos origin, String realm, String foe, long since) {
            this.id = id;
            this.town = town;
            this.village = village;
            this.origin = origin;
            this.realm = realm;
            this.foe = foe;
            this.since = since;
        }

        private Group(UUID id, UUID town, String village, BlockPos origin, String realm, String foe, Stage stage, long since, List<Person> people, boolean fed, java.util.Optional<UUID> parent) {
            this(id, town, village, origin, realm, foe, since);
            this.stage = stage;
            this.people.addAll(people);
            this.fed = fed;
            this.parent = parent.orElse(null);
        }

        @Nullable Person speaker() {
            for (Person person : this.people) {
                if (!person.child) {
                    return person;
                }
            }
            return null;
        }

        int adults() {
            return (int) this.people.stream().filter(p -> !p.child).count();
        }

        int children() {
            return this.people.size() - this.adults();
        }
    }

    /** Ein Kind, das in einer Siedlung lebt, und bei wem es wohnt. */
    record Kid(UUID entity, UUID town, UUID parent, String name, boolean female) {
        static final Codec<Kid> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("entity").forGetter(Kid::entity), UUIDUtil.CODEC.fieldOf("town").forGetter(Kid::town), UUIDUtil.CODEC.fieldOf("parent").forGetter(Kid::parent),
                Codec.STRING.fieldOf("name").forGetter(Kid::name), Codec.BOOL.optionalFieldOf("female", false).forGetter(Kid::female)
        ).apply(i, Kid::new));
    }

    /** Alle, die unterwegs sind, und die Kinder, die geblieben sind (an der Oberwelt). */
    public static final class Book {
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Group.CODEC.listOf().optionalFieldOf("groups", List.of()).forGetter(b -> List.copyOf(b.groups)),
                Kid.CODEC.listOf().optionalFieldOf("kids", List.of()).forGetter(b -> List.copyOf(b.kids))
        ).apply(i, Book::new));

        final List<Group> groups = new ArrayList<>();
        final List<Kid> kids = new ArrayList<>();

        public Book() {}

        private Book(List<Group> groups, List<Kid> kids) {
            this.groups.addAll(groups);
            this.kids.addAll(kids);
        }
    }

    private static Book book(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.REFUGEES);
    }

    private static void save(ServerLevel level) {
        level.getServer().overworld().setData(ModAttachments.REFUGEES, book(level));
    }

    private static @Nullable Group group(ServerLevel level, @Nullable UUID id) {
        for (Group group : book(level).groups) {
            if (group.id.equals(id)) {
                return group;
            }
        }
        return null;
    }

    private static long now(ServerLevel level) {
        return level.getServer().overworld().getOverworldClockTime();
    }

    // =====================================================================================
    // Sie brechen auf
    // =====================================================================================

    /** Dieses Dorf brennt: Ein paar Leute machen sich auf zur nächsten Siedlung. */
    static void flee(ServerLevel level, Ruin ruin) {
        Town best = null;
        double near = FAR * FAR;
        for (Town town : Towns.of(level.getServer()).all()) {
            if (!town.hasBanner() || town.dimension() != Level.OVERWORLD || book(level).groups.stream().anyMatch(g -> g.town.equals(town.id()))) {
                continue;
            }
            double d = town.banner().distSqr(ruin.center);
            if (d < near) {
                best = town;
                near = d;
            }
        }
        if (best != null) {
            send(level, best, ruin.name, ruin.center, ruin.realm, ruin.foe, 2200L + level.getRandom().nextInt(5200));
        }
    }

    static Group send(ServerLevel level, Town town, String village, BlockPos origin, String realm, String foe, long in) {
        Group group = new Group(UUID.randomUUID(), town.id(), village, origin, realm, foe, now(level) + in);
        RandomSource random = level.getRandom();
        int adults = 2 + random.nextInt(2);
        int children = 1 + random.nextInt(2);
        for (int i = 0; i < adults + children; i++) {
            boolean female = i == 0 ? random.nextBoolean() : i == 1 ? !group.people.getFirst().female : random.nextBoolean();
            group.people.add(new Person(UUID.randomUUID(), TownNames.citizen(random, female), female, i >= adults));
        }
        book(level).groups.add(group);
        save(level);
        return group;
    }

    // =====================================================================================
    // Jede Sekunde
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level != level.getServer().overworld() || !level.tickRateManager().runsNormally() || level.getGameTime() % 20 != 7) {
            return;
        }
        Book book = book(level);
        for (Group group : List.copyOf(book.groups)) {
            Town town = Towns.of(level.getServer()).byId(group.town);
            if (town == null || !town.hasBanner()) {
                book.groups.remove(group);                                                     // (die Leute merken es und gehen)
                save(level);
                continue;
            }
            pass(level, group, town);
        }
        if (!book.kids.isEmpty() && level.getGameTime() % 40 == 7) {
            kids(level, book);
        }
    }

    private static @Nullable DisplacedEntity entity(ServerLevel level, Person person) {
        return level.getEntity(person.entity) instanceof DisplacedEntity who && who.isAlive() ? who : null;
    }

    private static void stage(ServerLevel level, Group group, Stage stage) {
        group.stage = stage;
        group.since = now(level);
        save(level);
    }

    /** Ein Platz am Banner, für jeden ein anderer. */
    private static Vec3 place(ServerLevel level, Town town, Group group, int number) {
        RandomSource random = RandomSource.create(group.id.getLeastSignificantBits() * 31L);
        double a = random.nextDouble() * Math.PI * 2.0;
        BlockPos hearth = town.banner().offset(Mth.floor(Math.cos(a) * 5.0), 0, Mth.floor(Math.sin(a) * 5.0));
        // der Sprecher steht, die anderen sitzen im Halbkreis dahinter
        double b = a + (number == 0 ? 0.0 : (number % 2 == 0 ? 1 : -1) * (0.5 + 0.35 * number));
        double r = number == 0 ? 0.0 : 1.9;
        for (int tries = 0; tries < 12; tries++) {
            Vec3 at = ground(level, hearth.getX() + 0.5 + Math.cos(b) * (r + tries * 0.4), hearth.getY(), hearth.getZ() + 0.5 + Math.sin(b) * (r + tries * 0.4));
            if (at != null) {
                return at;
            }
            b += 0.7;
        }
        return Ruins.spot(level, town.banner(), 3, 8, level.getRandom());
    }

    private static @Nullable Vec3 ground(ServerLevel level, double x, double y, double z) {
        for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) {
            BlockPos p = BlockPos.containing(x, y + dy, z);
            if (Ruins.stands(level, p)) {
                return new Vec3(x, p.getY(), z);
            }
        }
        return null;
    }

    private static void pass(ServerLevel level, Group group, Town town) {
        long now = now(level);
        switch (group.stage) {
            case SOON -> {
                long time = Math.floorMod(now, 24_000L);
                if (now >= group.since && time > 400L && time < 11_000L && home(level, town) && !TownLife.alarm(level, town) && level.isPositionEntityTicking(town.banner())) {
                    arrive(level, group, town);
                } else if (now - group.since > 6 * 24_000L) {
                    book(level).groups.remove(group);                                          // es war nie jemand zuhause
                    save(level);
                }
            }
            case ROAD -> {
                boolean all = true;
                boolean late = now - group.since > ROAD_LIMIT;
                for (int i = 0; i < group.people.size(); i++) {
                    DisplacedEntity who = entity(level, group.people.get(i));
                    if (who == null) {
                        all &= late;
                        continue;
                    }
                    if (!who.there(1.6)) {
                        all = false;
                        if (late) {
                            Vec3 at = place(level, town, group, i);
                            who.teleportTo(at.x, at.y, at.z);
                        }
                    } else if (i > 0) {
                        who.sit(true);
                    }
                }
                if (all) {
                    ask(level, group, town);
                }
            }
            case ASKING -> {
                linger(level, group, town);
                if (now - group.since > PATIENCE) {
                    for (ServerPlayer ruler : TownManager.rulers(level.getServer(), town)) {
                        Reputation.add(ruler, -1);
                    }
                    TownManager.tell(level, town, Component.translatable("refugee.kingdomsatwar.gave_up", group.village).withStyle(ChatFormatting.GRAY));
                    leave(level, group, town);
                }
            }
            case GUESTS -> {
                linger(level, group, town);
                house(level, group, town);
                if (now - group.since > GUEST && group.adults() > 0) {
                    TownManager.tell(level, town, Component.translatable("refugee.kingdomsatwar.no_bed_left", group.village).withStyle(ChatFormatting.GRAY));
                    leave(level, group, town);
                }
            }
            case LEAVING -> {
                boolean gone = true;
                boolean late = now - group.since > LEAVE_LIMIT;
                for (Person person : List.copyOf(group.people)) {
                    DisplacedEntity who = entity(level, person);
                    if (who != null && (late || who.there(2.5) || level.getNearestPlayer(who, 40.0) == null && now - group.since > 200)) {
                        who.discard();
                    } else {
                        gone &= who == null;
                    }
                }
                if (gone || late) {
                    book(level).groups.remove(group);
                    save(level);
                }
            }
        }
    }

    /** Ist jemand zuhause, der antworten kann? */
    private static boolean home(ServerLevel level, Town town) {
        for (ServerPlayer ruler : TownManager.rulers(level.getServer(), town)) {
            if (ruler.level() == level && ruler.isAlive() && Math.sqrt(ruler.blockPosition().distSqr(town.banner())) < town.radius() + 24.0) {
                return true;
            }
        }
        return false;
    }

    /** So weit (Blöcke) vom Banner tauchen sie höchstens auf (die Prüfungen nehmen weniger: Ihre Felder sind klein und ummauert). */
    public static double edge = 64.0;

    /** Sie kommen am Rand der Siedlung an, von dort, wo ihr Dorf lag. */
    static void arrive(ServerLevel level, Group group, Town town) {
        double to = Math.atan2(group.origin.getZ() - town.banner().getZ(), group.origin.getX() - town.banner().getX());
        Vec3 start = null;
        search:
        for (double off : new double[] {0.0, 0.3, -0.3, 0.7, -0.7, 1.2, -1.2, 2.0, -2.0, 3.0}) {
            for (double r = Math.min(edge, town.radius() + 6.0); r > 15.0; r -= 6.0) {
                int x = Mth.floor(town.banner().getX() + Math.cos(to + off) * r);
                int z = Mth.floor(town.banner().getZ() + Math.sin(to + off) * r);
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos p = new BlockPos(x, y, z);
                if (Math.abs(y - town.banner().getY()) < 14 && Ruins.stands(level, p) && level.isPositionEntityTicking(p)) {
                    start = Vec3.atBottomCenterOf(p);
                    break search;
                }
            }
        }
        if (start == null) {
            start = Ruins.spot(level, town.banner(), 8, 16, level.getRandom());
        }
        List<Person> fresh = new ArrayList<>();
        for (int i = 0; i < group.people.size(); i++) {
            Person person = group.people.get(i);
            Vec3 at = Ruins.spot(level, BlockPos.containing(start), 0, 3, level.getRandom());
            DisplacedEntity who = Ruins.person(level, person.child ? DisplacedEntity.Role.CHILD : DisplacedEntity.Role.REFUGEE, person.name, person.female, group.id, at);
            if (who != null) {
                who.send(place(level, town, group, i), person.child ? 0.5 : 0.44);
                fresh.add(new Person(who.getUUID(), person.name, person.female, person.child));
            }
        }
        group.people.clear();
        group.people.addAll(fresh);
        if (group.adults() == 0) {
            book(level).groups.remove(group);
            save(level);
            return;
        }
        stage(level, group, Stage.ROAD);
        TownManager.tell(level, town, Component.translatable("refugee.kingdomsatwar.coming", group.village, town.name()).withStyle(ChatFormatting.YELLOW));
        level.playSound(null, town.banner(), ModSounds.TROOP_HORN_SCOUT.get(), SoundSource.NEUTRAL, 1.2f, 0.85f);
    }

    private static void ask(ServerLevel level, Group group, Town town) {
        stage(level, group, Stage.ASKING);
        Person speaker = group.speaker();
        if (speaker == null) {
            leave(level, group, town);
            return;
        }
        if (entity(level, speaker) instanceof DisplacedEntity who) {
            who.asks(true);
            who.sit(false);
        }
        TownManager.tell(level, town, Component.translatable("refugee.kingdomsatwar.asking", speaker.name, group.village).withStyle(ChatFormatting.YELLOW));
    }

    /** Am Banner: Der Sprecher steht, die anderen sitzen bei ihren Bündeln, die Kinder halten es nicht lange aus. */
    private static void linger(ServerLevel level, Group group, Town town) {
        for (int i = 0; i < group.people.size(); i++) {
            Person person = group.people.get(i);
            DisplacedEntity who = entity(level, person);
            if (who == null) {
                continue;
            }
            boolean speaks = person == group.speaker() && group.stage == Stage.ASKING;
            if (!who.there(1.6)) {
                continue;
            }
            if (person.child && level.getRandom().nextInt(9) == 0) {
                who.cheer(false);
                who.send(level.getRandom().nextInt(3) == 0 ? place(level, town, group, i) : Ruins.spot(level, town.banner(), 2, 8, level.getRandom()), 0.62);
            } else {
                who.sit(!speaks);
            }
        }
    }

    static void leave(ServerLevel level, Group group, Town town) {
        double to = Math.atan2(group.origin.getZ() - town.banner().getZ(), group.origin.getX() - town.banner().getX());
        double r = town.radius() + 22.0;
        int x = Mth.floor(town.banner().getX() + Math.cos(to) * r);
        int z = Mth.floor(town.banner().getZ() + Math.sin(to) * r);
        int y = level.hasChunk(x >> 4, z >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : town.banner().getY();
        for (Person person : group.people) {
            DisplacedEntity who = entity(level, person);
            if (who != null) {
                who.asks(false);
                who.cheer(false);
                who.send(new Vec3(x + 0.5 + level.getRandom().nextInt(5) - 2, y, z + 0.5 + level.getRandom().nextInt(5) - 2), 0.42);
            }
        }
        stage(level, group, Stage.LEAVING);
    }

    // =====================================================================================
    // Die Antwort
    // =====================================================================================

    static boolean talk(ServerPlayer player, DisplacedEntity who) {
        ServerLevel level = player.level();
        Group group = group(level, who.group());
        if (group == null) {
            Kid kid = kid(level, who);
            if (kid != null) {
                player.sendOverlayMessage(Component.translatable("refugee.kingdomsatwar.kid." + level.getRandom().nextInt(4), kid.name).withStyle(ChatFormatting.GREEN));
            }
            return kid != null;
        }
        Town town = Towns.of(level.getServer()).byId(group.town);
        if (town == null || group.stage == Stage.ROAD || group.stage == Stage.LEAVING) {
            player.sendOverlayMessage(Component.translatable(group.stage == Stage.LEAVING ? group.fed ? "refugee.kingdomsatwar.leaving.fed" : "refugee.kingdomsatwar.leaving" : "refugee.kingdomsatwar.road",
                    who.personName()).withStyle(ChatFormatting.GRAY));
            return group.stage == Stage.ROAD;
        }
        if (!town.mayManage(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("refugee.kingdomsatwar.not_you", who.personName(), town.ownerName()).withStyle(ChatFormatting.GRAY));
            return true;
        }
        show(player, group, town);
        return true;
    }

    private static void show(ServerPlayer player, Group group, Town town) {
        Person speaker = group.speaker();
        if (speaker == null) {
            return;
        }
        ModNetwork.send(player, new RefugeeViewPayload(group.id, speaker.name, speaker.female, group.village, group.realm, group.foe, group.adults(), group.children(), town.freeBeds(),
                group.people.size() * RATION, player.hasInfiniteMaterials() ? 999 : food(player, 0), group.stage == Stage.GUESTS, Math.floorMod(group.id.hashCode(), 3),
                Ruins.where(player.blockPosition(), group.origin)));
    }

    public static void answer(ServerPlayer player, UUID id, int choice) {
        ServerLevel level = player.level();
        Group group = group(level, id);
        Town town = group == null ? null : Towns.of(level.getServer()).byId(group.town);
        Person speaker = group == null ? null : group.speaker();
        if (town == null || speaker == null || group.stage != Stage.ASKING && !(group.stage == Stage.GUESTS && choice != TAKE_IN) || !town.mayManage(player.getUUID())
                || !(entity(level, speaker) instanceof DisplacedEntity who) || who.distanceToSqr(player) > 12.0 * 12.0) {
            return;
        }
        switch (choice) {
            case TAKE_IN -> takeIn(player, group, town, who);
            case FEED -> feed(player, group, town, who);
            case SEND_AWAY -> {
                Reputation.add(player, -4);
                player.sendSystemMessage(Component.translatable("refugee.kingdomsatwar.sent_away", group.village).withStyle(ChatFormatting.GRAY));
                leave(level, group, town);
            }
            default -> { }
        }
    }

    private static void takeIn(ServerPlayer player, Group group, Town town, DisplacedEntity who) {
        ServerLevel level = player.level();
        who.asks(false);
        stage(level, group, Stage.GUESTS);
        Reputation.add(player, 4 + 2 * group.people.size());
        io.github.sirschrolli.kingdomsatwar.court.Heralds.tell(level.getServer(), player.getUUID(), "refuge", Component.literal(group.village));
        Achievements.grant(player, "kingdoms/refuge");
        level.playSound(null, who.blockPosition(), ModSounds.humanYes(who.isFeminine()), SoundSource.NEUTRAL, 1.0f, who.getVoicePitch());
        for (Person person : group.people) {
            if (entity(level, person) instanceof DisplacedEntity one) {
                level.sendParticles(ParticleTypes.HEART, one.getX(), one.getY() + one.getBbHeight() + 0.3, one.getZ(), 2, 0.3, 0.2, 0.3, 0.0);
            }
        }
        int beds = town.freeBeds();
        player.sendSystemMessage(Component.translatable("refugee.kingdomsatwar.taken_in", who.personName(), town.name()).withStyle(ChatFormatting.GREEN));
        if (beds < group.adults()) {
            player.sendSystemMessage(Component.translatable("refugee.kingdomsatwar.need_beds", group.adults() - beds).withStyle(ChatFormatting.YELLOW));
        }
        secret(player, group, who);
        house(level, group, town);
    }

    /** Aus Dank erzählen sie, was sie wissen: wo ihr Dorf liegt, und wer es angezündet hat. */
    private static void secret(ServerPlayer player, Group group, DisplacedEntity who) {
        ServerLevel level = player.level();
        if (Ruins.at(level, group.origin) != null) {
            player.sendSystemMessage(Component.translatable("refugee.kingdomsatwar.secret.village", who.personName(), group.village, Ruins.where(player.blockPosition(), group.origin)).withStyle(ChatFormatting.GRAY));
        }
        Realm foe = Realm.byId(group.foe);
        var captain = foe == null ? null : Captains.rumour(level, foe, player, level.getRandom().nextFloat() < 0.7f);
        if (captain != null) {
            player.sendSystemMessage(Component.translatable("refugee.kingdomsatwar.secret.captain", who.personName(), captain.fullName().withStyle(ChatFormatting.WHITE), captain.title()).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void feed(ServerPlayer player, Group group, Town town, DisplacedEntity who) {
        ServerLevel level = player.level();
        int need = group.people.size() * RATION;
        if (!player.hasInfiniteMaterials()) {
            if (food(player, 0) < need) {
                player.sendOverlayMessage(Component.translatable("refugee.kingdomsatwar.no_food", need).withStyle(ChatFormatting.RED));
                return;
            }
            food(player, need);
        }
        group.fed = true;
        Reputation.add(player, 5);
        Ruin ruin = Ruins.at(level, group.origin);
        boolean helps = ruin != null && ruin.stage != Ruin.Stage.REBUILT;
        if (helps) {
            ruin.hands = Math.min(4, ruin.hands + group.adults());
            Ruins.save(level);
        }
        level.playSound(null, who.blockPosition(), net.minecraft.sounds.SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        player.sendSystemMessage(Component.translatable(helps ? "refugee.kingdomsatwar.fed.home" : "refugee.kingdomsatwar.fed", who.personName(), group.village).withStyle(ChatFormatting.GREEN));
        secret(player, group, who);
        leave(level, group, town);
    }

    /** Zählt ({@code take} 0) oder nimmt so viele Stücke Essen. */
    private static int food(ServerPlayer player, int take) {
        int sum = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            var food = stack.get(DataComponents.FOOD);
            if (food == null || food.nutrition() < 3 || stack.has(DataComponents.CUSTOM_NAME)) {
                continue;
            }
            if (take > 0) {
                int count = Math.min(take - sum, stack.getCount());
                stack.shrink(count);
                sum += count;
                if (sum >= take) {
                    return sum;
                }
            } else {
                sum += stack.getCount();
            }
        }
        return sum;
    }

    /** Ist ein Bett frei, wird der Nächste Bürger; sind alle untergekommen, bleiben die Kinder bei ihnen. */
    static void house(ServerLevel level, Group group, Town town) {
        for (Person person : List.copyOf(group.people)) {
            if (person.child || town.freeBeds() <= 0) {
                continue;
            }
            DisplacedEntity who = entity(level, person);
            if (who == null) {
                continue;
            }
            Profession job = TownLife.vacancy(town, 9);
            CitizenEntity citizen = TownManager.spawnCitizen(level, town, job == null ? Profession.BUILDER : job, who.position(), person.name, person.female);
            if (citizen == null) {
                return;
            }
            who.discard();
            group.people.remove(person);
            if (group.parent == null) {
                group.parent = citizen.getUUID();
            }
            TownManager.tell(level, town, Component.translatable("refugee.kingdomsatwar.citizen", person.name, town.name(), Component.translatable(citizen.getProfession().translationKey()))
                    .withStyle(ChatFormatting.GREEN));
            save(level);
        }
        if (group.adults() == 0) {
            UUID parent = group.parent;
            for (Person child : group.people) {
                if (parent != null && entity(level, child) != null) {
                    book(level).kids.add(new Kid(child.entity, town.id(), parent, child.name, child.female));
                }
            }
            book(level).groups.remove(group);
            save(level);
        }
    }

    // =====================================================================================
    // Die Kinder
    // =====================================================================================

    private static @Nullable Kid kid(ServerLevel level, DisplacedEntity who) {
        for (Kid kid : book(level).kids) {
            if (kid.entity.equals(who.getUUID())) {
                return kid;
            }
        }
        return null;
    }

    /** Tagsüber spielen sie am Banner (fangen einander, hüpfen, sitzen herum), abends gehen sie heim. */
    private static void kids(ServerLevel level, Book book) {
        long time = Math.floorMod(now(level), 24_000L);
        boolean day = time < 12_200L;
        RandomSource random = level.getRandom();
        for (Kid kid : List.copyOf(book.kids)) {
            Town town = Towns.of(level.getServer()).byId(kid.town);
            if (town == null) {
                book.kids.remove(kid);
                save(level);
                continue;
            }
            if (!(level.getEntity(kid.entity) instanceof DisplacedEntity who) || !who.isAlive()) {
                continue;
            }
            if (!who.there(1.6) || who.plays()) {
                continue;
            }
            if (day) {
                int roll = random.nextInt(10);
                who.cheer(roll == 0);
                if (roll >= 6) {
                    Entity friend = book.kids.size() < 2 || roll < 8 ? null : level.getEntity(book.kids.get(random.nextInt(book.kids.size())).entity);
                    BlockPos around = friend != null && friend != who && friend.distanceToSqr(who) < 40.0 * 40.0 ? friend.blockPosition() : town.banner();
                    who.send(Ruins.spot(level, around, friend == null ? 3 : 1, friend == null ? 13 : 3, random), 0.62);
                } else if (roll > 2) {
                    who.sit(roll == 3);
                }
            } else {
                Town.Resident parent = town.resident(kid.parent);
                BlockPos bed = parent == null ? null : parent.bed().orElse(null);
                who.cheer(false);
                if (bed != null && who.blockPosition().distSqr(bed) > 9.0) {
                    who.send(Ruins.spot(level, bed, 1, 2, random), 0.5);
                } else {
                    who.sit(true);
                }
            }
        }
    }

    static boolean knows(ServerLevel level, DisplacedEntity who) {
        return (who.role() == DisplacedEntity.Role.REFUGEE || who.role() == DisplacedEntity.Role.CHILD) && (group(level, who.group()) != null || kid(level, who) != null);
    }

    // =====================================================================================
    // Auf Befehl, für Prüfungen und Vorführungen
    // =====================================================================================

    /** Flüchtlinge kommen sofort zu dieser Siedlung. */
    public static boolean force(ServerLevel level, Town town) {
        if (!town.hasBanner() || town.dimension() != Level.OVERWORLD) {
            return false;
        }
        Ruin ruin = Ruins.all(level).stream().filter(r -> r.stage != Ruin.Stage.REBUILT).findFirst().orElse(null);
        Group group = ruin != null ? send(level, town, ruin.name, ruin.center, ruin.realm, ruin.foe, 0L)
                : send(level, town, "Erlenbach", town.banner().offset(900, 0, -700), Realm.DORNFELS.id(), Realm.EISENMARK.id(), 0L);
        arrive(level, group, town);
        return true;
    }

    public static void reset(ServerLevel level) {
        book(level).groups.clear();
        book(level).kids.clear();
        save(level);
    }

    /** Wie weit die erste Gruppe ist ({@code null}: keine unterwegs). */
    public static @Nullable Stage first(ServerLevel level) {
        return book(level).groups.isEmpty() ? null : book(level).groups.getFirst().stage;
    }

    /** Wo die Leute der ersten Gruppe gerade sind (für Fehlermeldungen der Prüfungen). */
    public static String describe(ServerLevel level) {
        if (book(level).groups.isEmpty()) {
            return "keine Gruppe";
        }
        StringBuilder out = new StringBuilder();
        for (Person person : book(level).groups.getFirst().people) {
            DisplacedEntity who = entity(level, person);
            out.append(person.child ? "Kind " : "Erwachsener ").append(who == null ? "fort" : who.way() == null ? "ohne Ziel" : Math.round(who.way().distanceTo(who.position()) * 10.0) / 10.0 + " vor dem Ziel "
                    + BlockPos.containing(who.way()).toShortString() + " bei " + who.blockPosition().toShortString() + (who.getNavigation().isDone() ? " (steht)" : "")).append("; ");
        }
        return out.toString();
    }

    /** Der Sprecher der ersten Gruppe. */
    public static @Nullable DisplacedEntity speaker(ServerLevel level) {
        Person person = book(level).groups.isEmpty() ? null : book(level).groups.getFirst().speaker();
        return person == null ? null : entity(level, person);
    }

    public static int kids(ServerLevel level) {
        return book(level).kids.size();
    }

    static @Nullable UUID firstId(ServerLevel level) {
        return book(level).groups.isEmpty() ? null : book(level).groups.getFirst().id;
    }

    /** Ein Spieler in der Nähe des Sprechers der ersten Gruppe antwortet. */
    public static void answerFirst(ServerPlayer player, int choice) {
        UUID id = firstId(player.level());
        if (id != null) {
            answer(player, id, choice);
        }
    }
}
