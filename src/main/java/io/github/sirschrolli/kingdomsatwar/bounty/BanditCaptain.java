package io.github.sirschrolli.kingdomsatwar.bounty;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Der Hauptmann einer gesuchten Bande (seit 2.3.2): ein Bandit mit Umhang, Feder und Schärpe, zäher und härter als seine Leute (80
 * Leben, Rüstung, Schwert), mit seinem Namen über dem Kopf. Er ruft seine Leute zu den Waffen, sobald er einen Kopfgeldjäger sieht, und wer ihn
 * besiegt, nimmt seinen <b>Siegelring</b> – den Beweis für das Kopfgeld. Kein Boss: Er zählt nicht zu den großen Gegnern.
 */
public class BanditCaptain extends BanditEntity {
    /** So viele Hauptleute mit eigenem Gesicht gibt es (bis 1.1.6 drei); so viele stehen in troop/rogue.json. */
    public static final int FACES = 9;

    private boolean shouted;

    public BanditCaptain(EntityType<? extends BanditCaptain> type, Level level) {
        super(type, level, false);
        this.xpReward = 40;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected int variants() {
        return FACES;
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.08f);
    }

    /**
     * Seit 3.2.4: Der Hauptmann ergibt sich erst, wenn keiner seiner Leute mehr kämpft (dann immer) – der Hauptmann einer Bande aus
     * einer Questreihe nie (er trägt die Schatulle der Karawane).
     */
    @Override
    protected boolean yields(ServerLevel level) {
        Gang gang = this.gang() > 0 ? Gangs.of(level.getServer()).get(this.gang()) : null;
        if (gang != null && io.github.sirschrolli.kingdomsatwar.quest.QuestChains.questGang(gang)) {
            return false;
        }
        return level.getEntitiesOfClass(BanditEntity.class, this.getBoundingBox().inflate(16.0),
                b -> b != this && b.isAlive() && !b.isCaptive() && !(b instanceof io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity))
                .isEmpty();
    }

    @Override
    protected void onSurrender(ServerLevel level) {
        this.shout(level, "bounty.kingdomsatwar.shout.surrender." + this.random.nextInt(3));
    }

    /** Gefesselt: Seine Bande hat ihren Hauptmann verloren – einen neuen bekommt sie nicht. */
    @Override
    protected void onBound(ServerLevel level) {
        Gang gang = this.gang() > 0 ? Gangs.of(level.getServer()).get(this.gang()) : null;
        if (gang != null) {
            Bounties.captured(level, gang);
        }
    }

    /** Sieht er einen Spieler, ruft er seine Leute (einmal). */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (this.isCaptive()) {
            super.setTarget(null);
            return;
        }
        LivingEntity before = this.getTarget();
        super.setTarget(target);
        if (!this.shouted && target instanceof Player && before == null && this.level() instanceof ServerLevel level) {
            this.shouted = true;
            this.act("befehl");
            this.shout(level, "bounty.kingdomsatwar.shout.spotted." + this.random.nextInt(3));
            // seine Leute greifen mit an
            if (this.gang() > 0) {
                for (BanditEntity mate : level.getEntitiesOfClass(BanditEntity.class, this.getBoundingBox().inflate(20.0),
                        b -> b != this && b.gang() == this.gang() && b.getTarget() == null && b.isAlive())) {
                    mate.setTarget(target);
                }
            }
        }
    }

    /** Ein Ruf für alle in der Nähe (mit seinem Namen davor). */
    void shout(ServerLevel level, String key) {
        Component name = this.getCustomName() != null ? this.getCustomName() : this.getName();
        Component line = Component.translatable("bounty.kingdomsatwar.shout", name, Component.translatable(key)).withStyle(ChatFormatting.GOLD);
        List<ServerPlayer> near = level.getPlayers(player -> player.distanceToSqr(this) < 32.0 * 32.0);
        for (ServerPlayer player : near) {
            player.sendSystemMessage(line);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel level && !this.isRemoved() && !this.dead) {
            this.shout(level, "bounty.kingdomsatwar.shout.death." + this.random.nextInt(3));
        }
        super.die(source);
    }

    /**
     * Der Siegelring: der Beweis für das Kopfgeld (immer). Der Hauptmann einer Bande aus einer Questreihe (seit 3.1.0) trägt statt
     * dessen das Diebesgut bei sich – die Schatulle der Karawane.
     */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        Gang gang = this.gang() > 0 ? Gangs.of(level.getServer()).get(this.gang()) : null;
        if (gang != null) {
            if (io.github.sirschrolli.kingdomsatwar.quest.QuestChains.questGang(gang)) {
                if (gang.state() != Gang.CLOSED) {
                    this.spawnAtLocation(level, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Adventures.CARAVAN_CASKET.get()));
                }
            } else {
                ItemStack ring = new ItemStack(Bounty.CAPTAIN_RING.get());
                ring.set(Bounty.WANTED.get(), Wanted.of(gang));
                this.spawnAtLocation(level, ring);
            }
            Bounties.captainDied(level, this, gang);
        }
    }

    /** Er bleibt, auch wenn niemand in der Nähe ist. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
