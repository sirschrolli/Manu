package io.github.sirschrolli.kingdomsatwar.client.tailoring;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.banner.BannerFlagModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jspecify.annotations.Nullable;

/**
 * Das Fenster des Schneidertischs (seit 2.2): links Kleidungsstück und Banner, in der Mitte das Wappen auf seinem Tuch (wie am
 * Webstuhl), rechts das fertige Stück.
 */
public class TailorTableScreen extends AbstractContainerScreen<TailorTableMenu> {
    private static final Identifier BACKGROUND = KingdomsAtWar.id("textures/gui/tailor_table.png");
    private static final Identifier GARMENT_SLOT = KingdomsAtWar.id("container/slot/accessory_cloak");
    private static final Identifier BANNER_SLOT = Identifier.withDefaultNamespace("container/slot/banner");
    private @Nullable BannerFlagModel flag;

    public TailorTableScreen(TailorTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        this.flag = new BannerFlagModel(this.minecraft.getEntityModels().bakeLayer(ModelLayers.STANDING_BANNER_FLAG));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x = this.leftPos;
        int y = this.topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0.0f, 0.0f, this.imageWidth, this.imageHeight, 256, 256);
        Slot garment = this.menu.getSlot(TailorTableMenu.GARMENT);
        Slot banner = this.menu.getSlot(TailorTableMenu.BANNER);
        if (!garment.hasItem()) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, GARMENT_SLOT, x + garment.x, y + garment.y, 16, 16);
        }
        if (!banner.hasItem()) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, BANNER_SLOT, x + banner.x, y + banner.y, 16, 16);
        }
        // das Wappen des Banners auf seinem Tuch (ohne Banner: das Tuch in der Farbe des Stücks)
        ItemStack bannerStack = this.menu.banner();
        if (this.flag != null && bannerStack.getItem() instanceof BannerItem item) {
            BannerPatternLayers patterns = bannerStack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
            g.bannerPattern(this.flag, item.getColor(), patterns, x + 78, y + 14, x + 98, y + 54);
        } else if (this.menu.garment().getItem() instanceof GarmentItem) {
            int color = 0xFF000000 | GarmentItem.color(this.menu.garment());
            g.fill(x + 78, y + 14, x + 98, y + 54, color);
        }
    }
}
