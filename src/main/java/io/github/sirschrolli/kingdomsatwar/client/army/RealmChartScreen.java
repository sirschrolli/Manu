package io.github.sirschrolli.kingdomsatwar.client.army;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.trade.MapTableTexture;
import io.github.sirschrolli.kingdomsatwar.network.RealmChartPayload;
import io.github.sirschrolli.kingdomsatwar.trade.TerrainMap;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.feud.RealmChart;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Die Karte der Reiche (Teil 10): links das Land auf Pergament, jedes Reich in seiner Farbe, Vasallen gestreift in den Farben ihres Herrn, dazu Burgen, Siedlungen und Schlachtfelder; rechts die
 * laufenden Kriege und, worüber die Maus gerade steht.
 */
public class RealmChartScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int SIZE = TerrainMap.SIZE;
    private static final int MAP_X = 12;
    private static final int MAP_Y = 35;
    private static final int INFO_X = MAP_X + SIZE + 8;
    private static final int INFO_W = WIDTH - INFO_X - 12;
    private static final int INK = 0x3E2C1A;
    private static int counter;

    private final RealmChartPayload view;
    private final Realm[] realms;
    private final Realm[] lords;
    private @Nullable Identifier texture;
    private long openedAt;
    private int left;
    private int top;

    public RealmChartScreen(RealmChartPayload view) {
        super(Component.translatable("gui.kingdomsatwar.chart.title"));
        this.view = view;
        this.realms = new Realm[view.seats().size()];
        this.lords = new Realm[view.seats().size()];
        for (int i = 0; i < this.realms.length; i++) {
            RealmChartPayload.Seat seat = view.seats().get(i);
            this.realms[i] = Realm.byId(seat.realm());
            this.lords[i] = seat.lord().isEmpty() ? this.realms[i] : Realm.byId(seat.lord());
        }
    }

    public static void open(RealmChartPayload view) {
        Minecraft.getInstance().gui.setScreen(new RealmChartScreen(view));
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        if (this.texture == null && this.view.terrain().length == SIZE * SIZE && this.view.owners().length == RealmChart.CELLS * RealmChart.CELLS) {
            NativeImage image = this.draw();
            this.texture = KingdomsAtWar.id("dynamic/realm_chart_" + counter++);
            this.minecraft.getTextureManager().register(this.texture, new DynamicTexture(() -> "kingdomsatwar realm chart", image));
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (this.texture != null) {
            this.minecraft.getTextureManager().release(this.texture);
            this.texture = null;
        }
    }

    // =====================================================================================
    // Das Bild
    // =====================================================================================

    /** Welches Reich an diesem Pixel sitzt (Nummer; −1: keins). Die Ränder der Felder sind leicht verwackelt, wie von Hand gezogen. */
    private int owner(int px, int py) {
        double wx = px + 1.4 * Math.sin(py * 0.9 + px * 0.15) + 0.8 * Math.sin(py * 0.37);
        double wy = py + 1.4 * Math.sin(px * 0.8 + py * 0.12) + 0.8 * Math.cos(px * 0.41);
        int cx = Math.clamp((int) Math.floor(wx / 2.0), 0, RealmChart.CELLS - 1);
        int cy = Math.clamp((int) Math.floor(wy / 2.0), 0, RealmChart.CELLS - 1);
        int index = this.view.owners()[cy * RealmChart.CELLS + cx] & 0xFF;
        return index < this.realms.length ? index : -1;
    }

    private NativeImage draw() {
        NativeImage image = MapTableTexture.draw(this.view.center(), this.view.terrain());
        int[] owners = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                owners[y * SIZE + x] = this.owner(x, y);
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int mine = owners[y * SIZE + x];
                int ground = image.getPixel(x, y) & 0xFFFFFF;
                boolean sea = TerrainMap.water(this.view.terrain()[y * SIZE + x] & 31);
                if (mine < 0) {
                    continue;
                }
                boolean known = this.view.seats().get(mine).known();
                int rgb;
                if (!known) {
                    // unbekanntes Land: blass, mit ein paar Strichen
                    rgb = mix(ground, 0xD9CBA4, 0.55f);
                    if ((x + y * 3) % 11 == 0 && !sea) {
                        rgb = mix(rgb, INK, 0.10f);
                    }
                } else {
                    boolean vassal = !this.lords[mine].equals(this.realms[mine]);
                    int color = vassal && (x + y) % 6 < 2 ? this.realms[mine].color() : this.lords[mine].color();
                    rgb = mix(ground, color & 0xFFFFFF, sea ? 0.10f : 0.40f);
                }
                // die Grenze: innen ein kräftiger Saum in der Farbe des Herrn, außen Tinte
                int edge = 9;
                boolean soft = false;
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                    int nx = x + d[0];
                    int ny = y + d[1];
                    if (nx < 0 || ny < 0 || nx >= SIZE || ny >= SIZE) {
                        continue;
                    }
                    int other = owners[ny * SIZE + nx];
                    if (other != mine && other >= 0) {
                        int far = Math.abs(d[0]) + Math.abs(d[1]);
                        if (far < edge) {
                            edge = far;
                            soft = this.lords[other].equals(this.lords[mine]);
                        }
                    }
                }
                if (!sea && edge == 1) {
                    rgb = soft ? (x + y) % 3 == 0 ? mix(rgb, INK, 0.55f) : rgb : mix(rgb, INK, 0.72f);
                } else if (!sea && edge == 2 && known && !soft) {
                    rgb = mix(rgb, this.lords[mine].color() & 0xFFFFFF, 0.45f);
                }
                image.setPixel(x, y, 0xFF000000 | rgb);
            }
        }
        return image;
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    // =====================================================================================
    // Das Fenster
    // =====================================================================================

    private int mapX(double worldX) {
        return (int) Math.round((worldX - this.view.center().getX()) / TerrainMap.STEP + SIZE / 2.0);
    }

    private int mapY(double worldZ) {
        return (int) Math.round((worldZ - this.view.center().getZ()) / TerrainMap.STEP + SIZE / 2.0);
    }

    private static boolean on(int px, int py) {
        return px >= 4 && py >= 4 && px < SIZE - 4 && py < SIZE - 4;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.minecraft.options.keyInventory.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    /** Ein Klick auf eine eigene, eroberte Burg öffnet das Burgfenster. */
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubled) {
        int x = (int) event.x() - this.left - MAP_X;
        int y = (int) event.y() - this.top - MAP_Y;
        if (x >= 0 && y >= 0 && x < SIZE && y < SIZE) {
            int over = this.owner(x, y);
            if (over >= 0 && this.view.seats().get(over).standing() == 4) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                        new io.github.sirschrolli.kingdomsatwar.network.HoldingOrderPayload(this.realms[over].id(), io.github.sirschrolli.kingdomsatwar.war.holding.Holdings.VIEW, 0));
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        ArmyWidgets.window(g, this.left, this.top);
        UiMotion.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            super.extractRenderState(g, mouseX, mouseY, a);
            ArmyWidgets.header(g, this.font, this.left, this.top, new ItemStack(Items.FILLED_MAP), this.title.copy().withStyle(ChatFormatting.BOLD),
                    Component.translatable("gui.kingdomsatwar.chart.wars", this.view.fights().size()), null, true);
            int x0 = this.left + MAP_X;
            int y0 = this.top + MAP_Y;
            g.fill(x0 - 2, y0 - 2, x0 + SIZE + 2, y0 + SIZE + 2, 0xFF4A3420);
            g.fill(x0 - 1, y0 - 1, x0 + SIZE + 1, y0 + SIZE + 1, 0xFFB08A50);
            if (this.texture != null) {
                g.blit(RenderPipelines.GUI_TEXTURED, this.texture, x0, y0, 0.0f, 0.0f, SIZE, SIZE, SIZE, SIZE);
            }
            int hover = mouseX >= x0 && mouseY >= y0 && mouseX < x0 + SIZE && mouseY < y0 + SIZE ? this.owner(mouseX - x0, mouseY - y0) : -1;
            RealmChartPayload.Fight near = this.marks(g, x0, y0, mouseX, mouseY);
            this.wars(g, this.left + INFO_X, this.top + MAP_Y);
            this.about(g, this.left + INFO_X, this.top + 134, hover, near);
        } finally {
            UiMotion.end(g);
        }
    }

    /** Burgen, Siedlungen, Schlachtfelder und der Spieler selbst. Gibt die Schlacht unter der Maus zurück. */
    private RealmChartPayload.@Nullable Fight marks(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        for (int i = 0; i < this.realms.length; i++) {
            RealmChartPayload.Seat seat = this.view.seats().get(i);
            int px = this.mapX(seat.x());
            int py = this.mapY(seat.z());
            if (seat.x() == Integer.MIN_VALUE || !on(px, py)) {
                continue;
            }
            if (seat.known()) {
                Parchment.item(g, CaptainsScreen.banner(this.lords[i]), x0 + px - 5, y0 + py - 7, 0.66f);
            } else {
                g.text(this.font, "?", x0 + px - 2, y0 + py - 4, 0xA04E3B27, false);
            }
        }
        for (RealmChartPayload.Home home : this.view.homes()) {
            int px = this.mapX(home.x());
            int py = this.mapY(home.z());
            if (on(px, py)) {
                house(g, x0 + px, y0 + py, home.own() ? 0xFF2F5FD0 : 0xFF6E7F93);
            }
        }
        RealmChartPayload.Fight over = null;
        for (RealmChartPayload.Fight fight : this.view.fights()) {
            int px = this.mapX(fight.x());
            int py = this.mapY(fight.z());
            if (!on(px, py)) {
                continue;
            }
            // gekreuzte Klingen auf rotem Grund; steht die Schlacht bevor, pocht der Kreis
            boolean soon = fight.stage() == 1 || fight.stage() == 2;
            int r = soon ? 6 + (int) Math.round(1.2 * Math.sin(Util.getMillis() / 260.0)) : 6;
            disc(g, x0 + px, y0 + py, r + 1, 0xFF2E1D12);
            disc(g, x0 + px, y0 + py, r, fight.stage() == 3 ? 0xFF8A6A50 : 0xFFB02A22);
            swords(g, x0 + px, y0 + py);
            if (Math.abs(mouseX - x0 - px) <= 7 && Math.abs(mouseY - y0 - py) <= 7) {
                over = fight;
            }
        }
        if (this.minecraft.player != null && this.minecraft.player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            int px = this.mapX(this.minecraft.player.getX());
            int py = this.mapY(this.minecraft.player.getZ());
            if (on(px, py) && Util.getMillis() / 400L % 3L != 0L) {
                disc(g, x0 + px, y0 + py, 3, 0xFF1C140C);
                disc(g, x0 + px, y0 + py, 2, 0xFFFFFFFF);
            }
        }
        return over;
    }

    private static void disc(GuiGraphicsExtractor g, int x, int y, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.round(Math.sqrt(r * r + r * 0.8 - dy * dy));
            g.fill(x - half, y + dy, x + half + 1, y + dy + 1, color);
        }
    }

    private static void swords(GuiGraphicsExtractor g, int x, int y) {
        for (int i = -3; i <= 3; i++) {
            int blade = i == 3 ? 0xFF6B4A2B : 0xFFF4F0E4;
            g.fill(x + i, y + i, x + i + 1, y + i + 1, blade);
            g.fill(x - i, y + i, x - i + 1, y + i + 1, blade);
        }
        g.fill(x + 1, y + 3, x + 2, y + 4, 0xFFD8B24A);
        g.fill(x + 3, y + 1, x + 4, y + 2, 0xFFD8B24A);
        g.fill(x - 1, y + 3, x, y + 4, 0xFFD8B24A);
        g.fill(x - 3, y + 1, x - 2, y + 2, 0xFFD8B24A);
    }

    private static void house(GuiGraphicsExtractor g, int x, int y, int roof) {
        g.fill(x - 4, y - 1, x + 5, y + 5, 0xFF2E1D12);
        g.fill(x - 3, y, x + 4, y + 4, 0xFFF0E2BE);
        g.fill(x, y + 1, x + 1, y + 4, 0xFF6B4A2B);
        for (int i = 0; i < 5; i++) {
            g.fill(x - i - 1, y - 5 + i, x + i + 2, y - 4 + i, 0xFF2E1D12);
            if (i > 0) {
                g.fill(x - i, y - 5 + i, x + i + 1, y - 4 + i, roof);
            }
        }
    }

    /** Die laufenden Kriege: Banner gegen Banner, die Siege und was gerade geschieht. */
    private void wars(GuiGraphicsExtractor g, int x, int y) {
        g.text(this.font, Component.translatable("gui.kingdomsatwar.chart.list").withStyle(ChatFormatting.BOLD), x, y, ArmyWidgets.LABEL, false);
        List<RealmChartPayload.Fight> fights = this.view.fights();
        if (fights.isEmpty()) {
            int line = y + 13;
            for (FormattedCharSequence text : this.font.split(Component.translatable("gui.kingdomsatwar.chart.peace").withStyle(ChatFormatting.ITALIC), INFO_W)) {
                g.text(this.font, text, x, line, ArmyWidgets.MUTED, false);
                line += 10;
            }
            return;
        }
        for (int i = 0; i < Math.min(3, fights.size()); i++) {
            RealmChartPayload.Fight fight = fights.get(i);
            int row = y + 12 + i * 28;
            Parchment.card(g, x, row, INFO_W, 26, false, false);
            Parchment.item(g, CaptainsScreen.banner(Realm.byId(fight.a())), x + 2, row + 5, 1.0f);
            Parchment.item(g, CaptainsScreen.banner(Realm.byId(fight.b())), x + INFO_W - 18, row + 5, 1.0f);
            Component score = Component.literal(fight.winsA() + " : " + fight.winsB()).withStyle(ChatFormatting.BOLD);
            g.text(this.font, score, x + (INFO_W - this.font.width(score)) / 2, row + 4, ArmyWidgets.LABEL, false);
            Component now = stage(fight);
            int w = Math.min(INFO_W - 40, this.font.width(now));
            Parchment.fitted(g, this.font, now, x + (INFO_W - w) / 2, row + 14, INFO_W - 40, ArmyWidgets.MUTED);
        }
    }

    private static Component stage(RealmChartPayload.Fight fight) {
        return Component.translatable("gui.kingdomsatwar.chart.stage." + switch (fight.stage()) {
            case 0 -> "tension";
            case 1 -> fight.ticks() > 13000 ? "tomorrow" : "today";
            case 2 -> "battle";
            default -> "lull";
        });
    }

    /** Worüber die Maus steht. */
    private void about(GuiGraphicsExtractor g, int x, int y, int hover, RealmChartPayload.@Nullable Fight fight) {
        g.fill(x, y - 5, x + INFO_W, y - 4, 0x60765A34);
        List<Component> lines = new ArrayList<>();
        if (fight != null) {
            lines.add(Component.translatable("feud.kingdomsatwar.battle.subtitle", Realm.byId(fight.a()).shortName(), Realm.byId(fight.b()).shortName()).withStyle(ChatFormatting.BOLD));
            lines.add(stage(fight));
            lines.add(Component.translatable("gui.kingdomsatwar.chart.field", fight.x(), fight.z()));
        } else if (hover >= 0) {
            RealmChartPayload.Seat seat = this.view.seats().get(hover);
            if (seat.known()) {
                lines.add(Component.literal(this.realms[hover].displayName().getString()).withStyle(ChatFormatting.BOLD));
                if (!seat.lord().isEmpty()) {
                    lines.add(Component.translatable("feud.kingdomsatwar.under", this.lords[hover].shortName().getString()));
                }
                lines.add(Component.translatable("gui.kingdomsatwar.chart.standing." + switch (seat.standing()) {
                    case 1 -> "war";
                    case 2 -> "trade";
                    case 3 -> "alliance";
                    case 4 -> "conquered";
                    default -> "peace";
                }));
                lines.add(Component.translatable("gui.kingdomsatwar.chart.seat", seat.x(), seat.z()));
                if (seat.standing() == 4) {
                    lines.add(Component.translatable("gui.kingdomsatwar.chart.govern").withStyle(ChatFormatting.ITALIC));
                }
            } else {
                lines.add(Component.translatable("gui.kingdomsatwar.chart.unknown").withStyle(ChatFormatting.BOLD));
                lines.add(Component.translatable("gui.kingdomsatwar.chart.unknown.desc"));
            }
        } else {
            lines.add(Component.translatable("gui.kingdomsatwar.chart.hint").withStyle(ChatFormatting.ITALIC));
        }
        int line = y;
        for (int i = 0; i < lines.size(); i++) {
            for (FormattedCharSequence text : this.font.split(lines.get(i), INFO_W)) {
                if (line < y + 66) {
                    g.text(this.font, text, x, line, i == 0 && hover >= 0 ? ArmyWidgets.LABEL : ArmyWidgets.MUTED, false);
                }
                line += 10;
            }
            line += 1;
        }
    }
}
