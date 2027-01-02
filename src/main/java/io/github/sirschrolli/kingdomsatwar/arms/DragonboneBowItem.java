package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Der Bogen aus zwei Drachenrippen (seit 2.0): Seine Sehne ist reine Drachenkraft. Jeder Pfeil wird zu einem Drachenpfeil ({@link DragonArrowEntity}) – er fliegt
 * schneller, und wo er trifft, wirkt dieselbe Kraft wie bei den Klingen (siehe {@link Dragonbone}).
 */
public class DragonboneBowItem extends BowItem {
    /** So viel schneller fliegen seine Pfeile als die eines gewöhnlichen Bogens. */
    public static final float SPEED = 1.18f;

    private final DragonType type;

    public DragonboneBowItem(Properties properties, DragonType type) {
        super(properties);
        this.type = type;
    }

    public DragonType type() {
        return this.type;
    }

    @Override
    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack projectile, boolean isCrit) {
        DragonArrowEntity arrow = new DragonArrowEntity(level, shooter, projectile.copyWithCount(1), weapon, this.type);
        arrow.setCritArrow(isCrit);
        return arrow;
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float power, float uncertainty, float angle, @Nullable LivingEntity targetOverride) {
        projectile.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + angle, 0.0f, power * SPEED, uncertainty * 0.7f);
    }
}
