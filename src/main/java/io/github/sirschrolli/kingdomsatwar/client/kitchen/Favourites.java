package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Die Lieblingsgerichte im Kochbuch (2.0): für alle Welten dieselben, in {@code config/kingdomsatwar/lieblingsgerichte.txt}, je Zeile eines. */
final class Favourites {
    private static @Nullable Set<String> ids;

    private Favourites() {}

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("kingdomsatwar").resolve("lieblingsgerichte.txt");
    }

    private static Set<String> ids() {
        if (ids == null) {
            ids = new LinkedHashSet<>();
            try {
                if (Files.isRegularFile(file())) {
                    for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                        if (!line.isBlank()) {
                            ids.add(line.strip());
                        }
                    }
                }
            } catch (IOException e) {
                KingdomsAtWar.LOGGER.warn("Die Lieblingsgerichte lassen sich nicht lesen", e);
            }
        }
        return ids;
    }

    static boolean is(String dish) {
        return ids().contains(dish);
    }

    static int count() {
        return ids().size();
    }

    static void toggle(String dish) {
        if (!ids().remove(dish)) {
            ids().add(dish);
        }
        try {
            Files.createDirectories(file().getParent());
            Files.write(file(), ids(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            KingdomsAtWar.LOGGER.warn("Die Lieblingsgerichte lassen sich nicht speichern", e);
        }
    }
}
