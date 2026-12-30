package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Ein Bild auf einem Bühnenblatt (2.0): wo es liegt, wie groß es ist und an welchem Punkt man es anfasst – alles in Bildpunkten, zwei je Punkt des Fensters. Die Bilder
 * selbst stehen in {@link StageArt}.
 */
record StageSprite(Identifier sheet, int sheetW, int sheetH, int u, int v, int w, int h, float ax, float ay) {
    /** So groß ist ein Bildpunkt im Fenster. */
    static final float D = 0.5f;

    /** Mit dem Anfasspunkt bei {@code x}, {@code y}. */
    void at(GuiGraphicsExtractor g, float x, float y) {
        this.draw(g, x, y, 1.0f, 1.0f, 0.0f, 0xFFFFFFFF);
    }

    void at(GuiGraphicsExtractor g, float x, float y, int argb) {
        this.draw(g, x, y, 1.0f, 1.0f, 0.0f, argb);
    }

    void at(GuiGraphicsExtractor g, float x, float y, float scale, float angle, int argb) {
        this.draw(g, x, y, scale, scale, angle, argb);
    }

    /** Dazu Größe (je Achse) und Drehung (Bogenmaß) um den Anfasspunkt. */
    void draw(GuiGraphicsExtractor g, float x, float y, float sx, float sy, float angle, int argb) {
        if (argb >>> 24 == 0) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        if (angle != 0.0f) {
            g.pose().rotate(angle);
        }
        g.pose().scale(D * sx, D * sy);
        g.pose().translate(-this.ax, -this.ay);
        g.blit(RenderPipelines.GUI_TEXTURED, this.sheet, 0, 0, this.u, this.v, this.w, this.h, this.w, this.h, this.sheetW, this.sheetH, argb);
        g.pose().popMatrix();
    }

    /** Nur ein Ausschnitt des Bildes ({@code pu}, {@code pv}, {@code pw}, {@code ph} in Bildpunkten), mit seiner linken oberen Ecke bei {@code x}, {@code y}. */
    void part(GuiGraphicsExtractor g, float x, float y, int pu, int pv, int pw, int ph, int argb) {
        if (pw <= 0 || ph <= 0) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(D, D);
        g.blit(RenderPipelines.GUI_TEXTURED, this.sheet, 0, 0, this.u + pu, this.v + pv, pw, ph, pw, ph, this.sheetW, this.sheetH, argb);
        g.pose().popMatrix();
    }

    /** Breite und Höhe im Fenster. */
    float width() {
        return this.w * D;
    }

    float height() {
        return this.h * D;
    }
}
