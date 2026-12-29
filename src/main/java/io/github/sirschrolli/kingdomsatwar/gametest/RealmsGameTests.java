package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmNames;
import io.github.sirschrolli.kingdomsatwar.war.RealmRaids;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.war.WarCouncil;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastle;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zu den vielen Reichen (3.0): Die kleineren Reiche folgen aus ihrer Kennung (immer gleich, Wappen nach der Farbregel, Stärke und
 * Schwäche nie gegensätzlich), Bergfried und Burg stehen vollständig mit Besatzung, Reichsbanner und Truhen, ein kleines Reich lässt
 * sich erobern und zahlt weniger Tribut, und Stärken und Schwächen wirken (Lebenskraft, Besatzung, Heerhaufen, Tribut).
 */
final class RealmsGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NAMES =
            ModGameTests.TEST_FUNCTIONS.register("realms_names", () -> RealmsGameTests::names);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KEEP =
            ModGameTests.TEST_FUNCTIONS.register("realms_keep", () -> helper -> seat(helper, Realm.Seat.KEEP, 3600, -3600, 4));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BURG =
            ModGameTests.TEST_FUNCTIONS.register("realms_burg", () -> helper -> seat(helper, Realm.Seat.CASTLE, -3600, -3600, 4));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FORTRESS =
            ModGameTests.TEST_FUNCTIONS.register("realms_fortress", () -> helper -> seat(helper, Realm.Seat.FORTRESS, -3600, 3600, 2));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DESIGNS =
            ModGameTests.TEST_FUNCTIONS.register("realms_designs", () -> RealmsGameTests::designs);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONQUEST =
            ModGameTests.TEST_FUNCTIONS.register("realms_conquest", () -> RealmsGameTests::conquest);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRAITS =
            ModGameTests.TEST_FUNCTIONS.register("realms_traits", () -> RealmsGameTests::traits);

    private RealmsGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(NAMES, KEEP, BURG, FORTRESS, DESIGNS, CONQUEST, TRAITS)) {
            boolean big = test == KEEP || test == BURG || test == FORTRESS || test == CONQUEST;
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, big ? 1200 : 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein kleineres Reich mit diesem Sitz, das {@code wanted} erfüllt (aus einer festen Reihe von Kennungen). */
    static Realm pick(Realm.Seat seat, Predicate<Realm> wanted) {
        for (long s = 1; s < 20_000; s++) {
            Realm realm = Realm.lesser(900 + (int) (s % 7), -900 - (int) (s % 5), s * 0x9E3779B1L);
            if (realm.seat() == seat && wanted.test(realm)) {
                return realm;
            }
        }
        throw new IllegalStateException("kein Reich mit Sitz " + seat);
    }

    private static boolean metal(DyeColor color) {
        return color == DyeColor.YELLOW || color == DyeColor.WHITE;
    }

    /**
     * Die kleineren Reiche: Jede Kennung ergibt immer dasselbe Reich (auch über {@link Realm#byId}), der Sitz ist meist Bergfried oder
     * Burg, ein Drittel wird von Frauen regiert, das Wappen hält die Farbregel, Stärke und Schwäche heben sich nie auf, die Ortsnamen
     * sind nie die der großen Reiche, alle Wappenzeichen gibt es als Bannermuster, und jedes Klima kennt mehrere Bauweisen.
     */
    private static void names(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        int[] seats = new int[Realm.Seat.values().length];
        int female = 0;
        int n = 3000;
        Set<String> places = new HashSet<>();
        var patterns = level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        for (int i = 0; i < n; i++) {
            Realm realm = Realm.lesser(i % 61 - 30, i / 61 - 25, 0x5DEECE66DL * (i + 1));
            if (Realm.byId(new String(realm.id().toCharArray())) != realm) {
                problems.add("byId liefert ein anderes Reich für " + realm.id());
            }
            if (realm.great() || realm.ordinal() != -1 || realm.seat() == Realm.Seat.STRONGHOLD) {
                problems.add(realm.id() + " gilt als großes Reich");
            }
            seats[realm.seat().ordinal()]++;
            if (realm.femaleRuler()) {
                female++;
            }
            if (!realm.strength().strength() || realm.weakness().strength()) {
                problems.add(realm.id() + ": Stärke " + realm.strength() + ", Schwäche " + realm.weakness());
            }
            if (realm.has(Realm.Trait.RICH) && realm.has(Realm.Trait.POOR) || realm.has(Realm.Trait.MARKSMEN) && realm.has(Realm.Trait.POOR_AIM)
                    || (realm.has(Realm.Trait.HOST) || realm.has(Realm.Trait.STALWART)) && realm.has(Realm.Trait.UNDERMANNED)) {
                problems.add(realm.id() + ": Stärke und Schwäche heben sich auf");
            }
            BannerPatternLayers heraldry = realm.heraldry(patterns);
            if (heraldry.layers().isEmpty() || metal(realm.field()) == metal(heraldry.layers().getFirst().color())) {
                problems.add(realm.id() + ": Wappen gegen die Farbregel (" + realm.field() + ")");
            }
            String place = realm.shortName().getString();
            places.add(place);
            if (place.length() < 5 || List.of("eisenmark", "rabenstein", "dornfels", "silberau").contains(place.toLowerCase(java.util.Locale.ROOT))) {
                problems.add(realm.id() + ": Ortsname " + place);
            }
            if (problems.size() > 8) {
                break;
            }
        }
        if (seats[Realm.Seat.KEEP.ordinal()] < n * 0.3 || seats[Realm.Seat.CASTLE.ordinal()] < n * 0.3
                || seats[Realm.Seat.FORTRESS.ordinal()] < n * 0.1 || seats[Realm.Seat.FORTRESS.ordinal()] > n * 0.3) {
            problems.add("Sitze: " + java.util.Arrays.toString(seats));
        }
        if (places.size() < 400) {
            problems.add("nur " + places.size() + " verschiedene Ortsnamen");
        }
        if (female < n * 0.25 || female > n * 0.42) {
            problems.add(female + " von " + n + " Reichen von Frauen regiert");
        }
        for (String charge : RealmNames.CHARGES) {
            if (patterns.get(RealmNames.charge(charge)).isEmpty()) {
                problems.add("Wappenzeichen " + charge + " fehlt als Bannermuster");
            }
        }
        // eine Kennung ergibt immer dasselbe Reich
        Realm a = Realm.lesser(12, -5, 0xA3F9L);
        Realm b = Realm.lesser(12, -5, 0xA3F9L);
        if (a != b || !a.id().equals("r_12_-5_a3f9") || a.seat() != b.seat() || a.field() != b.field()) {
            problems.add("dieselbe Kennung, verschiedene Reiche: " + a.id() + " / " + b.id());
        }
        // jedes Klima kennt mehrere Bauweisen, die großen Reiche bauen immer gleich
        for (CastleStyle.Climate climate : CastleStyle.Climate.values()) {
            Set<CastleStyle> styles = new HashSet<>();
            for (int i = 0; i < 400; i++) {
                styles.add(CastleStyle.of(Realm.lesser(i, 3, i * 7919L + 1), climate));
            }
            if (styles.size() < 3) {
                problems.add("Klima " + climate + ": nur " + styles.size() + " Bauweisen");
            }
            if (CastleStyle.of(Realm.SILBERAU, climate) != CastleStyle.SILBERAU) {
                problems.add("Silberau baut im Klima " + climate + " anders");
            }
        }
        helper.assertTrue(problems.isEmpty(), "Reiche: " + problems);
        helper.succeed();
    }

    /**
     * Bergfried bzw. Burg eines kleineren Reichs: Jeder Posten hat festen Boden und Kopffreiheit, die Besatzung steht vollständig auf
     * ihren Posten (mit Herrscher), hinter dem Thron hängt das dreibahnige Reichsbanner im Wappen des Reichs, alle Banner tragen es, und
     * es gibt Vorräte, Waffenkammer und die (karge) Schatztruhe.
     */
    private static void seat(GameTestHelper helper, Realm.Seat seat, int dx, int dz, int count) {
        List<String> problems = new ArrayList<>();
        Rotation[] rotations = Rotation.values();
        for (int i = 0; i < count; i++) {
            int n = i;
            Realm realm = pick(seat, r -> !r.has(Realm.Trait.UNDERMANNED) && !r.has(Realm.Trait.HUNGRY) && r.seed() % count == n % count);
            List<String> found = castle(helper, realm, rotations[i % rotations.length], dx + i * 160, dz);
            if (!found.isEmpty()) {
                problems.add(realm.id() + " (" + CastlePlan.of(realm) + "): " + found);
            }
        }
        helper.assertTrue(problems.isEmpty(), seat + ": " + problems);
        helper.succeed();
    }

    /** Eine Burg bauen und prüfen; gibt die Mängel zurück. */
    private static List<String> castle(GameTestHelper helper, Realm realm, Rotation rotation, int dx, int dz) {
        ServerLevel level = helper.getLevel();
        RealmCastlePiece piece = WarGameTests.buildCastle(helper, realm, rotation, dx, dz);
        CastlePlan plan = piece.plan();
        BoundingBox box = piece.getBoundingBox();
        List<String> problems = new ArrayList<>();
        if (plan != CastlePlan.of(realm)) {
            problems.add("falscher Bauplan");
        }
        for (RealmCastle.Post post : plan.posts()) {
            BlockPos feet = piece.world(new BlockPos(post.x(), post.y(), post.z()));
            BlockState below = level.getBlockState(feet.below());
            if (level.getBlockState(feet).getCollisionShape(level, feet).max(Direction.Axis.Y) > 0.2
                    || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
                problems.add(post.role() + " bei " + post.x() + "/" + post.y() + "/" + post.z() + " steckt in " + level.getBlockState(feet));
            } else if (below.getCollisionShape(level, feet.below()).isEmpty() && !below.is(Blocks.LADDER)) {
                problems.add(post.role() + " bei " + post.x() + "/" + post.y() + "/" + post.z() + " schwebt über " + below);
            }
        }
        // der Rat der Herrscher (seit 2.0): Jeder Gast steht frei auf dem Boden der Halle, auch in den kurzen Hallen der Bergfriede
        BlockPos throne = piece.world(plan.throne());
        for (int allies = 2; allies <= 3; allies++) {
            for (int i = 1; i < allies; i++) {
                Vec3 at = WarCouncil.place(level, piece, i, allies);
                AABB body = new AABB(at.x - 0.3, at.y + 0.05, at.z - 0.3, at.x + 0.3, at.y + 1.9, at.z + 0.3);
                if (at.y > throne.getY() + 0.6 || at.y < throne.getY() - 3.0 || !level.noCollision(body) || level.noCollision(body.move(0.0, -0.3, 0.0))) {
                    problems.add("Gast " + i + " von " + allies + " im Rat steht schlecht: " + at.subtract(Vec3.atBottomCenterOf(throne)));
                }
            }
        }
        List<RealmWarriorEntity> warriors = level.getEntitiesOfClass(RealmWarriorEntity.class, AABB.of(box));
        if (warriors.size() != plan.garrison(realm).size()) {
            problems.add(warriors.size() + " Krieger statt " + plan.garrison(realm).size());
        }
        if (warriors.stream().filter(w -> w.role() == WarriorRole.LORD).count() != 1) {
            problems.add("nicht genau ein Herrscher");
        }
        if (warriors.stream().anyMatch(w -> w.realm() != realm)) {
            problems.add("Krieger eines fremden Reichs");
        }
        // das Reichsbanner: drei Bahnen an der Wand hinter dem Thron, im Wappen des Reichs
        BannerPatternLayers heraldry = realm.heraldry(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
        for (int x = -1; x <= 1; x++) {
            BlockPos pos = piece.world(plan.standard().offset(x, 1, 0));
            if (!(level.getBlockState(pos).getBlock() instanceof WallBannerBlock)
                    || !(level.getBlockEntity(pos) instanceof BannerBlockEntity banner) || !banner.getPatterns().equals(heraldry)
                    || banner.getBaseColor() != realm.field()) {
                problems.add("Bahn " + x + " des Reichsbanners fehlt oder trägt ein fremdes Wappen: " + level.getBlockState(pos));
            }
            if (!RealmWar.isStandard(piece, pos)) {
                problems.add("Bahn " + x + " gilt nicht als Reichsbanner");
            }
        }
        int chests = 0;
        int banners = 0;
        int painted = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var entity = level.getBlockEntity(pos);
            if (entity instanceof ChestBlockEntity) {
                chests++;
            } else if (entity instanceof BannerBlockEntity banner) {
                banners++;
                if (banner.getPatterns().equals(heraldry)) {
                    painted++;
                }
            }
        }
        if (chests < 3) {
            problems.add("nur " + chests + " Truhen");
        }
        if (banners < 6 || painted != banners) {
            problems.add(banners + " Banner, davon " + painted + " im Wappen des Reichs");
        }
        if (!(level.getBlockEntity(piece.world(plan.treasury())) instanceof ChestBlockEntity treasury)
                || treasury.getLootTable() == null || !treasury.getLootTable().equals(ModLootTables.REALM_LESSER_TREASURY)) {
            problems.add("keine karge Schatztruhe bei " + plan.treasury());
        }
        problems.addAll(envoy(level, piece, realm));
        for (RealmWarriorEntity warrior : warriors) {
            warrior.discard();
        }
        return problems;
    }

    /** Seit 3.0.2: genau ein Gesandter des Reichs, frei stehend im Thronsaal neben dem Herrscher (danach entfernt). */
    static List<String> envoy(ServerLevel level, RealmCastlePiece piece, Realm realm) {
        List<String> problems = new ArrayList<>();
        List<io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity> envoys = level.getEntitiesOfClass(
                io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity.class, AABB.of(piece.getBoundingBox()));
        if (envoys.size() != 1 || envoys.getFirst().realm() != realm) {
            problems.add(envoys.size() + " Gesandte");
        } else {
            BlockPos feet = piece.world(piece.plan().envoy());
            BlockState below = level.getBlockState(feet.below());
            if (level.getBlockState(feet).getCollisionShape(level, feet).max(Direction.Axis.Y) > 0.2
                    || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
                problems.add("der Gesandte steckt in " + level.getBlockState(feet));
            } else if (below.getCollisionShape(level, feet.below()).isEmpty()) {
                problems.add("der Gesandte schwebt über " + below);
            }
            if (!envoys.getFirst().blockPosition().equals(feet)) {
                problems.add("der Gesandte steht bei " + envoys.getFirst().blockPosition() + " statt " + feet);
            }
        }
        envoys.forEach(net.minecraft.world.entity.Entity::discard);
        return problems;
    }

    /**
     * Die Entwürfe: Keine zwei Burgen gleichen sich (Größe, Türme, Dächer, Tor und Bergfried verschieden genug), jede hat ihre Besatzung
     * (Herrscher im Thronsaal, Ritter, Schützen, Wachen), der Bergfried steht ganz im Hof und nicht in den Ecktürmen, die Gebäude
     * überlappen sich nicht, und kein Posten liegt außerhalb der Mauern.
     */
    private static void designs(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (Realm.Seat seat : new Realm.Seat[] {Realm.Seat.KEEP, Realm.Seat.CASTLE, Realm.Seat.FORTRESS}) {
            Set<String> looks = new HashSet<>();
            Set<Integer> sizes = new HashSet<>();
            int n = 0;
            int roomless = 0;
            for (long s = 1; s < 20_000 && n < 120; s++) {
                Realm realm = Realm.lesser(700 + (int) (s % 11), 700 - (int) (s % 13), s * 0x2545F491L);
                if (realm.seat() != seat) {
                    continue;
                }
                n++;
                CastlePlan plan = CastlePlan.of(realm);
                String text = plan.toString();
                int rooms = Integer.parseInt(text.replaceAll(".*, (\\d+) Gebäude.*", "$1"));
                if (rooms < (seat == Realm.Seat.KEEP ? 2 : seat == Realm.Seat.CASTLE ? 3 : 4)) {
                    roomless++;
                }
                looks.add(text.replaceAll(", \\d+ Gebäude, \\d+ Posten", ""));
                sizes.add(plan.platform());
                List<RealmCastle.Post> posts = plan.posts();
                long lords = posts.stream().filter(p -> p.role().equals("lord")).count();
                long knights = posts.stream().filter(p -> p.role().equals("knight")).count();
                int expected = seat == Realm.Seat.KEEP ? 6 : seat == Realm.Seat.CASTLE ? 14 : 22;
                if (lords != 1 || knights < 1 || posts.size() < expected) {
                    problems.add(realm.id() + ": " + posts.size() + " Posten, " + lords + " Herrscher, " + knights + " Ritter – " + text);
                }
                BlockPos throne = plan.throne();
                for (RealmCastle.Post post : posts) {
                    if (Math.abs(post.x()) > plan.platform() || Math.abs(post.z()) > plan.platform() + 4) {
                        problems.add(realm.id() + ": Posten " + post + " außerhalb – " + text);
                    }
                }
                if (Math.abs(throne.getX()) > plan.platform() || throne.getZ() > 0) {
                    problems.add(realm.id() + ": Thron bei " + throne + " – " + text);
                }
                if (problems.size() > 6) {
                    break;
                }
            }
            if (roomless > n / 5) {
                problems.add(seat + ": " + roomless + " von " + n + " Burgen mit zu wenig Gebäuden im Hof");
            }
            if (looks.size() < n * 0.6 || sizes.size() < 4) {
                problems.add(seat + ": nur " + looks.size() + " verschiedene von " + n + " Burgen, " + sizes.size() + " Größen");
            }
        }
        helper.assertTrue(problems.isEmpty(), "Entwürfe: " + problems);
        helper.succeed();
    }

    /**
     * Ein kleines Reich erobern: Solange der Herrscher lebt, geht es nicht; ist die Besatzung fort, greift der Spieler das
     * Reichsbanner und hat das Reich erobert – alle Banner tragen sein Wappen, und nach drei Tagen liegt Tribut in der Schatztruhe,
     * weniger als bei einer Stammburg.
     */
    private static void conquest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm realm = pick(Realm.Seat.KEEP, r -> !r.has(Realm.Trait.RICH) && !r.has(Realm.Trait.POOR));
        RealmState state = RealmState.of(level);
        state.reset(realm);
        state.save(level);
        RealmCastlePiece piece = WarGameTests.buildCastle(helper, realm, Rotation.CLOCKWISE_180, 3600, 3600);
        AABB area = AABB.of(piece.getBoundingBox());
        List<String> problems = new ArrayList<>();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            BlockPos standard = piece.world(piece.plan().standard());
            player.snapTo(standard.getX() + 0.5, standard.getY() - 2, standard.getZ() + 0.5, 0.0f, 0.0f);
            if (RealmWar.obstacle(level, player.getUUID(), piece) == null) {
                problems.add("Eroberung möglich, obwohl der Herrscher lebt");
            }
            for (RealmWarriorEntity warrior : level.getEntitiesOfClass(RealmWarriorEntity.class, area)) {
                warrior.discard();
            }
            boolean seized = RealmWar.seize(level, player, piece, standard, false);
            boolean conquered = player.getUUID().equals(RealmState.of(level).conqueror(realm));
            if (!seized || !conquered) {
                problems.add("Eroberung: gegriffen " + seized + ", erobert " + conquered);
            }
            int banners = 0;
            int ours = 0;
            BoundingBox box = piece.getBoundingBox();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
                    banners++;
                    if (banner.getBaseColor() == DyeColor.BLUE && banner.getPatterns().layers().size() == 2) {
                        ours++;
                    }
                }
            }
            if (banners < 6 || ours != banners) {
                problems.add(banners + " Banner, davon " + ours + " im Wappen des Spielers");
            }
            // Tribut: drei Tage – ein Bergfried zahlt zwei Fünftel einer Stammburg
            state = RealmState.of(level);
            state.setLastTribute(realm, level.getGameTime() - 3 * 24000L - 10);
            state.save(level);
            int days = RealmWar.payTribute(level, piece);
            int coins = 0;
            if (level.getBlockEntity(piece.world(piece.plan().treasury())) instanceof ChestBlockEntity chest) {
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    if (chest.getItem(i).is(ModItems.BRONZE_COIN.get())) {
                        coins += chest.getItem(i).getCount();
                    }
                }
            }
            // (die Truhe kann schon Münzen aus der Beute enthalten: höchstens elf)
            if (days != 3 || coins < 9 || coins > 3 * 7 + 11) {
                problems.add("Tribut: " + days + " Tage, " + coins + " Bronzemünzen");
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
            state = RealmState.of(level);
            state.reset(realm);
            state.save(level);
        }
        helper.assertTrue(problems.isEmpty(), "Eroberung von " + realm.id() + ": " + problems);
        helper.succeed();
    }

    /**
     * Stärken und Schwächen: Wehrhafte Krieger halten ein Viertel mehr aus (auch nach dem Wechsel des Reichs richtig), schwach besetzte
     * Burgen lassen Posten leer (nie den des Herrschers), große Heere schicken größere, kleine Reiche kleinere Heerhaufen, mit Reiterei
     * reiten schon beim ersten Mal Ritter mit, und der Tribut richtet sich nach Sitz und Reichtum.
     */
    private static void traits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        Realm stalwart = pick(Realm.Seat.CASTLE, r -> r.has(Realm.Trait.STALWART));
        Realm plain = pick(Realm.Seat.CASTLE, r -> !r.has(Realm.Trait.STALWART));
        RealmWarriorEntity footman = ModEntities.REALM_WARRIORS.get(WarriorRole.FOOTMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        helper.assertTrue(footman != null, "kein Fußknecht");
        double base = footman.getAttributeBaseValue(Attributes.MAX_HEALTH);
        footman.setRealm(stalwart);
        double tough = footman.getMaxHealth();
        float health = footman.getHealth();
        footman.setRealm(plain);
        double normal = footman.getMaxHealth();
        footman.discard();
        if (Math.abs(tough - base * 1.25) > 0.01 || Math.abs(health - tough) > 0.01 || Math.abs(normal - base) > 0.01) {
            problems.add("Lebenskraft: wehrhaft " + tough + " (" + health + "), sonst " + normal + ", Grundwert " + base);
        }
        // schwach besetzt
        Realm undermanned = pick(Realm.Seat.CASTLE, r -> r.has(Realm.Trait.UNDERMANNED));
        CastlePlan plan = CastlePlan.of(undermanned);
        List<RealmCastle.Post> garrison = plan.garrison(undermanned);
        if (garrison.size() >= plan.posts().size() || garrison.stream().noneMatch(p -> p.role().equals("lord"))
                || CastlePlan.of(plain).garrison(plain).size() != CastlePlan.of(plain).posts().size()) {
            problems.add("Besatzung: schwach besetzt " + garrison.size() + " von " + plan.posts().size());
        }
        // Heerhaufen
        Realm host = pick(Realm.Seat.CASTLE, r -> r.has(Realm.Trait.HOST));
        Realm keep = pick(Realm.Seat.KEEP, r -> !r.has(Realm.Trait.HOST));
        Realm cavalry = pick(Realm.Seat.CASTLE, r -> r.has(Realm.Trait.CAVALRY));
        RandomSource random = RandomSource.create(17);
        int large = RealmRaids.band(host, 3, 1, random).size();
        int normalBand = RealmRaids.band(null, 3, 1, random).size();
        int small = RealmRaids.band(keep, 3, 1, random).size();
        if (!(large > normalBand && normalBand > small)) {
            problems.add("Heerhaufen: großes Heer " + large + ", gewöhnlich " + normalBand + ", Bergfried " + small);
        }
        boolean knights = false;
        for (int i = 0; i < 20 && !knights; i++) {
            knights = RealmRaids.band(cavalry, 1, 2, random).contains(WarriorRole.KNIGHT);
        }
        if (!knights) {
            problems.add("Reiterei: keine Ritter beim ersten Heerhaufen");
        }
        // Tribut nach Sitz und Reichtum, Zielgenauigkeit, Nachschub, Heerhaufen
        Realm poorKeep = pick(Realm.Seat.KEEP, r -> r.has(Realm.Trait.POOR));
        if (Math.abs(poorKeep.tributeScale() - 0.2) > 1e-6 || Math.abs(Realm.DORNFELS.tributeScale() - 1.5) > 1e-6
                || Math.abs(Realm.EISENMARK.tributeScale() - 1.0) > 1e-6) {
            problems.add("Tribut: armer Bergfried " + poorKeep.tributeScale() + ", Dornfels " + Realm.DORNFELS.tributeScale());
        }
        if (Realm.SILBERAU.aimFactor() >= 1.0f || pick(Realm.Seat.KEEP, r -> r.has(Realm.Trait.POOR_AIM)).aimFactor() <= 1.0f) {
            problems.add("Zielgenauigkeit: gute Schützen " + Realm.SILBERAU.aimFactor());
        }
        if (Realm.EISENMARK.reinforcementFactor() <= 1.0 || Realm.SILBERAU.raidIntervalFactor() <= 1.0) {
            problems.add("Träge/zerstritten wirkt nicht");
        }
        helper.assertTrue(problems.isEmpty(), "Stärken und Schwächen: " + problems);
        helper.succeed();
    }
}
