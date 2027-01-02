package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Zeichnet ein {@link DishView}: das Gericht im Licht des Fensters, von schräg oben gesehen. */
final class DishViewRenderer extends PictureInPictureRenderer<DishView> {
    /** Volles Licht. */
    private static final int BRIGHT = 0xF000F0;

    @Override
    public Class<DishView> getRenderStateClass() {
        return DishView.class;
    }

    @Override
    protected String getTextureLabel() {
        return "kingdomsatwar dish";
    }

    /** Der Nullpunkt liegt in der Mitte des Bildes. */
    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0f;
    }

    @Override
    protected void renderToTexture(DishView view, PoseStack pose, SubmitNodeCollector collector) {
        // (das Licht der Figuren im Inventar kommt von vorn – mit dem der Gegenstände lägen die Seiten im Dunkeln)
        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        // im Fenster zeigt y nach unten: umdrehen, dann zum Betrachter neigen und drehen
        pose.rotate(Axis.XP.rotationDegrees(180.0f));
        pose.rotate(Axis.XP.rotationDegrees(view.tilt()));
        pose.translate(0.0f, 0.5f - view.lift(), 0.0f);
        pose.rotate(Axis.YP.rotationDegrees(view.yaw()));
        if (view.spin() != 0.0f) {
            pose.translate(0.0f, DishView.AXIS, 0.0f);
            pose.rotate(Axis.XP.rotationDegrees(view.spin()));
            pose.translate(0.0f, -DishView.AXIS, 0.0f);
        }
        view.item().submit(pose, collector, BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }
}
