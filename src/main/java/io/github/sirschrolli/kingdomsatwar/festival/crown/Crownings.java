package io.github.sirschrolli.kingdomsatwar.festival.crown;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Coronation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.honour.Triumph;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Große Krönung (seit 2.0): Im Thronsaal bekommt der König seine Krone ({@link Rite}), dann zieht er unter einem Himmel aus Samt durch die Stadt ({@link Retinue}, das Volk am Straßenrand
 * bringt {@link Triumph}), an seinem Banner wird gefeiert ({@link CrownFeastEntity}), und wenn es dunkel ist, steigt das große Feuerwerk ({@link SkyShowEntity}). Wer schon vor 2.0 gekrönt
 * wurde, holt die Feier einmal nach; danach gibt es jedes Jahr eine zum Jahrestag.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Crownings {
    /** Nach so vielen Tagen feiert man wieder. */
    public static final int YEAR = 32;
    /** Ab und bis wann das Feuerwerk steigen darf (Tageszeit). */
    public static final long DUSK = 12_900L;
    /** Von da an bleiben an diesem Abend alle auf und kommen zum Banner. */
    private static final long EVENING = 11_350L;
    private static final long LATE = 17_600L;
    /** So viele Tage wartet das Feuerwerk, wenn der König abends nicht da ist. */
    private static final int WAITS = 3;
    /** Was der Page trägt: das Kissen mit und ohne Krone. */
    public static final String CUSHION = "kissen_krone";
    public static final String EMPTY_CUSHION = "kissen";
    private static final int ENVOYS = 6;
    /** So viele Ticks vergehen zwischen der Ankündigung des Feuerwerks und dem ersten Ton. */
    public static final int LEAD = 130;

    private Crownings() {}

    // =====================================================================================
    // Was bleibt
    // =====================================================================================

    /** Wann zuletzt gefeiert wurde, und ob das Feuerwerk noch aussteht. */
    private record Entry(long day, boolean owed) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("day").forGetter(Entry::day),
                Codec.BOOL.optionalFieldOf("owed", false).forGetter(Entry::owed)
        ).apply(i, Entry::new));
    }

    /** An der Oberwelt: wer wann gekrönt wurde. */
    public static final class Book {
        public static final Codec<Book> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC).xmap(Book::new, b -> Map.copyOf(b.entries));
        private final Map<UUID, Entry> entries = new HashMap<>();

        public Book() {}

        private Book(Map<UUID, Entry> entries) {
            this.entries.putAll(entries);
        }
    }

    private static Book book(MinecraftServer server) {
        return server.overworld().getData(Crowning.CROWNINGS);
    }

    private static void note(MinecraftServer server, UUID king, boolean owed) {
        book(server).entries.put(king, new Entry(PlayerRealms.day(server), owed));
        server.overworld().setData(Crowning.CROWNINGS, book(server));
    }

    /** In wie vielen Tagen er wieder feiern darf (0: jetzt). */
    public static long wait(MinecraftServer server, UUID king) {
        Entry entry = book(server).entries.get(king);
        return entry == null ? 0L : Math.max(0L, entry.day + YEAR - PlayerRealms.day(server));
    }

    /** Wurde er schon einmal groß gekrönt? */
    public static boolean celebrated(MinecraftServer server, UUID king) {
        return book(server).entries.containsKey(king);
    }

    // =====================================================================================
    // Die Feier
    // =====================================================================================

    private enum Stage {RITE, WALK, LEAVES}

    /** Eine Krönung, die gerade läuft (nicht gespeichert: Gekrönt ist er, sobald die Krone sitzt). */
    static final class Feast {
        final UUID king;
        final UUID town;
        final Hall hall;
        final List<RevellerEntity> cast = new ArrayList<>();
        private final Rite rite;
        private @Nullable Retinue retinue;
        private Stage stage = Stage.RITE;
        private int t;

        private Feast(ServerLevel level, ServerPlayer king, Town town, Hall hall) {
            this.king = king.getUUID();
            this.town = town.id();
            this.hall = hall;
            this.rite = new Rite(level, king, town, this);
        }
    }

    private static final Map<UUID, Feast> RUNNING = new HashMap<>();

    /** Der Gesandte eines Reichs. */
    public record Envoy(Realm realm, String name, boolean female) {}

    /** Wird er gerade gekrönt (er sitzt dabei auf seinem Thron)? */
    public static boolean sits(UUID king) {
        Feast feast = RUNNING.get(king);
        return feast != null && feast.stage == Stage.RITE;
    }

    /** Ist seine Krönung im Gang (auch der Umzug)? */
    public static boolean running(UUID king) {
        return RUNNING.containsKey(king);
    }

    public static boolean knows(Entity who) {
        for (Feast feast : RUNNING.values()) {
            if (who instanceof RevellerEntity && feast.cast.contains(who) || feast.retinue != null && feast.retinue.knows(who)) {
                return true;
            }
        }
        return false;
    }

    /** Ein Gast wird angesprochen: Er sagt etwas zum großen Tag. */
    public static boolean talk(ServerPlayer player, RevellerEntity who) {
        for (Feast feast : RUNNING.values()) {
            if (feast.cast.contains(who)) {
                String kind = switch (who.trade()) {
                    case "royal_guard" -> "guard";
                    case "page" -> "page";
                    case "crier" -> "herald";
                    case "bearer" -> "bearer";
                    case "peasant", "reveller" -> "folk";
                    default -> "noble";
                };
                player.sendOverlayMessage(Component.translatable("crown.kingdomsatwar.talk." + kind, who.personName()).withStyle(ChatFormatting.GOLD));
                return true;
            }
        }
        return false;
    }

    /** Er sitzt auf seinem Thron, und alles ist bereit. */
    public static void begin(ServerPlayer king, Town town, BlockPos throne) {
        ServerLevel level = king.level();
        BlockState state = level.getBlockState(throne);
        if (RUNNING.containsKey(king.getUUID()) || !state.hasProperty(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING)) {
            return;
        }
        Court.rest(king);
        Hall hall = Hall.measure(level, throne, state.getValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING));
        RUNNING.put(king.getUUID(), new Feast(level, king, town, hall));
        king.sendSystemMessage(Component.translatable("message.kingdomsatwar.crown.begins").withStyle(ChatFormatting.GOLD));
        KingdomsAtWar.LOGGER.info("[Krönung] {} in {}: Saal {} Blöcke lang, Boden auf {}", king.getName().getString(), town.name(), hall.length(), hall.floor());
    }

    /** Wer schon König ist, feiert noch einmal: wenn es nie groß gefeiert wurde, oder zum Jahrestag. Die Antwort sagt, was fehlt ({@code null}: Es geht los). */
    public static @Nullable Component again(ServerPlayer king, boolean force) {
        MinecraftServer server = king.level().getServer();
        Town town = Towns.of(server).byOwner(king.getUUID());
        if (town == null || !town.crowned() && !force) {
            return Component.translatable("crown.kingdomsatwar.again.not_crowned");
        }
        if (RUNNING.containsKey(king.getUUID())) {
            return Component.translatable("crown.kingdomsatwar.again.running");
        }
        long wait = wait(server, king.getUUID());
        if (wait > 0L && !force) {
            return Component.translatable("crown.kingdomsatwar.again.wait", wait);
        }
        if (!(king.getVehicle() instanceof SeatEntity seat) || !king.level().getBlockState(seat.blockPosition()).is(ModBlocks.THRONE.get())) {
            return Component.translatable("crown.kingdomsatwar.again.sit");
        }
        begin(king, town, seat.blockPosition());
        return null;
    }

    /** Er ist schon König und setzt sich auf seinen Thron: Wenn eine Feier aussteht, lädt ihn seine Stadt dazu ein. */
    public static void invite(ServerPlayer king) {
        MinecraftServer server = king.level().getServer();
        if (wait(server, king.getUUID()) > 0L || RUNNING.containsKey(king.getUUID())) {
            return;
        }
        king.sendSystemMessage(Component.translatable(celebrated(server, king.getUUID()) ? "crown.kingdomsatwar.invite.year" : "crown.kingdomsatwar.invite").withStyle(ChatFormatting.GOLD).append(" ").append(
                Component.translatable("crown.kingdomsatwar.invite.click").withStyle(style -> style.withColor(ChatFormatting.GREEN).withUnderlined(true)
                        .withClickEvent(new ClickEvent.RunCommand("/kaw kroenung")).withHoverEvent(new HoverEvent.ShowText(Component.translatable("crown.kingdomsatwar.invite.tip"))))));
    }

    /** Einer, der zur Krönung gehört. */
    static @Nullable RevellerEntity person(ServerLevel level, Feast feast, String trade, boolean female, String name, Vec3 at, float yaw) {
        RevellerEntity who = Fairground.REVELLER.get().create(level, EntitySpawnReason.EVENT);
        if (who == null) {
            return null;
        }
        who.become(trade, name, female, feast.king);
        who.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        who.setYBodyRot(yaw);
        who.setYHeadRot(yaw);
        feast.cast.add(who);
        level.addFreshEntity(who);
        return who;
    }

    /** Gesandte aller Reiche, die nicht mit ihm im Krieg liegen und die noch niemand erobert hat. */
    static List<Envoy> envoys(ServerLevel level, UUID king) {
        ServerLevel home = level.getServer().overworld();
        RealmState state = RealmState.of(home);
        List<Envoy> out = new ArrayList<>();
        for (Realm realm : state.known()) {
            Diplomacy.Standing standing = Diplomacy.standing(home, realm, king);
            if (out.size() < ENVOYS && !state.isConquered(realm) && standing != Diplomacy.Standing.WAR) {
                // (dasselbe Reich schickt immer denselben)
                RandomSource fixed = RandomSource.create(realm.id().hashCode() * 31L + 7L);
                boolean female = fixed.nextInt(5) < 2;
                out.add(new Envoy(realm, TownNames.citizen(fixed, female), female));
            }
        }
        return out;
    }

    /** Was der Herold sagt: sechs Zeilen ({@link Rite#LINES}), eine davon über das, was dieser König schon getan hat. */
    static List<Component> speech(ServerPlayer king, Town town) {
        MinecraftServer server = king.level().getServer();
        String sex = town.queen() ? ".female" : "";
        long castles = RealmState.of(server.overworld()).known().stream().filter(realm -> king.getUUID().equals(RealmState.of(server.overworld()).conqueror(realm))).count();
        int houses = Nobles.heads(server, king.getUUID()).size();
        Component epithet = Court.epithet(server, king.getUUID());
        Component deed = castles > 1 ? Component.translatable("crown.kingdomsatwar.line.castles" + sex, castles)
                : castles == 1 ? Component.translatable("crown.kingdomsatwar.line.castle" + sex)
                : houses > 0 ? Component.translatable(houses == 1 ? "crown.kingdomsatwar.line.house" + sex : "crown.kingdomsatwar.line.houses" + sex, houses)
                : !epithet.getString().isEmpty() ? Component.translatable("crown.kingdomsatwar.line.called" + sex, epithet)
                : Component.translatable("crown.kingdomsatwar.line.town" + sex, town.residents().size());
        return List.of(Component.translatable("crown.kingdomsatwar.line.1", Component.literal(town.name())), Component.translatable("crown.kingdomsatwar.line.2" + sex, king.getName()), deed,
                Component.translatable("crown.kingdomsatwar.line.4"), Component.translatable("crown.kingdomsatwar.line.5"), Component.translatable("crown.kingdomsatwar.line.6" + sex, king.getName()));
    }

    /** Die Krone sitzt. */
    static void crowned(ServerPlayer king, Town town, BlockPos throne) {
        king.setData(Crowning.BARE, false);
        boolean first = !town.crowned();
        if (first) {
            Coronation.crown(king, town, throne);
        } else {
            Component title = Component.translatable("crown.kingdomsatwar.title" + (town.queen() ? ".female" : ""), king.getName()).withStyle(ChatFormatting.GOLD);
            for (ServerPlayer player : king.level().players()) {
                if (player.distanceToSqr(king) < 96.0 * 96.0) {
                    title(player, title, Component.translatable("crown.kingdomsatwar.subtitle", Component.literal(town.name())).withStyle(ChatFormatting.YELLOW));
                }
            }
            king.level().playSound(null, throne, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
        note(king.level().getServer(), king.getUUID(), true);
        Achievements.grant(king, "kingdoms/great_coronation");
    }

    private static void title(ServerPlayer player, Component title, Component sub) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(14, 90, 26));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
        player.connection.send(new ClientboundSetSubtitleTextPacket(sub));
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
        if (server.getTickCount() % 40 == 17) {
            nightfall(server);
        }
        if (RUNNING.isEmpty()) {
            return;
        }
        for (Feast feast : List.copyOf(RUNNING.values())) {
            ServerPlayer king = server.getPlayerList().getPlayer(feast.king);
            Town town = Towns.of(server).byId(feast.town);
            if (feast.stage != Stage.LEAVES && (king == null || town == null || !king.isAlive() || !king.level().dimension().equals(town.dimension()))) {
                leave(server, feast, king);
                continue;
            }
            feast.t++;
            switch (feast.stage) {
                case RITE -> rite(king, town, feast);
                case WALK -> {
                    if (feast.retinue != null) {
                        feast.retinue.tick(king.level(), king);
                    }
                }
                case LEAVES -> {
                    if (feast.t > 260) {
                        vanish(feast);
                        RUNNING.remove(feast.king);
                    } else if (feast.t % 20 == 0) {
                        feast.cast.removeIf(who -> {
                            if (!who.isRemoved() && feast.t > 60 && who.there(1.8)) {
                                puff(who);
                            }
                            return who.isRemoved();
                        });
                    }
                }
            }
        }
    }

    private static void rite(ServerPlayer king, Town town, Feast feast) {
        boolean sits = king.getVehicle() instanceof SeatEntity seat && seat.blockPosition().equals(feast.hall.throne());
        if (!sits && !feast.rite.done()) {
            king.sendSystemMessage(Component.translatable("message.kingdomsatwar.crown.aborted").withStyle(ChatFormatting.RED));
            io.github.sirschrolli.kingdomsatwar.network.CrownTunePayload.stop(king.level(), king.position());
            leave(king.level().getServer(), feast, king);
            return;
        }
        // (steht er nach der Krönung gleich auf, beginnt der Umzug eben früher)
        if (feast.rite.tick(king.level(), king, town) || !sits) {
            feast.rite.stop(king);
            feast.stage = Stage.WALK;
            feast.t = 0;
            mantle(king, town);
            feast.retinue = new Retinue(king.level(), king, feast, feast.rite);
            if (sits) {
                king.stopRiding();                                                             // (er erhebt sich; jetzt geht es hinaus)
            }
            Triumph.coronation(king, town);
            king.sendSystemMessage(Component.translatable("crown.kingdomsatwar.walk", Component.literal(town.name())).withStyle(ChatFormatting.GOLD));
        }
    }

    /** Die Schneider seiner Stadt haben ihm einen Mantel genäht; ist an seinen Schultern Platz, legen sie ihn ihm um. */
    private static void mantle(ServerPlayer king, Town town) {
        Worn worn = WornAccessories.of(king);
        int slot = AccessorySlot.CLOAK.first();
        if (worn.get(slot).is(Crowning.ROYAL_MANTLE.get()) || king.getInventory().contains(stack -> stack.is(Crowning.ROYAL_MANTLE.get()))) {
            return;
        }
        ItemStack mantle = new ItemStack(Crowning.ROYAL_MANTLE.get());
        if (worn.get(slot).isEmpty()) {
            WornAccessories.set(king, worn.with(slot, mantle));
            king.level().playSound(null, king.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.9f, 0.8f);
        } else if (!king.getInventory().add(mantle)) {
            king.drop(mantle, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        king.sendSystemMessage(Component.translatable("crown.kingdomsatwar.mantle", Component.literal(town.name())).withStyle(ChatFormatting.YELLOW));
    }

    /** Die Feier löst sich auf: Alle gehen zur Tür hinaus. */
    private static void leave(MinecraftServer server, Feast feast, @Nullable ServerPlayer king) {
        if (king != null) {
            feast.rite.stop(king);
        }
        feast.stage = Stage.LEAVES;
        feast.t = 0;
        if (feast.retinue != null) {
            feast.retinue.end();
        }
        Triumph.disperse(server, feast.king);
        RandomSource random = RandomSource.create();
        for (RevellerEntity who : feast.cast) {
            if (!who.isRemoved() && who.level() instanceof ServerLevel level) {
                who.led(false);
                who.kneels(false);
                who.loop("", 0L);
                Vec3 out = feast.hall.outside(level, 5.0 + random.nextDouble() * 5.0);
                who.send(feast.retinue == null ? out : who.position().add(random.nextDouble() * 24.0 - 12.0, 0.0, random.nextDouble() * 24.0 - 12.0), 0.5);
            }
        }
    }

    private static void vanish(Feast feast) {
        for (RevellerEntity who : feast.cast) {
            if (!who.isRemoved()) {
                puff(who);
            }
        }
        feast.cast.clear();
    }

    private static void puff(RevellerEntity who) {
        if (who.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, who.getX(), who.getY() + 0.8, who.getZ(), 7, 0.25, 0.5, 0.25, 0.01);
        }
        who.discard();
    }

    // =====================================================================================
    // Der Umzug (den Weg und das Volk kennt Triumph)
    // =====================================================================================

    /** Der König ist an seinem Banner angekommen. */
    public static void arrived(ServerLevel level, ServerPlayer king, Town town) {
        Component title = Component.translatable("crown.kingdomsatwar.arrived" + (town.queen() ? ".female" : ""), king.getName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        Component sub = Component.translatable("crown.kingdomsatwar.arrived.sub", Component.literal(town.name())).withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(king) < 80.0 * 80.0) {
                title(player, title, sub);
            }
        }
        level.playSound(null, king.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 1.0f);
        Feast feast = RUNNING.get(king.getUUID());
        if (feast != null && feast.retinue != null) {
            feast.retinue.arrive(level, king);
        }
    }

    /** Genug gejubelt: Die Gesandten überreichen ihre Geschenke, und rund um das Banner beginnt das Fest. */
    public static void honoured(ServerLevel level, ServerPlayer king, Town town) {
        MinecraftServer server = level.getServer();
        gifts(level, king);
        Nobles.proud(server, king.getUUID(), 12);
        Reputation.add(king, 10);
        long time = io.github.sirschrolli.kingdomsatwar.festival.Festivals.time(level);
        if (time < DUSK - 600L && level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity.class, new net.minecraft.world.phys.AABB(town.banner()).inflate(10.0)).isEmpty()) {
            CrownFeastEntity.spread(level, town);
        }
        king.sendSystemMessage(Component.translatable("crown.kingdomsatwar.done").withStyle(ChatFormatting.GOLD));
        finish(server, king.getUUID(), king);
    }

    /** Der Umzug ist zu Ende (oder wurde abgebrochen). */
    public static void finish(MinecraftServer server, UUID id, @Nullable ServerPlayer king) {
        Feast feast = RUNNING.get(id);
        if (feast != null && feast.stage == Stage.WALK) {
            leave(server, feast, king);
        }
    }

    private static void gifts(ServerLevel level, ServerPlayer king) {
        List<Envoy> envoys = envoys(level, king.getUUID());
        if (envoys.isEmpty()) {
            return;
        }
        king.sendSystemMessage(Component.translatable("crown.kingdomsatwar.gifts").withStyle(ChatFormatting.GOLD));
        int bronze = 0;
        for (Envoy envoy : envoys) {
            ItemStack gift = gift(envoy.realm);
            int coins = switch (envoy.realm.kind()) {
                case KINGDOM -> 45;
                case DUCHY, PRINCIPALITY -> 36;
                case COUNTY, MARCH -> 27;
                case BARONY -> 18;
            };
            bronze += coins;
            king.sendSystemMessage(Component.literal(" • ").withStyle(ChatFormatting.GRAY).append(gift.isEmpty() ? Component.translatable("crown.kingdomsatwar.gift.coins", envoy.realm.shortName(), Coins.format(coins))
                    : Component.translatable("crown.kingdomsatwar.gift", envoy.realm.shortName(), Coins.format(coins), gift.getCount(), gift.getHoverName())));
            if (!gift.isEmpty() && !king.getInventory().add(gift)) {
                king.drop(gift, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        Coins.give(king, bronze);
    }

    /** Was die vier großen Reiche neben den Münzen schicken. */
    private static ItemStack gift(Realm realm) {
        return switch (realm.id()) {
            case "eisenmark" -> new ItemStack(ModItems.STEEL_INGOT.get(), 6);
            case "rabenstein" -> new ItemStack(Items.ENDER_PEARL, 3);
            case "dornfels" -> new ItemStack(Items.GOLDEN_APPLE, 2);
            case "silberau" -> new ItemStack(Items.DIAMOND, 2);
            default -> ItemStack.EMPTY;
        };
    }

    // =====================================================================================
    // Die Nacht
    // =====================================================================================

    /** Ist es dunkel und der König zu Hause, steigt das Feuerwerk, das er noch guthat. */
    private static void nightfall(MinecraftServer server) {
        long time = Math.floorMod(server.overworld().getOverworldClockTime(), 24000L);
        if (time < EVENING || time > LATE || book(server).entries.isEmpty()) {
            return;
        }
        long day = PlayerRealms.day(server);
        for (ServerPlayer king : server.getPlayerList().getPlayers()) {
            Entry entry = book(server).entries.get(king.getUUID());
            if (entry == null || !entry.owed || RUNNING.containsKey(king.getUUID())) {
                continue;
            }
            Town town = Towns.of(server).byOwner(king.getUUID());
            if (day > entry.day + WAITS || town == null) {
                book(server).entries.put(king.getUUID(), new Entry(entry.day, false));
                server.overworld().setData(Crowning.CROWNINGS, book(server));
            } else if (town.hasBanner() && king.level().dimension().equals(town.dimension()) && town.banner().closerToCenterThan(king.position(), town.radius() + 24.0)) {
                if (time < DUSK) {
                    Triumph.gather(server, town, 100, null);
                    continue;
                }
                book(server).entries.put(king.getUUID(), new Entry(entry.day, false));
                server.overworld().setData(Crowning.CROWNINGS, book(server));
                night(king.level(), king, town);
            }
        }
    }

    /** Das große Feuerwerk über dem Banner; alle, die noch wach sind, kommen und schauen. */
    public static void night(ServerLevel level, ServerPlayer king, Town town) {
        Vec3 at = Vec3.atBottomCenterOf(town.banner());
        float yaw = open(level, at, king.getYRot());
        SkyShowEntity.launch(level, at, yaw, SkyPlan.CORONATION, LEAD);
        // Fontänen rund um den Platz, mit dem Thema und noch einmal mit der Krone
        int lit = 0;
        for (int i = 0; i < 12 && lit < 6; i++) {
            double a = Math.toRadians(yaw + 90.0) + (i % 2 == 0 ? 1 : -1) * (0.35 + 0.28 * (i / 2));
            Vec3 spot = Court.ground(level, at.add(Math.cos(a) * 10.5, 0.0, Math.sin(a) * 10.5), 3);
            if (spot != null && level.canSeeSky(BlockPos.containing(spot))) {
                SkyShowEntity.launch(level, spot, 0.0f, SkyPlan.FOUNTAIN, LEAD + 160 + lit * 6);
                SkyShowEntity.launch(level, spot, 0.0f, SkyPlan.FOUNTAIN, LEAD + SkyPlan.DRAGON_TO + lit * 4);
                lit++;
            }
        }
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(at) < 110.0 * 110.0) {
                io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("crown.kingdomsatwar.night", Component.literal(town.name())).withStyle(ChatFormatting.GOLD));
            }
        }
        Triumph.gather(level.getServer(), town, LEAD + SkyPlan.length(SkyPlan.CORONATION), at.add(sky(yaw)));
        Achievements.grant(king, "kingdoms/night_of_fire");
        KingdomsAtWar.LOGGER.info("[Krönung] Feuerwerk über {} nach {}°, {} Fontänen", town.name(), Math.round(yaw), lit);
    }

    /** Dorthin schauen alle: in die Mitte des Feuerwerks. */
    private static Vec3 sky(float yaw) {
        return new Vec3(-Math.sin(Math.toRadians(yaw)) * 46.0, 34.0, Math.cos(Math.toRadians(yaw)) * 46.0);
    }

    /** In welcher Richtung der Himmel am freiesten ist: am liebsten dort, wohin der König gerade schaut. */
    private static float open(ServerLevel level, Vec3 at, float looks) {
        float best = looks;
        double most = -1.0;
        for (int i = 0; i < 12; i++) {
            float yaw = looks + (i % 2 == 0 ? 1 : -1) * 30.0f * ((i + 1) / 2);
            double free = 0.0;
            for (int k = -1; k <= 1; k++) {
                Vec3 from = at.add(0.0, 2.2, 0.0);
                Vec3 to = from.add(sky(yaw + k * 22.0f));
                HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                free += hit.getType() == HitResult.Type.MISS ? 60.0 : hit.getLocation().distanceTo(from);
            }
            if (free > most + 6.0) {
                most = free;
                best = yaw;
            }
        }
        return best;
    }

    // =====================================================================================
    // Für Befehle, Prüfungen und Vorführungen
    // =====================================================================================

    /** Das große Feuerwerk steigt gleich; ist es dafür noch zu hell, wird es Abend. {@code false}: Er hat keine Siedlung, über der es aufgehen könnte. */
    public static boolean call(ServerPlayer king) {
        ServerLevel level = king.level();
        Town town = Towns.of(level.getServer()).ruledBy(king.getUUID());
        if (town == null || !town.hasBanner() || !level.dimension().equals(town.dimension())) {
            return false;
        }
        long total = level.getServer().overworld().getOverworldClockTime();
        long time = Math.floorMod(total, 24000L);
        if (time < DUSK || time > 21_000L) {
            long ticks = total - time + (time > 21_000L ? 24000L : 0L) + DUSK + 300L;
            level.registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD).ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
        }
        night(level, king, town);
        return true;
    }

    /** Jede Feier ist sofort vorbei. */
    public static void stop(MinecraftServer server) {
        for (Feast feast : List.copyOf(RUNNING.values())) {
            ServerPlayer king = server.getPlayerList().getPlayer(feast.king);
            if (king != null) {
                io.github.sirschrolli.kingdomsatwar.network.CrownTunePayload.stop(king.level(), king.position());
            }
            leave(server, feast, king);
            vanish(feast);
        }
        RUNNING.clear();
    }

    /** Bricht alles ab und vergisst, wer gekrönt wurde. */
    public static void reset(MinecraftServer server) {
        stop(server);
        book(server).entries.clear();
        server.overworld().setData(Crowning.CROWNINGS, book(server));
    }

    /** Wie weit die Feier ist: {@code -1} keine, sonst der Tick im Saal; {@code 10000} der Umzug, {@code 20000} alle gehen. */
    public static int progress(UUID king) {
        Feast feast = RUNNING.get(king);
        return feast == null ? -1 : feast.stage == Stage.RITE ? feast.rite.time() : feast.stage == Stage.WALK ? 10_000 : 20_000;
    }

    public static List<RevellerEntity> cast(UUID king) {
        Feast feast = RUNNING.get(king);
        return feast == null ? List.of() : List.copyOf(feast.cast);
    }

    public static @Nullable CanopyEntity canopy(UUID king) {
        Feast feast = RUNNING.get(king);
        return feast == null || feast.retinue == null ? null : feast.retinue.canopy();
    }

    public static boolean owed(MinecraftServer server, UUID king) {
        Entry entry = book(server).entries.get(king);
        return entry != null && entry.owed;
    }
}
