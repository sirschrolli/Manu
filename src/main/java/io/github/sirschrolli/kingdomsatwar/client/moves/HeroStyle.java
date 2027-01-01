package io.github.sirschrolli.kingdomsatwar.client.moves;

import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Wie man etwas führt (seit 2.0): Jede Waffenart hat eigene Haltungen und eine eigene Folge von Hieben. Die Bewegungen stehen in
 * tools/entitygen/held/clips.py, die Zuordnung in den Gegenstands-Tags {@code kingdomsatwar:moves/…} – was dort nicht steht, wird nach den Tags von Minecraft
 * erkannt (Schwerter, Äxte, Speere …), also auch Waffen anderer Mods.
 */
public enum HeroStyle {
    /** Nichts oder etwas, das keine Waffe ist. */
    NONE(null, false, 0),
    FIST(null, false, 3, "faust"),
    SWORD("schwert", false, 5),
    DAGGER("dolch", false, 4),
    RAPIER("rapier", false, 5),
    /** Beil, Keule, Morgenstern: schwer, in einer Hand. */
    AXE("axt", false, 3),
    /** Großschwert. */
    GREAT("gross", true, 4),
    /** Kriegshammer, große Axt. */
    HAMMER("hammer", true, 3),
    SCYTHE("hammer", true, 0, "hammer_2", "gross_2", "gross_4"),
    /** Speer, Hellebarde, Dreizack. */
    POLE("stange", true, 4),
    /** Kampfstab. */
    STAFF("stab", true, 5),
    /** Zauberstab: aufrecht getragen. */
    MAGIC("zauber", false, 3),
    WHIP("schwert", false, 0, "schwert_3", "schwert_2", "schwert_1"),
    /** Donnerbüchse: zugeschlagen wird mit dem Kolben. */
    GUN("buechse", true, 1),
    BLOWPIPE("rohr", false, 1),
    TOOL("werkzeug", false, 1),
    /** Der Himmelsspeer und die Lichtklinge Schrollis (Vorschau 29). */
    HEAVEN("himmel", true, 5),
    LIGHT("licht", false, 5),
    ROD(null, false, 0, "angel_wirft");

    /** Der Anfang der Namen seiner Haltungen ({@code null}: keine eigenen). */
    public final @Nullable String moves;
    /** Fassen beide Hände zu? */
    public final boolean two;
    public final String[] hits;
    public final @Nullable String leap;
    public final @Nullable String charge;
    /** Ruhelage aus der eigenen Sicht. */
    public final @Nullable String own;

    HeroStyle(@Nullable String moves, boolean two, int hits, String... more) {
        this.moves = moves;
        this.two = two;
        String name = moves != null ? moves : more.length > 0 ? more[0] : "";
        if (hits > 0) {
            this.hits = new String[hits];
            for (int i = 0; i < hits; i++) {
                this.hits[i] = name + "_" + (i + 1);
            }
        } else {
            this.hits = more;
        }
        boolean weapon = moves != null && !moves.equals("werkzeug") && !moves.equals("buechse") && !moves.equals("rohr");
        this.leap = weapon ? moves.equals("zauber") ? "zauber_3" : moves + "_sprung" : null;
        this.charge = weapon ? moves.equals("zauber") ? "zauber_1" : moves + "_sturm" : null;
        this.own = moves != null ? moves + "_ich" : name.equals("faust") ? "faust_ich" : null;
    }

    /** Was dieser Gegenstand für eine Waffe ist. */
    public static HeroStyle of(ItemStack stack) {
        if (stack.isEmpty()) {
            return FIST;
        }
        if (stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.item.creator.HeavenSpearItem) {
            return HEAVEN;
        }
        if (stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.item.creator.LightBladeItem) {
            return LIGHT;
        }
        for (Entry entry : Entry.ALL) {
            if (stack.is(entry.tag)) {
                return entry.style;
            }
        }
        if (stack.is(ItemTags.SPEARS) || stack.is(Items.TRIDENT)) {
            return POLE;
        }
        if (stack.is(ItemTags.SWORDS)) {
            return SWORD;
        }
        if (stack.is(ItemTags.AXES) || stack.is(Items.MACE)) {
            return AXE;
        }
        if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)) {
            return TOOL;
        }
        return stack.getItem() instanceof FishingRodItem ? ROD : NONE;
    }

    /** Hat diese Art eigene Haltungen, in denen steht, wohin die Waffe zeigt? */
    public boolean authored() {
        return this.moves != null;
    }

    /** Mit welcher Bewegung man damit einen Block abbaut. */
    public static String digging(ItemStack stack) {
        return stack.isEmpty() ? "faust_haut" : stack.is(ItemTags.SHOVELS) ? "werkzeug_graebt" : stack.is(ItemTags.AXES) ? "werkzeug_faellt" : "werkzeug_hackt";
    }

    private record Entry(TagKey<Item> tag, HeroStyle style) {
        static final Entry[] ALL = {
                new Entry(ModTags.Items.MOVES_DAGGER, DAGGER), new Entry(ModTags.Items.MOVES_RAPIER, RAPIER), new Entry(ModTags.Items.MOVES_CLUB, AXE),
                new Entry(ModTags.Items.MOVES_GREAT, GREAT), new Entry(ModTags.Items.MOVES_HAMMER, HAMMER), new Entry(ModTags.Items.MOVES_SCYTHE, SCYTHE),
                new Entry(ModTags.Items.MOVES_POLE, POLE), new Entry(ModTags.Items.MOVES_STAFF, STAFF), new Entry(ModTags.Items.MOVES_MAGIC, MAGIC),
                new Entry(ModTags.Items.MOVES_WHIP, WHIP), new Entry(ModTags.Items.MOVES_GUN, GUN), new Entry(ModTags.Items.MOVES_BLOWPIPE, BLOWPIPE)};
    }
}
