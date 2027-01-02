package io.github.sirschrolli.kingdomsatwar.client.accessory;

import com.google.common.reflect.TypeToken;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackItem;
import io.github.sirschrolli.kingdomsatwar.network.AccessoryPayload;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.Backpacks;
import io.github.sirschrolli.kingdomsatwar.registry.ModMenus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Das Zubehör auf dem Bildschirm (seit 2.0): das Zubehörfenster, der Rucksack auf dem Rücken (für alle sichtbar, der Umhang
 * weicht ihm) und ein kleiner Knopf im Inventar über dem Platz der zweiten Hand, der das Zubehörfenster öffnet.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class AccessoryClient {
    /** Lage des Knopfs im Inventar (über dem Platz der zweiten Hand, bündig mit ihm). */
    private static final int BUTTON_X = 76;
    private static final int BUTTON_Y = 41;
    private static final net.minecraft.resources.Identifier BUTTON = net.minecraft.resources.Identifier.withDefaultNamespace("widget/button");
    private static final net.minecraft.resources.Identifier BUTTON_HOVER =
            net.minecraft.resources.Identifier.withDefaultNamespace("widget/button_highlighted");

    private AccessoryClient() {}

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.ACCESSORIES.get(), AccessoryScreen::new);
        event.register(ModMenus.DRAGON.get(), io.github.sirschrolli.kingdomsatwar.client.dragon.DragonScreen::new);
    }

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {},
                AccessoryClient::markBack);
    }

    /** Hängt ein Rucksack auf dem Rücken, kommt sein Modell in den Zustand des Spielers (für {@link BackpackLayer}). */
    private static void markBack(LivingEntity entity, LivingEntityRenderState state) {
        if (!(entity instanceof Player player) || !(state instanceof AvatarRenderState avatar)) {
            return;
        }
        ItemStack back = WornAccessories.back(player);
        if (!(back.getItem() instanceof BackpackItem)) {
            state.setRenderData(BackpackLayer.BACK, null);
            return;
        }
        ItemStackRenderState item = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForLiving(item, back, ItemDisplayContext.NONE, player);
        state.setRenderData(BackpackLayer.BACK, new BackpackLayer.Back(item, back.is(Backpacks.LARGE_BACKPACK.get())));
        avatar.showCape = false;
    }

    // =====================================================================================
    // Knopf im Inventar
    // =====================================================================================

    /** Ein kleiner Knopf im Stil von Minecraft, darauf ein Amulett. */
    static final class OpenButton extends Button {
        private static final ItemStack ICON = new ItemStack(AccessoryItems.get(Accessory.HEART_AMULET));

        OpenButton(int x, int y) {
            super(x, y, 18, 18, Component.translatable("gui.kingdomsatwar.accessories.open"),
                    button -> ClientPacketDistributor.sendToServer(new AccessoryPayload(AccessoryPayload.OPEN)), DEFAULT_NARRATION);
            this.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.accessories.open")));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, this.isHovered() ? BUTTON_HOVER : BUTTON,
                    this.getX(), this.getY(), this.getWidth(), this.getHeight());
            g.item(ICON, this.getX() + 1, this.getY() + 1);
        }
    }

    /**
     * Der Rucksack auf dem Rücken (seit 2.0): ein zweiter Knopf über dem des Zubehörs öffnet ihn – sichtbar, solange einer
     * dort hängt (wie die Taste B).
     */
    static final class BackpackButton extends Button {
        BackpackButton(int x, int y) {
            super(x, y, 18, 18, Component.translatable("gui.kingdomsatwar.backpack.open"),
                    button -> ClientPacketDistributor.sendToServer(new AccessoryPayload(AccessoryPayload.BACKPACK)), DEFAULT_NARRATION);
            this.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.backpack.open")));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            Player player = Minecraft.getInstance().player;
            ItemStack back = player == null ? ItemStack.EMPTY : WornAccessories.back(player);
            g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, this.isHovered() ? BUTTON_HOVER : BUTTON,
                    this.getX(), this.getY(), this.getWidth(), this.getHeight());
            if (!back.isEmpty()) {
                g.item(back, this.getX() + 1, this.getY() + 1);
            }
        }
    }

    private static boolean wearsBackpack() {
        Player player = Minecraft.getInstance().player;
        return player != null && WornAccessories.back(player).getItem() instanceof BackpackItem;
    }

    @SubscribeEvent
    static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen screen && Minecraft.getInstance().player != null
                && !Minecraft.getInstance().player.isSpectator()) {
            event.addListener(new OpenButton(screen.getLeftPos() + BUTTON_X, screen.getTopPos() + BUTTON_Y));
            BackpackButton backpack = new BackpackButton(screen.getLeftPos() + BUTTON_X, screen.getTopPos() + BUTTON_Y - 19);
            backpack.visible = wearsBackpack();
            event.addListener(backpack);
        }
    }

    /**
     * B öffnet den getragenen Rucksack auch aus dem Inventar und dem Zubehörfenster heraus (wer ihn dort eben aufgesetzt hat,
     * drückt die Taste meist sofort – vorher wirkte sie nur ohne offenes Fenster).
     */
    @SubscribeEvent
    static void onScreenKey(ScreenEvent.KeyPressed.Pre event) {
        if ((event.getScreen() instanceof InventoryScreen || event.getScreen() instanceof AccessoryScreen)
                && io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings.BACKPACK.matches(event.getKeyEvent()) && wearsBackpack()) {
            ClientPacketDistributor.sendToServer(new AccessoryPayload(AccessoryPayload.BACKPACK));
            event.setCanceled(true);
        }
    }

    /** Das Rezeptbuch schiebt das Inventar zur Seite – der Knopf geht mit. */
    @SubscribeEvent
    static void onScreenRender(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof InventoryScreen screen) {
            for (var child : screen.children()) {
                if (child instanceof OpenButton button) {
                    button.setX(screen.getLeftPos() + BUTTON_X);
                    button.setY(screen.getTopPos() + BUTTON_Y);
                } else if (child instanceof BackpackButton button) {
                    button.setX(screen.getLeftPos() + BUTTON_X);
                    button.setY(screen.getTopPos() + BUTTON_Y - 19);
                    button.visible = wearsBackpack();
                    button.active = button.visible;
                }
            }
        }
    }
}
