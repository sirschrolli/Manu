package io.github.sirschrolli.kingdomsatwar.client.dungeon;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState.HandRenderSelection;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.client.ClientHooks;
import org.jspecify.annotations.Nullable;

/**
 * Die Hände dessen, dem man im Dungeon zusieht (seit 3.2.13): Wer durch die Augen eines Gefährten schaut, sieht auch seine Hände und
 * was er darin hält – seinen Arm in seiner Haut, das Schwert und den Schild, den Bogen, den er spannt, die Fackel, die Karte; das
 * Ausholen, das Essen, das Senken und Heben beim Wechseln, das Nachschwingen beim Umsehen. Minecraft zeigt Zuschauern keine Hände;
 * hier entsteht ihr Bild aus dem, was der Client von dem anderen weiß – gezeichnet wie die eigenen Hände.
 */
public final class WatchedHands {
    /** Wem die Hände gehören (Nummer des Wesens) – oder −1. */
    private static int owner = -1;
    private static ItemStack mainHand = ItemStack.EMPTY;
    private static ItemStack offHand = ItemStack.EMPTY;
    private static float mainHeight;
    private static float oMainHeight;
    private static float offHeight;
    private static float oOffHeight;
    private static float xBob;
    private static float xBobO;
    private static float yBob;
    private static float yBobO;
    /** Stehen in diesem Bild die Hände des anderen bereit (statt der eigenen, leeren)? */
    private static boolean showing;

    private WatchedHands() {}

    /** Zeichnet das Spiel in diesem Bild die Hände des anderen? */
    public static boolean showing() {
        return showing;
    }

    /** Wessen Hände gerade zu sehen sind – oder {@code null}. */
    public static @Nullable Player owner(Minecraft minecraft) {
        Player watched = DungeonWatchClient.watched(minecraft);
        return watched != null && watched.getId() == owner ? watched : null;
    }

    // =====================================================================================
    // Jeder Tick: dem anderen folgen
    // =====================================================================================

    /** Jeden Client-Tick: Blick (die Hand schwingt etwas nach) und Wechsel (sie senkt sich und hebt sich mit dem Neuen). */
    static void tick(Minecraft minecraft) {
        Player watched = DungeonWatchClient.watched(minecraft);
        if (watched == null) {
            owner = -1;
            return;
        }
        if (watched.getId() != owner) {
            // ein anderer: seine Hände gleich so, wie sie sind
            owner = watched.getId();
            mainHand = watched.getMainHandItem();
            offHand = watched.getOffhandItem();
            mainHeight = oMainHeight = offHeight = oOffHeight = 1.0f;
            xBob = xBobO = watched.getXRot();
            yBob = yBobO = watched.getYRot();
            return;
        }
        xBobO = xBob;
        yBobO = yBob;
        xBob += (watched.getXRot() - xBob) * 0.5f;
        yBob += Mth.wrapDegrees(watched.getYRot() - yBob) * 0.5f;
        oMainHeight = mainHeight;
        oOffHeight = offHeight;
        ItemStack nextMain = watched.getMainHandItem();
        ItemStack nextOff = watched.getOffhandItem();
        if (quiet(minecraft, mainHand, nextMain)) {
            mainHand = nextMain;
        }
        if (quiet(minecraft, offHand, nextOff)) {
            offHand = nextOff;
        }
        boolean swapMain = ClientHooks.shouldCauseReequipAnimation(mainHand, nextMain, -1);
        boolean swapOff = ClientHooks.shouldCauseReequipAnimation(offHand, nextOff, -1);
        if (!swapMain) {
            mainHand = nextMain;
        }
        if (!swapOff) {
            offHand = nextOff;
        }
        mainHeight += Mth.clamp((swapMain ? 0.0f : 1.0f) - mainHeight, -0.4f, 0.4f);
        offHeight += Mth.clamp((swapOff ? 0.0f : 1.0f) - offHeight, -0.4f, 0.4f);
        // ganz unten: das Neue kommt in die Hand
        if (mainHeight < 0.1f) {
            mainHand = nextMain;
        }
        if (offHeight < 0.1f) {
            offHand = nextOff;
        }
    }

    /** Dasselbe Ding (nur abgenutzt oder anders gezählt) – oder eins, bei dessen Wechsel die Hand nicht sinkt: gleich tauschen. */
    private static boolean quiet(Minecraft minecraft, ItemStack shown, ItemStack next) {
        return ItemStack.matchesIgnoringComponents(shown, next, DataComponentType::ignoreSwapAnimation)
                || !minecraft.getItemModelResolver().shouldPlaySwapAnimation(next);
    }

    /** Wie hoch die Hand gerade ist (1: ganz oben, 0: gesenkt). */
    public static float height(InteractionHand hand, float partialTicks) {
        return hand == InteractionHand.MAIN_HAND ? Mth.lerp(partialTicks, oMainHeight, mainHeight) : Mth.lerp(partialTicks, oOffHeight, offHeight);
    }

    /** Wohin die Hand nachschwingt (senkrecht). */
    public static float xBob(float partialTicks) {
        return Mth.lerp(partialTicks, xBobO, xBob);
    }

    /** Wohin die Hand nachschwingt (waagrecht). */
    public static float yBob(float partialTicks) {
        return Mth.lerp(partialTicks, yBobO, yBob);
    }

    // =====================================================================================
    // Jedes Bild: seine Hände statt der eigenen
    // =====================================================================================

    /**
     * Nach dem eigenen Zustand (der als Zuschauer leere Hände hat): Arm, Haut und Haltung des anderen, seine Dinge in den Händen, seine
     * Bewegungen – und brennt er, brennt es auch vor den eigenen Augen.
     */
    public static void extract(Minecraft minecraft, DeltaTracker delta, PlayerRenderState state) {
        showing = false;
        Player watched = owner(minecraft);
        if (watched == null || !state.hasPlayer || minecraft.level == null) {
            return;
        }
        float partialTicks = delta.getGameTimeDeltaPartialTick(!minecraft.level.tickRateManager().isEntityFrozen(watched));
        if (!(minecraft.getEntityRenderDispatcher().extractEntity(watched, partialTicks) instanceof AvatarRenderState avatar)) {
            return;
        }
        state.avatarRenderState = avatar;
        if (minecraft.options.getCameraType().isFirstPerson()) {
            state.isOnFire = watched.isOnFire();
        }
        FirstPersonHandsAndItemsRenderState hands = state.firstPersonHandsAndItems;
        LivingEntity.SwingDescription swing = watched.getCurrentSwing();
        hands.attackHand = swing == null ? InteractionHand.MAIN_HAND : swing.hand();
        hands.viewXRot = watched.getViewXRot(partialTicks);
        hands.viewYRot = watched.getViewYRot(partialTicks);
        hands.xBob = xBob(partialTicks);
        hands.yBob = hands.viewYRot - Mth.wrapDegrees(hands.viewYRot - yBob(partialTicks));
        hands.isScoping = watched.isScoping();
        hands.useItemRemainingTicks = watched.getUseItemRemainingTicks();
        hands.handRenderSelection = selection(watched);
        hands.mainHandItem = mainHand;
        hands.offHandItem = offHand;
        hands.mainHandHeight = mainHeight;
        hands.oldMainHandHeight = oMainHeight;
        hands.offHandHeight = offHeight;
        hands.oldOffHandHeight = oOffHeight;
        boolean right = watched.getMainArm() == HumanoidArm.RIGHT;
        ItemDisplayContext mainContext = right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        ItemDisplayContext offContext = right ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        hands.mainHandRenderState.clear();
        hands.offHandRenderState.clear();
        minecraft.getItemModelResolver().updateForTopItem(hands.mainHandRenderState, mainHand, mainContext, watched.level(), watched,
                watched.getId() + mainContext.ordinal());
        minecraft.getItemModelResolver().updateForTopItem(hands.offHandRenderState, offHand, offContext, watched.level(), watched,
                watched.getId() + offContext.ordinal());
        hands.mainHandUseDuration = mainHand.getUseDuration(watched);
        hands.offHandUseDuration = offHand.getUseDuration(watched);
        hands.mainHandChargeDuration = CrossbowItem.getChargeDuration(mainHand, watched);
        hands.offHandChargeDuration = CrossbowItem.getChargeDuration(offHand, watched);
        hands.mainHandSwapScale = minecraft.getItemModelResolver().swapAnimationScale(mainHand);
        hands.offHandSwapScale = minecraft.getItemModelResolver().swapAnimationScale(offHand);
        hands.hasMainHandMapData = map(minecraft, watched, mainHand, hands.mainHandMapRenderState);
        hands.hasOffHandMapData = map(minecraft, watched, offHand, hands.offHandMapRenderState);
        showing = true;
    }

    /**
     * Welche Hände zu sehen sind – wie bei einem selbst: Wer Bogen oder Armbrust spannt, zeigt nur diese Hand; eine geladene Armbrust in
     * der Haupthand lässt die andere verschwinden.
     */
    private static HandRenderSelection selection(Player player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (!main.is(Items.BOW) && !off.is(Items.BOW) && !main.is(Items.CROSSBOW) && !off.is(Items.CROSSBOW)) {
            return HandRenderSelection.RENDER_BOTH_HANDS;
        }
        if (!player.isUsingItem()) {
            return charged(main) ? HandRenderSelection.RENDER_MAIN_HAND_ONLY : HandRenderSelection.RENDER_BOTH_HANDS;
        }
        InteractionHand hand = player.getUsedItemHand();
        ItemStack used = player.getUseItem();
        if (used.is(Items.BOW) || used.is(Items.CROSSBOW)) {
            return HandRenderSelection.onlyForHand(hand);
        }
        return hand == InteractionHand.MAIN_HAND && charged(off) ? HandRenderSelection.RENDER_MAIN_HAND_ONLY : HandRenderSelection.RENDER_BOTH_HANDS;
    }

    private static boolean charged(ItemStack stack) {
        return stack.is(Items.CROSSBOW) && CrossbowItem.isCharged(stack);
    }

    /** Eine Karte in seiner Hand: ihr Bild, soweit der Client es kennt. */
    private static boolean map(Minecraft minecraft, Player player, ItemStack stack, MapRenderState out) {
        MapId id = stack.get(DataComponents.MAP_ID);
        MapItemSavedData data = id == null ? null : MapItem.getSavedData(stack, player.level());
        if (id == null || data == null) {
            return false;
        }
        minecraft.getMapRenderer().extractRenderState(id, data, out);
        return true;
    }
}
