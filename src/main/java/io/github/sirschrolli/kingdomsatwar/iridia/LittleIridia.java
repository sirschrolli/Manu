package io.github.sirschrolli.kingdomsatwar.iridia;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/**
 * Was die kleine Raupe (Iridias Beute, 2.0) ausmacht: wie weit sie ist, was sie gefressen hat – und welche Farben ihre Flügel davon bekommen. Lauter Blätter machen sie waldgrün, Blüten färben sie
 * nach ihrer eigenen Farbe (und zählen viermal so viel), und wer ihr vier verschiedene Farben gibt, bekommt einen Falter, der so bunt ist wie Iridia selbst.
 */
public record LittleIridia(int stage, int growth, int belly, List<Integer> eaten, long since) {
    public static final int EGG = -1;
    public static final int CATERPILLAR = 0;
    public static final int CHRYSALIS = 1;
    public static final int BUTTERFLY = 2;
    /** So viele Bissen, dann verpuppt sie sich. */
    public static final int GROWN = 24;
    /** So viele passen hinein, dann ist sie erst einmal satt. */
    public static final int FULL = 8;
    /** Die Farben der Flügel; die Reihenfolge ist die der Bilder (tools/wesen/iridia_beute.py). */
    public static final List<String> TINTS = List.of("bunt", "rose", "sonne", "himmel", "wald", "nacht", "schnee");
    private static final int WOOD = 4;

    public static final LittleIridia NEW = new LittleIridia(EGG, 0, 0, List.of(0, 0, 0, 0, 0, 0, 0), 0L);

    public static final Codec<LittleIridia> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("stage").forGetter(LittleIridia::stage),
            Codec.INT.optionalFieldOf("growth", 0).forGetter(LittleIridia::growth), Codec.INT.optionalFieldOf("belly", 0).forGetter(LittleIridia::belly),
            Codec.INT.listOf(0, 16).optionalFieldOf("eaten", NO_FOOD()).forGetter(LittleIridia::eaten), Codec.LONG.optionalFieldOf("since", 0L).forGetter(LittleIridia::since))
            .apply(i, LittleIridia::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, LittleIridia> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, LittleIridia::stage, ByteBufCodecs.VAR_INT, LittleIridia::growth,
            ByteBufCodecs.VAR_INT, LittleIridia::belly, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), LittleIridia::eaten, ByteBufCodecs.VAR_LONG, LittleIridia::since, LittleIridia::new);

    private static List<Integer> NO_FOOD() {
        return List.of(0, 0, 0, 0, 0, 0, 0);
    }

    /** Welche Farbe eine Blüte gibt. */
    private static final Map<Item, Integer> FLOWERS = Map.ofEntries(Map.entry(Items.POPPY, 1), Map.entry(Items.RED_TULIP, 1), Map.entry(Items.PINK_TULIP, 1), Map.entry(Items.ROSE_BUSH, 1),
            Map.entry(Items.PEONY, 1), Map.entry(Items.PINK_PETALS, 1), Map.entry(Items.DANDELION, 2), Map.entry(Items.ORANGE_TULIP, 2), Map.entry(Items.SUNFLOWER, 2), Map.entry(Items.TORCHFLOWER, 2),
            Map.entry(Items.WILDFLOWERS, 2), Map.entry(Items.CORNFLOWER, 3), Map.entry(Items.BLUE_ORCHID, 3), Map.entry(Items.ALLIUM, 5), Map.entry(Items.LILAC, 5), Map.entry(Items.WITHER_ROSE, 5),
            Map.entry(Items.AZURE_BLUET, 6), Map.entry(Items.OXEYE_DAISY, 6), Map.entry(Items.LILY_OF_THE_VALLEY, 6), Map.entry(Items.WHITE_TULIP, 6));

    /** Was dieses Futter färbt ({@code −1}: Das frisst sie nicht). */
    public static int food(ItemStack stack) {
        if (stack.is(ItemTags.LEAVES)) {
            return WOOD;
        }
        Integer known = FLOWERS.get(stack.getItem());
        if (known != null) {
            return known;
        }
        // Blüten, die hier niemand kennt (aus anderen Welten oder Mods): jede hat ihre feste Farbe
        return stack.is(ItemTags.FLOWERS) ? 1 + Math.floorMod(stack.getItem().getDescriptionId().hashCode(), TINTS.size() - 1) : -1;
    }

    /** Die Farbe ihrer Flügel nach allem, was sie gefressen hat. */
    public static int tint(List<Integer> eaten) {
        int colors = 0;
        int best = WOOD;
        int most = 0;
        for (int i = 1; i < Math.min(TINTS.size(), eaten.size()); i++) {
            int n = eaten.get(i) * (i == WOOD ? 1 : 4);
            colors += i != WOOD && n > 0 ? 1 : 0;
            if (n > most) {
                most = n;
                best = i;
            }
        }
        return colors >= 4 ? 0 : best;
    }

    public int tint() {
        return tint(this.eaten);
    }

    /** Ein Bissen mehr. */
    public LittleIridia fed(int kind) {
        List<Integer> now = new ArrayList<>(this.eaten);
        while (now.size() < TINTS.size()) {
            now.add(0);
        }
        now.set(kind, now.get(kind) + 1);
        return new LittleIridia(this.stage, Math.min(GROWN, this.growth + 1), Math.min(FULL, this.belly + 1), List.copyOf(now), this.since);
    }

    public LittleIridia at(int next, long time) {
        return new LittleIridia(next, this.growth, 0, this.eaten, time);
    }

    public LittleIridia hungrier() {
        return new LittleIridia(this.stage, this.growth, Math.max(0, this.belly - 1), this.eaten, this.since);
    }

    /** Wie sie (oder ihr Bild im Inventar) gerade heißt: {@code egg}, {@code caterpillar}, {@code chrysalis} oder die Farbe des Falters. */
    public String look() {
        return switch (this.stage) {
            case EGG -> "egg";
            case CATERPILLAR -> "caterpillar";
            case CHRYSALIS -> "chrysalis";
            default -> TINTS.get(Mth.clamp(this.tint(), 0, TINTS.size() - 1));
        };
    }

    /** Gibt dem Gegenstand diese Gestalt (und das Bild dazu). */
    public ItemStack dress(ItemStack stack) {
        stack.set(io.github.sirschrolli.kingdomsatwar.registry.Iridia.LITTLE_DATA.get(), this);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(this.look()), List.of()));
        return stack;
    }

    public static LittleIridia of(ItemStack stack) {
        return stack.getOrDefault(io.github.sirschrolli.kingdomsatwar.registry.Iridia.LITTLE_DATA.get(), NEW);
    }
}
