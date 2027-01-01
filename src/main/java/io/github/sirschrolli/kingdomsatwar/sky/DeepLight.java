package io.github.sirschrolli.kingdomsatwar.sky;

import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * Das Restlicht im tiefen Urmeer (seit 2.0, nur im Spiel). Hinab zu den Gründen reicht kein Tag mehr; damit man dort trotzdem ahnt, wo Fels und Fische sind, und nicht
 * nur schwarze Scheiben sieht, schimmert alles ganz schwach in der Farbe des Wassers. Zuckt ein Blitzaal, liegt für einen Augenblick die ganze Gegend offen da. Wie
 * stark und in welcher Farbe, rechnet {@code client/sea/DeepSeaClient} jeden Tick aus.
 */
public final class DeepLight {
    private static volatile float amount;
    private static volatile float red;
    private static volatile float green;
    private static volatile float blue;

    private DeepLight() {}

    /** Ab jetzt dieses Licht; {@code strength} 0..1 mischt es mit dem der Welt. */
    public static void show(float strength, float r, float g, float b) {
        red = r;
        green = g;
        blue = b;
        amount = Math.clamp(strength, 0.0f, 1.0f);
    }

    /** Hängt die Schicht an die Umgebungswerte des Urmeers an (aufgerufen in {@code EnvironmentAttributeSystemMixin}). */
    public static void addLayers(EnvironmentAttributeSystem.Builder builder, Level level) {
        if (!level.isClientSide() || level.dimension() != UrmeerDimension.LEVEL) {
            return;
        }
        builder.addTimeBasedLayer(EnvironmentAttributes.AMBIENT_LIGHT_COLOR, (result, cacheTickId) -> {
            float k = amount;
            return k <= 0.0f ? result : new Vector3f(result).lerp(new Vector3f(red, green, blue), k);
        });
    }
}
