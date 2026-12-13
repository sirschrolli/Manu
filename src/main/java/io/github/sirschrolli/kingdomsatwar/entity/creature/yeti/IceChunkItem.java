package io.github.sirschrolli.kingdomsatwar.entity.creature.yeti;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Ein Eisbrocken (seit 3.4.3, aus der Beute des Yetis): Rechtsklick wirft ihn wie einen Schneeball, nur schwerer – wen er trifft, der
 * nimmt Schaden, wird langsamer und friert ({@link IceChunk#thrown}). Nach jedem Wurf eine kleine Pause.
 */
public class IceChunkItem extends Item {
    public static final int COOLDOWN = 10;

    public IceChunkItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.7f,
                0.35f + level.getRandom().nextFloat() * 0.1f);
        if (level instanceof ServerLevel server) {
            IceChunk chunk = IceChunk.thrown(server, player);
            chunk.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.15f, 1.0f);
            server.addFreshEntity(chunk);
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }
}
