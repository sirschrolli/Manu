package io.github.sirschrolli.kingdomsatwar.vampire;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Blutphiole (seit 2.0): fällt selten von Vampiren. Ein Vampir trinkt sie für {@value #BLOOD} Blutpunkte und zwei Herzen –
 * Blut für den Tag, an dem nichts zu jagen ist. Jedem anderen wird davon übel, und der Hunger kommt.
 */
public class BloodVialItem extends Item {
    /** So viele Blutpunkte gibt eine Phiole. */
    public static final int BLOOD = 3;

    public BloodVialItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            if (Vampirism.isVampire(player)) {
                Vampirism.feed(player, BLOOD);
                player.heal(4.0f);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 0.8f, 0.6f);
            } else {
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0));
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 300, 1));
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
