package io.github.sirschrolli.kingdomsatwar.war.feud;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Courage;
import io.github.sirschrolli.kingdomsatwar.war.Muster;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarLessons;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jspecify.annotations.Nullable;

/**
 * Eine Feldschlacht zweier Reiche (seit 2.0, Teil 10): Beide Heere ziehen in Reihen auf, Hörner und Trommeln schallen übers Land, dann stürmen sie aufeinander los. Wer dabei ist, kann
 * mitkämpfen – der erste Hieb entscheidet, auf wessen Seite man steht.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class FieldBattle {
    /** So beginnt die Kennung jeder Seite einer Schlacht (die oberen 32 Bit). */
    static final long PREFIX = 0x4B41_5746_0000_0000L;
    /** So viele Krieger je Seite stehen höchstens zugleich im Feld; der Rest wartet dahinter. Schafft der Server es nicht, sind es weniger. */
    private static final int FRONT = 40;
    private static final int FRONT_BUSY = 28;
    private static final int FRONT_SLOW = 16;
    static final double NEAR = 150.0;

    private FieldBattle() {}

    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    // =====================================================================================
    // Wer gegen wen
    // =====================================================================================

    /** Ist das die Kennung einer Seite in einer Feldschlacht? */
    public static boolean isCamp(@Nullable UUID raid) {
        return raid != null && (raid.getMostSignificantBits() & 0xFFFFFFFF_00000000L) == PREFIX;
    }

    /** Sind das die beiden Seiten derselben Schlacht? */
    public static boolean foes(@Nullable UUID one, @Nullable UUID two) {
        return isCamp(one) && isCamp(two) && one.getLeastSignificantBits() == two.getLeastSignificantBits() && (one.getMostSignificantBits() ^ two.getMostSignificantBits()) == 1L;
    }

    /** Zu welchem Krieg gehört diese Seite? ({@code null}: Die Schlacht ist vorbei.) */
    static @Nullable Feud of(ServerLevel level, @Nullable UUID camp) {
        if (!isCamp(camp)) {
            return null;
        }
        for (Feud feud : Feuds.book(level).feuds) {
            if (feud.stage == Feud.Stage.BATTLE && (feud.camp(1).equals(camp) || feud.camp(-1).equals(camp))) {
                return feud;
            }
        }
        return null;
    }

    /** Läuft die Schlacht dieser Seite noch? (Übriggebliebene einer beendeten lösen sich auf.) */
    public static boolean underway(ServerLevel level, UUID camp) {
        return of(level, camp) != null;
    }

    private static int side(UUID camp) {
        return (camp.getMostSignificantBits() & 1L) == 1L ? 1 : -1;
    }

    /** Wer hinter diesem Wesen steht: der Spieler selbst oder der Herr eines Soldaten oder Drachen. */
    private static @Nullable UUID master(@Nullable Entity entity) {
        return entity instanceof ServerPlayer player ? player.getUUID() : entity == null ? null : DragonWar.ownerOf(entity);
    }

    /** Kämpft dieses Wesen (Spieler, Soldat, Drache) in der Schlacht gegen diesen Krieger? */
    public static boolean hates(ServerLevel level, @Nullable UUID camp, @Nullable Entity entity) {
        UUID player = master(entity);
        Feud feud = player == null ? null : of(level, camp);
        return feud != null && feud.charged && feud.side(player) == -side(camp);
    }

    /** Steht dieses Wesen auf der Seite dieses Kriegers? */
    public static boolean friends(ServerLevel level, @Nullable UUID camp, @Nullable Entity entity) {
        UUID player = master(entity);
        Feud feud = player == null ? null : of(level, camp);
        return feud != null && feud.side(player) == side(camp);
    }

    /**
     * Ein Spieler (oder einer seiner Leute) schlägt nach einem Krieger. Der erste Hieb entscheidet, auf wessen Seite er kämpft; die eigenen Leute trifft er nicht – außer er schleicht:
     * Dann ist es Verrat. {@code false}: Der Hieb gilt nicht.
     */
    public static boolean strikes(ServerLevel level, RealmWarriorEntity victim, @Nullable Entity by) {
        UUID player = master(by);
        Feud feud = player == null ? null : of(level, victim.raid());
        if (feud == null) {
            return true;
        }
        int hit = side(victim.raid());
        if (!(level.getPlayerByUUID(player) instanceof ServerPlayer lord) || lord.isSpectator()) {
            return feud.side(player) != hit;
        }
        if (feud.side(player) == hit && !(by == lord && lord.isShiftKeyDown())) {
            return false;
        }
        if (feud.side(player) != -hit) {
            feud.sides.put(player, -hit);
            lord.sendSystemMessage(Component.translatable("feud.kingdomsatwar.sided", feud.realm(-hit).displayName()).withStyle(ChatFormatting.GOLD));
            Feuds.save(level);
        }
        if ((feud.paid.getOrDefault(player, 0) & Feud.bit(hit)) != 0) {
            Feuds.betrayed(level, feud, lord, hit);
        }
        return true;
    }

    static void forget(Feud feud) {
        BattleActs.forget(feud);
        ServerBossEvent bar = BARS.remove(feud.id);
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }

    public static void reset() {
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
        BattleActs.reset();
    }

    /** So viele Krieger je Seite verträgt der Server gerade. */
    private static int front(ServerLevel level) {
        long nanos = level.getServer().getAverageTickTimeNanos();
        return nanos > 44_000_000L ? FRONT_SLOW : nanos > 26_000_000L ? FRONT_BUSY : FRONT;
    }

    // =====================================================================================
    // Aufmarsch
    // =====================================================================================

    /** Beide Heere treten an. {@code false}: Hier ist kein Platz dafür. */
    static boolean draw(ServerLevel level, Feud feud, int size) {
        if (feud.field == null) {
            return false;
        }
        feud.size = size;
        feud.leftA = size;
        feud.leftB = size;
        feud.fallenA = 0;
        feud.fallenB = 0;
        feud.charged = false;
        feud.menA.clear();
        feud.menB.clear();
        feud.deeds.clear();
        feud.stage = Feud.Stage.BATTLE;                                                      // (ab jetzt gehören ihre Kennungen zu einer laufenden Schlacht)
        int front = front(level);
        int came = 0;
        BattleActs.Scene scene = BattleActs.open(feud, BattleActs.begin(level, feud, 1), BattleActs.begin(level, feud, -1));
        for (int side : new int[] {1, -1}) {
            List<RealmWarriorEntity> men = column(level, feud, side, Math.min(front, size), scene.back[side > 0 ? 0 : 1]);
            BattleActs.enlist(scene, men);
            came += men.size();
        }
        if (feud.menA.size() < 4 || feud.menB.size() < 4) {
            for (RealmWarriorEntity man : men(level, feud, 0)) {
                man.discard();
            }
            forget(feud);
            feud.stage = Feud.Stage.MARCH;
            return false;
        }
        horns(level, feud, ModSounds.TROOP_HORN_ADVANCE.get());
        KingdomsAtWar.LOGGER.info("Feldschlacht {} gegen {} bei {}: {} Krieger sind aufmarschiert", feud.a.id(), feud.b.id(), feud.field.toShortString(), came);
        return true;
    }

    /** Die nächsten Krieger dieser Seite, angetreten wie in {@link BattleActs#lineup}: vorn die Schilde, dahinter die Schützen, Hauptmann und Banner vor der Mitte. */
    private static List<RealmWarriorEntity> column(ServerLevel level, Feud feud, int side, int count, double back) {
        Realm realm = feud.realm(side);
        int want = Math.min(count, side > 0 ? feud.leftA : feud.leftB);
        List<RealmWarriorEntity> men = new ArrayList<>();
        if (want <= 0) {
            return men;
        }
        List<WarriorRole> roles = new ArrayList<>(Muster.troop(realm, want, 3, WarLessons.Lesson.NONE, level.getRandom()));
        roles.removeIf(role -> role == WarriorRole.CHARIOT || role == WarriorRole.DRAGON_RIDER || role == WarriorRole.ASSASSIN);
        // Feuer und Zauber nur vereinzelt: Hier sollen Schilde und Klingen entscheiden, nicht ein brennender Haufen
        int hot = 0;
        for (int i = 0; i < roles.size(); i++) {
            if ((roles.get(i) == WarriorRole.FIREPOT || roles.get(i) == WarriorRole.BATTLEMAGE) && ++hot > Math.max(1, want / 16)) {
                roles.set(i, WarriorRole.FOOTMAN);
            }
        }
        BattleActs.Frame frame = BattleActs.Frame.of(feud, side);
        List<BattleActs.Slot> slots = BattleActs.lineup(roles);
        float yaw = frame.yaw();
        for (int i = 0; i < roles.size(); i++) {
            WarriorRole role = roles.get(i);
            Vec3 at = frame.at(back + slots.get(i).back(), slots.get(i).off());
            BlockPos ground = ground(level, BlockPos.containing(at));
            if (ground == null) {
                continue;
            }
            RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.EVENT);
            if (man == null) {
                continue;
            }
            man.setRealm(realm);
            man.snapTo(at.x, ground.getY(), at.z, yaw, 0.0f);
            man.setYBodyRot(yaw);
            man.setYHeadRot(yaw);
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), EntitySpawnReason.EVENT, null);
            man.setRealm(realm);
            man.joinRaid(feud.camp(side), ground);
            man.setPersistenceRequired();
            level.addFreshEntityWithPassengers(man);
            feud.men(side).add(man.getUUID());
            men.add(man);
        }
        if (side > 0) {
            feud.leftA -= want;
        } else {
            feud.leftB -= want;
        }
        return men;
    }

    static @Nullable BlockPos ground(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.isPositionEntityTicking(pos)) {
            return null;
        }
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
        var below = level.getBlockState(top.below());
        if (!below.getFluidState().isEmpty() || below.getCollisionShape(level, top.below()).isEmpty()) {
            return null;
        }
        return top;
    }

    /** Die lebenden Krieger einer Seite (0: beide), die gerade geladen sind. */
    static List<RealmWarriorEntity> men(ServerLevel level, Feud feud, int side) {
        List<RealmWarriorEntity> out = new ArrayList<>();
        for (int s : side == 0 ? new int[] {1, -1} : new int[] {side}) {
            for (UUID id : feud.men(s)) {
                if (level.getEntity(id) instanceof RealmWarriorEntity man && man.isAlive()) {
                    out.add(man);
                }
            }
        }
        return out;
    }

    // =====================================================================================
    // Der Kampf
    // =====================================================================================

    /** Die Hörner rufen zum Sturm: Jeder sucht sich einen Gegner. */
    static void charge(ServerLevel level, Feud feud) {
        feud.charged = true;
        feud.drawn = level.getGameTime();
        Feuds.save(level);
        for (int side : new int[] {1, -1}) {
            List<RealmWarriorEntity> foes = men(level, feud, -side);
            for (RealmWarriorEntity man : men(level, feud, side)) {
                foes.stream().min(Comparator.comparingDouble(man::distanceToSqr)).ifPresent(man::setTarget);
                man.setRaidGoal(feud.field);
            }
        }
        horns(level, feud, ModSounds.TROOP_HORN_CHARGE.get());
        for (ServerPlayer player : audience(level, feud, NEAR)) {
            if (io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(8, 60, 16));
                player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("feud.kingdomsatwar.battle.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
                player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("feud.kingdomsatwar.battle.subtitle", feud.a.shortName(), feud.b.shortName()).withStyle(ChatFormatting.GOLD)));
            }
            if (feud.side(player.getUUID()) == 0) {
                player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.battle.hint").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    /** Einmal in der Sekunde, solange jemand in der Nähe ist. {@code 1}/{@code −1}: Diese Seite hat gewonnen. */
    static int second(ServerLevel level, Feud feud) {
        List<RealmWarriorEntity> menA = men(level, feud, 1);
        List<RealmWarriorEntity> menB = men(level, feud, -1);
        bar(level, feud, feud.leftA + menA.size(), feud.leftB + menB.size());
        if (!feud.charged) {
            return 0;
        }
        int standA = feud.leftA + (int) menA.stream().filter(FieldBattle::fights).count();
        int standB = feud.leftB + (int) menB.stream().filter(FieldBattle::fights).count();
        // Nachschub: Lichten sich die Reihen, rückt die nächste Kolonne nach
        for (int side : new int[] {1, -1}) {
            int left = side > 0 ? feud.leftA : feud.leftB;
            int here = side > 0 ? menA.size() : menB.size();
            if (left > 0 && here <= Math.max(8, front(level) * 3 / 5)) {
                List<RealmWarriorEntity> fresh = column(level, feud, side, Math.min(12, left), BattleActs.begin(level, feud, side));
                if (!fresh.isEmpty()) {
                    BattleActs.relieve(level, feud, side, fresh);
                    level.playSound(null, fresh.getFirst().blockPosition(), ModSounds.TROOP_HORN_CHARGE.get(), SoundSource.HOSTILE, 6.0f, side > 0 ? 0.92f : 1.06f);
                }
            }
        }
        // wer keinen Gegner hat, sucht sich einen
        for (RealmWarriorEntity man : menA) {
            seek(man, menB);
        }
        for (RealmWarriorEntity man : menB) {
            seek(man, menA);
        }
        int broken = Math.max(2, Math.round(feud.size * 0.16f));
        if (standA <= broken && standB > standA) {
            return -1;
        }
        if (standB <= broken && standA > standB) {
            return 1;
        }
        return 0;
    }

    private static boolean fights(RealmWarriorEntity man) {
        return !man.isPanicking() && !man.hasYielded();
    }

    /** Er nimmt sich den nächsten Gegner vor: sobald er keinen hat, seiner davonläuft oder ein anderer viel näher ist. */
    private static void seek(RealmWarriorEntity man, List<RealmWarriorEntity> foes) {
        if (!fights(man) || man.mind() != null && man.mind().duels()) {
            return;
        }
        LivingEntity target = man.getTarget();
        boolean has = target != null && target.isAlive() && !(target instanceof RealmWarriorEntity other && !fights(other));
        if (has && !(target instanceof RealmWarriorEntity)) {
            return;                                                                          // (er kämpft mit einem Spieler oder dessen Leuten)
        }
        RealmWarriorEntity best = null;
        double near = has ? man.distanceToSqr(target) * 0.35 : Double.MAX_VALUE;
        for (RealmWarriorEntity foe : foes) {
            double d = man.distanceToSqr(foe);
            if (d < near && fights(foe)) {
                near = d;
                best = foe;
            }
        }
        if (best != null) {
            man.setTarget(best);
        }
    }

    /** Vor dem Sturm: Sie schlagen auf die Schilde, die Trommeln gehen, die Banner werden geschwenkt. */
    static void prelude(ServerLevel level, Feud feud) {
        List<RealmWarriorEntity> men = men(level, feud, 0);
        for (int i = 0; i < 4 && !men.isEmpty(); i++) {
            RealmWarriorEntity man = men.get(level.getRandom().nextInt(men.size()));
            if (man.fighter() != null) {
                man.fighter().gesture("jubelt");
            }
        }
        if (level.getRandom().nextInt(4) == 0 && !men.isEmpty()) {
            RealmWarriorEntity man = men.get(level.getRandom().nextInt(men.size()));
            level.playSound(null, man.blockPosition(), ModSounds.TROOP_SHIELDS.get(), SoundSource.HOSTILE, 2.5f, 0.9f + level.getRandom().nextFloat() * 0.2f);
        }
    }

    /** Wer im Getümmel fällt, ohne dass ein Spieler daran beteiligt war, lässt nichts fallen: Was vom Heer übrig bleibt, liegt danach auf dem Feld. */
    @SubscribeEvent
    static void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (event.getEntity() instanceof RealmWarriorEntity man && isCamp(man.raid()) && !event.isRecentlyHit()) {
            event.setCanceled(true);
        }
    }

    /** Die Schlacht ist entschieden: Die Sieger jubeln, die Geschlagenen laufen davon. */
    static void end(ServerLevel level, Feud feud, int winner) {
        List<RealmWarriorEntity> victors = men(level, feud, winner);
        for (RealmWarriorEntity man : men(level, feud, -winner)) {
            man.setTarget(null);
            man.courage().panic(level, 400);
        }
        BlockPos field = feud.field;
        for (RealmWarriorEntity man : victors) {
            man.setTarget(null);
            if (man.fighter() != null) {
                man.fighter().order(null);
                man.fighter().gesture("jubelt");
            }
        }
        if (!victors.isEmpty()) {
            io.github.sirschrolli.kingdomsatwar.war.captain.Captains.triumph(level, victors, feud.id);
        }
        double a = Math.toRadians(feud.toward);
        for (int side : new int[] {1, -1}) {
            Vec3 back = Vec3.atBottomCenterOf(field).subtract(new Vec3(Math.cos(a), 0.0, Math.sin(a)).scale(side * 90.0));
            for (RealmWarriorEntity man : men(level, feud, side)) {
                man.goHome(BlockPos.containing(back));
            }
        }
        horns(level, feud, ModSounds.TROOP_HORN_RETREAT.get());
        forget(feud);
        feud.menA.clear();
        feud.menB.clear();
    }

    /** Niemand ist mehr da: Alle verschwinden, die Schlacht wird aus der Ferne entschieden. */
    static void disband(ServerLevel level, Feud feud) {
        for (RealmWarriorEntity man : men(level, feud, 0)) {
            man.discard();
        }
        forget(feud);
        feud.menA.clear();
        feud.menB.clear();
        feud.charged = false;
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof RealmWarriorEntity man) || !(man.level() instanceof ServerLevel level) || man.raid() == null) {
            return;
        }
        Feud feud = of(level, man.raid());
        if (feud == null) {
            return;
        }
        int side = side(man.raid());
        if (feud.men(side).remove(man.getUUID())) {
            if (side > 0) {
                feud.fallenA++;
            } else {
                feud.fallenB++;
            }
        }
        UUID player = master(event.getSource().getEntity());
        if (player != null) {
            feud.deeds.merge(player, man.role() == WarriorRole.CAPTAIN ? 5 : 1, Integer::sum);
        }
        Battlefields.fell(level, feud, man);
    }

    // =====================================================================================
    // Anzeige und Klang
    // =====================================================================================

    static List<ServerPlayer> audience(ServerLevel level, Feud feud, double radius) {
        List<ServerPlayer> out = new ArrayList<>();
        if (feud.field == null) {
            return out;
        }
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - feud.field.getX();
            double dz = player.getZ() - feud.field.getZ();
            if (dx * dx + dz * dz < radius * radius) {
                out.add(player);
            }
        }
        return out;
    }

    /** Eine Leiste für beide: Wie viele noch stehen, und wem das Feld gehört. */
    private static void bar(ServerLevel level, Feud feud, int here, int there) {
        ServerBossEvent bar = BARS.computeIfAbsent(feud.id, id -> new ServerBossEvent(id, Component.empty(), feud.a.barColor(), BossEvent.BossBarOverlay.NOTCHED_20));
        bar.setName(Component.translatable("feud.kingdomsatwar.bar", feud.a.shortName(), here, there, feud.b.shortName()));
        bar.setProgress(Mth.clamp(here / (float) Math.max(1, here + there), 0.0f, 1.0f));
        List<ServerPlayer> near = audience(level, feud, 110.0);
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
            if (!near.contains(player)) {
                bar.removePlayer(player);
            }
        }
        near.forEach(bar::addPlayer);
    }

    /** Hörner, die man weit hört: auf dem Feld laut, in der Ferne gedämpft. */
    static void horns(ServerLevel level, Feud feud, net.minecraft.sounds.SoundEvent sound) {
        if (feud.field != null) {
            level.playSound(null, feud.field, sound, SoundSource.HOSTILE, 10.0f, 0.95f);
            Feuds.far(level, feud);
        }
    }
}
