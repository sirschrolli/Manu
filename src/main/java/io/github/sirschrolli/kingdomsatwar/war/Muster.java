package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import org.jspecify.annotations.Nullable;

/**
 * Aus welchen Leuten ein Reich seine Heere zusammenstellt (seit 2.0). Jedes Haus hat seine Lieblingstruppen: Eisenmark stellt Spieße und
 * Hellebarden, Rabenstein Berserker und Meuchler, Dornfels Reiter und Kampfmagier, Silberau Langbogen und Leibgarde; die kleineren Reiche
 * haben je zwei, die zu ihren Eigenarten passen. Ein erfahrener Gegner bekommt es mit Truppen zu tun, die ihm nicht liegen
 * ({@link WarLessons}).
 */
public final class Muster {
    private Muster() {}

    /** Was die kleineren Reiche besonders gern aufstellen (je zwei davon). */
    private static final List<WarriorRole> TASTES = List.of(WarriorRole.PIKEMAN, WarriorRole.HALBERDIER, WarriorRole.GREATSWORD, WarriorRole.BERSERKER, WarriorRole.LONGBOWMAN,
            WarriorRole.PAVISIER, WarriorRole.FIREPOT, WarriorRole.LANCER, WarriorRole.HORSE_ARCHER, WarriorRole.BATTLEMAGE, WarriorRole.ASSASSIN);

    /** Die Lieblingstruppen eines Reichs. */
    public static List<WarriorRole> favourites(Realm realm) {
        return switch (realm.id()) {
            case "eisenmark" -> List.of(WarriorRole.PIKEMAN, WarriorRole.HALBERDIER, WarriorRole.PAVISIER);
            case "rabenstein" -> List.of(WarriorRole.BERSERKER, WarriorRole.ASSASSIN, WarriorRole.FIREPOT);
            case "dornfels" -> List.of(WarriorRole.LANCER, WarriorRole.HORSE_ARCHER, WarriorRole.BATTLEMAGE);
            case "silberau" -> List.of(WarriorRole.LONGBOWMAN, WarriorRole.GREATSWORD, WarriorRole.DRAGONHUNTER);
            default -> {
                if (realm.has(Realm.Trait.CAVALRY)) {
                    yield List.of(WarriorRole.LANCER, WarriorRole.HORSE_ARCHER);
                }
                int hash = realm.id().hashCode() * 0x9E3779B9;
                WarriorRole one = realm.has(Realm.Trait.MARKSMEN) ? WarriorRole.LONGBOWMAN : TASTES.get(Math.floorMod(hash >>> 5, TASTES.size()));
                WarriorRole two = TASTES.get(Math.floorMod((hash >>> 13) + 3, TASTES.size()));
                yield one == two ? List.of(one, WarriorRole.HALBERDIER) : List.of(one, two);
            }
        };
    }

    /** Wie gern jede Rolle mitgeschickt wird, wenn das Reich so ernst macht ({@code might}: 1 beim ersten Heerhaufen, dann immer mehr). */
    static Map<WarriorRole, Double> weights(@Nullable Realm realm, int might, WarLessons.Lesson lesson) {
        Map<WarriorRole, Double> out = new EnumMap<>(WarriorRole.class);
        out.put(WarriorRole.FOOTMAN, 30.0);
        out.put(WarriorRole.ARCHER, 13.0);
        out.put(WarriorRole.CROSSBOWMAN, 9.0);
        out.put(WarriorRole.PIKEMAN, 9.0);
        out.put(WarriorRole.HALBERDIER, 6.0);
        if (might >= 2) {
            out.put(WarriorRole.HOUND, 6.0);
            out.put(WarriorRole.KNIGHT, 9.0);
            out.put(WarriorRole.LONGBOWMAN, 6.0);
            out.put(WarriorRole.PAVISIER, 4.0);
            out.put(WarriorRole.GREATSWORD, 5.0);
            out.put(WarriorRole.BERSERKER, 5.0);
            out.put(WarriorRole.FIREPOT, 3.0);
        }
        if (might >= 3) {
            out.put(WarriorRole.LANCER, 5.0);
            out.put(WarriorRole.HORSE_ARCHER, 4.0);
            out.put(WarriorRole.BATTLEMAGE, 2.5);
            out.put(WarriorRole.ASSASSIN, 2.5);
        }
        if (realm != null) {
            for (WarriorRole role : favourites(realm)) {
                out.merge(role, 18.0, Double::sum);
            }
            if (realm.has(Realm.Trait.CAVALRY)) {
                out.merge(WarriorRole.LANCER, 9.0, Double::sum);
                out.merge(WarriorRole.KNIGHT, 9.0, Double::sum);
            }
            if (realm.has(Realm.Trait.MARKSMEN)) {
                scale(out, 1.8, WarriorRole.ARCHER, WarriorRole.LONGBOWMAN, WarriorRole.CROSSBOWMAN, WarriorRole.PAVISIER);
            }
            if (realm.has(Realm.Trait.POOR_AIM)) {
                scale(out, 0.5, WarriorRole.ARCHER, WarriorRole.LONGBOWMAN, WarriorRole.CROSSBOWMAN, WarriorRole.PAVISIER);
            }
            if (realm.has(Realm.Trait.RICH)) {
                scale(out, 1.6, WarriorRole.KNIGHT, WarriorRole.LANCER, WarriorRole.BATTLEMAGE, WarriorRole.GREATSWORD);
            }
            if (realm.has(Realm.Trait.POOR)) {
                scale(out, 0.5, WarriorRole.KNIGHT, WarriorRole.LANCER, WarriorRole.BATTLEMAGE);
                scale(out, 1.4, WarriorRole.FOOTMAN);
            }
            if (realm.has(Realm.Trait.STALWART)) {
                scale(out, 1.4, WarriorRole.HALBERDIER, WarriorRole.PIKEMAN, WarriorRole.KNIGHT);
            }
        }
        // aus Kämpfen gelernt: gegen Bogenschützen Schilde und Reiter, gegen Schilde Äxte und Feuer, gegen Drachen Netze, gegen Reiter Spieße
        out.merge(WarriorRole.FOOTMAN, 14.0 * lesson.arrows(), Double::sum);
        out.merge(WarriorRole.PAVISIER, 9.0 * lesson.arrows(), Double::sum);
        out.merge(WarriorRole.ASSASSIN, 5.0 * lesson.arrows(), Double::sum);
        out.merge(WarriorRole.LANCER, 6.0 * lesson.arrows(), Double::sum);
        out.merge(WarriorRole.BERSERKER, 12.0 * lesson.shield(), Double::sum);
        out.merge(WarriorRole.FIREPOT, 8.0 * lesson.shield(), Double::sum);
        out.merge(WarriorRole.PIKEMAN, 12.0 * lesson.riding(), Double::sum);
        out.merge(WarriorRole.HALBERDIER, 10.0 * lesson.riding(), Double::sum);
        out.merge(WarriorRole.DRAGONHUNTER, 16.0 * lesson.dragons(), Double::sum);
        out.merge(WarriorRole.LONGBOWMAN, 9.0 * lesson.dragons(), Double::sum);
        out.merge(WarriorRole.PIKEMAN, 6.0 * lesson.blades(), Double::sum);
        out.merge(WarriorRole.CROSSBOWMAN, 9.0 * lesson.blades(), Double::sum);
        out.merge(WarriorRole.LONGBOWMAN, 7.0 * lesson.blades(), Double::sum);
        out.values().removeIf(weight -> weight <= 0.0);
        return out;
    }

    private static void scale(Map<WarriorRole, Double> weights, double by, WarriorRole... roles) {
        for (WarriorRole role : roles) {
            weights.computeIfPresent(role, (r, weight) -> weight * by);
        }
    }

    /**
     * Ein Trupp aus {@code size} Leuten: vorneweg ein Hauptmann (bei großen Trupps je sechzehn Mann einer), ab acht Leuten ein
     * Bannerträger, ab zehn ein Trommler und ein Heiler, der Rest nach dem Geschmack des Reichs.
     */
    public static List<WarriorRole> troop(@Nullable Realm realm, int size, int might, WarLessons.Lesson lesson, RandomSource random) {
        List<WarriorRole> out = new ArrayList<>();
        for (int i = 0; i < Math.max(1, Math.round(size / 16.0f)); i++) {
            out.add(WarriorRole.CAPTAIN);
        }
        for (int i = 0; i < size / 16 + (size % 16 >= 8 ? 1 : 0); i++) {
            out.add(WarriorRole.BANNERMAN);
        }
        for (int i = 0; i < size / 18 + (size % 18 >= 10 ? 1 : 0); i++) {
            out.add(WarriorRole.HEALER);
            out.add(WarriorRole.DRUMMER);
        }
        Map<WarriorRole, Double> weights = weights(realm, might, lesson);
        double sum = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        while (out.size() < size) {
            double roll = random.nextDouble() * sum;
            for (Map.Entry<WarriorRole, Double> entry : weights.entrySet()) {
                roll -= entry.getValue();
                if (roll <= 0.0) {
                    out.add(entry.getKey());
                    break;
                }
            }
        }
        List<WarriorRole> men = new ArrayList<>(out.subList(0, Math.max(1, size)));
        // Hunde jagen zu zweit: Ist einer allein, bleibt dafür ein Fußknecht daheim
        int lone = men.indexOf(WarriorRole.HOUND);
        int footman = men.lastIndexOf(WarriorRole.FOOTMAN);
        if (lone >= 0 && lone == men.lastIndexOf(WarriorRole.HOUND) && footman >= 0) {
            men.set(footman, WarriorRole.HOUND);
        }
        // Streitwagen: Reiche mit viel Reiterei schicken auf zwanzig Mann einen, die anderen nur in großen Haufen und nicht immer
        if (realm != null && might >= 3 && size >= 12) {
            boolean riders = realm.has(Realm.Trait.CAVALRY) || favourites(realm).contains(WarriorRole.LANCER);
            int wagons = riders ? (size + 8) / 20 : size >= 24 && random.nextInt(3) == 0 ? 1 : 0;
            for (int i = 0; i < wagons; i++) {
                int spare = men.lastIndexOf(WarriorRole.FOOTMAN);
                if (spare >= 0) {
                    men.set(spare, WarriorRole.CHARIOT);
                }
            }
        }
        // Drachenreiter: Erst wenn ein Reich wirklich ernst macht, kommt einer mit – eher, wenn es selbst mit Drachen angegriffen wurde
        if (realm != null && might >= 4 && size >= 12 && random.nextFloat() < 0.45f + lesson.dragons() * 0.55f) {
            for (int i = 0; i < (size >= 34 ? 2 : 1); i++) {
                int spare = men.lastIndexOf(WarriorRole.FOOTMAN);
                if (spare >= 0) {
                    men.set(spare, WarriorRole.DRAGON_RIDER);
                }
            }
        }
        return men;
    }

    /**
     * Wer einen Posten der Burg wirklich besetzt: Wo früher nur Fußknechte, Bogen- und Armbrustschützen und Ritter standen, stehen jetzt auch
     * die Lieblingstruppen des Reichs, ein Heiler, ein Trommler; im Thronsaal hält die Leibgarde Wache.
     */
    public static WarriorRole post(Realm realm, String role, RandomSource random) {
        WarriorRole wanted = WarriorRole.byId(role);
        List<WarriorRole> liked = favourites(realm);
        int roll = random.nextInt(100);
        return switch (wanted) {
            case FOOTMAN -> {
                if (roll < 36) {
                    yield WarriorRole.FOOTMAN;
                }
                if (roll < 71) {
                    WarriorRole pick = liked.get(random.nextInt(liked.size()));
                    yield pick.ranged() || pick.mounted() || pick.flies() || pick == WarriorRole.ASSASSIN ? WarriorRole.HALBERDIER : pick;
                }
                // (sechs von hundert Posten bewacht ein Hund: In den Farben des Reichs kommt man an ihm nicht vorbei)
                yield roll < 81 ? WarriorRole.PIKEMAN : roll < 87 ? WarriorRole.HALBERDIER : roll < 90 ? WarriorRole.HEALER : roll < 92 ? WarriorRole.DRUMMER
                        : roll < 94 ? WarriorRole.BANNERMAN : WarriorRole.HOUND;
            }
            case ARCHER -> roll < 58 && !liked.contains(WarriorRole.LONGBOWMAN) ? WarriorRole.ARCHER : roll < 88 ? WarriorRole.LONGBOWMAN
                    : liked.contains(WarriorRole.FIREPOT) ? WarriorRole.FIREPOT : WarriorRole.ARCHER;
            case CROSSBOWMAN -> roll < 80 ? WarriorRole.CROSSBOWMAN : liked.contains(WarriorRole.BATTLEMAGE) ? WarriorRole.BATTLEMAGE : WarriorRole.DRAGONHUNTER;
            case KNIGHT -> roll < 45 ? WarriorRole.KNIGHT : WarriorRole.GUARD;
            default -> wanted;
        };
    }

    /**
     * Ein Burgmann aus der Zeit vor 2.0 überlässt seinen Posten vielleicht einem der neuen Krieger (wie bei einer frisch gebauten Burg), damit
     * auch die Burgen bestehender Welten die Truppen ihres Reichs haben. {@code true}: Er ist abgelöst.
     */
    public static boolean renew(ServerLevel level, RealmWarriorEntity old) {
        BlockPos post = old.post();
        if (post == null || old.castle() == null || old.raid() != null || old.watch() != null || old.escortOf() != null || old.hasYielded() || old.isSpying()
                || old.hasCustomName() || old.getTarget() != null) {
            return false;
        }
        WarriorRole role = post(old.realm(), old.role().id(), old.getRandom());
        RealmWarriorEntity warrior = role == old.role() ? null : ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.CONVERSION);
        if (warrior == null) {
            return false;
        }
        warrior.setRealm(old.realm());
        warrior.snapTo(old.getX(), old.getY(), old.getZ(), old.getYRot(), 0.0f);
        warrior.setYHeadRot(old.getYRot());
        warrior.setYBodyRot(old.getYRot());
        warrior.setPost(post, old.castle());
        warrior.finalizeSpawn(level, level.getCurrentDifficultyAt(post), EntitySpawnReason.CONVERSION, null);
        warrior.setPersistenceRequired();
        warrior.setHealth(Math.max(1.0f, warrior.getMaxHealth() * old.getHealth() / old.getMaxHealth()));
        old.discard();
        level.addFreshEntity(warrior);
        return true;
    }

    /** Wie viele Leute ein Heerhaufen hat: 7 beim ersten, dann immer mehr; große Siedlungen und große Heere locken mehr an. */
    static int bandSize(@Nullable Realm realm, int number, int tier, int max) {
        int bonus = 0;
        if (realm != null) {
            bonus = switch (realm.seat()) {
                case KEEP -> -2;
                case CASTLE -> -1;
                default -> 0;
            };
            if (realm.has(Realm.Trait.HOST)) {
                bonus += 3;
                max += 3;
            }
        }
        return Mth.clamp(6 + number + tier + bonus, 5, max);
    }
}
