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
public record DishView(ItemStackRenderState item, float yaw, float tilt, float lift, float spin, int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState {
    /** So hoch über der Mitte des Modells liegt die Achse des Bratspießes (Blöcke). */
    static final float AXIS = 0.3125f;

    /**
     * Zeigt {@code stack} in diesem Rechteck.
     *
     * @param size so viele Punkte misst ein Block
     * @param lift so weit steht der Boden des Gerichts unter der Mitte des Rechtecks (Blöcke)
     */
    static void show(GuiGraphicsExtractor g, ItemStack stack, int x0, int y0, int x1, int y1, float size, float yaw, float tilt, float lift) {
        show(g, stack, x0, y0, x1, y1, size, yaw, tilt, lift, 0.0f);
    }

    /** Zeigt den Bratspieß von vorn, um seine Achse gedreht ({@code spin}, Grad); die Achse liegt in der Mitte des Rechtecks. */
    static void spit(GuiGraphicsExtractor g, ItemStack stack, int x0, int y0, int x1, int y1, float size, float spin) {
        show(g, stack, x0, y0, x1, y1, size, 0.0f, 9.0f, 0.5f + AXIS, spin);
    }

    private static void show(GuiGraphicsExtractor g, ItemStack stack, int x0, int y0, int x1, int y1, float size, float yaw, float tilt, float lift, float spin) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStackRenderState item = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.NONE, minecraft.level, null, 0);
        ScreenRectangle scissor = g.peekScissorStack();
        g.submitPictureInPictureRenderState(new DishView(item, yaw, tilt, lift, spin, x0, y0, x1, y1, size, scissor,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor)));
    }
}
