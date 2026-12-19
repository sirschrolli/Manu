package io.github.sirschrolli.kingdomsatwar.client.riddle;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.riddle.Landmark;
import io.github.sirschrolli.kingdomsatwar.riddle.RiddleHunt;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Eine Rätselkarte, groß in der Hand (seit 2.6.0): ein vergilbtes Blatt mit Windrose und Siegel. Die Windrose nennt die vier
 * Himmelsgegenden so, wie die Verse sie nennen (Mitternacht, Morgen, Mittag, Abend). Darunter die Hinweise der Reihe nach: die gelösten
 * nur noch als abgehakte Zeile, der aktuelle Vers in kräftiger Tinte, die übrigen noch verblasst. Unten steht, wo die Karte entrollt
 * wurde; ist der Schatz gehoben, prangt ein Stempel quer über dem Blatt.
 */
public class RiddleScreen extends Screen {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/gui/riddle_map.png");
    static final int W = 240;
    static final int H = 212;
    /** Die Windrose auf dem Blatt: ihre Mitte und die Länge der großen Strahlen (so ist sie gezeichnet, siehe riddle_textures.py). */
    static final int ROSE_X = 40;
    static final int ROSE_Y = 40;
    static final int ROSE_R = 17;
    /** Die Spalte der Ziffern und die der Verse. */
    static final int NUMERAL_X = 24;
    static final int TEXT_LEFT = 34;
    static final int TEXT_WIDTH = W - TEXT_LEFT - 20;
    static final int VERSE_TOP = 74;
    /** Bis hierhin dürfen die Verse reichen (darunter stehen der Hinweis und der Ort). */
    static final int VERSE_BOTTOM = H - 40;
    static final int INK = 0xFF2E2014;
    static final int BROWN = 0xFF5C4128;
    static final int MUTED = 0xFF8C7656;
    static final int RED = 0xFF8E1B12;
    static final int GREEN = 0xFF2F6B2A;
    private static final String[] NUMERALS = {"I", "II", "III", "IV", "V"};

    private final RiddleHunt hunt;
    private final int found;
    private int left;
    private int top;

    public RiddleScreen(RiddleHunt hunt, int found) {
        super(Component.translatable("riddle.kingdomsatwar.title"));
        this.hunt = hunt;
        this.found = found;
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.left, this.top, 0.0f, 0.0f, W, H, 256, 256);
    }

    /** Der Name eines Ziels in den Texten ("cairn", …, "treasure"). */
    static String markId(RiddleHunt.Clue clue) {
        return clue.treasure() ? "treasure" : Landmark.of(clue.mark()).id();
    }

    /** Der Vers eines Hinweises: wohin und wie weit, dann was dort steht. */
    public static Component verse(RiddleHunt hunt, int index) {
        RiddleHunt.Clue clue = hunt.clues().get(index);
        Component direction = Component.translatable("riddle.kingdomsatwar.dir." + Math.floorMod(clue.direction(), 8));
        Component way = index == 0
                ? Component.translatable("riddle.kingdomsatwar.way.first", clue.steps(), direction)
                : Component.translatable("riddle.kingdomsatwar.way.next",
                        Component.translatable("riddle.kingdomsatwar.from." + markId(hunt.clues().get(index - 1))), clue.steps(), direction);
        return Component.empty().append(way).append(" ")
                .append(Component.translatable("riddle.kingdomsatwar.verse." + markId(clue) + "." + Math.floorMod(clue.verse(), Landmark.VERSES)));
    }

    /** Die abgehakte Zeile eines gelösten Hinweises: „✔ Der Steinmann – gefunden“ (der eben gelöste hervorgehoben). */
    static Component solvedLine(RiddleHunt.Clue clue, boolean now) {
        Component name = Component.translatable("riddle.kingdomsatwar.name." + markId(clue));
        return Component.literal("✔ ").withColor(GREEN)
                .append(Component.translatable(now ? "riddle.kingdomsatwar.found_now" : "riddle.kingdomsatwar.found", name)
                        .withColor(now ? GREEN : MUTED));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int x = this.left;
        int y = this.top;
        // die Windrose oben links: oben und unten waagrecht beschriftet, die Seiten längs (wie auf alten Karten)
        float label = 0.6f;
        centered(g, Component.translatable("riddle.kingdomsatwar.compass.north"), x + ROSE_X, y + ROSE_Y - ROSE_R - 7, BROWN, label);
        centered(g, Component.translatable("riddle.kingdomsatwar.compass.south"), x + ROSE_X, y + ROSE_Y + ROSE_R + 3, BROWN, label);
        sideways(g, Component.translatable("riddle.kingdomsatwar.compass.west"), x + ROSE_X - ROSE_R - 5, y + ROSE_Y, -90.0f, BROWN, label);
        sideways(g, Component.translatable("riddle.kingdomsatwar.compass.east"), x + ROSE_X + ROSE_R + 5, y + ROSE_Y, 90.0f, BROWN, label);
        // die Überschrift zwischen Windrose und Siegel
        centered(g, this.title, x + 138, y + 15, RED, 1.6f);
        g.fill(x + 80, y + 33, x + 198, y + 34, 0x705C4128);

        // die Hinweise: gelöste abgehakt, der aktuelle als Vers, die übrigen verblasst
        List<RiddleHunt.Clue> clues = this.hunt.clues();
        int current = this.hunt.found();
        List<FormattedCharSequence> lines = current < clues.size() ? this.font.split(verse(this.hunt, current), TEXT_WIDTH) : List.of();
        // passt der Vers nicht ganz aufs Blatt, wird die Schrift etwas kleiner
        int rest = clues.size() - 1;
        float scale = VERSE_TOP + rest * 15 + lines.size() * 10 <= VERSE_BOTTOM ? 1.0f : 0.8f;
        if (scale < 1.0f) {
            lines = this.font.split(verse(this.hunt, current), Math.round(TEXT_WIDTH / scale));
        }
        int lineHeight = Math.round(10 * scale);
        int line = y + VERSE_TOP;
        for (int i = 0; i < clues.size(); i++) {
            boolean solved = i < current;
            int numeralColor = solved ? MUTED : i == current ? RED : MUTED;
            centered(g, Component.literal(NUMERALS[Math.min(i, NUMERALS.length - 1)]), x + NUMERAL_X, line + 1, numeralColor, 0.9f);
            if (solved) {
                text(g, solvedLine(clues.get(i), i == this.found), x + TEXT_LEFT, line, MUTED, 1.0f);
                line += 15;
            } else if (i == current) {
                for (FormattedCharSequence l : lines) {
                    g.pose().pushMatrix();
                    g.pose().translate(x + TEXT_LEFT, line);
                    g.pose().scale(scale, scale);
                    g.text(this.font, l, 0, 0, INK, false);
                    g.pose().popMatrix();
                    line += lineHeight;
                }
                line += 6;
            } else {
                text(g, Component.translatable("riddle.kingdomsatwar.hidden"), x + TEXT_LEFT, line, MUTED, 0.8f);
                line += 15;
            }
        }
        if (this.hunt.solved()) {
            stamp(g, Component.translatable("riddle.kingdomsatwar.solved"), x + W / 2 + 18, y + 146, RED, 2.0f);
        } else {
            text(g, Component.translatable("riddle.kingdomsatwar.hint"), x + TEXT_LEFT, y + H - 33, BROWN, 0.7f);
        }
        text(g, Component.translatable("riddle.kingdomsatwar.start", this.hunt.start().getX(), this.hunt.start().getZ()), x + TEXT_LEFT,
                y + H - 22, MUTED, 0.6f);
    }

    private void centered(GuiGraphicsExtractor g, Component text, int cx, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        g.text(this.font, text, -this.font.width(text) / 2, 0, color, false);
        g.pose().popMatrix();
    }

    /** Eine Beschriftung längs, um ihre Mitte gedreht ({@code degrees}: −90 liest sich von unten nach oben, 90 von oben nach unten). */
    private void sideways(GuiGraphicsExtractor g, Component text, int cx, int cy, float degrees, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate((float) Math.toRadians(degrees));
        g.pose().scale(scale, scale);
        g.text(this.font, text, -this.font.width(text) / 2, -4, color, false);
        g.pose().popMatrix();
    }

    private void text(GuiGraphicsExtractor g, Component text, int x, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(this.font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Ein Stempel schräg über der Karte: rote Schrift im roten Rahmen. */
    private void stamp(GuiGraphicsExtractor g, Component text, int cx, int cy, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate((float) Math.toRadians(-12.0));
        g.pose().scale(scale, scale);
        int w = this.font.width(text);
        int tint = color & 0x00FFFFFF | 0xC8000000;
        g.fill(-w / 2 - 4, -7, w / 2 + 4, -6, tint);
        g.fill(-w / 2 - 4, 7, w / 2 + 4, 8, tint);
        g.fill(-w / 2 - 4, -6, -w / 2 - 3, 7, tint);
        g.fill(w / 2 + 3, -6, w / 2 + 4, 7, tint);
        g.text(this.font, text, -w / 2, -3, tint, false);
        g.pose().popMatrix();
    }
}
