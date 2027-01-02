package io.github.sirschrolli.kingdomsatwar.dungeon;

import com.mojang.datafixers.util.Pair;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;

/**
 * Karten zu Dungeons (seit 3.2.9): Der Dungeonhändler zeichnet den Weg zum nächsten Dungeoneingang, durch dessen Schlund noch niemand
 * ging – jede Karte führt zu einem anderen (wie die Erkundungskarten von Minecraft: ein Eingang, zu dem schon eine Karte führt, zählt
 * nicht mehr). Auf der Karte steht der Eingang als eigenes Zeichen (ein steinerner Torbogen mit violettem Schlund), im Namen die Art
 * des Dungeons: Gruftportal, Glutportal, Frosttor oder Flutentor.
 */
public final class DungeonMaps {
    /** Das besondere Angebot des Händlers (die Karte entsteht erst beim Handel). */
    public static final String OFFER = "dungeon_map";
    /** So viele Eingänge prüft eine Suche höchstens (betretene überspringt sie). */
    private static final int TRIES = 8;
    /** Wie weit gesucht wird: so viele Rasterfelder der Dungeons (je 58 Chunks) in jede Richtung. */
    private static final int RINGS = 12;
    /** Wie nah an einem Eingang ein Dungeon stehen muss, damit der Eingang als betreten gilt (Blöcke, waagrecht). */
    private static final int ENTERED = 12;

    private DungeonMaps() {}

    /** Das Bild der Karte im Handelsfenster. */
    public static ItemStack icon() {
        ItemStack shown = Trading.named(Items.FILLED_MAP, "item.kingdomsatwar.map.dungeon");
        shown.set(DataComponents.LORE, new ItemLore(List.of(lore())));
        return shown;
    }

    private static Component lore() {
        return Component.translatable("lore.kingdomsatwar.map.dungeon").withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY));
    }

    /**
     * Eine Karte zum nächsten Dungeoneingang von {@code from} aus, durch den noch niemand ging – oder {@code null}, wenn es keinen gibt
     * (keine Bauwerke in dieser Welt, alle in Reichweite betreten oder schon auf einer Karte).
     */
    public static @Nullable ItemStack create(ServerLevel overworld, BlockPos from) {
        Holder<Structure> dungeon = overworld.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(ModStructures.site(SiteKind.DUNGEON))
                .map(holder -> (Holder<Structure>) holder).orElse(null);
        if (dungeon == null) {
            return null;
        }
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        for (int k = 0; k < TRIES; k++) {
            // (mit Vermerk: ein Eingang, zu dem schon eine Karte führt, wird beim nächsten Mal übersprungen)
            Pair<BlockPos, Holder<Structure>> found = overworld.getChunkSource().getGenerator().findNearestMapStructure(overworld,
                    HolderSet.direct(dungeon), from, RINGS, true);
            if (found == null) {
                return null;
            }
            SitePiece site = site(overworld, found.getFirst(), dungeon.value());
            BlockPos gate = site != null ? site.origin() : found.getFirst();
            if (worlds.enteredNear(Level.OVERWORLD, gate, ENTERED)) {
                continue;
            }
            DungeonTheme theme = site != null && site.data(0) >= 0 && site.data(0) < DungeonTheme.values().length
                    ? DungeonTheme.values()[site.data(0)] : null;
            return map(overworld, gate, theme);
        }
        return null;
    }

    /** Der Eingang (das erste Stück seines Bauwerks) im Startchunk bei {@code at}. */
    private static @Nullable SitePiece site(ServerLevel overworld, BlockPos at, Structure structure) {
        ChunkPos chunkPos = ChunkPos.containing(at);
        ChunkAccess chunk = overworld.getChunk(chunkPos.x(), chunkPos.z(), ChunkStatus.STRUCTURE_STARTS);
        StructureStart start = overworld.structureManager().getStartForStructure(structure, chunk);
        if (start == null || !start.isValid()) {
            return null;
        }
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof SitePiece site && site.kind() == SiteKind.DUNGEON) {
                return site;
            }
        }
        return null;
    }

    /** Die Karte selbst: das Gelände ringsum, darauf das Zeichen des Eingangs; im Namen die Art des Dungeons. */
    public static ItemStack map(ServerLevel overworld, BlockPos gate, @Nullable DungeonTheme theme) {
        ItemStack map = MapItem.create(overworld, gate.getX(), gate.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(overworld, map);
        MapItemSavedData.addTargetDecoration(map, gate, "kaw_dungeon", Dungeons.GATE_MARK);
        map.set(DataComponents.ITEM_NAME, Component.translatable("item.kingdomsatwar.map.dungeon" + (theme != null ? "." + theme.id() : "")));
        map.set(DataComponents.LORE, new ItemLore(List.of(lore())));
        return map;
    }
}
