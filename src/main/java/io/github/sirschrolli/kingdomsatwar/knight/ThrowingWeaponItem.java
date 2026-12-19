package io.github.sirschrolli.kingdomsatwar.knight;

import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * Eine Wurfwaffe (seit 2.5.0): Wurfmesser, Wurfbeil und Bola fliegen auf Rechtsklick sofort (danach eine kurze Pause), den
 * Wurfspeer holt man aus wie einen Dreizack und lässt ihn los – je länger ausgeholt, desto weiter und härter. Was geworfen ist,
 * bleibt stecken oder fällt zu Boden und lässt sich wieder aufheben (manchmal zerbricht es dabei).
 */
public class ThrowingWeaponItem extends Item {
    /** So lange muss man den Wurfspeer mindestens ausholen (in Ticks), und ab hier fliegt er mit voller Kraft. */
    public static final int CHARGE_MIN = 10;
    public static final int CHARGE_FULL = 20;

    /** Die Arten von Wurfwaffen und wie sie fliegen und treffen. */
    public enum Kind {
        /** Wurfmesser: schnell und gerade, wenig Schaden, gleich das nächste. */
        KNIFE(4.0f, 2.3f, 0.6f, 8, 0.03, 0.08f, 16.0f, 0.6f),
        /** Wurfbeil: schwer, dreht sich im Flug, trifft hart und wirft zurück. */
        AXE(7.0f, 1.55f, 1.0f, 22, 0.05, 0.06f, 9.0f, 0.85f),
        /** Wurfspeer: will ausgeholt sein, fliegt weit und mit der Spitze voran. */
        JAVELIN(9.0f, 2.6f, 0.5f, 6, 0.04, 0.04f, 0.0f, 1.45f),
        /** Bola: wickelt sich um die Beine – fast kein Schaden, aber wer getroffen ist, kommt kaum vom Fleck. */
        BOLA(1.0f, 1.4f, 1.2f, 20, 0.05, 0.25f, 28.0f, 0.75f);

        /** Schaden (beim Wurfspeer mit voller Kraft). */
        public final float damage;
        /** Wie schnell sie fliegt (Blöcke je Tick). */
        public final float velocity;
        /** Wie ungenau. */
        public final float inaccuracy;
        /** Pause nach dem Wurf (Ticks). */
        public final int cooldown;
        /** Wie stark sie fällt. */
        public final double gravity;
        /** Wie wahrscheinlich sie beim Treffer zerbricht. */
        public final float breakChance;
        /** Wie schnell sie sich im Flug überschlägt (Grad je Tick; 0: gar nicht). */
        public final float spin;
        /** Wie groß sie im Flug gezeichnet wird. */
        public final float scale;

        Kind(float damage, float velocity, float inaccuracy, int cooldown, double gravity, float breakChance, float spin, float scale) {
            this.damage = damage;
            this.velocity = velocity;
            this.inaccuracy = inaccuracy;
            this.cooldown = cooldown;
            this.gravity = gravity;
            this.breakChance = breakChance;
            this.spin = spin;
            this.scale = scale;
        }

        /** Holt man sie aus (wie einen Dreizack), statt sie gleich zu werfen? */
        public boolean charged() {
            return this == JAVELIN;
        }

        public static Kind byId(int id) {
            Kind[] all = values();
            return all[Math.floorMod(id, all.length)];
        }
    }

    private final Kind kind;

    public ThrowingWeaponItem(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return this.kind;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return this.kind.charged() ? ItemUseAnimation.TRIDENT : ItemUseAnimation.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return this.kind.charged() ? 72000 : 0;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.kind.charged()) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        throwFrom(level, player, stack, 1.0f);
        player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        if (!(entity instanceof Player player) || !this.kind.charged()) {
            return false;
        }
        int held = this.getUseDuration(stack, entity) - remainingTime;
        if (held < CHARGE_MIN) {
            return false;
        }
        throwFrom(level, player, stack, Mth.clamp(held / (float) CHARGE_FULL, 0.5f, 1.0f));
        return true;
    }

    /** Wirft eine aus dem Stapel: {@code power} von 0,5 bis 1 (nur der Wurfspeer wirft schwächer, wenn er kurz ausgeholt ist). */
    void throwFrom(Level level, Player player, ItemStack stack, float power) {
        player.awardStat(Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(stack, this.kind.cooldown);
        if (level instanceof ServerLevel serverLevel) {
            ItemStack one = stack.copyWithCount(1);
            ThrownWeaponEntity thrown = new ThrownWeaponEntity(serverLevel, player, one, this.kind, power);
            thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, this.kind.velocity * power, this.kind.inaccuracy);
            if (player.hasInfiniteMaterials()) {
                thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }
            serverLevel.addFreshEntity(thrown);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), throwSound(this.kind), SoundSource.PLAYERS, 0.8f,
                    0.9f + level.getRandom().nextFloat() * 0.25f);
        }
        stack.consume(1, player);
    }

    static SoundEvent throwSound(Kind kind) {
        return switch (kind) {
            case JAVELIN -> SoundEvents.TRIDENT_THROW.value();
            case AXE -> SoundEvents.PLAYER_ATTACK_SWEEP;
            default -> SoundEvents.WITCH_THROW;
        };
    }

    /** Für die Anmeldung: eine Wurfwaffe dieser Art. */
    public static Supplier<Item.Properties> properties(Kind kind) {
        return () -> new Item.Properties().stacksTo(switch (kind) {
            case KNIFE -> 16;
            case BOLA -> 8;
            default -> 4;
        });
    }
}
