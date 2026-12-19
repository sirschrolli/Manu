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
 * gleiche Teile wirken nur einmal – Kombinationen verschiedener Teile summieren sich. Dazu kommen sieben Relikte (episch, ohne
 * Rezept): Jeder Hüter eines Wunders der Dimensionen trägt eines und lässt es manchmal fallen.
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
    // seit 2.4.0: aus den Splittern des Blutmonds
    BLOOD_MOON_AMULET("blood_moon_amulet", AccessorySlot.NECKLACE, Rarity.RARE, ATTACK_DAMAGE, 1.5, LIFESTEAL, 0.05),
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
    VITALITY_BELT("vitality_belt", AccessorySlot.BELT, Rarity.UNCOMMON, MAX_HEALTH, 6.0),
    // --- Relikte: die Beute der Hüter der Wunder (episch, ohne Rezept) ---
    JAILER_BRACELET("jailer_bracelet", AccessorySlot.BRACELET, Rarity.EPIC, ATTACK_DAMAGE, 1.5, KNOCKBACK_RESISTANCE, 0.2, FIRE_DAMAGE, -0.25),
    CHORUS_RING("chorus_ring", AccessorySlot.RING, Rarity.EPIC, MOVEMENT_SPEED, 0.08, SAFE_FALL, 4.0, ENTITY_REACH, 0.5),
    ARCHIVIST_AMULET("archivist_amulet", AccessorySlot.NECKLACE, Rarity.EPIC, BLOCK_REACH, 1.0, LUCK, 2.0, NIGHT_VISION, 1.0),
    BEACON_RING("beacon_ring", AccessorySlot.RING, Rarity.EPIC, ATTACK_SPEED, 0.12, MOVEMENT_SPEED, 0.05),
    CHAIN_BELT("chain_belt", AccessorySlot.BELT, Rarity.EPIC, ARMOR, 2.0, ARMOR_TOUGHNESS, 2.0, KNOCKBACK_RESISTANCE, 0.15),
    CAPTAIN_AMULET("captain_amulet", AccessorySlot.NECKLACE, Rarity.EPIC, OXYGEN, 3.0, SWIM_SPEED, 0.6, SUBMERGED_MINING, 1.0),
    ROSE_BRACELET("rose_bracelet", AccessorySlot.BRACELET, Rarity.EPIC, MAX_HEALTH, 4.0, THORNS, 0.3),
    // --- Dungeonbeute (seit 3.2.5): nur in den Dungeons zu finden; was sie besonders macht, steht bei dungeon.spoils.SpoilsEvents ---
    /** Fallenfinder-Amulett: im Dungeon leuchten alle Fallen ringsum auf. */
    TRAP_FINDER_AMULET("trap_finder_amulet", AccessorySlot.NECKLACE, Rarity.EPIC, SAFE_FALL, 2.0),
    /** Ring der Spiegelbilder: wer getroffen wird, dem springt manchmal ein Spiegelbild zur Seite und kämpft für ihn. */
    MIRROR_RING("mirror_ring", AccessorySlot.RING, Rarity.EPIC, MAX_HEALTH, 2.0),
    /** Talisman der Wahrheit: verrät den Fluch oder Segen eines Dungeons und schwächt Flüche ab. */
    TRUTH_TALISMAN("truth_talisman", AccessorySlot.NECKLACE, Rarity.EPIC, LUCK, 1.0),
    // seit 3.2.7: je Dungeonart ein Kleinod – es liegt nur in den Dungeons seiner Art
    /** Ring der Totenwache (Gruft): Untote treffen dich um ein Drittel schwächer. */
    DEATHWATCH_RING("deathwatch_ring", AccessorySlot.RING, Rarity.EPIC, ARMOR, 1.0),
    /** Essenherz (Schmiede): Feuer hält sich kaum an dir; wer dich im Nahkampf trifft, fängt Feuer. */
    FORGE_HEART("forge_heart", AccessorySlot.NECKLACE, Rarity.EPIC, BURNING_TIME, -0.5, FIRE_DAMAGE, -0.25),
    /** Frostherz (Eis): Du erfrierst nie; wer dich im Nahkampf trifft, erstarrt halb. */
    FROST_HEART("frost_heart", AccessorySlot.NECKLACE, Rarity.EPIC, MOVEMENT_SPEED, 0.04),
    /** Tiefenperle (Versunkenes): im Wasser die Meereskraft – atmen, sehen und graben unter Wasser –, dazu schneller schwimmen. */
    ABYSS_PEARL("abyss_pearl", AccessorySlot.NECKLACE, Rarity.EPIC, SWIM_SPEED, 0.3),
    /**
     * Seit 3.3.3: Skarabäus-Amulett (Sandgrab): Blindheit wirkt nicht; bringt dich ein Treffer unter zwei Herzen, erwachst du neu
     * (Regeneration und ein Schild aus Gold – dann ruht der Skarabäus zwei Minuten).
     */
    SCARAB_AMULET("scarab_amulet", AccessorySlot.NECKLACE, Rarity.EPIC, MAX_HEALTH, 2.0),
    /**
     * Seit 3.3.4: Ring der Weberin (Spinnennest): Spinnennetze halten dich nicht auf, Gift wirkt nicht (außer von Bossen), und du fällst
     * sanfter – wie an einem Faden.
     */
    WEAVER_RING("weaver_ring", AccessorySlot.RING, Rarity.EPIC, SAFE_FALL, 4.0),
    /**
     * Seit 3.3.5: Myzelamulett (Pilzhöhle): +2 Leben; wer auf Erde, Moos, Myzel oder Gras steht, heilt langsam (das Geflecht unter ihm
     * nährt ihn), und Übelkeit wirkt nicht (außer von Bossen).
     */
    MYCEL_AMULET("mycel_amulet", AccessorySlot.NECKLACE, Rarity.EPIC, MAX_HEALTH, 2.0),
    /**
     * Seit 3.3.6: Taschenuhr (Uhrwerk), am Gürtel getragen: ein wenig schneller; trifft dich ein Gegner, bleibt um dich die Zeit
     * stehen – alle Feinde ringsum werden kurz fast reglos (dann braucht die Uhr eine halbe Minute, bis sie wieder aufgezogen ist).
     */
    POCKET_WATCH("pocket_watch", AccessorySlot.BELT, Rarity.EPIC, MOVEMENT_SPEED, 0.04);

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

    /** Ein Relikt: die Beute eines Hüters (episch); es hat kein Rezept und ist keine Belohnung der Gilde. */
    public boolean relic() {
        return this.rarity == Rarity.EPIC && !this.dungeon();
    }

    /** Dungeonbeute (seit 3.2.5): gibt es nur in den Dungeons – ohne Rezept, nicht als Belohnung, nicht als Glücksfund. */
    public boolean dungeon() {
        return switch (this) {
            case TRAP_FINDER_AMULET, MIRROR_RING, TRUTH_TALISMAN, DEATHWATCH_RING, FORGE_HEART, FROST_HEART, ABYSS_PEARL, SCARAB_AMULET,
                    WEAVER_RING, MYCEL_AMULET, POCKET_WATCH -> true;
            default -> false;
        };
    }

    /** Ohne Rezept und keine Belohnung: die Relikte und die Dungeonbeute. */
    public boolean special() {
        return this.relic() || this.dungeon();
    }

    /** Die Wirkungen dieses Teils (in der Reihenfolge von {@link AccessoryStat}). */
    public Map<AccessoryStat, Double> stats() {
        return this.stats;
    }
}
