package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Der Raureifbogen (Dungeonbeute des Eisgewölbes, seit 3.2.7): Arme aus blau lasiertem Holz unter einer Kruste aus Raureif, die Spitzen
 * mit Eiskristallen beschlagen. Seine Pfeile tragen die Kälte mit: Jeder Treffer verlangsamt, jeder dritte am selben Gegner friert
 * ihn ein (wie der Frostspeer – {@link FrostSpearItem#chill}). Er lässt sich wie jeder Bogen verzaubern.
 */
public class RimeBowItem extends BowItem {
    /** Das Zeichen der Pfeile dieses Bogens (am Pfeil, solange er fliegt). */
    public static final String RIME_ARROW = KingdomsAtWar.MODID + ".rime_arrow";

    public RimeBowItem(Properties properties) {
        super(properties);
    }

    @Override
    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack projectile, boolean isCrit) {
        Projectile arrow = super.createProjectile(level, shooter, weapon, projectile, isCrit);
        arrow.addTag(RIME_ARROW);
        return arrow;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        boolean shot = super.releaseUsing(stack, level, entity, remainingTime);
        if (shot && level instanceof ServerLevel server) {
            server.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 0.8f, 1.4f);
            server.sendParticles(ParticleTypes.SNOWFLAKE, entity.getX(), entity.getEyeY() - 0.2, entity.getZ(), 6, 0.2, 0.1, 0.2, 0.02);
        }
        return shot;
    }
}
