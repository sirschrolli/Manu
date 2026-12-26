package io.github.sirschrolli.kingdomsatwar.accessory;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.Nullable;

/**
 * Was Zubehör bewirken kann (seit 2.0). Die meisten Wirkungen sind Werte des Spielers (Attribute: eine Steigerung je Wirkung,
 * die Summe aller verschiedenen getragenen Teile); die übrigen wirken über Ereignisse (siehe {@link WornAccessories}):
 * Feuerschutz, Lebensraub, Dornen, Heilung, Nachtsicht und Magnet.
 */
public enum AccessoryStat {
    ATTACK_DAMAGE("attack_damage", Attributes.ATTACK_DAMAGE, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    ATTACK_SPEED("attack_speed", Attributes.ATTACK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, Format.PERCENT, false),
    ATTACK_KNOCKBACK("attack_knockback", Attributes.ATTACK_KNOCKBACK, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    LIFESTEAL("lifesteal", null, null, Format.PERCENT_PLAIN, false),
    MAX_HEALTH("max_health", Attributes.MAX_HEALTH, AttributeModifier.Operation.ADD_VALUE, Format.HEARTS, false),
    REGENERATION("regeneration", null, null, Format.FLAG, false),
    ARMOR("armor", Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    ARMOR_TOUGHNESS("armor_toughness", Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    KNOCKBACK_RESISTANCE("knockback_resistance", Attributes.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE, Format.PERCENT, false),
    THORNS("thorns", null, null, Format.PERCENT_PLAIN, false),
    FIRE_DAMAGE("fire_damage", null, null, Format.PERCENT, true),
    BURNING_TIME("burning_time", Attributes.BURNING_TIME, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, Format.PERCENT, true),
    MOVEMENT_SPEED("movement_speed", Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, Format.PERCENT, false),
    JUMP_STRENGTH("jump_strength", Attributes.JUMP_STRENGTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, Format.PERCENT, false),
    STEP_HEIGHT("step_height", Attributes.STEP_HEIGHT, AttributeModifier.Operation.ADD_VALUE, Format.FLAG, false),
    SAFE_FALL("safe_fall", Attributes.SAFE_FALL_DISTANCE, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    FALL_DAMAGE("fall_damage", Attributes.FALL_DAMAGE_MULTIPLIER, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, Format.PERCENT, true),
    BLOCK_BREAK_SPEED("block_break_speed", Attributes.BLOCK_BREAK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, Format.PERCENT, false),
    BLOCK_REACH("block_reach", Attributes.BLOCK_INTERACTION_RANGE, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    ENTITY_REACH("entity_reach", Attributes.ENTITY_INTERACTION_RANGE, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    LUCK("luck", Attributes.LUCK, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    OXYGEN("oxygen", Attributes.OXYGEN_BONUS, AttributeModifier.Operation.ADD_VALUE, Format.PERCENT, false),
    SWIM_SPEED("swim_speed", Attributes.WATER_MOVEMENT_EFFICIENCY, AttributeModifier.Operation.ADD_VALUE, Format.PERCENT, false),
    SUBMERGED_MINING("submerged_mining", Attributes.SUBMERGED_MINING_SPEED, AttributeModifier.Operation.ADD_VALUE, Format.FLAG, false),
    NIGHT_VISION("night_vision", null, null, Format.FLAG, false),
    MAGNET("magnet", null, null, Format.NUMBER_PLAIN, false),
    // seit 1.0 Beta 11: sechs Werte mehr für das neue Zubehör
    /** Schwungschaden: wie viel vom Schaden ein Schwung auf die Gegner daneben überträgt ("+25 % Schwungschaden"). */
    SWEEPING("sweeping", Attributes.SWEEPING_DAMAGE_RATIO, AttributeModifier.Operation.ADD_VALUE, Format.PERCENT, false),
    /** Abbaugeschick: wie Effizienz an jedem Werkzeug ("+2 Abbaugeschick"). */
    MINING_EFFICIENCY("mining_efficiency", Attributes.MINING_EFFICIENCY, AttributeModifier.Operation.ADD_VALUE, Format.NUMBER, false),
    /** Schleichtempo ("+30 % Schleichtempo"). */
    SNEAKING_SPEED("sneaking_speed", Attributes.SNEAKING_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, Format.PERCENT, false),
    /** Trittsicherheit: Seelensand, Pulverschnee und Spinnweben bremsen weniger ("+40 % Trittsicherheit"). */
    SURE_FOOTED("sure_footed", Attributes.MOVEMENT_EFFICIENCY, AttributeModifier.Operation.ADD_VALUE, Format.PERCENT, false),
    /** Schwerkraft: weniger heißt leichter – höher springen, sanfter fallen ("-10 % Schwerkraft"). */
    GRAVITY("gravity", Attributes.GRAVITY, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, Format.PERCENT, true),
    /** Standfestigkeit gegen Explosionen: Druckwellen werfen weniger weit ("+50 % Standfestigkeit gegen Explosionen"). */
    BLAST_STEADY("blast_steady", Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE, Format.PERCENT, false);

    /** Wie der Wert gezeigt wird. */
    public enum Format {
        /** "+1,5 Angriffsschaden" */
        NUMBER,
        /** "7 Blöcke" (ohne Vorzeichen) */
        NUMBER_PLAIN,
        /** "+10 % Lauftempo" (Wert × 100) */
        PERCENT,
        /** "10 % Lebensraub" (Wert × 100, ohne Vorzeichen) */
        PERCENT_PLAIN,
        /** "+2 Herzen" (Wert / 2) */
        HEARTS,
        /** nur der Text ("Nachtsicht") */
        FLAG
    }

    private final String key;
    private final @Nullable Holder<Attribute> attribute;
    private final AttributeModifier.@Nullable Operation operation;
    private final Format format;
    private final boolean lowerIsBetter;

    AccessoryStat(String key, @Nullable Holder<Attribute> attribute, AttributeModifier.@Nullable Operation operation, Format format,
                  boolean lowerIsBetter) {
        this.key = key;
        this.attribute = attribute;
        this.operation = operation;
        this.format = format;
        this.lowerIsBetter = lowerIsBetter;
    }

    public String key() {
        return this.key;
    }

    /** Der Wert des Spielers, den die Wirkung steigert (null: wirkt über Ereignisse). */
    public @Nullable Holder<Attribute> attribute() {
        return this.attribute;
    }

    public AttributeModifier.@Nullable Operation operation() {
        return this.operation;
    }

    /** Kennung der Steigerung am Spieler. */
    public Identifier modifierId() {
        return KingdomsAtWar.id("accessory/" + this.key);
    }

    /** Hilft dieser Wert dem Träger? (Bei Feuerschaden, Brenndauer und Fallschaden ist weniger besser.) */
    public boolean good(double value) {
        return this.lowerIsBetter ? value < 0.0 : value > 0.0;
    }

    /** Die Zeile für Tooltip und Zubehörfenster, etwa "+1,5 Angriffsschaden". */
    public MutableComponent describe(double value) {
        String id = "accessory.kingdomsatwar.stat." + this.key;
        return switch (this.format) {
            case NUMBER -> Component.translatable(id, number(value, true));
            case NUMBER_PLAIN -> Component.translatable(id, number(value, false));
            case PERCENT -> Component.translatable(id, number(value * 100.0, true));
            case PERCENT_PLAIN -> Component.translatable(id, number(value * 100.0, false));
            case HEARTS -> Component.translatable(id, number(value / 2.0, true));
            case FLAG -> Component.translatable(id);
        };
    }

    /**
     * Eine Zahl mit bis zu zwei Nachkommastellen – das Komma setzt die Sprache ({@code accessory.kingdomsatwar.decimal}: im
     * Deutschen "1,5", im Englischen "1.5"), so stimmt es auch in Tooltips, die der Server nicht kennt.
     */
    public static MutableComponent number(double value, boolean sign) {
        double abs = Math.abs(value);
        long whole = (long) Math.floor(abs + 1e-9);
        int frac = (int) Math.round((abs - whole) * 100.0);
        if (frac >= 100) {
            whole++;
            frac = 0;
        }
        String prefix = value < -1e-9 ? "-" : sign ? "+" : "";
        if (frac == 0) {
            return Component.literal(prefix + whole);
        }
        String digits = frac % 10 == 0 ? String.valueOf(frac / 10) : String.format(Locale.ROOT, "%02d", frac);
        return Component.translatable("accessory.kingdomsatwar.decimal", prefix + whole, digits);
    }
}
