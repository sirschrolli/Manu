package io.github.sirschrolli.kingdomsatwar.sky;

import java.util.function.Function;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Himmel und Licht einer Bilderfolge (seit 1.0 Beta 17): Solange das Intro läuft, bestimmt es selbst, welche Tageszeit und Stimmung über
 * dem Land liegt – Morgenrot, Finsternis, klarer Tag, Sonnenaufgang. Das geschieht nur auf dem eigenen Bildschirm; die Zeit der Welt
 * läuft unverändert weiter, und auf dem Server gibt es diese Schicht gar nicht.
 */
public final class StageSky {
    /**
     * Eine Stimmung: Himmel, Dunst, Wolken und Glut am Horizont (Farben, die beiden letzten mit Deckkraft), Stand der Sonne in Grad
     * (0 = Mittag, 90 = Untergang, 180 = Mitternacht, 270 = Aufgang), Helligkeit der Sterne, Farbe und Stärke des Tageslichts.
     */
    public record Look(int sky, int fog, int clouds, int horizon, float sun, float stars, int light, float brightness) {
        /** Auf dem Weg zu einer anderen Stimmung ({@code k} 0..1). */
        public Look toward(Look to, double k) {
            float f = (float) Mth.clamp(k, 0.0, 1.0);
            if (f <= 0.0f) {
                return this;
            }
            if (f >= 1.0f) {
                return to;
            }
            return new Look(ARGB.srgbLerp(f, this.sky, to.sky), ARGB.srgbLerp(f, this.fog, to.fog), ARGB.srgbLerp(f, this.clouds, to.clouds),
                    ARGB.srgbLerp(f, this.horizon, to.horizon), Mth.rotLerp(f, this.sun, to.sun), Mth.lerp(f, this.stars, to.stars),
                    ARGB.srgbLerp(f, this.light, to.light), Mth.lerp(f, this.brightness, to.brightness));
        }
    }

    private static volatile @Nullable Look current;
    private static volatile float amount;

    private StageSky() {}

    /** Zeigt diese Stimmung; {@code strength} 0..1 mischt sie mit dem, was die Welt gerade zeigt. */
    public static void show(Look look, double strength) {
        current = look;
        amount = (float) Mth.clamp(strength, 0.0, 1.0);
    }

    /** Wieder der Himmel der Welt. */
    public static void clear() {
        current = null;
        amount = 0.0f;
    }

    /** Hängt die Schicht an die Umgebungswerte jeder Welt im Spiel an (aufgerufen in {@code EnvironmentAttributeSystemMixin}). */
    public static void addLayers(EnvironmentAttributeSystem.Builder builder, Level level) {
        if (!level.isClientSide()) {
            return;
        }
        layer(builder, EnvironmentAttributes.SKY_COLOR, look -> ARGB.vector3fFromRGB24(look.sky()));
        layer(builder, EnvironmentAttributes.FOG_COLOR, look -> ARGB.vector3fFromRGB24(look.fog()));
        layer(builder, EnvironmentAttributes.CLOUD_COLOR, look -> ARGB.vector4fFromARGB32(look.clouds()));
        layer(builder, EnvironmentAttributes.SUNRISE_SUNSET_COLOR, look -> ARGB.vector4fFromARGB32(look.horizon()));
        layer(builder, EnvironmentAttributes.SUN_ANGLE, Look::sun);
        layer(builder, EnvironmentAttributes.MOON_ANGLE, look -> look.sun() + 180.0f);
        layer(builder, EnvironmentAttributes.STAR_BRIGHTNESS, Look::stars);
        layer(builder, EnvironmentAttributes.SKY_LIGHT_COLOR, look -> ARGB.vector3fFromRGB24(look.light()));
        layer(builder, EnvironmentAttributes.SKY_LIGHT_FACTOR, Look::brightness);
    }

    private static <Value> void layer(EnvironmentAttributeSystem.Builder builder, EnvironmentAttribute<Value> attribute, Function<Look, Value> value) {
        builder.addTimeBasedLayer(attribute, (result, cacheTickId) -> {
            Look look = current;
            float k = amount;
            if (look == null || k <= 0.0f) {
                return result;
            }
            Value target = value.apply(look);
            return k >= 1.0f ? target : attribute.type().stateChangeLerp().apply(k, result, target);
        });
    }
}
