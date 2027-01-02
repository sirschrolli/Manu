package io.github.sirschrolli.kingdomsatwar.magpie;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Die Rauchkugel der Elstern (seit 2.0): Geworfen hüllt sie vier Sekunden lang alles in Rauch. Wer darin steht, den verliert jedes Ungeheuer aus den Augen. */
public class SmokeBallItem extends Item {
    private static final int COOLDOWN = 100;

    public SmokeBallItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            SmokeBallEntity ball = new SmokeBallEntity(server, player, stack.copyWithCount(1));
            ball.shootFromRotation(player, player.getXRot(), player.getYRot(), -6.0f, 0.85f, 0.6f);
            server.addFreshEntity(ball);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6f, 0.7f);
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }
}
