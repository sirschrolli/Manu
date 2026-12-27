package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Die Bilder der großen Küche (1.0 Beta 9, gezeichnet von {@code tools/kitchen_gui.py}): das Kochbuch-Fenster und die Bühnen der vier
 * Minispiele – der Herd von oben (Topf und Löffel) und von vorn (Pfanne über den Flammen), das Feuermaul des Backofens mit
 * Thermometer und Blasebalg, das Schneidebrett mit Messer, Salzstreuer und dem, was geschnitten wird. Die Maße hier gelten auch dort.
 */
final class KitchenArt {
    private KitchenArt() {}

    static final Identifier BOOK = KingdomsAtWar.id("textures/gui/kitchen/book.png");
    static final Identifier STOVE = KingdomsAtWar.id("textures/gui/kitchen/stove.png");
    static final Identifier OVEN = KingdomsAtWar.id("textures/gui/kitchen/oven.png");
    static final Identifier BOARD = KingdomsAtWar.id("textures/gui/kitchen/board.png");

    static final int BOOK_W = 512;
    static final int BOOK_H = 512;
    static final int STOVE_W = 512;
    static final int STOVE_H = 512;
    static final int OVEN_W = 512;
    static final int OVEN_H = 256;
    static final int BOARD_W = 512;
    static final int BOARD_H = 256;

    /** Das Fenster und die Bühne der Spiele darin. */
    static final int PANEL_W = 316;
    static final int PANEL_H = 222;
    static final int STAGE_X = 16;
    static final int STAGE_Y = 24;
    static final int STAGE_W = 284;
    static final int STAGE_H = 150;
    /** Dasselbe Fenster mit einem einzigen Feld (beim Kochen und für das Ergebnis). */
    static final int PANEL_PLAY_V = 270;

    static void book(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, u, v, w, h, BOOK_W, BOOK_H);
    }

    static void book(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, u, v, w, h, BOOK_W, BOOK_H, argb);
    }

    static void stove(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, STOVE, x, y, u, v, w, h, STOVE_W, STOVE_H);
    }

    static void stove(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, STOVE, x, y, u, v, w, h, STOVE_W, STOVE_H, argb);
    }

    static void oven(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, OVEN, x, y, u, v, w, h, OVEN_W, OVEN_H);
    }

    static void oven(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, OVEN, x, y, u, v, w, h, OVEN_W, OVEN_H, argb);
    }

    static void board(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, BOARD, x, y, u, v, w, h, BOARD_W, BOARD_H);
    }

    // ------------------------------------------------------------------ Kochbuch (book.png)

    static final int ROW_W = 124;
    static final int ROW_H = 16;
    static final int ROW_HOVER_V = 0;
    static final int ROW_SELECTED_V = 16;
    static final int ROW_HEADER_V = 32;
    static final int ROW_U = 320;
    static final int KNOB_U = 448;
    static final int KNOB_W = 6;
    static final int KNOB_H = 20;
    static final int BUTTON_U = 320;
    static final int BUTTON_V = 48;
    static final int BUTTON_W = 80;
    static final int BUTTON_H = 20;
    static final int GAME_ICON_U = 400;
    static final int GAME_ICON_V = 48;
    static final int CHECK_U = 400;
    static final int CROSS_U = 409;
    static final int ARROW_L_U = 418;
    static final int ARROW_R_U = 425;
    static final int STAR_U = 432;
    static final int STAR_EMPTY_U = 441;
    static final int MARK_V = 64;
    static final int EMBLEM_U = 400;
    static final int EMBLEM_V = 80;
    static final int RIBBON_V = 224;
    static final int RIBBON_W = 200;
    static final int RIBBON_H = 40;

    // ------------------------------------------------------------------ Herd (stove.png)

    static final int POT_V = 152;
    static final int POT_SIZE = 112;
    static final int SOUP_U = 112;
    static final int SOUP_SIZE = 96;
    static final int SWIRL_U = 208;
    static final int MARKER_U = 304;
    static final int MARKER_GOLD_U = 320;
    static final int SPOON_U = 336;
    static final int SPOON_SIZE = 48;
    /** Die Mitte der Löffelkelle im Bild des Löffels. */
    static final int SPOON_TIP_X = 12;
    static final int SPOON_TIP_Y = 36;
    static final int BUBBLE_U = 384;
    static final int STEAM_U = 408;
    static final int FLIP_STAGE_V = 264;
    static final int PAN_U = 288;
    static final int PAN_V = 264;
    static final int PAN_W = 160;
    static final int PAN_H = 40;
    static final int FLAME_U = 288;
    static final int FLAME_V = 304;
    static final int FLAME_W = 20;
    static final int FLAME_H = 28;
    static final int SMOKE_U = 368;
    static final int BAR_U = 288;
    static final int BAR_V = 336;
    static final int BAR_W = 164;
    static final int BAR_H = 14;
    /** Was in der Pfanne liegt: Zeilen Fladen, Filet, Schnitzel; Spalten roh, golden, verbrannt. */
    static final int PAN_FOOD_V = 416;
    static final int PAN_FOOD_W = 48;
    static final int PAN_FOOD_H = 18;
    static final int PAN_FOOD_STEP = 20;

    // ------------------------------------------------------------------ Backofen (oven.png)

    static final int BIG_FLAME_U = 288;
    static final int BIG_FLAME_W = 32;
    static final int BIG_FLAME_H = 44;
    static final int THERMO_U = 288;
    static final int THERMO_V = 48;
    static final int THERMO_W = 22;
    static final int THERMO_H = 132;
    static final int BELLOWS_U = 312;
    static final int BELLOWS_V = 48;
    static final int BELLOWS_W = 56;
    static final int BELLOWS_H = 36;
    static final int GLOW_U = 368;
    static final int GLOW_V = 48;
    static final int GLOW_W = 96;
    static final int GLOW_H = 40;

    // ------------------------------------------------------------------ Schneidebrett (board.png)

    static final int KNIFE_U = 288;
    static final int KNIFE_W = 24;
    static final int KNIFE_H = 52;
    static final int FOOD_U = 320;
    static final int FOOD_W = 128;
    static final int FISH_V = 0;
    static final int FISH_H = 40;
    static final int ROOT_V = 40;
    static final int GREEN_V = 72;
    static final int VEG_H = 32;
    static final int SHAKER_U = 288;
    static final int SHAKER_V = 80;
    static final int SHAKER_W = 20;
    static final int SHAKER_H = 30;
    static final int SEASON_U = 288;
    static final int SEASON_V = 112;
    static final int SEASON_W = 14;
    static final int SEASON_H = 92;

    // ------------------------------------------------------------------ Farben

    /** Die Farbe dessen, was im Topf ist: Brühe, Teig oder Kompott – je nach Gericht und Welt. */
    static int soup(Meal meal) {
        if (!(meal instanceof Dish dish)) {
            // die einfache Küche (seit 1.1): Rote Bete, Pilze, Gemüse, Süßes
            String id = meal.id();
            return id.contains("beetroot") ? 0xA82A3A : id.contains("mushroom") || id.contains("suspicious") ? 0xC49A74 : id.contains("chili") || id.contains("tomato") ? 0xC8402A
                    : id.contains("jam") || id.contains("berries") ? 0xB03A78 : id.contains("tea") ? 0xB8C86C : id.contains("pudding") || id.contains("candy") ? 0xF2E2B6 : 0xD08A40;
        }
        switch (dish.id()) {
            case "pancakes", "soul_berry_pancakes", "farmhouse_bread", "cheesecake", "honey_cake" -> {
                return 0xF2E2B6;
            }
            case "moon_cake" -> {
                return 0xE8D0F0;
            }
            case "royal_fish_feast" -> {
                return 0xF0C860;
            }
            case "truffle_risotto" -> {
                return 0xE6D6A6;
            }
            case "potato_soup" -> {
                return 0xE8CC80;
            }
            case "goulash" -> {
                return 0x9A3818;
            }
            case "venison_ragout" -> {
                return 0x74301A;
            }
            case "onion_soup" -> {
                return 0xB87A34;
            }
            case "deep_sea_glow_soup" -> {
                return 0x3CB0C8;
            }
            case "seafood_stew" -> {
                return 0xDA6C3C;
            }
            case "mussels_in_wine" -> {
                return 0xE8DCA4;
            }
            case "float_berry_compote" -> {
                return 0xC89AE8;
            }
            default -> {
            }
        }
        return switch (dish.world()) {
            case OVERWORLD -> 0xD08A40;
            case NETHER -> 0xC8402A;
            case END -> 0xB88CD8;
            case SHADOW -> 0x7C6CC0;
            case FAE -> 0xF0A6CC;
            case SEA -> 0x4CBCAA;
            case ABYSS -> 0xB24E9E;
            case LEGEND -> 0xE8C060;
        };
    }
}
