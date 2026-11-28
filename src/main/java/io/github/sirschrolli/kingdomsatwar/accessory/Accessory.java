package io.github.sirschrolli.kingdomsatwar.accessory;

import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.ARMOR;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.ARMOR_TOUGHNESS;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.ATTACK_DAMAGE;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.ATTACK_KNOCKBACK;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.ATTACK_SPEED;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.BLOCK_BREAK_SPEED;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.BLOCK_REACH;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.BURNING_TIME;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.ENTITY_REACH;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.FALL_DAMAGE;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.FIRE_DAMAGE;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.JUMP_STRENGTH;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.KNOCKBACK_RESISTANCE;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.LIFESTEAL;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.LUCK;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.MAGNET;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.MAX_HEALTH;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.MOVEMENT_SPEED;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.NIGHT_VISION;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.OXYGEN;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.REGENERATION;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.SAFE_FALL;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.STEP_HEIGHT;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.SUBMERGED_MINING;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.SWIM_SPEED;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.THORNS;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.Rarity;

/**
 * Das Zubehör (seit 2.0): acht Ringe, sieben Amulette, sechs Armreife und fünf Gürtel. Jedes Teil hat feste Wirkungen; zwei
 * gleiche Teile wirken nur einmal – Kombinationen verschiedener Teile summieren sich.
 */
public enum Accessory {
    // --- Ringe ---
    STRENGTH_RING("strength_ring", AccessorySlot.RING, Rarity.UNCOMMON, ATTACK_DAMAGE, 1.5),
    LIFE_RING("life_ring", AccessorySlot.RING, Rarity.UNCOMMON, MAX_HEALTH, 4.0),
    SWIFTNESS_RING("swiftness_ring", AccessorySlot.RING, Rarity.RARE, MOVEMENT_SPEED, 0.10),
    WARDING_RING("warding_ring", AccessorySlot.RING, Rarity.UNCOMMON, ARMOR, 2.0),
    MINER_RING("miner_ring", AccessorySlot.RING, Rarity.UNCOMMON, BLOCK_BREAK_SPEED, 0.30),
    FORTUNE_RING("fortune_ring", AccessorySlot.RING, Rarity.UNCOMMON, LUCK, 2.0),
    REACH_RING("reach_ring", AccessorySlot.RING, Rarity.RARE, BLOCK_REACH, 1.5, ENTITY_REACH, 1.0),
    VAMPIRE_RING("vampire_ring", AccessorySlot.RING, Rarity.RARE, LIFESTEAL, 0.10),
    // --- Amulette ---
    EMBER_AMULET("ember_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, FIRE_DAMAGE, -0.5, BURNING_TIME, -0.5),
    TIDE_AMULET("tide_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, OXYGEN, 2.0, SUBMERGED_MINING, 0.8),
    MOON_AMULET("moon_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, NIGHT_VISION, 1.0),
    HEART_AMULET("heart_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, REGENERATION, 1.0),
    SUMMIT_AMULET("summit_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, STEP_HEIGHT, 0.5),
    FEATHER_AMULET("feather_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, SAFE_FALL, 4.0, FALL_DAMAGE, -0.4),
    CHAOS_AMULET("chaos_amulet", AccessorySlot.NECKLACE, Rarity.RARE, ATTACK_DAMAGE, 2.0, ATTACK_SPEED, 0.10, ARMOR, -3.0),
    // --- Armreife ---
    FORCE_BRACELET("force_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, ATTACK_KNOCKBACK, 0.5),
    STEADFAST_BRACELET("steadfast_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, KNOCKBACK_RESISTANCE, 0.3),
    BULWARK_BRACELET("bulwark_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, ARMOR_TOUGHNESS, 2.0),
    QUICK_BRACELET("quick_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, ATTACK_SPEED, 0.10),
    MAGNET_BRACELET("magnet_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, MAGNET, 7.0),
    THORN_BRACELET("thorn_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, THORNS, 0.25),
    // --- Gürtel ---
    TRAVELER_BELT("traveler_belt", AccessorySlot.BELT, Rarity.UNCOMMON, MOVEMENT_SPEED, 0.06, SAFE_FALL, 2.0),
    POWER_BELT("power_belt", AccessorySlot.BELT, Rarity.UNCOMMON, ATTACK_DAMAGE, 1.0, KNOCKBACK_RESISTANCE, 0.1),
    LEAPER_BELT("leaper_belt", AccessorySlot.BELT, Rarity.UNCOMMON, JUMP_STRENGTH, 0.10, SAFE_FALL, 3.0),
    SWIMMER_BELT("swimmer_belt", AccessorySlot.BELT, Rarity.UNCOMMON, SWIM_SPEED, 0.5, OXYGEN, 1.0),
    VITALITY_BELT("vitality_belt", AccessorySlot.BELT, Rarity.UNCOMMON, MAX_HEALTH, 6.0);

    private final String id;
    private final AccessorySlot slot;
    private final Rarity rarity;
    private final Map<AccessoryStat, Double> stats;

    Accessory(String id, AccessorySlot slot, Rarity rarity, Object... stats) {
        this.id = id;
        this.slot = slot;
        this.rarity = rarity;
        EnumMap<AccessoryStat, Double> map = new EnumMap<>(AccessoryStat.class);
        for (int i = 0; i < stats.length; i += 2) {
            map.put((AccessoryStat) stats[i], ((Number) stats[i + 1]).doubleValue());
        }
        this.stats = Collections.unmodifiableMap(map);
    }

    /** Name des Gegenstands (ohne Namensraum). */
    public String id() {
        return this.id;
    }

    public AccessorySlot slot() {
        return this.slot;
    }

    public Rarity rarity() {
        return this.rarity;
    }

    /** Die Wirkungen dieses Teils (in der Reihenfolge von {@link AccessoryStat}). */
    public Map<AccessoryStat, Double> stats() {
        return this.stats;
    }
}
