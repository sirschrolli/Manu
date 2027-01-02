package io.github.sirschrolli.kingdomsatwar.trapping;

import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimals;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Hare;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildAnimals;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildFox;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Trapping;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * Was in einer Falle sitzt (seit 3.7.6): ein Hase – Feldhase, im Schnee der weiße Schneehase, in der Wärme der Wüstenhase – oder ein
 * Fuchs, so wie er in dieser Gegend lebt (Rotfuchs, selten der Silberfuchs, im Schnee der Polarfuchs, in Wüste und Tafelbergen der
 * Wüstenfuchs). Hasen gehen in Schlingen und in Kastenfallen mit Grünzeug, Füchse nur in Kastenfallen mit Beeren.
 */
public enum Prey implements StringRepresentable {
    NONE(null, null),
    FIELD_HARE(Hare.Breed.FELDHASE, null),
    SNOW_HARE(Hare.Breed.SCHNEEHASE, null),
    DESERT_HARE(Hare.Breed.WUESTENHASE, null),
    RED_FOX(null, WildFox.Breed.ROT),
    SILVER_FOX(null, WildFox.Breed.SILBER),
    ARCTIC_FOX(null, WildFox.Breed.POLAR),
    DESERT_FOX(null, WildFox.Breed.WUESTE);

    private final Hare.@Nullable Breed hare;
    private final WildFox.@Nullable Breed fox;

    Prey(Hare.@Nullable Breed hare, WildFox.@Nullable Breed fox) {
        this.hare = hare;
        this.fox = fox;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public boolean hare() {
        return this.hare != null;
    }

    public boolean fox() {
        return this.fox != null;
    }

    /** Der Hase, der hier lebt: im Schnee der Schneehase, in der Wärme der Wüstenhase, sonst der Feldhase. */
    public static Prey hareFor(Holder<Biome> biome) {
        if (WildAnimals.snowy(biome) || biome.is(BiomeTags.SPAWNS_WHITE_RABBITS)) {
            return SNOW_HARE;
        }
        if (FarmAnimals.warm(biome) || WildAnimals.desert(biome) || WildAnimals.badlands(biome)) {
            return DESERT_HARE;
        }
        return FIELD_HARE;
    }

    /** Ein echter Hase, der in die Schlinge läuft (der Mordshase zerreißt sie – {@link #NONE}). */
    public static Prey of(Hare.Breed breed) {
        return switch (breed) {
            case SCHNEEHASE -> SNOW_HARE;
            case WUESTENHASE -> DESERT_HARE;
            case MORDSHASE -> NONE;
            default -> FIELD_HARE;
        };
    }

    /** Der Fuchs, der hier lebt (wie bei den wilden Füchsen: der Silberfuchs ist selten). */
    public static Prey foxFor(Holder<Biome> biome, RandomSource random) {
        return switch (WildFox.breedFor(biome, random)) {
            case ROT -> RED_FOX;
            case SILBER -> SILVER_FOX;
            case POLAR -> ARCTIC_FOX;
            case WUESTE -> DESERT_FOX;
        };
    }

    /** Das Fell dieses Fuchses (bei Hasen und ohne Fang nichts). */
    public ItemStack pelt() {
        return switch (this) {
            case RED_FOX -> new ItemStack(Trapping.FOX_PELT.get());
            case SILVER_FOX -> new ItemStack(Trapping.SILVER_FOX_PELT.get());
            case ARCTIC_FOX -> new ItemStack(Trapping.ARCTIC_FOX_PELT.get());
            case DESERT_FOX -> new ItemStack(Trapping.DESERT_FOX_PELT.get());
            default -> ItemStack.EMPTY;
        };
    }

    /**
     * Was der Fang hergibt: ein Hase {@code meat} rohes Kaninchen und ein Fell (selten eine Hasenpfote), ein Fuchs sein Fell. Die Pfote
     * kommt mit einer Chance von eins zu {@code foot}.
     */
    public List<ItemStack> loot(RandomSource random, int meat, int foot) {
        List<ItemStack> items = new ArrayList<>();
        if (this.hare()) {
            items.add(new ItemStack(Items.RABBIT, meat));
            items.add(new ItemStack(Items.RABBIT_HIDE));
            if (random.nextInt(foot) == 0) {
                items.add(new ItemStack(Items.RABBIT_FOOT));
            }
        } else if (this.fox()) {
            items.add(this.pelt());
        }
        return items;
    }

    /** Lässt den Fang lebend frei, vor der Falle (in Blickrichtung {@code front}); gibt das Tier zurück. */
    public @Nullable Entity release(ServerLevel level, BlockPos pos, Direction front) {
        Entity animal = null;
        if (this.hare != null) {
            Hare hare = ModEntities.HARE.get().create(level, EntitySpawnReason.TRIGGERED);
            if (hare != null) {
                hare.setBreed(this.hare);
                animal = hare;
            }
        } else if (this.fox != null) {
            WildFox fox = ModEntities.FOX.get().create(level, EntitySpawnReason.TRIGGERED);
            if (fox != null) {
                fox.setBreed(this.fox);
                animal = fox;
            }
        }
        if (animal == null) {
            return null;
        }
        BlockPos out = pos.relative(front);
        if (!level.getBlockState(out).getCollisionShape(level, out).isEmpty()) {
            out = pos.above();      // vor der Tür ist kein Platz: es springt oben heraus
        }
        float yaw = front.toYRot();
        animal.snapTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, yaw, 0.0f);
        animal.setYHeadRot(yaw);
        level.addFreshEntity(animal);
        return animal;
    }
}
