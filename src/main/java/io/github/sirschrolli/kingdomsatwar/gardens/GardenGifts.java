package io.github.sirschrolli.kingdomsatwar.gardens;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Was man mit dem Blumenstrauß und der Blütenkrone aus den Hängenden Gärten anfangen kann (seit 2.0). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class GardenGifts {
    /** So viel lieber hat einen ein Reich, dessen Gesandter Blumen bekommt (einmal am Tag), und so viel Ansehen bringt ein Strauß bei den Leuten. */
    static final int GOODWILL = 5;
    static final int REPUTATION = 4;
    private static final int SHARED = 12_000;
    private static final int[] PETALS = {0xF898D0, 0xFFFFFF, 0xF4C020, 0x9A78D0, 0xD8304A};

    private GardenGifts() {}

    /** Wer freut sich über Blumen? */
    private static boolean takes(Entity whom) {
        return whom instanceof Diplomacy.Partner || whom instanceof Townsfolk && !(whom instanceof GardenerEntity) || whom instanceof Player player && !player.isSpectator();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onGive(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(HangingGardens.BOUQUET.get()) || !(event.getTarget() instanceof LivingEntity whom) || !takes(whom)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer giver) {
            give(giver, stack, whom);
        }
    }

    /** Er überreicht den Strauß. Gibt zurück, ob er angenommen wurde. */
    static boolean give(ServerPlayer giver, ItemStack stack, LivingEntity whom) {
        ServerLevel level = giver.level();
        GardenBook book = GardenBook.of(level.getServer());
        long day = PlayerRealms.day(level.getServer());
        if (whom instanceof Diplomacy.Partner envoy) {
            String realm = "realm." + envoy.realm().getSerializedName();
            if (book.presentedToday(giver.getUUID(), realm, day)) {
                giver.sendOverlayMessage(Component.translatable("gardens.kingdomsatwar.present.today", whom.getDisplayName()));
                return false;
            }
            book.presented(level.getServer(), giver.getUUID(), realm, day);
            Goodwill.add(level, envoy.realm(), giver.getUUID(), GOODWILL);
            envoy.bow();
            giver.sendOverlayMessage(Component.translatable("gardens.kingdomsatwar.present.realm", whom.getDisplayName(), Goodwill.mood(level, envoy.realm(), giver.getUUID()).displayName()));
            Achievements.grant(giver, "kingdoms/garden_gift");
        } else if (whom instanceof Player friend) {
            for (Player both : new Player[] {giver, friend}) {
                both.addEffect(new MobEffectInstance(HangingGardens.SCENT, SHARED, 0, true, false, true));
            }
            giver.sendOverlayMessage(Component.translatable("gardens.kingdomsatwar.present.friend", friend.getDisplayName()));
            if (friend instanceof ServerPlayer there) {
                there.sendOverlayMessage(Component.translatable("gardens.kingdomsatwar.present.from", giver.getDisplayName()));
            }
        } else {
            Reputation.add(giver, REPUTATION);
            giver.sendOverlayMessage(Component.translatable("gardens.kingdomsatwar.present.folk", whom.getDisplayName()));
            if (whom instanceof Townsfolk folk) {
                level.playSound(null, whom.getX(), whom.getEyeY(), whom.getZ(), ModSounds.humanYes(folk.isFeminine()), SoundSource.NEUTRAL, 0.9f, 1.05f);
            }
        }
        stack.consume(1, giver);
        level.playSound(null, whom.getX(), whom.getY() + 1.0, whom.getZ(), SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.NEUTRAL, 1.0f, 1.3f);
        level.playSound(null, whom.getX(), whom.getY() + 1.0, whom.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.8f, 1.4f);
        level.sendParticles(ParticleTypes.HEART, whom.getX(), whom.getY() + whom.getBbHeight() + 0.1, whom.getZ(), 5, 0.35, 0.2, 0.35, 0.0);
        for (int color : PETALS) {
            level.sendParticles(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | color), whom.getX(), whom.getY() + 1.3, whom.getZ(), 4, 0.4, 0.3, 0.4, 0.02);
        }
        return true;
    }

    private static boolean crowned(LivingEntity who) {
        return who.getItemBySlot(EquipmentSlot.HEAD).is(HangingGardens.CROWN.get());
    }

    /** Die Blütenkrone duftet immer, und hin und wieder fällt ein Blatt herunter. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || player.isSpectator() || !crowned(player)) {
            return;
        }
        MobEffectInstance now = player.getEffect(HangingGardens.SCENT);
        if (now == null || now.getDuration() < 200) {
            player.addEffect(new MobEffectInstance(HangingGardens.SCENT, 320, 0, true, false, true));
        }
        if (player.getRandom().nextInt(3) == 0) {
            player.level().sendParticles(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | PETALS[player.getRandom().nextInt(PETALS.length)]),
                    player.getX(), player.getEyeY() + 0.35, player.getZ(), 1, 0.25, 0.05, 0.25, 0.0);
        }
    }

    /** Bienen halten ihn für eine sehr große Blume. */
    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Bee && event.getNewAboutToBeSetTarget() instanceof Player player && crowned(player)) {
            event.setCanceled(true);
        }
    }
}
