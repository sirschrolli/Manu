package io.github.sirschrolli.kingdomsatwar.entity.creature;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.giantturtle.GiantTurtle;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildWolf;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Zähmen ist schwerer (seit 1.1, für alle zähmbaren Wesen): Im Mittel braucht es etwa dreimal so viele Versuche wie bisher, bei denen, die
 * sich schon selten zähmen ließen, zweimal. Dafür gibt es kein endloses Pech mehr: Das Tier merkt sich die Versuche (gespeichert), die
 * Aussicht steigt mit jedem, und spätestens beim Doppelten des Mittels gelingt es.
 *
 * <ul>
 *   <li>Unsere eigenen Tiere (auch der Sternenrochen) fragen {@link #wins} statt selbst zu würfeln.</li>
 *   <li>Katze, Papagei, Nautilus (und ein Wolf von Minecraft) würfeln in ihrer eigenen Klasse: Ihnen kommt {@link #onOffer} zuvor.</li>
 *   <li>Pferd, Esel, Lama, Mammut und Elch wollen {@link #RIDES} Ritte hinnehmen statt eines, der Ozelot drei Fische.</li>
 *   <li>Der Wildwolf zählt seine Knochen selbst ({@code WildWolf}). Drachen bleiben, wie sie sind: Sie schlüpfen.</li>
 * </ul>
 * Im Kreativmodus gilt überall die alte Aussicht.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Taming {
    /** So oft muss ein Reittier seinen Reiter von selbst hinnehmen wollen (im Mittel 17 Ritte statt 6; sein Gemüt steigt wie bisher mit jedem). */
    public static final int RIDES = 7;
    private static final int OCELOT = 3;
    /** Hier wurde schon gewürfelt: Dann zählt das Ereignis nicht noch einmal. */
    private static boolean rolled;

    private Taming() {}

    // ------------------------------------------------------------------ Rechnung

    /** So viele Versuche braucht es im Mittel, wenn es bis 1.0 einer von {@code odds} war. */
    public static int mean(int odds) {
        return odds <= 4 ? 3 * odds : 2 * odds;
    }

    /** Aussicht des Versuchs Nummer {@code attempt} (ab 1): Sie wächst gleichmäßig, beim Doppelten des Mittels ist es sicher. */
    public static double chance(int attempt, int odds) {
        int mean = mean(odds);
        return attempt >= 2 * mean ? 1.0 : Math.PI / 2.0 * attempt / (mean * mean);
    }

    /** Wie viele vergebliche Versuche dieses Tier schon erlebt hat. */
    public static int attempts(Mob animal) {
        return animal.hasData(ModAttachments.TAMING) ? animal.getData(ModAttachments.TAMING) : 0;
    }

    // ------------------------------------------------------------------ Unsere Tiere

    /**
     * Ein Versuch, {@code animal} zu zähmen ({@code odds}: bis 1.0 gelang einer von so vielen). Gibt zurück, ob es gelingt – das Ereignis von
     * NeoForge ist dann schon gemeldet (für alles, was in Minecraft ein Tier ist – der Sternenrochen nicht); zahm machen muss es, wer fragt.
     */
    public static boolean wins(Mob animal, Player player, int odds) {
        if (player.hasInfiniteMaterials()) {
            return animal.getRandom().nextInt(odds) == 0 && allowed(animal, player);
        }
        int attempt = attempts(animal) + 1;
        if (animal.getRandom().nextDouble() < chance(attempt, odds) && allowed(animal, player)) {
            animal.removeData(ModAttachments.TAMING);
            return true;
        }
        animal.setData(ModAttachments.TAMING, attempt);
        double share = attempt / (2.0 * mean(odds));
        if (share >= 0.25) {
            tell(player, animal, share < 0.5 ? "wary" : share < 0.75 ? "warming" : "almost");
        }
        return false;
    }

    private static boolean allowed(Mob mob, Player player) {
        if (!(mob instanceof Animal animal)) {
            return true;
        }
        rolled = true;
        try {
            return !EventHooks.onAnimalTame(animal, player);
        } finally {
            rolled = false;
        }
    }

    private static void tell(Player player, Mob animal, String key, Object... more) {
        Object[] args = new Object[more.length + 1];
        args[0] = animal.getDisplayName();
        System.arraycopy(more, 0, args, 1, more.length);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.taming." + key, args).withStyle(ChatFormatting.YELLOW));
    }

    // ------------------------------------------------------------------ Minecrafts Tiere

    /** Wer so ein Tier mit diesem Futter zähmen will: einer von so vielen Versuchen gelang bis 1.0 (0: Hier wird nicht gezähmt). */
    private static int odds(Animal animal, ItemStack stack) {
        if (stack.isEmpty() || !(animal instanceof TamableAnimal tamable) || tamable.isTame()) {
            return 0;
        }
        return switch (tamable) {
            case GiantTurtle turtle -> 0;
            case WildWolf wolf -> 0;
            case Cat cat -> cat.isFood(stack) ? 3 : 0;
            case Parrot parrot -> stack.is(ItemTags.PARROT_FOOD) ? 10 : 0;
            case AbstractNautilus nautilus -> !nautilus.isBaby() && nautilus.isFood(stack) ? 3 : 0;
            case Wolf wolf -> stack.is(Items.BONE) && !wolf.isAngry() ? 3 : 0;
            default -> 0;
        };
    }

    @SubscribeEvent
    static void onOffer(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getTarget() instanceof TamableAnimal animal)) {
            return;
        }
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        int odds = odds(animal, stack);
        if (odds == 0 || player.hasInfiniteMaterials() || player.isSpectator()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
        if (stack.is(Items.PUFFERFISH_BUCKET)) {
            // (der Nautilus frisst den Fisch, nicht den Eimer: Das Wasser bleibt einem, wie beim Füttern sonst auch)
            player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
        } else {
            stack.consume(1, player);
        }
        SoundEvent eating = animal instanceof Parrot ? SoundEvents.PARROT_EAT
                : animal instanceof AbstractNautilus ? SoundEvents.NAUTILUS_EAT : SoundEvents.GENERIC_EAT.value();
        animal.playSound(eating, 1.0f, 1.0f);
        if (animal instanceof Cat) {
            animal.setPersistenceRequired();
        }
        if (!wins(animal, player, odds)) {
            level.broadcastEntityEvent(animal, (byte) 6);
            return;
        }
        animal.tame(player);
        animal.getNavigation().stop();
        animal.setTarget(null);
        animal.setOrderedToSit(animal instanceof Cat || animal instanceof Wolf);
        level.broadcastEntityEvent(animal, (byte) 7);
    }

    /** Reittiere und der Ozelot: Erst beim siebten (dritten) gelungenen Wurf sind sie zahm; vorher zählt er als einer mehr. */
    @SubscribeEvent
    static void onTame(AnimalTameEvent event) {
        Animal animal = event.getAnimal();
        Player player = event.getTamer();
        int need = animal instanceof AbstractHorse ? RIDES : animal instanceof Ocelot ? OCELOT : 1;
        if (rolled || need == 1 || player.hasInfiniteMaterials()) {
            return;
        }
        int trust = attempts(animal) + 1;
        if (trust >= need) {
            animal.removeData(ModAttachments.TAMING);
            return;
        }
        animal.setData(ModAttachments.TAMING, trust);
        event.setCanceled(true);
        tell(player, animal, "trust", trust, need);
    }
}
