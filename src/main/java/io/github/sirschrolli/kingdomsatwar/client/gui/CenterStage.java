package io.github.sirschrolli.kingdomsatwar.client.gui;

import io.github.sirschrolli.kingdomsatwar.client.hero.HeroLevelUpOverlay;
import io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay;
import net.minecraft.client.Minecraft;

/**
 * Die Bildmitte gehört immer nur einem (seit 1.0 Beta 17): dem großen Titel (Bosse, Reiche, Feste), der Titelkarte eines Kapitels oder der
 * Aufstiegs-Szene des Helden. Vorher konnten sie übereinander liegen, etwa wenn man beim Beginn eines Kapitels gerade eine Grenze
 * überschritt. Wer zuerst da ist, bleibt; was dazukommt, wartet, bis die Mitte frei ist.
 */
public final class CenterStage {
    private CenterStage() {}

    private static boolean title() {
        return Minecraft.getInstance().gui.hud instanceof HudTitles hud && hud.kingdomsatwar$hasTitle();
    }

    /** Muss der große Titel von Minecraft warten? */
    public static boolean holdsTitle() {
        return ChapterCardOverlay.showsChapter() || HeroLevelUpOverlay.active();
    }

    /** Muss die Titelkarte eines Kapitels warten? */
    public static boolean holdsChapter() {
        return title() || HeroLevelUpOverlay.active();
    }

    /** Muss die Aufstiegs-Szene warten? */
    public static boolean holdsLevelUp() {
        return title() || ChapterCardOverlay.showsChapter();
    }
}
