package io.github.sirschrolli.kingdomsatwar.sky;

import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenStarChartPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Die Sternkarte (seit 3.6.4): Rechtsklick entrollt sie – darauf die acht Sternbilder, die gefundenen golden mit ihrem Segen. */
public class StarChartItem extends Item {
    public StarChartItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.8f);
            ModNetwork.send(server, new OpenStarChartPayload());
        }
        return InteractionResult.SUCCESS;
    }
}
