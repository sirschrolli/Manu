package io.github.sirschrolli.kingdomsatwar.war.ruin;

import com.mojang.serialization.JsonOps;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/** Für Spieltests und Vorführungen: ein Haus niederbrennen, es wieder aufbauen, nachsehen, wer wo steht. */
public final class RuinTestAccess {
    private RuinTestAccess() {}

    /** Ein Dorf aus einem einzigen Haus, das eben abgebrannt ist. */
    public static Ruin burn(ServerLevel level, BoundingBox box, String kind) {
        Ruin ruin = new Ruin(box.getCenter(), "Testdorf", Realm.DORNFELS.id(), Realm.EISENMARK.id(), 0L);
        ruin.laid = true;
        ruin.any = true;
        Ruin.House house = new Ruin.House(box, kind);
        ruin.houses.add(house);
        Ruins.burn(level, ruin, house, List.of());
        return ruin;
    }

    /** Dieses Dorf der Welt brennt: sofort, auch wenn schon jemand dort war. */
    public static Ruin strike(ServerLevel level, VillageLocator.Found village, Realm victim, Realm foe) {
        return Ruins.strike(level, village, victim, foe, village.center(), true);
    }

    public static void look(ServerLevel level, Ruin ruin) {
        Ruins.look(level, ruin);
    }

    public static void supply(Ruin.House house) {
        System.arraycopy(house.need, 0, house.have, 0, house.have.length);
    }

    /** Ein Haus bekommt alles, was es braucht, von diesem Spieler. */
    public static void supply(Ruin ruin, Ruin.House house, UUID helper) {
        supply(house);
        ruin.helpers.merge(helper, 40, Integer::sum);
    }

    public static void build(ServerLevel level, Ruin ruin, Ruin.House house, int blocks) {
        Ruins.build(level, ruin, house, blocks);
    }

    /** Speichern und wieder laden. */
    public static Ruin reload(ServerLevel level, Ruin ruin) {
        var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var json = Ruin.CODEC.encodeStart(ops, ruin).getOrThrow();
        return Ruin.CODEC.parse(ops, json).getOrThrow();
    }

    /** Was an dieser Stelle stand (oder {@code null}: Dort brannte nichts). */
    public static @Nullable BlockState was(Ruin.House house, BlockPos pos) {
        return house.was.get(pos.asLong());
    }

    public static List<BlockPos> changed(Ruin.House house) {
        List<BlockPos> out = new ArrayList<>();
        for (long at : house.was.keySet()) {
            out.add(BlockPos.of(at));
        }
        return out;
    }

    public static void show(ServerPlayer player, Ruin ruin) {
        Ruins.show(player, ruin);
    }

    public static boolean talk(ServerPlayer player, DisplacedEntity who) {
        return who.role() == DisplacedEntity.Role.ELDER || who.role() == DisplacedEntity.Role.CARPENTER ? Ruins.talk(player, who) : Refugees.talk(player, who);
    }

    /** Flüchtlinge kommen in diese Siedlung, aus der Richtung von {@code origin}. */
    public static void refugees(ServerLevel level, io.github.sirschrolli.kingdomsatwar.economy.town.Town town, String village, BlockPos origin) {
        Refugees.arrive(level, Refugees.send(level, town, village, origin, Realm.DORNFELS.id(), Realm.EISENMARK.id(), 0L), town);
    }

    /** Zwei Kinder an dieser Stelle, {@code apart} Blöcke auseinander. */
    public static List<DisplacedEntity> kids(ServerLevel level, net.minecraft.world.phys.Vec3 at, double apart) {
        List<DisplacedEntity> out = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            DisplacedEntity kid = Ruins.person(level, DisplacedEntity.Role.CHILD, i == 0 ? "Liesl" : "Jost", i == 0, null, at.add(i * apart, 0.0, 0.0));
            out.add(kid);
        }
        return out;
    }

    public static boolean plays(DisplacedEntity kid) {
        return kid.plays();
    }

    /** So viele packen zusätzlich mit an. */
    public static void hands(Ruin ruin, int hands) {
        ruin.hands = hands;
    }
}
