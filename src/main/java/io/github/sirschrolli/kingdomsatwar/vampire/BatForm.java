package io.github.sirschrolli.kingdomsatwar.vampire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Fledermausgestalt (seit 2.1.1): Ein Vampir verwandelt sich auf Tastendruck (Standard: N) in eine Fledermaus und
 * zurück.
 * <ul>
 *     <li><b>Klein und flink</b> – halb so groß (passt durch jedes Loch von einem Block), fliegt (ein Sprung hebt ab, Schleichen
 *     sinkt, am Boden krabbelt sie langsam), fällt sanft und nimmt keinen Fallschaden. Nachts fliegt sie schneller.</li>
 *     <li><b>Halbes Leben</b> (seit 2.2) – immer die Hälfte: halb so viele Herzen, und das Leben wird beim Verwandeln halbiert und
 *     beim Zurückverwandeln wieder verdoppelt (ein Treffer zählt so doppelt).</li>
 *     <li><b>Kaum zu sehen</b> – Monster bemerken sie erst aus halber Entfernung, und über ihr steht kein Name.</li>
 *     <li><b>Wehrlos</b> – sie hält nichts, benutzt nichts, schlägt nicht und baut nichts ab oder an.</li>
 *     <li><b>Blut</b> – die Verwandlung kostet einen Blutpunkt, das Fliegen alle {@value #DRAIN_TICKS} Ticks (20 Sekunden)
 *     einen weiteren (den frischesten). Ohne Blut keine Fledermaus.</li>
 *     <li><b>Zerbrechlich</b> – die Sonne, ein Treffer, Wasser, ein Reittier oder der Schlaf zwingen sie zurück in die eigene
 *     Gestalt; wer dabei in der Luft ist, sinkt ein paar Sekunden lang langsam. Danach sammelt sich die Gestalt zwei
 *     Sekunden lang, bevor sie sich wieder verwandeln kann.</li>
 * </ul>
 * Im Kreativmodus kostet die Fledermaus kein Blut, und die Sonne schadet ihr nicht.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class BatForm {
    /** So lange (Ticks) trägt ein Blutpunkt die Fledermaus. */
    public static final int DRAIN_TICKS = 400;
    /** So lange (Ticks) sammelt sich die Gestalt nach der Rückverwandlung. */
    public static final int COOLDOWN_TICKS = 40;
    /** So lange (Ticks) sinkt sanft, wer in der Luft zurückverwandelt wird. */
    public static final int SAFE_FALL_TICKS = 80;
    /** Fluggeschwindigkeit nachts (wie im Kreativmodus, dort 0,05) und sonst. */
    public static final float NIGHT_FLIGHT = 0.045f;
    public static final float DAY_FLIGHT = 0.035f;
    /** Die Größe der Fledermaus (Anteil der eigenen). */
    public static final double SIZE = 0.5;

    static final Identifier SCALE = KingdomsAtWar.id("bat_form_scale");
    static final Identifier FLIGHT = KingdomsAtWar.id("bat_form_flight");
    static final Identifier CRAWL = KingdomsAtWar.id("bat_form_crawl");
    static final Identifier GRAVITY = KingdomsAtWar.id("bat_form_gravity");
    static final Identifier HEALTH = KingdomsAtWar.id("bat_form_health");
    /** Die gewöhnliche Fluggeschwindigkeit der Spieler (Kreativmodus). */
    private static final float DEFAULT_FLIGHT = 0.05f;

    /** Warum die Fledermaus zurückverwandelt wird. */
    public enum Reason {
        CHOICE, SUN, BLOOD, HIT, WATER, MOUNT, SLEEP, GONE;

        /** Text der Meldung (ohne: still). */
        @Nullable String message() {
            return switch (this) {
                case SUN, BLOOD, HIT, WATER -> "message.kingdomsatwar.bat.forced." + this.name().toLowerCase(Locale.ROOT);
                default -> null;
            };
        }
    }

    /**
     * Der Zustand: seit wann (Spielzeit) er Fledermaus ist ({@code -1}: nicht), wann das Fliegen den nächsten Blutpunkt
     * kostet, und ab wann er sich wieder verwandeln kann.
     */
    public record State(long since, long nextDrain, long readyAt) {
        public static final State NONE = new State(-1L, 0L, 0L);
        public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("since").forGetter(State::since),
                Codec.LONG.optionalFieldOf("next_drain", 0L).forGetter(State::nextDrain),
                Codec.LONG.optionalFieldOf("ready_at", 0L).forGetter(State::readyAt)).apply(i, State::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, State::since,
                ByteBufCodecs.VAR_LONG, State::nextDrain,
                ByteBufCodecs.VAR_LONG, State::readyAt,
                State::new);

        public boolean active() {
            return this.since >= 0L;
        }
    }

    private BatForm() {}

    // =====================================================================================
    // Abfragen
    // =====================================================================================

    /** Ist er gerade eine Fledermaus (auf dem Server und im Spiel)? */
    public static boolean isBat(@Nullable Entity entity) {
        return entity instanceof Player player && player.getData(ModAttachments.BAT_FORM).active();
    }

    /** Brennt ihn hier die Sonne (Tag, freier Himmel)? */
    static boolean burning(ServerPlayer player) {
        return Vampirism.phase(player.level()) == Vampirism.Phase.DAY && Vampirism.inSun(player);
    }

    /**
     * Wie lange (Ticks) das Blut die Fledermaus noch trägt – gerechnet wie auf dem Server: alle {@link #DRAIN_TICKS} kostet
     * sie den frischesten Punkt, und Punkte verfliegen derweil wie immer. Für die Anzeige.
     */
    public static long remaining(Vampirism.State blood, State bat, long now) {
        return remaining(blood, bat, now, DRAIN_TICKS);
    }

    /** Wie {@link #remaining(Vampirism.State, State, long)}, mit {@code drainTicks} je Blutpunkt (Schattenschwinge, seit 2.3.1). */
    public static long remaining(Vampirism.State blood, State bat, long now, int drainTicks) {
        if (!bat.active()) {
            return 0L;
        }
        List<Long> points = new ArrayList<>();
        for (long until : blood.blood()) {
            if (until > now) {
                points.add(until);
            }
        }
        points.sort(Long::compare);
        long at = Math.max(now, bat.nextDrain());
        while (true) {
            long t = at;
            points.removeIf(until -> until <= t);
            if (points.isEmpty()) {
                return at - now;
            }
            points.removeLast();
            at += drainTicks;
        }
    }

    // =====================================================================================
    // Verwandlung
    // =====================================================================================

    /** Auf Tastendruck: verwandelt ihn – oder zurück. */
    public static void toggle(ServerPlayer player) {
        if (isBat(player)) {
            revert(player, Reason.CHOICE);
        } else {
            transform(player);
        }
    }

    /** Verwandelt ihn in eine Fledermaus (wenn er darf – sonst sagt er, warum nicht). */
    public static boolean transform(ServerPlayer player) {
        State state = player.getData(ModAttachments.BAT_FORM);
        if (state.active()) {
            return true;
        }
        if (!Vampirism.isVampire(player)) {
            refuse(player, "not_vampire");
            return false;
        }
        if (player.isSpectator() || player.isSleeping() || player.isDeadOrDying()) {
            return false;
        }
        if (player.isPassenger()) {
            refuse(player, "riding");
            return false;
        }
        if (player.isInWater()) {
            refuse(player, "water");
            return false;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (now < state.readyAt()) {
            refuse(player, "gathering");
            return false;
        }
        boolean free = player.isCreative();
        if (!free && burning(player)) {
            refuse(player, "sun");
            return false;
        }
        if (!free && !Vampirism.spend(player, 1)) {
            refuse(player, "no_blood");
            return false;
        }
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        if (player.isFallFlying()) {
            player.stopFallFlying();
        }
        player.setData(ModAttachments.BAT_FORM, new State(now, now + BloodPath.batTicks(player), 0L));
        // halb so viel Leben: das Leben schrumpft mit (wer 14 von 20 hat, hat als Fledermaus 7 von 10)
        float health = player.getHealth();
        apply(player);
        player.setHealth(health * (float) SIZE);
        Abilities abilities = player.getAbilities();
        abilities.flying = true;
        player.onUpdateAbilities();
        // vom Boden ein kleiner Sprung in die Luft (sonst landet sie im selben Augenblick)
        if (player.onGround()) {
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, 0.42, motion.z);
            player.needsSync = true;
        }
        burst(player, true);
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "hero/bat");
        return true;
    }

    /** Verwandelt ihn zurück in die eigene Gestalt. */
    public static void revert(ServerPlayer player, Reason reason) {
        State state = player.getData(ModAttachments.BAT_FORM);
        if (!state.active()) {
            return;
        }
        boolean airborne = !player.onGround() && !player.isInWater() && !player.isPassenger();
        player.setData(ModAttachments.BAT_FORM, new State(-1L, 0L, player.level().getGameTime() + COOLDOWN_TICKS));
        // das Leben wächst wieder mit (7 von 10 werden 14 von 20)
        float health = player.getHealth();
        strip(player);
        if (player.isAlive()) {
            player.setHealth(Math.min(player.getMaxHealth(), health / (float) SIZE));
        }
        player.resetFallDistance();
        if (airborne && !player.isCreative() && !player.isSpectator()) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SAFE_FALL_TICKS, 0, false, false, true));
        }
        if (reason != Reason.GONE) {
            burst(player, false);
        }
        String message = reason.message();
        if (message != null) {
            player.sendOverlayMessage(Component.translatable(message).withStyle(ChatFormatting.RED));
        }
    }

    /** Größe, Flug, Krabbeln und sanftes Fallen der Fledermaus (wiederholbar). */
    static void apply(ServerPlayer player) {
        modifier(player, Attributes.SCALE, SCALE, SIZE - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, NeoForgeMod.CREATIVE_FLIGHT, FLIGHT, 1.0, AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MOVEMENT_SPEED, CRAWL, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.GRAVITY, GRAVITY, -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.MAX_HEALTH, HEALTH, SIZE - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        // gleich kleiner (sonst erst beim nächsten Tick des Spielers)
        if (player.getBbHeight() > player.getDimensions(player.getPose()).height() + 1.0e-3f
                || player.getBbHeight() < player.getDimensions(player.getPose()).height() - 1.0e-3f) {
            player.refreshDimensions();
        }
        float speed = Vampirism.phase(player.level()) == Vampirism.Phase.NIGHT ? NIGHT_FLIGHT : DAY_FLIGHT;
        Abilities abilities = player.getAbilities();
        if (abilities.getFlyingSpeed() != speed) {
            abilities.setFlyingSpeed(speed);
            player.onUpdateAbilities();
        }
    }

    /** Nimmt alles der Fledermaus wieder fort. */
    static void strip(ServerPlayer player) {
        remove(player, Attributes.SCALE, SCALE);
        remove(player, NeoForgeMod.CREATIVE_FLIGHT, FLIGHT);
        remove(player, Attributes.MOVEMENT_SPEED, CRAWL);
        remove(player, Attributes.GRAVITY, GRAVITY);
        remove(player, Attributes.MAX_HEALTH, HEALTH);
        player.refreshDimensions();
        Abilities abilities = player.getAbilities();
        boolean changed = false;
        if (abilities.flying && !player.mayFly()) {
            abilities.flying = false;
            changed = true;
        }
        float speed = abilities.getFlyingSpeed();
        if (speed == NIGHT_FLIGHT || speed == DAY_FLIGHT) {
            abilities.setFlyingSpeed(DEFAULT_FLIGHT);
            changed = true;
        }
        if (changed) {
            player.onUpdateAbilities();
        }
    }

    private static void modifier(ServerPlayer player, Holder<Attribute> attribute, Identifier id, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier current = instance.getModifier(id);
        if (current == null || current.amount() != amount || current.operation() != operation) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }

    private static void remove(ServerPlayer player, Holder<Attribute> attribute, Identifier id) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null && instance.getModifier(id) != null) {
            instance.removeModifier(id);
        }
    }

    private static void refuse(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.bat." + key).withStyle(ChatFormatting.GRAY));
    }

    /**
     * Dunkler Rauch, rote Funken und Flügelschlag – beim Verwandeln und Zurückverwandeln. Die Wolke sehen nur die anderen
     * (in der eigenen Sicht stünde sie genau vor den Augen); er selbst hört es und sieht ein paar Funken zu seinen Füßen.
     */
    private static void burst(ServerPlayer player, boolean into) {
        ServerLevel level = player.level();
        double x = player.getX();
        double y = player.getY() + (into ? 0.9 : 0.45);
        double z = player.getZ();
        for (ServerPlayer other : level.players()) {
            if (other == player || other.distanceToSqr(player) > 64.0 * 64.0) {
                continue;
            }
            level.sendParticles(other, ParticleTypes.LARGE_SMOKE, false, false, x, y, z, into ? 22 : 16, 0.35, 0.5, 0.35, 0.02);
            level.sendParticles(other, ParticleTypes.SQUID_INK, false, false, x, y, z, 8, 0.3, 0.4, 0.3, 0.03);
            level.sendParticles(other, new DustParticleOptions(0x8A0A1A, 1.2f), false, false, x, y, z, 22, 0.45, 0.55, 0.45, 0.0);
        }
        level.sendParticles(player, new DustParticleOptions(0x8A0A1A, 1.0f), false, false, x, player.getY() + 0.1, z, 14, 0.7, 0.1, 0.7, 0.0);
        level.playSound(null, x, y, z, SoundEvents.BAT_TAKEOFF, SoundSource.PLAYERS, 1.0f, into ? 0.85f : 0.6f);
        level.playSound(null, x, y, z, SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.7f, into ? 1.5f : 0.8f);
    }

    // =====================================================================================
    // Jeder Tick: Blut, Sonne, Wasser …
    // =====================================================================================

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /** Was in jedem Tick mit der Fledermaus geschieht (auch für Tests). */
    public static void tick(ServerPlayer player) {
        State state = player.getData(ModAttachments.BAT_FORM);
        if (!state.active()) {
            return;
        }
        if (!Vampirism.isVampire(player) || player.isSpectator() || player.isDeadOrDying()) {
            revert(player, Reason.GONE);
            return;
        }
        if (player.isSleeping()) {
            revert(player, Reason.SLEEP);
            return;
        }
        if (player.isPassenger()) {
            revert(player, Reason.MOUNT);
            return;
        }
        if (player.isInWater()) {
            revert(player, Reason.WATER);
            return;
        }
        boolean free = player.isCreative();
        if (!free && burning(player)) {
            revert(player, Reason.SUN);
            return;
        }
        if (player.isFallFlying()) {
            player.stopFallFlying();
        }
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (now >= state.nextDrain()) {
            if (!free && !Vampirism.spend(player, 1)) {
                revert(player, Reason.BLOOD);
                return;
            }
            player.setData(ModAttachments.BAT_FORM, new State(state.since(), now + BloodPath.batTicks(player), 0L));
            if (!free) {
                level.sendParticles(new DustParticleOptions(0x8A0A1A, 0.9f), player.getX(), player.getY() + 0.4, player.getZ(), 6, 0.2, 0.2, 0.2, 0.0);
            }
        }
        if (player.tickCount % 20 == 0) {
            apply(player);
        }
        // ein dunkelroter Hauch hinter der fliegenden Fledermaus, ab und zu ein Fiepen
        if (player.getAbilities().flying && player.tickCount % 4 == 0 && player.getDeltaMovement().horizontalDistanceSqr() > 0.01) {
            level.sendParticles(new DustParticleOptions(0x5A0A14, 0.7f), player.getX(), player.getY() + 0.35, player.getZ(), 1, 0.08, 0.08, 0.08, 0.0);
        }
        if (player.getRandom().nextInt(220) == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BAT_AMBIENT, SoundSource.PLAYERS, 0.3f,
                    0.9f + player.getRandom().nextFloat() * 0.25f);
        }
    }

    // =====================================================================================
    // Treffer, Sicht, Anmelden
    // =====================================================================================

    /** Ein Treffer holt die Fledermaus aus der Luft. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && isBat(player) && event.getInflictedDamage() > 0.0f) {
            revert(player, Reason.HIT);
        }
    }

    /** Monster bemerken die Fledermaus erst aus halber Entfernung. */
    @SubscribeEvent
    static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (isBat(event.getEntity())) {
            event.modifyVisibility(0.5);
        }
    }

    /** Wer als Fledermaus die Welt verlassen hat, ist es beim Wiederkommen noch (Größe und Flug gehen nicht mit). */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            restore(player);
            if (Vampirism.isVampire(player) && !done(player, "hero/bat")) {
                hint(player);
            }
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            restore(player);
        }
    }

    @SubscribeEvent
    static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            restore(player);
        }
    }

    private static boolean done(ServerPlayer player, String path) {
        net.minecraft.advancements.AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void restore(ServerPlayer player) {
        if (isBat(player)) {
            apply(player);
        } else {
            strip(player);
        }
    }

    /** Der Hinweis, wie man sich verwandelt (beim Erwachen als Vampir, und solange er es noch nie getan hat). */
    public static void hint(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("vampire.kingdomsatwar.bat_hint", Component.keybind("key.kingdomsatwar.bat_form")
                .withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.DARK_RED));
    }

    // =====================================================================================
    // Wehrlos: nichts halten, nichts benutzen, nicht schlagen, nicht bauen
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (isBat(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (isBat(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (isBat(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (isBat(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onAttack(AttackEntityEvent event) {
        if (isBat(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (isBat(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (isBat(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
