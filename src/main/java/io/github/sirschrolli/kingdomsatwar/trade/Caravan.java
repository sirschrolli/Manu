package io.github.sirschrolli.kingdomsatwar.trade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.trade.MarketPrices.Category;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Die Handelskarawane (seit 2.3.1): Vom Kartentisch aus zieht eine Karawane mit bis zu neun Stapeln Waren in ein anderes Dorf,
 * verkauft dort und kommt mit dem Erlös zurück. Je weiter das Dorf, desto besser der Preis (je 100 Blöcke 1,5 % mehr, höchstens
 * 40 %), und was das Dorf gerade sucht, bringt noch einmal 20 % mehr. Dafür dauert die Fahrt (hin und zurück sechs Blöcke je
 * Sekunde, dazu eine Minute auf dem Markt), kostet Proviant – und unterwegs lauern Banditen: je weiter, desto eher (4 % und je
 * 150 Blöcke 1 % mehr, höchstens 25 %). Ein Überfall kostet die Hälfte des Erlöses. Wer {@linkplain #escortFee Geleitschutz}
 * bezahlt, wird nur noch selten überfallen (zwei Fünftel). Und kein Dorf kauft beliebig viel vom Selben: Von jeder Ware gehen die
 * ersten 64 Stück zum vollen Preis, jedes weitere Bündel von 64 bringt 15 % weniger (bis auf 40 % – siehe {@link #saturation}).
 * Wer gemischte Ladung schickt, fährt besser.
 */
public final class Caravan {
    /** So schnell zieht die Karawane (Blöcke je Sekunde). */
    public static final double SPEED = 6.0;
    /** So lange (Ticks) bleibt sie auf dem Markt des Dorfs. */
    public static final int MARKET_TICKS = 1200;
    public static final double DEMAND_BONUS = 0.20;
    /** So weit (Blöcke) darf ein Dorf höchstens entfernt sein (die Karte reicht gut 4000 Blöcke in jede Richtung). */
    public static final int MAX_DISTANCE = 4000;
    /** So nah muss ein Dorf mindestens sein – ein Nachbar um die Ecke ist kein Handelsweg. */
    public static final int MIN_DISTANCE = 150;

    private Caravan() {}

    /** Mehr für die Waren, je weiter das Dorf (je 100 Blöcke 1,5 %, höchstens 40 %). */
    public static double distanceBonus(double distance) {
        return Math.min(0.40, distance / 100.0 * 0.015);
    }

    /** Proviant für die Fahrt (Bronze): 2 und je 200 Blöcke eine mehr. */
    public static int fee(double distance) {
        return 2 + (int) (distance / 200.0);
    }

    /** Der Geleitschutz (Bronze): eine Silbermünze und je 150 Blöcke eine Bronze mehr. */
    public static int escortFee(double distance) {
        return 9 + (int) (distance / 150.0);
    }

    /** Wie wahrscheinlich ein Überfall ist (4 % und je 150 Blöcke 1 % mehr, höchstens 25 %; mit Geleitschutz zwei Fünftel davon). */
    public static double risk(double distance, boolean escort) {
        double risk = Math.min(0.25, 0.04 + distance / 15000.0);
        return escort ? risk * 0.4 : risk;
    }

    /** So lange (Ticks) ist die Karawane unterwegs: hin, eine Minute Markt, zurück. */
    public static long duration(double distance) {
        return Math.round(2.0 * distance / SPEED * 20.0) + MARKET_TICKS;
    }

    /** Was ein Dorf gerade sucht: zwei Warengruppen, alle drei Tage andere. */
    public static List<Category> demand(BlockPos village, long day) {
        RandomSource random = RandomSource.create(village.asLong() * 31L + Math.floorDiv(day, 3L) * 7919L);
        Category[] all = Category.values();
        int first = random.nextInt(all.length);
        int second = (first + 1 + random.nextInt(all.length - 1)) % all.length;
        return List.of(all[first], all[second]);
    }

    /** Sättigung: So viel vom Preis bringt das {@code bundle}-te Bündel (je 64 Stück) derselben Ware – 1, 0,85, 0,7 … bis 0,4. */
    public static double saturation(int bundle) {
        return Math.max(0.4, 1.0 - 0.15 * bundle);
    }

    /**
     * Was die Waren in diesem Dorf bringen (Bronze, ohne Überfall): Marktpreis (unter Härte 70 %) mal Weite, das Gesuchte noch
     * einmal mehr – und vom Selben nimmt das Dorf nur die ersten 64 Stück zum vollen Preis ({@link #saturation}).
     */
    public static double revenue(List<ItemStack> cargo, double distance, List<Category> demanded, boolean hard) {
        double total = 0.0;
        List<ItemStack> kinds = new ArrayList<>();
        List<Integer> loaded = new ArrayList<>();
        for (ItemStack stack : cargo) {
            int count = stack.getCount();
            double value = MarketPrices.value(stack, count, hard);
            if (value <= 0.0) {
                continue;
            }
            // wie viel von dieser Ware schon auf den Lamas liegt
            int kind = -1;
            for (int i = 0; i < kinds.size() && kind < 0; i++) {
                if (ItemStack.isSameItemSameComponents(kinds.get(i), stack)) {
                    kind = i;
                }
            }
            int before = 0;
            if (kind < 0) {
                kinds.add(stack);
                loaded.add(count);
            } else {
                before = loaded.get(kind);
                loaded.set(kind, before + count);
            }
            double units = 0.0;
            for (int n = 0; n < count; n++) {
                units += saturation((before + n) / 64);
            }
            Category category = MarketPrices.category(stack);
            double bonus = 1.0 + distanceBonus(distance) + (category != null && demanded.contains(category) ? DEMAND_BONUS : 0.0);
            total += value / count * units * bonus;
        }
        return total;
    }

    /**
     * Eine Fahrt: wohin (Mitte des Dorfs und sein Name), was geladen ist, wann sie aufbrach und wann sie zurück ist, ob mit
     * Geleitschutz, was die Waren im Dorf bringen ({@code revenue}, ohne Überfall) und ob sie überfallen wird (beides beim Aufbruch
     * ausgewürfelt), und was das Dorf suchte.
     */
    public record Trip(BlockPos target, String name, List<ItemStack> cargo, long start, long back, boolean escort, int revenue, boolean robbed,
                       List<Integer> demanded) {
        public static final Codec<Trip> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("target").forGetter(Trip::target),
                Codec.STRING.fieldOf("name").forGetter(Trip::name),
                ItemStack.OPTIONAL_CODEC.listOf().fieldOf("cargo").forGetter(Trip::cargo),
                Codec.LONG.fieldOf("start").forGetter(Trip::start),
                Codec.LONG.fieldOf("back").forGetter(Trip::back),
                Codec.BOOL.fieldOf("escort").forGetter(Trip::escort),
                Codec.INT.fieldOf("revenue").forGetter(Trip::revenue),
                Codec.BOOL.fieldOf("robbed").forGetter(Trip::robbed),
                Codec.INT.listOf().optionalFieldOf("demanded", List.of()).forGetter(Trip::demanded)).apply(i, Trip::new));

        public Trip {
            cargo = List.copyOf(cargo);
            demanded = List.copyOf(demanded);
        }

        /** Was sie heimbringt (Bronze): den Erlös – nach einem Überfall nur die Hälfte. */
        public int payout() {
            return this.robbed ? this.revenue / 2 : this.revenue;
        }

        /** Wie weit die Fahrt ist (0 beim Aufbruch, 1 zurück). */
        public float progress(long now) {
            return back <= start ? 1.0f : Math.clamp((now - start) / (float) (back - start), 0.0f, 1.0f);
        }

        /** Hin, auf dem Markt oder zurück? (0, 1, 2) */
        public int leg(long now) {
            long travel = (back - start - MARKET_TICKS) / 2;
            long t = now - start;
            return t < travel ? 0 : t < travel + MARKET_TICKS ? 1 : 2;
        }

        public List<Category> demandedCategories() {
            List<Category> list = new ArrayList<>();
            for (int index : this.demanded) {
                if (index >= 0 && index < Category.values().length) {
                    list.add(Category.values()[index]);
                }
            }
            return list;
        }
    }
}
