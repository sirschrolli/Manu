package io.github.sirschrolli.kingdomsatwar.tourney;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.knight.MountedCombat;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Ablauf einer Tjost (seit 3.0.5) – jeden Tick an der Turniertafel:
 * <ol>
 *     <li>Der Ritter reitet in die Schranken an sein Ende ({@link Tourney.Phase#ENTER}).</li>
 *     <li>Er wartet, bis der Spieler am anderen Ende bereit ist – zu Pferd, die Lanze in der Hand, neben der Schranke, auf der
 *     anderen Seite als er (sonst wendet er um das Ende der Schranke auf die andere Seite).</li>
 *     <li>Drei, zwei, eins – los: Beide sprengen an. Der Ritter legt die Lanze ein und zielt auf den Spieler.</li>
 *     <li>Trifft der Spieler mit eingelegter Lanze, zählt der Herold: ein Treffer am Schild einen Punkt, gebrochen (im Galopp, ab
 *     {@value #GALLOP} Blöcken je Sekunde) zwei, am Helm einen mehr; zu langsam (unter {@value #MIN_SPEED}) zählt er nicht. Ein
 *     Meisterstoß (drei Punkte) kann den Ritter aus dem Sattel heben – dann ist die Tjost gewonnen.</li>
 *     <li>Wo sie aneinander vorbei sind, stößt der Ritter: Wie oft und wie gut er trifft, hängt von seinem Ruhm ab; ein Schild in der
 *     anderen Hand fängt einen Punkt ab und hält einen fast im Sattel. Die Lanzen sind stumpf: Ein Stoß tut weh, tötet aber nicht.</li>
 *     <li>Nach drei Gängen gewinnt, wer mehr Punkte hat; bei Gleichstand wird weiter geritten, nach {@value #MAX_PASSES} Gängen
 *     entscheiden die Richter für den Ritter.</li>
 * </ol>
 */
public final class Joust {
    /** Unter dieser eigenen Geschwindigkeit (Blöcke je Sekunde) zählt ein Treffer nicht; ab {@value #GALLOP} bricht die Lanze. */
    public static final float MIN_SPEED = 4.0f;
    public static final float GALLOP = 8.0f;
    /** So nah (Blöcke) muss die Blicklinie an der Mitte seines Helms vorbeigehen, damit der Stoß den Helm trifft. */
    public static final double HELM = 0.42;
    /** So viele Ticks Weg des Ritters zählen beim Zielen mit (so lange braucht sein Bild zum Spieler höchstens). */
    static final int TRAIL = 5;
    /** So weit (quer zur Blicklinie) darf der Stoß an ihm vorbeigehen und trifft noch (Blöcke), vom Helm bis zum Sattel. */
    static final double BODY = 0.55;
    static final double BODY_LOW = 1.15;
    /** Drei Gänge, bei Gleichstand bis höchstens sechs. */
    public static final int PASSES = 3;
    public static final int MAX_PASSES = 6;
    /** Ticks: Drei, zwei, eins; nach dem Treffpunkt hebt er die Lanze; die Verkündung nach der Tjost. */
    static final int COUNTDOWN = 60;
    static final int COUCH_AT = 4;
    static final int RAISE_AFTER = 14;
    static final int RESULT_TICKS = 120;
    /** So lange darf der Spieler fort sein (weiter als {@value #AWAY_RANGE} Blöcke), dann hat er aufgegeben. */
    static final int AWAY_LIMIT = 300;
    static final double AWAY_RANGE = 64.0;
    /** So weit hinter seinem Ende erscheint der Ritter und reitet ein. */
    static final double ENTER_FROM = 12.0;
    /** Geschwindigkeiten (Blöcke je Tick): im Trab beim Wenden und Einreiten, im Ansturm (je nach Übung) und wie schnell er antritt. */
    static final float TROT = 0.2f;
    static final float ENTER_SPEED = 0.25f;
    static final double CHARGE_MIN = 0.40;
    static final double CHARGE_SKILL = 0.10;
    static final double ACCELERATION = 0.06;

    /** Nur für Vorführungen: Ein Meisterstoß hebt den Ritter immer aus dem Sattel. */
    public static volatile boolean alwaysUnhorse;

    private Joust() {}

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    static void tick(ServerLevel level, TourneyBoardBlockEntity board, Tourney t) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(t.player);
        boolean present = player != null && player.isAlive() && player.level() == level
                && player.position().distanceTo(t.lists.center()) < AWAY_RANGE;
        if (t.phase != Tourney.Phase.RESULT) {
            t.away = present ? 0 : t.away + 1;
            if (t.away > AWAY_LIMIT || player != null && player.isDeadOrDying()) {
                Tournament.forfeit(level, board, t, player);
                return;
            }
        }
        if (!level.isLoaded(net.minecraft.core.BlockPos.containing(t.lists.center()))) {
            return;
        }
        TourneyKnightEntity knight = t.knight == null ? null : level.getEntity(t.knight) instanceof TourneyKnightEntity k ? k : null;
        Mob horse = t.horse == null ? null : level.getEntity(t.horse) instanceof Mob h ? h : null;
        if (t.knight != null && (knight == null || horse == null) && t.phase != Tourney.Phase.RESULT) {
            // Ritter oder Ross sind fort (oder noch nicht geladen): nach einer Weile kommt der Ritter neu in die Schranken
            if (++t.missing > 60) {
                if (knight != null) {
                    knight.vanish(level);
                }
                t.knight = null;
                t.horse = null;
                t.missing = 0;
                t.phase = Tourney.Phase.ENTER;
                t.route = null;
            }
            return;
        }
        t.missing = 0;
        if (present) {
            Tournament.bar(level, board, t, player);
        }
        switch (t.phase) {
            case ENTER -> enter(level, board, t, player, knight, horse);
            case READY -> ready(level, board, t, player, knight, horse);
            case SWITCH, TURN -> {
                if (horse != null && follow(t, horse, knight)) {
                    t.phase = Tourney.Phase.READY;
                    t.timer = 0;
                }
            }
            case COUNTDOWN -> countdown(level, t, player, knight, horse);
            case CHARGE -> charge(level, board, t, player, knight, horse);
            case RESULT -> result(level, board, t, player, knight, horse);
        }
        t.timer++;
    }

    // =====================================================================================
    // Einreiten und Warten
    // =====================================================================================

    private static void enter(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player,
            @Nullable TourneyKnightEntity knight, @Nullable Mob horse) {
        Lists lists = t.lists;
        if (knight == null) {
            if (player == null) {
                return;
            }
            Ranking ranking = Ranking.of(level.getServer());
            Ranking.Entry entry = ranking.get(t.opponent());
            if (entry == null) {
                Tournament.abort(level, board, "tourney.kingdomsatwar.aborted.board");
                return;
            }
            // der Ritter kommt am Ende herein, das vom Spieler weiter weg ist, auf der Seite gegenüber
            t.npcEnd = 1 - lists.nearerEnd(player.position());
            double side = lists.side(player.position());
            t.npcSide = side > 0.3 ? -1 : 1;
            int out = Lists.out(t.npcEnd);
            Vec3 from = lists.at(lists.stand(t.npcEnd) + out * ENTER_FROM, t.npcSide * Lists.LANE);
            TourneyKnightEntity fresh = TourneyKnightEntity.spawn(level, board.getBlockPos(), entry, from, lists.yaw(-out));
            if (fresh == null || fresh.horse() == null) {
                return;
            }
            t.knight = fresh.getUUID();
            t.horse = fresh.horse().getUUID();
            t.route = new ArrayList<>(List.of(new Vec2((float) lists.stand(t.npcEnd), (float) (t.npcSide * Lists.LANE))));
            t.routeIndex = 0;
            t.routeSpeed = ENTER_SPEED;
            t.timer = 0;
            Tournament.herald(level, t, Component.translatable(t.round == Tourney.ROUNDS - 1 ? "tourney.kingdomsatwar.herald.final"
                    : "tourney.kingdomsatwar.herald.enter", t.round + 1, entry.displayName()));
            level.playSound(null, from.x, from.y + 1.0, from.z, ModSounds.ROBBER_KNIGHT_HORN.get(), SoundSource.NEUTRAL, 0.5f, 1.25f);
            return;
        }
        if (horse == null) {
            return;
        }
        if (t.route == null) {
            // nach dem Laden: auf geradem Weg an sein Ende
            t.route = new ArrayList<>(List.of(new Vec2((float) lists.stand(t.npcEnd), (float) (t.npcSide * Lists.LANE))));
            t.routeIndex = 0;
            t.routeSpeed = ENTER_SPEED;
        }
        if (follow(t, horse, knight)) {
            t.phase = Tourney.Phase.READY;
            t.timer = 0;
        }
    }

    /** Was dem Spieler noch fehlt, um anzureiten. */
    enum Readiness {
        READY, NOT_MOUNTED, NO_LANCE, WRONG_END, BESIDE
    }

    /** Ist der Spieler am Ende {@code end} bereit (zu Pferd, die Lanze in der Hand, neben der Schranke)? */
    static Readiness readiness(Lists lists, ServerPlayer player, int end) {
        if (!(player.getVehicle() instanceof AbstractHorse)) {
            return Readiness.NOT_MOUNTED;
        }
        if (!player.getMainHandItem().has(DataComponents.KINETIC_WEAPON)) {
            return Readiness.NO_LANCE;
        }
        double beyond = (lists.along(player.position()) - lists.face(end)) * Lists.out(end);
        if (beyond < -4.0 || beyond > 9.0) {
            return Readiness.WRONG_END;
        }
        double side = Math.abs(lists.side(player.position()));
        if (side < 0.6 || side > 5.0) {
            return Readiness.BESIDE;
        }
        return Readiness.READY;
    }

    private static void ready(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player,
            @Nullable TourneyKnightEntity knight, @Nullable Mob horse) {
        Lists lists = t.lists;
        if (horse != null) {
            face(horse, knight, lists.yaw(-Lists.out(t.npcEnd)));
        }
        if (knight != null && knight.isUsingItem()) {
            knight.stopUsingItem();
        }
        if (t.timer % 40 == 0 && !lists.intact(level)) {
            Tournament.abort(level, board, "tourney.kingdomsatwar.aborted.lists");
            return;
        }
        if (player == null) {
            return;
        }
        int end = 1 - t.npcEnd;
        Readiness readiness = readiness(lists, player, end);
        if (readiness == Readiness.READY) {
            int playerSide = lists.side(player.position()) > 0.0 ? 1 : -1;
            if (playerSide == t.npcSide && horse != null) {
                // er wendet um das Ende der Schranke auf die andere Seite
                t.route = uTurn(lists, t.npcEnd, t.npcSide, true);
                t.routeIndex = 0;
                t.routeSpeed = TROT;
                t.npcSide = -t.npcSide;
                t.phase = Tourney.Phase.SWITCH;
                t.timer = 0;
                return;
            }
            t.phase = Tourney.Phase.COUNTDOWN;
            t.timer = -1;   // nach diesem Tick 0: Das Herunterzählen beginnt mit der Drei
            if (knight != null) {
                knight.salute();
            }
            return;
        }
        if (t.timer % 50 == 10) {
            Component hint = switch (readiness) {
                case NOT_MOUNTED -> Component.translatable("tourney.kingdomsatwar.hint.mount");
                case NO_LANCE -> Component.translatable("tourney.kingdomsatwar.hint.lance");
                case WRONG_END -> Component.translatable("tourney.kingdomsatwar.hint.end",
                        Component.translatable("tourney.kingdomsatwar.dir." + compass(lists, end)));
                case BESIDE -> Component.translatable("tourney.kingdomsatwar.hint.beside");
                case READY -> Component.empty();
            };
            player.sendOverlayMessage(hint.copy().withStyle(ChatFormatting.GOLD));
        }
    }

    /** In welcher Himmelsrichtung das Ende {@code end} liegt: north, south, west, east. */
    static String compass(Lists lists, int end) {
        if (lists.axis() == net.minecraft.core.Direction.Axis.X) {
            return end == 0 ? "west" : "east";
        }
        return end == 0 ? "north" : "south";
    }

    // =====================================================================================
    // Drei, zwei, eins – los
    // =====================================================================================

    private static void countdown(ServerLevel level, Tourney t, @Nullable ServerPlayer player, @Nullable TourneyKnightEntity knight,
            @Nullable Mob horse) {
        Lists lists = t.lists;
        if (horse != null) {
            face(horse, knight, lists.yaw(-Lists.out(t.npcEnd)));
        }
        if (player == null) {
            return;
        }
        if (readiness(lists, player, 1 - t.npcEnd) != Readiness.READY) {
            player.sendOverlayMessage(Component.translatable("tourney.kingdomsatwar.hint.back").withStyle(ChatFormatting.RED));
            t.phase = Tourney.Phase.READY;
            t.timer = 1;
            return;
        }
        Vec3 center = lists.center();
        if (t.timer == 0 || t.timer == 20 || t.timer == 40) {
            int count = 3 - t.timer / 20;
            title(player, Component.translatable("tourney.kingdomsatwar.pass_title", t.pass + 1).withStyle(ChatFormatting.GOLD),
                    Component.literal(String.valueOf(count)).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), 0, 25, 5);
            level.playSound(null, center.x, center.y + 1.0, center.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1.2f,
                    count == 1 ? 1.2f : 0.9f);
        }
        if (t.timer >= COUNTDOWN) {
            title(player, Component.translatable("tourney.kingdomsatwar.go").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.translatable("tourney.kingdomsatwar.go.sub").withStyle(ChatFormatting.YELLOW), 0, 18, 8);
            level.playSound(null, center.x, center.y + 1.0, center.z, ModSounds.ROBBER_KNIGHT_HORN.get(), SoundSource.NEUTRAL, 0.7f, 1.3f);
            t.phase = Tourney.Phase.CHARGE;
            t.trail.clear();
            t.timer = -1;
            t.npcSpeed = 0.0;
            t.crossed = false;
            t.passPlayer = -1;
            t.passKnight = -1;
        }
    }

    // =====================================================================================
    // Der Ansturm
    // =====================================================================================

    private static void charge(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player,
            @Nullable TourneyKnightEntity knight, @Nullable Mob horse) {
        if (horse == null) {
            return;
        }
        Lists lists = t.lists;
        int dir = -Lists.out(t.npcEnd);
        double stop = lists.turnAt(1 - t.npcEnd);
        double a = lists.along(horse.position());
        double remaining = (stop - a) * dir;
        Ranking.Entry entry = Ranking.of(level.getServer()).get(t.opponent());
        double top = CHARGE_MIN + CHARGE_SKILL * (entry == null ? 0.5f : entry.skill());
        t.npcSpeed = Math.min(top, t.npcSpeed + ACCELERATION);
        if (remaining < 4.0) {
            t.npcSpeed = Math.max(0.1, Math.min(t.npcSpeed, remaining * 0.15 + 0.08));
        }
        double step = Math.min(t.npcSpeed, Math.max(0.0, remaining));
        double next = a + dir * step;
        place(lists, horse, knight, next, t.npcSide * Lists.LANE, lists.yaw(dir));
        if (knight != null && knight.isPassenger()) {
            // wo sein Helm war: Beim Spieler kommt das Bild ein paar Ticks später an – gezielt wird auf das, was er sieht
            t.trail.addFirst(knight.getEyePosition());
            while (t.trail.size() > TRAIL) {
                t.trail.removeLast();
            }
            if (player != null && t.passPlayer < 0 && !t.knightUnhorsed) {
                aimed(level, t, knight, player);
            }
        }
        if (knight != null && knight.isPassenger()) {
            if (t.timer == COUCH_AT) {
                knight.startUsingItem(InteractionHand.MAIN_HAND);
            }
            if (!t.crossed && player != null) {
                // er zielt mit der Lanze auf den Spieler (so weit der Arm reicht)
                knight.getLookControl().setLookAt(player, 30.0f, 30.0f);
                Vec3 eye = knight.getEyePosition();
                Vec3 to = player.getEyePosition().subtract(eye);
                knight.setYHeadRot(Lists.yaw(to.x, to.z));
                knight.setXRot((float) (-Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG));
            } else {
                knight.setYHeadRot(lists.yaw(dir));
                knight.setXRot(0.0f);
            }
        }
        if (!t.crossed && player != null && (lists.along(player.position()) - next) * dir <= 0.0) {
            t.crossed = true;
            t.crossTick = t.timer;
            strike(level, t, entry, knight, player);
        }
        if (t.crossed && t.timer - t.crossTick == RAISE_AFTER && knight != null && knight.isUsingItem()) {
            knight.stopUsingItem();
        }
        if (remaining <= 0.02) {
            if (knight != null && knight.isUsingItem()) {
                knight.stopUsingItem();
            }
            passOver(level, board, t, player, knight, horse);
        }
    }

    /** Wo sie aneinander vorbei sind: der Stoß des Ritters (nach seinem Ruhm; ein Schild hilft). */
    private static void strike(ServerLevel level, Tourney t, Ranking.@Nullable Entry entry, @Nullable TourneyKnightEntity knight,
            ServerPlayer player) {
        t.passKnight = 0;
        if (knight == null || !knight.isPassenger() || t.knightUnhorsed || !(player.getVehicle() instanceof AbstractHorse)) {
            return;
        }
        Lists lists = t.lists;
        double side = lists.side(player.position());
        double lateral = Math.abs(side - t.npcSide * Lists.LANE);
        if (side * t.npcSide > 0.0 || lateral < 1.0 || lateral > 5.5 || Math.abs(player.getY() - knight.getY()) > 2.5) {
            return;
        }
        float skill = entry == null ? 0.5f : entry.skill();
        Component name = knight.getDisplayName();
        Vec3 at = player.position().add(0.0, player.getBbHeight() * 0.7, 0.0);
        if (level.getRandom().nextFloat() >= 0.45f + 0.4f * skill) {
            player.sendOverlayMessage(Component.translatable("tourney.kingdomsatwar.struck.miss", name).withStyle(ChatFormatting.GREEN));
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.NEUTRAL, 0.5f, 1.6f);
            return;
        }
        int points = level.getRandom().nextFloat() < 0.08f + 0.17f * skill ? 3 : level.getRandom().nextFloat() < 0.35f + 0.25f * skill ? 2 : 1;
        boolean shield = player.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS);
        boolean master = points == 3;
        if (shield && points > 1) {
            points--;
        }
        t.passKnight = points;
        level.playSound(null, at.x, at.y, at.z, ModSounds.ROBBER_KNIGHT_LANCE_HIT.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        if (shield) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0f, 0.9f);
        }
        if (points >= 2) {
            level.playSound(null, at.x, at.y, at.z, ModSounds.ROBBER_KNIGHT_LANCE_BREAK.get(), SoundSource.NEUTRAL, 0.9f, 1.0f);
            MountedCombat.splinter(level, at);
        }
        // stumpfe Lanzen: Es tut weh, aber es tötet nicht
        float damage = Math.min(1.0f + points, player.getHealth() - 1.0f);
        if (damage > 0.0f) {
            player.hurtServer(level, level.damageSources().mobAttack(knight), damage);
        }
        String key = shield ? "tourney.kingdomsatwar.struck.shield" : "tourney.kingdomsatwar.struck." + points;
        player.sendOverlayMessage(Component.translatable(key, name, points).withStyle(ChatFormatting.RED));
        if (master && level.getRandom().nextFloat() < (0.25f + 0.25f * skill) * (shield ? 0.4f : 1.0f)) {
            // aus dem Sattel gehoben
            t.playerUnhorsed = true;
            player.stopRiding();
            double push = side > 0.0 ? 0.5 : -0.5;
            Vec3 away = lists.axis() == net.minecraft.core.Direction.Axis.X ? new Vec3(0.0, 0.35, push) : new Vec3(push, 0.35, 0.0);
            player.push(away.x, away.y, away.z);
            player.needsSync = true;
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, MountedCombat.STAGGER_TICKS, 2));
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0f, 0.7f);
            title(player, Component.translatable("tourney.kingdomsatwar.unhorsed").withStyle(ChatFormatting.RED),
                    Component.translatable("tourney.kingdomsatwar.unhorsed.by", name), 2, 40, 12);
        }
    }

    /**
     * Ein Stoß gegen den Turnierritter (aus der Lanze selbst): Ist es der Turnierreiter mit eingelegter Lanze im Ansturm, wertet der
     * Herold ihn (einmal je Gang) – nach Tempo und ob er den Helm traf.
     */
    static void struck(ServerLevel level, TourneyBoardBlockEntity board, TourneyKnightEntity knight, DamageSource source) {
        Tourney t = board.tourney();
        if (t == null || !knight.getUUID().equals(t.knight) || !(source.getEntity() instanceof ServerPlayer player)
                || !player.getUUID().equals(t.player)) {
            return;
        }
        if (t.phase != Tourney.Phase.CHARGE || t.passPlayer >= 0 || t.knightUnhorsed || !source.is(DamageTypes.SPEAR)
                || source.getDirectEntity() != player || !player.isUsingItem() || !player.getUseItem().has(DataComponents.KINETIC_WEAPON)) {
            return;
        }
        if (!(player.getVehicle() instanceof AbstractHorse)) {
            t.passPlayer = 0;
            hit(player, "tourney.kingdomsatwar.hit.on_foot", ChatFormatting.RED);
            return;
        }
        Vec3 head = knight.getEyePosition();
        score(level, t, knight, player, helm(player, t.trail.isEmpty() ? List.of(head) : t.trail), head);
    }

    /**
     * Gezielt: Die eingelegte Lanze zeigt auf ihn, wie der Spieler ihn sieht (wo sein Helm in den letzten Ticks war) – in Reichweite der
     * Lanze, vom Helm bis zum Sattel. So trifft, wer auf das Bild zielt, auch wenn es ein paar Ticks hinterherhinkt.
     */
    private static void aimed(ServerLevel level, Tourney t, TourneyKnightEntity knight, ServerPlayer player) {
        ItemStack lance = player.getUseItem();
        KineticWeapon kinetic = lance.get(DataComponents.KINETIC_WEAPON);
        if (!player.isUsingItem() || kinetic == null || player.getTicksUsingItem() < kinetic.delayTicks()
                || !(player.getVehicle() instanceof AbstractHorse)) {
            return;
        }
        AttackRange range = player.getAttackRangeWith(lance);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (Vec3 head : t.trail) {
            double along = head.subtract(eye).dot(look);
            if (along < range.minReach() || along > range.maxReach()) {
                continue;
            }
            Vec3 closest = eye.add(look.scale(along));
            double below = head.y - closest.y;
            double across = Math.sqrt((closest.x - head.x) * (closest.x - head.x) + (closest.z - head.z) * (closest.z - head.z));
            if (across <= BODY && below >= -0.35 && below <= BODY_LOW) {
                score(level, t, knight, player, helm(player, t.trail), knight.getEyePosition());
                return;
            }
        }
    }

    /** Der Herold wertet den Stoß: Punkte, Splitter und Klang, die Wertung im Bild; ein Meisterstoß kann aus dem Sattel heben. */
    private static void score(ServerLevel level, Tourney t, TourneyKnightEntity knight, ServerPlayer player, boolean helm, Vec3 head) {
        Vec3 motion = KineticWeapon.getMotion(player);
        double speed = player.getLookAngle().dot(motion) > 0.0 ? motion.horizontalDistance() : 0.0;
        int points = score(speed, helm);
        t.passPlayer = points;
        Vec3 at = helm ? head : knight.position().add(0.0, knight.getBbHeight() * 0.55, 0.0);
        level.playSound(null, at.x, at.y, at.z, points == 0 ? SoundEvents.SHIELD_BLOCK.value() : ModSounds.ROBBER_KNIGHT_LANCE_HIT.get(),
                SoundSource.PLAYERS, 1.0f, points == 0 ? 0.7f : 1.05f);
        if (points >= 2) {
            level.playSound(null, at.x, at.y, at.z, ModSounds.ROBBER_KNIGHT_LANCE_BREAK.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            MountedCombat.splinter(level, at);
        }
        if (points == 3) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0f, 1.0f);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 18, 0.3, 0.3, 0.3, 0.3);
        }
        String key = points == 0 ? "weak" : points == 1 ? "shield" : points == 3 ? "master" : helm ? "helm" : "broken";
        hit(player, "tourney.kingdomsatwar.hit." + key, points == 0 ? ChatFormatting.RED : points == 3 ? ChatFormatting.GOLD : ChatFormatting.YELLOW);
        Ranking.Entry entry = Ranking.of(level.getServer()).get(t.opponent());
        float skill = entry == null ? 0.5f : entry.skill();
        if (points == 3 && (alwaysUnhorse || level.getRandom().nextFloat() < unhorseChance(skill))) {
            unhorse(level, t, knight, player);
        }
    }

    /** Die Punkte für einen Stoß: zu langsam keiner, sonst einer, im Galopp einer mehr, am Helm noch einer. */
    public static int score(double speed, boolean helm) {
        if (speed < MIN_SPEED) {
            return 0;
        }
        return 1 + (speed >= GALLOP ? 1 : 0) + (helm ? 1 : 0);
    }

    /** Wie leicht ein Meisterstoß diesen Ritter aus dem Sattel hebt (die geübten halten sich besser). */
    public static float unhorseChance(float skill) {
        return 0.5f - 0.3f * skill;
    }

    /** Geht die Blicklinie des Spielers nah genug an der Mitte des Helms vorbei (wo er ist oder eben noch war)? */
    static boolean helm(ServerPlayer player, java.util.Collection<Vec3> heads) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (Vec3 at : heads) {
            Vec3 head = at.add(0.0, 0.05, 0.0);
            double along = head.subtract(eye).dot(look);
            if (along > 0.0 && eye.add(look.scale(along)).distanceTo(head) <= HELM) {
                return true;
            }
        }
        return false;
    }

    /** Der Ritter fliegt aus dem Sattel: Er landet neben seinem Ross und sinkt auf ein Knie; das Ross läuft weiter. */
    static void unhorse(ServerLevel level, Tourney t, TourneyKnightEntity knight, @Nullable ServerPlayer player) {
        t.knightUnhorsed = true;
        if (knight.isUsingItem()) {
            knight.stopUsingItem();
        }
        knight.stopRiding();
        Lists lists = t.lists;
        double push = lists.side(knight.position()) > 0.0 ? 0.3 : -0.3;
        Vec3 away = lists.axis() == net.minecraft.core.Direction.Axis.X ? new Vec3(0.0, 0.25, push) : new Vec3(push, 0.25, 0.0);
        knight.setDeltaMovement(away);
        knight.needsSync = true;
        knight.setFallen(true);
        Vec3 at = knight.position().add(0.0, 1.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.0f, 0.6f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0f, 0.7f);
        if (player != null) {
            title(player, Component.translatable("tourney.kingdomsatwar.master").withStyle(ChatFormatting.GOLD),
                    Component.translatable("tourney.kingdomsatwar.knight_unhorsed", knight.getDisplayName()).withStyle(ChatFormatting.YELLOW),
                    0, 45, 12);
            Achievements.grant(player, "kingdoms/unhorse");
        }
    }

    private static void hit(ServerPlayer player, String key, ChatFormatting color) {
        title(player, Component.empty(), Component.translatable(key).withStyle(color), 0, 30, 10);
    }

    // =====================================================================================
    // Nach dem Gang
    // =====================================================================================

    private static void passOver(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player,
            @Nullable TourneyKnightEntity knight, Mob horse) {
        int pp = Math.max(0, t.passPlayer);
        int pk = Math.max(0, t.passKnight);
        t.scorePlayer += pp;
        t.scoreKnight += pk;
        Boolean won = null;
        boolean judges = false;
        if (t.knightUnhorsed || t.playerUnhorsed) {
            won = t.knightUnhorsed && !t.playerUnhorsed || t.knightUnhorsed && pp > pk;
        } else if (t.pass + 1 >= PASSES && t.scorePlayer != t.scoreKnight) {
            won = t.scorePlayer > t.scoreKnight;
        } else if (t.pass + 1 >= MAX_PASSES) {
            won = false;
            judges = true;
        }
        Ranking.Entry entry = Ranking.of(level.getServer()).get(t.opponent());
        Component name = entry == null ? Component.literal("?") : entry.displayName();
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("tourney.kingdomsatwar.pass_summary", t.pass + 1, pp, name, pk,
                    t.scorePlayer, t.scoreKnight).withStyle(ChatFormatting.WHITE));
        }
        if (won != null) {
            Tournament.boutOver(level, board, t, player, knight, won, judges);
            return;
        }
        // weiter: Er wendet um das Ende der Schranke auf die andere Seite und wartet dort
        t.pass++;
        t.npcEnd = 1 - t.npcEnd;
        t.route = uTurn(t.lists, t.npcEnd, t.npcSide, false);
        t.routeIndex = 0;
        t.routeSpeed = TROT;
        t.npcSide = -t.npcSide;
        t.npcSpeed = 0.0;
        t.phase = Tourney.Phase.TURN;
        t.timer = 0;
    }

    private static void result(ServerLevel level, TourneyBoardBlockEntity board, Tourney t, @Nullable ServerPlayer player,
            @Nullable TourneyKnightEntity knight, @Nullable Mob horse) {
        if (horse != null && t.route != null) {
            follow(t, horse, knight != null && knight.isPassenger() ? knight : null);
        }
        if (t.timer == 40 && horse != null) {
            // er reitet hinaus (sein Ross auch ohne ihn)
            Lists lists = t.lists;
            Vec3 pos = horse.position();
            int end = lists.nearerEnd(pos);
            double side = lists.side(pos);
            t.route = new ArrayList<>(List.of(new Vec2((float) (lists.turnAt(end) + Lists.out(end) * 14.0), (float) side)));
            t.routeIndex = 0;
            t.routeSpeed = ENTER_SPEED;
        }
        if (t.timer >= RESULT_TICKS) {
            if (knight != null) {
                knight.vanish(level);
            } else if (horse != null) {
                horse.discard();
            }
            t.knight = null;
            t.horse = null;
            t.route = null;
            Tournament.nextRound(level, board, t, player);
        }
    }

    // =====================================================================================
    // Reiten
    // =====================================================================================

    /**
     * Die Wende um das Ende {@code end} der Schranke: von der Seite {@code side} hinaus bis hinter das Ende, im Halbkreis um das Ende
     * herum und auf der anderen Seite zurück an den Platz, wo er wartet. {@code fromStand}: Er wartet gerade dort (und reitet erst
     * hinaus).
     */
    static List<Vec2> uTurn(Lists lists, int end, int side, boolean fromStand) {
        List<Vec2> points = new ArrayList<>();
        double turn = lists.turnAt(end);
        int out = Lists.out(end);
        if (fromStand) {
            points.add(new Vec2((float) turn, (float) (side * Lists.LANE)));
        }
        for (int i = 1; i <= 12; i++) {
            double phi = Math.PI * i / 12.0;
            points.add(new Vec2((float) (turn + out * Lists.LANE * Math.sin(phi)), (float) (side * Lists.LANE * Math.cos(phi))));
        }
        points.add(new Vec2((float) lists.stand(end), (float) (-side * Lists.LANE)));
        return points;
    }

    /** Führt das Ross {@code routeSpeed} Blöcke weiter den Weg entlang; {@code true}, wenn es angekommen ist. */
    static boolean follow(Tourney t, Mob horse, @Nullable TourneyKnightEntity knight) {
        if (t.route == null) {
            return true;
        }
        Lists lists = t.lists;
        double a = lists.along(horse.position());
        double s = lists.side(horse.position());
        double step = t.routeSpeed;
        float yaw = horse.getYRot();
        while (step > 1.0E-4 && t.routeIndex < t.route.size()) {
            Vec2 point = t.route.get(t.routeIndex);
            double da = point.x - a;
            double ds = point.y - s;
            double dist = Math.sqrt(da * da + ds * ds);
            if (dist > 1.0E-3) {
                yaw = lists.axis() == net.minecraft.core.Direction.Axis.X ? Lists.yaw(da, ds) : Lists.yaw(ds, da);
            }
            if (dist <= step) {
                a = point.x;
                s = point.y;
                step -= dist;
                t.routeIndex++;
            } else {
                a += da / dist * step;
                s += ds / dist * step;
                step = 0.0;
            }
        }
        place(lists, horse, knight, a, s, Mth.approachDegrees(horse.getYRot(), yaw, 24.0f));
        if (t.routeIndex >= t.route.size()) {
            t.route = null;
            return true;
        }
        return false;
    }

    /** Setzt das Ross an die Stelle ({@code along}, {@code side}) mit der Blickrichtung {@code yaw}; der Ritter schaut mit. */
    static void place(Lists lists, Mob horse, @Nullable TourneyKnightEntity knight, double along, double side, float yaw) {
        Vec3 to = lists.at(along, side);
        horse.setDeltaMovement(to.subtract(horse.position()));
        horse.setPos(to);
        horse.setYRot(yaw);
        horse.setYBodyRot(yaw);
        horse.setYHeadRot(yaw);
        horse.needsSync = true;
        if (knight != null && knight.isPassenger()) {
            knight.setYRot(yaw);
            knight.setYBodyRot(yaw);
            if (!knight.isUsingItem()) {
                knight.setYHeadRot(yaw);
            }
        }
    }

    /** Das Ross dreht sich auf der Stelle zur Blickrichtung {@code yaw}. */
    static void face(Mob horse, @Nullable TourneyKnightEntity knight, float yaw) {
        float now = Mth.approachDegrees(horse.getYRot(), yaw, 12.0f);
        horse.setDeltaMovement(Vec3.ZERO);
        horse.setYRot(now);
        horse.setYBodyRot(now);
        horse.setYHeadRot(now);
        if (knight != null && knight.isPassenger()) {
            knight.setYRot(now);
            knight.setYBodyRot(now);
            knight.setYHeadRot(now);
            knight.setXRot(0.0f);
        }
    }

    static void title(ServerPlayer player, Component title, Component subtitle, int in, int stay, int out) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
    }
}
