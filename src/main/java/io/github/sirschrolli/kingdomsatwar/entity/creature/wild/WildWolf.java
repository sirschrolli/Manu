package io.github.sirschrolli.kingdomsatwar.entity.creature.wild;

import io.github.sirschrolli.kingdomsatwar.entity.ReplacesVanilla;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimals;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmSheep;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Hare;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.EventHooks;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.animal.wolf.WolfVariant;
import net.minecraft.world.entity.animal.wolf.WolfVariants;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Wolf – ersetzt den Vanilla-Wolf. Sechs Arten: Grauwolf in den Wäldern, Polarwolf im Schnee, Schwarz- und Timberwolf
 * in den alten Taigas, Steppenwolf in Savanne und Tafelbergen, Rotwolf im Dschungel. Sitzen, Halsband, Wolfspanzer, Rudel und Jagd
 * wie bei Vanilla – gejagt werden auch die eigenen Schafe, Hasen und Füchse. Zähmen (seit 1.0 Beta 5, beim Testen gewünscht): Jeder
 * Wolf braucht seit 1.1 10 bis 20 Knochen (zufällig, gespeichert), jeder Knochen zählt; beim letzten ist er zahm.
 */
public class WildWolf extends Wolf implements ReplacesVanilla {
    public enum Breed implements FarmAnimals.Breed { GRAU, POLAR, SCHWARZ, TIMBER, STEPPE, ROT }

    /** So viele Knochen braucht ein Wolf mindestens und höchstens, bis er zahm ist (bis 1.0 waren es 5 bis 10; wer schon gefüttert ist, behält seine Zahl). */
    public static final int MIN_BONES = 10;
    public static final int MAX_BONES = 20;

    private static final EntityDataAccessor<Integer> DATA_BREED =
            SynchedEntityData.defineId(WildWolf.class, EntityDataSerializers.INT);
    /** Wie viele Knochen dieser Wolf braucht (0: noch nicht ausgewürfelt) und wie viele er schon bekam. */
    private int bonesNeeded;
    private int bonesFed;

    public WildWolf(EntityType<? extends WildWolf> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes();
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // Vanilla jagt nur Vanilla-Schafe, -Kaninchen und -Füchse
        this.targetSelector.addGoal(5, new NonTameRandomTargetGoal<>(this, Animal.class, false,
                (target, level) -> target instanceof FarmSheep || target instanceof Hare || target instanceof WildFox));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BREED, 0);
    }

    public Breed getBreed() {
        return FarmAnimals.byId(Breed.values(), this.entityData.get(DATA_BREED));
    }

    public void setBreed(Breed breed) {
        this.entityData.set(DATA_BREED, breed.ordinal());
    }

    public static Breed breedFor(Holder<Biome> biome, RandomSource random) {
        if (WildAnimals.snowy(biome)) {
            return FarmAnimals.pick(random, 80, 20) == 0 ? Breed.POLAR : Breed.GRAU;
        }
        if (biome.is(Biomes.OLD_GROWTH_PINE_TAIGA)) {
            return FarmAnimals.pick(random, 60, 40) == 0 ? Breed.SCHWARZ : Breed.TIMBER;
        }
        if (biome.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA)) {
            return FarmAnimals.pick(random, 70, 30) == 0 ? Breed.TIMBER : Breed.SCHWARZ;
        }
        if (WildAnimals.taiga(biome)) {
            return FarmAnimals.pick(random, 60, 40) == 0 ? Breed.GRAU : Breed.TIMBER;
        }
        if (WildAnimals.savanna(biome) || WildAnimals.badlands(biome) || WildAnimals.desert(biome)) {
            return Breed.STEPPE;
        }
        if (WildAnimals.jungle(biome) || WildAnimals.wetlands(biome)) {
            return Breed.ROT;
        }
        return Breed.GRAU;
    }

    /** Rasse eines umgewandelten Vanilla-Wolfs nach seiner Fellvariante. */
    public static Breed fromVanilla(Holder<WolfVariant> variant) {
        if (variant.is(WolfVariants.SNOWY) || variant.is(WolfVariants.ASHEN)) {
            return Breed.POLAR;
        }
        if (variant.is(WolfVariants.BLACK)) {
            return Breed.SCHWARZ;
        }
        if (variant.is(WolfVariants.CHESTNUT)) {
            return Breed.TIMBER;
        }
        if (variant.is(WolfVariants.SPOTTED) || variant.is(WolfVariants.STRIPED)) {
            return Breed.STEPPE;
        }
        if (variant.is(WolfVariants.RUSTY)) {
            return Breed.ROT;
        }
        return Breed.GRAU;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.setBreed(breedFor(level.getBiome(this.blockPosition()), WildAnimals.herd(this.blockPosition(), 31)));
        return data;
    }

    /**
     * Ein Knochen für einen wilden Wolf (seit 1.0 Beta 5): kein Glück mehr wie bei Vanilla (jeder dritte), sondern eine feste Zahl Knochen –
     * jeder zählt, beim letzten ist er zahm (Herzen), davor Rauch wie sonst.
     */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.level().isClientSide() || this.isTame() || !stack.is(Items.BONE) || this.isAngry()) {
            return super.mobInteract(player, hand);
        }
        stack.consume(1, player);
        if (this.bonesNeeded <= 0) {
            this.bonesNeeded = MIN_BONES + this.random.nextInt(MAX_BONES - MIN_BONES + 1);
        }
        this.bonesFed++;
        if (this.bonesFed >= this.bonesNeeded && !EventHooks.onAnimalTame(this, player)) {
            this.tame(player);
            this.navigation.stop();
            this.setTarget(null);
            this.setOrderedToSit(true);
            this.level().broadcastEntityEvent(this, (byte) 7);
        } else {
            this.level().broadcastEntityEvent(this, (byte) 6);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Für Tests: wie viele Knochen dieser Wolf braucht (0: noch nicht ausgewürfelt) und wie viele er schon bekam. */
    public int bonesNeeded() {
        return this.bonesNeeded;
    }

    public int bonesFed() {
        return this.bonesFed;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Breed", this.getBreed().id());
        if (this.bonesNeeded > 0) {
            output.putInt("BonesNeeded", this.bonesNeeded);
            output.putInt("BonesFed", this.bonesFed);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setBreed(FarmAnimals.byName(Breed.values(), input.getStringOr("Breed", "grau"), Breed.GRAU));
        this.bonesNeeded = input.getIntOr("BonesNeeded", 0);
        this.bonesFed = input.getIntOr("BonesFed", 0);
    }

    @Override
    public @Nullable WildWolf getBreedOffspring(ServerLevel level, AgeableMob partner) {
        WildWolf pup = ModEntities.WOLF.get().create(level, EntitySpawnReason.BREEDING);
        if (pup != null && partner instanceof Wolf other) {
            Breed otherBreed = other instanceof WildWolf wolf ? wolf.getBreed() : this.getBreed();
            pup.setBreed(FarmAnimals.inherit(this.random, this.getBreed(), otherBreed,
                    breedFor(level.getBiome(this.blockPosition()), this.random)));
            if (this.isTame()) {
                pup.setOwnerReference(this.getOwnerReference());
                pup.setTame(true, true);
                pup.setComponent(DataComponents.WOLF_COLLAR, DyeColor.getMixedColor(level, this.getCollarColor(), other.getCollarColor()));
            }
            pup.setComponent(DataComponents.WOLF_SOUND_VARIANT, WolfSoundVariants.pickRandomSoundVariant(this.registryAccess(), this.random));
        }
        return pup;
    }

    @Override
    protected Component getTypeName() {
        return FarmAnimals.typeName(this.getType(), this.getBreed());
    }
}
