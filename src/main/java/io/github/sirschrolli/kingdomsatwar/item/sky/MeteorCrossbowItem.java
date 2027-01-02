package io.github.sirschrolli.kingdomsatwar.item.sky;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Die Meteorarmbrust (seit 1.0 Beta 11, beim Testen gewünscht): aus Meteoreisen und Lohenruten, schwer und doppelt so haltbar wie
 * eine gewöhnliche Armbrust. Ihre Bolzen glühen – sie setzen in Brand und schlagen ein wie ein kleiner Meteorit: eine Druckwelle um
 * die Einschlagstelle ({@value #BLAST_DAMAGE} Schaden im Umkreis von {@value #BLAST_RADIUS} Blöcken, Blöcke bleiben heil; siehe
 * {@link MeteorGear}). Sie schießt kräftiger ({@value #POWER}-mal so schnell), braucht zum Spannen aber länger ({@value #SLOWER}-mal so
 * lange). Verzauberungen wirken wie bei jeder Armbrust.
 */
public class MeteorCrossbowItem extends CrossbowItem {
    /** So viel länger dauert das Spannen … */
    public static final float SLOWER = 1.2f;
    /** … so viel schneller fliegen die Bolzen (und treffen härter) … */
    public static final float POWER = 1.2f;
    /** … so lange brennen sie (Sekunden; wie mit Flamme) … */
    public static final float BURNING = 5.0f;
    /** … und so wirkt ihr Einschlag. */
    public static final float BLAST_DAMAGE = 2.0f;
    public static final double BLAST_RADIUS = 2.0;
    /** Die Marke an jedem Bolzen dieser Armbrust (bis er eingeschlagen ist). */
    public static final String BOLT = "kingdomsatwar.meteor_bolt";

    public MeteorCrossbowItem(Properties properties) {
        super(properties);
    }

    /** Wie lange das Spannen dauert (Ticks): länger als bei einer gewöhnlichen Armbrust, Schnellladen verkürzt es ebenso. */
    public static int chargeDuration(ItemStack stack, LivingEntity entity) {
        return Math.max(1, Math.round(CrossbowItem.getChargeDuration(stack, entity) * SLOWER));
    }

    /**
     * Die gewöhnliche Armbrust lädt nach ihrer eigenen Zeit; hier läuft diese Zeit langsamer ab – so kommen Klänge und Laden im
     * selben Takt, nur später.
     */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
        int duration = this.getUseDuration(stack, entity);
        int held = duration - ticksRemaining;
        int scaled = (int) Math.floor(held * (double) CrossbowItem.getChargeDuration(stack, entity) / chargeDuration(stack, entity));
        super.onUseTick(level, entity, stack, duration - scaled);
    }

    @Override
    public void performShooting(Level level, LivingEntity shooter, InteractionHand hand, ItemStack weapon, float power, float uncertainty,
            @Nullable LivingEntity targetOverride) {
        super.performShooting(level, shooter, hand, weapon, power * POWER, uncertainty, targetOverride);
    }

    @Override
    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack heldItem, ItemStack projectile, boolean isCrit) {
        Projectile bolt = super.createProjectile(level, shooter, heldItem, projectile, isCrit);
        if (bolt instanceof AbstractArrow arrow) {
            arrow.igniteForSeconds(BURNING);
            arrow.addTag(BOLT);
        }
        return bolt;
    }
}
