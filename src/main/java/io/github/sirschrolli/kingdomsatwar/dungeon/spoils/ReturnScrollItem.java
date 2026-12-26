package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * Die Schriftrolle der Heimkehr (Dungeonbeute, seit 3.2.5, sehr selten): Wer sie im Dungeon zwei Atemzüge lang liest, steht danach
 * draußen vor dem Schlund – mit aller Beute, nichts geht verloren. Sie wirkt auch, wo der Schlund nicht gehen lässt („Kein Zurück“,
 * „Nur gemeinsam“), und nur für den, der liest. Danach zerfällt sie zu Staub. Außerhalb der Dungeons tut sie nichts.
 */
public class ReturnScrollItem extends Item {
    /** So lange liest man (Ticks). */
    public static final int READ_TICKS = 40;

    public ReturnScrollItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!DungeonWorlds.isRealm(level)) {
            if (player instanceof ServerPlayer server) {
                server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.return_scroll.outside").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return READ_TICKS;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (level instanceof ServerLevel server && remaining % 4 == 0) {
            // die Schrift beginnt zu leuchten, Zeichen steigen auf
            server.sendParticles(ParticleTypes.ENCHANT, user.getX(), user.getY(1.0), user.getZ(), 8, 0.6, 0.4, 0.6, 0.6);
            server.sendParticles(ParticleTypes.END_ROD, user.getX(), user.getY(0.5), user.getZ(), 2, 0.4, 0.6, 0.4, 0.02);
            if (remaining == READ_TICKS - 4) {
                server.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.8f);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player && level instanceof ServerLevel server && DungeonWorlds.isRealm(level)) {
            // seit 3.2.10: Gemeinsame Heimkehr – alle mit, oder (fehlt einer) niemand; dann bleibt die Schriftrolle
            java.util.List<ServerPlayer> along = player.isCreative() ? java.util.List.of()
                    : io.github.sirschrolli.kingdomsatwar.dungeon.DungeonGroupCurses.homecoming(player);
            if (along == null) {
                return stack;
            }
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY(0.5), player.getZ(), 60, 0.4, 0.9, 0.4, 0.15);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0f, 0.9f);
            stack.consume(1, player);
            for (ServerPlayer mate : along) {
                DungeonWorlds.escape(mate);
            }
            DungeonWorlds.escape(player);
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.return_scroll.home").withStyle(ChatFormatting.GOLD));
        }
        return stack;
    }
}
