package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Schwert, Axt oder Speer aus Drachenknochen (seit 2.0): zwischen Nachtstahl und Abyssit, und in jedem steckt noch die Kraft des Drachen – ein voller Schlag weckt
 * sie (siehe {@link Dragonbone}).
 */
public class DragonboneItem extends Item {
    private final DragonType type;

    public DragonboneItem(Properties properties, DragonType type) {
        super(properties);
        this.type = type;
    }

    public DragonType type() {
        return this.type;
    }

    @Override
    public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
        return super.getAttackDamageBonus(victim, damage, source) + Dragonbone.bonus(this.type, victim, damage);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker.level() instanceof ServerLevel level && ArmoryCombat.fullSwing(attacker)) {
            Dragonbone.strike(level, this.type, target, attacker, attacker.position());
        }
    }
}
