package io.github.sirschrolli.kingdomsatwar.festival.ball;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feud;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was auf dem Ball dazwischenkommt (seit 2.0): Ein Mundschenk hält dem Gastgeber einen Kelch hin – kennt ihn keiner und steigen grüne Bläschen auf, ist er vergiftet –, oder zwei Herrscher
 * geraten mitten auf dem Parkett aneinander, und der Gastgeber muss etwas sagen.
 */
final class BallTrouble {
    private enum Kind {POISON, QUARREL}

    static final String POISON = "gift";
    static final String HARMLESS = "wein";
    static final String QUARREL = "streit";
    /** So weit treten alle zurück, wenn zwei sich streiten. */
    private static final double RING = 2.8;
    /** So lange hält der Mundschenk ihm den Kelch hin, so lange zanken die beiden. */
    private static final int OFFERS = 640;
    private static final int SHOUTS = 860;
    private static final int TOAST = 18;
    private static final int CAUSES = 3;
    private static final int LINES = 3;

    private final BallNight night;
    private final Kind kind;
    private final List<RevellerEntity> actors = new ArrayList<>();
    private int t;
    private int step;
    private boolean over;
    // der Kelch
    private boolean poison;
    private @Nullable RevellerEntity stranger;
    private @Nullable Realm sender;
    private BallNight.@Nullable Guest victim;
    // der Streit
    private BallNight.@Nullable Guest first;
    private BallNight.@Nullable Guest second;
    private int cause;
    private boolean joked;

    private BallTrouble(BallNight night, Kind kind) {
        this.night = night;
        this.kind = kind;
    }

    /** Irgendetwas passiert ({@code wish}: genau dies). {@code null}: Heute bleibt alles ruhig. */
    static @Nullable BallTrouble start(ServerLevel level, BallNight night, ServerPlayer host, @Nullable String wish) {
        RandomSource random = level.getRandom();
        List<BallNight.Guest> rulers = new ArrayList<>(night.guests.stream().filter(guest -> guest.ruler && guest.realm != null && !guest.gone).toList());
        boolean quarrel = wish == null ? random.nextBoolean() && rulers.size() >= 2 : wish.equals(QUARREL);
        if (quarrel) {
            if (rulers.size() < 2) {
                return null;
            }
            BallTrouble out = new BallTrouble(night, Kind.QUARREL);
            out.first = rulers.remove(random.nextInt(rulers.size()));
            out.second = rulers.get(random.nextInt(rulers.size()));
            for (Feud feud : Feuds.all(level.getServer().overworld())) {
                // (liegen zwei von ihnen ohnehin im Streit, sind es die)
                BallNight.Guest a = ruler(night, feud.a());
                BallNight.Guest b = ruler(night, feud.b());
                if (a != null && b != null) {
                    out.first = a;
                    out.second = b;
                }
            }
            out.cause = random.nextInt(CAUSES);
            out.actors.add(out.first.who);
            out.actors.add(out.second.who);
            Vec3 center = night.room.floor().center();
            Vec3 side = night.room.floor().beside().scale(0.95);
            for (BallNight.Guest guest : List.of(out.first, out.second)) {
                guest.who.led(false);
                guest.who.tool("");
                guest.who.loop("", 0L);
                guest.who.send(guest == out.first ? center.add(side) : center.subtract(side), 0.56);
            }
            night.trouble = out;                                                               // (die beiden gehören dazu, alle anderen treten zurück)
            night.makeRoom(level, center, RING);
            return out;
        }
        BallTrouble out = new BallTrouble(night, Kind.POISON);
        out.poison = wish == null ? random.nextInt(100) < 70 : wish.equals(POISON);
        out.stranger = night.enter(level, out.poison ? "false_cupbearer" : "cupbearer", false);
        if (out.stranger == null) {
            return null;
        }
        out.sender = enemy(level, host.getUUID());
        out.stranger.tool("k_tray");
        out.stranger.loop("serviert", level.getGameTime());
        out.actors.add(out.stranger);
        return out;
    }

    private static BallNight.@Nullable Guest ruler(BallNight night, Realm realm) {
        return night.guests.stream().filter(guest -> guest.ruler && guest.realm == realm && !guest.gone).findFirst().orElse(null);
    }

    /** Wer ihn geschickt haben könnte: ein Reich, das mit dem Gastgeber im Krieg liegt, oder das ihn am wenigsten leiden kann. */
    private static @Nullable Realm enemy(ServerLevel level, UUID host) {
        ServerLevel home = level.getServer().overworld();
        RealmState state = RealmState.of(home);
        Realm worst = null;
        int least = Goodwill.Mood.POLITE.from;
        for (Realm realm : state.known()) {
            if (state.isConquered(realm) || state.isLordFallen(realm)) {
                continue;
            }
            int value = Goodwill.of(home, realm, host) - (Diplomacy.standing(home, realm, host) == Diplomacy.Standing.WAR ? 200 : 0);
            if (value < least) {
                least = value;
                worst = realm;
            }
        }
        return worst;
    }

    boolean busy(RevellerEntity who) {
        return this.actors.contains(who);
    }

    /** {@code false}: Es ist ausgestanden. */
    boolean tick(ServerLevel level, @Nullable ServerPlayer host) {
        this.t++;
        if (this.kind == Kind.POISON) {
            this.cup(level, host);
        } else {
            this.quarrel(level);
        }
        return !this.over;
    }

    private void next(int step) {
        this.step = step;
        this.t = 0;
    }

    // =====================================================================================
    // Der Kelch
    // =====================================================================================

    private void cup(ServerLevel level, @Nullable ServerPlayer host) {
        RevellerEntity who = this.stranger;
        if (who == null || who.isRemoved()) {
            this.over = true;
            return;
        }
        if (this.poison && this.step <= 2 && level.getGameTime() % 4 == 0) {
            // grüne Bläschen steigen aus dem Kelch auf seinem Tablett
            Vec3 ahead = Vec3.directionFromRotation(0.0f, who.yBodyRot);
            Vec3 at = who.position().add(ahead.scale(0.44)).add(ahead.z * 0.52, 1.72, -ahead.x * 0.52);
            level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0.36f, 0.92f, 0.24f), at.x, at.y, at.z, 1, 0.1, 0.04, 0.1, 0.0);
        }
        switch (this.step) {
            case 0 -> {
                if (host == null) {
                    return;
                }
                Vec3 to = host.position();
                Vec3 off = who.position().subtract(to).multiply(1.0, 0.0, 1.0);
                if (off.length() < 2.3) {
                    who.send(null, 0.5);
                    who.face(host.getEyePosition());
                    who.act("bietet_an");
                    host.sendOverlayMessage(Component.translatable("ball.kingdomsatwar.cup.offers").withStyle(ChatFormatting.GOLD));
                    this.next(1);
                } else if (this.t % 10 == 1) {
                    who.send(to.add(off.normalize().scale(1.6)), 0.5);
                }
            }
            case 1 -> {
                if (host != null) {
                    who.face(host.getEyePosition());
                    if (this.t % 70 == 69) {
                        who.act("bietet_an");
                    }
                    if (this.t == 80 && this.poison && this.night.herald != null) {
                        host.sendOverlayMessage(Component.translatable("ball.kingdomsatwar.cup.whisper", this.night.herald.getDisplayName()).withStyle(ChatFormatting.YELLOW));
                    }
                    if (host.distanceToSqr(who) > 30.0) {
                        this.next(0);
                        return;
                    }
                }
                if (this.t > OFFERS) {
                    this.another(level);
                }
            }
            case 2 -> {
                BallNight.Guest guest = this.victim;
                if (guest == null || guest.gone) {
                    this.over = true;
                    this.home(level, who);
                } else if (who.distanceToSqr(guest.who) < 4.4 || this.t > 200) {
                    who.send(null, 0.5);
                    who.face(guest.who.getEyePosition());
                    guest.who.face(who.getEyePosition());
                    who.act("bietet_an");
                    guest.who.act("stoesst_an");
                    this.next(3);
                }
            }
            case 3 -> {
                if (this.t == 46 && this.victim != null) {
                    Component name = this.victim.who.getDisplayName();
                    if (this.poison) {
                        this.victim.who.kneels(true);
                        level.playSound(null, this.victim.who.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 1.0f, 0.9f);
                        level.playSound(null, this.victim.who.blockPosition(), ModSounds.human(this.victim.lady).hurt().get(), SoundSource.NEUTRAL, 1.0f, 0.9f);
                        this.night.say(level, Component.translatable("ball.kingdomsatwar.cup.guest", name).withStyle(ChatFormatting.RED));
                        if (host != null && this.victim.realm != null) {
                            this.night.pleased(level, host, this.victim.realm, -12);
                        }
                        this.flees(level, who);
                    } else {
                        this.night.say(level, Component.translatable("ball.kingdomsatwar.cup.guest.good", name).withStyle(ChatFormatting.GOLD));
                        this.home(level, who);
                    }
                }
                if (this.t > 170) {
                    if (this.victim != null && this.poison) {
                        this.victim.who.kneels(false);
                    }
                    this.over = true;
                }
            }
            // er ist gefasst: Die Wachen nehmen ihn in die Mitte und führen ihn hinaus
            case 4 -> {
                if (this.t == 90) {
                    for (RevellerEntity one : this.actors) {
                        one.loop("", 0L);
                        one.send(this.night.room.hall().outside(level, 6.0), 0.44);
                    }
                }
                if (this.t > 100) {
                    this.over = true;
                }
            }
            default -> {
                if (this.t > 60) {
                    this.over = true;
                }
            }
        }
    }

    /** Der Gastgeber will nicht: Dann bekommt ein anderer den Kelch. */
    private void another(ServerLevel level) {
        List<BallNight.Guest> all = this.night.guests.stream().filter(guest -> !guest.gone && guest.realm != null).toList();
        if (all.isEmpty()) {
            all = this.night.guests.stream().filter(guest -> !guest.gone).toList();
        }
        RevellerEntity who = this.stranger;
        if (all.isEmpty() || who == null) {
            this.over = true;
            return;
        }
        this.victim = all.get(level.getRandom().nextInt(all.size()));
        this.actors.add(this.victim.who);
        this.victim.who.tool("");
        this.victim.who.loop("", 0L);
        this.victim.who.send(null, 0.5);
        Vec3 at = this.victim.who.position();
        who.send(at.add(who.position().subtract(at).multiply(1.0, 0.0, 1.0).normalize().scale(1.5)), 0.5);
        this.next(2);
    }

    /** Er war einer von den Guten: Er bedient weiter. */
    private void home(ServerLevel level, RevellerEntity who) {
        this.night.cupbearers.add(who);
        this.night.settle(level, who);
        who.tool("k_tray");
        who.loop("serviert", level.getGameTime());
    }

    private void flees(ServerLevel level, RevellerEntity who) {
        who.tool("");
        who.loop("", 0L);
        who.send(this.night.room.hall().outside(level, 8.0), 0.9);
    }

    private void drink(ServerLevel level, ServerPlayer host, RevellerEntity who) {
        level.playSound(null, host.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
        if (this.poison) {
            host.addEffect(new MobEffectInstance(MobEffects.POISON, 260, 1));
            host.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 300, 0));
            host.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 0));
            level.playSound(null, host.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0f, 0.9f);
            this.night.say(level, Component.translatable("ball.kingdomsatwar.cup.drunk").withStyle(ChatFormatting.RED));
            this.flees(level, who);
        } else {
            host.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 0));
            host.sendOverlayMessage(Component.translatable("ball.kingdomsatwar.cup.good").withStyle(ChatFormatting.GOLD));
            this.home(level, who);
        }
        this.next(5);
    }

    /** Gefasst. {@code talks}: Er verrät, wer ihn geschickt hat. */
    private void caught(ServerLevel level, ServerPlayer host, RevellerEntity who, boolean talks) {
        who.tool("");
        who.loop("ergeben", level.getGameTime());
        level.playSound(null, who.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 1.0f, 1.0f);
        Vec3 side = Vec3.directionFromRotation(0.0f, who.yBodyRot + 90.0f);
        for (int i = -1; i <= 1; i += 2) {
            RevellerEntity guard = this.night.enter(level, "royal_guard", false);
            if (guard != null) {
                guard.tool("wp_longsword");
                guard.teleportTo(who.getX() + side.x * 1.1 * i, who.getY(), who.getZ() + side.z * 1.1 * i);
                guard.setYRot(who.getYRot());
                guard.setYBodyRot(who.getYRot());
                this.actors.add(guard);
            }
        }
        for (BallNight.Guest guest : this.night.guests) {
            if (guest.ruler && guest.realm != null && !guest.gone) {
                this.night.pleased(level, host, guest.realm, guest.realm == this.sender ? 0 : 4);
            }
        }
        if (talks && this.sender != null) {
            this.night.say(level, Component.translatable("ball.kingdomsatwar.cup.confess", this.sender.shortName()).withStyle(ChatFormatting.GOLD));
            host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.cup.confess", this.sender.shortName()).withStyle(ChatFormatting.YELLOW));
        } else {
            this.night.say(level, Component.translatable("ball.kingdomsatwar.cup.caught").withStyle(ChatFormatting.GOLD));
        }
        Coins.give(host, 36);
        host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.cup.purse", Coins.format(36)).withStyle(ChatFormatting.GRAY));
        Achievements.grant(host, "kingdoms/ball_poison");
        this.next(4);
    }

    // =====================================================================================
    // Der Streit
    // =====================================================================================

    private void quarrel(ServerLevel level) {
        BallNight.Guest a = this.first;
        BallNight.Guest b = this.second;
        if (a == null || b == null || a.gone || b.gone) {
            this.over = true;
            return;
        }
        if (this.step == 0) {
            if (a.who.there(1.0) && b.who.there(1.0) || this.t > 200) {
                this.next(1);
                for (BallNight.Guest guest : List.of(a, b)) {
                    guest.who.send(null, 0.5);
                    guest.who.loop("droht", level.getGameTime());
                }
                for (BallNight.Guest guest : this.night.guests) {
                    if (!this.actors.contains(guest.who) && !guest.gone) {
                        guest.who.act("schaut");
                    }
                }
            }
            return;
        }
        if (this.step == 1) {
            a.who.face(b.who.getEyePosition());
            b.who.face(a.who.getEyePosition());
            if (this.t % 74 == 2) {
                int line = this.t / 74;
                BallNight.Guest speaks = line % 2 == 0 ? a : b;
                level.playSound(null, speaks.who.blockPosition(), ModSounds.humanNo(speaks.lady), SoundSource.NEUTRAL, 1.2f, speaks.who.getVoicePitch());
                this.night.say(level, line == LINES ? Component.translatable("ball.kingdomsatwar.quarrel.hint").withStyle(ChatFormatting.YELLOW)
                        : Component.translatable("ball.kingdomsatwar.quarrel." + this.cause + "." + line % LINES, speaks.who.getDisplayName()).withStyle(ChatFormatting.RED));
            }
            for (BallNight.Guest guest : this.night.guests) {
                if (!guest.gone && !this.actors.contains(guest.who) && guest.who.tickCount % 10 == 0 && guest.who.there(1.3)) {
                    guest.who.face(this.night.room.floor().center().add(0.0, 1.5, 0.0));
                }
            }
            if (this.t > SHOUTS) {
                // niemand hat etwas gesagt: Beide gehen
                this.night.say(level, Component.translatable("ball.kingdomsatwar.quarrel.ignored").withStyle(ChatFormatting.GRAY));
                this.out(level, a, -6);
                this.out(level, b, -6);
                this.over = true;
            }
            return;
        }
        if (this.t > 60) {
            for (BallNight.Guest guest : List.of(a, b)) {
                if (!guest.gone) {
                    this.night.settle(level, guest.who);
                }
            }
            this.over = true;
        }
    }

    private void out(ServerLevel level, BallNight.Guest guest, int goodwill) {
        if (guest.realm != null) {
            if (level.getPlayerByUUID(this.night.host) instanceof ServerPlayer host) {
                this.night.pleased(level, host, guest.realm, goodwill);
            } else {
                Goodwill.add(level, guest.realm, this.night.host, goodwill);
            }
        }
        this.night.storm(level, guest);
    }

    private void peace(ServerLevel level, ServerPlayer host, BallNight.Guest a, BallNight.Guest b, int goodwill) {
        for (BallNight.Guest guest : List.of(a, b)) {
            guest.who.loop("", 0L);
            guest.who.act("lacht");
            if (guest.realm != null) {
                this.night.pleased(level, host, guest.realm, goodwill);
            }
        }
        Achievements.grant(host, "kingdoms/ball_peace");
        Vec3 at = this.night.room.floor().center();
        level.playSound(null, at.x, at.y + 1.0, at.z, ModSounds.MYSTIK_APPLAUSE.get(), SoundSource.NEUTRAL, 0.8f, 1.05f);
        this.next(2);
    }

    // =====================================================================================
    // Was der Gastgeber sagt
    // =====================================================================================

    private static void window(ServerPlayer player, RevellerEntity who, Component role, Component text, List<TalkPayload.Choice> choices) {
        TalkPayload.say(player, who, Component.translatable("ball.kingdomsatwar.title"), new ItemStack(ModItems.WINE.get()), role, text, choices);
    }

    private static TalkPayload.Choice choice(String key, int price, boolean open, Object... args) {
        return new TalkPayload.Choice(Component.translatable("ball.kingdomsatwar." + key, args), price, open);
    }

    /** Wird einer der Beteiligten angesprochen ({@code false}: Der hat damit nichts zu tun)? */
    boolean talk(ServerPlayer player, RevellerEntity who) {
        if (!this.busy(who)) {
            return false;
        }
        boolean host = player.getUUID().equals(this.night.host);
        if (this.kind == Kind.POISON) {
            if (who != this.stranger || this.step != 1 || !host) {
                player.sendOverlayMessage(Component.translatable("ball.kingdomsatwar.line.busy", who.getDisplayName()).withStyle(ChatFormatting.GRAY));
                return true;
            }
            window(player, who, Component.translatable("ball.kingdomsatwar.role.cupbearer"), Component.translatable("ball.kingdomsatwar.cup.ask", player.getDisplayName()),
                    List.of(choice("cup.drink", 0, true), choice("cup.taste", 0, true), choice("cup.guards", 0, true), choice("cup.no", 0, true)));
            return true;
        }
        if (this.step != 1 || !host || this.first == null || this.second == null) {
            player.sendOverlayMessage(Component.translatable("ball.kingdomsatwar.line.busy", who.getDisplayName()).withStyle(ChatFormatting.GRAY));
            return true;
        }
        BallNight.Guest other = who == this.first.who ? this.second : this.first;
        window(player, who, Component.translatable("ball.kingdomsatwar.quarrel.role"), Component.translatable("ball.kingdomsatwar.quarrel.ask", other.who.getDisplayName()),
                List.of(choice("quarrel.joke", 0, !this.joked), choice("quarrel.side", 0, true), choice("quarrel.toast", TOAST, Coins.canAfford(player, TOAST)), choice("quarrel.out", 0, true)));
        return true;
    }

    /** Die Antwort des Gastgebers ({@code false}: Sie galt jemand anderem). */
    boolean answer(ServerPlayer host, RevellerEntity who, int option) {
        if (!this.busy(who)) {
            return false;
        }
        if (this.step != 1 || !host.getUUID().equals(this.night.host)) {
            return true;
        }
        ServerLevel level = host.level();
        if (this.kind == Kind.POISON) {
            Component role = Component.translatable("ball.kingdomsatwar.role.cupbearer");
            switch (option) {
                case 0 -> {
                    window(host, who, role, Component.translatable(this.poison ? "ball.kingdomsatwar.cup.drink.bad" : "ball.kingdomsatwar.cup.drink.good"), List.of());
                    this.drink(level, host, who);
                }
                case 1 -> {
                    window(host, who, role, Component.translatable(this.poison ? "ball.kingdomsatwar.cup.taste.bad" : "ball.kingdomsatwar.cup.taste.good"), List.of());
                    if (this.poison) {
                        this.caught(level, host, who, true);
                    } else {
                        this.home(level, who);
                        this.next(5);
                    }
                }
                case 2 -> {
                    window(host, who, role, Component.translatable(this.poison ? "ball.kingdomsatwar.cup.guards.bad" : "ball.kingdomsatwar.cup.guards.good"), List.of());
                    if (this.poison) {
                        this.caught(level, host, who, false);
                    } else {
                        // der Arme war unschuldig, und alle haben es gesehen
                        for (BallNight.Guest guest : this.night.guests) {
                            if (guest.ruler && guest.realm != null && !guest.gone) {
                                this.night.pleased(level, host, guest.realm, -3);
                            }
                        }
                        this.home(level, who);
                        this.next(5);
                    }
                }
                default -> {
                    window(host, who, role, Component.translatable("ball.kingdomsatwar.cup.no.answer"), List.of());
                    this.another(level);
                }
            }
            return true;
        }
        BallNight.Guest a = this.first;
        BallNight.Guest b = this.second;
        if (a == null || b == null || a.realm == null || b.realm == null) {
            return true;
        }
        BallNight.Guest mine = who == a.who ? a : b;
        BallNight.Guest other = mine == a ? b : a;
        Component role = Component.translatable("ball.kingdomsatwar.quarrel.role");
        switch (option) {
            case 0 -> {
                if (this.joked) {
                    return true;
                }
                int chance = Mth.clamp(45 + (Goodwill.of(level, a.realm, this.night.host) + Goodwill.of(level, b.realm, this.night.host)) / 4, 20, 90);
                if (level.getRandom().nextInt(100) < chance) {
                    window(host, who, role, Component.translatable("ball.kingdomsatwar.quarrel.joke.good"), List.of());
                    this.peace(level, host, a, b, 6);
                } else {
                    this.joked = true;
                    this.night.pleased(level, host, a.realm, -4);
                    this.night.pleased(level, host, b.realm, -4);
                    window(host, who, role, Component.translatable("ball.kingdomsatwar.quarrel.joke.bad"), List.of());
                }
            }
            case 1 -> {
                window(host, who, role, Component.translatable("ball.kingdomsatwar.quarrel.side.answer"), List.of());
                this.night.pleased(level, host, mine.realm, 8);
                mine.who.loop("", 0L);
                mine.who.act("nickt");
                this.night.say(level, Component.translatable("ball.kingdomsatwar.quarrel.leaves", other.who.getDisplayName()).withStyle(ChatFormatting.GRAY));
                this.out(level, other, -14);
                this.next(2);
            }
            case 2 -> {
                if (Coins.pay(host, TOAST)) {
                    window(host, who, role, Component.translatable("ball.kingdomsatwar.quarrel.toast.answer"), List.of());
                    this.peace(level, host, a, b, 5);
                }
            }
            default -> {
                window(host, who, role, Component.translatable("ball.kingdomsatwar.quarrel.out.answer"), List.of());
                this.night.say(level, Component.translatable("ball.kingdomsatwar.quarrel.thrown").withStyle(ChatFormatting.GRAY));
                this.out(level, a, -18);
                this.out(level, b, -18);
                this.over = true;
            }
        }
        return true;
    }

    // =====================================================================================
    // Für Prüfungen
    // =====================================================================================

    boolean offering() {
        return this.step == 1;
    }

    @Nullable RevellerEntity stranger() {
        return this.stranger;
    }

    List<BallNight.Guest> quarrellers() {
        return this.first == null || this.second == null ? List.of() : List.of(this.first, this.second);
    }

    /** Alles steht schon, wo es hingehört. */
    void hurry(ServerLevel level, ServerPlayer host) {
        if (this.kind == Kind.POISON && this.stranger != null) {
            Vec3 at = host.position().add(Vec3.directionFromRotation(0.0f, host.getYRot()).scale(1.7));
            this.stranger.teleportTo(at.x, at.y, at.z);
        } else if (this.first != null && this.second != null) {
            Vec3 center = this.night.room.floor().center();
            Vec3 side = this.night.room.floor().beside().scale(0.95);
            this.first.who.teleportTo(center.x + side.x, center.y, center.z + side.z);
            this.second.who.teleportTo(center.x - side.x, center.y, center.z - side.z);
        }
    }
}
