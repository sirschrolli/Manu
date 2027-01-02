package io.github.sirschrolli.kingdomsatwar.war.holding;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.network.HoldingViewPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.siege.WallCollapse;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Dynasty;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastle;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Eroberte Burgen verwalten (seit 2.0, Teil 10): Der neue Herr setzt einen Statthalter ein, legt die Steuern fest und stellt Burgmannen auf. Jeden Morgen wird abgerechnet: Was das Land
 * einbringt, kommt in die Burgkasse, Lohn und Sold gehen davon ab, und die Stimmung im Land steigt oder fällt. Gärt es zu lange, erheben sich die Leute ({@link Uprisings}).
 *
 * <p>Ohne Statthalter kommt der Tribut wie eh und je in die Schatztruhe ({@link RealmWar#payTribute}), aber die Leute werden von Tag zu Tag unzufriedener.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Holdings {
    /** So zufrieden sind die Leute nach der Eroberung. */
    public static final int START_MOOD = 45;
    /** Darunter gärt es. */
    public static final int UNREST = Reign.UNREST;
    /** Ohne Statthalter sinkt die Stimmung jeden Tag so viel. */
    public static final int LORDLESS = -2;
    public static final int MAX_GUARDS = 8;
    public static final int KNIGHT_GUARDS = 12;
    /** Was ein mittleres Reich bei gerechten Steuern am Tag einbringt (Bronze). */
    private static final float LAND = 15.0f;
    private static final int FEAST_COST = 27;
    private static final int FEAST_MOOD = 12;
    private static final int FEAST_EVERY = 3;
    private static final int LOAVES = 16;
    private static final int BREAD_MOOD = 6;
    /** So viele Blöcke der Mauer kosten eine Bronzemünze. */
    private static final int STONES = 12;
    /** So viele Blöcke bessert ein Baumeister jeden Tag umsonst aus. */
    private static final int MENDS = 220;
    private static final int MAX_CATCH_UP = 7;

    // Was der Spieler im Burgfenster tut
    public static final int VIEW = 0;
    public static final int APPOINT = 1;
    public static final int DISMISS = 2;
    public static final int TAX = 3;
    public static final int TAKE = 4;
    public static final int GUARDS = 5;
    public static final int FEAST = 6;
    public static final int BREAD = 7;
    public static final int MEND = 8;
    public static final int YIELD = 9;

    private Holdings() {}

    // =====================================================================================
    // Was gespeichert wird
    // =====================================================================================

    public static final class Book {
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Holding.CODEC.listOf().optionalFieldOf("holdings", List.of()).forGetter(b -> b.holdings)
        ).apply(i, Book::new));

        final List<Holding> holdings = new ArrayList<>();

        public Book() {}

        private Book(List<Holding> holdings) {
            this.holdings.addAll(holdings);
        }
    }

    static Book book(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.HOLDINGS);
    }

    static void save(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        overworld.setData(ModAttachments.HOLDINGS, overworld.getData(ModAttachments.HOLDINGS));
    }

    static long day(ServerLevel level) {
        return PlayerRealms.day(level.getServer());
    }

    public static List<Holding> all(ServerLevel level) {
        return List.copyOf(book(level).holdings);
    }

    /** Wie es um diese Burg steht ({@code null}: Sie gehört keinem Spieler). */
    public static @Nullable Holding of(ServerLevel level, Realm realm) {
        for (Holding holding : book(level).holdings) {
            if (holding.realm.equals(realm)) {
                return holding;
            }
        }
        return null;
    }

    /** Die Burgen dieses Spielers und seiner Gruppe. */
    public static List<Holding> by(ServerLevel level, UUID player) {
        return book(level).holdings.stream().filter(holding -> may(holding, player)).toList();
    }

    /** Darf dieser Spieler hier bestimmen? */
    public static boolean may(Holding holding, UUID player) {
        return holding.owner.equals(player) || Groups.together(holding.owner, player);
    }

    /** Zieht hier ein Statthalter die Steuern ein? Dann kommen die Münzen in die Burgkasse und nicht in die Schatztruhe. */
    public static boolean governed(ServerLevel level, Realm realm) {
        Holding holding = of(level, realm);
        return holding != null && holding.steward != null;
    }

    /** Ist hier gerade Aufstand? */
    public static boolean revolt(ServerLevel level, Realm realm) {
        Holding holding = of(level, realm);
        return holding != null && holding.risen;
    }

    // =====================================================================================
    // Erobern und verlieren
    // =====================================================================================

    /** Ein Spieler hat die Burg erobert (oder sie gehört ihm schon aus einer älteren Fassung der Welt). */
    public static Holding take(ServerLevel level, Realm realm, UUID owner) {
        Holding holding = of(level, realm);
        if (holding == null) {
            holding = new Holding(realm, owner);
            holding.since = day(level);
            holding.day = holding.since;
            holding.note(holding.since, "taken", "", 0);
            book(level).holdings.add(holding);
        }
        holding.owner = owner;
        save(level);
        return holding;
    }

    /** Die Burg gehört keinem Spieler mehr: Statthalter und Burgmannen ziehen ab. */
    static void drop(ServerLevel level, Holding holding) {
        Uprisings.clear(level, holding);
        vacate(level, holding);
        for (UUID id : List.copyOf(holding.men)) {
            if (level.getEntity(id) instanceof SoldierEntity man) {
                puff(level, man);
                man.discard();
            }
        }
        book(level).holdings.remove(holding);
        RealmState.of(level).revolt(holding.realm, false);
        save(level);
    }

    public static void reset(ServerLevel level) {
        for (Holding holding : all(level)) {
            drop(level, holding);
        }
        Uprisings.clearBars();
    }

    /** Der Statthalter verlässt die Burg (der alte Herrscher geht im Zorn). */
    private static void vacate(ServerLevel level, Holding holding) {
        Entity body = holding.body == null ? null : level.getEntity(holding.body);
        if (body instanceof RealmLordEntity lord) {
            if (lord.fate() == RealmLordEntity.SERVES) {
                lord.dismissed();
            }
        } else if (body != null) {
            puff(level, body);
            body.discard();
        }
        holding.body = null;
    }

    static void puff(ServerLevel level, Entity entity) {
        level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 1.0, entity.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
    }

    // =====================================================================================
    // Zahlen
    // =====================================================================================

    /** Was das Land am Tag einbringt (Bronze); im Aufstand und ohne Statthalter nichts. */
    public static int income(Holding holding) {
        if (holding.steward == null || holding.risen) {
            return 0;
        }
        double share = holding.tax.perHead() / 2.0;
        return (int) Math.round(LAND * holding.realm.tributeScale() * share * holding.steward.kind().yield() * (0.7 + holding.mood * 0.006));
    }

    /** Lohn des Statthalters und Sold der Burgmannen am Tag. */
    public static int costs(Holding holding) {
        int wage = holding.steward == null ? 0 : holding.steward.kind().wage();
        int men = holding.guards;
        if (holding.steward != null) {
            men = switch (holding.steward.kind()) {
                case KNIGHT -> (men + 1) / 2;
                case LORD -> Math.max(0, men - 4);                                           // (vier davon sind seine alten Gefolgsleute)
                default -> men;
            };
        }
        return wage + men;
    }

    public static int capacity(Holding holding) {
        return Math.max(81, 7 * income(holding));
    }

    public static int maxGuards(Holding holding) {
        return holding.steward != null && holding.steward.kind() == StewardKind.KNIGHT ? KNIGHT_GUARDS : MAX_GUARDS;
    }

    /** Wie sich die Stimmung jeden Tag ändert. */
    public static int trend(Holding holding) {
        int out = holding.tax.mood() + (holding.steward == null ? LORDLESS : holding.steward.kind().mood());
        return holding.guards > 6 ? out - 1 : out;                                           // (zu viele Spieße im Land machen Angst)
    }

    /** Wie wahrscheinlich morgen früh ein Aufstand losbricht (Prozent). */
    public static int danger(Holding holding) {
        if (holding.risen || holding.mood >= UNREST) {
            return 0;
        }
        int out = 8 + (UNREST - holding.mood) * 4 - holding.men.size() * 3 - (holding.steward != null && holding.steward.kind() == StewardKind.KNIGHT ? 15 : 0);
        return Mth.clamp(out, 2, 100);
    }

    static int mendPrice(ServerLevel level, Holding holding) {
        int broken = WallCollapse.damage(level, holding.realm);
        return broken == 0 ? 0 : Math.max(3, (broken + STONES - 1) / STONES);
    }

    // =====================================================================================
    // Wer sich bewirbt
    // =====================================================================================

    /** Wer sich für diese Aufgabe meldet; nach jedem Wechsel sind es andere. */
    static Holding.Steward candidate(Holding holding, StewardKind kind) {
        RandomSource random = RandomSource.create(holding.realm.id().hashCode() * 31L + kind.ordinal() * 7919L + holding.term * 104_729L);
        random.nextInt();
        boolean female = random.nextInt(5) < 2;
        return new Holding.Steward(kind, kind == StewardKind.LORD ? "" : TownNames.citizen(random, female), kind != StewardKind.LORD && female);
    }

    /** Dient der alte Herrscher, wenn man ihn ruft? Nur wenn er begnadigt wurde oder gefangen ist. */
    static boolean lordWaits(ServerLevel level, Holding holding) {
        RealmState.Fate fate = RealmState.of(level).throne(holding.realm).fate;
        return fate == RealmState.Fate.PARDONED || fate == RealmState.Fate.CAPTIVE;
    }

    static List<Holding.Steward> candidates(ServerLevel level, Holding holding) {
        List<Holding.Steward> out = new ArrayList<>();
        for (StewardKind kind : StewardKind.values()) {
            if (kind != StewardKind.LORD || lordWaits(level, holding)) {
                out.add(candidate(holding, kind));
            }
        }
        return out;
    }

    /** „Kauffrau Hedwig“, oder der Name des alten Herrschers. */
    static Component name(ServerLevel level, Holding holding, Holding.Steward steward) {
        return steward.kind() == StewardKind.LORD ? RealmState.of(level).ruler(holding.realm)
                : Component.translatable("steward.kingdomsatwar." + steward.kind().id() + (steward.female() ? ".female" : ".male"), steward.name());
    }

    // =====================================================================================
    // Jede Sekunde
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20 != 11 || !level.tickRateManager().runsNormally()
                || level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) {
            return;                                                                          // (in den Spieltests läuft die Uhr von Hand: HoldingTestAccess)
        }
        if (level.getGameTime() % 100 == 11) {
            claim(level);
        }
        if (book(level).holdings.isEmpty()) {
            return;
        }
        for (Holding holding : all(level)) {
            second(level, holding);
        }
        if (level.getGameTime() % 100 == 11) {
            save(level);
        }
    }

    /** Burgen, die schon vor dieser Fassung erobert waren, und solche, die ihrem Herrn nicht mehr gehören. */
    private static void claim(ServerLevel level) {
        RealmState state = RealmState.of(level);
        for (Realm realm : state.known()) {
            UUID owner = state.conqueror(realm);
            Holding holding = of(level, realm);
            if (owner != null && holding == null) {
                take(level, realm, owner);
            } else if (owner == null && holding != null) {
                drop(level, holding);
            } else if (owner != null && !owner.equals(holding.owner)) {
                take(level, realm, owner);
            }
        }
    }

    static void second(ServerLevel level, Holding holding) {
        long day = day(level);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(holding.owner);
        if (owner != null && (holding.told & 1) == 0 && holding.steward == null && owner.tickCount > 400) {
            holding.told |= 1;
            owner.sendSystemMessage(Component.translatable("holding.kingdomsatwar.vacant", holding.realm.shortName()).withStyle(ChatFormatting.YELLOW));
            owner.sendSystemMessage(Component.translatable("holding.kingdomsatwar.vacant.hint").withStyle(ChatFormatting.GRAY));
        }
        if (holding.day == Long.MIN_VALUE || holding.day > day) {
            holding.day = day;
        }
        if (day > holding.day) {
            newDay(level, holding, day);
        }
        if (!book(level).holdings.contains(holding)) {
            return;
        }
        RealmState.of(level).revolt(holding.realm, holding.risen);
        if (level.getGameTime() % 40 < 20) {
            people(level, holding);
        }
        if (holding.risen) {
            Uprisings.second(level, holding, owner);
        }
    }

    /** Der Morgen: Steuern, Lohn und Sold, die Stimmung – und vielleicht ein Aufstand. */
    static void newDay(ServerLevel level, Holding holding, long day) {
        int days = (int) Math.min(MAX_CATCH_UP, day - holding.day);
        holding.day = day;
        if (holding.risen) {
            return;
        }
        for (int i = 0; i < days; i++) {
            int purse = holding.coffers + income(holding) - costs(holding);
            if (purse < 0) {
                // kein Sold: Die Hälfte der Burgmannen geht
                int gone = (holding.guards + 1) / 2;
                holding.guards -= gone;
                purse = 0;
                if (gone > 0) {
                    holding.note(day, "unpaid", "", gone);
                    tell(level, holding, Component.translatable("holding.kingdomsatwar.unpaid", holding.realm.shortName(), gone).withStyle(ChatFormatting.RED));
                }
            }
            holding.coffers = Math.min(Math.max(holding.coffers, capacity(holding)), purse);
            holding.mood(holding.mood + trend(holding));
        }
        if (holding.steward != null && holding.steward.kind() == StewardKind.BUILDER) {
            int laid = WallCollapse.mend(level, holding.realm, MENDS * days);
            if (laid > 0) {
                holding.note(day, "mended", holding.steward.name(), laid);
            }
        }
        RandomSource random = level.getRandom();
        boolean home = level.getServer().getPlayerList().getPlayer(holding.owner) != null;
        if (!home) {
            return;                                                                          // (solange der Herr nicht im Spiel ist, erhebt sich niemand)
        }
        if (holding.plot > 0L && day >= holding.plot && holding.steward != null && holding.steward.kind() == StewardKind.LORD) {
            Uprisings.rise(level, holding, true);
        } else if (random.nextInt(100) < danger(holding)) {
            Uprisings.rise(level, holding, false);
        } else if (holding.mood < UNREST) {
            tell(level, holding, Component.translatable("holding.kingdomsatwar.unrest", holding.realm.shortName()).withStyle(ChatFormatting.GOLD));
        } else if (holding.plot > 0L && day >= holding.plot - 1L) {
            tell(level, holding, Component.translatable("holding.kingdomsatwar.whisper", RealmState.of(level).ruler(holding.realm), holding.realm.shortName()).withStyle(ChatFormatting.GRAY));
        }
    }

    // =====================================================================================
    // Die Leute in der Burg
    // =====================================================================================

    /** Wo der Statthalter steht: neben dem Thron, wo früher der Gesandte stand. */
    static BlockPos seat(RealmCastlePiece piece) {
        return piece.world(piece.plan().envoy());
    }

    static @Nullable RealmCastlePiece castle(ServerLevel level, Holding holding) {
        RealmCastlePiece piece = RealmWar.castle(level, holding.realm);
        return piece != null && level.isPositionEntityTicking(piece.center()) && level.isPositionEntityTicking(seat(piece)) ? piece : null;
    }

    /** Ist die Burg geladen, steht der Statthalter neben dem Thron, und auf den Posten stehen die Burgmannen. */
    private static void people(ServerLevel level, Holding holding) {
        RealmCastlePiece piece = castle(level, holding);
        if (piece == null) {
            return;
        }
        holding.men.removeIf(id -> level.getEntity(id) instanceof SoldierEntity man && !man.isAlive());
        if (holding.steward != null && (holding.body == null || level.getEntity(holding.body) == null)) {
            settle(level, holding, piece);
        }
        if (!holding.risen && level.getGameTime() % 200 < 40) {
            muster(level, holding, piece);
        }
    }

    /** Der Statthalter kommt an. */
    static void settle(ServerLevel level, Holding holding, RealmCastlePiece piece) {
        Holding.Steward steward = holding.steward;
        BlockPos at = free(level, seat(piece));
        if (steward == null || at == null) {
            return;
        }
        // (er war nur gerade nicht geladen)
        for (Entity old : level.getEntities((Entity) null, AABB.of(piece.getBoundingBox()).inflate(8.0), e -> e instanceof StewardEntity s && holding.realm.equals(s.realm())
                || e instanceof RealmLordEntity lord && lord.fate() == RealmLordEntity.SERVES && holding.realm.equals(lord.realm()))) {
            boolean right = steward.kind() == StewardKind.LORD ? old instanceof RealmLordEntity : old instanceof StewardEntity s && s.isSteward(steward);
            if (right) {
                holding.body = old.getUUID();
                return;
            }
            old.discard();
        }
        if (steward.kind() == StewardKind.LORD) {
            RealmLordEntity lord = Dynasty.servant(level, holding.realm, at, piece.center());
            holding.body = lord == null ? null : lord.getUUID();
            return;
        }
        StewardEntity body = Envoys.STEWARD.get().create(level, EntitySpawnReason.EVENT);
        if (body == null) {
            return;
        }
        body.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, piece.southYaw(), 0.0f);
        body.serve(holding.realm, steward, at);
        level.addFreshEntity(body);
        puff(level, body);
        holding.body = body.getUUID();
        save(level);
    }

    /** Fehlende Burgmannen treten an – je einer auf einen Posten; wer zu viel ist, geht. */
    static int muster(ServerLevel level, Holding holding, RealmCastlePiece piece) {
        while (holding.men.size() > holding.guards) {
            UUID id = holding.men.removeLast();
            if (level.getEntity(id) instanceof SoldierEntity man) {
                puff(level, man);
                man.discard();
            }
        }
        int missing = holding.guards - holding.men.size();
        if (missing <= 0) {
            return 0;
        }
        List<BlockPos> taken = new ArrayList<>();
        for (UUID id : holding.men) {
            if (level.getEntity(id) instanceof SoldierEntity man && man.getPost() != null) {
                taken.add(man.getPost());
            }
        }
        List<RealmCastle.Post> posts = posts(holding, piece);
        int added = 0;
        for (RealmCastle.Post post : posts) {
            if (added >= missing) {
                break;
            }
            BlockPos pos = piece.world(new BlockPos(post.x(), post.y(), post.z()));
            if (taken.contains(pos) || !level.isLoaded(pos) || !VillagerGoals.standable(level, pos)) {
                continue;
            }
            SoldierEntity man = ModEntities.SOLDIERS.get(type(post.role(), added)).get().create(level, EntitySpawnReason.EVENT);
            if (man == null) {
                continue;
            }
            man.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360.0f, 0.0f);
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
            man.keep(holding.realm, holding.owner, pos);
            level.addFreshEntity(man);
            puff(level, man);
            holding.men.add(man.getUUID());
            taken.add(pos);
            added++;
        }
        if (added > 0) {
            save(level);
        }
        return added;
    }

    /** Die Posten der alten Besatzung, gut über die Burg verteilt: erst jeder dritte, dann die dazwischen. */
    private static List<RealmCastle.Post> posts(Holding holding, RealmCastlePiece piece) {
        List<RealmCastle.Post> all = piece.plan().garrison(holding.realm).stream().filter(post -> !post.role().equals("lord")).toList();
        List<RealmCastle.Post> out = new ArrayList<>();
        for (int start = 0; start < 3; start++) {
            for (int i = start; i < all.size(); i += 3) {
                out.add(all.get(i));
            }
        }
        return out;
    }

    private static SoldierType type(String role, int number) {
        return switch (role) {
            case "archer", "longbowman" -> SoldierType.ARCHER;
            case "crossbowman", "pavisier", "firepot" -> SoldierType.CROSSBOWMAN;
            case "captain", "guard" -> SoldierType.MAN_AT_ARMS;
            case "knight", "lancer" -> SoldierType.SHIELDBEARER;
            default -> number % 2 == 0 ? SoldierType.SPEARMAN : SoldierType.SWORDSMAN;
        };
    }

    /** Ein Burgmann ist gefallen: Ein neuer kommt erst am nächsten Morgen, und er will Handgeld. */
    public static void guardFell(ServerLevel level, SoldierEntity man) {
        for (Holding holding : book(level).holdings) {
            if (holding.men.remove(man.getUUID())) {
                holding.guards = Math.max(0, holding.guards - 1);
                holding.note(day(level), "fallen", man.getName().getString(), 0);
                save(level);
            }
        }
    }

    /** Der Platz eines Postens selbst, auch wenn dort ein Teppich liegt; ist er verbaut, der nächste freie. */
    static BlockPos spot(ServerLevel level, BlockPos pos) {
        boolean open = level.getBlockState(pos).getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y) < 0.2
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
        BlockPos near = open ? null : free(level, pos);
        return near == null ? pos : near;
    }

    static @Nullable BlockPos free(ServerLevel level, BlockPos pos) {
        for (int r = 0; r <= 2; r++) {
            for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -1, -r), pos.offset(r, 1, r))) {
                if (VillagerGoals.standable(level, p)) {
                    return p.immutable();
                }
            }
        }
        return null;
    }

    // =====================================================================================
    // Was der Herr befiehlt
    // =====================================================================================

    /** Öffnet das Burgfenster (am Statthalter, am Banner hinter dem Thron, auf der Karte der Reiche). */
    public static boolean open(ServerPlayer player, Realm realm) {
        ServerLevel level = player.level().getServer().overworld();
        Holding holding = of(level, realm);
        if (holding == null && RealmState.of(level).conqueror(realm) instanceof UUID owner) {
            holding = take(level, realm, owner);
        }
        if (holding == null || !may(holding, player.getUUID())) {
            return false;
        }
        ModNetwork.send(player, view(level, holding, player));
        return true;
    }

    private static boolean near(ServerLevel level, Holding holding, ServerPlayer player) {
        BlockPos center = RealmState.of(level).castle(holding.realm);
        return player.level() == level && center != null && player.distanceToSqr(Vec3.atCenterOf(center)) < 96.0 * 96.0;
    }

    static HoldingViewPayload view(ServerLevel level, Holding holding, ServerPlayer player) {
        long day = day(level);
        List<HoldingViewPayload.Candidate> candidates = new ArrayList<>();
        if (holding.steward == null && !holding.risen) {
            for (Holding.Steward one : candidates(level, holding)) {
                candidates.add(new HoldingViewPayload.Candidate(one.kind().ordinal(), one.female(), name(level, holding, one)));
            }
        }
        List<Component> notes = new ArrayList<>();
        for (Holding.Note note : holding.notes.reversed()) {
            notes.add(Component.translatable("holding.kingdomsatwar.note", note.day(), Component.translatable("holding.kingdomsatwar.note." + note.key(), note.who(), note.count())));
        }
        RulerHead head = RealmState.of(level).head(holding.realm);
        int broken = WallCollapse.damage(level, holding.realm);
        return new HoldingViewPayload(holding.realm.id(), holding.steward == null ? -1 : holding.steward.kind().ordinal(), holding.steward != null && holding.steward.female(),
                holding.risen && holding.led ? RealmState.of(level).ruler(holding.realm) : holding.steward == null ? Component.empty() : name(level, holding, holding.steward), head.reign(), holding.mood, trend(holding), danger(holding), holding.tax.ordinal(), holding.coffers, income(holding),
                costs(holding), holding.guards, holding.men.size(), maxGuards(holding), near(level, holding, player), broken, mendPrice(level, holding),
                holding.feast == Long.MIN_VALUE ? 0 : (int) Math.max(0L, holding.feast + FEAST_EVERY - day), holding.bread == day, holding.risen, holding.standing, holding.strength,
                holding.left, holding.price, holding.out, holding.led, candidates, notes);
    }

    /** Ein Befehl aus dem Burgfenster ({@link #APPOINT} …). */
    public static void order(ServerPlayer player, Realm realm, int order, int value) {
        ServerLevel level = player.level().getServer().overworld();
        Holding holding = of(level, realm);
        if (holding == null || !may(holding, player.getUUID())) {
            return;
        }
        if (order != VIEW) {
            Component answer = holding.risen && order != YIELD ? Component.translatable("holding.kingdomsatwar.order.revolt").withStyle(ChatFormatting.RED) : obey(level, holding, player, order, value);
            if (answer != null) {
                player.sendOverlayMessage(answer);
            }
            save(level);
        }
        if (book(level).holdings.contains(holding)) {
            ModNetwork.send(player, view(level, holding, player));
        }
    }

    static @Nullable Component obey(ServerLevel level, Holding holding, ServerPlayer player, int order, int value) {
        long day = day(level);
        switch (order) {
            case APPOINT -> {
                StewardKind kind = StewardKind.byNumber(value);
                if (holding.steward != null || kind == StewardKind.LORD && !lordWaits(level, holding)) {
                    return null;
                }
                holding.steward = candidate(holding, kind);
                holding.body = null;
                holding.plot = 0L;
                if (kind == StewardKind.LORD) {
                    RealmState state = RealmState.of(level);
                    boolean breaks = Dynasty.serve(level, holding.realm, level.getRandom());
                    holding.plot = breaks ? day + 4L + level.getRandom().nextInt(4) : 0L;
                    state.save(level);
                }
                Component name = name(level, holding, holding.steward);
                holding.note(day, "appointed", name.getString(), 0);
                Achievements.grant(player, "kingdoms/steward");
                tell(level, holding, Component.translatable("holding.kingdomsatwar.appointed", name, holding.realm.shortName()).withStyle(ChatFormatting.GOLD));
                player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 1.0f, 0.9f);
                RealmCastlePiece piece = castle(level, holding);
                if (piece != null) {
                    settle(level, holding, piece);
                }
                return null;
            }
            case DISMISS -> {
                if (holding.steward == null) {
                    return null;
                }
                Component name = name(level, holding, holding.steward);
                boolean lord = holding.steward.kind() == StewardKind.LORD;
                vacate(level, holding);
                if (lord) {
                    Dynasty.scorned(level, holding.realm, holding.owner);                    // (er vergisst es nicht)
                }
                holding.steward = null;
                holding.plot = 0L;
                holding.term++;
                holding.guards = Math.min(holding.guards, MAX_GUARDS);
                holding.mood(holding.mood - 3);
                holding.note(day, "dismissed", name.getString(), 0);
                return Component.translatable("holding.kingdomsatwar.dismissed", name);
            }
            case TAX -> {
                holding.tax = ReignState.Tax.values()[Mth.clamp(value, 0, ReignState.Tax.values().length - 1)];
                return Component.translatable("reign.kingdomsatwar.tax.set", Component.translatable("reign.kingdomsatwar.tax." + holding.tax.id()));
            }
            case TAKE -> {
                if (!near(level, holding, player)) {
                    return Component.translatable("holding.kingdomsatwar.order.far").withStyle(ChatFormatting.RED);
                }
                if (holding.coffers <= 0) {
                    return Component.translatable("holding.kingdomsatwar.order.empty").withStyle(ChatFormatting.RED);
                }
                int amount = holding.coffers;
                holding.coffers = 0;
                Coins.give(player, amount);
                player.playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.8f, 1.3f);
                return Component.translatable("holding.kingdomsatwar.order.taken", Coins.format(amount)).withStyle(ChatFormatting.GOLD);
            }
            case GUARDS -> {
                int wanted = Mth.clamp(value, 0, maxGuards(holding));
                int more = wanted - holding.guards;
                if (holding.steward == null && more > 0) {
                    return Component.translatable("holding.kingdomsatwar.order.nobody").withStyle(ChatFormatting.RED);
                }
                int earnest = Math.max(0, more) * 9;                                         // Handgeld: 1 Silber je Mann
                if (earnest > 0 && !pay(holding, player, earnest)) {
                    return Component.translatable("holding.kingdomsatwar.order.poor", Coins.format(earnest)).withStyle(ChatFormatting.RED);
                }
                holding.guards = wanted;
                RealmCastlePiece piece = castle(level, holding);
                if (piece != null) {
                    muster(level, holding, piece);
                }
                return Component.translatable("holding.kingdomsatwar.order.guards", wanted);
            }
            case FEAST -> {
                if (holding.feast != Long.MIN_VALUE && day < holding.feast + FEAST_EVERY) {
                    return null;
                }
                if (!pay(holding, player, FEAST_COST)) {
                    return Component.translatable("holding.kingdomsatwar.order.poor", Coins.format(FEAST_COST)).withStyle(ChatFormatting.RED);
                }
                holding.feast = day;
                holding.mood(holding.mood + FEAST_MOOD);
                holding.note(day, "feast", "", FEAST_MOOD);
                cheer(level, holding);
                return Component.translatable("holding.kingdomsatwar.order.feast", FEAST_MOOD).withStyle(ChatFormatting.GREEN);
            }
            case BREAD -> {
                if (holding.bread == day) {
                    return null;
                }
                if (!near(level, holding, player)) {
                    return Component.translatable("holding.kingdomsatwar.order.far").withStyle(ChatFormatting.RED);
                }
                if (!loaves(player, false)) {
                    return Component.translatable("holding.kingdomsatwar.order.bread.none", LOAVES).withStyle(ChatFormatting.RED);
                }
                loaves(player, true);
                holding.bread = day;
                holding.mood(holding.mood + BREAD_MOOD);
                holding.note(day, "bread", "", BREAD_MOOD);
                return Component.translatable("holding.kingdomsatwar.order.bread", BREAD_MOOD).withStyle(ChatFormatting.GREEN);
            }
            case MEND -> {
                int price = mendPrice(level, holding);
                if (price == 0) {
                    return null;
                }
                if (castle(level, holding) == null) {
                    return Component.translatable("holding.kingdomsatwar.order.far").withStyle(ChatFormatting.RED);
                }
                if (!pay(holding, player, price)) {
                    return Component.translatable("holding.kingdomsatwar.order.poor", Coins.format(price)).withStyle(ChatFormatting.RED);
                }
                int laid = WallCollapse.mend(level, holding.realm, Integer.MAX_VALUE);
                holding.mood(holding.mood + 2);
                holding.note(day, "mended", "", laid);
                return Component.translatable("holding.kingdomsatwar.order.mend", laid).withStyle(ChatFormatting.GREEN);
            }
            case YIELD -> {
                return Uprisings.yield(level, holding, player);
            }
            default -> {
                return null;
            }
        }
    }

    /** Bezahlt wird aus der Burgkasse, der Rest aus dem eigenen Beutel. */
    static boolean pay(Holding holding, ServerPlayer player, int price) {
        int chest = Math.min(holding.coffers, price);
        int rest = price - chest;
        if (rest > 0 && !Coins.pay(player, rest)) {
            return false;
        }
        holding.coffers -= chest;
        return true;
    }

    /** Hat er genug Brot dabei ({@code take}: und gibt es her)? */
    private static boolean loaves(ServerPlayer player, boolean take) {
        int missing = LOAVES;
        for (int slot = 0; slot < player.getInventory().getContainerSize() && missing > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.BREAD)) {
                int part = Math.min(missing, stack.getCount());
                missing -= part;
                if (take) {
                    stack.shrink(part);
                }
            }
        }
        return missing <= 0;
    }

    private static void cheer(ServerLevel level, Holding holding) {
        RealmCastlePiece piece = castle(level, holding);
        if (piece == null) {
            return;
        }
        for (UUID id : holding.men) {
            if (level.getEntity(id) instanceof SoldierEntity man) {
                man.cheer();
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, man.getX(), man.getY() + 2.1, man.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
            }
        }
        level.playSound(null, seat(piece), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0f, 1.1f);
    }

    // =====================================================================================
    // Nachrichten
    // =====================================================================================

    /** An den Herrn und seine Gruppe. */
    static void tell(ServerLevel level, Holding holding, Component message) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (may(holding, player.getUUID())) {
                player.sendSystemMessage(message);
            }
        }
    }

    /** Die eigenen Burgen zum Anklicken ({@code /kaw burg}). */
    public static Component list(ServerPlayer player) {
        ServerLevel level = player.level().getServer().overworld();
        claim(level);
        List<Holding> own = by(level, player.getUUID());
        if (own.isEmpty()) {
            return Component.translatable("holding.kingdomsatwar.none").withStyle(ChatFormatting.GRAY);
        }
        MutableComponent out = Component.translatable("holding.kingdomsatwar.list").withStyle(ChatFormatting.GOLD);
        for (Holding holding : own) {
            Component state = Component.translatable(holding.risen ? "holding.kingdomsatwar.list.revolt" : holding.steward == null ? "holding.kingdomsatwar.list.vacant" : "holding.kingdomsatwar.list.mood", holding.mood);
            out.append("\n").append(Component.literal(" › ").append(holding.realm.displayName()).append(" ").append(state)
                    .withStyle(style -> style.withColor(holding.risen ? ChatFormatting.RED : ChatFormatting.WHITE)
                            .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/kaw burg " + holding.realm.id()))
                            .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.translatable("holding.kingdomsatwar.list.open")))));
        }
        return out;
    }

    /** Die Richtung, in die jemand neben dem Thron blickt (für Vorführungen). */
    static Direction south(RealmCastlePiece piece) {
        return piece.rotation().rotate(Direction.SOUTH);
    }

    static int size(Holding holding) {
        return Diplomacy.size(holding.realm);
    }
}
