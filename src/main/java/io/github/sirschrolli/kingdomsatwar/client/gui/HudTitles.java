package io.github.sirschrolli.kingdomsatwar.client.gui;

/** Was die Anzeige von Minecraft über den großen Titel in der Bildmitte verrät (von {@code HudTitleMixin} beantwortet). */
public interface HudTitles {
    /** Steht gerade ein großer Titel im Bild – oder wartet einer darauf? */
    boolean kingdomsatwar$hasTitle();
}
