package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.item.DragonCompassItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Eigene Datenkomponenten an Gegenständen. */
public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, KingdomsAtWar.MODID);

    /** Drachenkompass: welches Nest er sucht und ob dessen Drache schon besiegt ist. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DragonCompassItem.Target>> COMPASS_TARGET =
            COMPONENTS.registerComponentType("compass_target", builder -> builder
                    .persistent(DragonCompassItem.Target.CODEC)
                    .networkSynchronized(DragonCompassItem.Target.STREAM_CODEC));

    /** Bauplan: welches Gebäude und in welcher Drehung (0–3, im Uhrzeigersinn) es aufgestellt wird. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType>>
            BUILDING = COMPONENTS.registerComponentType("building", builder -> builder
                    .persistent(io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.idMapper(
                            i -> io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.values()[i], Enum::ordinal)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BUILD_TURN =
            COMPONENTS.registerComponentType("build_turn", builder -> builder
                    .persistent(com.mojang.serialization.Codec.INT)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
    /** Bauplan: welcher der Entwürfe des Gebäudes gebaut wird (beim Nehmen zufällig gewählt). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BUILD_DESIGN =
            COMPONENTS.registerComponentType("build_design", builder -> builder
                    .persistent(com.mojang.serialization.Codec.INT)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
    /** Burgplan (seit 3.2.0): das Raster seiner Siedlung (Banner und Höhe der Burg) – damit die Vorschau schon einrastet. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<io.github.sirschrolli.kingdomsatwar.economy.town.CastleGrid.Stamp>>
            CASTLE_GRID = COMPONENTS.registerComponentType("castle_grid", builder -> builder
                    .persistent(io.github.sirschrolli.kingdomsatwar.economy.town.CastleGrid.Stamp.CODEC)
                    .networkSynchronized(io.github.sirschrolli.kingdomsatwar.economy.town.CastleGrid.Stamp.STREAM_CODEC));

    /** Bauplan nach einem eigenen, vermessenen Gebäude (Dragon Architect): Kurzfassung mit Grundriss und Ansicht. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<io.github.sirschrolli.kingdomsatwar.architect.PlanInfo>> CUSTOM_PLAN =
            COMPONENTS.registerComponentType("custom_plan", builder -> builder
                    .persistent(io.github.sirschrolli.kingdomsatwar.architect.PlanInfo.CODEC)
                    .networkSynchronized(io.github.sirschrolli.kingdomsatwar.architect.PlanInfo.STREAM_CODEC));
    /** Vermessungsstab: die erste und die zweite Ecke des Bereichs (mit der Welt, in der sie liegen). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.core.GlobalPos>> SURVEY_FIRST =
            COMPONENTS.registerComponentType("survey_first", builder -> builder
                    .persistent(net.minecraft.core.GlobalPos.CODEC)
                    .networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.core.GlobalPos>> SURVEY_SECOND =
            COMPONENTS.registerComponentType("survey_second", builder -> builder
                    .persistent(net.minecraft.core.GlobalPos.CODEC)
                    .networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));

    /** Erfahrung eines Aetherit-Stabs seit 1.1: Sie kommt nur aus dem Kampf (Treffer und Siege über Mobs). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STAFF_XP =
            COMPONENTS.registerComponentType("staff_xp", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, Integer.MAX_VALUE))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /**
     * Die Erfahrung von vor 1.1 (gesammelt mit jedem Zauber, auch ins Leere). Sie zählt nicht mehr: Jeder Stab fängt mit 1.1 von vorn an.
     * Angemeldet bleibt sie, damit Stäbe aus älteren Welten lesbar sind; {@code StaffMastery.renew} nimmt sie ihnen ab.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STAFF_MASTERY =
            COMPONENTS.registerComponentType("staff_mastery", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, Integer.MAX_VALUE))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Bausatz einer Belagerungswaffe: Zustand der zerlegten Waffe (0–1, fehlt: unversehrt). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> SIEGE_CONDITION =
            COMPONENTS.registerComponentType("siege_condition", builder -> builder
                    .persistent(com.mojang.serialization.Codec.floatRange(0.0f, 1.0f))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.FLOAT));

    /** Aetherit-Stab: welche Zauber er auf welcher Stufe kennt und welcher gewählt ist. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<io.github.sirschrolli.kingdomsatwar.magic.KnownSpells>> SPELLS =
            COMPONENTS.registerComponentType("spells", builder -> builder
                    .persistent(io.github.sirschrolli.kingdomsatwar.magic.KnownSpells.CODEC)
                    .networkSynchronized(io.github.sirschrolli.kingdomsatwar.magic.KnownSpells.STREAM_CODEC));

    /** Fischbeutel (seit 0.81): seine Stufe und die Fische darin, je Art gezählt. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<io.github.sirschrolli.kingdomsatwar.fishing.FishBag>> FISH_BAG =
            COMPONENTS.registerComponentType("fish_bag", builder -> builder
                    .persistent(io.github.sirschrolli.kingdomsatwar.fishing.FishBag.CODEC)
                    .networkSynchronized(io.github.sirschrolli.kingdomsatwar.fishing.FishBag.STREAM_CODEC)
                    .cacheEncoding());

    /** Wegkompass (seit 1.12): die gemerkten Wegsteine (bis zu acht) und welcher davon das Ziel ist. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<io.github.sirschrolli.kingdomsatwar.waystone.Waypoints>> WAYPOINTS =
            COMPONENTS.registerComponentType("waypoints", builder -> builder
                    .persistent(io.github.sirschrolli.kingdomsatwar.waystone.Waypoints.CODEC)
                    .networkSynchronized(io.github.sirschrolli.kingdomsatwar.waystone.Waypoints.STREAM_CODEC)
                    .cacheEncoding());

    /** Brauerei (seit 2.2): was ein Sud ist, die Güte einer Flasche und wie lange sie schon im Gärfass liegt. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<io.github.sirschrolli.kingdomsatwar.brewing.Brew>> BREW =
            COMPONENTS.registerComponentType("brew", builder -> builder
                    .persistent(io.github.sirschrolli.kingdomsatwar.brewing.Brew.CODEC)
                    .networkSynchronized(io.github.sirschrolli.kingdomsatwar.brewing.Brew.STREAM_CODEC));

    /** Rezeptkarte (seit 1.0 Beta 11): welches Gericht sie lehrt (die Kennung des Gerichts). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> DISH =
            COMPONENTS.registerComponentType("dish", builder -> builder
                    .persistent(com.mojang.serialization.Codec.STRING)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8));

    /** Lichtklinge (seit 2.0): seit wann sie zur Weltenklinge anwächst (Spielzeit). Nur für den Augenblick, wird nicht gespeichert. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> SWELLS_SINCE =
            COMPONENTS.registerComponentType("swells_since", builder -> builder.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG));
    /** Himmelsspeer (seit 2.0): bis wann er spätestens zurück in der Hand ist (Spielzeit) – so lange ist sie leer. Wird nicht gespeichert. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> HURLED_UNTIL =
            COMPONENTS.registerComponentType("hurled_until", builder -> builder.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG));
    /** Weltkugel (seit 2.0): Sie ist gerufen und schwebt neben dem, der sie trägt. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CALLED =
            COMPONENTS.registerComponentType("called", builder -> builder.persistent(com.mojang.serialization.Codec.BOOL)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL));

    private ModDataComponents() {}
}
