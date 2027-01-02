package io.github.sirschrolli.kingdomsatwar.iridia;

import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import io.github.sirschrolli.kingdomsatwar.rules.AbilityWeapon;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Die Schuppenklinge (Beute Iridias, 2.0): eine Scheibe aus ihrem Flügel, in Blei gefasst. Jeder volle Hieb löst eine Schuppe, die als gläserner Falter über den Getroffenen herfällt; die rechte Taste
 * lässt einen ganzen Schwarm los, der sich auf alle Gegner vor einem verteilt.
 */
public class ScaleBladeItem extends Item implements AbilityWeapon {
    public static final double MELEE_DAMAGE = 9.0;
    /** Ein Schnitt eines Falters. */
    public static final float STING = 2.5f;
    public static final int SWARM = 12;
    public static final int COOLDOWN = 300;
    private static final double RANGE = 18.0;

    public ScaleBladeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            this.swarm(server, player, stack);
            stack.hurtAndBreak(3, player, hand.asEquipmentSlot());
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        return InteractionResult.SUCCESS;
    }

    /** Lässt den Schwarm los. Gibt zurück, auf wie viele Gegner er sich verteilt. */
    public int swarm(ServerLevel level, LivingEntity owner, ItemStack stack) {
        Vec3 look = owner.getLookAngle();
        Vec3 eye = owner.getEyePosition();
        List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(RANGE, RANGE * 0.6, RANGE), e -> BladeFlitterEntity.foe(owner, e)
                && e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > 0.25 && owner.hasLineOfSight(e)).stream().sorted(Comparator.comparingDouble(owner::distanceToSqr)).limit(5).toList();
        Vec3 side = look.cross(new Vec3(0.0, 1.0, 0.0));
        side = side.lengthSqr() < 1.0e-4 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
        for (int i = 0; i < SWARM; i++) {
            double a = (i + 0.5) / SWARM * 2.0 - 1.0;
            Vec3 from = eye.add(look.scale(0.9)).add(side.scale(a * 0.7)).add(0.0, -0.35 + 0.25 * Math.sin(i * 2.4), 0.0);
            Vec3 speed = look.scale(0.42).add(side.scale(a * 0.36)).add(0.0, 0.10 + 0.10 * Math.sin(i * 1.7), 0.0);
            BladeFlitterEntity.send(level, owner, stack, foes.isEmpty() ? null : foes.get(i % foes.size()), from, speed, STING, 3);
        }
        level.playSound(null, owner.getX(), owner.getEyeY(), owner.getZ(), Iridia.BLADE_SWARM.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        return foes.size();
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker.level() instanceof ServerLevel level && ArmoryCombat.fullSwing(attacker) && target.isAlive()) {
            Vec3 from = attacker.getEyePosition().add(attacker.getLookAngle().scale(1.2)).add(0.0, -0.3, 0.0);
            BladeFlitterEntity.send(level, attacker, stack, target, from, attacker.getLookAngle().scale(0.2).add(0.0, 0.25, 0.0), STING, 2);
        }
    }
}
