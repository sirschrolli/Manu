package io.github.sirschrolli.kingdomsatwar.client.bounty;

import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.network.TakeWantedPayload;
import io.github.sirschrolli.kingdomsatwar.network.WantedBoardPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Die Steckbrieftafel (seit 2.3.2): drei Steckbriefe auf Brettern – je das Bild des Hauptmanns, sein Name, das Kopfgeld und wo sein
 * Lager liegt; darunter „Nehmen“, oder ein Stempel, wenn der Steckbrief schon vergeben ist (und wie es um die Jagd steht).
 */
public class WantedBoardScreen extends Screen {
    private static final int W = 344;
    private static final int H = 200;
    private static final int POSTER_W = 100;
    private static final int POSTER_H = 140;
    private static final int[] POSTER_X = {13, 122, 231};
    private static final int POSTER_Y = 24;

    private WantedBoardPayload payload;
    private final List<Button> buttons = new ArrayList<>();
    private int left;
    private int top;

    public WantedBoardScreen(WantedBoardPayload payload) {
        super(Component.translatable("gui.kingdomsatwar.wanted_board.title"));
        this.payload = payload;
    }

    /** Die Tafel öffnen – oder, wenn sie schon offen ist, auffrischen. */
    static void show(WantedBoardPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof WantedBoardScreen screen && screen.payload.board().equals(payload.board())) {
            screen.payload = payload;
            screen.rebuildWidgets();
        } else {
            minecraft.gui.setScreen(new WantedBoardScreen(payload));
        }
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        this.buttons.clear();
        List<WantedBoardPayload.Poster> posters = this.payload.posters();
        for (int i = 0; i < posters.size() && i < POSTER_X.length; i++) {
            int index = i;
            if (posters.get(i).state() < 0) {
                Button button = this.addRenderableWidget(Button.builder(Component.translatable("gui.kingdomsatwar.wanted_board.take"),
                        b -> ClientPacketDistributor.sendToServer(new TakeWantedPayload(this.payload.board(), index)))
                        .bounds(this.left + POSTER_X[i] + 15, this.top + POSTER_Y + POSTER_H + 6, POSTER_W - 30, 20).build());
                this.buttons.add(button);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, WantedArt.TEXTURE, this.left, this.top, 0.0f, 0.0f, W, H, 512, 512);
        for (int i = 0; i < this.payload.posters().size() && i < POSTER_X.length; i++) {
            g.blit(RenderPipelines.GUI_TEXTURED, WantedArt.TEXTURE, this.left + POSTER_X[i], this.top + POSTER_Y, 352.0f, 0.0f, POSTER_W + 2,
                    POSTER_H + 2, 512, 512);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        WantedArt.centered(g, this.font, this.title, this.left + W / 2, this.top + 6, WantedArt.INK, 1.0f);
        List<WantedBoardPayload.Poster> posters = this.payload.posters();
        if (posters.isEmpty()) {
            WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.wanted_board.none"), this.left + W / 2, this.top + H / 2 - 4,
                    0xFFF4E6C4, 1.0f);
            return;
        }
        for (int i = 0; i < posters.size() && i < POSTER_X.length; i++) {
            this.poster(g, posters.get(i), this.left + POSTER_X[i], this.top + POSTER_Y);
        }
    }

    private void poster(GuiGraphicsExtractor g, WantedBoardPayload.Poster poster, int x, int y) {
        int cx = x + POSTER_W / 2;
        WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.title"), cx, y + 9, WantedArt.RED, 1.25f);
        WantedArt.portrait(g, poster.face(), cx - 20, y + 24, 40);
        WantedArt.fitted(g, this.font, Gang.name(poster.first(), poster.epithet()), cx, y + 70, WantedArt.INK, 0.8f, POSTER_W - 10);
        WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.reward"), cx, y + 84, WantedArt.MUTED, 0.75f);
        int width = WantedArt.coinsWidth(this.font, poster.reward(), 0.75f);
        WantedArt.coins(g, this.font, cx - width / 2, y + 94, poster.reward(), 0.75f);
        WantedArt.fitted(g, this.font, io.github.sirschrolli.kingdomsatwar.bounty.Bounties.direction(net.minecraft.core.BlockPos.ZERO,
                new net.minecraft.core.BlockPos(poster.dx(), 0, poster.dz())), cx, y + 110, WantedArt.BROWN, 0.7f, POSTER_W - 12);
        WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.alive"), cx, y + 124, WantedArt.MUTED, 0.6f);
        if (poster.state() >= 0) {
            String key = switch (poster.state()) {
                case Gang.BROKEN -> "gui.kingdomsatwar.wanted.stamp.broken";
                case Gang.CAPTURED -> "gui.kingdomsatwar.wanted.stamp.captured";
                case Gang.CLOSED -> "gui.kingdomsatwar.wanted.stamp.closed";
                default -> "gui.kingdomsatwar.wanted.stamp.taken";
            };
            int color = poster.state() == Gang.CLOSED ? WantedArt.GREEN : WantedArt.RED;
            WantedArt.stamp(g, this.font, Component.translatable(key), cx, y + 52, color, 1.3f);
            WantedArt.centered(g, this.font, Component.translatable(key + ".hint"), cx, y + POSTER_H + 12, 0xFFF4E6C4, 0.75f);
        }
    }
}
