package io.github.sirschrolli.kingdomsatwar.urmeer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Keine Boote im Urmeer (seit 1.1): Boote, Truhenboote und Flöße lassen sich dort nicht zu Wasser lassen, und jedes, das doch da ist – aus
 * älteren Spielständen, durch ein Gezeitentor oder aus einem Werfer –, geht unter. Drei Sekunden lang läuft es schaukelnd voll, dann wirft
 * es alle ab, sinkt ein paar Blöcke tief und zerbricht. Was in seiner Truhe lag, treibt oben und verschwindet nicht von selbst.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class SinkingBoats {
    /** So lange läuft ein Boot voll (genau so lange schaukelt Minecraft es über einem Strudel, bevor es alle abwirft). */
    public static final int FILLING = 60;
    /** So lange sinkt es danach höchstens, bis es zerbricht. */
    public static final int SINKING = 50;

    /** Seit wie vielen Ticks es untergeht und auf welcher Höhe es schwamm (am Boot gespeichert). */
    private static final String SINCE = "kingdomsatwar.sinking";
    private static final String SURFACE = "kingdomsatwar.sinking_from";

    private SinkingBoats() {}

    /** Ist das ein Boot (oder Floß), das man in dieser Welt nicht zu Wasser lassen kann? */
    public static boolean refuses(ResourceKey<Level> dimension, ItemStack stack) {
        return UrmeerRules.forbidden(dimension) && stack.getItem() instanceof BoatItem;
    }

    /** Niemand setzt dort ein Boot aufs Wasser. */
    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (!refuses(event.getLevel().dimension(), event.getItemStack())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (event.getEntity() instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.urmeer_no_boats").withStyle(ChatFormatting.AQUA));
        }
    }

    /** In ein Boot, das schon sinkt, steigt niemand mehr. */
    @SubscribeEvent
    static void onMount(EntityMountEvent event) {
        if (event.isMounting() && event.getEntityBeingMounted() instanceof AbstractBoat boat && boat.getPersistentData().getIntOr(SINCE, 0) > FILLING) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof AbstractBoat boat && !boat.isRemoved() && boat.level() instanceof ServerLevel level && UrmeerRules.forbidden(level)) {
            sink(level, boat);
        }
    }

    /** Ein Tick des Untergangs (für Tests auch außerhalb des Urmeers). */
    public static void sink(ServerLevel level, AbstractBoat boat) {
        CompoundTag data = boat.getPersistentData();
        int since = data.getIntOr(SINCE, 0);
        data.putInt(SINCE, since + 1);
        if (since == 0) {
            data.putDouble(SURFACE, boat.getY());
            for (Entity passenger : boat.getPassengers()) {
                if (passenger instanceof ServerPlayer player) {
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.urmeer_boat_sinks").withStyle(ChatFormatting.AQUA));
                }
            }
        }
        boolean wet = level.getFluidState(BlockPos.containing(boat.getX(), boat.getY() + 0.1, boat.getZ())).is(FluidTags.WATER);
        if (wet && since % 4 == 0) {
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, boat.getX(), boat.getY() + 0.2, boat.getZ(), 6, 0.6, 0.1, 0.6, 0.02);
        }
        if (since % 18 == 0) {
            float pitch = 0.45f + level.getRandom().nextFloat() * 0.2f;
            level.playSound(null, boat.getX(), boat.getY(), boat.getZ(), SoundEvents.FENCE_GATE_OPEN, SoundSource.NEUTRAL, 0.9f, pitch);
            if (wet) {
                level.playSound(null, boat.getX(), boat.getY(), boat.getZ(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.NEUTRAL, 0.6f, 1.1f);
            }
        }
        if (since < FILLING) {
            if (wet) {
                boat.onAboveBubbleColumn(true, boat.blockPosition());
            }
            return;
        }
        boat.ejectPassengers();
        boat.setDeltaMovement(boat.getDeltaMovement().multiply(0.7, 0.0, 0.7).add(0.0, -0.12, 0.0));
        if (!wet || boat.verticalCollisionBelow || since >= FILLING + SINKING) {
            shatter(level, boat, data.getDoubleOr(SURFACE, boat.getY()));
        }
    }

    /** Es zerbricht; alles, was darin war, treibt auf der Höhe {@code surface}, auf der es schwamm. */
    private static void shatter(ServerLevel level, AbstractBoat boat, double surface) {
        double y = Math.max(boat.getY(), surface) + 0.3;
        if (boat instanceof AbstractChestBoat chest) {
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                drift(level, boat, y, chest.removeItemNoUpdate(slot));
            }
            drift(level, boat, y, new ItemStack(Items.CHEST));
        }
        drift(level, boat, y, new ItemStack(Items.STICK, 3));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_PLANKS.defaultBlockState()), boat.getX(), boat.getY() + 0.3, boat.getZ(), 40,
                0.6, 0.3, 0.6, 0.05);
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, boat.getX(), boat.getY() + 0.4, boat.getZ(), 30, 0.7, 0.4, 0.7, 0.05);
        level.playSound(null, boat.getX(), boat.getY(), boat.getZ(), SoundEvents.WOOD_BREAK, SoundSource.NEUTRAL, 1.3f, 0.6f);
        boat.discard();
    }

    private static void drift(ServerLevel level, AbstractBoat boat, double y, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        RandomSource random = level.getRandom();
        ItemEntity item = new ItemEntity(level, boat.getX() + random.nextDouble() - 0.5, y, boat.getZ() + random.nextDouble() - 0.5, stack,
                (random.nextDouble() - 0.5) * 0.1, 0.05, (random.nextDouble() - 0.5) * 0.1);
        item.setDefaultPickUpDelay();
        item.setUnlimitedLifetime();
        level.addFreshEntity(item);
    }
}
