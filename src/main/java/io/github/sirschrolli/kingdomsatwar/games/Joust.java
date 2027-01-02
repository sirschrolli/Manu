package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/** Selbst im Turnier antreten (seit 2.0): acht Kämpfer, drei Siege bis zum Pokal – Viertelfinale, Halbfinale, Finale gleich hintereinander, jeder Gegner stärker als der vorige. */
public final class Joust extends Duel {
    /** So viel (Bronze) bekommt der Sieger. */
    private static final int CUP = 190;
    private static final List<String> STAGES = List.of("quarter", "semi", "final");

    private final List<Fighter> rivals;
    private int stage;

    Joust(Arena arena, ServerPlayer challenger) {
        this(arena, challenger, draw(arena.level.getRandom()));
    }

    private Joust(Arena arena, ServerPlayer challenger, List<Fighter> rivals) {
        super(arena, challenger, rivals.getFirst());
        this.rivals = rivals;
    }

    /** Aus jedem Drittel der Leiter einer. */
    private static List<Fighter> draw(RandomSource random) {
        return List.of(Fighter.LADDER.get(random.nextInt(3)), Fighter.LADDER.get(3 + random.nextInt(3)), Fighter.LADDER.get(6 + random.nextInt(3)));
    }

    private MutableComponent stage() {
        return said("joust." + STAGES.get(this.stage));
    }

    @Override
    void opens() {
        this.overlay(this.challenger, said("joust.enter", this.stage()).withStyle(ChatFormatting.GOLD));
    }

    @Override
    boolean more() {
        return this.stage < STAGES.size() - 1;
    }

    /** Der Nächste: Dazwischen ein Schluck Wasser, und was in den anderen Kämpfen geschah. */
    @Override
    void advance(ServerPlayer player) {
        this.stage++;
        this.who = this.rivals.get(this.stage);
        player.heal(player.getMaxHealth() * 0.5f);
        player.getFoodData().eat(6, 0.6f);
        List<Fighter> others = Fighter.LADDER.stream().filter(who -> who != this.who && who.rung() < this.who.rung()).toList();
        Component name = Component.translatable(this.who.nameKey());
        Component text = others.isEmpty() ? said("joust.next", this.stage(), name)
                : said("joust.next.over", this.stage(), name, Component.translatable(others.get(this.level.getRandom().nextInt(others.size())).nameKey()));
        this.overlay(player, text.copy().withStyle(ChatFormatting.GOLD));
        this.phase(Phase.ENTERS);
    }

    /** Erst der dritte Sieg zählt. */
    @Override
    void reward(ServerPlayer player) {
        this.shower(player);
        if (this.more()) {
            this.overlay(player, said("joust.won", Component.translatable(this.who.nameKey())).withStyle(ChatFormatting.GOLD));
            return;
        }
        ArenaBook book = ArenaBook.of(this.level.getServer());
        book.player(this.level.getServer(), player.getUUID(), book.player(player.getUUID()).cup());
        int paid = this.prize(player, CUP, 6);
        this.overlay(player, (paid > 0 ? said("joust.cup", Coins.format(paid)) : said("joust.cup.fame")).withStyle(ChatFormatting.GOLD));
        Achievements.grant(player, "kingdoms/arena_cup");
    }
}
