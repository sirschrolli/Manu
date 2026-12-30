package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Die Bilder des aufgeschlagenen Kochbuchs (2.0, gezeichnet von {@code tools/kueche/kochbuch.py}, doppelt so fein wie die übrigen Fenster): zwei Bildpunkte je
 * Punkt. Die Maße hier gelten auch dort.
 */
final class CookbookArt {
    private CookbookArt() {}

    static final Identifier BOOK = KingdomsAtWar.id("textures/gui/kitchen/cookbook.png");
    static final Identifier ICONS = KingdomsAtWar.id("textures/gui/kitchen/cookbook_icons.png");
    private static final int SIZE = 1024;

    /** Das ganze Buch, dazu ragen links die Lesezeichen heraus. */
    static final int BOOK_W = 396;
    static final int BOOK_H = 230;
    static final int TAB_W = 30;
    static final int TAB_H = 17;
    static final int TAB_V = 234;
    /** Das Gemälde: Rahmen und (grauer) Hintergrund. */
    static final int FRAME_U = 400;
    static final int FRAME_W = 86;
    static final int FRAME_H = 76;
    static final int BACKDROP_V = 78;
    static final int BUTTON_U = 190;
    static final int BUTTON_V = 234;
    static final int BUTTON_W = 78;
    static final int BUTTON_H = 18;
    static final int CELL_U = 270;
    static final int CELL_V = 234;
    static final int CELL = 34;
    static final int RIBBON_U = 380;
    static final int RIBBON_V = 234;
    static final int RIBBON_W = 15;
    static final int RIBBON_H = 30;
    static final int MARK_U = 270;
    static final int MARK_V = 272;
    static final int TURN_U = 270;
    static final int TURN_V = 284;
    static final int TURN_W = 20;
    static final int TURN_H = 11;
    static final int LINE_U = 190;
    static final int LINE_V = 298;
    static final int LINE_W = 172;
    static final int LINE_H = 7;
    static final int SEARCH_U = 190;
    static final int SEARCH_V = 308;
    static final int SEARCH_W = 104;
    static final int SEARCH_H = 13;

    /** Kleine Zeichen in Tinte (9 × 9). */
    enum Mark { CHECK, CROSS, STAR, STAR_EMPTY, LEFT, RIGHT, LOCK, LEFT_HOT, RIGHT_HOT }

    static final int INK = 0xFF3B2716;
    static final int INK_SOFT = 0xFF7A6040;
    static final int INK_FAINT = 0xFFA08A66;
    static final int INK_RED = 0xFF9C2A18;
    static final int INK_GREEN = 0xFF2F6E28;
    static final int INK_BLUE = 0xFF2C4A86;
    static final int INK_GOLD = 0xFF8A5410;

    static void draw(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, u * 2.0f, v * 2.0f, w, h, w * 2, h * 2, SIZE, SIZE);
    }

    static void draw(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, u * 2.0f, v * 2.0f, w, h, w * 2, h * 2, SIZE, SIZE, argb);
    }

    static void mark(GuiGraphicsExtractor g, Mark mark, int x, int y) {
        draw(g, x, y, MARK_U + mark.ordinal() * 10, MARK_V, 9, 9);
    }

    /** Ein Zeichen (14 × 14): die zwölf Gruppen, dahinter die sechzehn Minispiele. */
    static void icon(GuiGraphicsExtractor g, int index, int x, int y, int size) {
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, index % 8 * 30.0f, index / 8 * 30.0f, size, size, 28, 28, 256, 128);
    }
}
