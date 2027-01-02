package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import org.jspecify.annotations.Nullable;

/**
 * Essen auf den Tisch stellen (2.0): <b>schleichen und rechts klicken</b> – mit jeder Speise, die ein 3D-Modell hat ({@link Served}), auch mit dem Essen von
 * Minecraft. Sie steht genau dort, wohin man zeigt, das Gesicht zu einem selbst.
 *
 * <p>Damit das nie stört: Im Kampf (bis {@value #CALM} Ticks nach dem letzten Treffer) isst man auch beim Schleichen einfach – einen Goldapfel stellt da niemand
 * hin –, auf gewachsenem Boden (Erde, Sand, Stein) nur, wenn man satt ist, und was man dort pflanzen kann (Karotten, Beeren), wird gepflanzt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class ServingEvents {
    /** So lange (Ticks) nach einem Treffer gilt man als im Kampf. */
    static final int CALM = 160;

    private ServingEvents() {}

    @SubscribeEvent
    static void onUse(UseItemOnBlockEvent event) {
        Player player = event.getPlayer();
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK || player == null || !player.isSecondaryUseActive() || !placeable(event.getItemStack())) {
            return;
        }
        UseOnContext context = event.getUseOnContext();
        if (place(player, event.getItemStack(), context.getClickedPos(), context.getClickedFace(), context.getClickLocation())) {
            event.cancelWithResult(InteractionResult.SUCCESS);
        }
    }

    /** Speisen und Getränke – aber keine rohen Zutaten wie Mehl oder Eier (die wirft man, die verarbeitet man). */
    public static boolean placeable(ItemStack stack) {
        Served served = Served.of(stack);
        return served != null && (served.hold() != Served.Hold.FRUIT || stack.has(DataComponents.CONSUMABLE));
    }

    /** Steckt der Spieler gerade in einem Kampf? */
    static boolean fighting(Player player) {
        int hurt = player.tickCount - player.getLastHurtByMobTimestamp();
        int hit = player.tickCount - player.getLastHurtMobTimestamp();
        return player.hurtTime > 0 || player.getLastHurtByMob() != null && hurt >= 0 && hurt < CALM || player.getLastHurtMob() != null && hit >= 0 && hit < CALM;
    }

    /** Stellt eine Speise des Stapels hin (auf beiden Seiten gleich entschieden; hingestellt wird auf dem Server). */
    public static boolean place(Player player, ItemStack stack, BlockPos clicked, Direction face, Vec3 hit) {
        Level level = player.level();
        BlockState there = level.getBlockState(clicked);
        boolean onTable = there.is(Kitchen.SERVED_DISH.get());
        if (!onTable && face != Direction.UP) {
            return false;
        }
        BlockPos pos = onTable ? clicked : clicked.above();
        BlockState state = level.getBlockState(pos);
        BlockPos below = pos.below();
        if (!state.is(Kitchen.SERVED_DISH.get()) && !(state.canBeReplaced() && state.getFluidState().isEmpty()) || !ServingBlock.carries(level, below)
                || !player.mayUseItemAt(pos, face, stack) || !level.mayInteract(player, pos) || fighting(player)) {
            return false;
        }
        if (stack.getItem() instanceof BlockItem crop && crop.getBlock().defaultBlockState().canSurvive(level, pos)) {
            return false;   // das pflanzt man
        }
        if (level.getBlockState(below).is(ModTags.Blocks.NATURAL_GROUND) && player.canEat(false)) {
            return false;   // unterwegs mit Hunger: essen
        }
        if (level.getBlockEntity(pos) instanceof ServingBlockEntity table && table.places().size() >= ServingBlockEntity.MOST) {
            return false;
        }
        if (!(player instanceof ServerPlayer server)) {
            return true;
        }
        return put(server, stack, pos, hit);
    }

    private static boolean put(ServerPlayer player, ItemStack stack, BlockPos pos, Vec3 hit) {
        Level level = player.level();
        boolean fresh = !level.getBlockState(pos).is(Kitchen.SERVED_DISH.get());
        if (fresh) {
            BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
            if (!level.setBlock(pos, Kitchen.SERVED_DISH.get().defaultBlockState(), Block.UPDATE_ALL)) {
                return false;
            }
            if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
                before.restore();
                return false;
            }
        }
        if (!(level.getBlockEntity(pos) instanceof ServingBlockEntity table)) {
            return false;
        }
        // das Gesicht des Gerichts zu dem, der es hinstellt (in Achteln gerastet)
        float yaw = Math.round(Mth.wrapDegrees(180.0f - player.getYRot()) / 22.5f) * 22.5f;
        Served served = Served.of(stack);
        ItemStack one = stack.copyWithCount(1);
        if (!table.put(one, (float) (hit.x - pos.getX()) * 16.0f, (float) (hit.z - pos.getZ()) * 16.0f, yaw)) {
            if (fresh) {
                level.removeBlock(pos, false);
            }
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("kitchen.kingdomsatwar.table.no_room")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
            return false;
        }
        stack.consume(1, player);
        level.playSound(null, hit.x, hit.y, hit.z, sound(served), SoundSource.BLOCKS, 0.7f, 1.1f + level.getRandom().nextFloat() * 0.2f);
        if (table.places().size() >= 4) {
            Achievements.grant(player, "kingdoms/table_laid");
        }
        return true;
    }

    /** So klingt es, wenn man es abstellt: Holz, Metall oder Glas. */
    private static SoundEvent sound(@Nullable Served served) {
        if (served == null) {
            return SoundEvents.WOOD_PLACE;
        }
        return switch (served.hold()) {
            case PAN -> SoundEvents.LANTERN_PLACE;
            case BOTTLE, JAR -> SoundEvents.GLASS_PLACE;
            case PLATE, BOWL -> SoundEvents.DECORATED_POT_PLACE;
            default -> SoundEvents.WOOD_PLACE;
        };
    }

    /** Von einer großen Platte haben schon so viele verschiedene Spieler gegessen. */
    static void shared(ServerPlayer player, int eaters) {
        if (eaters >= 2) {
            Achievements.grant(player, "kingdoms/shared_meal");
        }
    }
}
