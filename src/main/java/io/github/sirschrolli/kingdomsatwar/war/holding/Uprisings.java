package io.github.sirschrolli.kingdomsatwar.war.holding;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;

import io.github.sirschrolli.kingdomsatwar.war.Dynasty;
import io.github.sirschrolli.kingdomsatwar.war.Muster;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.feud.Vassals;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastle;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Aufstand in einer eroberten Burg (seit 2.0, Teil 10): Bauern mit Werkzeug und Fackeln und die alten Getreuen besetzen die Burg, ein Anführer setzt sich auf den Thron. Der Herr hat zwei
 * Tage, hinzureiten und sie niederzuschlagen oder nachzugeben; sonst ist die Burg verloren. Bauern, die besiegt sind, geben auf und laufen heim. War der alte Herrscher Statthalter und
 * hat er seinen Schwur gebrochen, führt er sie selbst an – und der lässt nicht mit sich reden.
 */
public final class Uprisings {
    /** So lange (Ticks, solange der Herr im Spiel ist) bleibt ihm Zeit. */
    static final int HOLDS = 48_000;
    private static final double NEAR = 84.0;
    /** Danach ist die Stimmung wieder mindestens so gut. */
    private static final int QUELLED_MOOD = 42;
    private static final int YIELDED_MOOD = 50;

    private static final Map<Realm, ServerBossEvent> BARS = new HashMap<>();

    private Uprisings() {}

    static void clearBars() {
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
    }

    // =====================================================================================
    // Ausbruch
    // =====================================================================================

    static void rise(ServerLevel level, Holding holding, boolean led) {
        RandomSource random = level.getRandom();
        int size = Holdings.size(holding);
        holding.risen = true;
        holding.led = led;
        holding.left = HOLDS;
        holding.strength = 6 + 3 * size + random.nextInt(3) + (led ? 3 : 0);
        holding.standing = holding.strength;
        holding.placed = false;
        holding.rebels.clear();
        holding.head = null;
        holding.price = led ? 0 : 18 * size + 9 * Math.max(0, holding.tax.perHead() - 1);
        holding.out = !led && holding.steward != null && holding.steward.kind() != StewardKind.ELDER && holding.steward.kind() != StewardKind.BUILDER;
        holding.told &= 1;
        RealmState.of(level).revolt(holding.realm, true);
        Component name = RealmState.of(level).ruler(holding.realm);
        if (led) {
            // er kennt jede Pforte: Die Hälfte der Burgmannen hat er bestochen
            holding.guards /= 2;
            while (holding.men.size() > holding.guards) {
                if (level.getEntity(holding.men.removeLast()) instanceof SoldierEntity man) {
                    Holdings.puff(level, man);
                    man.discard();
                }
            }
            if (holding.body != null && level.getEntity(holding.body) instanceof RealmLordEntity lord) {
                lord.betrays();
                holding.head = lord.getUUID();
                holding.rebels.add(lord.getUUID());
            }
            holding.steward = null;
            holding.body = null;
            holding.plot = 0L;
            holding.term++;
        }
        holding.note(Holdings.day(level), led ? "betrayed" : "rose", led ? name.getString() : "", holding.strength);
        Holdings.save(level);
        title(level, holding, Component.translatable(led ? "holding.kingdomsatwar.betrayed.title" : "holding.kingdomsatwar.rose.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                holding.realm.displayName().copy().withStyle(ChatFormatting.GOLD));
        Holdings.tell(level, holding, (led ? Component.translatable("holding.kingdomsatwar.betrayed", name, holding.realm.shortName())
                : Component.translatable("holding.kingdomsatwar.rose", holding.realm.shortName(), holding.strength)).withStyle(ChatFormatting.RED));
        Holdings.tell(level, holding, Component.translatable(led ? "holding.kingdomsatwar.betrayed.hint" : "holding.kingdomsatwar.rose.hint")
                .withStyle(style -> style.withColor(ChatFormatting.GRAY).withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/kaw burg " + holding.realm.id()))));
        for (ServerPlayer player : level.players()) {
            if (Holdings.may(holding, player.getUUID())) {
                level.playSound(null, player.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.0f, 0.75f);
            }
        }
        KingdomsAtWar.LOGGER.info("Aufstand in {}: {} Leute, angeführt von {}", holding.realm.id(), holding.strength, led ? "dem alten Herrscher" : "einem Rädelsführer");
    }

    private static void title(ServerLevel level, Holding holding, Component title, Component sub) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (Holdings.may(holding, player.getUUID())) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(15, 90, 25));
                player.connection.send(new ClientboundSetTitleTextPacket(title));
                player.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            }
        }
    }

    // =====================================================================================
    // Jede Sekunde
    // =====================================================================================

    static void second(ServerLevel level, Holding holding, @Nullable ServerPlayer owner) {
        if (owner == null) {
            return;                                                                          // (ohne ihren Herrn steht die Zeit still)
        }
        holding.left -= 20;
        if (holding.left <= 0) {
            lose(level, holding);
            return;
        }
        if (holding.left < HOLDS / 2 && (holding.told & 2) == 0) {
            holding.told |= 2;
            Holdings.tell(level, holding, Component.translatable("holding.kingdomsatwar.rose.half", holding.realm.shortName()).withStyle(ChatFormatting.RED));
        }
        RealmCastlePiece piece = Holdings.castle(level, holding);
        if (piece == null) {
            bar(level, holding, null);
            return;
        }
        Vec3 middle = Vec3.atCenterOf(piece.center());
        if (!holding.placed) {
            if (level.players().stream().anyMatch(p -> !p.isSpectator() && Holdings.may(holding, p.getUUID()) && p.distanceToSqr(middle) < NEAR * NEAR)) {
                place(level, holding, piece);
            }
            return;
        }
        reckon(level, holding, owner, piece);
    }

    static void reckon(ServerLevel level, Holding holding, ServerPlayer owner, RealmCastlePiece piece) {
        count(level, holding, piece);
        bar(level, holding, piece);
        if (holding.standing <= 0) {
            quelled(level, holding, owner, Vec3.atCenterOf(piece.center()));
        }
    }

    /** Wer steht noch? Wer aufgab, fiel oder floh, zählt nicht mehr. */
    private static void count(ServerLevel level, Holding holding, RealmCastlePiece piece) {
        boolean whole = loaded(level, piece.getBoundingBox());
        List<UUID> gone = new ArrayList<>();
        for (UUID id : holding.rebels) {
            Entity entity = level.getEntity(id);
            boolean down = entity == null ? whole : !entity.isAlive() || entity instanceof InsurgentEntity one && one.hasSurrendered()
                    || entity instanceof RealmWarriorEntity man && (man.isPanicking() || man.hasYielded()) || entity instanceof RealmLordEntity lord && lord.fate() != RealmLordEntity.FREE;
            if (down) {
                gone.add(id);
            }
        }
        holding.rebels.removeAll(gone);
        if (holding.head != null && gone.contains(holding.head)) {
            holding.head = null;
            fallen(level, holding);
        }
        holding.standing = holding.rebels.size();
    }

    /** Ihr Anführer ist besiegt: Viele verlieren den Mut. */
    private static void fallen(ServerLevel level, Holding holding) {
        Holdings.tell(level, holding, Component.translatable("holding.kingdomsatwar.head_down").withStyle(ChatFormatting.GOLD));
        // (die Getreuen sehen ihren Hauptmann fallen: Um deren Mut kümmert sich Courage)
        for (UUID id : List.copyOf(holding.rebels)) {
            if (level.getEntity(id) instanceof InsurgentEntity one && level.getRandom().nextInt(3) > 0) {
                one.surrender(level, null);
            }
        }
    }

    private static boolean loaded(ServerLevel level, BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                if (!level.hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void bar(ServerLevel level, Holding holding, @Nullable RealmCastlePiece piece) {
        ServerBossEvent bar = BARS.get(holding.realm);
        if (piece == null) {
            if (bar != null) {
                bar.removeAllPlayers();
            }
            return;
        }
        if (bar == null) {
            bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
            BARS.put(holding.realm, bar);
        }
        bar.setName(Component.translatable("holding.kingdomsatwar.bar", holding.realm.shortName(), holding.standing, holding.strength).withStyle(ChatFormatting.RED));
        bar.setProgress(Mth.clamp(holding.standing / (float) Math.max(1, holding.strength), 0.0f, 1.0f));
        Vec3 middle = Vec3.atCenterOf(piece.center());
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(middle) < (NEAR + 12.0) * (NEAR + 12.0)) {
                bar.addPlayer(player);
            } else {
                bar.removePlayer(player);
            }
        }
    }

    // =====================================================================================
    // In der Burg
    // =====================================================================================

    /** Sie stehen in der Burg: die Getreuen auf den alten Posten, die Bauern im Hof, der Anführer beim Thron. */
    static void place(ServerLevel level, Holding holding, RealmCastlePiece piece) {
        RandomSource random = level.getRandom();
        holding.placed = true;
        List<RealmCastle.Post> posts = new ArrayList<>(piece.plan().garrison(holding.realm));
        RealmCastle.Post throne = posts.stream().filter(post -> post.role().equals("lord")).findFirst().orElse(null);
        posts.removeIf(post -> post.role().equals("lord"));
        Collections.shuffle(posts, new java.util.Random(random.nextLong()));
        int wanted = holding.strength - holding.rebels.size();
        // der Anführer
        if (holding.head == null || level.getEntity(holding.head) == null) {
            LivingEntity head = null;
            BlockPos at = throne == null ? null : Holdings.spot(level, piece.world(new BlockPos(throne.x(), throne.y(), throne.z())));
            if (at != null && holding.led) {
                RealmLordEntity lord = Dynasty.servant(level, holding.realm, at, piece.center());
                if (lord != null) {
                    lord.betrays();
                }
                head = lord;
            } else if (at != null) {
                head = warrior(level, holding, piece, "captain", at);
            }
            if (head != null) {
                holding.head = head.getUUID();
                holding.rebels.add(head.getUUID());
                wanted--;
            }
        }
        // zwei von fünf sind alte Getreue
        int loyal = wanted * 2 / 5;
        for (RealmCastle.Post post : posts) {
            if (loyal <= 0) {
                break;
            }
            BlockPos at = piece.world(new BlockPos(post.x(), post.y(), post.z()));
            if (!VillagerGoals.standable(level, at) || post.role().equals("captain")) {
                continue;
            }
            RealmWarriorEntity man = warrior(level, holding, piece, post.role(), at);
            if (man != null) {
                holding.rebels.add(man.getUUID());
                loyal--;
                wanted--;
            }
        }
        // die Bauern rotten sich im Hof zusammen
        for (int attempt = 0; attempt < 120 && wanted > 0; attempt++) {
            BlockPos at = yard(level, piece, random);
            InsurgentEntity one = at == null ? null : Envoys.INSURGENT.get().create(level, EntitySpawnReason.EVENT);
            if (one == null) {
                continue;
            }
            one.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360.0f, 0.0f);
            one.rise(holding.realm, holding.owner, at);
            level.addFreshEntity(one);
            holding.rebels.add(one.getUUID());
            wanted--;
        }
        holding.strength = Math.max(1, holding.rebels.size());
        holding.standing = holding.strength;
        if (holding.steward != null && holding.body != null && level.getEntity(holding.body) instanceof StewardEntity steward) {
            steward.captive(true);
        }
        Holdings.save(level);
    }

    private static @Nullable RealmWarriorEntity warrior(ServerLevel level, Holding holding, RealmCastlePiece piece, String role, BlockPos at) {
        WarriorRole kind = role.equals("captain") ? WarriorRole.CAPTAIN : Muster.post(holding.realm, role, level.getRandom());
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(kind).get().create(level, EntitySpawnReason.EVENT);
        if (man == null) {
            return null;
        }
        man.setRealm(holding.realm);
        man.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360.0f, 0.0f);
        man.setPost(at, piece.center());
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
        man.setPersistenceRequired();
        level.addFreshEntity(man);
        return man;
    }

    /** Ein freier Platz im Hof oder vor dem Tor, unter freiem Himmel. */
    private static @Nullable BlockPos yard(ServerLevel level, RealmCastlePiece piece, RandomSource random) {
        BlockPos center = piece.center();
        double angle = random.nextDouble() * Math.PI * 2.0;
        double far = 3.0 + random.nextDouble() * 17.0;
        BlockPos column = center.offset((int) Math.round(Math.cos(angle) * far), 0, (int) Math.round(Math.sin(angle) * far));
        if (!level.isLoaded(column)) {
            return null;
        }
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        return Math.abs(top.getY() - center.getY()) <= 4 && VillagerGoals.standable(level, top) ? top : null;
    }

    /** Geht der Aufstand noch weiter, zu dem dieser Mann gehört? */
    static boolean goesOn(ServerLevel level, Realm realm, UUID rebel) {
        Holding holding = Holdings.of(level, realm);
        return holding != null && holding.risen && holding.rebels.contains(rebel);
    }

    // =====================================================================================
    // Ende
    // =====================================================================================

    private static void quelled(ServerLevel level, Holding holding, ServerPlayer owner, Vec3 middle) {
        holding.note(Holdings.day(level), "quelled", "", holding.strength);
        over(level, holding, Math.max(holding.mood, QUELLED_MOOD));
        Reputation.add(owner, 3);
        for (ServerPlayer player : level.players()) {
            if (Holdings.may(holding, player.getUUID()) && player.distanceToSqr(middle) < NEAR * NEAR) {
                Achievements.grant(player, "kingdoms/quelled");
            }
        }
        title(level, holding, Component.translatable("holding.kingdomsatwar.quelled.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                holding.realm.displayName().copy().withStyle(ChatFormatting.YELLOW));
        Holdings.tell(level, holding, Component.translatable("holding.kingdomsatwar.quelled", holding.realm.shortName()).withStyle(ChatFormatting.GREEN));
        level.playSound(null, owner.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0f, 1.0f);
    }

    /** Der Herr gibt nach: Geld, mildere Steuern, und den Statthalter schickt er fort. */
    static @Nullable Component yield(ServerLevel level, Holding holding, ServerPlayer player) {
        if (!holding.risen) {
            return null;
        }
        if (holding.led) {
            return Component.translatable("holding.kingdomsatwar.yield.never", RealmState.of(level).ruler(holding.realm)).withStyle(ChatFormatting.RED);
        }
        if (!Holdings.pay(holding, player, holding.price)) {
            return Component.translatable("holding.kingdomsatwar.order.poor", Coins.format(holding.price)).withStyle(ChatFormatting.RED);
        }
        boolean out = holding.out;
        if (holding.tax.perHead() > 1) {
            holding.tax = ReignState.Tax.LOW;
        }
        holding.note(Holdings.day(level), "yielded", "", holding.price);
        over(level, holding, Math.max(holding.mood, YIELDED_MOOD));
        if (out && holding.steward != null) {
            Holdings.obey(level, holding, player, Holdings.DISMISS, 0);
        }
        Achievements.grant(player, "kingdoms/heard_them");
        Holdings.tell(level, holding, Component.translatable("holding.kingdomsatwar.yielded", holding.realm.shortName()).withStyle(ChatFormatting.GOLD));
        return Component.translatable("holding.kingdomsatwar.yielded.short").withStyle(ChatFormatting.GREEN);
    }

    private static void over(ServerLevel level, Holding holding, int mood) {
        clear(level, holding);
        holding.risen = false;
        holding.led = false;
        holding.out = false;
        holding.mood(mood);
        RealmState.of(level).revolt(holding.realm, false);
        if (holding.body != null && level.getEntity(holding.body) instanceof StewardEntity steward) {
            steward.captive(false);
        }
        Holdings.save(level);
    }

    /** Die Aufständischen gehen heim (Bauern), die Getreuen verschwinden. */
    static void clear(ServerLevel level, Holding holding) {
        for (UUID id : holding.rebels) {
            Entity entity = level.getEntity(id);
            if (entity instanceof InsurgentEntity one) {
                one.goHome();
            } else if (entity instanceof RealmLordEntity lord) {
                if (lord.fate() == RealmLordEntity.FREE) {
                    lord.leave(level);
                }
            } else if (entity != null) {
                Holdings.puff(level, entity);
                entity.discard();
            }
        }
        holding.rebels.clear();
        holding.head = null;
        holding.placed = false;
        ServerBossEvent bar = BARS.remove(holding.realm);
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }

    /** Die Zeit ist um: Die Burg gehört wieder ihrem alten Haus, und neue Krieger sammeln sich auf den Mauern. */
    static void lose(ServerLevel level, Holding holding) {
        Realm realm = holding.realm;
        boolean led = holding.led;
        title(level, holding, Component.translatable("holding.kingdomsatwar.lost.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                realm.displayName().copy().withStyle(ChatFormatting.GRAY));
        Holdings.tell(level, holding, Component.translatable("holding.kingdomsatwar.lost", realm.shortName()).withStyle(ChatFormatting.RED));
        UUID owner = holding.owner;
        Holdings.drop(level, holding);
        Dynasty.regained(level, realm, owner, led);
        Vassals.repaint(level, realm);
        KingdomsAtWar.LOGGER.info("Die Burg von {} ist ihrem Eroberer entglitten", realm.id());
    }
}
