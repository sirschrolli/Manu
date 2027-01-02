package io.github.sirschrolli.kingdomsatwar.vampire;

import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading.Offer;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageTrades;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.jspecify.annotations.Nullable;

/**
 * Was Vampire einem Vampir verkaufen und abkaufen (seit 2.1): Wer selbst Vampir ist, handelt mit seinesgleichen – die
 * Dörfer der Menschen jagen ihn davon.
 * <ul>
 *     <li>Die Bewohner der <b>Vampirdörfer</b> handeln wie die Handwerker der Menschen (dieselben Waren, siehe
 *     {@link VillageTrades}); der Wirt der Blutschenke schenkt Blut aus statt Bier, der Steinmetz zimmert Särge, die
 *     Kräuterkundige füllt Blut in Phiolen.</li>
 *     <li>Ein <b>wilder Vampir</b>, dem man nachts begegnet, hat nur, was er bei sich trägt: ein paar Phiolen Blut, eine
 *     Kerze, einen Trank – und er kauft Gold und Edelsteine.</li>
 * </ul>
 * Blut ist teuer: Wer nicht jagt, zahlt.
 */
public final class VampireTrades {
    private VampireTrades() {}

    /** Die Angebote (vor Rabatt) eines Vampirs mit diesem Handwerk ({@code null}: ein wilder Vampir). */
    public static List<Offer> offers(@Nullable VillageProfession profession, RegistryAccess registries, long seed) {
        RandomSource random = RandomSource.create(seed ^ 0x5A3F17L);
        List<Offer> list = new ArrayList<>();
        if (profession == null) {
            wanderer(list, random);
            return list;
        }
        if (profession == VillageProfession.INNKEEPER) {
            tavern(list);
            return list;
        }
        list.addAll(VillageTrades.offers(profession, registries, seed));
        // was jeder Handwerker für die Nacht dazu hat
        switch (profession) {
            case MASON -> {
                list.add(Offer.buy(ModBlocks.COFFIN.get(), 1, 60));
                list.add(Offer.buy(Items.DYED_CANDLE.pick(DyeColor.BLACK), 3, 6));
            }
            case HERBALIST -> list.add(Offer.buy(ModItems.BLOOD_VIAL.get(), 1, 28));
            case BUTCHER -> list.add(Offer.buy(ModItems.BLOOD_VIAL.get(), 1, 26));
            case MERCHANT -> {
                list.add(Offer.buy(Items.SOUL_LANTERN, 2, 8));
                list.add(Offer.buy(Items.DYED_CANDLE.pick(DyeColor.RED), 3, 6));
            }
            default -> {
            }
        }
        return list;
    }

    /** Die Blutschenke: Blut aus der Phiole, roter Wein, Pasteten für Gäste, die noch essen. */
    private static void tavern(List<Offer> list) {
        list.add(Offer.buy(ModItems.BLOOD_VIAL.get(), 1, 24));
        list.add(Offer.buy(ModItems.BLOOD_VIAL.get(), 3, 66));
        list.add(Offer.buy(ModItems.WINE.get(), 1, 7));
        list.add(Offer.buy(ModItems.MEAT_PIE.get(), 2, 8));
        list.add(Offer.buy(ModItems.COOKED_VENISON.get(), 3, 9));
        list.add(Offer.buy(ModBlocks.COFFIN.get(), 1, 70));
        list.add(Offer.sell(Items.GLASS_BOTTLE, 9, 8));
        list.add(Offer.sell(Items.BEEF, 10, 6));
        list.add(Offer.sell(Items.PORKCHOP, 10, 6));
        list.add(Offer.sell(Items.SWEET_BERRIES, 24, 5));
        list.add(Offer.sell(ModItems.GRAPES.get(), 16, 6));
    }

    /** Ein wilder Vampir: was er bei sich trägt. */
    private static void wanderer(List<Offer> list, RandomSource random) {
        list.add(Offer.buy(ModItems.BLOOD_VIAL.get(), 1, 32));
        list.add(Offer.buy(Items.DYED_CANDLE.pick(random.nextBoolean() ? DyeColor.BLACK : DyeColor.RED), 2, 5));
        switch (random.nextInt(4)) {
            case 0 -> list.add(Offer.buy(PotionContents.createItemStack(Items.POTION, Potions.INVISIBILITY), 30));
            case 1 -> list.add(Offer.buy(PotionContents.createItemStack(Items.POTION, Potions.STRENGTH), 30));
            case 2 -> list.add(Offer.buy(PotionContents.createItemStack(Items.POTION, Potions.HEALING), 26));
            default -> list.add(Offer.buy(Items.ENDER_PEARL, 1, 32));
        }
        list.add(Offer.sell(Items.GOLD_INGOT, 3, 10));
        list.add(Offer.sell(Items.EMERALD, 1, 6));
        list.add(Offer.sell(Items.AMETHYST_SHARD, 6, 6));
        if (random.nextBoolean()) {
            list.add(Offer.sell(Items.DIAMOND, 1, 12));
        }
    }
}
