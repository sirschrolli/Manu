package io.github.sirschrolli.kingdomsatwar.client.gardens;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.gardens.Bloom;
import io.github.sirschrolli.kingdomsatwar.network.HerbariumPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/**
 * Das Herbarium der Gärtnerin (seit 2.0): ein aufgeschlagenes Album mit zwanzig Plätzen. Was in den Gärten blüht, klebt gepresst auf einer Karte, mit dem Namen dessen, der es gebracht hat;
 * was fehlt, ist nur ein Schatten – und daneben steht, wo es wächst.
 */
public class HerbariumScreen extends Screen {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/gui/herbarium.png");
    private static final int W = 344;
    private static final int H = 214;
    private static final int[] PAGE = {15, 181};
    private static final int TOP = 31;
    private static final int COLUMN = 76;
    private static final int ROW = 35;
    private static final int ROWS = 5;
    /** So breit ist der Platz neben einer Karte. */
    private static final float ROOM = 42.0f;
    private static final int INK = 0xFF2E2014;
    private static final int MUTED = 0xFF7D6650;
    private static final int GREEN = 0xFF2F5E33;

    private final List<String> givers;
    private final int count;
    private int left;
    private int top;

    public HerbariumScreen(HerbariumPayload payload) {
        super(Component.translatable("gardens.kingdomsatwar.herbarium"));
        this.givers = payload.givers();
        this.count = (int) this.givers.stream().filter(g -> !g.isEmpty()).count();
    }

    static void open(HerbariumPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new HerbariumScreen(payload));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9f));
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

    /** Das Bild, mit dem die Blume in der Welt gezeichnet wird. */
    private static Identifier art(Bloom bloom) {
        return switch (bloom) {
            case BLUE_ORCHID, CACTUS_FLOWER, TORCHFLOWER, WITHER_ROSE -> Identifier.withDefaultNamespace("textures/block/" + bloom.getSerializedName() + ".png");
            case SUNFLOWER -> Identifier.withDefaultNamespace("textures/block/sunflower_front.png");
            case EYEBLOSSOM -> Identifier.withDefaultNamespace("textures/block/open_eyeblossom.png");
            case STARLACE -> KingdomsAtWar.id("textures/block/starlace_top.png");
            default -> KingdomsAtWar.id("textures/block/" + bloom.getSerializedName() + ".png");
        };
    }

    /** Ein Stück aus der Zeichnung (dort doppelt so groß). */
    private static void piece(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, u, v, w, h, w * 2, h * 2, 1024, 512);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        piece(g, this.left, this.top, 0, 0, W, H);
    }

    private void write(GuiGraphicsExtractor g, FormattedCharSequence line, float x, float y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(this.font, line, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private void fitted(GuiGraphicsExtractor g, String text, float x, float y, int color, float scale) {
        int wide = this.font.width(text);
        float fit = wide * scale > ROOM ? ROOM / wide : scale;
        this.write(g, Component.literal(text).getVisualOrderText(), x, y + (scale - fit) * 4.0f, color, fit);
    }

    private void centered(GuiGraphicsExtractor g, Component text, float x, float y, int color, float scale) {
        this.write(g, text.getVisualOrderText(), x - this.font.width(text) * scale / 2.0f, y, color, scale);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        this.centered(g, this.title, this.left + 91, this.top + 12, INK, 1.15f);
        this.centered(g, Component.translatable("gardens.kingdomsatwar.herbarium.by"), this.left + 91, this.top + 23, MUTED, 0.6f);
        // rechts oben: für jede gefundene Art ein grünes Blatt
        for (int i = 0; i < Bloom.ALL.size(); i++) {
            piece(g, this.left + 184 + i * 7 + i / 5 * 2, this.top + 11 + i % 2, i < this.count ? 784 : 764, 96, 8, 8);
        }
        this.centered(g, Component.translatable("gardens.kingdomsatwar.herbarium.count", this.count, Bloom.ALL.size()), this.left + 255, this.top + 22, this.count == Bloom.ALL.size() ? GREEN : MUTED, 0.65f);
        Bloom over = null;
        for (Bloom bloom : Bloom.ALL) {
            int i = bloom.ordinal();
            int x = this.left + PAGE[i / (ROWS * 2)] + i % 2 * COLUMN;
            int y = this.top + TOP + i / 2 % ROWS * ROW;
            this.card(g, bloom, i < this.givers.size() ? this.givers.get(i) : "", x, y);
            if (mouseX >= x && mouseX < x + COLUMN - 2 && mouseY >= y && mouseY < y + ROW - 2) {
                over = bloom;
            }
        }
        if (this.count == Bloom.ALL.size()) {
            piece(g, this.left + W / 2 - 14, this.top - 6, 700, 140, 28, 28);
        }
        if (over != null) {
            this.about(g, over, mouseX, mouseY);
        }
    }

    private void card(GuiGraphicsExtractor g, Bloom bloom, String giver, int x, int y) {
        int number = bloom.ordinal();
        boolean here = !giver.isEmpty();
        if (here) {
            piece(g, x, y, 700 + 64 * (number * 5 % 4), 0, 30, 31);
        } else {
            piece(g, x, y, 700, 68, 30, 31);
        }
        // gepresst: ein wenig verblichen; was fehlt, ist nur ein Schatten
        int tint = here ? 0xFFF2E4CC : 0x42352414;
        g.blit(RenderPipelines.GUI_TEXTURED, art(bloom), x + 4, y + 4, 0.0f, 0.0f, 22, 22, 16, 16, 16, 16, tint);
        if (here) {
            piece(g, x + 6, y + 18, 764 + 40 * (number * 3 % 4), 68, 18, 10);
        }
        float tx = x + 33;
        float ty = y + 3;
        if (here) {
            // (jedes Wort bekommt notfalls eine kleinere Schrift, aber nie einen Bruch in der Mitte)
            for (String word : bloom.block().getName().getString().split(" ", 2)) {
                this.fitted(g, word, tx, ty, INK, 0.68f);
                ty += 7;
            }
            ty += 2;
            Component from = Component.translatable("gardens.kingdomsatwar.herbarium.from", giver);
            if (this.font.width(from) * 0.55f <= ROOM) {
                this.write(g, from.getVisualOrderText(), tx, ty, GREEN, 0.55f);
            } else {
                this.write(g, Component.translatable("gardens.kingdomsatwar.herbarium.from", "").getVisualOrderText(), tx, ty, GREEN, 0.55f);
                this.fitted(g, giver, tx, ty + 6, GREEN, 0.55f);
            }
        } else {
            List<FormattedCharSequence> lines = this.font.split(Component.translatable(bloom.hintKey()), 76);
            int shown = Math.min(5, lines.size());
            ty = y + 15 - shown * 2.9f;
            for (FormattedCharSequence line : lines.subList(0, shown)) {
                this.write(g, line, tx, ty, MUTED, 0.55f);
                ty += 5.8f;
            }
        }
    }

    private void about(GuiGraphicsExtractor g, Bloom bloom, int mouseX, int mouseY) {
        String giver = bloom.ordinal() < this.givers.size() ? this.givers.get(bloom.ordinal()) : "";
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(bloom.block().getName().withStyle(giver.isEmpty() ? ChatFormatting.GRAY : ChatFormatting.GREEN).getVisualOrderText());
        lines.addAll(this.font.split(Component.translatable("gardens.kingdomsatwar.about." + bloom.getSerializedName()), 190));
        lines.addAll(this.font.split(Component.translatable(bloom.hintKey()).withStyle(ChatFormatting.GRAY), 190));
        g.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
    }
}
