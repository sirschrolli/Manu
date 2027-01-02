package io.github.sirschrolli.kingdomsatwar.item.creator;

import io.github.sirschrolli.kingdomsatwar.entity.creator.WorldOrbEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Die Weltkugel: die Welt, die über Schrollis linker Hand schwebte (Beute, seit 2.0). Rechte Taste ruft sie oder schickt sie fort; gerufen schwebt sie neben dem, der
 * sie bei sich trägt, und kämpft mit ({@link WorldOrbEntity}). Schleichend wirft man sie: Sie wächst und rollt alles nieder.
 */
public class WorldOrbItem extends Item {
    public static final int ROLL_COOLDOWN = 200;

    public WorldOrbItem(Properties properties) {
        super(properties);
    }

    public static boolean called(ItemStack stack) {
        return stack.getItem() instanceof WorldOrbItem && Boolean.TRUE.equals(stack.get(ModDataComponents.CALLED.get()));
    }

    /** (Ob sie gerufen ist, sieht man an ihr selbst; der Gegenstand schimmert dann.) */
    @Override
    public boolean isFoil(ItemStack stack) {
        return called(stack) || super.isFoil(stack);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(this);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer hero)) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            stack.set(ModDataComponents.CALLED.get(), true);
            WorldOrbEntity orb = WorldOrbEntity.of(server, hero);
            if (orb != null && orb.roll(hero)) {
                player.getCooldowns().addCooldown(stack, ROLL_COOLDOWN);
            }
            return InteractionResult.SUCCESS;
        }
        boolean now = !called(stack);
        stack.set(ModDataComponents.CALLED.get(), now);
        if (now) {
            WorldOrbEntity.of(server, hero);
        } else {
            WorldOrbEntity.dismiss(server, hero);
        }
        server.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), ModSounds.SCHROLLI_ORB.get(), SoundSource.PLAYERS, 0.6f, now ? 1.4f : 1.1f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        if (entity instanceof ServerPlayer player && called(stack) && (level.getGameTime() + player.getId()) % 10 == 0 && player.isAlive() && !player.isSpectator()) {
            WorldOrbEntity.of(level, player);
        }
    }
}
