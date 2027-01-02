package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Die Gruftklinge (Dungeonbeute, seit 3.2.5): dunkler Stahl mit einer Parierstange aus Knochen und einem Schädel als Knauf. Untote
 * nehmen die Hälfte mehr Schaden, und jeder Treffer heilt den Träger um einen halben Herzen (höchstens zweimal in der Sekunde).
 */
public class CryptBladeItem extends Item {
    /** Um so viel mehr Schaden nehmen Untote. */
    public static final float UNDEAD_FACTOR = 1.5f;
    /** So viel heilt ein Treffer. */
    public static final float HEAL = 1.0f;
    /** So lange (Ticks) nach einer Heilung heilt der nächste Treffer noch nicht. */
    public static final int HEAL_PAUSE = 10;

    private static final Map<UUID, Long> LAST_HEAL = new HashMap<>();

    public CryptBladeItem(Properties properties) {
        super(properties);
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        return target.typeHolder().is(EntityTypeTags.UNDEAD) ? damage * (UNDEAD_FACTOR - 1.0f) : 0.0f;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        long now = attacker.level().getGameTime();
        Long last = LAST_HEAL.get(attacker.getUUID());
        if (last != null && now - last < HEAL_PAUSE && now >= last) {
            return;
        }
        LAST_HEAL.put(attacker.getUUID(), now);
        if (LAST_HEAL.size() > 256) {
            LAST_HEAL.clear();
        }
        attacker.heal(HEAL);
        if (target.level() instanceof ServerLevel level) {
            // ein Hauch Seele fährt aus dem Getroffenen in die Klinge
            level.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY(0.6), target.getZ(), 3, 0.2, 0.3, 0.2, 0.02);
        }
    }
}
