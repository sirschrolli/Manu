package io.github.sirschrolli.kingdomsatwar.gardens;

import io.github.sirschrolli.kingdomsatwar.network.HerbariumPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Für Prüfungen und Vorführungen: an die Gärten heran, ohne dass im Spiel jemand dürfte (seit 2.0). */
public final class GardenTestAccess {
    private GardenTestAccess() {}

    public static Vec3 at(Garden garden, double x, double y, double z) {
        return garden.site.at(x, y, z);
    }

    public static void fill(Garden garden, List<Bloom> blooms, String... names) {
        int i = 0;
        for (Bloom bloom : blooms) {
            String name = names.length == 0 ? "" : names[i++ % names.length];
            garden.fill(List.of(bloom), new GardenBook.Giver(UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name));
        }
    }

    /** Diese Blume ist von ihm. */
    public static void credit(Garden garden, Bloom bloom, ServerPlayer player) {
        garden.fill(List.of(bloom), new GardenBook.Giver(player.getUUID(), player.getGameProfile().name()));
    }

    public static void give(Garden garden, ServerPlayer player, Bloom bloom) {
        garden.talks(player, 0);
        garden.receive(player, bloom);
    }

    public static boolean planting(Garden garden) {
        return garden.planting();
    }

    public static boolean has(Garden garden, Bloom bloom) {
        return GardenBook.of(garden.level.getServer()).grown(garden.id).containsKey(bloom);
    }

    public static void order(Garden garden, Bloom bloom, boolean smells) {
        garden.order(bloom, smells);
    }

    public static void clear(Garden garden) {
        garden.clear();
    }

    public static void stand(Garden garden, Vec3 at, float yaw) {
        GardenerEntity who = garden.gardener();
        if (who != null) {
            who.halt();
            who.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            who.setYBodyRot(yaw);
            who.setYHeadRot(yaw);
        }
    }

    public static boolean present(ServerPlayer giver, ItemStack stack, LivingEntity whom) {
        return GardenGifts.give(giver, stack, whom);
    }

    public static boolean bouquetToday(ServerLevel level, UUID player, long day) {
        return GardenBook.of(level.getServer()).bouquetToday(player, day);
    }

    public static boolean crowned(ServerLevel level, UUID player) {
        return GardenBook.of(level.getServer()).crowned(player);
    }

    /** Das Herbarium, wie es der Bildschirm bekäme. */
    public static HerbariumPayload book(Garden garden) {
        List<String> givers = new ArrayList<>();
        for (Bloom bloom : Bloom.ALL) {
            GardenBook.Giver giver = GardenBook.of(garden.level.getServer()).grown(garden.id).get(bloom);
            givers.add(giver == null ? "" : giver.name());
        }
        return new HerbariumPayload(givers);
    }
}
