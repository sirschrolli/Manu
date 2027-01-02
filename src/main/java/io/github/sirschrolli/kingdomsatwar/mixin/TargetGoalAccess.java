package io.github.sirschrolli.kingdomsatwar.mixin;

import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Wen ein Monster von sich aus angreift (die Felder sind verborgen): Danach richtet sich, wessen Geräusche und Spuren es überhaupt kümmern. */
@Mixin(NearestAttackableTargetGoal.class)
public interface TargetGoalAccess {
    @Accessor("targetType")
    Class<?> kingdomsatwar$type();

    @Accessor("targetConditions")
    TargetingConditions kingdomsatwar$conditions();
}
