package io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Der versteinernde Blick (seit 3.4.0). Jeder Tick im Blick eines Basilisken legt Stein auf sein Opfer (bis 100, siehe
 * {@link ModAttachments#STONE_GAZE}); ab 25, 50 und 75 wird es schwerfälliger (der Zustand „Versteinerung“ I–III: langsamer gehen und
 * zuschlagen). Bei 100 ist es ganz zu Stein („Versteinert“): ein Spieler zweieinhalb Sekunden, ein anderes Wesen vier – kein Schritt,
 * kein Sprung, kein Schlag, nichts in die Hand nehmen, doch die Steinschicht hält ein Viertel jedes Treffers ab. Dann springt der Stein
 * auf, und es ist wieder frei.
 *
 * <p>Zwei Sekunden nach dem letzten Blick beginnt der Stein zu bröckeln (alle drei Ticks ein Punkt – nach einem halben Blick ist man
 * in einer halben Minute wieder frei). Milch hilft nicht: der Stein sitzt tiefer als jeder Trank. Nichts anhaben kann der Blick
 * Spielern im Kreativ- und Zuschauermodus, Bossen, Basilisken und den Steinbildern.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class StoneGaze {
    /** Ganz zu Stein bei so viel Stein. */
    public static final int FULL = 100;
    /** So lange steht ein Spieler als Stein, so lange ein anderes Wesen. */
    public static final int PLAYER_TICKS = 50;
    public static final int MOB_TICKS = 80;
    /** So lange nach dem letzten Blick hält der Stein, dann bröckelt alle drei Ticks ein Punkt ab. */
    public static final int FADE_DELAY = 40;
    public static final int FADE_EVERY = 3;
    /** So viel jedes Treffers hält die Steinschicht ab. */
    public static final float SHELL = 0.25f;
    private static final BlockParticleOption DUST = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());

    private StoneGaze() {}

    /** Wie viel Stein schon auf {@code entity} liegt (0 bis 100). */
    public static int stone(LivingEntity entity) {
        return entity.hasData(ModAttachments.STONE_GAZE) ? entity.getData(ModAttachments.STONE_GAZE) : 0;
    }

    /** Ist {@code entity} gerade ganz zu Stein? */
    public static boolean petrified(LivingEntity entity) {
        return entity.hasEffect(ModEffects.PETRIFIED);
    }

    /** Wem der Blick nichts anhaben kann. */
    public static boolean immune(LivingEntity entity) {
        return entity instanceof Player player && (player.isCreative() || player.isSpectator())
                || entity instanceof Basilisk || entity instanceof StoneStatue || Hardness.isBoss(entity) || BossParty.isBoss(entity);
    }

    /** Der Blick trifft {@code victim} einen Tick lang: der Stein wächst um {@code amount}; ist er voll, wird es zu Stein. */
    public static void gaze(ServerLevel level, LivingEntity victim, int amount) {
        if (immune(victim) || petrified(victim)) {
            return;
        }
        int stone = Math.min(FULL, stone(victim) + amount);
        victim.setData(ModAttachments.STONE_GAZE, stone);
        victim.setData(ModAttachments.STONE_GAZE_AT, level.getGameTime());
        if (stone >= FULL) {
            petrify(level, victim, victim instanceof Player ? PLAYER_TICKS : MOB_TICKS);
        } else {
            stage(victim, stone);
        }
    }

    /** {@code victim} wird für {@code ticks} ganz zu Stein. */
    public static void petrify(ServerLevel level, LivingEntity victim, int ticks) {
        if (stone(victim) > 0) {
            victim.setData(ModAttachments.STONE_GAZE, 0);
        }
        victim.removeEffect(ModEffects.PETRIFYING);
        victim.stopUsingItem();
        victim.addEffect(new MobEffectInstance(ModEffects.PETRIFIED, ticks, 0, false, false, true));
        if (victim instanceof Mob mob && !mob.isNoAi()) {
            mob.setNoAi(true);
            mob.getNavigation().stop();
            mob.setData(ModAttachments.STONE_FROZEN, true);
        }
        victim.setDeltaMovement(0.0, Math.min(0.0, victim.getDeltaMovement().y), 0.0);
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.STONE_PETRIFY.get(), SoundSource.HOSTILE, 1.0f,
                0.9f + victim.getRandom().nextFloat() * 0.2f);
        level.sendParticles(DUST, victim.getX(), victim.getY(0.5), victim.getZ(), 30, victim.getBbWidth() * 0.4, victim.getBbHeight() * 0.3,
                victim.getBbWidth() * 0.4, 0.05);
        if (victim instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.petrified").withColor(0xC8C8BC));
        }
    }

    /** Der Stein springt auf: das Wesen ist wieder frei. */
    static void release(LivingEntity victim, boolean loud) {
        if (victim.hasData(ModAttachments.STONE_FROZEN)) {
            victim.removeData(ModAttachments.STONE_FROZEN);
            if (victim instanceof Mob mob) {
                mob.setNoAi(false);
            }
        }
        if (loud && victim.isAlive() && victim.level() instanceof ServerLevel level) {
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.STONE_CRUMBLE.get(), SoundSource.HOSTILE, 1.0f,
                    0.95f + victim.getRandom().nextFloat() * 0.1f);
            level.sendParticles(DUST, victim.getX(), victim.getY(0.5), victim.getZ(), 40, victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.35,
                    victim.getBbWidth() * 0.5, 0.12);
        }
    }

    /** Die Stufe der Versteinerung: I, II, III ab 25, 50, 75. */
    static void stage(LivingEntity victim, int stone) {
        int stage = Math.min(3, stone / 25);
        MobEffectInstance current = victim.getEffect(ModEffects.PETRIFYING);
        if (stage == 0) {
            if (current != null) {
                victim.removeEffect(ModEffects.PETRIFYING);
            }
            return;
        }
        if (current != null && current.getAmplifier() == stage - 1 && current.getDuration() > 20) {
            return;
        }
        if (current != null && current.getAmplifier() != stage - 1) {
            victim.removeEffect(ModEffects.PETRIFYING);
        }
        victim.addEffect(new MobEffectInstance(ModEffects.PETRIFYING, 60, stage - 1, false, false, true));
    }

    /**
     * Der Blick aus dem Basiliskenauge: wer von den Feinden vor {@code user} in Reichweite und Sicht steht (in einem Kegel), wird für
     * {@code ticks} zu Stein. Gibt die Zahl der Getroffenen zurück.
     */
    public static int glare(ServerLevel level, LivingEntity user, double range, double cone, int ticks) {
        Vec3 eyes = user.getEyePosition();
        Vec3 look = user.getViewVector(1.0f);
        int hit = 0;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(range),
                e -> e != user && e.isAlive() && e instanceof Enemy && !immune(e) && !petrified(e))) {
            Vec3 to = victim.getEyePosition().subtract(eyes);
            // (auf wem das Fadenkreuz liegt, den trifft der Blick auch aus nächster Nähe, wenn die Augen außerhalb des Kegels sind; seit 1.1)
            boolean aimed = victim.getBoundingBox().inflate(0.3).clip(eyes, eyes.add(look.scale(range))).isPresent();
            if (to.lengthSqr() > range * range || to.normalize().dot(look) < cone && !aimed || !user.hasLineOfSight(victim)) {
                continue;
            }
            petrify(level, victim, ticks);
            Vec3 from = eyes.add(look.scale(0.6));
            level.sendParticles(new TrailParticleOption(victim.getEyePosition(), Basilisk.GAZE_COLOR, 9), from.x, from.y - 0.1, from.z, 3,
                    0.05, 0.05, 0.05, 0.0);
            hit++;
        }
        return hit;
    }

    // ------------------------------------------------------------------ Ereignisse

    /** Der Stein bröckelt, zwei Sekunden nach dem letzten Blick, alle drei Ticks ein Punkt. */
    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || !entity.hasData(ModAttachments.STONE_GAZE)
                || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        int stone = entity.getData(ModAttachments.STONE_GAZE);
        if (stone <= 0) {
            if (entity.hasEffect(ModEffects.PETRIFYING)) {
                entity.removeEffect(ModEffects.PETRIFYING);
            }
            return;
        }
        long now = level.getGameTime();
        if (now - entity.getData(ModAttachments.STONE_GAZE_AT) > FADE_DELAY && now % FADE_EVERY == 0) {
            stone--;
            entity.setData(ModAttachments.STONE_GAZE, stone);
        }
        stage(entity, stone);
    }

    @SubscribeEvent
    static void onExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().getEffect().value() == ModEffects.PETRIFIED.get()) {
            release(event.getEntity(), true);
        }
    }

    @SubscribeEvent
    static void onRemoved(MobEffectEvent.Remove event) {
        if (event.getEffect().value() == ModEffects.PETRIFIED.get()) {
            release(event.getEntity(), true);
        }
    }

    /** Wer als Stein gespeichert wurde, dessen Versteinerung aber vorbei ist, kommt frei (falls der Stein ungesehen abfiel). */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity entity && entity.hasData(ModAttachments.STONE_FROZEN)
                && !petrified(entity)) {
            release(entity, false);
        }
    }

    /** Wer Stein ist, schlägt nicht zu, und die Steinschicht hält ein Viertel jedes Treffers ab. */
    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker && event.getSource().getDirectEntity() == attacker && petrified(attacker)) {
            event.setCanceled(true);
            return;
        }
        if (petrified(event.getEntity())) {
            event.setAmount(event.getAmount() * (1.0f - SHELL));
        }
    }

    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (petrified(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (petrified(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (petrified(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (petrified(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (petrified(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (petrified(event.getEntity())) {
            event.setNewSpeed(0.0f);
        }
    }

    /** Der Zustand „Versteinert“: Wesen stehen still und rieseln Steinstaub. */
    public static final class Petrified extends MobEffect {
        public Petrified(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
            return true;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplifier) {
            if (!(mob instanceof Player)) {
                mob.setDeltaMovement(0.0, Math.min(0.0, mob.getDeltaMovement().y), 0.0);
            }
            if (mob.tickCount % 5 == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.STONE.defaultBlockState()), mob.getX(),
                        mob.getY(0.6), mob.getZ(), 2, mob.getBbWidth() * 0.4, mob.getBbHeight() * 0.25, mob.getBbWidth() * 0.4, 0.0);
            }
            return true;
        }
    }
}
