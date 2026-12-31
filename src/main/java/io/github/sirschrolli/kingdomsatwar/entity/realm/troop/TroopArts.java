package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import static io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopAct.of;

import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Kampfkunst der Truppen (seit 2.0): je Rolle, was sie kann, wann sie es wählt und was dabei geschieht. Schwertkämpfer decken sich mit
 * dem Schild und stoßen damit zu, Pikeniere halten auf Abstand und stemmen sich gegen Reiter, Hellebardiere haken Reiter aus dem Sattel,
 * Berserker reißen Schilde herunter, Meuchler stechen in den Rücken.
 */
public final class TroopArts {
    private static final Map<WarriorRole, List<TroopAct>> ALL;

    static {
        Map<WarriorRole, List<TroopAct>> all = new EnumMap<>(WarriorRole.class);
        for (WarriorRole role : WarriorRole.values()) {
            all.put(role, switch (TroopStyle.of(role).kind()) {
                case "sword" -> sword();
                case "long" -> longsword();
                case "great" -> greatsword();
                case "halberd" -> halberd();
                case "pike" -> pike();
                case "axes" -> axes();
                case "knives" -> knives();
                case "scout" -> scout();
                case "banner" -> banner();
                case "staff" -> staff();
                case "pot" -> pot();
                case "heal" -> heal();
                case "drum" -> drum();
                case "bow" -> bow(role == WarriorRole.LONGBOWMAN);
                case "xbow" -> crossbow();
                case "rider" -> rider();
                case "riderbow" -> bow(false).stream().filter(act -> act.clip.equals("spannt") || act.clip.equals("schiesst")).toList();
                default -> List.of();
            });
        }
        ALL = Map.copyOf(all);
    }

    private TroopArts() {}

    public static List<TroopAct> arts(WarriorRole role) {
        return ALL.get(role);
    }

    private static final Map<io.github.sirschrolli.kingdomsatwar.war.captain.CaptainKit, List<TroopAct>> CAPTAINS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Was ein Hauptmann mit dieser Waffe kann (Teil 10): die Hiebe seiner Truppe, dazu Befehl und (mit freier Hand) das Horn. */
    static List<TroopAct> captain(io.github.sirschrolli.kingdomsatwar.war.captain.CaptainKit kit) {
        return CAPTAINS.computeIfAbsent(kit, k -> {
            List<TroopAct> own = arts(WarriorRole.CAPTAIN);
            if (k.like() == WarriorRole.CAPTAIN) {
                return own;
            }
            List<TroopAct> out = new java.util.ArrayList<>(arts(k.like()));
            for (TroopAct act : own) {
                if (act.clip.equals("befehl") || act.clip.equals("blaest") && k.horn()) {
                    out.add(act);
                }
            }
            return List.copyOf(out);
        });
    }

    /** Die Antwort auf einen abgefangenen Schlag ({@code null}: keine). */
    static @Nullable String counter(String kind) {
        return switch (kind) {
            case "sword" -> "konter";
            case "long" -> "unterhau";
            case "great" -> "unterhau";
            case "halberd" -> "stielstoss";
            case "axes" -> "kreuz";
            case "knives" -> "doppelzahn";
            case "scout" -> "stich";
            default -> null;
        };
    }

    // =====================================================================================
    // Schwert und Schild
    // =====================================================================================

    private static List<TroopAct> sword() {
        return List.of(
                of("oberhau").range(0.0, 2.6).weight(10).rest(30, 18).hit(1.0f, 50.0f, 0.1),
                of("doppelhau").range(0.0, 2.4).weight(8).rest(70, 22).track(6, 14).flurry().hit(0.62f, 55.0f, 0.0),
                of("stich").range(1.5, 2.9).weight(8).rest(40, 16).track(7, 12).on("hit", (f, level, i) -> f.thrust(level, i, 0.4, 1.0f, 0.1, 1)),
                of("schildstoss").range(0.0, 2.1).weight(5).rest(120, 12).favor(s -> s.busy() || s.blocking() ? 3.5 : s.struck() >= 2 ? 2.0 : 1.0)
                        .on("hit", (f, level, i) -> bash(f, level, i, 0.45f, 0.9)),
                of("ansturm").range(3.4, 6.6).weight(9).rest(170, 18).track(9, 16).favor(s -> s.shooting() || s.fleeing() ? 1.6 : 1.0)
                        .on("hit", (f, level, i) -> bash(f, level, i, 0.75f, 1.0)),
                of("drehhau").range(0.0, 2.4).weight(3).rest(90, 22).flurry().favor(s -> s.foes() >= 2 ? 4.0 : 1.0).hit(0.6f, 180.0f, 0.15),
                of("konter").weight(0).rest(0, 14).track(4, 30).hit(1.1f, 55.0f, 0.15),
                // hinter dem Schild voran: gegen Schützen, und wenn er gerade viel einstecken musste
                of("wall").range(1.5, 18.0).weight(9).rest(80, 0).free().mobile().soft().hold(34).track(34, 14)
                        .when(s -> s.shooting() && s.distance() > 3.5 || s.struck() >= 3 && s.distance() < 4.0)
                        .follow("konter", 0.35f, 9).follow("stich", 0.3f, 18),
                of("schildwall").weight(0).free().mobile().hold(100000).rest(0, 0).track(0, 0.0f),
                of("wallstich").weight(0).free().rest(0, 12).on("hit", (f, level, i) -> f.thrust(level, i, 0.5, 0.9f, 0.2, 1)));
    }

    /** Mit dem Schild gerammt: wenig Schaden, aber er wirft zurück, unterbricht beim Essen und bremst. */
    private static void bash(TroopFighter f, ServerLevel level, int index, float factor, double knock) {
        for (LivingEntity victim : f.sweep(level, index, 45.0f, factor, knock, 0.05)) {
            if (victim.isUsingItem() && !victim.isBlocking()) {
                victim.stopUsingItem();
            }
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 22, 1, false, false), f.me);
            f.sound(SoundEvents.SHIELD_BLOCK.value(), 0.9f, 0.6f);
        }
    }

    // =====================================================================================
    // Langschwert (der Hauptmann)
    // =====================================================================================

    private static List<TroopAct> longsword() {
        return List.of(
                of("zornhau").range(0.0, 3.0).weight(9).rest(90, 22).track(18, 9).flurry().hit(0.68f, 60.0f, 0.1),
                of("unterhau").range(0.0, 2.8).weight(8).rest(50, 18).track(8, 16).on("hit", (f, level, i) -> f.sweep(level, i, 60.0f, 1.05f, 0.2, 0.28)),
                of("halbschwert").range(2.6, 5.4).weight(9).rest(80, 18).track(9, 16).on("hit", (f, level, i) -> f.thrust(level, i, 0.45, 1.15f, 0.2, 2)),
                of("scheitelhau").range(2.8, 5.8).weight(7).rest(140, 26).track(7, 20).heavy()
                        .on("jump", (f, level, i) -> pounce(f, 14, 1.0, 1.9)).on("hit", (f, level, i) -> chop(f, level, i, 1.45f)),
                of("windmuehle").range(1.6, 3.8).weight(6).rest(120, 24).track(24, 6).flurry().hit(0.6f, 65.0f, 0.1),
                of("wirbelhau").range(0.0, 2.9).weight(3).rest(150, 28).flurry().favor(s -> s.foes() >= 2 ? 4.0 : 0.6).hit(0.48f, 180.0f, 0.2),
                // „Zum Angriff!“ – und wer in der Nähe ist, greift an
                of("befehl").range(3.5, 30.0).weight(6).rest(460, 8).free().wide(180.0f).favor(s -> s.friends() > 1 ? 1.6 : 1.0).on("order", TroopArts::rally),
                of("blaest").range(9.0, 60.0).weight(8).rest(1800, 6).free().wide(180.0f).on("horn", TroopArts::horn));
    }

    /** Er setzt mit einem Sprung auf seinen Gegner zu und landet {@code away} Blöcke vor ihm. */
    private static void pounce(TroopFighter f, int ticks, double height, double away) {
        LivingEntity target = f.target();
        Vec3 from = f.me.position();
        Vec3 to = target == null ? from.add(f.forward().scale(3.0)) : target.position().subtract(f.toward(target.position()).scale(away));
        Vec3 way = to.subtract(from).multiply(1.0, 0.0, 1.0);
        double far = Math.min(way.length(), 6.0);
        Vec3 land = far < 0.2 ? from : f.ground(from.add(way.normalize().scale(far)));
        if (Math.abs(land.y - from.y) < 2.6) {
            f.leap(land, ticks, height);
        }
        f.sound(ModSounds.SOLDIER_WARCRY.get(), 0.9f, 1.0f + f.random().nextFloat() * 0.15f);
    }

    /** Ein wuchtiger Hieb von oben, der in den Boden fährt. */
    private static void chop(TroopFighter f, ServerLevel level, int index, float factor) {
        f.sweep(level, index, 42.0f, factor, 0.35, 0.0);
        Vec3 at = f.ground(f.me.position().add(f.forward().scale(1.7)));
        var ground = level.getBlockState(net.minecraft.core.BlockPos.containing(at.x, at.y - 0.2, at.z));
        if (!ground.isAir()) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, 14, 0.4, 0.1, 0.4, 0.08);
        }
        f.sound(SoundEvents.PLAYER_ATTACK_CRIT, 0.9f, 0.65f);
    }

    /** Der Hauptmann weist mit dem Schwert auf den Gegner: Seine Leute greifen an und fassen neuen Mut. */
    private static void rally(TroopFighter f, ServerLevel level, int index) {
        LivingEntity target = f.target();
        long until = level.getGameTime() + 140;
        f.sound(ModSounds.SOLDIER_WARCRY.get(), 1.6f, 0.85f);
        for (RealmWarriorEntity man : f.comrades(level, 18.0)) {
            TroopFighter other = man.fighter();
            if (other != null && man != f.me) {
                other.rouse(until);
                if (target != null && man.getTarget() == null && man.isIntruder(target)) {
                    man.setTarget(target);
                }
            }
        }
    }

    /** Das Horn: Alle im weiten Umkreis hören es und kommen. */
    static void horn(TroopFighter f, ServerLevel level, int index) {
        LivingEntity target = f.target();
        f.sound(f.warrior().role() == WarriorRole.SCOUT ? ModSounds.TROOP_HORN_SCOUT.get() : ModSounds.TROOP_HORN_ADVANCE.get(), 3.0f, 0.97f + f.random().nextFloat() * 0.06f);
        long until = level.getGameTime() + 160;
        for (RealmWarriorEntity man : f.comrades(level, 44.0)) {
            TroopFighter other = man.fighter();
            if (other != null) {
                other.drummed(until);
                if (target != null && man.getTarget() == null && man.isIntruder(target)) {
                    man.setTarget(target);
                }
            }
        }
    }

    // =====================================================================================
    // Bidenhänder (die Doppelsöldner)
    // =====================================================================================

    private static List<TroopAct> greatsword() {
        return List.of(
                of("rundhieb").range(0.0, 3.4).weight(9).rest(50, 20).track(8, 12).favor(s -> s.foes() >= 2 ? 2.2 : 1.0).hit(1.0f, 95.0f, 0.35),
                of("unterhau").range(0.0, 3.2).weight(7).rest(60, 20).on("hit", (f, level, i) -> f.sweep(level, i, 60.0f, 1.0f, 0.2, 0.3)),
                of("knieholz").range(0.0, 3.4).weight(6).rest(100, 18).favor(s -> s.fleeing() ? 2.5 : 1.0).on("hit", (f, level, i) -> hamstring(f, level, i, 0.8f, 85.0f)),
                of("zornhau").range(0.0, 3.6).weight(7).rest(120, 26).track(18, 8).flurry().hit(0.62f, 60.0f, 0.15),
                of("scheitelhau").range(3.0, 6.0).weight(8).rest(130, 28).track(7, 20).heavy()
                        .on("jump", (f, level, i) -> pounce(f, 14, 1.0, 2.4)).on("hit", (f, level, i) -> chop(f, level, i, 1.4f)),
                of("windmuehle").range(2.0, 4.6).weight(6).rest(150, 28).track(24, 6).flurry().hit(0.58f, 70.0f, 0.2),
                of("wirbelhau").range(0.0, 3.4).weight(3).rest(160, 30).flurry().favor(s -> s.foes() >= 2 ? 5.0 : 0.5).hit(0.5f, 180.0f, 0.25),
                of("stampfer").range(0.0, 1.7).weight(6).rest(110, 14).wide(180.0f).favor(s -> s.foes() >= 2 ? 2.0 : 1.0).on("hit", (f, level, i) -> stomp(f, level, i)));
    }

    /** In die Beine: Wer getroffen wird, humpelt. */
    private static void hamstring(TroopFighter f, ServerLevel level, int index, float factor, float half) {
        for (LivingEntity victim : f.sweep(level, index, half, factor, 0.05, 0.0)) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, true), f.me);
        }
    }

    /** Ein Tritt auf den Boden, der alle wegstößt, die ihm zu nahe kamen. */
    private static void stomp(TroopFighter f, ServerLevel level, int index) {
        f.sweep(level, index, 180.0f, 0.45f, 1.0, 0.18);
        Vec3 at = f.me.position();
        var ground = level.getBlockState(net.minecraft.core.BlockPos.containing(at.x, at.y - 0.2, at.z));
        if (!ground.isAir()) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, 24, 0.9, 0.1, 0.9, 0.08);
        }
        f.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.6f);
    }

    // =====================================================================================
    // Hellebarde (Hellebardiere und Leibgarde)
    // =====================================================================================

    private static List<TroopAct> halberd() {
        return List.of(
                of("stoss").range(1.4, 3.1).weight(9).rest(34, 17).track(7, 12).on("hit", (f, level, i) -> f.thrust(level, i, 0.4, 1.0f, 0.15, 2)),
                of("doppelstoss").range(1.6, 3.4).weight(7).rest(80, 20).track(12, 9).flurry().on("hit", (f, level, i) -> f.thrust(level, i, 0.4, 0.66f, 0.1, 2)),
                of("rundhieb").range(0.0, 3.0).weight(5).rest(70, 20).favor(s -> s.foes() >= 2 ? 3.0 : 1.0).hit(0.9f, 95.0f, 0.3),
                of("spalter").range(1.0, 3.1).weight(7).rest(110, 28).track(11, 9).heavy().favor(s -> s.blocking() ? 2.5 : 1.0).on("hit", (f, level, i) -> chop(f, level, i, 1.45f)),
                of("haken").range(1.4, 3.3).weight(5).rest(130, 20).favor(s -> s.mounted() ? 9.0 : s.blocking() || s.fleeing() ? 2.5 : 1.0)
                        .on("hook", (f, level, i) -> hook(f, level)).on("hit", (f, level, i) -> f.thrust(level, i, 0.5, 0.9f, 0.3, 1)),
                of("knieholz").range(0.0, 3.0).weight(4).rest(100, 18).favor(s -> s.fleeing() ? 2.5 : 1.0).on("hit", (f, level, i) -> hamstring(f, level, i, 0.75f, 85.0f)),
                of("stielstoss").range(0.0, 2.1).weight(6).rest(60, 12).favor(s -> s.distance() < 1.6 ? 2.6 : 1.0).hit(0.55f, 45.0f, 0.75),
                of("stemmt").range(3.2, 11.0).weight(16).rest(160, 6).free().hold(44).track(44, 8).when(s -> s.mounted() && !s.fleeing() || s.rushing() && s.distance() > 4.0)
                        .each((f, level, t) -> brace(f, level, t, 1.5f)));
    }

    /** Der Haken der Hellebarde: zieht den Gegner heran und Reiter aus dem Sattel. */
    private static void hook(TroopFighter f, ServerLevel level) {
        LivingEntity target = f.target();
        if (target == null || f.flat(target) > 3.6 || f.angleTo(target) > 50.0f || !f.canStrike(target)) {
            return;
        }
        if (target.isPassenger() && !(target.getVehicle() instanceof DragonEntity)) {
            target.stopRiding();
            f.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.7f);
        }
        Vec3 pull = f.toward(target.position()).scale(-0.55);
        target.push(pull.x, 0.08, pull.z);
        target.needsSync = true;
        if (target.isBlocking()) {
            target.stopUsingItem();
        }
    }

    /** Die Waffe in den Boden gestemmt: Wer hineinrennt oder hineinreitet, spießt sich selbst auf. */
    private static void brace(TroopFighter f, ServerLevel level, int t, float factor) {
        LivingEntity target = f.target();
        if (t < 6 || target == null) {
            return;
        }
        double distance = f.flat(target);
        Vec3 speed = Engagement.of(target).speed(target);
        double closing = -speed.dot(f.toward(target.position()));
        LivingEntity hit = target.getVehicle() instanceof LivingEntity mount ? mount : target;
        if (distance < f.style.distance() + 0.9 && f.angleTo(target) < 35.0f && closing > 0.1 && f.once(target)) {
            float force = factor + (float) Math.min(1.2, closing * 3.0);
            f.strike(level, target, force, f.toward(target.position()), 0.6, 0.0);
            if (hit != target && f.canStrike(hit)) {
                f.strike(level, hit, force, f.toward(target.position()), 0.4, 0.0);
            }
            f.sound(SoundEvents.TRIDENT_HIT, 1.0f, 0.7f);
            f.pause = 8;
            f.rest();
        } else if (distance < f.style.distance() - 0.4 || t > 24 && closing < 0.02 && distance > 5.0) {
            f.pause = 4;
            f.rest();
        }
    }

    // =====================================================================================
    // Spieß
    // =====================================================================================

    private static List<TroopAct> pike() {
        return List.of(
                of("stoss").range(1.9, 4.2).weight(10).rest(26, 18).track(6, 10).on("hit", (f, level, i) -> f.thrust(level, i, 0.35, 1.0f, 0.3, 2)),
                of("stoss_hoch").range(1.9, 4.2).weight(3).rest(40, 18).track(7, 10).favor(s -> s.mounted() ? 5.0 : 1.0)
                        .on("hit", (f, level, i) -> f.thrust(level, i, 0.35, 1.1f, 0.2, 1)),
                of("doppelstoss").range(2.0, 4.2).weight(7).rest(80, 22).track(12, 8).flurry().on("hit", (f, level, i) -> f.thrust(level, i, 0.35, 0.66f, 0.25, 2)),
                of("schaftstoss").range(0.0, 2.0).weight(12).rest(50, 10).track(6, 18).hit(0.45f, 55.0f, 1.0),
                of("stemmt").range(4.0, 13.0).weight(18).rest(140, 6).free().hold(50).track(50, 7).when(s -> s.mounted() && !s.fleeing() || s.rushing())
                        .each((f, level, t) -> brace(f, level, t, 1.6f)));
    }

    // =====================================================================================
    // Zwei Äxte (die Berserker)
    // =====================================================================================

    private static List<TroopAct> axes() {
        return List.of(
                of("wechsel").range(0.0, 2.2).weight(10).rest(40, 15).track(12, 14).flurry().hit(0.48f, 55.0f, 0.05),
                of("kreuz").range(0.0, 2.3).weight(6).rest(70, 18).heavy().hit(1.25f, 55.0f, 0.3),
                of("wirbel").range(0.0, 2.3).weight(4).rest(110, 20).flurry().favor(s -> s.foes() >= 2 ? 4.0 : 1.0).hit(0.45f, 180.0f, 0.1),
                of("haken").range(0.0, 2.3).weight(3).rest(90, 14).favor(s -> s.blocking() ? 9.0 : 1.0)
                        .on("hook", (f, level, i) -> tear(f, level)).on("hit", (f, level, i) -> f.sweep(level, i, 50.0f, 1.0f, 0.1, 0.0)),
                of("sprung").range(3.0, 7.0).weight(12).rest(110, 18).track(6, 24).heavy()
                        .on("jump", (f, level, i) -> pounce(f, 12, 1.25, 1.2)).on("hit", (f, level, i) -> chop(f, level, i, 1.35f)),
                of("gebruell").range(3.0, 16.0).weight(9).rest(500, 4).free().wide(180.0f).on("roar", (f, level, i) -> roar(f, level)));
    }

    /** Der Axtbart hakt in den Schildrand und reißt ihn herunter. */
    private static void tear(TroopFighter f, ServerLevel level) {
        LivingEntity target = f.target();
        if (target == null || f.flat(target) > 2.6 || !target.isBlocking() || !f.canStrike(target)) {
            return;
        }
        if (target instanceof Player player) {
            ItemStack shield = player.getItemBlockingWith();
            BlocksAttacks blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
            if (blocks != null) {
                blocks.disable(level, player, 4.0f, shield);
            }
        }
        target.stopUsingItem();
        f.sound(SoundEvents.SHIELD_BREAK.value(), 1.0f, 0.9f);
    }

    /** Das Gebrüll: Er gerät in Rausch – und die anderen Berserker mit ihm. */
    private static void roar(TroopFighter f, ServerLevel level) {
        long until = level.getGameTime() + 240;
        f.sound(ModSounds.SOLDIER_WARCRY.get(), 1.8f, 0.6f);
        f.rouse(until);
        for (RealmWarriorEntity man : f.comrades(level, 14.0)) {
            TroopFighter other = man.fighter();
            if (other != null && man.role() == WarriorRole.BERSERKER) {
                other.rouse(until);
            }
        }
        level.sendParticles(ParticleTypes.ANGRY_VILLAGER, f.me.getX(), f.me.getEyeY() + 0.3, f.me.getZ(), 3, 0.3, 0.1, 0.3, 0.0);
    }

    // =====================================================================================
    // Zwei Dolche (die Meuchler)
    // =====================================================================================

    private static List<TroopAct> knives() {
        return List.of(
                of("doppelzahn").range(0.0, 2.0).weight(9).rest(50, 16).track(16, 12).flurry().hit(0.42f, 55.0f, 0.0),
                of("genickstich").range(0.0, 2.8).weight(14).rest(110, 18).track(9, 26).flurry().when(TroopAct.Scene::behind)
                        .on("hit", (f, level, i) -> backstab(f, level, i)),
                of("wirbelklinge").range(0.0, 2.1).weight(5).rest(90, 18).flurry().favor(s -> s.foes() >= 2 ? 2.5 : 1.0).hit(0.4f, 180.0f, 0.05),
                of("sprungschnitt").range(2.6, 5.6).weight(8).rest(100, 16).track(6, 24)
                        .on("jump", (f, level, i) -> pounce(f, 12, 1.1, 1.0)).on("hit", (f, level, i) -> f.sweep(level, i, 60.0f, 1.2f, 0.1, 0.0)),
                of("messerwurf").range(4.0, 13.0).weight(8).rest(70, 12).free().track(7, 24).on("throw", (f, level, i) -> f.ways.knife(level)));
    }

    /** In den Rücken: mehr als doppelt so tief. */
    private static void backstab(TroopFighter f, ServerLevel level, int index) {
        LivingEntity target = f.target();
        boolean behind = target != null && f.judge(level, target, f.flat(target)).behind();
        for (LivingEntity victim : f.sweep(level, index, 40.0f, behind ? 1.35f : 0.7f, 0.0, 0.0)) {
            if (behind) {
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, victim.getX(), victim.getY(0.7), victim.getZ(), 5, 0.2, 0.2, 0.2, 0.1);
            }
        }
    }

    // =====================================================================================
    // Späher, Bannerträger
    // =====================================================================================

    private static List<TroopAct> scout() {
        return List.of(
                of("hieb").range(0.0, 2.2).weight(10).rest(24, 16).hit(1.0f, 55.0f, 0.1),
                of("stich").range(0.0, 2.4).weight(8).rest(36, 15).on("hit", (f, level, i) -> f.thrust(level, i, 0.4, 1.05f, 0.1, 1)),
                of("blaest").range(7.0, 64.0).weight(20).rest(900, 6).free().wide(180.0f).on("horn", TroopArts::horn));
    }

    private static List<TroopAct> banner() {
        return List.of(
                of("stoss").range(1.2, 3.7).weight(10).rest(40, 22).track(7, 12).on("hit", (f, level, i) -> f.thrust(level, i, 0.45, 1.0f, 0.4, 1)),
                of("schwenkt").range(0.0, 40.0).weight(0).rest(260, 10).free().wide(180.0f).on("order", (f, level, i) -> f.ways.wave(level)),
                of("pflanzt").weight(0).rest(400, 10).free().on("plant", (f, level, i) -> f.sound(SoundEvents.WOOD_PLACE, 1.2f, 0.7f)));
    }

    // =====================================================================================
    // Kampfmagier, Feuertopfwerfer, Feldheiler, Trommler
    // =====================================================================================

    private static List<TroopAct> staff() {
        return List.of(
                of("feuerball").range(4.5, 22.0).weight(10).rest(50, 26).free().track(14, 14).on("charge", (f, level, i) -> f.ways.glow(level))
                        .on("cast", (f, level, i) -> f.ways.fireball(level)),
                of("flammenwand").range(3.0, 13.0).weight(6).rest(220, 24).free().track(12, 14).on("charge", (f, level, i) -> f.ways.glow(level))
                        .on("cast", (f, level, i) -> f.ways.flames(level)),
                of("blitz").range(5.0, 20.0).weight(6).rest(240, 26).free().track(9, 14).on("charge", (f, level, i) -> f.ways.glow(level))
                        .on("cast", (f, level, i) -> f.ways.lightning(level)),
                of("schutz").range(3.0, 40.0).weight(0).rest(420, 14).free().wide(180.0f).on("cast", (f, level, i) -> f.ways.ward(level)),
                of("stoss").range(0.0, 2.7).weight(14).rest(30, 14).hit(0.9f, 50.0f, 0.9));
    }

    private static List<TroopAct> pot() {
        return List.of(
                of("wirft").range(4.5, 17.0).weight(10).rest(60, 34).free().track(18, 12)
                        .on("light", (f, level, i) -> f.sound(SoundEvents.FLINTANDSTEEL_USE, 0.8f, 1.0f)).on("throw", (f, level, i) -> f.ways.pot(level)),
                of("schlaegt").range(0.0, 1.8).weight(10).rest(24, 14).hit(0.8f, 55.0f, 0.7));
    }

    private static List<TroopAct> heal() {
        return List.of(
                of("verbindet").weight(0).rest(50, 10).free().on("heal", (f, level, i) -> f.ways.bandage(level)),
                of("reicht").weight(0).rest(90, 12).free().on("throw", (f, level, i) -> f.ways.remedy(level)),
                of("schlaegt").range(0.0, 1.9).weight(10).rest(30, 18).hit(1.0f, 50.0f, 0.6));
    }

    private static List<TroopAct> drum() {
        return List.of(
                of("trommelt").weight(0).rest(0, 0).free().mobile().soft().hold(200).on("beat", (f, level, i) -> f.ways.beat(level, 0.55f)),
                of("trommelt_schnell").weight(0).rest(0, 0).free().mobile().soft().hold(200).on("beat", (f, level, i) -> f.ways.beat(level, 0.65f)),
                of("wirbelt").weight(0).rest(300, 4).free().on("order", (f, level, i) -> f.ways.roll(level)).on("beat", (f, level, i) -> f.ways.beat(level, 0.9f)),
                of("schlaegt").range(0.0, 1.9).weight(10).rest(30, 16).hit(1.0f, 50.0f, 0.5));
    }

    // =====================================================================================
    // Bogen und Armbrust (auch im Sattel)
    // =====================================================================================

    private static List<TroopAct> bow(boolean longbow) {
        return List.of(
                of("spannt").weight(0).rest(0, 0).free().mobile().hold(70).track(70, 16).each((f, level, t) -> f.ways.aim(level, t, false)),
                of("spannt_schnell").weight(0).rest(120, 0).free().mobile().hold(50).track(50, 20).each((f, level, t) -> f.ways.aim(level, t, false)),
                of("spannt_hoch").weight(0).rest(0, 0).free().hold(80).track(80, 14).each((f, level, t) -> f.ways.aim(level, t, true)),
                of("schiesst").weight(0).rest(0, longbow ? 30 : 20).free().mobile().track(2, 20).on("shoot", (f, level, i) -> f.ways.arrow(level, false)),
                of("schiesst_hoch").weight(0).rest(0, longbow ? 34 : 26).free().track(2, 14).on("shoot", (f, level, i) -> f.ways.arrow(level, true)),
                of("schlaegt").range(0.0, 2.1).weight(10).rest(40, 14).hit(0.6f, 60.0f, 0.8));
    }

    private static List<TroopAct> crossbow() {
        return List.of(
                of("schiesst").weight(0).rest(0, 8).free().track(1, 20).on("shoot", (f, level, i) -> f.ways.bolt(level)),
                of("laedt").weight(0).rest(0, 10).free().mobile().track(0, 0.0f).on("click", (f, level, i) -> f.ways.cocked(level)),
                of("stellt").weight(0).rest(600, 4).free().on("plant", (f, level, i) -> f.ways.plant(level)),
                of("duckt").weight(0).rest(0, 0).free().soft().hold(30),
                of("kolben").range(0.0, 1.9).weight(10).rest(36, 14).hit(0.55f, 55.0f, 0.8));
    }

    // =====================================================================================
    // Lanze
    // =====================================================================================

    private static List<TroopAct> rider() {
        return List.of(
                of("lanzenstoss").weight(0).rest(20, 0).free().mobile().track(20, 12).on("hit", (f, level, i) -> f.ways.couch(level, i)),
                of("hochstoss").weight(0).rest(20, 0).free().mobile().track(20, 12).on("hit", (f, level, i) -> f.ways.couch(level, i)));
    }
}
