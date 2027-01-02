package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.boss.BossBarRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Nur für Vorführungen: zeigt eigene Bossleisten nebeneinander und untereinander (ohne dass ein Boss im Spiel ist), mit
 * Ständen, die sich von außen ändern lassen – so lassen sich alle Leisten auf einem Bild zeigen und Treffer, Heilung und
 * Phasenwechsel vorführen. Die Welt bleibt dahinter sichtbar.
 */
final class BossBarGalleryScreen extends Screen {
    final String[] keys;
    final float[] progress;
    private final UUID[] ids;
    private final @Nullable Component[] names;
    private final int columns;
    private final int firstTop;

    BossBarGalleryScreen(String[] keys, float[] progress, int columns, int firstTop) {
        super(Component.literal("Bossleisten"));
        this.keys = keys;
        this.progress = progress;
        this.columns = columns;
        this.firstTop = firstTop;
        this.names = new Component[keys.length];
        this.ids = new UUID[keys.length];
        for (int i = 0; i < keys.length; i++) {
            this.ids[i] = UUID.randomUUID();
        }
    }

    /** Die Leisten der Herrscher dieser Reiche (seit 2.0), auch wenn keiner von ihnen da ist. */
    static BossBarGalleryScreen rulers(java.util.List<Realm> realms, float[] progress, int columns, int firstTop) {
        String[] keys = new String[realms.size()];
        for (int i = 0; i < keys.length; i++) {
            Realm realm = realms.get(i);
            keys[i] = "ruler_" + (realm.great() ? RulerLook.of(realm).id() : realm.kind().id() + ".named");
        }
        BossBarGalleryScreen screen = new BossBarGalleryScreen(keys, progress, columns, firstTop);
        for (int i = 0; i < keys.length; i++) {
            screen.names[i] = Component.translatable("boss.kingdomsatwar." + keys[i], realms.get(i).ruler());
            BossBarRenderer.DEV_REALMS.put(screen.ids[i], realms.get(i));
        }
        return screen;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        // kein Schleier: die Welt bleibt dahinter sichtbar wie bei den echten Leisten
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int colW = this.width / this.columns;
        for (int i = 0; i < this.keys.length; i++) {
            int col = i % this.columns;
            int row = i / this.columns;
            // der Rahmen reicht links weiter als rechts (Medaillon): so steht er mittig in seiner Spalte
            int cx = colW * col + colW / 2 + 19;
            int top = this.firstTop + row * BossBarRenderer.HEIGHT;
            BossBarRenderer.draw(g, this.ids[i], this.names[i] != null ? this.names[i] : Component.translatable("boss.kingdomsatwar." + this.keys[i]), this.progress[i], cx, top);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
