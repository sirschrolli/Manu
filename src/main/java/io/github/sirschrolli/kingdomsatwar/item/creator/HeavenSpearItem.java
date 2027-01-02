package io.github.sirschrolli.kingdomsatwar.item.creator;

import io.github.sirschrolli.kingdomsatwar.creator.CreatorArts;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import io.github.sirschrolli.kingdomsatwar.rules.AbilityWeapon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * Der Himmelsspeer: Schrollis eigener Speer (Beute, seit 2.0), ein Blatt aus Kristall zwischen zwei goldenen Schwingen. Er hat seine eigenen Kampfbewegungen und drei
 * Künste:
 * <ul>
 *     <li><b>Wirbel</b> (rechte Taste halten): Er kreist über dem Kopf – Geschosse von allen Seiten prallen ab, Hiebe treffen nur halb, wer in {@value #WHIRL_RADIUS}
 *     Blöcken steht, wird getroffen und fortgestoßen;</li>
 *     <li><b>Ansturm</b> (loslassen): Hinter der Spitze her schießt man nach vorn, durch alles hindurch ({@value #DASH_DAMAGE} Schaden);</li>
 *     <li><b>Wurf</b> (schleichend): Er fliegt bis zu vierzig Blöcke weit, zerbirst in Licht und kehrt von selbst in die Hand zurück – auch auf dem Rückweg trifft er.</li>
 * </ul>
 */
public class HeavenSpearItem extends Item implements AbilityWeapon {
    public static final double MELEE_DAMAGE = 24.0;
    public static final double WHIRL_RADIUS = 4.4;
    public static final float WHIRL_DAMAGE = 12.0f;
    /** Alle so viele Ticks trifft der Wirbel, so lange dauert er höchstens, und erst ab hier reißt einen das Loslassen nach vorn. */
    public static final int BEAT = 10;
    public static final int LONGEST = 80;
    public static final int READY = 10;
    /** So viel eines Hiebs kommt durch den Wirbel. */
    public static final float GUARD = 0.5f;
    public static final float DASH_DAMAGE = 28.0f;
    public static final int DASH_TICKS = 9;
    public static final double DASH_SPEED = 1.9;
    public static final int DASH_COOLDOWN = 50;
    public static final float THROW_DAMAGE = 30.0f;
    public static final float BURST_DAMAGE = 16.0f;
    public static final double BURST_RADIUS = 3.8;
    /** So lange ist er beim Wurf höchstens fort. */
    public static final int AWAY = 70;
    private static final int USE_DURATION = 72000;

    public HeavenSpearItem(Properties properties) {
        super(properties);
    }

    /** Wirbelt er den Speer gerade? */
    public static boolean whirling(LivingEntity entity) {
        return entity.isUsingItem() && entity.getUseItem().getItem() instanceof HeavenSpearItem;
    }

    /** Ist er gerade geworfen und noch nicht zurück? */
    public static boolean away(ItemStack stack, Level level) {
        Long until = stack.get(ModDataComponents.HURLED_UNTIL.get());
        return until != null && level.getGameTime() < until;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(this);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || away(stack, level)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            CreatorArts.hurl(player, stack);
            return InteractionResult.CONSUME;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return USE_DURATION;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        int turned = USE_DURATION - remaining;
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (turned >= LONGEST) {
            entity.stopUsingItem();
            rest(stack, entity, DASH_COOLDOWN + 30);
            return;
        }
        CreatorArts.whirl(server, entity, stack, turned);
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        int turned = USE_DURATION - remaining;
        if (turned >= READY && entity instanceof Player player) {
            CreatorArts.dash(player, stack);
            rest(stack, entity, DASH_COOLDOWN);
        } else {
            rest(stack, entity, 8);
        }
        return true;
    }

    private static void rest(ItemStack stack, LivingEntity entity, int ticks) {
        if (entity instanceof Player player) {
            player.getCooldowns().addCooldown(stack, ticks);
        }
    }
}
