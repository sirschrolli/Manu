package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Moment;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Surroundings;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was die Klänge der Umgebung in diesem Tick wissen müssen (seit 2.0).
 *
 * @param level    die Welt
 * @param player   der Spieler
 * @param ear      sein Ohr (die Kamera)
 * @param ticks    Ticks, seit die Klänge laufen
 * @param profile  das Biom, in dem er steht
 * @param weights  alle Klangwelten, die gerade ineinander übergehen, mit ihrem Anteil
 * @param moment   Tageszeit, Jahreszeit, Wetter
 * @param land     was ringsum liegt
 * @param master   Lautstärke aus den Einstellungen, leiser im Kampf (0 bis 1)
 * @param exposure wie viel von draußen ankommt (1 im Freien)
 * @param buried   wie tief unter der Erde (0 bis 1)
 * @param altitude wie hoch über dem Land (0 bis 1)
 * @param water    Kopf unter Wasser (0 bis 1)
 * @param storm    Sand- oder Schneesturm um einen herum (0 bis 1)
 */
record Scene(ClientLevel level, LocalPlayer player, Vec3 ear, int ticks, @Nullable AmbienceProfile profile, Map<AmbienceProfile, Float> weights, Moment moment,
        Surroundings.View land, float master, float exposure, float buried, float altitude, float water, float storm) {
}
