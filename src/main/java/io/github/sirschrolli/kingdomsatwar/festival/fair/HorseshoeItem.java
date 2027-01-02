package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * Ein Hufeisen (seit 2.0): Man holt aus und lässt los, je länger, desto weiter. Auf dem Dorffest bekommt man drei geliehen und wirft damit auf den Pflock ({@link Horseshoes}); eigene (der Preis)
 * hebt man einfach wieder auf.
 */
public class HorseshoeItem extends Item {
    /** So lange (Ticks) holt man für den weitesten Wurf aus. */
    public static final int FULL = 24;
    private static final String LENT = "KawLent";

    public HorseshoeItem(Properties properties) {
        super(properties);
    }

    /** So schnell fliegt es (Blöcke je Tick). */
    public static float speed(float power) {
        return 0.28f + 0.62f * Mth.clamp(power, 0.0f, 1.0f);
    }

    /** Wie weit er schon ausgeholt hat (0 bis 1). */
    public static float power(LivingEntity who, float partialTicks) {
        return who.isUsingItem() && who.getUseItem().getItem() instanceof HorseshoeItem ? Mth.clamp((who.getTicksUsingItem() + partialTicks) / FULL, 0.0f, 1.0f) : 0.0f;
    }

    static ItemStack lent(int count) {
        ItemStack stack = new ItemStack(Fairground.HORSESHOE.get(), count);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(LENT, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    static boolean isLent(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return stack.getItem() instanceof HorseshoeItem && data != null && data.copyTag().getBooleanOr(LENT, false);
    }

    /** Die geliehenen gehen zurück. */
    static void takeBack(Player player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isLent(inventory.getItem(i))) {
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        if (isLent(player.inventoryMenu.getCarried())) {
            player.inventoryMenu.setCarried(ItemStack.EMPTY);
        }
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TRIDENT;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        int held = this.getUseDuration(stack, entity) - remainingTime;
        if (!(entity instanceof Player player) || held < 3) {
            return false;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer thrower) {
            boolean lent = isLent(stack);
            if (lent && !Fairs.thrown(thrower)) {
                if (!Fairs.throwing(thrower.getUUID())) {
                    takeBack(thrower);                                                         // (das Spiel ist längst vorbei)
                }
                return false;
            }
            HorseshoeEntity shoe = new HorseshoeEntity(server, thrower, stack.copyWithCount(1), lent);
            shoe.shootFromRotation(thrower, thrower.getXRot() - 18.0f, thrower.getYRot(), 0.0f, speed(held / (float) FULL), 0.25f);
            shoe.setDeltaMovement(shoe.getDeltaMovement().subtract(thrower.getKnownMovement().multiply(1.0, thrower.onGround() ? 0.0 : 1.0, 1.0)));
            server.addFreshEntity(shoe);
            server.playSound(null, thrower.getX(), thrower.getY(), thrower.getZ(), SoundEvents.WITCH_THROW, SoundSource.PLAYERS, 0.7f, 0.7f + level.getRandom().nextFloat() * 0.1f);
        }
        stack.consume(1, player);
        return true;
    }

    /** Geliehene, deren Spiel vorbei ist, verschwinden (wer wegläuft, behält keine). */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.@org.jspecify.annotations.Nullable EquipmentSlot slot) {
        super.inventoryTick(stack, level, entity, slot);
        if (entity instanceof Player player && level.getGameTime() % 20 == 0 && isLent(stack) && !Fairs.throwing(player.getUUID())) {
            stack.setCount(0);
        }
    }
}
