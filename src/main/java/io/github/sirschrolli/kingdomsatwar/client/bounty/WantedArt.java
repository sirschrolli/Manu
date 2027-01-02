package io.github.sirschrolli.kingdomsatwar.client.bounty;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Was auf einem Steckbrief gezeichnet ist (seit 2.3.2): das Bild des Hauptmanns (seit 2.0 eine Federzeichnung, genau so wie er in der Welt aussieht:
 * tools/steckbrief_bild.py), „Gesucht“ in Rot, Münzbeträge mit kleinen Münzen und der Stempel, wenn die Sache erledigt ist.
 */
final class WantedArt {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/gui/wanted_board.png");
    static final int INK = 0xFF2E2014;
    static final int BROWN = 0xFF5C4128;
    static final int MUTED = 0xFF7D6650;
    static final int RED = 0xFF8E1B12;
    static final int GREEN = 0xFF2F6B2A;

    private WantedArt() {}

    /** Die Zeichnung eines Hauptmanns ({@code captain}) oder eines gewöhnlichen Räubers ({@code bandit}, {@code archer}). */
    static Identifier picture(String who, int face) {
        int last = (who.equals("captain") ? BanditCaptain.FACES : BanditEntity.VARIANTS) - 1;
        return KingdomsAtWar.id("textures/gui/wanted/" + who + "_" + Mth.clamp(face, 0, last) + ".png");
    }

    /** Das Bild des Hauptmanns, mit Tuscherahmen. */
    static void portrait(GuiGraphicsExtractor g, int face, int x, int y, int size) {
        portrait(g, picture("captain", face), x, y, size);
    }

    /** Wie oben, aus einer beliebigen Zeichnung (im Kerkerbuch auch die gewöhnlichen Räuber). */
    static void portrait(GuiGraphicsExtractor g, Identifier picture, int x, int y, int size) {
        g.fill(x - 2, y - 2, x + size + 2, y + size + 2, INK);
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFFE2CFA0);
        g.blit(RenderPipelines.GUI_TEXTURED, picture, x, y, 0.0f, 0.0f, size, size, 128, 128, 128, 128);
    }

    /** Ein Text, waagrecht zentriert (in {@code scale}-facher Größe). */
    static void centered(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        g.text(font, text, -font.width(text) / 2, 0, color, false);
        g.pose().popMatrix();
    }

    /** Wie {@link #centered}, aber höchstens {@code maxWidth} breit (sonst kleiner). */
    static void fitted(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int color, float scale, int maxWidth) {
        int width = font.width(text);
        float fit = width * scale > maxWidth ? maxWidth / (float) width : scale;
        centered(g, font, text, cx, y + Math.round((scale - fit) * 4.0f), color, fit);
    }

    /** Ein Text in {@code scale}-facher Größe. */
    static void text(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Wie breit ein Münzbetrag gezeichnet ist. */
    static int coinsWidth(Font font, int amount, float scale) {
        int width = 0;
        int rest = Math.max(0, amount);
        boolean any = false;
        for (int i = Coin.values().length - 1; i >= 0; i--) {
            int n = rest / Coin.values()[i].value();
            rest -= n * Coin.values()[i].value();
            if (n > 0 || i == 0 && !any) {
                width += 9 + Math.round(font.width(String.valueOf(n)) * scale) + 3;
                any = true;
            }
        }
        return Math.max(0, width - 3);
    }

    /** Ein Münzbetrag mit kleinen Münzen. */
    static void coins(GuiGraphicsExtractor g, Font font, int x, int y, int amount, float scale) {
        int cx = x;
        int rest = Math.max(0, amount);
        boolean any = false;
        for (int i = Coin.values().length - 1; i >= 0; i--) {
            Coin coin = Coin.values()[i];
            int n = rest / coin.value();
            rest -= n * coin.value();
            if (n > 0 || i == 0 && !any) {
                g.pose().pushMatrix();
                g.pose().translate(cx, y - 1);
                g.pose().scale(0.5f, 0.5f);
                g.item(new ItemStack(coin.item()), 0, 0);
                g.pose().popMatrix();
                String s = String.valueOf(n);
                text(g, font, Component.literal(s), cx + 9, y + 1, INK, scale);
                cx += 9 + Math.round(font.width(s) * scale) + 3;
                any = true;
            }
        }
    }

    /** Ein Stempel schräg über dem Steckbrief („Vergeben“, „Erledigt“): rote Schrift im roten Rahmen. */
    static void stamp(GuiGraphicsExtractor g, Font font, Component text, int cx, int cy, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate((float) Math.toRadians(-16.0));
        g.pose().scale(scale, scale);
        int w = font.width(text);
        int tint = color & 0x00FFFFFF | 0xD0000000;
        g.fill(-w / 2 - 4, -7, w / 2 + 4, -6, tint);
        g.fill(-w / 2 - 4, 7, w / 2 + 4, 8, tint);
        g.fill(-w / 2 - 4, -6, -w / 2 - 3, 7, tint);
        g.fill(w / 2 + 3, -6, w / 2 + 4, 7, tint);
        g.text(font, text, -w / 2, -4, tint, false);
        g.pose().popMatrix();
    }
}
