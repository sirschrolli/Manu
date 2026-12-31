package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter;
import java.util.UUID;
import net.minecraft.network.chat.Component;

/** Wie ein wilder Drache heißt (seit 2.0): ein Name nach seiner Art, dazu ein Beiname nach seinem Wesen – beides steht mit seiner Kennung fest. */
public final class WildNames {
    /** So viele Namen hat jede Art. */
    public static final int NAMES = 8;

    private WildNames() {}

    public static int index(UUID id) {
        long mixed = (id.getMostSignificantBits() ^ id.getLeastSignificantBits() * 17L) * 0xD1B54A32D192ED03L;
        return (int) Math.floorMod(mixed >>> 27, (long) NAMES);
    }

    public static String nameKey(DragonBreed breed, int index) {
        return "dragon.kingdomsatwar.wild.name." + breed.id() + "." + index;
    }

    public static String epithetKey(DragonCharacter character) {
        return "dragon.kingdomsatwar.wild.epithet." + character.getSerializedName();
    }

    /** „Aschzahn der Grimmige“. */
    public static Component of(DragonBreed breed, UUID id) {
        return Component.translatable("dragon.kingdomsatwar.wild.full", Component.translatable(nameKey(breed, index(id))),
                Component.translatable(epithetKey(DragonCharacter.of(id))));
    }
}
