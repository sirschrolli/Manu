package io.github.sirschrolli.kingdomsatwar.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.network.DownedPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Aufhelfen (seit 1.0 Beta 18): Wer mit Freunden spielt und fällt, stirbt nicht gleich, sondern liegt eine halbe Minute am Boden. Feinde
 * lassen von ihm ab, er kann nur kriechen – und ein Mitspieler hilft ihm auf, indem er drei Sekunden lang die Benutzen-Taste auf ihm
 * gedrückt hält; solange steht die Uhr still. Dann steht er mit einem knappen Drittel seines Lebens wieder da. Wer nicht warten will,
 * gibt mit gehaltener Schleichen-Taste auf.
 *
 * <p>Es gilt nur, wenn wirklich jemand helfen könnte: ein Mitspieler auf den Beinen, in derselben Welt, höchstens {@value #HELPER_RANGE}
 * Blöcke entfernt und nicht in Fehde. Allein stirbt man wie immer. Ebenso im Nichts, unter einem Einsturz, durch {@code /kill} – und im
 * Kampf gegen einen fremden Spieler, der den Gefallenen auch mit einem Hieb erledigen kann. Totem, Licht der Unsterblichkeit und andere
 * Rettungen kommen vorher. In Dungeons mit dem Segen der Kameradenhilfe geht alles schneller und man hat doppelt so viel Zeit.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Downed {
    /** So lange (Ticks) liegt man am Boden, bevor es zu spät ist. */
    public static final int TIME = 600;
    /** So lange (Ticks) dauert das Aufhelfen. */
    public static final int HELP = 60;
    /** So lange (Ticks) muss man schleichen, um aufzugeben. */
    public static final int GIVE_UP = 40;
    public static final double HELPER_RANGE = 96.0;
    /** So nah muss der Helfer sein. */
    public static final double REACH = 3.5;
    private static final Identifier CRAWL = KingdomsAtWar.id("downed");

    private static final class Fall {
        final DamageSource source;
        /** Kameradenhilfe: der Segen im Dungeon. */
        final boolean blessed;
        final int time;
        int left;
        int help;
        @Nullable UUID helper;
        int touched = -1000;
        int sneaking;
        int alone;

        Fall(DamageSource source, boolean blessed) {
            this.source = source;
            this.blessed = blessed;
            this.time = blessed ? 2 * TIME : TIME;
            this.left = this.time;
        }
    }

    private static final Map<UUID, Fall> FALLS = new ConcurrentHashMap<>();
    /** Wer gerade wirklich stirbt – nicht noch einmal auffangen. */
    private static final Set<UUID> FINISHING = ConcurrentHashMap.newKeySet();
    /** Nur für die Spieltests: Hier soll es gelten. */
    private static boolean trial;

    private Downed() {}

    /** Für die Spieltests: Während {@code work} läuft, gilt das Aufhelfen auch auf dem Testserver. */
    public static void trial(Runnable work) {
        trial = true;
        try {
            work.run();
        } finally {
            trial = false;
        }
    }

    /** Liegt dieser Spieler am Boden? (nur auf dem Server) */
    public static boolean is(Entity entity) {
        return !FALLS.isEmpty() && FALLS.containsKey(entity.getUUID());
    }

    /** Sekunden, die ihm noch bleiben (0: er steht). */
    public static int secondsLeft(ServerPlayer player) {
        Fall fall = FALLS.get(player.getUUID());
        return fall == null ? 0 : Math.max(1, fall.left / 20);
    }

    // =====================================================================================
    // Fallen
    // =====================================================================================

    /**
     * Fängt einen Tod ab, wenn jemand aufhelfen könnte. Gerufen, nachdem alles andere, was vor dem Tod bewahrt, versagt hat
     * ({@code HeroLevel.onPlayerDeath}).
     */
    public static void tryFall(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || !ModServerConfig.HELP_UP.get()) {
            return;
        }
        if (!trial && player.level().getServer() instanceof GameTestServer) {
            return;   // in den Spieltests stehen lauter fremde Spieler nebeneinander – dort gilt es nur, wo es geprüft wird
        }
        if (!catchable(player, event.getSource()) || helpers(player).isEmpty()) {
            return;
        }
        event.setCanceled(true);
        fall(player, event.getSource(), false);
    }

    /** Käme dieser Tod für das Aufhelfen in Frage (kein Nichts, kein Einsturz, kein Hieb eines fremden Spielers)? */
    public static boolean catchable(ServerPlayer player, DamageSource source) {
        if (player.isCreative() || player.isSpectator() || FINISHING.contains(player.getUUID()) || is(player)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(ModDamageTypes.DUNGEON_COLLAPSE)) {
            return false;
        }
        return !(source.getEntity() instanceof Player killer) || killer == player || friends(player, killer.getUUID());
    }

    private static boolean friends(ServerPlayer player, UUID other) {
        return Groups.together(player.getUUID(), other) || PlayerRealms.friends(player.level().getServer(), player.getUUID(), other);
    }

    /** Wer könnte ihm aufhelfen: Mitspieler auf den Beinen, in der Nähe, nicht in Fehde. */
    public static List<ServerPlayer> helpers(ServerPlayer player) {
        List<ServerPlayer> helpers = new ArrayList<>();
        for (ServerPlayer other : player.level().players()) {
            if (other != player && other.isAlive() && !other.isSpectator() && !is(other) && other.distanceToSqr(player) <= HELPER_RANGE * HELPER_RANGE
                    && !PlayerRealms.enemies(player.level().getServer(), player.getUUID(), other.getUUID())) {
                helpers.add(other);
            }
        }
        return helpers;
    }

    /** Der Spieler geht zu Boden. */
    public static void fall(ServerPlayer player, DamageSource source, boolean blessed) {
        ServerLevel level = player.level();
        FALLS.put(player.getUUID(), new Fall(source, blessed));
        player.setHealth(1.0f);
        player.clearFire();
        player.stopRiding();
        player.stopUsingItem();
        player.stopFallFlying();
        player.closeContainer();
        player.setForcedPose(Pose.SWIMMING);
        player.setGlowingTag(true);   // so finden ihn die Freunde auch hinter Wänden
        crawl(player, true);
        calm(player);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0f, 0.6f);
        level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1.0f, 0.5f);
        Component message = Component.translatable("group.kingdomsatwar.downed.fallen", player.getName(), FALLS.get(player.getUUID()).time / 20)
                .withStyle(ChatFormatting.RED);
        for (ServerPlayer other : level.players()) {
            if (other != player && (other.distanceToSqr(player) <= HELPER_RANGE * HELPER_RANGE || Groups.together(player.getUUID(), other.getUUID()))) {
                other.sendSystemMessage(message);
            }
        }
        show(player);
    }

    /** Am Boden kommt man nur kriechend voran und springt nicht. */
    private static void crawl(ServerPlayer player, boolean on) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        for (AttributeInstance attribute : new AttributeInstance[] {speed, jump}) {
            if (attribute != null) {
                attribute.removeModifier(CRAWL);
                if (on) {
                    attribute.addTransientModifier(new AttributeModifier(CRAWL, attribute == speed ? -0.8 : -1.0,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }
        }
    }

    /** Wer ihn im Blick hatte, sucht sich ein anderes Ziel. */
    private static void calm(ServerPlayer player) {
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(40.0), mob -> mob.getTarget() == player)) {
            mob.setTarget(null);
        }
    }

    // =====================================================================================
    // Aufstehen oder sterben
    // =====================================================================================

    private static void stand(ServerPlayer player) {
        FALLS.remove(player.getUUID());
        player.setForcedPose(null);
        player.setGlowingTag(false);
        crawl(player, false);
        show(player);
    }

    /** Ein Mitspieler hilft ihm auf: ein knappes Drittel des Lebens, kurz unverwundbar, damit er aus dem Getümmel kommt. */
    public static void revive(ServerPlayer player, @Nullable ServerPlayer helper) {
        Fall fall = FALLS.get(player.getUUID());
        boolean blessed = fall != null && fall.blessed;
        stand(player);
        ServerLevel level = player.level();
        player.setHealth(Math.min(player.getMaxHealth(), Math.max(6.0f, player.getMaxHealth() * (blessed ? 0.5f : 0.3f))));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 4, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 160, 0, false, false, true));
        level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY(1.0), player.getZ(), 8, 0.4, 0.4, 0.4, 0.0);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY(0.4), player.getZ(), 24, 0.4, 0.5, 0.4, 0.25);
        level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.5f, 1.4f);
        if (helper != null) {
            io.github.sirschrolli.kingdomsatwar.advancement.Tally.add(helper, "group/helped");
            io.github.sirschrolli.kingdomsatwar.advancement.Collector.give(player, "settlement/rescued");
            Component message = Component.translatable("group.kingdomsatwar.downed.revived", helper.getName(), player.getName())
                    .withStyle(ChatFormatting.GREEN);
            for (ServerPlayer other : level.players()) {
                if (other.distanceToSqr(player) <= HELPER_RANGE * HELPER_RANGE || Groups.together(player.getUUID(), other.getUUID())) {
                    other.sendSystemMessage(message);
                }
            }
        }
    }

    /** Zu spät, aufgegeben oder niemand mehr da: Er stirbt an dem, was ihn zu Boden warf. */
    static void finish(ServerPlayer player, @Nullable DamageSource blow) {
        Fall fall = FALLS.get(player.getUUID());
        stand(player);
        DamageSource source = blow != null ? blow : fall != null ? fall.source : player.damageSources().genericKill();
        FINISHING.add(player.getUUID());
        try {
            // die Todesnachricht nennt, woran er fiel (sein Kampf ist inzwischen vielleicht vergessen)
            player.getCombatTracker().recordDamage(source, 1.0f);
            player.setHealth(0.0f);
            player.die(source);
        } finally {
            FINISHING.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (FALLS.isEmpty() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Fall fall = FALLS.get(player.getUUID());
        if (fall == null) {
            return;
        }
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
            stand(player);
            return;
        }
        int now = player.level().getServer().getTickCount();
        ServerPlayer helper = fall.helper == null || now - fall.touched > 9 ? null : player.level().getServer().getPlayerList().getPlayer(fall.helper);
        if (helper != null && canReach(helper, player)) {
            fall.help += fall.blessed ? 3 : 1;
            if (fall.help % 10 == 0) {
                player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.35f,
                        0.8f + fall.help / (float) HELP * 0.8f);
            }
            if (fall.help >= HELP) {
                revive(player, helper);
                return;
            }
        } else {
            fall.helper = null;
            fall.help = Math.max(0, fall.help - 2);
            fall.left--;
        }
        fall.sneaking = player.isShiftKeyDown() ? fall.sneaking + 1 : 0;
        if (now % 20 == 0) {
            calm(player);
            player.level().sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY(0.3), player.getZ(), 1, 0.3, 0.1, 0.3, 0.0);
            fall.alone = helpers(player).isEmpty() ? fall.alone + 1 : 0;
        }
        if (fall.left <= 0 || fall.sneaking >= GIVE_UP || fall.alone >= 3) {
            finish(player, null);
            return;
        }
        if (now % 4 == 0) {
            show(player);
        }
    }

    /** Für die Spieltests: So viel Zeit (Ticks) bleibt ihm noch. */
    public static void hurry(ServerPlayer player, int left) {
        Fall fall = FALLS.get(player.getUUID());
        if (fall != null) {
            fall.left = left;
        }
    }

    private static boolean canReach(ServerPlayer helper, ServerPlayer player) {
        return helper.isAlive() && !is(helper) && helper.level() == player.level() && helper.distanceToSqr(player) <= REACH * REACH;
    }

    /** Zeigt allen in der Nähe (und der Gruppe), wie es um ihn steht. */
    private static void show(ServerPlayer player) {
        Fall fall = FALLS.get(player.getUUID());
        DownedPayload payload = fall == null ? new DownedPayload(player.getUUID(), 0, TIME, 0.0f, 0.0f)
                : new DownedPayload(player.getUUID(), Math.max(1, fall.left), fall.time, fall.help / (float) HELP, fall.sneaking / (float) GIVE_UP);
        for (ServerPlayer other : player.level().players()) {
            if (other == player || other.distanceToSqr(player) < 160.0 * 160.0) {
                ModNetwork.send(other, payload);
            }
        }
    }

    // =====================================================================================
    // Was am Boden gilt
    // =====================================================================================

    /** Ein Mitspieler hält die Benutzen-Taste auf dem Gefallenen: Jeder Klick (alle vier Ticks) hält die Hilfe am Laufen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (FALLS.isEmpty() || !(event.getEntity() instanceof ServerPlayer helper)) {
            return;
        }
        if (is(helper)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if (event.getTarget() instanceof ServerPlayer player && touch(helper, player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Der Helfer packt zu; {@code false}: Da liegt niemand, oder er ist zu weit weg. */
    public static boolean touch(ServerPlayer helper, ServerPlayer player) {
        Fall fall = FALLS.get(player.getUUID());
        MinecraftServer server = player.level().getServer();
        if (fall == null || helper == player || !canReach(helper, player) || PlayerRealms.enemies(server, helper.getUUID(), player.getUUID())) {
            return false;
        }
        if (fall.helper == null || fall.helper.equals(helper.getUUID())) {
            fall.helper = helper.getUUID();
            fall.touched = server.getTickCount();
        }
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDamage(LivingIncomingDamageEvent event) {
        if (FALLS.isEmpty()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof Player && is(attacker) && event.getSource().getDirectEntity() == attacker) {
            event.setCanceled(true);   // wer am Boden liegt, schlägt nicht zu
            return;
        }
        if (!(victim instanceof ServerPlayer player) || !is(player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        event.setCanceled(true);
        if (attacker instanceof ServerPlayer killer && killer != player && !friends(player, killer.getUUID()) && killer.canHarmPlayer(player)) {
            finish(player, event.getSource());
        }
    }

    @SubscribeEvent
    static void onHeal(LivingHealEvent event) {
        if (is(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() != null && is(event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (is(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (is(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (is(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    static void onBreak(PlayerInteractEvent.LeftClickBlock event) {
        if (is(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** Wer sich am Boden liegend abmeldet, entkommt dem Tod nicht (hält nur der Server an, steht er beim nächsten Mal wieder). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && is(player)) {
            if (player.level().getServer().isRunning()) {
                finish(player, null);
            } else {
                stand(player);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        FALLS.clear();
        FINISHING.clear();
    }
}
