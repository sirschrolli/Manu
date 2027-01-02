package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeDish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;

/**
 * Ein Minispiel der Küche (1.0 Beta 9) auf seiner Bühne ({@link KitchenArt#STAGE_W} × {@link KitchenArt#STAGE_H}). Es läuft mit
 * der Zeit des Bildschirms (Sekunden), hört auf Drücken und Loslassen (Maustaste oder Leertaste) und auf die Maus, und gibt am Ende
 * 0 bis 100 Punkte. {@code leeway} macht es gnädiger (Kochkunst im Talentbaum); {@code auto} spielt es für Vorführungen selbst –
 * etwa so gut wie verlangt (0–100).
 */
abstract class CookingGame {
    protected final Meal dish;
    /** In der einfachen Küche (seit 1.1) ist jedes Spiel nur halb so lang. */
    protected final boolean quick;
    protected final RandomSource random;
    protected final float leeway;
    protected final int auto;
    /** Sekunden seit dem Start des Spiels. */
    protected float time;
    protected boolean pressed;
    /** Wo die Maus auf der Bühne steht. */
    protected float mouseX;
    protected float mouseY;

    CookingGame(Meal dish, long seed, float leeway, int auto) {
        this.dish = dish;
        this.quick = dish instanceof HomeDish;
        this.random = RandomSource.create(seed);
        this.leeway = leeway;
        this.auto = auto;
    }

    abstract CookGame kind();

    /** Ein Stück weiter ({@code dt} Sekunden). */
    final void advance(float dt) {
        this.time += dt;
        this.step(dt);
    }

    protected abstract void step(float dt);

    /** Zeichnet die Bühne mit ihrer linken oberen Ecke bei {@code x}, {@code y}. */
    abstract void render(GuiGraphicsExtractor g, Font font, int x, int y);

    abstract boolean finished();

    /** Die Punkte (0–100), sobald es fertig ist. */
    abstract int score();

    /** Wie weit es ist (0–1; für die Anzeige und für Vorführungen). */
    abstract float progress();

    void press() {
        this.pressed = true;
    }

    void release() {
        this.pressed = false;
    }

    void mouse(float x, float y) {
        this.mouseX = x;
        this.mouseY = y;
    }

    /** Wie es geht, für die Titelkarte (die kurzen Fassungen von Wenden und Schneiden haben eigene Sätze). */
    String howKey() {
        boolean shorter = this.quick && (this.kind() == CookGame.FLIP || this.kind() == CookGame.CHOP);
        return "kitchen.kingdomsatwar.how." + (shorter ? "quick." : "") + this.kind().key();
    }

    /** Der kurze Hinweis unten rechts: was man gerade tun muss. */
    String hintKey() {
        return "kitchen.kingdomsatwar.hint." + this.kind().key();
    }

    /** Spielt es sich selbst (Vorführung)? */
    boolean automatic() {
        return this.auto >= 0;
    }

    protected static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    /** Ein Wert, der weich zwischen {@code lo} und {@code hi} schwankt (zwei Wellen, je Spiel andere). */
    protected static float wave(float t, float phase, float lo, float hi) {
        float v = (float) (Math.sin(t * 0.9 + phase) * 0.6 + Math.sin(t * 2.3 + phase * 1.7) * 0.4);
        return lo + (hi - lo) * (v * 0.5f + 0.5f);
    }
}
