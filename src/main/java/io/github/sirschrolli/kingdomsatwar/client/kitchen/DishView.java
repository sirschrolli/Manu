package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Ein Gericht in 3D mitten in einem Fenster (2.0): das Modell, seine Drehung und Neigung (Grad) und wo es steht. Gezeichnet von {@link DishViewRenderer}. */
public record DishView(ItemStackRenderState item, float yaw, float tilt, float lift, int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState {
    /**
     * Zeigt {@code stack} in diesem Rechteck.
     *
     * @param size so viele Punkte misst ein Block
     * @param lift so weit steht der Boden des Gerichts unter der Mitte des Rechtecks (Blöcke)
     */
    static void show(GuiGraphicsExtractor g, ItemStack stack, int x0, int y0, int x1, int y1, float size, float yaw, float tilt, float lift) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStackRenderState item = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.NONE, minecraft.level, null, 0);
        ScreenRectangle scissor = g.peekScissorStack();
        g.submitPictureInPictureRenderState(new DishView(item, yaw, tilt, lift, x0, y0, x1, y1, size, scissor,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor)));
    }
}
