package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenVerdictPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastle;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was aus besiegten Herrschern wird (seit 2.0). Ein Herrscher stirbt nicht unter der Klinge eines Spielers: Er kniet nieder, die Waffen
 * ruhen, und der Sieger spricht das Urteil ({@link Verdict}):
 * <ul>
 * <li><b>Begnadigen</b>: Er behält Thron und Krone, schließt Frieden und zahlt Tribut. Mancher bricht nach einer Weile seinen Schwur –
 *     das hängt an seinem Wesen.</li>
 * <li><b>Absetzen</b>: Der Thron ist leer, die Burg lässt sich erobern. Der Verjagte sammelt neue Kräfte und kehrt stärker zurück, oder ein
 *     Erbe greift nach der Krone und will ihn rächen.</li>
 * <li><b>Gefangen nehmen</b>: Er geht an der Kette mit – im Kerker einer Siedlung zahlt sein Reich nach einem Tag ein fürstliches Lösegeld;
 *     liefert man ihn dem Richter aus, gibt es Ansehen, und seine Familie sinnt auf Rache.</li>
 * </ul>
 * Wer zu lange zögert, dem entkommt er. Kehrt einer zurück oder erhebt sich ein Erbe, führt er sein Heer beim nächsten Mal selbst an.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Dynasty {
    private static final long DAY = 24000L;
    /** So lange (Spieltage) dauert es wenigstens und höchstens, bis der Plan aufgeht. */
    private static final int[] RETURNS = {4, 7};
    private static final int[] HEIR = {4, 6};
    private static final int[] OATH = {7, 12};
    /** So weit (Blöcke) hören Umstehende vom Fall eines Herrschers. */
    private static final double NEWS = 96.0;

    public enum Verdict {
        PARDON, DEPOSE, CAPTURE;

        public static @Nullable Verdict byNumber(int number) {
            return number >= 0 && number < values().length ? values()[number] : null;
        }
    }

    private Dynasty() {}

    // =====================================================================================
    // Besiegt
    // =====================================================================================

    /** Wem der Sieg gehört: dem Spieler, seinen Soldaten oder Drachen – oder dem, der ihn zuletzt getroffen hat ({@code null}: niemandem). */
    public static @Nullable ServerPlayer victor(ServerLevel level, RealmLordEntity lord, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer player) {
            return player.isSpectator() ? null : player;
        }
        if (source.getEntity() != null) {
            UUID owner = io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar.ownerOf(source.getEntity());
            if (owner != null && level.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer player && player.level() == level) {
                return player;
            }
        }
        return lord.getLastHurtByPlayer() instanceof ServerPlayer player && player.isAlive() && player.level() == level && !player.isSpectator() ? player : null;
    }

    /** Er kniet: Die Waffen ruhen, und wer in der Nähe ist, erfährt es. */
    public static void beaten(ServerLevel level, RealmLordEntity lord, ServerPlayer player) {
        Realm realm = lord.realm();
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        throne.defeats++;
        throne.victor = player.getUUID();
        if (lord.grudge() > 0 || lord.head().reign() > 0) {
            Achievements.grant(player, "kingdoms/once_more");
        }
        if (realm.great()) {
            Achievements.grant(player, "kingdoms/ruler_" + realm.id());
            Achievements.grantCriterion(player, "kingdoms/four_crowns", realm.id());
        }
        state.hush(realm, level.getGameTime() + RealmLordEntity.PATIENCE + 200L);
        state.save(level);
        // wer mit ihm kämpfte, senkt die Waffe
        for (RealmWarriorEntity man : level.getEntitiesOfClass(RealmWarriorEntity.class, lord.getBoundingBox().inflate(48.0), w -> w != lord && w.realm() == realm)) {
            man.setTarget(null);
        }
        Component title = Component.translatable("dynasty.kingdomsatwar.kneels.title").withStyle(ChatFormatting.GOLD);
        Component sub = Component.translatable("dynasty.kingdomsatwar.kneels", lord.rulerName()).withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer near : level.players()) {
            if (near.distanceToSqr(lord) < NEWS * NEWS) {
                near.connection.send(new ClientboundSetTitlesAnimationPacket(15, 80, 25));
                near.connection.send(new ClientboundSetTitleTextPacket(title));
                near.connection.send(new ClientboundSetSubtitleTextPacket(sub));
                near.sendSystemMessage(Component.translatable("dynasty.kingdomsatwar.kneels.hint", lord.rulerName()).withStyle(ChatFormatting.YELLOW));
            }
        }
        level.playSound(null, lord.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 0.85f);
        KingdomsAtWar.LOGGER.info("{} ({}) kniet vor {}", lord.head().key(), lord.look().id(), player.getName().getString());
    }

    /** Darf dieser Spieler über ihn richten? Der Sieger und seine Gruppe; ist der Sieger fort, jeder, mit dem das Reich im Krieg liegt. */
    public static boolean mayJudge(ServerLevel level, ServerPlayer player, RealmLordEntity lord) {
        UUID victor = lord.victor();
        if (player.isSpectator() || lord.fate() != RealmLordEntity.KNEELS || player.distanceToSqr(lord) > 8.0 * 8.0) {
            return false;
        }
        return victor == null || victor.equals(player.getUUID()) || Groups.together(victor, player.getUUID())
                || level.getServer().getPlayerList().getPlayer(victor) == null && RealmState.of(level).atWar(lord.realm(), player.getUUID());
    }

    /** Ein Klick auf den Knienden: das Fenster mit den drei Urteilen. */
    public static void ask(ServerPlayer player, RealmLordEntity lord) {
        ServerLevel level = player.level();
        if (!mayJudge(level, player, lord)) {
            player.sendOverlayMessage(Component.translatable("dynasty.kingdomsatwar.not_yours", lord.rulerName()).withStyle(ChatFormatting.RED));
            return;
        }
        RealmState state = RealmState.of(level);
        ModNetwork.send(player, new OpenVerdictPayload(lord.getId(), lord.realm().id(), lord.head().reign(), state.isConquered(lord.realm()),
                Diplomacy.tributePerDay(lord.realm()), ransom(lord.realm())));
    }

    // =====================================================================================
    // Das Urteil
    // =====================================================================================

    public static boolean judge(ServerLevel level, ServerPlayer player, RealmLordEntity lord, Verdict verdict) {
        if (!mayJudge(level, player, lord)) {
            return false;
        }
        Realm realm = lord.realm();
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        RandomSource random = level.getRandom();
        long now = level.getGameTime();
        boolean conquered = state.isConquered(realm);
        throne.victor = player.getUUID();
        throne.vacant = false;
        throne.campaign = false;
        state.hush(realm, 0L);
        switch (verdict) {
            case PARDON -> {
                throne.fate = RealmState.Fate.PARDONED;
                boolean breaks = !conquered && random.nextFloat() < treachery(lord.head());
                plan(throne, breaks ? RealmState.Plan.OATH : RealmState.Plan.NONE, now, OATH, random);
                if (!conquered) {
                    state.lordReigns(realm);
                    state.makePeace(realm, player.getUUID());
                    RealmState.Pact pact = state.pact(realm, player.getUUID());
                    pact.setPeaceAt(now);
                    pact.setTributary(true);
                    pact.setTributeFrom(now);
                }
                Reputation.add(player, 4);
                Achievements.grant(player, "kingdoms/mercy");
                lord.spared();
            }
            case DEPOSE -> {
                state.lordFallen(realm);
                throne.fate = RealmState.Fate.EXILED;
                boolean heir = throne.grudge >= RealmLordEntity.MAX_GRUDGE || random.nextFloat() < 0.4f;
                plan(throne, heir ? RealmState.Plan.HEIR : RealmState.Plan.RETURN, now, heir ? HEIR : RETURNS, random);
                Achievements.grant(player, "kingdoms/depose");
                lord.dismissed();
            }
            case CAPTURE -> {
                state.lordFallen(realm);
                throne.fate = RealmState.Fate.CAPTIVE;
                plan(throne, RealmState.Plan.NONE, now, HEIR, random);
                Achievements.grant(player, "kingdoms/royal_captive");
                lord.bind(level, player);
            }
        }
        state.save(level);
        news(level, lord.position(), Component.translatable("dynasty.kingdomsatwar.verdict." + verdict.name().toLowerCase(java.util.Locale.ROOT)
                + (conquered && verdict == Verdict.PARDON ? ".conquered" : ""), lord.rulerName(), realm.shortName(), player.getDisplayName()).withStyle(ChatFormatting.GOLD));
        KingdomsAtWar.LOGGER.info("Urteil über {}: {} (Plan {}, in {} Tagen)", lord.head().key(), verdict, throne.plan, throne.due == 0L ? 0 : (throne.due - now) / DAY);
        return true;
    }

    private static void plan(RealmState.Throne throne, RealmState.Plan plan, long now, int[] days, RandomSource random) {
        throne.plan = plan;
        throne.due = plan == RealmState.Plan.NONE ? 0L : now + days[0] * DAY + random.nextInt((int) ((days[1] - days[0]) * DAY));
    }

    /** Wie leicht er seinen Schwur bricht: nach seinem Wesen (die vier großen: Harald und Ansgar halten Wort, Morwen selten). */
    private static float treachery(RulerHead head) {
        String epithet = head.epithet();
        if (epithet == null) {
            return switch (head.realm().id()) {
                case "rabenstein" -> 0.6f;
                case "dornfels" -> 0.35f;
                default -> 0.1f;
            };
        }
        return switch (epithet) {
            case "cunning", "black", "grim" -> 0.7f;
            case "proud", "bold", "red", "splendid" -> 0.45f;
            case "pious", "just", "mild", "generous", "wise", "fair" -> 0.05f;
            default -> 0.25f;
        };
    }

    /** Niemand hat das Urteil gesprochen (oder die Kette hielt nicht): Er ist entkommen – und kommt wieder. */
    public static void escaped(ServerLevel level, RealmLordEntity lord) {
        Realm realm = lord.realm();
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        state.lordFallen(realm);
        state.hush(realm, 0L);
        throne.fate = RealmState.Fate.EXILED;
        plan(throne, throne.grudge >= RealmLordEntity.MAX_GRUDGE ? RealmState.Plan.HEIR : RealmState.Plan.RETURN, level.getGameTime(), new int[] {3, 5}, level.getRandom());
        state.save(level);
        news(level, lord.position(), Component.translatable("dynasty.kingdomsatwar.escaped", lord.rulerName()).withStyle(ChatFormatting.RED));
        lord.leave(level);
    }

    /** Er ist wirklich gefallen (nicht durch einen Spieler): Ein Erbe wird kommen. */
    public static void slain(ServerLevel level, RealmLordEntity lord) {
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(lord.realm());
        throne.fate = RealmState.Fate.DEAD;
        plan(throne, RealmState.Plan.HEIR, level.getGameTime(), HEIR, level.getRandom());
        state.save(level);
        io.github.sirschrolli.kingdomsatwar.war.fall.Hold.shake(level, lord.realm(), 38, io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Cause.RULER);
    }

    // =====================================================================================
    // Im Kerker: Lösegeld und Richter
    // =====================================================================================

    /** Was sein Reich für ihn bietet (Bronze), nach Rang und Reichtum. */
    public static int ransom(Realm realm) {
        int base = switch (realm.kind()) {
            case BARONY -> 90;
            case COUNTY -> 140;
            case MARCH -> 170;
            case PRINCIPALITY -> 220;
            case DUCHY -> 300;
            case KINGDOM -> 420;
        };
        return (int) Math.round(base * (realm.has(Realm.Trait.RICH) ? 1.5 : realm.has(Realm.Trait.POOR) ? 0.6 : 1.0));
    }

    /** Was der Richter für ihn zahlt (Bronze). */
    public static int bounty(Realm realm) {
        return ransom(realm) / 3;
    }

    /** Lösegeld genommen: Er kehrt heim (auf den Thron, wenn die Burg noch seinem Haus gehört) und hält eine Weile Frieden. */
    public static void ransomed(ServerLevel level, ServerPlayer player, RealmLordEntity lord) {
        Realm realm = lord.realm();
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        int amount = ransom(realm);
        Coins.give(player, amount);
        if (state.isConquered(realm)) {
            throne.fate = RealmState.Fate.EXILED;
            plan(throne, RealmState.Plan.RETURN, level.getGameTime(), new int[] {6, 9}, level.getRandom());
        } else {
            throne.fate = RealmState.Fate.REIGNS;
            throne.vacant = true;
            throne.plan = RealmState.Plan.NONE;
            throne.due = 0L;
            state.lordReigns(realm);
            state.makePeace(realm, player.getUUID());
            state.pact(realm, player.getUUID()).setPeaceAt(level.getGameTime());
        }
        state.save(level);
        player.sendSystemMessage(Component.translatable("dynasty.kingdomsatwar.ransomed", lord.rulerName(), Coins.format(amount)).withStyle(ChatFormatting.GOLD));
        lord.leave(level);
    }

    /** Dem Richter ausgeliefert: Er kommt nie wieder – aber seine Familie vergisst es nicht. */
    public static void handedOver(ServerLevel level, ServerPlayer player, RealmLordEntity lord) {
        Realm realm = lord.realm();
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        int amount = bounty(realm);
        Coins.give(player, amount);
        Reputation.add(player, 8);
        throne.fate = RealmState.Fate.DEAD;
        plan(throne, RealmState.Plan.HEIR, level.getGameTime(), HEIR, level.getRandom());
        state.save(level);
        io.github.sirschrolli.kingdomsatwar.war.fall.Hold.shake(level, realm, 38, io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Cause.RULER);
        player.sendSystemMessage(Component.translatable("dynasty.kingdomsatwar.handed_over", lord.rulerName(), Coins.format(amount)).withStyle(ChatFormatting.GREEN));
        lord.leave(level);
    }

    // =====================================================================================
    // Rückkehr, Erben, gebrochene Schwüre
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && level.getGameTime() % 200 == 37) {
            RealmState state = RealmState.of(level);
            for (Realm realm : state.known()) {
                RealmState.Throne throne = state.throne(realm);
                if (throne.plan != RealmState.Plan.NONE && throne.due > 0L && level.getGameTime() >= throne.due) {
                    come(level, state, realm, throne);
                }
            }
        }
    }

    /** Für Tests und Befehle: der Plan dieses Reichs geht sofort auf. */
    public static void hasten(ServerLevel level, Realm realm) {
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        if (throne.plan != RealmState.Plan.NONE) {
            throne.due = Math.min(throne.due, level.getGameTime());
            come(level, state, realm, throne);
        }
    }

    /** Die Zeit ist um. Alles wartet, bis der, dem es gilt, auch da ist. */
    private static void come(ServerLevel level, RealmState state, Realm realm, RealmState.Throne throne) {
        ServerPlayer player = throne.victor == null ? null : level.getServer().getPlayerList().getPlayer(throne.victor);
        if (player == null || player.isSpectator()) {
            return;
        }
        RealmState.Plan plan = throne.plan;
        boolean conquered = state.isConquered(realm);
        if (conquered && plan != RealmState.Plan.OATH) {
            // die Burg ist verloren: Er zieht mit einem Heer gegen die Siedlung des Eroberers – sobald der dort ist
            Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
            if (town == null || !town.hasBanner() || town.dimension() != Level.OVERWORLD || player.level() != level || RealmRaids.against(level, town) != null
                    || player.distanceToSqr(Vec3.atCenterOf(town.banner())) > RealmRaids.PRESENT * RealmRaids.PRESENT) {
                return;
            }
            crown(throne, plan);
            throne.campaign = true;
            state.declareWar(realm, player.getUUID());
            state.save(level);
            if (RealmRaids.start(level, realm, player, town) == null) {
                throne.plan = plan;                                                        // kein Sammelplatz: später noch einmal
                throne.due = level.getGameTime() + 2400L;
                throne.campaign = false;
                state.save(level);
                return;
            }
            announce(player, realm, state, plan);
            return;
        }
        crown(throne, plan);
        state.lordReigns(realm);
        if (plan != RealmState.Plan.OATH) {
            throne.vacant = true;
        }
        throne.campaign = true;
        RealmState.Pact pact = state.pact(realm, player.getUUID());
        pact.setTributary(false);
        pact.setTreaty(RealmState.Treaty.NONE);
        state.declareWar(realm, player.getUUID());
        state.save(level);
        RealmRaids.hurry(level, realm, player.getUUID());
        announce(player, realm, state, plan);
    }

    /** Die Krone geht an den Rückkehrer (stärker) oder an den Erben. */
    private static void crown(RealmState.Throne throne, RealmState.Plan plan) {
        if (plan == RealmState.Plan.HEIR) {
            throne.reign = throne.reign >= RulerHead.LAST ? 1 : throne.reign + 1;
            throne.grudge = Math.min(1, throne.grudge);
        } else {
            throne.grudge = Math.min(RealmLordEntity.MAX_GRUDGE, throne.grudge + 1);
        }
        throne.fate = RealmState.Fate.REIGNS;
        throne.plan = RealmState.Plan.NONE;
        throne.due = 0L;
    }

    private static void announce(ServerPlayer player, Realm realm, RealmState state, RealmState.Plan plan) {
        String key = "dynasty.kingdomsatwar." + plan.getSerializedName();
        Component name = state.ruler(realm);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(15, 90, 25));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(key + ".title").withStyle(ChatFormatting.DARK_RED)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(key + ".subtitle", name).withStyle(ChatFormatting.GOLD)));
        player.sendSystemMessage(Component.translatable(key, name, realm.displayName()).withStyle(ChatFormatting.RED));
        player.level().playSound(null, player.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.8f, 0.8f);
    }

    /** Der Herrscher, der einen Heerhaufen selbst anführt ({@code null}: Er bleibt daheim). Er verlässt dafür seinen Thron. */
    static @Nullable RealmLordEntity leader(ServerLevel level, Realm realm) {
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        if (!throne.campaign) {
            return null;
        }
        throne.campaign = false;
        BlockPos castle = state.castle(realm);
        if (!state.isConquered(realm)) {
            if (castle != null && level.isLoaded(castle)) {
                // er sitzt gerade in einer Burg, die jemand sieht: dann geht er eben selbst aus dem Tor
                level.getEntitiesOfClass(RealmLordEntity.class, new AABB(castle).inflate(96.0), l -> l.realm() == realm && l.fate() == RealmLordEntity.FREE).forEach(RealmLordEntity::discard);
            } else if (!throne.vacant) {
                throne.vacant = true;                                                     // der auf dem Thron ist nicht geladen: er macht Platz, sobald seine Burg geladen wird
            }
        }
        state.save(level);
        return lord(level, realm);
    }

    /** Der Herrscher zieht selbst in einen geplanten Krieg ({@code null}: Es gibt gerade keinen, der reiten könnte). */
    static @Nullable RealmLordEntity warlord(ServerLevel level, Realm realm) {
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        if (state.isConquered(realm) || state.isLordFallen(realm) || throne.fate != RealmState.Fate.REIGNS) {
            return null;
        }
        throne.campaign = true;
        return leader(level, realm);
    }

    /** Der Heerhaufen, den er selbst anführte, ist vorbei. Wurde er nicht besiegt, kehrt er heim – oder versucht es später noch einmal. */
    static void home(ServerLevel level, Realm realm) {
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        if (throne.fate != RealmState.Fate.REIGNS || state.isLordFallen(realm) && !state.isConquered(realm)) {
            return;
        }
        if (state.isConquered(realm)) {
            plan(throne, RealmState.Plan.RETURN, level.getGameTime(), RETURNS, level.getRandom());
        } else {
            throne.vacant = true;
        }
        state.save(level);
    }

    /** Der Herrscher dieses Reichs, wie er leibt und lebt (noch nicht in der Welt) – für seinen Einzug in die Burg ({@link io.github.sirschrolli.kingdomsatwar.war.fall.Takeover}). */
    public static @Nullable RealmLordEntity ruler(ServerLevel level, Realm realm) {
        return lord(level, realm);
    }

    private static @Nullable RealmLordEntity lord(ServerLevel level, Realm realm) {
        if (!(ModEntities.REALM_WARRIORS.get(WarriorRole.LORD).get().create(level, EntitySpawnReason.EVENT) instanceof RealmLordEntity lord)) {
            return null;
        }
        RealmState.Throne throne = RealmState.of(level).throne(realm);
        lord.setRealm(realm);
        lord.setHead(throne.reign, throne.grudge);
        lord.setHealth(lord.getMaxHealth());
        return lord;
    }

    /**
     * Wer auf dem Thron sitzen soll, sitzt dort: Ein Zurückgekehrter (oder ein Erbe) erscheint, wenn die Burg geladen ist; ein Herrscher,
     * der inzwischen stärker wurde oder die Krone abgab, wird es hier. {@code hidden}: nur wenn gerade niemand zusieht.
     */
    public static @Nullable RealmLordEntity enthrone(ServerLevel level, RealmCastlePiece piece) {
        Realm realm = piece.realm();
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        if (!throne.vacant || state.isConquered(realm) || state.isLordFallen(realm) || RealmRaids.led(level, realm) || io.github.sirschrolli.kingdomsatwar.war.fall.Takeover.awaits(level, realm)) {
            return null;
        }
        BlockPos seat = null;
        for (RealmCastle.Post post : piece.plan().garrison(realm)) {
            if (WarriorRole.byId(post.role()) == WarriorRole.LORD) {
                seat = piece.world(new BlockPos(post.x(), post.y(), post.z()));
            }
        }
        if (seat == null || !level.isPositionEntityTicking(seat)) {
            return null;
        }
        // der Vorgänger (oder er selbst, bevor er stärker wurde) steht vielleicht noch da
        level.getEntitiesOfClass(RealmLordEntity.class, AABB.of(piece.getBoundingBox()).inflate(32.0), l -> l.realm() == realm && l.fate() == RealmLordEntity.FREE)
                .forEach(RealmLordEntity::discard);
        RealmLordEntity lord = lord(level, realm);
        if (lord == null) {
            return null;
        }
        lord.snapTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, 0.0f, 0.0f);
        lord.setPost(seat, piece.center());
        lord.finalizeSpawn(level, level.getCurrentDifficultyAt(seat), EntitySpawnReason.EVENT, null);
        lord.setPersistenceRequired();
        level.addFreshEntity(lord);
        throne.vacant = false;
        state.save(level);
        KingdomsAtWar.LOGGER.info("{} sitzt wieder ein Herrscher auf dem Thron: {}", realm.id(), lord.head().key());
        return lord;
    }

    // =====================================================================================
    // Als Statthalter in der eigenen, eroberten Burg (seit Teil 10)
    // =====================================================================================

    /** Der Begnadigte oder Gefangene tritt in den Dienst des Eroberers. Gibt zurück, ob er seinen Schwur brechen wird. */
    public static boolean serve(ServerLevel level, Realm realm, RandomSource random) {
        RealmState.Throne throne = RealmState.of(level).throne(realm);
        throne.fate = RealmState.Fate.PARDONED;
        throne.plan = RealmState.Plan.NONE;
        throne.due = 0L;
        throne.vacant = false;
        throne.campaign = false;
        return random.nextFloat() < treachery(RealmState.of(level).head(realm));
    }

    /** Er steht in seiner alten Burg neben dem Thron und wartet auf Befehle. */
    public static @Nullable RealmLordEntity servant(ServerLevel level, Realm realm, BlockPos at, BlockPos castle) {
        RealmLordEntity lord = lord(level, realm);
        if (lord == null) {
            return null;
        }
        lord.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        lord.setPost(at, castle);
        lord.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
        lord.setPersistenceRequired();
        lord.serves();
        level.addFreshEntity(lord);
        return lord;
    }

    /** Fortgeschickt: Er geht im Zorn und kommt mit einem Heer wieder. */
    public static void scorned(ServerLevel level, Realm realm, UUID owner) {
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        throne.fate = RealmState.Fate.EXILED;
        throne.victor = owner;
        plan(throne, RealmState.Plan.RETURN, level.getGameTime(), RETURNS, level.getRandom());
        state.save(level);
    }

    /** Ein Aufstand hat dem Eroberer die Burg genommen: Der alte Herrscher ({@code old}) oder ein Erbe sitzt wieder auf dem Thron. */
    public static void regained(ServerLevel level, Realm realm, UUID owner, boolean old) {
        RealmState state = RealmState.of(level);
        RealmState.Throne throne = state.throne(realm);
        throne.victor = owner;
        crown(throne, old ? RealmState.Plan.RETURN : RealmState.Plan.HEIR);
        throne.vacant = true;
        throne.campaign = false;
        state.free(realm, io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan.of(realm).garrison(realm).size(), level.getGameTime());
        state.save(level);
    }

    private static void news(ServerLevel level, Vec3 at, Component message) {
        for (ServerPlayer near : level.players()) {
            if (near.distanceToSqr(at) < NEWS * NEWS) {
                near.sendSystemMessage(message);
            }
        }
    }
}
