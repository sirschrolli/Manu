package io.github.sirschrolli.kingdomsatwar.item.sky;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/**
 * Was Meteoreisen sonst noch kann (seit 1.0 Beta 11, beim Testen gewünscht):
 * <ul>
 *     <li>der <b>Meteorring</b> – wer aus {@value #RING_HEIGHT} Blöcken oder höher landet, schlägt ein wie ein Meteorit: eine
 *     Druckwelle um die Landestelle ({@value #RING_DAMAGE} Schaden im Umkreis von {@value #RING_RADIUS} Blöcken, wirft zurück);
 *     Stürze schaden ihm ohnehin ein Viertel weniger (ein Wert des Rings);</li>
 *     <li>das <b>Meteoramulett</b> – fällt die Gesundheit seines Trägers unter {@value #AMULET_THRESHOLD} Lebenspunkte (vier Herzen),
 *     legt sich ein Sternenschild um ihn: vier Herzen Absorption für zehn Sekunden; dann ruht das Amulett drei Minuten;</li>
 *     <li>die Bolzen der <b>Meteorarmbrust</b> – sie schlagen mit einer kleinen Druckwelle ein ({@link MeteorCrossbowItem}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class MeteorGear {
    /** Ab so vielen Blöcken Fall schlägt der Träger des Meteorrings ein … */
    public static final double RING_HEIGHT = 4.0;
    /** … mit so viel Schaden … */
    public static final float RING_DAMAGE = 4.0f;
    /** … im Umkreis von so vielen Blöcken. */
    public static final double RING_RADIUS = 2.5;
    /** Unter so viel Leben (vier Herzen) legt sich das Sternenschild um den Träger des Meteoramuletts … */
    public static final float AMULET_THRESHOLD = 8.0f;
    /** … so lange (Ticks: zehn Sekunden), so stark (Absorption II: vier Herzen) … */
    public static final int AMULET_TICKS = 200;
    public static final int AMULET_AMPLIFIER = 1;
    /** … und so lange ruht das Amulett danach (Ticks: drei Minuten). */
    public static final int AMULET_PAUSE = 3600;
    private static final int STAR_GOLD = 0xFFD27A;

    /** Wann das Amulett wieder bereit ist (Ticks des Servers). */
    private static final Map<UUID, Integer> AMULET_READY = new HashMap<>();

    private MeteorGear() {}

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level && !player.isSpectator()
                && event.getDistance() >= RING_HEIGHT && WornAccessories.wears(player, Accessory.METEOR_RING)) {
            impact(level, player);
        }
    }

    /** Der Einschlag des Meteorrings um die Füße seines Trägers. Gibt zurück, wie viele getroffen wurden. */
    public static int impact(ServerLevel level, Player player) {
        return MeteorBladeItem.blast(level, player, null, player.position(), RING_DAMAGE, RING_RADIUS, 0.7);
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level && player.isAlive()
                && event.getInflictedDamage() > 0.0f && player.getHealth() < AMULET_THRESHOLD && WornAccessories.wears(player, Accessory.METEOR_AMULET)) {
            starShield(level, player);
        }
    }

    /**
     * Das Sternenschild des Meteoramuletts: Absorption II für zehn Sekunden, Sternenstaub rings um den Träger; danach ruht das Amulett.
     * {@code true}, wenn es sich gelegt hat.
     */
    public static boolean starShield(ServerLevel level, ServerPlayer player) {
        int now = level.getServer().getTickCount();
        Integer ready = AMULET_READY.get(player.getUUID());
        if (ready != null && now < ready) {
            return false;
        }
        AMULET_READY.put(player.getUUID(), now + AMULET_PAUSE);
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, AMULET_TICKS, AMULET_AMPLIFIER));
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(0.6), player.getZ(), 24, 0.6, 0.7, 0.6, 0.06);
        level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY(0.5), player.getZ(), 14, 0.4, 0.5, 0.4, 0.12);
        level.sendParticles(ParticleTypes.SMALL_FLAME, player.getX(), player.getY(0.3), player.getZ(), 10, 0.5, 0.3, 0.5, 0.02);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.8f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.5f, 1.4f);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.meteor_amulet.shield").withColor(STAR_GOLD));
        if (AMULET_READY.size() > 256) {
            AMULET_READY.values().removeIf(at -> at < now);
        }
        return true;
    }

    /** Für die Spieltests: Das Amulett ist (wieder) bereit. */
    public static void readyAmulet(Player player) {
        AMULET_READY.remove(player.getUUID());
    }

    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        Projectile bolt = event.getProjectile();
        if (!(bolt.level() instanceof ServerLevel level) || !bolt.entityTags().contains(MeteorCrossbowItem.BOLT)
                || !(bolt.getOwner() instanceof Player shooter) || event.getRayTraceResult().getType() == HitResult.Type.MISS) {
            return;
        }
        // nur einmal je Bolzen (auch wenn er durchschlägt)
        bolt.removeTag(MeteorCrossbowItem.BOLT);
        HitResult hit = event.getRayTraceResult();
        LivingEntity target = hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living ? living : null;
        Vec3 at = target != null ? target.position() : hit.getLocation();
        MeteorBladeItem.blast(level, shooter, target, at, MeteorCrossbowItem.BLAST_DAMAGE, MeteorCrossbowItem.BLAST_RADIUS, 0.45);
    }
}
