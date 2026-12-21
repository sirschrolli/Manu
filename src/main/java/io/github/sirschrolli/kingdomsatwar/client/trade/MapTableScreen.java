package io.github.sirschrolli.kingdomsatwar.client.trade;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.MapTablePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import io.github.sirschrolli.kingdomsatwar.trade.Caravan;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableMenu;
import io.github.sirschrolli.kingdomsatwar.trade.MarketPrices;
import io.github.sirschrolli.kingdomsatwar.trade.MarketPrices.Category;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Das Fenster des Kartentischs (seit 2.3.1): links die Landkarte der Gegend (gut 8000 Blöcke weit, siehe {@link MapTableTexture}) mit
 * Windrose, Maßstab, dem Fähnchen des Tischs und den Dörfern als kleine Häuser in den Farben ihrer Bauweise – grau, wenn sie zu
 * nah oder zu weit für eine Karawane sind. Ein Klick wählt ein Dorf; unter der Maus steht, wie es heißt, wie weit es ist und was
 * es sucht. Zum gewählten Dorf führt eine gepunktete Route; ist die Karawane unterwegs, zieht ihr Planwagen darauf entlang.
 * Rechts die Ladung, das Pergament mit allem zur Fahrt (oder wo die Karawane gerade ist), die Kasse, Geleitschutz und Aufbruch.
 */
public class MapTableScreen extends AbstractContainerScreen<MapTableMenu> {
    private static final Identifier BACKGROUND = KingdomsAtWar.id("textures/gui/map_table.png");
    private static final Identifier ICONS = KingdomsAtWar.id("textures/gui/map_table_icons.png");
    private static final int WIDTH = 356;
    private static final int HEIGHT = 196;
    static final int MAP_X = 10;
    static final int MAP_Y = 18;
    static final int MAP = MapTableTexture.SIZE;
    private static final int BOARD_X = 250;
    private static final int BOARD_Y = 18;
    private static final int BOARD_W = 98;
    // Farben auf dem Pergament
    private static final int INK = 0xFF3E2C1A;
    private static final int BROWN = 0xFF5E452B;
    private static final int MUTED = 0xFF84705A;
    private static final int GREEN = 0xFF2F6B2A;
    private static final int RED = 0xFFA3301F;
    private static final int GOLD = 0xFF8C6400;

    private @Nullable MapTablePayload payload;
    /** Für welche Karte die Textur gezeichnet ist. */
    private @Nullable MapTablePayload drawn;
    private @Nullable Identifier texture;
    private @Nullable Button escortButton;
    private @Nullable Button dispatchButton;
    /** Das Dorf unter der Maus (Platz in der Liste, −1: keins). */
    private int hovered = -1;
    /** Das Lager einer gesuchten Bande unter der Maus (seit 2.3.2; −1: keins). */
    private int hoveredCamp = -1;
    private float age;

    public MapTableScreen(MapTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.titleLabelX = 8;
        this.titleLabelY = 5;
        this.inventoryLabelX = MapTableMenu.INVENTORY_X;
        this.inventoryLabelY = MapTableMenu.INVENTORY_Y - 11;
    }

    /** Die Karte ist da (vom Server). */
    static void receive(MapTablePayload payload) {
        if (Minecraft.getInstance().gui.screen() instanceof MapTableScreen screen) {
            screen.payload = payload;
        }
    }

    /** Liegt die Landkarte schon da (für Vorführungen)? */
    public boolean ready() {
        return this.payload != null && this.payload.map().length > 0;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;
        this.escortButton = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.click(MapTableMenu.ESCORT))
                .bounds(x + 246, y + 79, 48, 20).build());
        this.dispatchButton = this.addRenderableWidget(Button.builder(Component.translatable("gui.kingdomsatwar.map_table.dispatch"),
                b -> this.click(MapTableMenu.DISPATCH)).bounds(x + 297, y + 79, 54, 20).build());
        this.refreshButtons();
    }

    private void click(int id) {
        if (this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    // =====================================================================================
    // Was das Fenster weiß
    // =====================================================================================

    private List<MapTablePayload.Village> villages() {
        return this.payload == null ? List.of() : this.payload.villages();
    }

    private MapTablePayload.@Nullable Village village(int index) {
        List<MapTablePayload.Village> villages = this.villages();
        return index >= 0 && index < villages.size() ? villages.get(index) : null;
    }

    private static boolean reachable(MapTablePayload.Village village) {
        double distance = village.distance();
        return distance >= Caravan.MIN_DISTANCE && distance <= Caravan.MAX_DISTANCE;
    }

    private static List<Category> demand(MapTablePayload.Village village) {
        List<Category> list = new ArrayList<>();
        for (Category category : Category.values()) {
            if ((village.demand() >> category.ordinal() & 1) != 0) {
                list.add(category);
            }
        }
        return list;
    }

    /** Die Ladung, die der Markt nimmt. */
    private List<ItemStack> cargo() {
        List<ItemStack> cargo = new ArrayList<>();
        for (int i = 0; i < MapTableBlockEntity.CARGO; i++) {
            ItemStack stack = this.menu.cargo(i);
            if (MarketPrices.sellable(stack)) {
                cargo.add(stack);
            }
        }
        return cargo;
    }

    private int cost(MapTablePayload.Village village) {
        double distance = village.distance();
        return Caravan.fee(distance) + (this.menu.escort() ? Caravan.escortFee(distance) : 0);
    }

    /** Was die Ladung im gewählten Dorf bringt (im Spiel gilt immer die volle Härte). */
    private int estimate(MapTablePayload.Village village) {
        return (int) Math.floor(Caravan.revenue(this.cargo(), village.distance(), demand(village), true));
    }

    /** Warum die Karawane nicht aufbrechen kann (oder {@code null}: sie kann). */
    private @Nullable Component blocked() {
        if (this.menu.phase() != MapTableBlockEntity.IDLE) {
            return Component.translatable("gui.kingdomsatwar.map_table.blocked.away");
        }
        MapTablePayload.Village village = this.village(this.menu.selected());
        if (village == null) {
            return Component.translatable("gui.kingdomsatwar.map_table.blocked.target");
        }
        if (this.cargo().isEmpty()) {
            return Component.translatable("gui.kingdomsatwar.map_table.blocked.cargo");
        }
        int cost = this.cost(village);
        if (this.minecraft.player != null && !Coins.canAfford(this.minecraft.player, cost)) {
            return Component.translatable("gui.kingdomsatwar.map_table.blocked.money", Coins.format(cost));
        }
        return null;
    }

    private void refreshButtons() {
        if (this.escortButton == null || this.dispatchButton == null) {
            return;
        }
        boolean idle = this.menu.phase() == MapTableBlockEntity.IDLE;
        boolean escort = this.menu.escort();
        this.escortButton.setMessage(Component.literal(escort ? "☑ " : "☐ ").append(Component.translatable("gui.kingdomsatwar.map_table.escort")));
        this.escortButton.active = idle;
        MapTablePayload.Village village = this.village(this.menu.selected());
        if (village != null) {
            double distance = village.distance();
            this.escortButton.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.map_table.escort.tip",
                    Coins.format(Caravan.escortFee(distance)), percent(Caravan.risk(distance, false)), percent(Caravan.risk(distance, true)))));
        } else {
            this.escortButton.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.map_table.escort.tip.general")));
        }
        Component blocked = this.blocked();
        this.dispatchButton.active = blocked == null;
        this.dispatchButton.setTooltip(blocked == null ? null : Tooltip.create(blocked.copy().withStyle(ChatFormatting.GOLD)));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.refreshButtons();
    }

    private static String percent(double value) {
        return Math.round(value * 100.0) + " %";
    }

    // =====================================================================================
    // Karte
    // =====================================================================================

    /** Wo ein Ort (Blöcke vom Tisch) auf der Karte liegt (Bildschirm). */
    private float mapX(double dx) {
        return this.leftPos + MAP_X + MAP / 2.0f + (float) (dx / MapTableTexture.BLOCKS);
    }

    private float mapY(double dz) {
        return this.topPos + MAP_Y + MAP / 2.0f + (float) (dz / MapTableTexture.BLOCKS);
    }

    private boolean onMap(float x, float y) {
        return x >= this.leftPos + MAP_X + 2 && x < this.leftPos + MAP_X + MAP - 2 && y >= this.topPos + MAP_Y + 2 && y < this.topPos + MAP_Y + MAP - 2;
    }

    /** Das Lager unter der Maus (oder −1) – nur, wenn es näher ist als jedes Dorf. */
    private int campAt(double mouseX, double mouseY) {
        if (this.payload == null) {
            return -1;
        }
        int best = -1;
        double bestDistance = 6.0 * 6.0;
        List<MapTablePayload.Camp> camps = this.payload.camps();
        for (int i = 0; i < camps.size(); i++) {
            float cx = this.mapX(camps.get(i).dx());
            float cy = this.mapY(camps.get(i).dz());
            double d = (cx - mouseX) * (cx - mouseX) + (cy - mouseY) * (cy - mouseY);
            if (d < bestDistance && this.onMap(cx, cy)) {
                best = i;
                bestDistance = d;
            }
        }
        int village = this.villageAt(mouseX, mouseY);
        if (best >= 0 && village >= 0) {
            MapTablePayload.Village v = this.villages().get(village);
            double dv = (this.mapX(v.dx()) - mouseX) * (this.mapX(v.dx()) - mouseX) + (this.mapY(v.dz()) - mouseY) * (this.mapY(v.dz()) - mouseY);
            if (dv < bestDistance) {
                return -1;
            }
        }
        return best;
    }

    /** Das Dorf unter der Maus (oder −1). */
    private int villageAt(double mouseX, double mouseY) {
        int best = -1;
        double bestDistance = 6.5 * 6.5;
        List<MapTablePayload.Village> villages = this.villages();
        for (int i = 0; i < villages.size(); i++) {
            float vx = this.mapX(villages.get(i).dx());
            float vy = this.mapY(villages.get(i).dz());
            double d = (vx - mouseX) * (vx - mouseX) + (vy - mouseY) * (vy - mouseY);
            if (d < bestDistance && this.onMap(vx, vy)) {
                best = i;
                bestDistance = d;
            }
        }
        return best;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        this.age += a;
        int x = this.leftPos;
        int y = this.topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0.0f, 0.0f, WIDTH, HEIGHT, 512, 256);
        if (this.payload != this.drawn) {
            this.drawn = this.payload;
            this.texture = this.payload == null ? null : MapTableTexture.texture(this.payload.table(), this.payload.map());
        }
        Identifier map = this.texture;
        if (map == null) {
            // noch keine Karte: leeres Pergament, ein Hinweis und drei wandernde Punkte
            Component text = Component.translatable("gui.kingdomsatwar.map_table.drawing");
            int tw = this.font.width(text);
            g.text(this.font, text, x + MAP_X + (MAP - tw) / 2, y + MAP_Y + MAP / 2 - 8, BROWN, false);
            int dots = (int) (this.age / 8.0f) % 4;
            for (int i = 0; i < 3; i++) {
                int color = i < dots ? INK : 0x50402A18;
                g.fill(x + MAP_X + MAP / 2 - 7 + i * 6, y + MAP_Y + MAP / 2 + 6, x + MAP_X + MAP / 2 - 4 + i * 6, y + MAP_Y + MAP / 2 + 9, color);
            }
            this.hovered = -1;
            this.hoveredCamp = -1;
            return;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, map, x + MAP_X, y + MAP_Y, 0.0f, 0.0f, MAP, MAP, MAP, MAP);
        this.hoveredCamp = this.campAt(mouseX, mouseY);
        this.hovered = this.hoveredCamp >= 0 ? -1 : this.villageAt(mouseX, mouseY);
        float cx = this.mapX(0.0);
        float cy = this.mapY(0.0);
        int phase = this.menu.phase();
        MapTablePayload.Village target = this.village(this.menu.target());
        MapTablePayload.Village selected = this.village(this.menu.selected());
        // die Route: zum gewählten Dorf gepunktet, die laufende Fahrt gestrichelt und in Bewegung
        if (phase != MapTableBlockEntity.IDLE && target != null) {
            float flow = this.age * 0.35f * (phase == MapTableBlockEntity.HOMEBOUND || phase == MapTableBlockEntity.ARRIVING ? -1.0f : 1.0f);
            route(g, cx, cy, this.mapX(target.dx()), this.mapY(target.dz()), 0xFF5E1E0E, 4, 3, flow);
        } else if (selected != null) {
            route(g, cx, cy, this.mapX(selected.dx()), this.mapY(selected.dz()), 0xFFB0301C, 3, 3, 0.0f);
        }
        // die Dörfer
        List<MapTablePayload.Village> villages = this.villages();
        for (int i = 0; i < villages.size(); i++) {
            MapTablePayload.Village village = villages.get(i);
            int vx = Math.round(this.mapX(village.dx()));
            int vy = Math.round(this.mapY(village.dz()));
            if (!this.onMap(vx, vy)) {
                continue;
            }
            if (i == this.hovered) {
                g.fill(vx - 6, vy - 6, vx + 6, vy + 6, 0x40FFF6DA);
            }
            int icon = reachable(village) ? Mth.clamp(village.style(), 0, 3) : 4;
            g.blit(RenderPipelines.GUI_TEXTURED, ICONS, vx - 4, vy - 5, icon * 9, 0.0f, 9, 9, 64, 64);
            if (i == this.menu.selected() || target == village) {
                g.blit(RenderPipelines.GUI_TEXTURED, ICONS, vx - 6, vy - 7, 30.0f, 9.0f, 13, 13, 64, 64);
            }
        }
        // die Lager gesuchter Banden: gekreuzte Schwerter (grau, wenn der Hauptmann besiegt ist)
        List<MapTablePayload.Camp> camps = this.payload.camps();
        for (int i = 0; i < camps.size(); i++) {
            MapTablePayload.Camp camp = camps.get(i);
            int kx = Math.round(this.mapX(camp.dx()));
            int ky = Math.round(this.mapY(camp.dz()));
            if (!this.onMap(kx, ky)) {
                continue;
            }
            if (i == this.hoveredCamp) {
                g.fill(kx - 6, ky - 6, kx + 6, ky + 6, 0x40FFF6DA);
            }
            int tint = camp.state() == io.github.sirschrolli.kingdomsatwar.bounty.Gang.BROKEN ? 0xFF9C9C9C : 0xFFFFFFFF;
            g.blit(RenderPipelines.GUI_TEXTURED, ICONS, kx - 4, ky - 4, 44.0f, 9.0f, 9, 9, 64, 64, tint);
        }
        // das Fähnchen des Tischs
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, Math.round(cx), Math.round(cy) - 10, 22.0f, 9.0f, 7, 11, 64, 64);
        // Windrose und Maßstab
        int rx = x + MAP_X + MAP - 27;
        int ry = y + MAP_Y + 9;
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, rx, ry, 0.0f, 24.0f, 21, 21, 64, 64);
        this.small(g, Component.literal("N"), rx + 9, ry - 7, INK, 0.75f);
        this.scale(g, x + MAP_X + 7, y + MAP_Y + MAP - 9);
        // das Ziel mit Namen (auf der Seite, die die Route frei lässt) und darüber die Karawane auf ihrem Weg
        if (phase != MapTableBlockEntity.IDLE && target != null) {
            this.label(g, target, cy);
            this.caravan(g, cx, cy, target, phase);
        } else if (selected != null) {
            this.label(g, selected, cy);
        }
    }

    /** Eine Route aus Strichen und Lücken ({@code flow}: so weit sind die Striche gewandert). */
    private static void route(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int color, int dash, int gap, float flow) {
        float length = (float) Math.hypot(x1 - x0, y1 - y0);
        if (length < 2.0f) {
            return;
        }
        float ux = (x1 - x0) / length;
        float uy = (y1 - y0) / length;
        float period = dash + gap;
        float start = flow % period;
        if (start < 0) {
            start += period;
        }
        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        for (float t = start - period; t < length; t += period) {
            for (float u = Math.max(3.0f, t); u < Math.min(length - 4.0f, t + dash); u += 0.5f) {
                int px = Math.round(x0 + ux * u);
                int py = Math.round(y0 + uy * u);
                if (px != lastX || py != lastY) {
                    g.fill(px, py, px + 2, py + 2, color);
                    lastX = px;
                    lastY = py;
                }
            }
        }
    }

    /** Der Planwagen auf der Route: hin, auf dem Markt (im Dorf), zurück, am Tisch. */
    private void caravan(GuiGraphicsExtractor g, float cx, float cy, MapTablePayload.Village target, int phase) {
        double distance = target.distance();
        double travel = distance / Caravan.SPEED * 20.0;
        double total = Caravan.duration(distance);
        double elapsed = this.menu.progress() * total;
        double along;
        boolean back;
        if (phase == MapTableBlockEntity.ARRIVING) {
            along = 0.0;
            back = true;
        } else if (elapsed < travel) {
            along = elapsed / travel;
            back = false;
        } else if (elapsed < travel + Caravan.MARKET_TICKS) {
            along = 1.0;
            back = false;
        } else {
            along = 1.0 - (elapsed - travel - Caravan.MARKET_TICKS) / travel;
            back = true;
        }
        along = Mth.clamp(along, 0.0, 1.0);
        float tx = this.mapX(target.dx());
        float ty = this.mapY(target.dz());
        int wx = Math.round(cx + (tx - cx) * (float) along);
        int wy = Math.round(cy + (ty - cy) * (float) along);
        boolean right = back ? tx < cx : tx >= cx;
        // ein sanftes Wippen, solange er fährt
        int bob = phase == MapTableBlockEntity.MARKET ? 0 : (int) (this.age / 6.0f) % 2;
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, wx - 5, wy - 8 - bob, right ? 0.0f : 11.0f, 9.0f, 11, 9, 64, 64);
    }

    /** Der Maßstab: 1024 Blöcke, in zwei Hälften. */
    private void scale(GuiGraphicsExtractor g, int x, int y) {
        int w = (int) Math.round(1024.0 / MapTableTexture.BLOCKS);
        g.fill(x - 1, y - 1, x + w + 1, y + 3, INK);
        g.fill(x, y, x + w / 2, y + 2, 0xFF2E2216);
        g.fill(x + w / 2, y, x + w, y + 2, 0xFFF0E6CC);
        this.small(g, Component.translatable("gui.kingdomsatwar.map_table.scale"), x - 1, y - 8, INK, 0.75f);
    }

    /**
     * Der Name eines Dorfs auf einem kleinen Schild – über oder unter seinem Haus, auf der Seite, von der die Route nicht kommt
     * ({@code tableY}: wo der Tisch auf der Karte liegt).
     */
    private void label(GuiGraphicsExtractor g, MapTablePayload.Village village, float tableY) {
        float vx = this.mapX(village.dx());
        float vy = this.mapY(village.dz());
        if (!this.onMap(vx, vy)) {
            return;
        }
        float scale = 0.75f;
        int w = Math.round(this.font.width(village.name()) * scale);
        int lx = Mth.clamp(Math.round(vx) - w / 2, this.leftPos + MAP_X + 2, this.leftPos + MAP_X + MAP - 2 - w);
        boolean above = tableY > vy;
        int ly = above ? Math.round(vy) - 18 : Math.round(vy) + 6;
        if (ly + 9 > this.topPos + MAP_Y + MAP - 2) {
            ly = Math.round(vy) - 18;
        } else if (ly < this.topPos + MAP_Y + 3) {
            ly = Math.round(vy) + 6;
        }
        g.fill(lx - 2, ly - 2, lx + w + 2, ly + 8, 0xFF4E3B27);
        g.fill(lx - 1, ly - 1, lx + w + 1, ly + 7, 0xFFF4EAD0);
        this.small(g, Component.literal(village.name()), lx, ly, INK, scale);
    }

    // =====================================================================================
    // Beschriftung und Pergament
    // =====================================================================================

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.map_table.cargo"), MapTableMenu.CARGO_X, 5, 0xFF404040, false);
        int phase = this.menu.phase();
        if (phase != MapTableBlockEntity.IDLE) {
            this.journey(g, phase);
            return;
        }
        MapTablePayload.Village selected = this.village(this.menu.selected());
        if (selected != null) {
            this.plan(g, selected);
        } else {
            this.idle(g);
        }
    }

    /** Unterwegs: wo die Karawane ist, wie lange noch, was die Waren wert sind. */
    private void journey(GuiGraphicsExtractor g, int phase) {
        int x = BOARD_X;
        int y = BOARD_Y;
        String key = switch (phase) {
            case MapTableBlockEntity.OUTBOUND -> "outbound";
            case MapTableBlockEntity.MARKET -> "market";
            case MapTableBlockEntity.HOMEBOUND -> "homebound";
            default -> "arriving";
        };
        g.text(this.font, Component.translatable("gui.kingdomsatwar.map_table." + key), x, y, INK, false);
        MapTablePayload.Village target = this.village(this.menu.target());
        if (target != null) {
            this.small(g, Component.translatable("gui.kingdomsatwar.map_table." + key + ".place", target.name()), x, y + 11, BROWN, 0.75f);
        }
        // der Fortschritt
        int by = y + 20;
        g.fill(x, by, x + BOARD_W - 2, by + 5, 0xFF6B5236);
        g.fill(x + 1, by + 1, x + BOARD_W - 3, by + 4, 0xFFCDBB92);
        int filled = Math.round((BOARD_W - 4) * this.menu.progress());
        g.fill(x + 1, by + 1, x + 1 + filled, by + 4, 0xFF8C5A26);
        int seconds = this.menu.secondsLeft();
        Component left = phase == MapTableBlockEntity.ARRIVING ? Component.translatable("gui.kingdomsatwar.map_table.arriving.soon")
                : Component.translatable("gui.kingdomsatwar.map_table.left", String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60));
        this.small(g, left, x, y + 28, BROWN, 0.75f);
        Component goods = Component.translatable("gui.kingdomsatwar.map_table.goods");
        this.small(g, goods, x, y + 37, BROWN, 0.75f);
        this.coins(g, x + this.smallWidth(goods) + 3, y + 36, this.menu.tripRevenue());
        this.small(g, Component.translatable(this.menu.escort() ? "gui.kingdomsatwar.map_table.with_escort" : "gui.kingdomsatwar.map_table.without_escort"),
                x, y + 47, MUTED, 0.75f);
    }

    /** Ein Dorf ist gewählt: wie weit, wie lange, was es sucht, was die Ladung bringt, was die Fahrt kostet, wie gefährlich sie ist. */
    private void plan(GuiGraphicsExtractor g, MapTablePayload.Village village) {
        int x = BOARD_X;
        int y = BOARD_Y;
        String name = this.font.plainSubstrByWidth(village.name(), BOARD_W);
        g.text(this.font, name, x, y, INK, false);
        double distance = village.distance();
        int minutes = MapTableBlockEntity.minutes(distance);
        this.small(g, Component.translatable("gui.kingdomsatwar.map_table.distance", Math.round(distance), minutes), x, y + 11, BROWN, 0.75f);
        // was das Dorf sucht: zwei kleine Waren
        this.small(g, Component.translatable("gui.kingdomsatwar.map_table.wants"), x, y + 20, GREEN, 0.75f);
        int ix = x + Math.round(this.font.width(Component.translatable("gui.kingdomsatwar.map_table.wants")) * 0.75f) + 2;
        for (Category category : demand(village)) {
            g.pose().pushMatrix();
            g.pose().translate(ix, y + 18);
            g.pose().scale(0.625f, 0.625f);
            g.item(icon(category), 0, 0);
            g.pose().popMatrix();
            ix += 12;
        }
        Component estimate = Component.translatable("gui.kingdomsatwar.map_table.estimate");
        Component costLabel = Component.translatable("gui.kingdomsatwar.map_table.cost");
        int column = x + Math.max(this.smallWidth(estimate), this.smallWidth(costLabel)) + 4;
        List<ItemStack> cargo = this.cargo();
        int last = this.menu.lastPayout();
        if (cargo.isEmpty() && last >= 0) {
            // noch nichts geladen: was die letzte Fahrt heimbrachte
            boolean robbed = this.menu.lastRobbed();
            Component label = Component.translatable(robbed ? "gui.kingdomsatwar.map_table.last.robbed" : "gui.kingdomsatwar.map_table.last");
            this.small(g, label, x, y + 30, robbed ? RED : GREEN, 0.75f);
            this.coins(g, x + this.smallWidth(label) + 3, y + 29, last);
        } else if (cargo.isEmpty()) {
            this.small(g, estimate, x, y + 30, BROWN, 0.75f);
            this.small(g, Component.translatable("gui.kingdomsatwar.map_table.estimate.none"), column, y + 30, MUTED, 0.75f);
        } else {
            this.small(g, estimate, x, y + 30, BROWN, 0.75f);
            this.coins(g, column, y + 29, this.estimate(village));
        }
        int cost = this.cost(village);
        boolean afford = this.minecraft.player == null || Coins.canAfford(this.minecraft.player, cost);
        this.small(g, costLabel, x, y + 40, afford ? BROWN : RED, 0.75f);
        this.coins(g, column, y + 39, cost);
        double risk = Caravan.risk(distance, this.menu.escort());
        this.small(g, Component.translatable("gui.kingdomsatwar.map_table.risk", percent(risk)), x, y + 50, risk >= 0.1 ? RED : MUTED, 0.75f);
    }

    /** Nichts gewählt: was zu tun ist, und was die letzte Fahrt brachte. */
    private void idle(GuiGraphicsExtractor g) {
        int x = BOARD_X;
        int y = BOARD_Y;
        g.text(this.font, Component.translatable("gui.kingdomsatwar.map_table.trade"), x, y, INK, false);
        if (this.payload != null && this.payload.villages().stream().noneMatch(MapTableScreen::reachable)) {
            this.small(g, Component.translatable("gui.kingdomsatwar.map_table.no_villages.1"), x, y + 12, RED, 0.75f);
            this.small(g, Component.translatable("gui.kingdomsatwar.map_table.no_villages.2"), x, y + 20, RED, 0.75f);
        } else {
            for (int i = 0; i < 4; i++) {
                this.small(g, Component.translatable("gui.kingdomsatwar.map_table.hint." + (i + 1)), x, y + 12 + i * 8, BROWN, 0.75f);
            }
        }
        int last = this.menu.lastPayout();
        if (last >= 0) {
            boolean robbed = this.menu.lastRobbed();
            Component label = Component.translatable(robbed ? "gui.kingdomsatwar.map_table.last.robbed" : "gui.kingdomsatwar.map_table.last");
            this.small(g, label, x, y + 47, robbed ? RED : GREEN, 0.75f);
            this.coins(g, x + this.smallWidth(label) + 3, y + 46, last);
        }
    }

    /** Ein Münzbetrag mit kleinen Münzen (wie im Handelsfenster), in der Schrift des Pergaments. */
    private void coins(GuiGraphicsExtractor g, int x, int y, int amount) {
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
                this.small(g, Component.literal(s), cx + 9, y + 1, INK, 0.75f);
                cx += 9 + Math.round(this.font.width(s) * 0.75f) + 3;
                any = true;
            }
        }
    }

    /** Wie breit ein Text in drei Viertel Größe ist. */
    private int smallWidth(Component text) {
        return Math.round(this.font.width(text) * 0.75f);
    }

    /** Ein Text in kleinerer Schrift. */
    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(this.font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Eine Ware als Zeichen für ihre Gruppe. */
    static ItemStack icon(Category category) {
        return switch (category) {
            case GRAIN -> new ItemStack(Items.WHEAT);
            case PRODUCE -> new ItemStack(Items.CARROT);
            case MEAT -> new ItemStack(Items.BEEF);
            case FISH -> new ItemStack(Items.COD);
            case DRINK -> new ItemStack(ModItems.ALE.get());
            case CLOTH -> new ItemStack(Items.WOOL.pick(DyeColor.WHITE));
            case BUILDING -> new ItemStack(Items.COBBLESTONE);
            case PANTRY -> new ItemStack(Pantry.SMOKED_HAM.get());
        };
    }

    // =====================================================================================
    // Maus
    // =====================================================================================

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int index = this.campAt(event.x(), event.y()) >= 0 ? -1 : this.villageAt(event.x(), event.y());
        // (seit Minecraft 26 zählen die Maustasten ab 1 – die linke ist MOUSE_BUTTON_LEFT, nicht mehr 0)
        if (index >= 0 && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.menu.phase() == MapTableBlockEntity.IDLE) {
            MapTablePayload.Village village = this.village(index);
            if (village != null && reachable(village)) {
                this.click(MapTableMenu.SELECT + index);
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.3f));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (this.payload != null && this.hoveredCamp >= 0 && this.hoveredCamp < this.payload.camps().size() && this.menu.getCarried().isEmpty()) {
            g.setComponentTooltipForNextFrame(this.font, this.campTooltip(this.payload.camps().get(this.hoveredCamp)), mouseX, mouseY);
            return;
        }
        MapTablePayload.Village village = this.village(this.hovered);
        if (village != null && this.menu.getCarried().isEmpty()) {
            g.setComponentTooltipForNextFrame(this.font, this.villageTooltip(village), mouseX, mouseY);
            return;
        }
        Slot slot = this.hoveredSlot;
        if (slot != null && !slot.hasItem() && slot.index >= MapTableBlockEntity.CARGO && slot.index < MapTableBlockEntity.SLOTS
                && this.menu.getCarried().isEmpty()) {
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("gui.kingdomsatwar.map_table.till"),
                    Component.translatable("gui.kingdomsatwar.map_table.till.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return;
        }
        // über dem Pergament: was „sucht“ bedeutet
        MapTablePayload.Village selected = this.village(this.menu.selected());
        int bx = mouseX - this.leftPos;
        int by = mouseY - this.topPos;
        if (selected != null && this.menu.phase() == MapTableBlockEntity.IDLE && bx >= BOARD_X && bx < BOARD_X + BOARD_W
                && by >= BOARD_Y + 17 && by < BOARD_Y + 28) {
            g.setComponentTooltipForNextFrame(this.font, this.demandTooltip(selected), mouseX, mouseY);
        }
    }

    /** Unter der Maus: das Lager einer gesuchten Bande (seit 2.3.2). */
    private List<Component> campTooltip(MapTablePayload.Camp camp) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.kingdomsatwar.map_table.camp", io.github.sirschrolli.kingdomsatwar.bounty.Gang.name(camp.first(), camp.epithet()))
                .withStyle(ChatFormatting.GOLD));
        String state = switch (camp.state()) {
            case io.github.sirschrolli.kingdomsatwar.bounty.Gang.CAMPED -> "camped";
            case io.github.sirschrolli.kingdomsatwar.bounty.Gang.BROKEN -> "broken";
            case io.github.sirschrolli.kingdomsatwar.bounty.Gang.CAPTURED -> "captured";
            default -> "waiting";
        };
        lines.add(Component.translatable("gui.kingdomsatwar.map_table.camp." + state).withStyle(camp.state() == 2 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        lines.add(io.github.sirschrolli.kingdomsatwar.bounty.Bounties.direction(net.minecraft.core.BlockPos.ZERO,
                new net.minecraft.core.BlockPos(camp.dx(), 0, camp.dz())).copy().withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.kingdomsatwar.wanted_poster.reward").withStyle(ChatFormatting.GRAY).append(" ").append(Coins.format(camp.reward())));
        if (camp.loot() > 0) {
            lines.add(Component.translatable("item.kingdomsatwar.wanted_poster.loot").withStyle(ChatFormatting.GRAY).append(" ").append(Coins.format(camp.loot())));
        }
        return lines;
    }

    private List<Component> villageTooltip(MapTablePayload.Village village) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(village.name()).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(styleKey(village.style())).withStyle(ChatFormatting.GRAY));
        double distance = village.distance();
        lines.add(Component.translatable("gui.kingdomsatwar.map_table.distance", Math.round(distance), MapTableBlockEntity.minutes(distance))
                .withStyle(ChatFormatting.GRAY));
        lines.addAll(this.demandTooltip(village));
        if (distance < Caravan.MIN_DISTANCE) {
            lines.add(Component.translatable("gui.kingdomsatwar.map_table.too_close").withStyle(ChatFormatting.RED));
        } else if (distance > Caravan.MAX_DISTANCE) {
            lines.add(Component.translatable("gui.kingdomsatwar.map_table.too_far").withStyle(ChatFormatting.RED));
        } else if (this.menu.phase() == MapTableBlockEntity.IDLE) {
            lines.add(Component.translatable("gui.kingdomsatwar.map_table.click").withStyle(ChatFormatting.YELLOW));
        }
        return lines;
    }

    private List<Component> demandTooltip(MapTablePayload.Village village) {
        MutableComponent wants = Component.empty();
        List<Category> demand = demand(village);
        for (int i = 0; i < demand.size(); i++) {
            if (i > 0) {
                wants.append(", ");
            }
            wants.append(Component.translatable(demand.get(i).translationKey()));
        }
        return List.of(Component.translatable("gui.kingdomsatwar.map_table.wants.tip", wants).withStyle(ChatFormatting.GREEN),
                Component.translatable("gui.kingdomsatwar.map_table.wants.bonus", Math.round(Caravan.DEMAND_BONUS * 100))
                        .withStyle(ChatFormatting.DARK_GREEN));
    }

    private static String styleKey(int style) {
        return switch (style) {
            case 1 -> "place.kingdomsatwar.nordisches_dorf";
            case 2 -> "place.kingdomsatwar.lehmdorf";
            case 3 -> "place.kingdomsatwar.pfahldorf";
            default -> "place.kingdomsatwar.fachwerkdorf";
        };
    }

    /** Unter der Maus: der Marktpreis jeder Ware – und ob das gewählte Dorf sie gerade sucht. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        Slot slot = this.hoveredSlot;
        if (slot != null && slot.index >= MapTableBlockEntity.CARGO && slot.index < MapTableBlockEntity.SLOTS) {
            return lines;
        }
        MarketPrices.Lot lot = MarketPrices.lot(stack);
        if (lot == null) {
            lines.add(Component.translatable("gui.kingdomsatwar.market_stall.unsellable").withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        double value = MarketPrices.value(stack.copyWithCount(lot.count()), lot.count(), true);
        lines.add(Component.translatable("gui.kingdomsatwar.market_stall.price", lot.count(), Coins.format((int) Math.round(Math.max(1.0, value))))
                .withStyle(ChatFormatting.GOLD));
        MapTablePayload.Village village = this.village(this.menu.selected());
        Category category = MarketPrices.category(stack);
        if (village != null && category != null && demand(village).contains(category)) {
            lines.add(Component.translatable("gui.kingdomsatwar.map_table.wanted_here", village.name(), Math.round(Caravan.DEMAND_BONUS * 100))
                    .withStyle(ChatFormatting.GREEN));
        }
        return lines;
    }

}
