package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import net.neoforged.neoforge.registries.datamaps.builtin.Transformable;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FireBlock;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.datamaps.builtin.Flammable;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

/**
 * Data Maps von NeoForge: welche Blöcke Feuer fangen und wie schnell sie abbrennen, was Werkzeuge mit den Blöcken der
 * Schattenwelt machen, und dass Papageien die eigenen Monster nachahmen und Dorfbewohner vor ihnen Abstand halten wie
 * vor den Vanilla-Monstern.
 */
public class ModDataMapProvider extends DataMapProvider {
    /** Wie Holzbretter: fängt schwer Feuer, brennt dann aber recht schnell ab. */
    private static final Flammable LIKE_PLANKS = new Flammable(FireBlock.IGNITE_HARD, FireBlock.BURN_MEDIUM);
    /** Wie Baumstämme: fängt schwer Feuer und brennt nur langsam ab. */
    private static final Flammable LIKE_LOGS = new Flammable(FireBlock.IGNITE_HARD, FireBlock.BURN_HARD);

    public ModDataMapProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider);
    }

    @Override
    protected void gather(HolderLookup.Provider provider) {
        var flammable = builder(NeoForgeDataMaps.FLAMMABLE);
        for (DeferredBlock<? extends Block> block : ModBlocks.woodenBlocks()) {
            flammable.add(block.key(), block == ModBlocks.TIMBER_BEAM ? LIKE_LOGS : LIKE_PLANKS, false);
        }
        // Uralter Hain: Urholz wie Stämme, Laub und Gestrüpp wie Laub
        flammable.add(ModBlocks.ANCIENT_LOG.key(), LIKE_LOGS, false);
        flammable.add(ModBlocks.GNARLED_ROOTS.key(), LIKE_LOGS, false);
        flammable.add(ModBlocks.ANCIENT_LEAVES.key(), new Flammable(FireBlock.IGNITE_EASY, FireBlock.BURN_EASY), false);
        flammable.add(ModBlocks.BRAMBLE.key(), new Flammable(FireBlock.IGNITE_INSTANT, FireBlock.BURN_INSTANT), false);
        // Schattenwelt: Holz und Laub brennen wie gewöhnliches
        for (var wood : java.util.List.of(ShadowBlocks.SHADOW_LOG, ShadowBlocks.SHADOW_WOOD, ShadowBlocks.STRIPPED_SHADOW_LOG,
                ShadowBlocks.STRIPPED_SHADOW_WOOD)) {
            flammable.add(wood.key(), LIKE_LOGS, false);
        }
        // (die Bretter samt Treppe und Stufe stecken schon in den Holz-Sets oben)
        for (var wood : java.util.List.of(ShadowBlocks.SHADOW_FENCE, ShadowBlocks.SHADOW_FENCE_GATE)) {
            flammable.add(wood.key(), LIKE_PLANKS, false);
        }
        flammable.add(ShadowBlocks.SHADOW_LEAVES.key(), new Flammable(FireBlock.IGNITE_EASY, FireBlock.BURN_EASY), false);
        // Enderholz (2.0)
        for (var wood : io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.logs()) {
            flammable.add(wood.key(), LIKE_LOGS, false);
        }
        for (var wood : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE_GATE)) {
            flammable.add(wood.key(), LIKE_PLANKS, false);
        }
        flammable.add(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LEAVES.key(), new Flammable(FireBlock.IGNITE_EASY, FireBlock.BURN_EASY), false);
        // Feenreich: Glimmerholz, Laub, Pilze und Dornen
        for (var wood : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.GLIMMERWOOD_LOG,
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.GLIMMERWOOD_WOOD,
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.STRIPPED_GLIMMERWOOD_LOG,
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.STRIPPED_GLIMMERWOOD_WOOD,
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_MUSHROOM_STEM)) {
            flammable.add(wood.key(), LIKE_LOGS, false);
        }
        for (var wood : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.GLIMMERWOOD_FENCE,
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.GLIMMERWOOD_FENCE_GATE)) {
            flammable.add(wood.key(), LIKE_PLANKS, false);
        }
        for (var leaves : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.ROSE_GLIMMER_LEAVES,
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.AZURE_GLIMMER_LEAVES,
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.THORN_HEDGE)) {
            flammable.add(leaves.key(), new Flammable(FireBlock.IGNITE_EASY, FireBlock.BURN_EASY), false);
        }
        flammable.add(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.THORNBRIAR.key(),
                new Flammable(FireBlock.IGNITE_INSTANT, FireBlock.BURN_INSTANT), false);
        // die Meereshölzer (0.92): an Land brennen sie wie gewöhnliches Holz
        for (io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.SeaWood sea : io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.ALL) {
            for (var wood : java.util.List.of(sea.log, sea.wood, sea.strippedLog, sea.strippedWood)) {
                flammable.add(wood.key(), LIKE_LOGS, false);
            }
            flammable.add(sea.fence.key(), LIKE_PLANKS, false);
            flammable.add(sea.fenceGate.key(), LIKE_PLANKS, false);
            flammable.add(sea.leaves.key(), new Flammable(FireBlock.IGNITE_EASY, FireBlock.BURN_EASY), false);
        }

        // Eigene Monster wie ihre Vanilla-Gegenstücke: Papageien ahmen sie nach, Dorfbewohner halten Abstand
        var imitations = builder(NeoForgeDataMaps.PARROT_IMITATIONS);
        net.neoforged.fml.util.ObfuscationReflectionHelper.<java.util.Map<net.minecraft.world.entity.EntityType<?>, net.minecraft.sounds.SoundEvent>,
                net.minecraft.world.entity.animal.parrot.Parrot>getPrivateValue(net.minecraft.world.entity.animal.parrot.Parrot.class, null,
                "MOB_SOUND_MAP").forEach((vanilla, sound) -> {
                    var ours = io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimalConversion.replacementType(vanilla);
                    if (ours != null) {
                        imitations.add(ours.builtInRegistryHolder(), new net.neoforged.neoforge.registries.datamaps.builtin.ParrotImitation(sound),
                                false);
                    }
                });
        var distances = builder(NeoForgeDataMaps.ACCEPTABLE_VILLAGER_DISTANCES);
        net.neoforged.fml.util.ObfuscationReflectionHelper.<com.google.common.collect.ImmutableMap<net.minecraft.world.entity.EntityType<?>, Float>,
                net.minecraft.world.entity.ai.sensing.VillagerHostilesSensor>getPrivateValue(
                net.minecraft.world.entity.ai.sensing.VillagerHostilesSensor.class, null, "ACCEPTABLE_DISTANCE_FROM_HOSTILES")
                .forEach((vanilla, distance) -> {
                    var ours = io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimalConversion.replacementType(vanilla);
                    if (ours != null) {
                        distances.add(ours.builtInRegistryHolder(),
                                new net.neoforged.neoforge.registries.datamaps.builtin.AcceptableVillagerDistance(distance), false);
                    }
                });

        // Werkzeuge: Axt entrindet Schattenholz, Hacke macht Ackerland, Schaufel einen Pfad
        var transform = builder(NeoForgeDataMaps.TRANSFORMABLES);
        transform.add(ShadowBlocks.SHADOW_LOG.key(), Transformable.stripping(ShadowBlocks.SHADOW_LOG.get(),
                ShadowBlocks.STRIPPED_SHADOW_LOG.get()), false);
        transform.add(ShadowBlocks.SHADOW_WOOD.key(), Transformable.stripping(ShadowBlocks.SHADOW_WOOD.get(),
                ShadowBlocks.STRIPPED_SHADOW_WOOD.get()), false);
        transform.add(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.GLIMMERWOOD_LOG.key(), Transformable.stripping(
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.GLIMMERWOOD_LOG.get(),
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.STRIPPED_GLIMMERWOOD_LOG.get()), false);
        transform.add(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.GLIMMERWOOD_WOOD.key(), Transformable.stripping(
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.GLIMMERWOOD_WOOD.get(),
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.STRIPPED_GLIMMERWOOD_WOOD.get()), false);
        for (io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.SeaWood sea : io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.ALL) {
            transform.add(sea.log.key(), Transformable.stripping(sea.log.get(), sea.strippedLog.get()), false);
            transform.add(sea.wood.key(), Transformable.stripping(sea.wood.get(), sea.strippedWood.get()), false);
        }
        for (var soil : java.util.List.of(ShadowBlocks.SHADOW_SOIL, ShadowBlocks.SHADOW_GRASS)) {
            Block block = soil.get();
            transform.add(soil.key(), new Transformable(java.util.Map.of(
                    net.minecraft.world.item.component.BlockTransformers.HOE,
                    Transformable.tilling(block, ShadowBlocks.SHADOW_FARMLAND.get()).transformers()
                            .get(net.minecraft.world.item.component.BlockTransformers.HOE),
                    net.minecraft.world.item.component.BlockTransformers.SHOVEL,
                    Transformable.flattening(block, ShadowBlocks.SHADOW_PATH.get()).transformers()
                            .get(net.minecraft.world.item.component.BlockTransformers.SHOVEL))), false);
        }
    }
}
