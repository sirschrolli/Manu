package io.github.sirschrolli.kingdomsatwar.entity.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Pfeile aus der Hand eines Schützen. */
public final class Quiver {
    private Quiver() {}

    /**
     * Ein Pfeil, wie ihn dieser Schütze mit dieser Waffe schießt. Ist die Hand leer – entwaffnet, zerbrochen, ohne Waffe gerufen –, tut es ein gedachter Bogen: Aus leerer Hand lässt Minecraft
     * keinen Pfeil zu und hält den ganzen Server an.
     */
    public static AbstractArrow arrow(LivingEntity shooter, ItemStack ammo, float power, ItemStack weapon) {
        return ProjectileUtil.getMobArrow(shooter, ammo, power, weapon.isEmpty() ? new ItemStack(Items.BOW) : weapon);
    }
}
