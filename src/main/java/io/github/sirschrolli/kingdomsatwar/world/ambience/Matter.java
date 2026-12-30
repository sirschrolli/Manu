package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Woraus ein Block ist, soweit es fürs Hören zählt (seit 2.0): Worauf der Regen trommelt, ob eine Höhle gewachsen oder gemauert ist, wo ein
 * Vogel sitzt. Entschieden nach dem Namen des Blocks – so gilt es auch für alle Blöcke der Mod und anderer Mods – und nur einmal je Block.
 */
public enum Matter {
    AIR, ROCK, EARTH, SAND, SNOW, ICE, LEAVES, PLANT, WOOD, GLASS, METAL, WOOL, MASONRY, LIQUID;

    private static final Map<Block, Matter> KNOWN = new ConcurrentHashMap<>();
    private static final Pattern ICY = Pattern.compile("(^|_)(ice|icicle|glacier)($|_)");
    private static final Pattern CLOTH = Pattern.compile("wool|carpet|(^|_)bed$|banner|curtain|cushion|tent");
    private static final Pattern WORKED = Pattern.compile("brick|polished|chiseled|smooth_(?!basalt)|(^|_)cut_|tile|pillar|concrete$|glazed|quartz_b|purpur|prismarine|mosaic|"
            + "cobble|(^|_)(slab|stairs|wall)$|plaster|marble");
    private static final Pattern TIMBER = Pattern.compile("plank|(^|_)log$|(^|_)wood$|(^|_)stem$|hyphae|fence|door|barrel|shelf|bamboo_block|chest|table|loom|sign|ladder|scaffold|"
            + "beam|crate|composter|lectern");
    private static final Pattern METALLIC = Pattern.compile("iron_|gold_b|copper|netherite|steel|chain|anvil|(^|_)bell$|lantern|rail|hopper|cauldron|bars$|metal");
    private static final Pattern LOOSE = Pattern.compile("(^|_)sand$|gravel|soul_soil|powder|(^|_)ash|dust|dune");
    private static final Pattern SOIL = Pattern.compile("dirt|mud$|muddy|grass_block|podzol|mycelium|farmland|moss|clay|rooted|nylium|sculk|soil|peat|turf|path$|loam|mushroom_block|wart_block|"
            + "shroomlight|resin");

    /** Gewachsen, nicht gebaut? */
    public boolean natural() {
        return switch (this) {
            case ROCK, EARTH, SAND, SNOW, ICE, LEAVES, PLANT -> true;
            default -> false;
        };
    }

    public static Matter of(BlockState state) {
        if (state.isAir()) {
            return AIR;
        }
        return KNOWN.computeIfAbsent(state.getBlock(), Matter::judge);
    }

    private static Matter judge(Block block) {
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (name.equals("water") || name.equals("lava") || name.contains("bubble_column")) {
            return LIQUID;
        }
        if (name.endsWith("_ore") || name.startsWith("raw_") && name.endsWith("_block")) {
            return ROCK;
        }
        if (name.contains("leaves")) {
            return LEAVES;
        }
        if (block instanceof VegetationBlock) {
            return PLANT;
        }
        if (name.contains("glass")) {
            return GLASS;
        }
        if (name.contains("snow")) {
            return SNOW;
        }
        if (CLOTH.matcher(name).find()) {
            return WOOL;
        }
        if (WORKED.matcher(name).find()) {
            return MASONRY;
        }
        if (ICY.matcher(name).find()) {
            return ICE;
        }
        if (TIMBER.matcher(name).find()) {
            return WOOD;
        }
        if (METALLIC.matcher(name).find()) {
            return METAL;
        }
        if (LOOSE.matcher(name).find()) {
            return SAND;
        }
        if (SOIL.matcher(name).find()) {
            return EARTH;
        }
        if (name.contains("vine") || name.contains("kelp") || name.contains("coral") || name.contains("cactus") || name.contains("root") || name.contains("bamboo")
                || name.contains("sugar_cane")) {
            return PLANT;
        }
        // Stein in all seinen Arten; was sich gar nicht einordnen lässt, gilt als gebaut
        return name.contains("stone") || name.contains("slate") || name.contains("granite") || name.contains("diorite") || name.contains("andesite") || name.contains("tuff")
                || name.contains("calcite") || name.contains("basalt") || name.contains("netherrack") || name.contains("obsidian") || name.contains("amethyst")
                || name.contains("terracotta") || name.contains("magma") || name.equals("bedrock") || name.contains("rock") || name.contains("crystal")
                || name.contains("sulfur") || name.contains("quartz") || name.contains("shale") ? ROCK : MASONRY;
    }
}
