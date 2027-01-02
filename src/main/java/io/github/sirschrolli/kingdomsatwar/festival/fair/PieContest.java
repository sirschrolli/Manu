package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Wettessen (seit 2.0): vier Teller an der Festtafel, auf jedem drei Kuchen. Wer schneller klickt, isst schneller; an den Plätzen, die frei bleiben, essen Festgäste. */
public final class PieContest extends Game {
    public static final int PLATES = 4;
    /** So viele Bissen hat ein Teller (drei Kuchen zu acht). */
    public static final int BITES = 24;
    private static final int SIGNUP = 120;
    private static final int COUNT = 60;
    private static final int TIMEOUT = 500;

    enum Phase {OPEN, SIGNUP, COUNT, EAT, FULL}

    private static final class Eater {
        final int plate;
        final @Nullable UUID player;
        final @Nullable RevellerEntity guest;
        int bites;
        double hunger;
        long last;

        Eater(int plate, @Nullable UUID player, @Nullable RevellerEntity guest) {
            this.plate = plate;
            this.player = player;
            this.guest = guest;
        }
    }

    Phase phase = Phase.OPEN;
    private int timer;
    private final List<UUID> signed = new ArrayList<>();
    private final List<Eater> eaters = new ArrayList<>();

    PieContest(Fair fair, FairPropEntity prop, Ground.Plot plot) {
        super(fair, prop, plot);
    }

    /** Die Teller eins und zwei liegen vorn (dort stehen die Spieler), drei und vier hinten. */
    public static Vec3 plate(int plate) {
        return new Vec3(plate % 2 == 0 ? -1.15 : 1.15, 0.0, plate < 2 ? 0.34 : -0.34);
    }

    /** Wo man an diesem Teller steht. */
    Vec3 seat(int plate) {
        return this.at(plate % 2 == 0 ? -1.15 : 1.15, plate < 2 ? 1.15 : -1.15);
    }

    @Override
    void click(ServerLevel level, ServerPlayer player) {
        switch (this.phase) {
            case OPEN, SIGNUP -> {
                if (this.signed.contains(player.getUUID())) {
                    this.timer = 1;
                    return;
                }
                if (this.signed.size() >= PLATES) {
                    player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.pies.full").withStyle(ChatFormatting.GRAY));
                    return;
                }
                this.signed.add(player.getUUID());
                if (this.phase == Phase.OPEN) {
                    this.phase = Phase.SIGNUP;
                    this.timer = SIGNUP;
                }
                player.sendSystemMessage(Component.translatable("fair.kingdomsatwar.pies.signed").withStyle(ChatFormatting.GOLD));
            }
            case EAT -> {
                for (Eater eater : this.eaters) {
                    if (player.getUUID().equals(eater.player)) {
                        this.bite(level, eater);
                        return;
                    }
                }
            }
            default -> {}
        }
    }

    @Override
    void hit(ServerLevel level, ServerPlayer player) {
        if (this.phase == Phase.EAT) {
            this.click(level, player);
        }
    }

    @Override
    void tick(ServerLevel level) {
        switch (this.phase) {
            case OPEN -> {}
            case SIGNUP -> {
                this.signed.removeIf(id -> !(level.getPlayerByUUID(id) instanceof ServerPlayer player) || !player.isAlive() || player.position().distanceTo(this.plot.at()) > 16.0);
                if (this.signed.isEmpty()) {
                    this.phase = Phase.OPEN;
                } else if (--this.timer <= 0) {
                    this.sit(level);
                }
            }
            case COUNT -> {
                if (--this.timer % 20 == 0) {
                    int left = this.timer / 20;
                    this.tell(level, left > 0 ? Component.literal(String.valueOf(left)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                            : Component.translatable("fair.kingdomsatwar.pies.go").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                    level.playSound(null, this.prop, left > 0 ? SoundEvents.NOTE_BLOCK_HAT.value() : SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.4f, left > 0 ? 0.9f : 1.4f);
                }
                if (this.timer <= 0) {
                    this.phase = Phase.EAT;
                    this.timer = 0;
                    this.eaters.forEach(eater -> {
                        if (eater.guest != null) {
                            eater.guest.loop("wettisst", level.getGameTime());
                        }
                    });
                }
            }
            case EAT -> this.eat(level);
            case FULL -> {
                if (--this.timer <= 0) {
                    this.clear(level);
                }
            }
        }
    }

    private void tell(ServerLevel level, Component text) {
        for (UUID id : this.signed) {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer player) {
                player.sendOverlayMessage(text);
            }
        }
    }

    private void sit(ServerLevel level) {
        this.phase = Phase.COUNT;
        this.timer = COUNT;
        this.eaters.clear();
        int guests = 0;
        for (int plate = 0; plate < PLATES; plate++) {
            Vec3 seat = this.seat(plate);
            if (plate < this.signed.size() && level.getPlayerByUUID(this.signed.get(plate)) instanceof ServerPlayer player) {
                float yaw = yaw(this.at(plate % 2 == 0 ? -1.15 : 1.15, 0.0).subtract(seat));
                player.stopRiding();
                player.teleportTo(level, seat.x, seat.y, seat.z, java.util.Set.of(), yaw, 38.0f, true);
                player.setData(Fairground.REVEL, new Revel(Revel.Kind.PIES, level.getGameTime() + COUNT, this.prop.position(), yaw, plate, PLATES));
                this.eaters.add(new Eater(plate, player.getUUID(), null));
            } else if (guests < this.people.size()) {
                RevellerEntity who = this.people.get(guests++);
                who.led(true);
                who.lead(seat, yaw(this.at(plate % 2 == 0 ? -1.15 : 1.15, 0.0).subtract(seat)));
                Eater eater = new Eater(plate, null, who);
                eater.hunger = 0.235 + level.getRandom().nextDouble() * 0.055;                 // (Bissen je Tick: drei Kuchen in gut vier bis fünf Sekunden – wer nur die Taste hält, verliert)
                this.eaters.add(eater);
            }
        }
        this.show(level);
    }

    private void eat(ServerLevel level) {
        this.timer++;
        for (Eater eater : this.eaters) {
            if (eater.guest != null && this.timer * eater.hunger >= eater.bites + 1) {
                this.bite(level, eater);
            } else if (eater.player != null && !(level.getPlayerByUUID(eater.player) instanceof ServerPlayer player && player.isAlive() && !player.isShiftKeyDown()
                    && player.position().distanceTo(this.prop.position()) < 6.0)) {
                this.release(level, eater);
            }
            if (this.phase != Phase.EAT) {
                return;
            }
        }
        if (this.timer > TIMEOUT || this.eaters.stream().noneMatch(e -> e.player != null && level.getPlayerByUUID(e.player) instanceof ServerPlayer p && Revel.of(p).is(Revel.Kind.PIES))) {
            this.clear(level);
        }
    }

    private void bite(ServerLevel level, Eater eater) {
        if (eater.player != null && level.getGameTime() - eater.last < 3L) {
            return;
        }
        eater.last = level.getGameTime();
        eater.bites++;
        Vec3 at = this.prop.position().add(this.at(plate(eater.plate).x, plate(eater.plate).z).subtract(this.plot.at())).add(0.0, 1.15, 0.0);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStackTemplate(Items.PUMPKIN_PIE)), at.x, at.y, at.z, 4, 0.1, 0.05, 0.1, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.5f, 0.9f + level.getRandom().nextFloat() * 0.3f);
        this.show(level);
        if (eater.player != null && level.getPlayerByUUID(eater.player) instanceof ServerPlayer player) {
            player.getFoodData().eat(1, 0.1f);
            if (eater.bites < BITES) {
                player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.pies.left", eater.bites / 8, BITES / 8, "▮".repeat(eater.bites % 8) + "▯".repeat(8 - eater.bites % 8)).withStyle(ChatFormatting.YELLOW));
            }
        }
        if (eater.bites >= BITES) {
            this.won(level, eater);
        }
    }

    private void won(ServerLevel level, Eater first) {
        this.phase = Phase.FULL;
        this.timer = 100;
        this.fair.cheer(level);
        level.playSound(null, this.prop, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.2f, 0.8f);
        for (Eater eater : this.eaters) {
            if (eater.guest != null) {
                eater.guest.loop(eater == first ? "jubelt" : "wartet_ruecken", level.getGameTime());
            } else if (level.getPlayerByUUID(eater.player) instanceof ServerPlayer player) {
                player.setData(Fairground.REVEL, Revel.NONE);
                if (eater == first) {
                    player.sendSystemMessage(Component.translatable("fair.kingdomsatwar.pies.won", String.format(java.util.Locale.ROOT, "%.1f", this.eaten / 20.0)).withStyle(ChatFormatting.GOLD));
                    this.fair.prize(player, FairProp.PIES);
                } else {
                    player.sendSystemMessage(Component.translatable("fair.kingdomsatwar.pies.lost", first.guest != null ? Component.literal(first.guest.personName())
                            : level.getPlayerByUUID(first.player) instanceof ServerPlayer winner ? winner.getDisplayName() : Component.literal("?")).withStyle(ChatFormatting.YELLOW));
                }
            }
        }
    }

    /** So lange (Ticks) ging das Essen bis zum letzten Bissen. */
    private int eaten;

    /** Wie viele Bissen auf jedem Teller fehlen: je sechs Bit. */
    private void show(ServerLevel level) {
        int value = 0;
        for (Eater eater : this.eaters) {
            value |= Math.min(63, eater.bites) << 6 * eater.plate;
        }
        if (this.phase == Phase.EAT) {
            this.eaten = this.timer;
        }
        this.prop.show(value, level.getGameTime());
    }

    private void release(ServerLevel level, Eater eater) {
        if (eater.player != null && level.getPlayerByUUID(eater.player) instanceof ServerPlayer player && Revel.of(player).is(Revel.Kind.PIES)) {
            player.setData(Fairground.REVEL, Revel.NONE);
        }
        if (eater.guest != null) {
            eater.guest.loop("", 0L);
            eater.guest.led(false);
        }
    }

    private void clear(ServerLevel level) {
        this.eaters.forEach(eater -> this.release(level, eater));
        this.eaters.clear();
        this.signed.clear();
        this.phase = Phase.OPEN;
        this.prop.show(0, -1L);
    }

    @Override
    void over(ServerLevel level) {
        this.clear(level);
    }

    int bites(UUID player) {
        return this.eaters.stream().filter(e -> player.equals(e.player)).mapToInt(e -> e.bites).findFirst().orElse(-1);
    }
}
