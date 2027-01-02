package io.github.sirschrolli.kingdomsatwar.client.lock;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks;
import io.github.sirschrolli.kingdomsatwar.network.BarrelPinPayload;
import io.github.sirschrolli.kingdomsatwar.network.BarrelPinResultPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Das PIN-Fenster am Fass (seit 1.1): vier Ziffernfenster und darunter die Tasten, zu bedienen mit der Tastatur oder der Maus.
 *
 * <p>Beim Verschließen sieht man, was man wählt, und bestätigt es. Beim Öffnen genügen die vier Ziffern: Sie gehen an den Server, und nur er
 * weiß, ob sie stimmen. Dann stehen „Öffnen“ (auch mit der Eingabetaste) und „Schloss abnehmen“ da.
 */
public class BarrelPinScreen extends Screen {
    private static final int W = 128;
    private static final int H = 170;
    private static final int KEY_W = 32;
    private static final int KEY_H = 20;
    private static final int GAP = 3;
    /** Die Felder der vier Ziffern: Breite, Höhe, Abstand, Oberkante im Fenster. */
    private static final int CELL_W = 20;
    private static final int CELL_H = 24;
    private static final int CELL_TOP = 32;

    private static final int RIM = 0xFF1C120A;
    private static final int WOOD = 0xFF6A4A2A;
    private static final int GRAIN = 0xFF5C3F23;
    private static final int IRON = 0xFF8A8D93;
    private static final int IRON_DARK = 0xFF55585E;
    private static final int CELL = 0xFF14100C;
    private static final int GOLD = 0xFFF2C23A;
    private static final int PALE = 0xFFF3E6C4;
    private static final int RED = 0xFFFF7A66;
    private static final int GREEN = 0xFF9BE07A;

    private final BlockPos barrel;
    private final boolean fresh;
    private String digits = "";
    /** Die PIN stimmt: Jetzt darf man wählen. */
    private boolean right;
    /** Die Ziffern sind beim Server, die Antwort steht aus. */
    private boolean asking;
    private long waitUntil;
    private Component message;
    private int messageColor = PALE;
    private int left;
    private int top;
    private final List<Button> keys = new ArrayList<>();
    private Button confirm;

    public BarrelPinScreen(BlockPos barrel, boolean fresh) {
        super(Component.translatable("gui.kingdomsatwar.lock.title"));
        this.barrel = barrel;
        this.fresh = fresh;
        this.message = Component.translatable(fresh ? "gui.kingdomsatwar.lock.choose" : "gui.kingdomsatwar.lock.enter");
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        this.keys.clear();
        this.confirm = null;
        if (this.right) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.kingdomsatwar.lock.open"), b -> this.send(BarrelLocks.Action.OPEN))
                    .bounds(this.left + 10, this.top + 88, W - 20, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable("gui.kingdomsatwar.lock.remove"), b -> this.send(BarrelLocks.Action.REMOVE))
                    .bounds(this.left + 10, this.top + 114, W - 20, 20).build());
            return;
        }
        int x0 = this.left + (W - 3 * KEY_W - 2 * GAP) / 2;
        int y0 = this.top + 74;
        for (int i = 0; i < 12; i++) {
            int x = x0 + (i % 3) * (KEY_W + GAP);
            int y = y0 + (i / 3) * (KEY_H + GAP);
            int digit = i < 9 ? i + 1 : 0;
            Button key = switch (i) {
                case 9 -> Button.builder(Component.literal("←"), b -> this.erase()).bounds(x, y, KEY_W, KEY_H).build();
                case 11 -> Button.builder(Component.literal("✔"), b -> this.enter()).bounds(x, y, KEY_W, KEY_H).build();
                default -> Button.builder(Component.literal(String.valueOf(digit)), b -> this.type(digit)).bounds(x, y, KEY_W, KEY_H).build();
            };
            if (i == 11) {
                this.confirm = key;
            }
            this.keys.add(this.addRenderableWidget(key));
        }
        this.refresh();
    }

    /** Welche Tasten gerade gehen. */
    private void refresh() {
        boolean free = this.free();
        for (Button key : this.keys) {
            key.active = free;
        }
        if (this.confirm != null) {
            this.confirm.active = free && this.digits.length() == 4;
        }
    }

    private boolean waiting() {
        return Util.getMillis() < this.waitUntil;
    }

    private boolean free() {
        return !this.right && !this.asking && !this.waiting();
    }

    // =====================================================================================
    // Eingabe
    // =====================================================================================

    private void type(int digit) {
        if (this.free() && this.digits.length() < 4) {
            this.digits += digit;
            if (this.digits.length() == 4) {
                if (this.fresh) {
                    this.say(Component.translatable("gui.kingdomsatwar.lock.confirm"), GREEN);
                } else {
                    this.send(BarrelLocks.Action.CHECK);
                }
            }
            this.refresh();
        }
    }

    private void erase() {
        if (this.free() && !this.digits.isEmpty()) {
            this.digits = this.digits.substring(0, this.digits.length() - 1);
            if (this.fresh) {
                this.say(Component.translatable("gui.kingdomsatwar.lock.choose"), PALE);
            }
            this.refresh();
        }
    }

    private void enter() {
        if (this.right) {
            this.send(BarrelLocks.Action.OPEN);
        } else if (this.free() && this.digits.length() == 4) {
            this.send(this.fresh ? BarrelLocks.Action.LOCK : BarrelLocks.Action.CHECK);
        }
    }

    private void send(BarrelLocks.Action action) {
        this.asking = true;
        ClientPacketDistributor.sendToServer(new BarrelPinPayload(this.barrel, action.ordinal(), Integer.parseInt(this.digits)));
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        int digit = event.codepoint() - '0';
        if (digit >= 0 && digit <= 9) {
            if (this.free() && this.digits.length() < 4) {
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.5f));
                this.type(digit);
            }
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) {
            this.erase();
            return true;
        }
        if (event.isConfirmation()) {
            this.enter();
            return true;
        }
        return super.keyPressed(event);
    }

    /** Was der Server dazu sagt. */
    void answer(BarrelPinResultPayload payload) {
        BarrelLocks.Result[] results = BarrelLocks.Result.values();
        if (!payload.barrel().equals(this.barrel) || payload.result() < 0 || payload.result() >= results.length) {
            return;
        }
        this.asking = false;
        switch (results[payload.result()]) {
            case RIGHT -> {
                this.right = true;
                this.say(Component.translatable("gui.kingdomsatwar.lock.right"), GREEN);
                this.rebuildWidgets();
            }
            case WRONG -> {
                this.digits = "";
                this.say(payload.number() == 1 ? Component.translatable("gui.kingdomsatwar.lock.wrong.last")
                        : Component.translatable("gui.kingdomsatwar.lock.wrong", payload.number()), RED);
            }
            case WAIT -> {
                this.digits = "";
                this.waitUntil = Util.getMillis() + payload.number() * 1000L;
            }
            default -> this.onClose();
        }
        this.refresh();
    }

    private void say(Component message, int color) {
        this.message = message;
        this.messageColor = color;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.waitUntil > 0L) {
            if (this.waiting()) {
                this.say(Component.translatable("gui.kingdomsatwar.lock.wait", (this.waitUntil - Util.getMillis() + 999L) / 1000L), RED);
            } else {
                this.waitUntil = 0L;
                this.say(Component.translatable("gui.kingdomsatwar.lock.enter"), PALE);
                this.refresh();
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // =====================================================================================
    // Bild
    // =====================================================================================

    /** Ein Stück Fass: Dauben, oben und unten ein Eisenband mit Nieten. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int r = this.left + W;
        int b = this.top + H;
        g.fill(this.left - 2, this.top - 2, r + 2, b + 2, RIM);
        g.fill(this.left, this.top, r, b, WOOD);
        for (int x = this.left + 15; x < r; x += 16) {
            g.fill(x, this.top, x + 1, b, GRAIN);
        }
        for (int y : new int[] {this.top, b - 8}) {
            g.fill(this.left, y, r, y + 8, IRON);
            g.fill(this.left, y + 7, r, y + 8, IRON_DARK);
            for (int x = this.left + 6; x < r; x += 23) {
                g.fill(x, y + 3, x + 2, y + 5, IRON_DARK);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int cx = this.left + W / 2;
        g.text(this.font, this.title, cx - this.font.width(this.title) / 2, this.top + 13, GOLD, true);
        int x0 = cx - (4 * CELL_W + 3 * GAP) / 2;
        for (int i = 0; i < 4; i++) {
            int x = x0 + i * (CELL_W + GAP);
            int y = this.top + CELL_TOP;
            g.fill(x - 1, y - 1, x + CELL_W + 1, y + CELL_H + 1, i == this.digits.length() && this.free() ? GOLD : IRON_DARK);
            g.fill(x, y, x + CELL_W, y + CELL_H, CELL);
            if (i < this.digits.length()) {
                // beim Wählen sieht man die Ziffern, beim Eingeben schaut niemand über die Schulter mit
                String shown = this.fresh ? this.digits.substring(i, i + 1) : "•";
                g.pose().pushMatrix();
                g.pose().translate(x + CELL_W / 2.0f, y + CELL_H / 2.0f);
                g.pose().scale(2.0f, 2.0f);
                g.text(this.font, shown, -this.font.width(shown) / 2, -4, this.right ? GREEN : PALE, false);
                g.pose().popMatrix();
            }
        }
        this.line(g, this.message, cx, this.top + CELL_TOP + CELL_H + 5, this.messageColor);
    }

    /** Eine Zeile in der Mitte; was zu lang ist, wird kleiner. */
    private void line(GuiGraphicsExtractor g, Component text, int cx, int y, int color) {
        int width = this.font.width(text);
        float scale = Math.min(1.0f, (W - 10) / (float) Math.max(1, width));
        g.pose().pushMatrix();
        g.pose().translate(cx, y + 4 * (1.0f - scale));
        g.pose().scale(scale, scale);
        g.text(this.font, text, -width / 2, 0, color, true);
        g.pose().popMatrix();
    }
}
