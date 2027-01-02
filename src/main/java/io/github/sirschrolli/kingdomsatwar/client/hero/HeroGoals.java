package io.github.sirschrolli.kingdomsatwar.client.hero;

import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Die nächsten Ziele auf dem Heldenweg (seit 1.12; seit dem großen Talentbaum, 3.8.0, die Stufen, ab denen sich Knoten im Baum öffnen) –
 * damit der Held immer sieht, wofür er kämpft. Was er im Baum schon sieht (der Knoten davor hat genug Punkte), wird beim Namen genannt;
 * was noch verborgen ist, bleibt es: dann heißt das Ziel nur „neue Talente“. Das Charakterfenster zeigt das nächste Ziel mit seinem
 * Fortschritt, die Heldenleiste meldet es kurz vorher, und die Aufstiegs-Szene nennt es am Ende.
 */
public final class HeroGoals {
    /** Ein Ziel: ab welcher Stufe, wie viele Knoten sich dort öffnen, und die, die der Held schon sieht (vielleicht keiner). */
    public record Goal(int level, int count, List<HeroSkill> known) {
        /** „Heldenhand“ (der erste, den er sieht) oder „2 neue Talente“. */
        public Component label() {
            if (!this.known.isEmpty()) {
                return Component.translatable(this.known.getFirst().translationKey());
            }
            return Component.translatable(this.count == 1 ? "hero.kingdomsatwar.goal.talent" : "hero.kingdomsatwar.goal.talents", this.count);
        }

        /** Was er dort bekommt (eine Zeile, für Tooltips): die Knoten, die er sieht, sonst wie viele es sind. */
        public Component reward() {
            if (this.known.isEmpty()) {
                return Component.translatable("hero.kingdomsatwar.goal.reward.hidden", this.count);
            }
            MutableComponent names = Component.empty();
            for (int i = 0; i < this.known.size(); i++) {
                if (i > 0) {
                    names.append(", ");
                }
                names.append(Component.translatable(this.known.get(i).translationKey()));
            }
            return Component.translatable("hero.kingdomsatwar.goal.reward.opens", names);
        }

        /** Seine Farbe (die des ersten bekannten Knotens, sonst Gold). */
        public int color() {
            return this.known.isEmpty() ? HeroGui.GOLD : this.known.getFirst().color();
        }

        /** Sein Bild (das des ersten bekannten Knotens) – oder null: ein verborgenes Ziel (dann das Schloss). */
        public @Nullable ItemStack icon() {
            return this.known.isEmpty() ? null : this.known.getFirst().icon();
        }
    }

    private static @Nullable List<Integer> gates;

    private HeroGoals() {}

    /** Die Stufen, ab denen sich Knoten öffnen (aufsteigend, ohne Stufe 1). */
    public static List<Integer> gates() {
        if (gates == null) {
            TreeSet<Integer> set = new TreeSet<>();
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.level() > 1) {
                    set.add(skill.level());
                }
            }
            gates = List.copyOf(set);
        }
        return gates;
    }

    /** Das Ziel bei dieser Stufe für diesen Helden. */
    public static Goal at(HeroLevel.Hero hero, int level) {
        int count = 0;
        List<HeroSkill> known = new ArrayList<>();
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.level() == level) {
                count++;
                if (hero.reached(skill)) {
                    known.add(skill);
                }
            }
        }
        return new Goal(level, count, List.copyOf(known));
    }

    /** Die nächsten {@code count} Ziele über der Stufe des Helden. */
    public static List<Goal> upcoming(HeroLevel.Hero hero, int count) {
        int level = hero.level();
        return gates().stream().filter(gate -> gate > level).limit(count).map(gate -> at(hero, gate)).toList();
    }

    /** Das nächste Ziel über der Stufe des Helden (null, wenn sich nichts mehr öffnet). */
    public static @Nullable Goal next(HeroLevel.Hero hero) {
        int level = hero.level();
        for (int gate : gates()) {
            if (gate > level) {
                return at(hero, gate);
            }
        }
        return null;
    }

    /** Die Stufe des letzten erreichten Ziels (0, wenn noch keins erreicht ist – seit 1.0 Beta 11 beginnt der Held bei Stufe 0). */
    public static int previous(int level) {
        int previous = 0;
        for (int gate : gates()) {
            if (gate <= level) {
                previous = gate;
            }
        }
        return previous;
    }

    /** Wie weit der Weg vom letzten erreichten Ziel bis zu diesem schon gegangen ist (nach Heldenerfahrung, 0 bis 1). */
    public static float progress(int experience, Goal goal) {
        int level = HeroLevel.levelFor(experience);
        long from = HeroLevel.total(previous(level));
        long to = HeroLevel.total(goal.level());
        return to <= from ? 1.0f : Mth.clamp((float) ((experience - from) / (double) (to - from)), 0.0f, 1.0f);
    }
}
