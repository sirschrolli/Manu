package io.github.sirschrolli.kingdomsatwar.accessory;

import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryOrigin.BOSS;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryOrigin.CRAFTED;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryOrigin.FOUND;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryOrigin.MERCHANT;
import static io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat.*;
import static io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.World.ABYSS;
import static io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.World.END;
import static io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.World.FAE;
import static io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.World.NETHER;
import static io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.World.OVERWORLD;
import static io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.World.SHADOW;
import static io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.World.URMEER;
import static io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.World.VOID;

import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.Rarity;
import org.jspecify.annotations.Nullable;

/**
 * Das Zubehör (seit 2.0): acht Ringe, sieben Amulette, sechs Armreife und fünf Gürtel. Jedes Teil hat feste Wirkungen; zwei
 * gleiche Teile wirken nur einmal – Kombinationen verschiedener Teile summieren sich. Dazu kommen sieben Relikte (episch, ohne
 * Rezept): Jeder Hüter eines Wunders der Dimensionen trägt eines und lässt es manchmal fallen.
 *
 * <p>Seit 1.0 Beta 11 (beim Testen gewünscht: „allgemein mehr Zubehör“) gibt es sechzig Teile mehr, aus jeder der acht Welten
 * Ringe, Amulette, Armreife und Gürtel aus ihren Erzen und Funden – reine Werte, dazu sechs neue Werte (Schwungschaden,
 * Abbaugeschick, Schleichtempo, Trittsicherheit, Schwerkraft, Standfestigkeit gegen Explosionen). Woher ein Teil kommt, sagt
 * {@link AccessoryOrigin}: die meisten von der Werkbank, je Welt zwei als seltener Fund in den Truhen ihrer Bauwerke, je Welt eines
 * als Beute ihres Bosses, vier beim Händler im Dorf. Dazu Meteorring und Meteoramulett aus Meteoreisen, mit besonderer Wirkung
 * (siehe {@link io.github.sirschrolli.kingdomsatwar.item.sky.MeteorGear}).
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
    // --- seit 2.0: von der Elster, der Anführerin der Diebesgilde, für den, der sie besiegt ---
    MAGPIE_RING("magpie_ring", AccessorySlot.RING, Rarity.EPIC, SNEAKING_SPEED, 0.5, MAGNET, 5.0, LUCK, 1.0),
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
    POCKET_WATCH("pocket_watch", AccessorySlot.BELT, Rarity.EPIC, MOVEMENT_SPEED, 0.04),

    // --- Meteoreisen (1.0 Beta 11): mit besonderer Wirkung, siehe item.sky.MeteorGear ---
    /** Meteorring: wer aus vier Blöcken oder höher landet, schlägt ein wie ein Meteorit; Stürze schaden ein Viertel weniger. */
    METEOR_RING("meteor_ring", AccessorySlot.RING, Rarity.RARE, CRAFTED, OVERWORLD, FALL_DAMAGE, -0.25),
    /** Meteoramulett: unter vier Herzen legt sich ein Sternenschild um den Träger (vier Herzen, zehn Sekunden; dann drei Minuten Ruhe). */
    METEOR_AMULET("meteor_amulet", AccessorySlot.NECKLACE, Rarity.RARE, CRAFTED, OVERWORLD, ARMOR, 1.0),

    // --- Mehr Zubehör (1.0 Beta 11): reine Werte, aus jeder Welt ---
    // Oberwelt: von der Werkbank, aus den Truhen, vom Raubritter, beim Händler
    HEWER_RING("hewer_ring", AccessorySlot.RING, Rarity.UNCOMMON, CRAFTED, OVERWORLD, MINING_EFFICIENCY, 2.0, BLOCK_BREAK_SPEED, 0.1),
    FENCER_AMULET("fencer_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, CRAFTED, OVERWORLD, SWEEPING, 0.25, ATTACK_SPEED, 0.05),
    HUNTER_BRACELET("hunter_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, CRAFTED, OVERWORLD, MOVEMENT_SPEED, 0.05, SNEAKING_SPEED, 0.3),
    RANGER_BELT("ranger_belt", AccessorySlot.BELT, Rarity.UNCOMMON, CRAFTED, OVERWORLD, MOVEMENT_SPEED, 0.04, SURE_FOOTED, 0.4),
    CROWN_JEWEL_RING("crown_jewel_ring", AccessorySlot.RING, Rarity.RARE, FOUND, OVERWORLD, MAX_HEALTH, 2.0, LUCK, 1.0, ARMOR, 1.0),
    KNIGHT_AMULET("knight_amulet", AccessorySlot.NECKLACE, Rarity.RARE, FOUND, OVERWORLD, ARMOR, 2.0, ARMOR_TOUGHNESS, 1.0, KNOCKBACK_RESISTANCE, 0.1),
    RAVEN_SIGNET("raven_signet", AccessorySlot.RING, Rarity.EPIC, BOSS, OVERWORLD, ATTACK_DAMAGE, 1.5, ARMOR_TOUGHNESS, 1.0, KNOCKBACK_RESISTANCE, 0.15),
    JADE_RING("jade_ring", AccessorySlot.RING, Rarity.UNCOMMON, MERCHANT, OVERWORLD, MAX_HEALTH, 2.0, MOVEMENT_SPEED, 0.03),
    AMBER_AMULET("amber_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, MERCHANT, OVERWORLD, LUCK, 1.5, BURNING_TIME, -0.2),
    SILVER_BRACELET("silver_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, MERCHANT, OVERWORLD, ARMOR, 1.0, KNOCKBACK_RESISTANCE, 0.1),
    MERCHANT_BELT("merchant_belt", AccessorySlot.BELT, Rarity.UNCOMMON, MERCHANT, OVERWORLD, MAGNET, 4.0, LUCK, 0.5),
    // Nether: Glut, Ghasttränen, Magma; Malleus, der Glutschmied
    CINDER_RING("cinder_ring", AccessorySlot.RING, Rarity.UNCOMMON, CRAFTED, NETHER, ATTACK_DAMAGE, 1.0, BURNING_TIME, -0.25),
    GHAST_AMULET("ghast_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, CRAFTED, NETHER, BLAST_STEADY, 0.5, MAX_HEALTH, 2.0),
    MAGMA_BRACELET("magma_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, CRAFTED, NETHER, FIRE_DAMAGE, -0.25, THORNS, 0.15),
    STRIDER_BELT("strider_belt", AccessorySlot.BELT, Rarity.UNCOMMON, CRAFTED, NETHER, SURE_FOOTED, 0.5, FIRE_DAMAGE, -0.15),
    FORTRESS_RING("fortress_ring", AccessorySlot.RING, Rarity.RARE, FOUND, NETHER, ATTACK_DAMAGE, 1.5, KNOCKBACK_RESISTANCE, 0.15, BURNING_TIME, -0.25),
    QUARTZ_AMULET("quartz_amulet", AccessorySlot.NECKLACE, Rarity.RARE, FOUND, NETHER, ATTACK_SPEED, 0.08, ENTITY_REACH, 0.5),
    GLUTSMITH_BRACELET("glutsmith_bracelet", AccessorySlot.BRACELET, Rarity.EPIC, BOSS, NETHER, ATTACK_DAMAGE, 2.0, ARMOR_TOUGHNESS, 2.0,
            KNOCKBACK_RESISTANCE, 0.2, MOVEMENT_SPEED, -0.04),
    // End: Shulker, Enderaugen, Phasit, Chorus; Phasmor, der Leerwandlerkönig
    SHULKER_RING("shulker_ring", AccessorySlot.RING, Rarity.UNCOMMON, CRAFTED, END, ARMOR, 1.0, SAFE_FALL, 3.0),
    ENDER_AMULET("ender_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, CRAFTED, END, BLOCK_REACH, 1.0, ENTITY_REACH, 0.5),
    PHASIT_BRACELET("phasit_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, CRAFTED, END, MOVEMENT_SPEED, 0.06, JUMP_STRENGTH, 0.05),
    HOVER_BELT("hover_belt", AccessorySlot.BELT, Rarity.UNCOMMON, CRAFTED, END, GRAVITY, -0.1, SAFE_FALL, 2.0),
    STAR_SHARD_RING("star_shard_ring", AccessorySlot.RING, Rarity.RARE, FOUND, END, LUCK, 1.5, MOVEMENT_SPEED, 0.05),
    PURPUR_AMULET("purpur_amulet", AccessorySlot.NECKLACE, Rarity.RARE, FOUND, END, GRAVITY, -0.1, JUMP_STRENGTH, 0.08, SAFE_FALL, 3.0),
    PHASMOR_RING("phasmor_ring", AccessorySlot.RING, Rarity.EPIC, BOSS, END, ENTITY_REACH, 1.0, ATTACK_SPEED, 0.1, MOVEMENT_SPEED, 0.06),
    // Feenreich: Feenstaub, Mottenseide, Rosenquarz, Irrlichter; Noctua, die Mottenkönigin
    DEW_RING("dew_ring", AccessorySlot.RING, Rarity.UNCOMMON, CRAFTED, FAE, MAX_HEALTH, 2.0, LUCK, 0.5),
    MOTH_AMULET("moth_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, CRAFTED, FAE, SNEAKING_SPEED, 0.3, SAFE_FALL, 2.0),
    ROSE_QUARTZ_BRACELET("rose_quartz_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, CRAFTED, FAE, MAX_HEALTH, 3.0),
    PIXIE_BELT("pixie_belt", AccessorySlot.BELT, Rarity.UNCOMMON, CRAFTED, FAE, JUMP_STRENGTH, 0.08, SAFE_FALL, 2.0, LUCK, 0.5),
    GLIMMER_RING("glimmer_ring", AccessorySlot.RING, Rarity.RARE, FOUND, FAE, LUCK, 2.0, MAGNET, 3.0),
    ELDER_AMULET("elder_amulet", AccessorySlot.NECKLACE, Rarity.RARE, FOUND, FAE, MAX_HEALTH, 4.0, REGENERATION, 1.0),
    MOTH_QUEEN_BRACELET("moth_queen_bracelet", AccessorySlot.BRACELET, Rarity.EPIC, BOSS, FAE, SNEAKING_SPEED, 0.4, MOVEMENT_SPEED, 0.08,
            JUMP_STRENGTH, 0.1, SAFE_FALL, 4.0),
    // Schattenwelt: Nachtkristall, Schattenessenz, Seelenkristall, Nachtstahl; der Seelenhirte
    DUSK_RING("dusk_ring", AccessorySlot.RING, Rarity.UNCOMMON, CRAFTED, SHADOW, LIFESTEAL, 0.05, ATTACK_SPEED, 0.05),
    UMBRA_AMULET("umbra_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, CRAFTED, SHADOW, SNEAKING_SPEED, 0.4, NIGHT_VISION, 1.0),
    SOUL_BRACELET("soul_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, CRAFTED, SHADOW, ATTACK_DAMAGE, 1.0, LIFESTEAL, 0.03),
    NIGHTSTEEL_BELT("nightsteel_belt", AccessorySlot.BELT, Rarity.UNCOMMON, CRAFTED, SHADOW, ARMOR, 1.5, SNEAKING_SPEED, 0.2),
    WISP_RING("wisp_ring", AccessorySlot.RING, Rarity.RARE, FOUND, SHADOW, MOVEMENT_SPEED, 0.06, NIGHT_VISION, 1.0, LUCK, 1.0),
    ABYSSITE_AMULET("abyssite_amulet", AccessorySlot.NECKLACE, Rarity.RARE, FOUND, SHADOW, ATTACK_DAMAGE, 1.5, ARMOR_TOUGHNESS, 1.5),
    SHEPHERD_RING("shepherd_ring", AccessorySlot.RING, Rarity.EPIC, BOSS, SHADOW, LIFESTEAL, 0.1, MAX_HEALTH, 2.0, SNEAKING_SPEED, 0.3),
    // Leere: Himmelseisen und Leerensplitter; die Sternenweberin
    SKY_IRON_RING("sky_iron_ring", AccessorySlot.RING, Rarity.UNCOMMON, CRAFTED, VOID, GRAVITY, -0.08, SAFE_FALL, 3.0),
    VOID_AMULET("void_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, CRAFTED, VOID, BLOCK_REACH, 1.0, BLOCK_BREAK_SPEED, 0.15),
    COMET_BRACELET("comet_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, CRAFTED, VOID, ATTACK_SPEED, 0.06, MOVEMENT_SPEED, 0.04),
    ORBIT_BELT("orbit_belt", AccessorySlot.BELT, Rarity.UNCOMMON, CRAFTED, VOID, GRAVITY, -0.12, JUMP_STRENGTH, 0.06),
    NEBULA_RING("nebula_ring", AccessorySlot.RING, Rarity.RARE, FOUND, VOID, ENTITY_REACH, 0.75, BLOCK_REACH, 0.75, LUCK, 1.0),
    STARLIGHT_AMULET("starlight_amulet", AccessorySlot.NECKLACE, Rarity.RARE, FOUND, VOID, NIGHT_VISION, 1.0, GRAVITY, -0.1, SAFE_FALL, 4.0),
    STAR_WEAVER_BRACELET("star_weaver_bracelet", AccessorySlot.BRACELET, Rarity.EPIC, BOSS, VOID, ATTACK_SPEED, 0.12, ENTITY_REACH, 1.0,
            MOVEMENT_SPEED, 0.05),
    // Abgrund: Chaoseisen, Chronit, Fehlersplitter – stark, mit Preis; der Stundenwächter
    CHAOS_RING("chaos_ring", AccessorySlot.RING, Rarity.RARE, CRAFTED, ABYSS, ATTACK_DAMAGE, 2.5, ARMOR, -2.0),
    HOURGLASS_AMULET("hourglass_amulet", AccessorySlot.NECKLACE, Rarity.RARE, CRAFTED, ABYSS, ATTACK_SPEED, 0.1, MOVEMENT_SPEED, 0.04),
    RIFT_BRACELET("rift_bracelet", AccessorySlot.BRACELET, Rarity.RARE, CRAFTED, ABYSS, ATTACK_DAMAGE, 1.5, ATTACK_SPEED, 0.05, MAX_HEALTH, -2.0),
    CHRONIT_BELT("chronit_belt", AccessorySlot.BELT, Rarity.RARE, CRAFTED, ABYSS, MOVEMENT_SPEED, 0.08, ARMOR_TOUGHNESS, 1.0),
    PARADOX_RING("paradox_ring", AccessorySlot.RING, Rarity.RARE, FOUND, ABYSS, ATTACK_SPEED, 0.12, ENTITY_REACH, 0.5),
    ABYSS_EYE_AMULET("abyss_eye_amulet", AccessorySlot.NECKLACE, Rarity.RARE, FOUND, ABYSS, NIGHT_VISION, 1.0, LUCK, 1.5, BLAST_STEADY, 0.5),
    HOUR_WARDEN_BELT("hour_warden_belt", AccessorySlot.BELT, Rarity.EPIC, BOSS, ABYSS, ARMOR, 2.0, ARMOR_TOUGHNESS, 2.0, KNOCKBACK_RESISTANCE, 0.2,
            ATTACK_SPEED, 0.05),
    // Urmeer: Korallen, Nautilus, Perlen, Krabbenscheren, Seesilber; die Meerhexe
    CORAL_RING("coral_ring", AccessorySlot.RING, Rarity.UNCOMMON, CRAFTED, URMEER, SWIM_SPEED, 0.3, OXYGEN, 1.0),
    NAUTILUS_AMULET("nautilus_amulet", AccessorySlot.NECKLACE, Rarity.UNCOMMON, CRAFTED, URMEER, ARMOR, 1.5, KNOCKBACK_RESISTANCE, 0.1),
    PEARL_BRACELET("pearl_bracelet", AccessorySlot.BRACELET, Rarity.UNCOMMON, CRAFTED, URMEER, LUCK, 1.0, MAX_HEALTH, 2.0),
    CRAB_BELT("crab_belt", AccessorySlot.BELT, Rarity.UNCOMMON, CRAFTED, URMEER, ARMOR, 1.0, THORNS, 0.15),
    UNDERTOW_RING("undertow_ring", AccessorySlot.RING, Rarity.RARE, FOUND, URMEER, SWIM_SPEED, 0.5, MOVEMENT_SPEED, 0.04, OXYGEN, 1.0),
    LEVIATHAN_AMULET("leviathan_amulet", AccessorySlot.NECKLACE, Rarity.RARE, FOUND, URMEER, MAX_HEALTH, 4.0, ARMOR, 1.0, SWIM_SPEED, 0.2),
    SEA_WITCH_BRACELET("sea_witch_bracelet", AccessorySlot.BRACELET, Rarity.EPIC, BOSS, URMEER, SWIM_SPEED, 0.6, OXYGEN, 2.0, SUBMERGED_MINING, 0.8,
            LIFESTEAL, 0.05);

    private final String id;
    private final AccessorySlot slot;
    private final Rarity rarity;
    private final Map<AccessoryStat, Double> stats;
    /** Woher es kommt (null: aus Seltenheit und Liste erschlossen, wie bis 1.0 Beta 10). */
    private final @Nullable AccessoryOrigin origin;
    /** Aus welcher Welt es stammt (seit 1.0 Beta 11; null bei den älteren Teilen). */
    private final SiteKind.@Nullable World world;

    Accessory(String id, AccessorySlot slot, Rarity rarity, Object... stats) {
        this(id, slot, rarity, null, null, stats);
    }

    Accessory(String id, AccessorySlot slot, Rarity rarity, @Nullable AccessoryOrigin origin, SiteKind.@Nullable World world, Object... stats) {
        this.id = id;
        this.slot = slot;
        this.rarity = rarity;
        this.origin = origin;
        this.world = world;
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

    /**
     * Woher es kommt: seit 1.0 Beta 11 bei jedem neuen Teil ausdrücklich; bei den älteren aus der Liste der Dungeonbeute und der
     * Seltenheit erschlossen (episch und keine Dungeonbeute: ein Relikt; sonst von der Werkbank).
     */
    public AccessoryOrigin origin() {
        if (this.origin != null) {
            return this.origin;
        }
        return switch (this) {
            case TRAP_FINDER_AMULET, MIRROR_RING, TRUTH_TALISMAN, DEATHWATCH_RING, FORGE_HEART, FROST_HEART, ABYSS_PEARL, SCARAB_AMULET,
                    WEAVER_RING, MYCEL_AMULET, POCKET_WATCH -> AccessoryOrigin.DUNGEON;
            case MAGPIE_RING -> AccessoryOrigin.THIEVES;
            default -> this.rarity == Rarity.EPIC ? AccessoryOrigin.RELIC : AccessoryOrigin.CRAFTED;
        };
    }

    /** Aus welcher Welt es stammt (seit 1.0 Beta 11; {@code null} bei den älteren Teilen). */
    public SiteKind.@Nullable World world() {
        return this.world;
    }

    /** Ein Relikt: die Beute eines Hüters (episch); es hat kein Rezept und ist keine Belohnung der Gilde. */
    public boolean relic() {
        return this.origin() == AccessoryOrigin.RELIC;
    }

    /** Dungeonbeute (seit 3.2.5): gibt es nur in den Dungeons – ohne Rezept, nicht als Belohnung, nicht als Glücksfund. */
    public boolean dungeon() {
        return this.origin() == AccessoryOrigin.DUNGEON;
    }

    /**
     * Ohne Rezept und keine Belohnung: die Relikte, die Dungeonbeute – und seit 1.0 Beta 11 die Funde aus den Truhen der Bauwerke, die
     * Beute der Bosse und was der Händler verkauft.
     */
    public boolean special() {
        return this.origin() != AccessoryOrigin.CRAFTED;
    }

    /**
     * Hat es eine besondere Wirkung, die über seine Werte hinausgeht (die zweite Zeile seiner Beschreibung)? Die Dungeonbeute und
     * seit 1.0 Beta 11 Meteorring und Meteoramulett.
     */
    public boolean ability() {
        return this.dungeon() || this == METEOR_RING || this == METEOR_AMULET;
    }

    /** Die Wirkungen dieses Teils (in der Reihenfolge von {@link AccessoryStat}). */
    public Map<AccessoryStat, Double> stats() {
        return this.stats;
    }
}
