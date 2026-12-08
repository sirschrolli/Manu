package io.github.sirschrolli.kingdomsatwar.client.bounty;

import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Wanted;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Ein Steckbrief, groß in der Hand (seit 2.3.2): „Gesucht“, das Bild des Hauptmanns, sein Name, das Kopfgeld (und die Beute einer
 * Karawane), wo sein Lager von hier aus liegt und wie es um die Jagd steht – und ist sie vorbei, ein Stempel quer darüber.
 */
public class WantedPosterScreen extends Screen {
    private static final int W = 176;
    private static final int H = 232;

    private final Wanted wanted;
    private final int state;
    private int left;
    private int top;

    public WantedPosterScreen(Wanted wanted, int state) {
        super(Component.translatable("gui.kingdomsatwar.wanted.title"));
        this.wanted = wanted;
        this.state = wanted.done() ? Gang.CLOSED : state;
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
        g.blit(RenderPipelines.GUI_TEXTURED, WantedArt.TEXTURE, this.left, this.top, 0.0f, 208.0f, W + 2, H + 2, 512, 512);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int cx = this.left + W / 2;
        int y = this.top;
        WantedArt.centered(g, this.font, this.title, cx, y + 12, WantedArt.RED, 2.2f);
        WantedArt.portrait(g, this.wanted.face(), cx - 32, y + 38, 64);
        WantedArt.fitted(g, this.font, this.wanted.name(), cx, y + 110, WantedArt.INK, 1.15f, W - 24);
        WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.alive"), cx, y + 124, WantedArt.MUTED, 0.7f);
        WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.reward"), cx, y + 138, WantedArt.BROWN, 0.85f);
        int width = WantedArt.coinsWidth(this.font, this.wanted.reward(), 0.85f);
        WantedArt.coins(g, this.font, cx - width / 2, y + 149, this.wanted.reward(), 0.85f);
        int line = y + 162;
        if (this.wanted.loot() > 0) {
            WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.loot"), cx, line, WantedArt.BROWN, 0.7f);
            int lw = WantedArt.coinsWidth(this.font, this.wanted.loot(), 0.75f);
            WantedArt.coins(g, this.font, cx - lw / 2, line + 9, this.wanted.loot(), 0.75f);
            line += 21;
        }
        BlockPos camp = this.wanted.camp();
        if (this.minecraft.player != null) {
            Component where = Component.translatable("gui.kingdomsatwar.wanted.camp", Bounties.direction(this.minecraft.player.blockPosition(), camp));
            WantedArt.fitted(g, this.font, where, cx, line + 2, WantedArt.BROWN, 0.75f, W - 20);
        }
        WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.coords", camp.getX(), camp.getZ()), cx, line + 12,
                WantedArt.MUTED, 0.7f);
        String key = switch (this.state) {
            case Gang.WAITING -> "gui.kingdomsatwar.wanted.state.waiting";
            case Gang.CAMPED -> "gui.kingdomsatwar.wanted.state.camped";
            case Gang.BROKEN -> "gui.kingdomsatwar.wanted.state.broken";
            case Gang.CLOSED -> "gui.kingdomsatwar.wanted.state.closed";
            case Gang.CAPTURED -> "gui.kingdomsatwar.wanted.state.captured";
            default -> "gui.kingdomsatwar.wanted.state.unknown";
        };
        WantedArt.fitted(g, this.font, Component.translatable(key), cx, y + H - 18, this.state == Gang.CLOSED ? WantedArt.GREEN : WantedArt.RED, 0.75f,
                W - 20);
        if (this.state == Gang.CLOSED) {
            WantedArt.stamp(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.stamp.closed"), cx, y + 78, WantedArt.GREEN, 2.0f);
        } else if (this.state == Gang.BROKEN) {
            WantedArt.stamp(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.stamp.broken"), cx, y + 78, WantedArt.RED, 2.0f);
        } else if (this.state == Gang.CAPTURED) {
            WantedArt.stamp(g, this.font, Component.translatable("gui.kingdomsatwar.wanted.stamp.captured"), cx, y + 78, WantedArt.RED, 2.0f);
        }
    }
}
