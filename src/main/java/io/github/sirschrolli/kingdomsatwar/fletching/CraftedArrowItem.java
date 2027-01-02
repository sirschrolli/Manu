package io.github.sirschrolli.kingdomsatwar.fletching;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Ein Pfeil des Pfeilmachers (seit 3.7.5) als Gegenstand: Bogen und Armbrust schießen ihn wie jeden Pfeil (er steht im Tag
 * {@code minecraft:arrows}), der Spender auch. „Unendlichkeit“ wirkt auf ihn nicht – die gilt nur für gewöhnliche Pfeile.
 */
public class CraftedArrowItem extends ArrowItem {
    private final ArrowKind kind;

    public CraftedArrowItem(Properties properties, ArrowKind kind) {
        super(properties);
        this.kind = kind;
    }

    public ArrowKind kind() {
        return this.kind;
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity owner, @Nullable ItemStack weapon) {
        return new CraftedArrowEntity(level, owner, stack.copyWithCount(1), weapon, this.kind);
    }

    @Override
    public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
        CraftedArrowEntity arrow = new CraftedArrowEntity(level, position.x(), position.y(), position.z(), stack.copyWithCount(1), null,
                this.kind);
        arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        return arrow;
    }
}
