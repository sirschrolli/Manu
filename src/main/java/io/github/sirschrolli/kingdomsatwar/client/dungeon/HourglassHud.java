package io.github.sirschrolli.kingdomsatwar.client.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.DungeonClockPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Die Sanduhr am Bildschirmrand (seit 3.3.2): Hat der Dungeon, in dem man ist, eine Frist – der Fluch Sanduhr (goldener Sand), der
 * Einsturz (grauer Staub) oder die fünf Minuten nach dem Sieg (roter Sand) –, steht rechts in der Mitte eine Sanduhr aus Holz und Glas:
 * Oben schwindet der Sand, ein dünner Strahl rinnt durch den Hals, unten wächst der Haufen; darunter die Zeit. In der letzten Minute
 * zittert sie, und die Zeit blinkt rot. Kommt zwei Sekunden lang nichts vom Server (man ist hinaus), verschwindet sie.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class HourglassHud {
    public static final Identifier LAYER = KingdomsAtWar.id("dungeon_hourglass");
    /** Ein Bildpunkt der Sanduhr in Bildschirmpunkten. */
    private static final int S = 2;
    private static final int W = 12;
    private static final int H = 22;
    /** Wie breit das Glas in jeder Zeile ist: zwei bauchige Kolben, dazwischen der Hals (zwei Zeilen, zwei breit). */
    private static final int[] TOP = {6, 8, 8, 8, 8, 6, 6, 4};
    private static final int[] BOTTOM = {4, 6, 6, 8, 8, 8, 8, 6};
    /** Leeres Glas (dunkel getönt – so bleibt der Sand auch vor hellem Grund zu sehen), sein Glanz links, die Ränder. */
    private static final int GLASS = 0xA0182028;
    private static final int GLINT = 0xA04E6676;
    private static final int RIM_LIGHT = 0xC8B8D0E0;
    private static final int RIM_DARK = 0xC86E8698;
    private static final int[][] SAND = {{0xFFE6BE62, 0xFFC4943E, 0xFFF6DC96}, {0xFFAAA49C, 0xFF7C766F, 0xFFD0CCC4},
            {0xFFD65A3C, 0xFFA23C28, 0xFFF08A66}};

    private static int left;
    private static int total;
    private static int kind;
    private static long received;

    private HourglassHud() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(DungeonClockPayload.TYPE, HourglassHud::onClock);
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, LAYER, HourglassHud::render);
    }

    private static void onClock(DungeonClockPayload payload, IPayloadContext context) {
        left = payload.left();
        total = Math.max(1, payload.total());
        kind = Mth.clamp(payload.kind(), 0, SAND.length - 1);
        received = Util.getMillis();
    }

    /** Für Vorführungen: die Sanduhr ohne Server zeigen. */
    public static void show(int ticksLeft, int ticksTotal, int sandKind) {
        left = ticksLeft;
        total = Math.max(1, ticksTotal);
        kind = sandKind;
        received = Util.getMillis();
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        if (mc.player == null || mc.gui.hud.isHidden() || received == 0L || now - received > 2000L) {
            return;
        }
        // (zwischen zwei Nachrichten läuft sie weiter: ein Tick sind 50 ms)
        float ticks = Math.max(0.0f, left - (now - received) / 50.0f);
        float fraction = Mth.clamp(ticks / total, 0.0f, 1.0f);
        boolean last = ticks <= 1200.0f;
        int shake = last ? Math.round(Mth.sin(now / 45.0f) * 1.2f) : 0;
        int x0 = g.guiWidth() - W * S - 8 + shake;
        int y0 = g.guiHeight() / 2 - H * S / 2 - 8;
        int[] sand = SAND[kind];
        // ein leichter Schatten hinter allem
        g.fill(x0 + 2, y0 + 2, x0 + W * S + 2, y0 + H * S + 2, 0x50000000);

        // das Glas, darin der Sand: oben sinkt er (in der Mitte ein Trichter), unten wächst ein Hügel
        int topRows = Math.round(TOP.length * fraction);
        int bottomRows = Math.round(BOTTOM.length * (1.0f - fraction));
        for (int r = 0; r < TOP.length; r++) {
            int y = 2 + r;
            boolean filled = r >= TOP.length - topRows;
            row(g, x0, y0, y, TOP[r], filled, sand, r == TOP.length - topRows ? Surface.FUNNEL : Surface.NONE);
        }
        for (int y = 10; y <= 11; y++) {
            row(g, x0, y0, y, 2, fraction > 0.0f && fraction < 1.0f, sand, Surface.NONE);
        }
        for (int r = 0; r < BOTTOM.length; r++) {
            int y = 12 + r;
            boolean filled = r >= BOTTOM.length - bottomRows;
            row(g, x0, y0, y, BOTTOM[r], filled, sand, r == BOTTOM.length - bottomRows ? Surface.MOUND : Surface.NONE);
        }
        // der Strahl durch den Hals bis auf den Haufen
        if (fraction > 0.0f && fraction < 1.0f) {
            int end = 12 + BOTTOM.length - bottomRows;
            for (int y = 12; y < end; y++) {
                int color = ((now / 80L) + y) % 3 == 0 ? sand[2] : sand[0];
                px(g, x0, y0, 5, y, color);
                px(g, x0, y0, 6, y, sand[1]);
            }
        }
        // das Holz: Deckel oben und unten, zwei Pfosten
        for (int x = 0; x < W; x++) {
            px(g, x0, y0, x, 0, 0xFF8E6A40);
            px(g, x0, y0, x, 1, 0xFF6B4A2B);
            px(g, x0, y0, x, H - 2, 0xFF6B4A2B);
            px(g, x0, y0, x, H - 1, 0xFF4E341C);
        }
        for (int y = 2; y < H - 2; y++) {
            px(g, x0, y0, 0, y, 0xFF5A3D22);
            px(g, x0, y0, W - 1, y, 0xFF5A3D22);
        }
        // die Zeit darunter (in der letzten Minute rot und blinkend)
        int seconds = (int) Math.ceil(ticks / 20.0f);
        String text = String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        int color = !last ? 0xFFFFF4D6 : (now / 400L) % 2 == 0 ? 0xFFFF5040 : 0xFFFFB0A0;
        g.text(mc.font, text, x0 + W * S / 2 - mc.font.width(text) / 2, y0 + H * S + 3, color, true);
    }

    /** Die oberste Sandzeile: oben mit einem Trichter in der Mitte, unten als Hügel (die Ränder bleiben frei). */
    private enum Surface { NONE, FUNNEL, MOUND }

    /** Eine Zeile Glas ({@code width} breit, mittig), gefüllt mit Sand oder leer; die oberste Sandzeile heller. */
    private static void row(GuiGraphicsExtractor g, int x0, int y0, int y, int width, boolean filled, int[] sand, Surface surface) {
        int from = (W - width) / 2;
        int mid = W / 2;
        for (int x = from; x < from + width; x++) {
            boolean grain = filled;
            if (filled && surface == Surface.FUNNEL && width >= 6 && (x == mid - 1 || x == mid)) {
                grain = false;
            } else if (filled && surface == Surface.MOUND && width >= 4 && (x == from || x == from + width - 1)) {
                grain = false;
            }
            int color;
            if (grain) {
                color = surface != Surface.NONE ? sand[2] : (x + y) % 4 == 0 ? sand[1] : sand[0];
            } else {
                color = x == from ? GLINT : GLASS;
            }
            px(g, x0, y0, x, y, color);
        }
        // der Rand des Glases
        px(g, x0, y0, from - 1, y, RIM_LIGHT);
        px(g, x0, y0, from + width, y, RIM_DARK);
    }

    private static void px(GuiGraphicsExtractor g, int x0, int y0, int x, int y, int color) {
        g.fill(x0 + x * S, y0 + y * S, x0 + (x + 1) * S, y0 + (y + 1) * S, color);
    }
}
