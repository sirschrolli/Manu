package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.brewing.Drinks;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.entity.creature.bloodhound.Bloodhound;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;

import io.github.sirschrolli.kingdomsatwar.war.Courage;
import io.github.sirschrolli.kingdomsatwar.war.RealmRaids;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.captain.Captain;
import io.github.sirschrolli.kingdomsatwar.war.captain.Captains;
import io.github.sirschrolli.kingdomsatwar.war.captain.Flaw;
import io.github.sirschrolli.kingdomsatwar.war.captain.Quirk;
import java.util.UUID;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was einen Hauptmann mit Namen von den anderen unterscheidet, solange er im Feld steht (Teil 10): seine Schwäche ({@link Flaw}), sein Trieb zu
 * überleben (schwer verwundet macht er sich davon, wenn man ihn lässt) und – beim Zweikämpfer – die Herausforderung. Die Eigenarten, die seine
 * Leute betreffen, liest {@link TroopCommand} aus {@link #quirk()}.
 */
public final class CaptainMind {
    /** Unter diesem Anteil seines Lebens denkt er ans Davonlaufen. */
    public static final float DESPERATE = 0.26f;
    /** So lange (Ticks) versucht er zu entkommen; wer ihn so weit (Blöcke) laufen lässt, sieht ihn so bald nicht wieder. */
    public static final int FLIGHT = 280;
    public static final double AWAY = 22.0;
    /** So groß ist der Kreis beim Zweikampf (Blöcke), und so weit darf man ihn verlassen. */
    public static final double RING = 8.0;
    public static final double COWARD = 13.0;
    private static final Identifier STIFF = KingdomsAtWar.id("captain_stiff");
    private static final Identifier HASTE = KingdomsAtWar.id("captain_haste");

    private final TroopFighter f;
    private final RealmWarriorEntity me;
    private final UUID id;
    private final Quirk quirk;
    private final Flaw flaw;

    /** Pause, bis die Schwäche wieder zieht. */
    private int rest;
    private int stiff;
    private @Nullable ItemEntity lure;
    private int lured;
    private long furious;
    private long drunk;
    private long blind;

    private boolean tried;
    private int flight;
    private int unseen;
    private @Nullable UUID hunter;
    private int scar = -1;

    private boolean dueled;
    private @Nullable UUID rival;
    private Vec3 ring = Vec3.ZERO;

    public CaptainMind(TroopFighter fighter, Captain captain) {
        this.f = fighter;
        this.me = fighter.me;
        this.id = captain.id();
        this.quirk = captain.quirk();
        this.flaw = captain.flaw();
    }

    public Quirk quirk() {
        return this.quirk;
    }

    public Flaw flaw() {
        return this.flaw;
    }

    /** Läuft er gerade davon? */
    public boolean flees() {
        return this.flight > 0;
    }

    /** Kämpft er gerade Mann gegen Mann im Kreis seiner Leute? */
    public boolean duels() {
        return this.rival != null;
    }

    public @Nullable UUID rival() {
        return this.rival;
    }

    public Vec3 ring() {
        return this.ring;
    }

    /** Führt er gerade niemanden (Jähzorn, Flucht, Zweikampf, abgelenkt)? */
    boolean distracted(ServerLevel level) {
        return this.flight > 0 || this.lured > 0 || this.furious > level.getGameTime();
    }

    /** Außer sich vor Wut: Er rennt dem Schützen nach, egal, was er zu bewachen hat. */
    public boolean rages() {
        return this.furious > this.me.level().getGameTime();
    }

    private @Nullable Captain captain(ServerLevel level) {
        return Captains.byId(level, this.id);
    }

    /** Der Spieler, der es sehen konnte, kennt jetzt die Schwäche. */
    private void shown(ServerLevel level, @Nullable Entity by) {
        ServerPlayer player = by instanceof ServerPlayer direct ? direct : this.f.target() instanceof ServerPlayer target ? target : null;
        Captain captain = this.captain(level);
        if (player != null && captain != null && player.distanceToSqr(this.me) < 48.0 * 48.0) {
            Captains.learn(level, captain, player);
        }
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    public void tick(ServerLevel level) {
        if (this.rest > 0) {
            this.rest--;
        }
        LivingEntity target = this.f.target();
        if (this.flight > 0) {
            this.run(level);
            return;
        }
        if (this.rival != null) {
            this.duel(level);
        } else if (target instanceof ServerPlayer player && this.me.tickCount % 10 == 6) {
            Captain captain = this.captain(level);
            if (captain != null) {
                Captains.met(level, captain, player);
            }
            if (this.quirk == Quirk.DUEL && !this.dueled) {
                this.challenge(level, player);
            }
        }
        switch (this.flaw) {
            case FIRE -> {
                if (this.me.isOnFire() && this.rest <= 0) {
                    this.rest = 70;
                    this.f.stagger(level);
                    this.f.sound(SoundEvents.PLAYER_HURT_ON_FIRE, 1.2f, 0.7f);
                    Courage.shake(level, this.me, 14.0, 9.0f);
                    this.shown(level, null);
                }
            }
            case RAIN -> {
                boolean wet = this.me.isInWaterOrRain();
                this.slow(Attributes.MOVEMENT_SPEED, STIFF, wet ? -0.28 : 0.0);
                this.slow(Attributes.ATTACK_DAMAGE, STIFF, wet ? -0.25 : 0.0);
                this.stiff = wet && target != null ? this.stiff + 1 : 0;
                if (this.stiff == 80) {
                    this.shown(level, null);
                }
            }
            case WOLVES -> {
                if (this.rest <= 0 && this.me.tickCount % 5 == 2) {
                    this.shy(level);
                }
            }
            case GOLD, DRINK -> this.crave(level);
            case NIGHT -> {
                if (target instanceof Player player && this.me.tickCount % 5 == 3 && this.dark(level, player) && this.me.distanceToSqr(player) > 8.0 * 8.0) {
                    this.blind = level.getGameTime() + 60;
                    this.me.setTarget(null);
                    this.f.order(null);
                    this.shown(level, player);
                }
            }
            default -> { }
        }
        if (this.drunk > level.getGameTime() && this.me.tickCount % 50 == 9) {
            this.f.stagger(level);
        }
    }

    /** Im Dunkeln sieht er schlecht: So lange findet er niemanden wieder, der ihm entwischt ist. */
    public boolean overlooks(ServerLevel level, LivingEntity target) {
        return this.blind > level.getGameTime() && this.me.distanceToSqr(target) > 6.0 * 6.0;
    }

    private boolean dark(ServerLevel level, Player player) {
        return level.getMaxLocalRawBrightness(player.blockPosition()) < 5 && !player.hasGlowingTag() && !player.isOnFire()
                && !shines(player.getMainHandItem()) && !shines(player.getOffhandItem());
    }

    private static boolean shines(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.BlockItem block && block.getBlock().defaultBlockState().getLightEmission() > 8;
    }

    private void slow(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, Identifier name, double by) {
        AttributeInstance value = this.me.getAttribute(attribute);
        if (value == null) {
            return;
        }
        AttributeModifier now = value.getModifier(name);
        if (by == 0.0) {
            if (now != null) {
                value.removeModifier(name);
            }
        } else if (now == null || now.amount() != by) {
            value.addOrUpdateTransientModifier(new AttributeModifier(name, by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Wölfe und Hunde des Gegners: Er weicht zurück und hebt nicht einmal die Waffe. */
    private void shy(ServerLevel level) {
        for (TamableAnimal beast : level.getEntitiesOfClass(TamableAnimal.class, this.me.getBoundingBox().inflate(6.5), b -> b.isAlive() && b.isTame()
                && (b instanceof Wolf || b instanceof Bloodhound))) {
            this.rest = 90;
            Vec3 away = this.me.position().subtract(beast.position()).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() < 0.01 ? this.f.forward().scale(-1.0) : away.normalize();
            this.f.rest();
            this.f.order(new TroopOrder(TroopOrder.Kind.FLEE, this.f.ground(this.me.position().add(away.scale(9.0))), this.me.getYRot(), level.getGameTime() + 45, false));
            this.shown(level, beast.getOwner());
            return;
        }
    }

    /** Gold oder ein voller Krug im Gras: Er kann nicht anders. */
    private void crave(ServerLevel level) {
        long now = level.getGameTime();
        if (this.lured > 0) {
            this.lured--;
            ItemEntity thing = this.lure;
            if (thing == null || !thing.isAlive() || this.lured == 0) {
                this.lured = 0;
                this.lure = null;
                this.f.order(null);
                return;
            }
            if (this.me.distanceToSqr(thing) < 1.7 * 1.7 && !this.f.plays("kniet_nieder")) {
                this.f.order(null);
                this.f.perform("kniet_nieder", 18);
                ItemStack stack = thing.getItem();
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(stack)), thing.getX(), thing.getY() + 0.3, thing.getZ(), 8, 0.1, 0.1, 0.1, 0.04);
                this.me.take(thing, 1);
                stack.shrink(1);
                if (stack.isEmpty()) {
                    thing.discard();
                } else {
                    thing.setItem(stack.copy());
                }
                if (this.flaw == Flaw.DRINK) {
                    this.drunk = now + 400;
                    this.f.sound(SoundEvents.GENERIC_DRINK.value(), 1.2f, 0.8f);
                } else {
                    this.f.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.3f);
                }
                Entity by = thing.getOwner();
                this.shown(level, by);
                this.lured = 0;
                this.lure = null;
                this.rest = 100;
            }
            return;
        }
        if (this.rest > 0 || this.me.tickCount % 5 != 1 || this.f.target() == null || this.flaw == Flaw.DRINK && this.drunk > now) {
            return;
        }
        for (ItemEntity thing : level.getEntitiesOfClass(ItemEntity.class, this.me.getBoundingBox().inflate(7.0, 2.0, 7.0), this::wants)) {
            this.lure = thing;
            this.lured = 90;
            this.f.rest();
            this.f.order(new TroopOrder(TroopOrder.Kind.GO, thing.position(), this.me.getYRot(), now + 95, false));
            return;
        }
    }

    private boolean wants(ItemEntity thing) {
        ItemStack stack = thing.getItem();
        return !stack.isEmpty() && (this.flaw == Flaw.DRINK ? Drinks.strong(stack) : Coin.of(stack.getItem()) != null || stack.is(net.minecraft.world.item.Items.GOLD_INGOT)
                || stack.is(net.minecraft.world.item.Items.GOLD_NUGGET) || stack.is(net.minecraft.world.item.Items.EMERALD));
    }

    /** Ein Knall in der Nähe (Donnerbüchse, Pulver, Kanone, Blitz). */
    public static void bang(ServerLevel level, Vec3 at, double radius, @Nullable Entity by) {
        for (RealmWarriorEntity man : level.getEntitiesOfClass(RealmWarriorEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius), m -> m.mind() != null)) {
            CaptainMind mind = man.mind();
            if (mind != null && mind.flaw == Flaw.NOISE && mind.rest <= 0 && man.distanceToSqr(at) < radius * radius) {
                mind.rest = 220;
                mind.f.stagger(level);
                level.sendParticles(ParticleTypes.CLOUD, man.getX(), man.getEyeY() + 0.5, man.getZ(), 4, 0.2, 0.1, 0.2, 0.01);
                mind.shown(level, by);
            }
        }
    }

    // =====================================================================================
    // Getroffen
    // =====================================================================================

    /** Wie viel ihn dieser Treffer wirklich kostet. */
    public float harm(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FIRE)) {
            this.scar = 3;
        }
        if (this.flaw == Flaw.FIRE && source.is(DamageTypeTags.IS_FIRE)) {
            return amount * 1.6f;
        }
        Entity by = source.getEntity();
        if (this.flaw == Flaw.REAR && by != null && source.getDirectEntity() != null) {
            Vec3 from = source.getDirectEntity().position().subtract(this.me.position()).multiply(1.0, 0.0, 1.0);
            if (from.lengthSqr() > 0.05 && from.normalize().dot(this.f.forward()) < -0.35) {
                level.sendParticles(ParticleTypes.CRIT, this.me.getX(), this.me.getY(0.65), this.me.getZ(), 14, 0.25, 0.3, 0.25, 0.25);
                this.f.sound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.7f);
                this.shown(level, by);
                return amount * 1.8f;
            }
        }
        return amount;
    }

    /** Nach dem Treffer: Lauf, solange du kannst. */
    public void hurt(ServerLevel level, DamageSource source) {
        Entity by = source.getEntity();
        ServerPlayer player = by instanceof ServerPlayer direct ? direct : by != null && DragonWar.ownerOf(by instanceof LivingEntity living ? living : this.me) instanceof UUID owner
                && level.getPlayerByUUID(owner) instanceof ServerPlayer lord ? lord : null;
        if (this.rival != null && by != null && !by.getUUID().equals(this.rival)) {
            this.endDuel(level, "meddled");
        }
        if (this.flaw == Flaw.TEMPER && source.getDirectEntity() instanceof Projectile && by instanceof LivingEntity shooter && this.rest <= 0 && !this.duels()) {
            this.furious = level.getGameTime() + 200;
            this.rest = 260;
            this.f.order(null);
            this.f.rouse(this.furious);
            this.me.setTarget(shooter);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.me.getX(), this.me.getEyeY() + 0.4, this.me.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
            this.f.sound(ModSounds.SOLDIER_WARCRY.get(), 1.6f, 0.7f);
            this.shown(level, by);
        }
        if (!this.tried && !this.duels() && this.me.isAlive() && this.me.getHealth() < this.me.getMaxHealth() * DESPERATE && player != null && !this.me.isPassenger()) {
            this.tried = true;
            float chance = this.quirk == Quirk.DUEL ? 0.3f : this.quirk == Quirk.IRON ? 0.4f : 0.62f;
            if (this.me.getRandom().nextFloat() < chance) {
                this.flee(level, player);
            }
        }
    }

    // =====================================================================================
    // Flucht
    // =====================================================================================

    /** Er wirft einen Rauchtopf und macht sich davon. */
    public void flee(ServerLevel level, ServerPlayer from) {
        this.tried = true;
        this.flight = FLIGHT;
        this.unseen = 0;
        this.hunter = from.getUUID();
        this.lured = 0;
        this.f.rest();
        if (this.f.command() != null) {
            this.f.command().dismiss();
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.me.getX(), this.me.getY() + 0.6, this.me.getZ(), 26, 0.9, 0.5, 0.9, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, this.me.getX(), this.me.getY() + 0.8, this.me.getZ(), 40, 1.1, 0.6, 1.1, 0.03);
        this.f.sound(SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.7f);
        this.f.sound(ModSounds.TROOP_HORN_RETREAT.get(), 1.6f, 1.1f);
        this.slow(Attributes.MOVEMENT_SPEED, HASTE, 0.22);
        Captain captain = this.captain(level);
        if (captain != null) {
            from.sendSystemMessage(net.minecraft.network.chat.Component.translatable("captain.kingdomsatwar.runs", captain.fullName().withStyle(net.minecraft.ChatFormatting.GOLD))
                    .withStyle(net.minecraft.ChatFormatting.YELLOW), true);
        }
        this.f.order(this.escape(level, from));
    }

    private TroopOrder escape(ServerLevel level, LivingEntity from) {
        Vec3 away = this.me.position().subtract(from.position()).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 0.01 ? this.f.forward() : away.normalize();
        Vec3 best = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(this.me, 18, 7, from.position());
        Vec3 to = best != null ? best : this.f.ground(this.me.position().add(away.scale(16.0)));
        return new TroopOrder(TroopOrder.Kind.FLEE, to, this.me.getYRot(), level.getGameTime() + 60, false);
    }

    private void run(ServerLevel level) {
        this.flight--;
        ServerPlayer from = this.hunter != null && level.getPlayerByUUID(this.hunter) instanceof ServerPlayer player ? player : null;
        double off = from == null ? 1000.0 : Math.sqrt(from.distanceToSqr(this.me));
        this.unseen = from == null || off > 11.0 && !from.hasLineOfSight(this.me) ? this.unseen + 1 : 0;
        if (off > AWAY || this.unseen > 40) {
            this.vanish(level, from);
            return;
        }
        if (this.flight % 12 == 0 && this.me.onGround()) {
            level.sendParticles(ParticleTypes.POOF, this.me.getX(), this.me.getY() + 0.1, this.me.getZ(), 2, 0.2, 0.05, 0.2, 0.01);
        }
        TroopOrder order = this.f.order();
        if (this.flight <= 0) {
            // in die Enge getrieben: Jetzt kämpft er bis zum Schluss
            this.slow(Attributes.MOVEMENT_SPEED, HASTE, 0.0);
            this.f.order(null);
            this.f.rouse(level.getGameTime() + 200);
            if (from != null) {
                this.me.setTarget(from);
            }
        } else if (from != null && (order == null || order.kind() != TroopOrder.Kind.FLEE || order.until() - level.getGameTime() < 25
                || this.me.position().subtract(order.place()).horizontalDistanceSqr() < 4.0)) {
            this.f.order(this.escape(level, from));
        }
    }

    private void vanish(ServerLevel level, @Nullable ServerPlayer from) {
        this.flight = 0;
        Captains.escaped(level, this.id, from, this.scar);
        RealmState state = RealmState.of(level);
        if (this.me.raid() == null && this.me.watch() == null) {
            state.warriorFallen(this.me.realm());
            state.save(level);
        }
        RealmRaids.yielded(level, this.me);
        level.sendParticles(ParticleTypes.POOF, this.me.getX(), this.me.getY() + 1.0, this.me.getZ(), 16, 0.3, 0.6, 0.3, 0.02);
        this.me.forgetCaptain();
        this.me.discard();
    }

    // =====================================================================================
    // Zweikampf
    // =====================================================================================

    /** „Nur du und ich.“ Seine Leute bilden einen Kreis und halten still, solange der Gegner darin bleibt. */
    private void challenge(ServerLevel level, ServerPlayer player) {
        double off = this.f.flat(player);
        TroopCommand command = this.f.command();
        if (command == null || off > 15.0 || off < 3.0 || this.me.getHealth() < this.me.getMaxHealth() * 0.6f || Math.abs(player.getY() - this.me.getY()) > 3.0
                || !this.me.getSensing().hasLineOfSight(player) || command.men().size() < 3 || player.isPassenger()) {
            return;
        }
        this.duelWith(level, player);
    }

    /** (auch für Tests und Vorführungen) */
    public void duelWith(ServerLevel level, LivingEntity player) {
        this.dueled = true;
        this.rival = player.getUUID();
        Vec3 way = player.position().subtract(this.me.position()).multiply(1.0, 0.0, 1.0);
        this.ring = this.f.ground(this.me.position().add(way.scale(0.5)));
        this.f.rest();
        this.f.start(level, "befehl");
        this.f.sound(ModSounds.TROOP_HORN_ADVANCE.get(), 2.0f, 0.8f);
        Captain captain = this.captain(level);
        if (captain != null && player instanceof ServerPlayer reader) {
            reader.sendSystemMessage(net.minecraft.network.chat.Component.translatable("captain.kingdomsatwar.duel", captain.fullName().withStyle(net.minecraft.ChatFormatting.WHITE))
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        if (this.f.command() != null) {
            this.f.command().circle(level, player, this.ring);
        }
    }

    private void duel(ServerLevel level) {
        if (this.me.tickCount % 10 != 1) {
            return;
        }
        LivingEntity player = this.rival != null && level.getEntity(this.rival) instanceof LivingEntity present ? present : null;
        if (player == null || !player.isAlive() || player.isSpectator()) {
            this.rival = null;                                                               // (gefallen: Den Sieg zählt RealmWarriorEntity)
            return;
        }
        if (player.position().subtract(this.ring).horizontalDistance() > COWARD) {
            this.endDuel(level, "coward");
            return;
        }
        if (this.me.getHealth() < this.me.getMaxHealth() * 0.16f) {
            // geschlagen, in Ehren: Er ergibt sich, und seine Leute verlieren den Mut
            this.rival = null;
            if (this.f.command() != null) {
                this.f.command().dismiss();
            }
            Courage.rout(level, this.me, 30.0);
            if (player instanceof ServerPlayer victor) {
                this.me.yieldTo(level, victor);
            }
            return;
        }
        this.me.setTarget(player);
        if (this.f.command() != null) {
            this.f.command().circle(level, player, this.ring);
        }
    }

    private void endDuel(ServerLevel level, String why) {
        if (this.rival != null && level.getPlayerByUUID(this.rival) instanceof ServerPlayer player) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("captain.kingdomsatwar.duel." + why).withStyle(net.minecraft.ChatFormatting.RED));
        }
        this.rival = null;
        if (this.f.command() != null) {
            this.f.command().dismiss();
            this.f.command().stormy(level);
        }
    }

    /** Wie hart er selbst zuschlägt. */
    public float might(ServerLevel level) {
        float might = 1.0f;
        if (this.drunk > level.getGameTime()) {
            might *= 0.6f;
        }
        if (this.furious > level.getGameTime()) {
            might *= 1.15f;
        }
        return might;
    }

    /** (für Tests) */
    public int resting() {
        return this.rest;
    }

    static float turn(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0f;
    }
}
