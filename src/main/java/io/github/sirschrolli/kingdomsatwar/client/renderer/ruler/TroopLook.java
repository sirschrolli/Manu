package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Wie ein einzelner Krieger aussieht (seit 2.0): Gesicht, Haar und Bart, Helm, Schultern, Umhang – gewürfelt aus seiner Nummer unter dem, was
 * seine Rolle trägt. Die Leibgarde trägt die Rüstung ihres Hauses. {@code gear} und {@code folk}: je wählbarem Knochen der beiden Modelle,
 * ob er zu sehen ist (Reihenfolge wie {@link TroopData#GEAR_BONES}, {@link TroopData#FOLK_BONES}); {@code extra} ebenso für das dritte Modell, das nur
 * eigene Soldaten ({@link TroopData#OWN_BONES}) oder nur Räuber ({@link TroopData#ROGUE_BONES}) haben.
 */
public record TroopLook(String moves, boolean[] gear, boolean[] folk, int people, boolean[] chains, boolean[] extra) {
    /** So viele verschiedene Leute gibt es je Rolle. */
    static final int VARIETY = 96;

    /** {@code reins}: Er lenkt gerade einen Streitwagen (keine Waffe in der Hand, das Schwert in der Scheide); {@code worn}: so viel ist schon ab. */
    private record Key(String role, boolean reins, String guard, int number, int worn, String badge) {}

    /** Was abplatzt, wenn die Rüstung bricht (seit Teil 9): zuerst die Schultern, dann der Helm samt Federn, zuletzt Schild und Beintaschen. */
    private static final Set<String> SHOULDERS = Set.of("p_cap", "p_plate", "p_left", "p_scale", "p_gold");
    private static final Set<String> HELMETS = Set.of("h_kettle", "h_nasal", "h_sallet", "h_morion", "h_hound", "h_captain", "h_marshal", "h_dragon", "h_tower", "h_raven", "h_sun", "h_swan",
            "h_guard");

    private static final boolean[] NOTHING = new boolean[TroopData.OWN_BONES.size()];

    /** {@code weapon}: welche Waffe des Kleiderschranks er hält ({@code null}: die seiner Art; leer: keine, er führt eine eigene). */
    private record Soldier(SoldierType type, int number, int rank, int medals, String moves, @Nullable String weapon, boolean shield, boolean female) {}

    private static final Map<Soldier, TroopLook> SOLDIERS = new HashMap<>();

    /** Ein Räuber: {@code irons} gefesselt, {@code loot} mit dem Beutesack auf dem Rücken; {@code weapon} wie bei den Soldaten. */
    private record Rogue(String role, int number, String moves, @Nullable String weapon, boolean irons, boolean loot) {}

    private static final Map<Rogue, TroopLook> ROGUES = new HashMap<>();

    private static final Map<Key, TroopLook> KNOWN = new HashMap<>();

    /** Die Truppen der Reiche tragen nichts von dem, was nur die eigenen Soldaten haben. */
    private TroopLook(String moves, boolean[] gear, boolean[] folk, int people, boolean[] chains) {
        this(moves, gear, folk, people, chains, NOTHING);
    }

    /**
     * Ein eigener Soldat (seit 2.0): Kleidung und Waffe seiner Art, darüber die Zeichen seines Rangs – Schärpe und Armbinde, ab Elite Schulterstücke und Orden, eine Legende trägt Umhang und
     * Lorbeerkranz (wie in tools/entitygen/rulers/truppen_eigen.py).
     */
    public static TroopLook soldier(SoldierType type, int number, int rank, int medals, String moves, @Nullable String weapon, boolean shield, boolean female) {
        return SOLDIERS.computeIfAbsent(new Soldier(type, Math.floorMod(number, VARIETY), Math.clamp(rank, 0, TroopData.RANKS.size()), medals, moves, weapon, shield, female), TroopLook::enlist);
    }

    /**
     * Ein Räuber oder Pirat (seit 2.0): zusammengewürfelt aus dem, was seine Art trägt. Der Hauptmann einer gesuchten Bande ({@code bandit_captain}) hat je Nummer sein festes Aussehen
     * ({@link TroopData#CHIEFS}), damit der Steckbrief stimmt.
     */
    public static TroopLook rogue(String role, int number, String moves, @Nullable String weapon, boolean irons, boolean loot) {
        return ROGUES.computeIfAbsent(new Rogue(role, Math.floorMod(number, VARIETY), moves, weapon, irons, loot), TroopLook::outlaw);
    }

    /** Hängt das an seiner Rolle, ist er ohne Maske (ein Dieb der Elstern daheim oder in Fesseln). */
    static final String BARE = "_bare";
    /** Was ein Dieb nur bei der Arbeit trägt. */
    private static final List<String> TRADE = List.of("f_beak", "f_scarf", "k_dietriche", "k_seil");
    /** Das Gesicht der Elster: Haut, Haar und Augen (Nummer in {@link TroopData#PEOPLE}). */
    private static final int MAGPIE = 7;

    private static TroopLook outlaw(Rogue rogue) {
        boolean bare = rogue.role.endsWith(BARE);
        Rogue who = bare ? new Rogue(rogue.role.substring(0, rogue.role.length() - BARE.length()), rogue.number, rogue.moves, rogue.weapon, rogue.irons, rogue.loot) : rogue;
        Random random = new Random(who.number * 0x9E3779B97F4A7C15L ^ who.role.hashCode() * 31L);
        random.nextInt();
        TroopData.Chief chief = who.role.equals("bandit_captain") ? TroopData.CHIEFS.get(who.number % TroopData.CHIEFS.size()) : null;
        List<String> wear = new ArrayList<>();
        if (chief != null) {
            wear.addAll(chief.wear());
        } else {
            TroopData.Outfit outfit = TroopData.ROGUES.getOrDefault(who.role, TroopData.ROGUES.get("bandit"));
            wear.addAll(outfit.wear());
            for (List<String> row : outfit.pick()) {
                for (String piece : row.get(random.nextInt(row.size())).split("\\+")) {
                    if (!piece.isEmpty() && !wear.contains(piece)) {
                        wear.add(piece);
                    }
                }
            }
        }
        if (who.weapon != null) {
            wear.removeIf(piece -> piece.startsWith("wp_"));
            if (!who.weapon.isEmpty()) {
                wear.add(who.weapon);
            }
        }
        if (bare) {
            wear.removeAll(TRADE);
            if (who.number % 3 != 0) {
                wear.remove("h_gugel");                                                        // die Kapuze im Nacken
            }
        }
        if (who.role.equals("magpie")) {
            return assemble(wear, who.moves, List.of("face_f1"), "bald", MAGPIE, TroopData.ROGUE_BONES, TroopData.ROGUE);     // (ihr Haar gehört zu ihrem Gewand)
        }
        if (who.irons) {
            // alles, womit er sich wehren könnte, ist ihm abgenommen
            wear.removeAll(List.of("k_knives", "k_sheath", "k_quiver", "k_keys", "k_pack"));
            wear.add("i_irons");
        }
        if (who.loot) {
            wear.removeAll(List.of("k_pack", "k_quiver", "c_rag"));
            wear.add("k_loot");
        }
        if (chief != null) {
            List<String> folk = new ArrayList<>(List.of("face_" + chief.face(), "beard_" + chief.beard()));
            folk.addAll(chief.scars());
            return assemble(wear, who.moves, folk, chief.hair(), chief.people(), TroopData.ROGUE_BONES, TroopData.ROGUE);
        }
        boolean female = !who.role.equals("pirate_captain") && random.nextInt(5) == 0;
        List<String> faces = TroopData.FACES.entrySet().stream().filter(e -> e.getValue().female() == female).map(Map.Entry::getKey).toList();
        List<String> folk = new ArrayList<>(List.of("face_" + faces.get(random.nextInt(faces.size()))));
        String hair = female ? random.nextInt(3) == 0 ? "curls" : random.nextBoolean() ? "tail" : "long" : List.of("short", "tail", "long", "wild", "bald", "curls").get(random.nextInt(6));
        if (!female && random.nextInt(100) < 74) {
            folk.add("beard_" + TroopData.BEARD.get(random.nextInt(TroopData.BEARD.size())));
        }
        if (random.nextInt(100) < 45) {
            folk.add(CaptainBadge.SCARS[random.nextInt(CaptainBadge.SCARS.length)]);
        }
        return assemble(wear, who.moves, folk, hair, random.nextInt(TroopData.PEOPLE.size()), TroopData.ROGUE_BONES, TroopData.ROGUE);
    }

    private static final Map<String, TroopLook> FIGHTERS = new HashMap<>();

    /** Ein Kämpfer der Großen Arena oder ihr Meister (seit 2.0, {@link TroopData#FIGHTERS}): jeder hat sein festes Aussehen. {@code bare}: ohne Waffen. */
    public static TroopLook fighter(String id, String moves, boolean bare) {
        return FIGHTERS.computeIfAbsent(id + "/" + moves + (bare ? "-" : "+"), key -> {
            TroopData.Chief who = TroopData.FIGHTERS.getOrDefault(id, TroopData.FIGHTERS.values().iterator().next());
            List<String> wear = new ArrayList<>(who.wear());
            if (bare) {
                wear.removeIf(piece -> piece.startsWith("wp_"));
            }
            List<String> folk = new ArrayList<>(List.of("face_" + who.face()));
            if (!who.beard().isEmpty()) {
                folk.add("beard_" + who.beard());
            }
            folk.addAll(who.scars());
            return assemble(wear, moves, folk, who.hair(), who.people(), TroopData.ARENA_BONES, TroopData.ARENA);
        });
    }

    /** Jemand aus dem Alltag: sein Beruf, wer er ist, und was er gerade in der Hand hat ({@code null}: nichts aus dem Kleiderschrank); {@code asleep}: Hut und Gepäck liegen neben dem Bett. */
    private record Townsman(String role, boolean female, int number, @Nullable String tool, boolean asleep, String moves) {}

    private static final Map<Townsman, TroopLook> TOWNSFOLK = new HashMap<>();

    /**
     * Bürger, Dorfbewohner, Händler, Pilger … (seit 2.0): die Kleider seines Berufs ({@code troop/civil.json}), zusammengewürfelt wie bei den Räubern, aber sauber, mit freundlichem Gesicht
     * und ohne Narben. {@code tool}: das Gerät in seiner Hand.
     */
    public static TroopLook civil(String role, boolean female, int number, @Nullable String tool, boolean asleep, String moves) {
        return TOWNSFOLK.computeIfAbsent(new Townsman(role, female, Math.floorMod(number, VARIETY), tool, asleep, moves), TroopLook::neighbour);
    }

    /** Ein Herrscher auf dem Hofball: das Festkleid seiner Rolle, aber sein eigenes Gesicht, sein Haar, sein Bart. */
    private record Dignitary(String role, boolean female, int number, String face, String hair, @Nullable String beard, @Nullable String tool, String moves) {}

    private static final Map<Dignitary, TroopLook> DIGNITARIES = new HashMap<>();

    public static TroopLook dignitary(String role, boolean female, int number, String face, String hair, @Nullable String beard, @Nullable String tool, String moves) {
        return DIGNITARIES.computeIfAbsent(new Dignitary(role, female, Math.floorMod(number, VARIETY), face, hair, beard, tool, moves), who -> {
            List<String> wear = outfit(who.role, who.female, new Random(who.number * 0x9E3779B97F4A7C15L ^ who.role.hashCode() * 31L));
            if (who.tool != null) {
                wear.add(who.tool);
            }
            List<String> folk = new ArrayList<>(List.of("face_" + who.face));
            if (who.beard != null) {
                folk.add("beard_" + who.beard);
            }
            return assemble(wear, who.moves, folk, who.hair, 0, TroopData.CIVIL_BONES, TroopData.CIVIL);
        });
    }

    /** Die Kleider einer Rolle, aus jeder Zeile eines gewählt. */
    private static List<String> outfit(String role, boolean female, Random random) {
        String sex = female ? "f" : "m";
        TroopData.Outfit outfit = TroopData.CIVILS.getOrDefault(role + "_" + sex, TroopData.CIVILS.get("peasant_" + sex));
        random.nextInt();
        List<String> wear = new ArrayList<>(outfit.wear());
        for (List<String> row : outfit.pick()) {
            for (String piece : row.get(random.nextInt(row.size())).split("\\+")) {
                if (!piece.isEmpty() && !wear.contains(piece)) {
                    wear.add(piece);
                }
            }
        }
        return wear;
    }

    private static TroopLook neighbour(Townsman who) {
        String sex = who.female ? "f" : "m";
        Random random = new Random(who.number * 0x9E3779B97F4A7C15L ^ who.role.hashCode() * 31L);
        List<String> wear = outfit(who.role, who.female, random);
        if (who.tool != null) {
            wear.add(who.tool);
            if (who.tool.equals("wp_sword")) {
                wear.remove("k_hilt");                                                         // es steckt ja nicht mehr in der Scheide
            }
        }
        if (who.asleep) {
            undress(wear);
        }
        boolean child = TroopData.YOUNG.contains(who.role);
        List<String> faces = TroopData.CIVIL_FACES.get(child ? "f" : sex);                     // (das weiche Gesicht passt auch zu kleinen Jungen)
        String face = child ? faces.getFirst() : faces.get(random.nextInt(faces.size()));
        List<String> folk = new ArrayList<>(List.of("face_" + face));
        String hair = child ? (who.female ? List.of("tail", "tail", "long", "curls") : List.of("short", "curls", "short", "curls")).get(random.nextInt(4))
                : who.female ? List.of("long", "long", "tail", "curls").get(random.nextInt(4)) : List.of("short", "short", "short", "curls", "tail", "long", "bald").get(random.nextInt(7));
        if (!who.female && !child && random.nextInt(100) < 62) {
            folk.add("beard_" + TroopData.BEARD.get(random.nextInt(TroopData.BEARD.size())));
        }
        int people = random.nextInt(TroopData.PEOPLE.size());
        // grau ist oft, wer schon Falten hat, und nur selten, wer noch keine hat
        boolean grey = random.nextInt(100) < (TroopData.FACES.get(face).old() > 0 ? 55 : 4) || TroopData.OLD.contains(who.role);
        for (int i = 0; i < TroopData.PEOPLE.size() && TroopData.PEOPLE.get(people).get(1).equals("grey") != grey; i++) {
            people = (people + 1) % TroopData.PEOPLE.size();
        }
        return assemble(wear, who.moves, folk, hair, people, TroopData.CIVIL_BONES, TroopData.CIVIL);
    }

    /** Setzt jemanden zusammen, dessen Gesicht, Bart und Narben ({@code face}) schon feststehen; was Helm, Hut oder Tuch verdecken, bleibt weg. */
    private static TroopLook assemble(List<String> wear, String moves, List<String> face, String hair, int people, List<String> bones, Map<String, List<String>> extra) {
        List<String> folk = new ArrayList<>(List.of("n_neck"));
        for (String piece : wear) {
            if (TroopData.FOLK.containsKey(piece)) {
                folk.add(piece);
            }
        }
        Set<String> without = new HashSet<>();
        if (wear.stream().noneMatch(TroopData.CLOSED::contains)) {
            boolean masked = wear.stream().anyMatch(TroopData.COVERS_FACE::contains);
            face.stream().filter(piece -> !masked || !piece.startsWith("beard_")).forEach(folk::add);
            if (wear.stream().noneMatch(TroopData.COVERS_HAIR::contains)) {
                folk.add("hair_" + hair);
                if (wear.stream().anyMatch(TroopData.COVERS_TOP::contains)) {
                    without.add("hair_" + hair + "_top");
                }
            }
        }
        return new TroopLook(moves, flags(TroopData.GEAR_BONES, TroopData.GEAR, wear, Set.of()), flags(TroopData.FOLK_BONES, TroopData.FOLK, folk, without), people,
                chains(moves, wear, folk), flags(bones, extra, wear, Set.of()));
    }

    private static TroopLook enlist(Soldier who) {
        TroopData.Outfit outfit = TroopData.SOLDIERS.getOrDefault(who.type.id(), TroopData.SOLDIERS.get("swordsman"));
        Random random = new Random(who.number * 0x9E3779B97F4A7C15L ^ who.type.id().hashCode() * 31L);
        random.nextInt();
        List<String> wear = new ArrayList<>(outfit.wear());
        for (List<String> row : outfit.pick()) {
            String piece = row.get(random.nextInt(row.size()));
            if (!piece.isEmpty()) {
                wear.add(piece);
            }
        }
        if (who.weapon != null) {
            wear.removeIf(piece -> piece.startsWith("wp_") && !piece.equals("wp_shield"));
            if (!who.weapon.isEmpty()) {
                wear.add(who.weapon);
            }
        }
        wear.remove("wp_shield");
        if (who.shield) {
            wear.add("wp_shield");
        }
        String wide = wear.stream().anyMatch(TroopData.WIDE::contains) ? "_w" : "";
        if (who.medals != 0) {
            // seit Teil 10: die goldene Ordenskette, daran je Heldentat ein Medaillon
            wear.remove("e_chain");
            wear.add("o_chain" + wide);
            for (io.github.sirschrolli.kingdomsatwar.war.honour.Deed deed : io.github.sirschrolli.kingdomsatwar.war.honour.Deed.of(who.medals)) {
                wear.add("o_" + deed.id() + wide);
            }
        }
        if (who.rank > 0) {
            String name = TroopData.RANKS.get(who.rank - 1);
            wear.remove("e_chain");
            wear.add("r_" + name + wide);
            if (who.rank > 1 && who.medals == 0) {
                wear.add("r_" + name + "_sign" + wide);
            }
            wear.add("r_" + name + "_arm");
            if (who.rank > 1) {
                if (wear.remove("p_plate")) {
                    wear.add("p_gold");
                } else {
                    wear.remove("p_cap");
                    wear.remove("p_cloth");
                    wear.add("r_shoulders");
                }
            }
            if (who.rank > 3) {
                wear.remove("c_half");
                wear.add("r_laurel");
                if (!wear.contains("c_cape")) {
                    wear.add("c_cape");
                }
            }
        }
        if (who.moves.equals(WardrobeRenderer.ASLEEP)) {
            undress(wear);
        }
        return person(random, wear, who.moves, false, who.female, "");
    }

    /** Zum Schlafen legt er ab, was drückt: Helm oder Hut, Umhang, Schulterstücke, Waffe, Schild und Gepäck. */
    private static void undress(List<String> wear) {
        wear.removeIf(piece -> List.of("h_", "x_", "wt_", "wp_", "k_", "p_", "c_").contains(piece.substring(0, Math.min(piece.length(), piece.indexOf('_') + 1)))
                || piece.equals("r_laurel") || piece.equals("r_shoulders"));
    }

    public static TroopLook of(WarriorRole role, Realm realm, int number) {
        return of(role, realm, number, 0);
    }

    /** {@code worn}: Wie weit seine Rüstung schon zerbrochen ist (0 bis 3, siehe {@code client.arms.ArmorBreak}). */
    public static TroopLook of(WarriorRole role, Realm realm, int number, int worn) {
        String guard = role != WarriorRole.GUARD ? "-" : TroopData.GUARDS.containsKey(realm.id()) ? realm.id() : "";
        return KNOWN.computeIfAbsent(new Key(role.id(), false, guard, Math.floorMod(number, VARIETY), worn, ""), TroopLook::dress);
    }

    /** Ein Hauptmann mit Namen (Teil 10): seine Waffe, sein Gesicht, seine Narben – und je höher sein Rang, desto prächtiger. */
    public static TroopLook captain(CaptainBadge badge, int worn) {
        return KNOWN.computeIfAbsent(new Key("captain_" + badge.kit().id(), false, "-", Math.floorMod(badge.face(), VARIETY), worn,
                badge.rank() + (badge.female() ? "f" : "m") + badge.scars()), TroopLook::dress);
    }

    /** Was erst einem Feldhauptmann und erst einem Feldherrn zusteht. */
    private static final Set<String> SECOND = Set.of("p_gold", "p_fur");
    private static final Set<String> THIRD = Set.of("h_marshal", "x_crest", "e_chain");

    /** Der Gesandte neben dem Thron: Samt, Pelz und Amtskette aus demselben Kleiderschrank. */
    public static TroopLook envoy(int number) {
        return KNOWN.computeIfAbsent(new Key("envoy", false, "-", Math.floorMod(number, VARIETY), 0, ""), TroopLook::dress);
    }

    /** Der Herold unter der weißen Fahne (Teil 10): gekleidet wie der Gesandte; statt der Urkunde trägt er die Fahne ({@link #whiteFlag}). */
    public static TroopLook herald(int number) {
        return KNOWN.computeIfAbsent(new Key("herald", false, "-", Math.floorMod(number, VARIETY), 0, ""), TroopLook::dress);
    }

    /** Nur die Fahne in seiner Hand (sie wird für sich gezeichnet, denn sie ist weiß). */
    static TroopLook whiteFlag() {
        List<String> wear = List.of("wp_banner");
        return KNOWN.computeIfAbsent(new Key("flag", false, "-", 0, 0, ""), key -> new TroopLook("banner", flags(TroopData.GEAR_BONES, TroopData.GEAR, wear, Set.of()),
                new boolean[TroopData.FOLK_BONES.size()], 0, chains("banner", wear, List.of())));
    }

    /** Derselbe Mann als Lenker eines Streitwagens: das Schwert in der Scheide, die Zügel in den Fäusten. */
    public static TroopLook driver(WarriorRole role, int number, int worn) {
        return KNOWN.computeIfAbsent(new Key(role.id(), true, "-", Math.floorMod(number, VARIETY), worn, ""), TroopLook::dress);
    }

    /** Nimmt ab, was schon zerbrochen ist. */
    private static void strip(List<String> wear, int worn) {
        if (worn >= 1) {
            wear.removeAll(SHOULDERS);
        }
        if (worn >= 2 && wear.removeAll(HELMETS)) {
            wear.removeIf(piece -> piece.startsWith("x_"));
        }
        if (worn >= 3) {
            wear.remove("wp_shield");
            if (wear.remove("s_plate")) {
                wear.add("s_mail");
            }
        }
    }

    /** Welche Knochen der Ausrüstung ihm gegenüber {@code before} fehlen. */
    List<String> lost(TroopLook before) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < this.gear.length; i++) {
            if (before.gear[i] && !this.gear[i]) {
                out.add(TroopData.GEAR_BONES.get(i));
            }
        }
        return out;
    }

    private static TroopLook dress(Key key) {
        boolean herald = key.role.equals("herald");
        TroopData.Outfit outfit = TroopData.ROLES.getOrDefault(herald ? "envoy" : key.role, TroopData.ROLES.get("footman"));
        boolean berserker = key.role.equals(WarriorRole.BERSERKER.id());
        String moves = key.reins ? "reins" : herald ? "banner" : outfit.moves();
        Random random = new Random(key.number * 0x9E3779B97F4A7C15L ^ key.role.hashCode() * 31L);
        random.nextInt();
        List<String> wear = new ArrayList<>(outfit.wear());
        for (List<String> row : outfit.pick()) {
            String piece = row.get(random.nextInt(row.size()));
            if (!piece.isEmpty()) {
                wear.add(piece);
            }
        }
        if (herald) {
            wear.remove("wp_charter");
        }
        if (!key.guard.equals("-")) {
            wear.addAll(TroopData.GUARDS.get(key.guard));
        }
        if (!key.badge.isEmpty()) {
            int rank = key.badge.charAt(0) - '0';
            if (rank < 2 && wear.removeAll(THIRD)) {
                wear.add("h_captain");
                wear.add("x_plume");
            }
            if (rank < 1) {
                wear.removeAll(SECOND);
            }
        }
        if (key.reins) {
            wear.removeIf(piece -> piece.startsWith("wp_"));
            if (wear.contains("k_sheath")) {
                wear.add("k_hilt");
            }
        }
        strip(wear, key.worn);
        boolean chance = !berserker && random.nextInt(4) == 0;
        return person(random, wear, moves, berserker, key.badge.isEmpty() ? chance : key.badge.charAt(1) == 'f', key.badge);
    }

    /** Wer steckt darin? Gesicht, Haar und Bart, soweit der Helm sie zeigt. */
    private static TroopLook person(Random random, List<String> wear, String moves, boolean berserker, boolean female, String badge) {
        String helmet = null;
        for (String piece : wear) {
            if (piece.startsWith("h_")) {
                helmet = piece;
            }
        }
        List<String> faces = TroopData.FACES.entrySet().stream().filter(e -> e.getValue().female() == female).map(Map.Entry::getKey).toList();
        String face = faces.get(random.nextInt(faces.size()));
        String hair = berserker ? random.nextInt(3) == 0 ? "bald" : "wild"
                : female ? random.nextBoolean() ? "tail" : random.nextBoolean() ? "long" : "curls" : List.of("short", "short", "short", "tail", "long", "curls", "bald").get(random.nextInt(7));
        String beard = female || random.nextInt(100) < (berserker ? 6 : 42) ? null : TroopData.BEARD.get(random.nextInt(TroopData.BEARD.size()));
        List<String> folk = new ArrayList<>(List.of("n_neck"));
        for (String piece : wear) {
            if (TroopData.FOLK.containsKey(piece)) {
                folk.add(piece);
            }
        }
        Set<String> without = new HashSet<>();
        if (!covered(helmet, TroopData.CLOSED)) {
            folk.add("face_" + face);
            if (!covered(helmet, TroopData.COVERS_HAIR)) {
                folk.add("hair_" + hair);
                if (covered(helmet, TroopData.COVERS_TOP)) {
                    without.add("hair_" + hair + "_top");
                }
            }
            if (beard != null && !covered(helmet, TroopData.COVERS_FACE)) {
                folk.add("beard_" + beard);
            }
            if (!badge.isEmpty()) {
                int scars = Integer.parseInt(badge.substring(2));
                for (int i = 0; i < CaptainBadge.SCARS.length; i++) {
                    if ((scars & 1 << i) != 0) {
                        folk.add(CaptainBadge.SCARS[i]);
                    }
                }
            }
        }
        boolean[] gearFlags = flags(TroopData.GEAR_BONES, TroopData.GEAR, wear, Set.of());
        boolean[] folkFlags = flags(TroopData.FOLK_BONES, TroopData.FOLK, folk, without);
        int people = random.nextInt(TroopData.PEOPLE.size());
        return new TroopLook(moves, gearFlags, folkFlags, people, chains(moves, wear, folk), flags(TroopData.OWN_BONES, TroopData.OWN, wear, Set.of()));
    }

    private static boolean covered(@Nullable String helmet, Set<String> by) {
        return helmet != null && by.contains(helmet);
    }

    private static boolean[] flags(List<String> bones, Map<String, List<String>> pieces, List<String> wear, Set<String> without) {
        Set<String> seen = new HashSet<>();
        for (String piece : wear) {
            seen.addAll(pieces.getOrDefault(piece, List.of()));
        }
        boolean[] out = new boolean[bones.size()];
        for (int i = 0; i < out.length; i++) {
            String bone = bones.get(i);
            out[i] = bone.endsWith("_top") ? !without.contains(bone) : seen.contains(bone);
        }
        return out;
    }

    /** Welche der wehenden Ketten er trägt (die anderen werden nicht gerechnet). */
    private static boolean[] chains(String moves, List<String> wear, List<String> folk) {
        RulerMotion motion = RulerMotion.of("troop_" + moves);
        boolean[] out = new boolean[motion.chains.length];
        for (int i = 0; i < out.length; i++) {
            String bone = motion.chains[i].links()[0].bone();
            out[i] = bone.startsWith("flag") || bone.startsWith("pennon") || bone.startsWith("h_chaperon") && wear.contains("h_chaperon") || bone.startsWith("c_cape") && (wear.contains("c_cape") || wear.contains("c_rag"))
                    || bone.startsWith("c_half") && wear.contains("c_half") || bone.startsWith("long") && folk.contains("hair_long")
                    || bone.startsWith("tail") && folk.contains("hair_tail") || bone.startsWith("mane") && folk.contains("hair_wild")
                    || bone.startsWith("beard_long") && folk.contains("beard_long")
                    // (die Ketten der Festkleider heißen nach ihrem Stück: Ärmel, Schleier, Tablett)
                    || wear.stream().anyMatch(piece -> bone.startsWith(piece + "_"));
        }
        return out;
    }
}
