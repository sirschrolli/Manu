package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Die Drachenreiter der Reiche (seit 2.0): Ein Krieger im Schuppenpanzer kommt auf einem Drachen in Stahl, das Banner seines Reichs am Sattel. Der Drache stößt auf
 * die Feinde seines Reichs herab, sein Reiter schießt vom Rücken aus. Fällt der Drache, kämpft der Reiter zu Fuß weiter; fällt der Reiter, fliegt der Drache davon.
 */
public final class SkyRiders {
    private static final DragonBreed[] LESSER = {DragonBreed.FIRE, DragonBreed.ICE, DragonBreed.LIGHTNING, DragonBreed.NATURE, DragonBreed.EARTH, DragonBreed.WATER};

    private SkyRiders() {}

    /** Welche Drachen ein Reich züchtet. */
    public static DragonBreed breed(@Nullable Realm realm) {
        if (realm == null) {
            return DragonBreed.FIRE;
        }
        return switch (realm.id()) {
            case "eisenmark" -> DragonBreed.EARTH;
            case "rabenstein" -> DragonBreed.LIGHTNING;
            case "dornfels" -> DragonBreed.FIRE;
            case "silberau" -> DragonBreed.ICE;
            default -> LESSER[Math.floorMod(realm.id().hashCode() * 0x9E3779B9 >>> 7, LESSER.length)];
        };
    }

    /** Er bekommt seinen Drachen und sitzt auf; {@code aloft}: Er kommt geflogen, hoch über Wald und Feld (sonst steht er da, wo man ihn hinsetzt). */
    public static @Nullable DragonEntity saddleUp(ServerLevel level, RealmWarriorEntity rider, boolean aloft) {
        DragonEntity dragon = ModEntities.dragonType(breed(rider.realm())).create(level, EntitySpawnReason.MOB_SUMMONED);
        if (dragon == null) {
            return null;
        }
        dragon.applyStage(DragonStage.ADULT, false);
        dragon.wild().become(WildDragon.MOUNT);
        dragon.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(ModItems.DRAGON_SADDLE.get()));
        dragon.setItemSlot(EquipmentSlot.BODY, new ItemStack(ModItems.STEEL_DRAGON_ARMOR.get()));
        dragon.setDropChance(EquipmentSlot.SADDLE, 0.0f);
        dragon.setDropChance(EquipmentSlot.BODY, 0.0f);
        if (rider.realm() != null) {
            dragon.fly(rider.realm().banner(level.registryAccess()));
        }
        double y = rider.getY() + 0.5;
        if (aloft) {
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, rider.getBlockX(), rider.getBlockZ());
            if (rider.getY() > top - 12.0) {
                y = Math.max(y, top + 13.0 + rider.getRandom().nextInt(6));
            }
        }
        dragon.snapTo(rider.getX(), y, rider.getZ(), rider.getYRot(), 0.0f);
        dragon.yBodyRot = rider.getYRot();
        dragon.yHeadRot = rider.getYRot();
        level.addFreshEntity(dragon);
        rider.startRiding(dragon, true, false);
        if (dragon.level().noCollision(dragon, dragon.getBoundingBox().move(0.0, -1.2, 0.0))) {
            dragon.setFlying(true);
        } else {
            dragon.takeOff();
        }
        return dragon;
    }
}
