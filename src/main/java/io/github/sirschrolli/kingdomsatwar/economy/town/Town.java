package io.github.sirschrolli.kingdomsatwar.economy.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Eine Siedlung: gegründet mit dem Stadtbanner, gehört einem Spieler, hat einen Namen, Bewohner, fertige Gebäude und
 * Baustellen. Die Stufe ergibt sich aus der Zahl der Bewohner ({@link TownTier}). Seit 1.11.6 kann der Herr Freunde zu
 * Mitregenten ernennen: Sie verwalten die Siedlung mit ihm (anheuern, entlassen, bauen), nur Name, Krone und Rat bleiben
 * beim Herrn.
 */
public final class Town {
    /** So viele Mitregenten höchstens (mit dem Herrn acht – so viele spielen mit Essential zusammen). */
    public static final int MAX_CO_RULERS = 7;

    /** Ein Mitregent: Spieler und sein Name (zuletzt gesehen, für die Anzeige). */
    public record CoRuler(UUID id, String name) {
        public static final Codec<CoRuler> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(CoRuler::id),
                Codec.STRING.fieldOf("name").forGetter(CoRuler::name)
        ).apply(i, CoRuler::new));
    }

    /**
     * Ein angeheuerter Bürger: sein Lebewesen, Beruf, Name, sein Bett (Kopfende, in der Welt) und seine Werkstatt
     * (Ursprung des Gebäudes, in dem er arbeitet).
     */
    public record Resident(UUID entity, Profession profession, String name, int variant, Optional<BlockPos> bed, Optional<BlockPos> work) {
        public static final Codec<Resident> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("entity").forGetter(Resident::entity),
                Profession.CODEC.fieldOf("profession").forGetter(Resident::profession),
                Codec.STRING.fieldOf("name").forGetter(Resident::name),
                Codec.INT.optionalFieldOf("variant", 0).forGetter(Resident::variant),
                BlockPos.CODEC.optionalFieldOf("bed").forGetter(Resident::bed),
                BlockPos.CODEC.optionalFieldOf("work").forGetter(Resident::work)
        ).apply(i, Resident::new));

        Resident withBed(@Nullable BlockPos bed) {
            return new Resident(this.entity, this.profession, this.name, this.variant, Optional.ofNullable(bed), this.work);
        }

        Resident withWork(@Nullable BlockPos work) {
            return new Resident(this.entity, this.profession, this.name, this.variant, this.bed, Optional.ofNullable(work));
        }
    }

    /**
     * Ein fertiges Gebäude (Entwurf, Ursprung und Drehung des Bauplans in der Welt); bei einem eigenen Bauplan (Dragon
     * Architect) dessen Kennung. {@code print} (seit 1.0 Beta 17): der Fingerabdruck des Bauplans, nach dem es gebaut wurde ({@link
     * Upkeep#print}; 0: unbekannt, aus einer älteren Version) – ändert eine spätere Version den Entwurf, hält niemand das alte Haus für
     * beschädigt, und niemand „bessert“ es nach dem neuen Plan aus.
     */
    public record Building(BuildingType type, BlockPos origin, Rotation rotation, int design, Optional<String> custom, int print) {
        public static final Codec<Building> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuildingType.CODEC.fieldOf("type").forGetter(Building::type),
                BlockPos.CODEC.fieldOf("origin").forGetter(Building::origin),
                Rotation.CODEC.fieldOf("rotation").forGetter(Building::rotation),
                Codec.INT.optionalFieldOf("design", 0).forGetter(Building::design),
                Codec.STRING.optionalFieldOf("plan").forGetter(Building::custom),
                Codec.INT.optionalFieldOf("print", 0).forGetter(Building::print)
        ).apply(i, Building::new));

        public Building(BuildingType type, BlockPos origin, Rotation rotation) {
            this(type, origin, rotation, 0, Optional.empty(), 0);
        }

        public Building(BuildingType type, BlockPos origin, Rotation rotation, int design) {
            this(type, origin, rotation, design, Optional.empty(), 0);
        }

        /** Dasselbe Gebäude mit dem Fingerabdruck seines Bauplans. */
        Building withPrint(int print) {
            return new Building(this.type, this.origin, this.rotation, this.design, this.custom, print);
        }

        /** Der Bauplan dieses Gebäudes (sein Entwurf oder der eigene Plan). */
        public Blueprint plan() {
            return this.custom.isPresent() ? io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.blueprint(this.custom.get())
                    : this.type.blueprint(this.design);
        }

        /** Die Kurzfassung des eigenen Plans ({@code null}: kein eigener Plan oder unbekannt). */
        public io.github.sirschrolli.kingdomsatwar.architect.@Nullable PlanInfo info() {
            return this.custom.isPresent() ? io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.infoOf(this.custom.get()) : null;
        }

        public BlockPos world(BlockPos local) {
            return Blueprint.world(this.origin, this.rotation, local);
        }

        public BoundingBox bounds() {
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = this.info();
            return info != null ? info.worldBounds(this.origin, this.rotation) : this.plan().worldBounds(this.origin, this.rotation);
        }

        /** Betten (Kopfende, lokal) – bei eigenen Plänen aus der Kurzfassung, ohne den ganzen Plan zu laden. */
        public List<BlockPos> bedsLocal() {
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = this.info();
            return info != null ? info.shape().beds() : this.plan().beds();
        }
    }

    /**
     * Was an einer Baustelle geschieht (seit 1.0 Beta 17): ein Gebäude bauen, ein beschädigtes ausbessern (nur, was fehlt) oder eines
     * abreißen (von oben nach unten; die Hälfte der Baustoffe kommt ins Lager zurück). {@code CLEAR}: einen abgebrochenen, halbfertigen
     * Neubau wieder wegräumen – ein Abriss, nur stand da nie ein Gebäude.
     */
    public enum Kind implements net.minecraft.util.StringRepresentable {
        BUILD, REPAIR, DEMOLISH, CLEAR;

        public static final Codec<Kind> CODEC = net.minecraft.util.StringRepresentable.fromEnum(Kind::values);

        /** Wird hier etwas abgerissen? */
        public boolean tearsDown() {
            return this == DEMOLISH || this == CLEAR;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * Was sich die Siedlung über ihr Leben merkt (seit 1.0 Beta 17): ob Fremde zuziehen dürfen, an welchem Tag zuletzt jemand hätte
     * zuziehen können, für welchen Tag der Schmied Werkzeug gemacht hat und wann zuletzt ein Bürger ums Leben kam. Siedlungen aus
     * älteren Versionen fangen mit den Anfangswerten an.
     */
    public static final class Life {
        /** „Noch nie“. */
        public static final long NEVER = Long.MIN_VALUE;
        public static final Codec<Life> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("settlers", true).forGetter(l -> l.settlers),
                Codec.LONG.optionalFieldOf("settler_day", NEVER).forGetter(l -> l.settlerDay),
                Codec.LONG.optionalFieldOf("tools_day", NEVER).forGetter(l -> l.toolsDay),
                Codec.LONG.optionalFieldOf("grief_day", NEVER).forGetter(l -> l.griefDay),
                UUIDUtil.CODEC.listOf().optionalFieldOf("dismissed", List.of()).forGetter(l -> List.copyOf(l.dismissed)),
                Codec.LONG.listOf().optionalFieldOf("larder", List.of()).forGetter(l -> List.of(l.larderDay, (long) l.brought, (long) l.eaten,
                        (long) l.lastBrought, (long) l.lastEaten))
        ).apply(i, Life::new));

        /** Dürfen Fremde zuziehen? */
        public boolean settlers = true;
        /** Der Tag, an dem zuletzt jemand zuziehen konnte (höchstens einer am Tag). */
        public long settlerDay = NEVER;
        /** Der Tag, für den der Schmied gutes Werkzeug gemacht hat. */
        public long toolsDay = NEVER;
        /** Der Tag, an dem zuletzt ein Bürger ums Leben kam. */
        public long griefDay = NEVER;
        /** Wer entlassen wurde, während er gerade nicht geladen war: Er geht, sobald er wieder da ist. */
        public final java.util.Set<UUID> dismissed = new java.util.HashSet<>();
        /** Das Buch der Speisekammer: was die Bauern heute ({@link #larderDay}) und am Tag davor brachten und was gegessen wurde (Nährwert). */
        private long larderDay = NEVER;
        private int brought;
        private int eaten;
        private int lastBrought;
        private int lastEaten;

        Life() {}

        private Life(boolean settlers, long settlerDay, long toolsDay, long griefDay, List<UUID> dismissed, List<Long> larder) {
            this.settlers = settlers;
            this.settlerDay = settlerDay;
            this.toolsDay = toolsDay;
            this.griefDay = griefDay;
            this.dismissed.addAll(dismissed);
            if (larder.size() >= 5) {
                this.larderDay = larder.get(0);
                this.brought = larder.get(1).intValue();
                this.eaten = larder.get(2).intValue();
                this.lastBrought = larder.get(3).intValue();
                this.lastEaten = larder.get(4).intValue();
            }
        }

        private void turn(long day) {
            if (day != this.larderDay) {
                boolean next = day == this.larderDay + 1;
                this.lastBrought = next ? this.brought : 0;
                this.lastEaten = next ? this.eaten : 0;
                this.brought = 0;
                this.eaten = 0;
                this.larderDay = day;
            }
        }

        /** Ein Bauer hat Essen ins Lager gebracht (Nährwert). */
        public void brought(long day, int points) {
            this.turn(day);
            this.brought += points;
        }

        /** Jemand hat aus dem Lager gegessen (Nährwert). */
        public void eaten(long day, int points) {
            this.turn(day);
            this.eaten += points;
        }

        /** Was die Bauern gestern gebracht haben (Nährwert). */
        public int broughtYesterday(long day) {
            this.turn(day);
            return this.lastBrought;
        }

        /** Was gestern gegessen wurde (Nährwert). */
        public int eatenYesterday(long day) {
            this.turn(day);
            return this.lastEaten;
        }
    }

    /** Eine Baustelle: was gebaut wird, wo, und wie weit der Baumeister schon ist (Index im Bauablauf). */
    public static final class Project {
        public static final Codec<Project> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuildingType.CODEC.fieldOf("type").forGetter(p -> p.type),
                BlockPos.CODEC.fieldOf("origin").forGetter(p -> p.origin),
                Rotation.CODEC.fieldOf("rotation").forGetter(p -> p.rotation),
                Codec.INT.optionalFieldOf("progress", 0).forGetter(p -> p.progress),
                Codec.INT.optionalFieldOf("design", 0).forGetter(p -> p.design),
                Codec.STRING.optionalFieldOf("plan").forGetter(p -> Optional.ofNullable(p.custom)),
                Codec.BOOL.optionalFieldOf("fast", false).forGetter(p -> p.fast),
                Codec.INT.listOf().optionalFieldOf("sections", List.of()).forGetter(p -> p.sectionStates()),
                // seit 1.0 Beta 17; Baustellen aus älteren Versionen sind alle Neubauten
                Kind.CODEC.optionalFieldOf("kind", Kind.BUILD).forGetter(p -> p.kind)
        ).apply(i, (type, origin, rotation, progress, design, plan, fast, sections, kind) -> {
            Project p = new Project(type, origin, rotation, progress, design, plan.orElse(null));
            p.fast = fast;
            p.kind = kind;
            p.savedSections = sections.stream().mapToInt(Integer::intValue).toArray();
            return p;
        }));

        public final BuildingType type;
        public final BlockPos origin;
        public final Rotation rotation;
        /** Welcher Entwurf gebaut wird (siehe {@link BuildingType#designs()}). */
        public final int design;
        /** Kennung des eigenen Bauplans (Dragon Architect), sonst {@code null}. */
        public final @Nullable String custom;
        /** Bauweise: {@code false} Block für Block, {@code true} abschnittsweise (schneller, mehrere Blöcke auf einmal). */
        public boolean fast;
        /** Neubau, Reparatur oder Abriss? */
        private Kind kind = Kind.BUILD;
        public int progress;
        /** Kostbarer Block, auf den die Baustelle gerade wartet (nicht gespeichert). */
        public net.minecraft.world.item.@Nullable Item waitingItem;
        /** Baustoff, auf den die Baustelle gerade wartet (nicht gespeichert; der Baumeister prüft es neu). */
        public @Nullable Material waiting;
        /** Bauablauf (wird beim ersten Gebrauch berechnet, nicht gespeichert). */
        private @Nullable List<Blueprint.Step> steps;
        /** Die ganze Baustelle als eine Arbeit (gewöhnliche Pläne). */
        private @Nullable Work whole;
        /** Bauabschnitte eines großen eigenen Plans (beim ersten Gebrauch angelegt). */
        private @Nullable SiteSections site;
        /** Gespeicherter Zustand der Abschnitte (bis die Abschnitte angelegt sind). */
        int @Nullable [] savedSections;

        public Project(BuildingType type, BlockPos origin, Rotation rotation, int progress, int design, @Nullable String custom) {
            this.type = type;
            this.origin = origin;
            this.rotation = rotation;
            this.progress = progress;
            this.design = Math.floorMod(design, Math.max(1, type.designs()));
            this.custom = custom;
        }

        public Project(BuildingType type, BlockPos origin, Rotation rotation, int progress, int design) {
            this(type, origin, rotation, progress, design, null);
        }

        public Project(BuildingType type, BlockPos origin, Rotation rotation, int progress) {
            this(type, origin, rotation, progress, 0);
        }

        /** Eine Reparatur oder ein Abriss an einem fertigen Gebäude. */
        static Project at(Building building, Kind kind) {
            Project p = new Project(building.type(), building.origin(), building.rotation(), 0, building.design(), building.custom().orElse(null));
            p.kind = kind;
            return p;
        }

        public Kind kind() {
            return this.kind;
        }

        /** Das Gebäude, an dem gearbeitet wird (bei einem Neubau: das hier entsteht). */
        Building building() {
            // (nur ein Neubau steht sicher nach dem heutigen Plan da – ein älteres Haus, dessen Abriss abgebrochen wurde, vielleicht nicht)
            return new Building(this.type, this.origin, this.rotation, this.design, Optional.ofNullable(this.custom),
                    this.custom != null || this.kind != Kind.BUILD ? 0 : Upkeep.print(this.type, this.design));
        }

        /** Der Bauplan dieser Baustelle (ihr Entwurf oder der eigene Plan). */
        public Blueprint plan() {
            return this.custom != null ? io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.blueprint(this.custom)
                    : this.type.blueprint(this.design);
        }

        /** Die Kurzfassung des eigenen Plans ({@code null}: kein eigener Plan oder unbekannt). */
        public io.github.sirschrolli.kingdomsatwar.architect.@Nullable PlanInfo info() {
            return this.custom != null ? io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.infoOf(this.custom) : null;
        }

        public List<Blueprint.Step> steps() {
            if (this.steps == null) {
                List<Blueprint.Step> all = this.plan().steps(this.origin, this.rotation);
                this.steps = switch (this.kind) {
                    case BUILD -> all;
                    // ausbessern: nur, was im Plan steht – nichts wegräumen, was der Spieler dazugestellt hat
                    case REPAIR -> all.stream().filter(s -> !s.state().isAir()).toList();
                    // abreißen: von oben nach unten, das Zuletztgebaute zuerst; der Boden bleibt
                    case DEMOLISH, CLEAR -> {
                        List<Blueprint.Step> down = new ArrayList<>(all.stream().filter(s -> !s.state().isAir() && !s.foundation()).toList());
                        java.util.Collections.reverse(down);
                        down.sort(java.util.Comparator.comparingInt((Blueprint.Step s) -> s.pos().getY()).reversed());
                        yield down;
                    }
                };
            }
            return this.steps;
        }

        /** Ist an diesem Schritt noch etwas zu tun – beim Neubau, beim Ausbessern oder beim Abreißen? */
        public boolean needsWork(net.minecraft.server.level.ServerLevel level, Blueprint.Step step) {
            return switch (this.kind) {
                case BUILD -> Blueprint.needsWork(level, step);
                case REPAIR -> Upkeep.missing(level, step);
                case DEMOLISH, CLEAR -> Upkeep.standing(level, step, this.kind == Kind.CLEAR);
            };
        }

        /** Wird diese Baustelle in Abschnitten gebaut? (Große eigene Pläne – siehe {@link SiteSections#FROM}.) */
        public boolean sectioned() {
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = this.info();
            return info != null && this.kind == Kind.BUILD && SiteSections.large(info);
        }

        /** Die Bauabschnitte ({@code null}: gewöhnliche Baustelle oder Plan nicht ladbar). */
        public @Nullable SiteSections site() {
            if (this.site == null && this.sectioned()) {
                io.github.sirschrolli.kingdomsatwar.architect.PlanScan scan =
                        io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.scan(java.util.Objects.requireNonNull(this.custom));
                if (scan != null) {
                    this.site = new SiteSections(this, scan, this.savedSections);
                    this.savedSections = null;
                }
            }
            return this.site;
        }

        private List<Integer> sectionStates() {
            if (this.site != null) {
                return this.site.states();
            }
            if (this.savedSections != null) {
                List<Integer> list = new ArrayList<>();
                for (int v : this.savedSections) {
                    list.add(v);
                }
                return list;
            }
            return List.of();
        }

        /** Die ganze Baustelle als eine Arbeit (für gewöhnliche Pläne). */
        public Work whole() {
            if (this.whole == null) {
                this.whole = new Work(this, -1, 0, null, this.bounds());
            }
            return this.whole;
        }

        /** Stelle vor dem Eingang (lokal) – bei eigenen Plänen aus der Kurzfassung, ohne den ganzen Plan zu laden. */
        public BlockPos entranceLocal() {
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = this.info();
            return info != null ? info.shape().entrance() : this.plan().entrance();
        }

        /** Ist an der Baustelle schon etwas getan worden? (Für die Erstattung beim Abbrechen.) */
        public boolean started() {
            SiteSections site = this.sectioned() ? this.site() : null;
            return site != null ? site.started() : this.progress > 0;
        }

        /** Wie weit der Bau ist: gezählt werden nur die gesetzten Blöcke (das Räumen des Platzes zählt nicht). */
        public float fraction() {
            if (this.sectioned()) {
                SiteSections site = this.site();
                return site == null ? 0.0f : site.fraction();
            }
            List<Blueprint.Step> steps = this.steps();
            int total = 0;
            int done = 0;
            for (int i = 0; i < steps.size(); i++) {
                if (!steps.get(i).state().isAir()) {
                    total++;
                    if (i < this.progress) {
                        done++;
                    }
                }
            }
            return total == 0 ? 1.0f : Math.min(1.0f, done / (float) total);
        }

        public BoundingBox bounds() {
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = this.info();
            return info != null ? info.worldBounds(this.origin, this.rotation) : this.plan().worldBounds(this.origin, this.rotation);
        }

        /** Was ein Schritt an Baustoff kostet (eigene Pläne nach den Regeln des Dragon Architect; {@code null}: nichts). */
        public static @Nullable Material cost(Project project, Blueprint.Step step) {
            if (!project.type.costsMaterials() || project.kind.tearsDown()) {
                return null;
            }
            // ein Wunder kostet nur jeden vierten Stein (seit 2.0)
            if (project.type.wonder() && Math.floorMod(step.pos().getX() * 3 + step.pos().getY() * 5 + step.pos().getZ() * 7, io.github.sirschrolli.kingdomsatwar.architect.WonderPlans.PAID) != 0) {
                return null;
            }
            return project.custom != null && !step.foundation() ? io.github.sirschrolli.kingdomsatwar.architect.BuildRules.material(step.state())
                    : Blueprint.cost(step);
        }

        /** Der kostbare Block, den ein Schritt eines eigenen Plans aus dem Lager braucht ({@code null}: keinen). */
        public static net.minecraft.world.item.@Nullable Item precious(Project project, Blueprint.Step step) {
            return project.custom != null && !project.type.wonder() && !project.kind.tearsDown() && !step.foundation() && !step.state().isAir()
                    ? io.github.sirschrolli.kingdomsatwar.architect.BuildRules.precious(step.state(), true) : null;
        }

        /**
         * Was der Rest des Baus noch an Baustoffen braucht, in Einheiten je Baustoff (seit 1.0 Beta 13 – damit das Stadtfenster
         * und der Hinweis im Chat sagen können, was fehlt). Große Baustellen in Abschnitten schätzt es aus den Kosten des Plans
         * und dem Fortschritt. Mit {@code level} zählen Blöcke nicht mit, die schon richtig dastehen (der Baumeister überspringt sie).
         */
        public int[] remaining(net.minecraft.server.level.@Nullable ServerLevel level) {
            int[] need = new int[Material.values().length];
            if (!this.type.costsMaterials()) {
                return need;
            }
            if (this.sectioned()) {
                io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = this.info();
                if (info != null) {
                    float left = 1.0f - this.fraction();
                    for (Material m : Material.values()) {
                        need[m.ordinal()] = (int) Math.ceil(info.costs().units(m) * left);
                    }
                }
                return need;
            }
            List<Blueprint.Step> steps = this.steps();
            for (int i = Math.max(0, this.progress); i < steps.size(); i++) {
                Material m = cost(this, steps.get(i));
                if (m != null && this.open(level, steps.get(i))) {
                    need[m.ordinal()]++;
                }
            }
            return need;
        }

        /** Muss an diesem Schritt noch gebaut werden? (Ohne Welt oder ungeladen: ja.) */
        private boolean open(net.minecraft.server.level.@Nullable ServerLevel level, Blueprint.Step step) {
            return level == null || !level.isLoaded(step.pos()) || this.needsWork(level, step);
        }

        /** Welche kostbaren Blöcke der Rest des Baus noch braucht (nur eigene Pläne; Baustellen in Abschnitten geschätzt). */
        public java.util.Map<net.minecraft.world.item.Item, Integer> remainingPrecious(net.minecraft.server.level.@Nullable ServerLevel level) {
            java.util.Map<net.minecraft.world.item.Item, Integer> need = new java.util.LinkedHashMap<>();
            if (this.custom == null) {
                return need;
            }
            if (this.sectioned()) {
                io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = this.info();
                if (info != null) {
                    float left = 1.0f - this.fraction();
                    for (io.github.sirschrolli.kingdomsatwar.architect.PlanInfo.Precious p : info.costs().precious()) {
                        int n = (int) Math.ceil(p.count() * left);
                        if (n > 0) {
                            need.merge(p.item(), n, Integer::sum);
                        }
                    }
                }
                return need;
            }
            List<Blueprint.Step> steps = this.steps();
            for (int i = Math.max(0, this.progress); i < steps.size(); i++) {
                net.minecraft.world.item.Item item = precious(this, steps.get(i));
                if (item != null && this.open(level, steps.get(i))) {
                    need.merge(item, 1, Integer::sum);
                }
            }
            return need;
        }
    }

    /**
     * Eine Arbeit an einer Baustelle: der ganze Bauablauf (gewöhnliche Pläne; der Fortschritt steht in der Baustelle und
     * wird gespeichert) oder ein Bauabschnitt einer Großbaustelle im Rohbau ({@code phase} 0) bzw. mit den Einzelheiten
     * ({@code phase} 1); dort zählt der Fortschritt nur, solange gebaut wird – nach einem Neustart prüft der Baumeister
     * den Abschnitt einfach von vorn durch.
     */
    public static final class Work {
        public final Project project;
        /** Nummer des Abschnitts ({@code -1}: die ganze Baustelle). */
        public final int section;
        public final int phase;
        private final @Nullable List<Blueprint.Step> steps;
        private final BoundingBox bounds;
        private int progress;

        Work(Project project, int section, int phase, @Nullable List<Blueprint.Step> steps, BoundingBox bounds) {
            this.project = project;
            this.section = section;
            this.phase = phase;
            this.steps = steps;
            this.bounds = bounds;
        }

        public List<Blueprint.Step> steps() {
            return this.steps != null ? this.steps : this.project.steps();
        }

        public int progress() {
            return this.section < 0 ? this.project.progress : this.progress;
        }

        public void setProgress(int progress) {
            if (this.section < 0) {
                this.project.progress = progress;
            } else {
                this.progress = progress;
            }
        }

        public void advance() {
            this.setProgress(this.progress() + 1);
        }

        /** Wo gearbeitet wird (Welt; ein Abschnitt reicht bis eine Lage über den Plan). */
        public BoundingBox bounds() {
            return this.bounds;
        }

        public boolean whole() {
            return this.section < 0;
        }
    }

    public static final Codec<Town> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(t -> t.id),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(t -> t.owner),
            Codec.STRING.fieldOf("owner_name").forGetter(t -> t.ownerName),
            Codec.STRING.fieldOf("name").forGetter(t -> t.name),
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(t -> t.dimension),
            BlockPos.CODEC.fieldOf("banner").forGetter(t -> t.banner),
            Codec.BOOL.optionalFieldOf("has_banner", true).forGetter(t -> t.hasBanner),
            Codec.LONG.optionalFieldOf("founded", 0L).forGetter(t -> t.founded),
            Codec.BOOL.optionalFieldOf("queen", false).forGetter(t -> t.queen),
            Codec.BOOL.optionalFieldOf("crowned", false).forGetter(t -> t.crowned),
            Resident.CODEC.listOf().optionalFieldOf("residents", List.of()).forGetter(t -> List.copyOf(t.residents)),
            Building.CODEC.listOf().optionalFieldOf("buildings", List.of()).forGetter(t -> List.copyOf(t.buildings)),
            Project.CODEC.listOf().optionalFieldOf("projects", List.of()).forGetter(t -> List.copyOf(t.projects)),
            CoRuler.CODEC.listOf().optionalFieldOf("co_rulers", List.of()).forGetter(t -> List.copyOf(t.coRulers)),
            // seit 1.0 Beta 15: wann die Siedlung zuletzt lief (Tageszeit-Uhr der Welt; 0: unbekannt, etwa aus älteren Versionen)
            Codec.LONG.optionalFieldOf("last_active", 0L).forGetter(t -> t.lastActive),
            // seit 1.0 Beta 17: Zuzug, Werkzeug, Trauer (das sechzehnte und letzte Feld, das hier hineinpasst – mehr kommt in Life)
            Life.CODEC.optionalFieldOf("life").forGetter(t -> Optional.of(t.life))
    ).apply(i, Town::new));

    /** So viele Baumeister mehr darf eine Siedlung anheuern, solange sie eine Großbaustelle hat. */
    public static final int GREAT_SITE_BUILDERS = 4;

    /** Betten im Lager am Stadtbanner (für die ersten Bewohner, bevor es Häuser gibt). */
    public static final int CAMP_BEDS = 2;

    private final UUID id;
    private final UUID owner;
    private String ownerName;
    private String name;
    private final ResourceKey<Level> dimension;
    private BlockPos banner;
    private boolean hasBanner;
    private final long founded;
    private boolean queen;
    private boolean crowned;
    private final List<Resident> residents = new ArrayList<>();
    private final List<Building> buildings = new ArrayList<>();
    private final List<Project> projects = new ArrayList<>();
    private final List<CoRuler> coRulers = new ArrayList<>();
    /**
     * Seit 1.0 Beta 15: wann die Siedlung zuletzt lief (die Tageszeit-Uhr der Welt). War sie eine Weile nicht geladen, holt
     * {@code CatchUp} beim Zurückkommen die verpasste Arbeit nach. 0: unbekannt (dann wird nichts nachgeholt).
     */
    private long lastActive;
    private final Life life;

    private Town(UUID id, UUID owner, String ownerName, String name, ResourceKey<Level> dimension, BlockPos banner, boolean hasBanner,
            long founded, boolean queen, boolean crowned, List<Resident> residents, List<Building> buildings, List<Project> projects,
            List<CoRuler> coRulers, long lastActive, Optional<Life> life) {
        this.lastActive = lastActive;
        this.life = life.orElseGet(Life::new);
        this.id = id;
        this.owner = owner;
        this.ownerName = ownerName;
        this.name = name;
        this.dimension = dimension;
        this.banner = banner;
        this.hasBanner = hasBanner;
        this.founded = founded;
        this.queen = queen;
        this.crowned = crowned;
        this.residents.addAll(residents);
        this.buildings.addAll(buildings);
        this.projects.addAll(projects);
        for (CoRuler ruler : coRulers) {
            if (!ruler.id().equals(owner) && this.coRulers.stream().noneMatch(r -> r.id().equals(ruler.id()))) {
                this.coRulers.add(ruler);
            }
        }
    }

    public static Town found(UUID owner, String ownerName, String name, ResourceKey<Level> dimension, BlockPos banner, long time) {
        return new Town(UUID.randomUUID(), owner, ownerName, name, dimension, banner, true, time, false, false, List.of(), List.of(), List.of(),
                List.of(), 0L, Optional.empty());
    }

    /** Zuzug, Werkzeug, Trauer – was sich die Siedlung über ihr Leben merkt. */
    public Life life() {
        return this.life;
    }

    /** Wann die Siedlung zuletzt lief (Tageszeit-Uhr der Welt; 0: unbekannt). */
    public long lastActive() {
        return this.lastActive;
    }

    public void setLastActive(long time) {
        this.lastActive = time;
    }

    // ---------------------------------------------------------------- Grunddaten

    public UUID id() {
        return this.id;
    }

    public UUID owner() {
        return this.owner;
    }

    public String ownerName() {
        return this.ownerName;
    }

    void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String name() {
        return this.name;
    }

    void setName(String name) {
        this.name = name;
    }

    public ResourceKey<Level> dimension() {
        return this.dimension;
    }

    public BlockPos banner() {
        return this.banner;
    }

    public boolean hasBanner() {
        return this.hasBanner;
    }

    void moveBanner(BlockPos pos) {
        this.banner = pos;
        this.hasBanner = true;
    }

    void removeBanner() {
        this.hasBanner = false;
    }

    public long founded() {
        return this.founded;
    }

    public boolean queen() {
        return this.queen;
    }

    void setQueen(boolean queen) {
        this.queen = queen;
    }

    public boolean crowned() {
        return this.crowned;
    }

    void setCrowned(boolean crowned) {
        this.crowned = crowned;
    }

    // ---------------------------------------------------------------- Herr und Mitregenten

    /** Die Mitregenten, in der Reihenfolge ihrer Ernennung. */
    public List<CoRuler> coRulers() {
        return List.copyOf(this.coRulers);
    }

    public boolean isCoRuler(UUID player) {
        return this.coRulers.stream().anyMatch(r -> r.id().equals(player));
    }

    /** Herr oder Mitregent: darf die Siedlung verwalten (anheuern, entlassen, bauen, Baustellen ändern). */
    public boolean mayManage(UUID player) {
        return this.owner.equals(player) || this.isCoRuler(player);
    }

    /** Ernennt einen Mitregenten (oder frischt seinen Namen auf); {@code false}, wenn er der Herr ist oder kein Platz mehr frei. */
    boolean appoint(UUID player, String name) {
        if (this.owner.equals(player)) {
            return false;
        }
        for (int i = 0; i < this.coRulers.size(); i++) {
            if (this.coRulers.get(i).id().equals(player)) {
                this.coRulers.set(i, new CoRuler(player, name));
                return true;
            }
        }
        if (this.coRulers.size() >= MAX_CO_RULERS) {
            return false;
        }
        this.coRulers.add(new CoRuler(player, name));
        return true;
    }

    /** Setzt einen Mitregenten ab; {@code false}, wenn er keiner war. */
    boolean depose(UUID player) {
        return this.coRulers.removeIf(r -> r.id().equals(player));
    }

    // ---------------------------------------------------------------- Stufe und Fläche

    public TownTier tier() {
        return TownTier.of(this.residents.size());
    }

    public int radius() {
        return this.tier().radius();
    }

    public boolean contains(ResourceKey<Level> dimension, BlockPos pos) {
        return dimension.equals(this.dimension) && TownEdge.inside(this.banner, this.radius(), pos.getX(), pos.getZ());
    }

    // ---------------------------------------------------------------- Bewohner

    public List<Resident> residents() {
        return List.copyOf(this.residents);
    }

    public int count(Profession profession) {
        int n = 0;
        for (Resident r : this.residents) {
            if (r.profession() == profession) {
                n++;
            }
        }
        return n;
    }

    public @Nullable Resident resident(UUID entity) {
        for (Resident r : this.residents) {
            if (r.entity().equals(entity)) {
                return r;
            }
        }
        return null;
    }

    void addResident(Resident resident) {
        this.residents.add(resident);
    }

    boolean removeResident(UUID entity) {
        return this.residents.removeIf(r -> r.entity().equals(entity));
    }

    void updateResident(Resident resident) {
        for (int i = 0; i < this.residents.size(); i++) {
            if (this.residents.get(i).entity().equals(resident.entity())) {
                this.residents.set(i, resident);
            }
        }
    }

    /**
     * Seit 1.0 Beta 17: die Betten, die in den Häusern wirklich stehen – wer eines wegnimmt, nimmt jemandem den Schlafplatz (vorher zählte
     * es weiter), wer es im Haus umstellt, nicht. Nicht gespeichert; {@code null}: noch nicht nachgesehen, dann gilt der Bauplan.
     */
    private @Nullable List<BlockPos> standingBeds;

    void setStandingBeds(@Nullable List<BlockPos> beds) {
        this.standingBeds = beds == null ? null : List.copyOf(beds);
    }

    /** Alle Betten der Siedlung (in fertigen Gebäuden), in der Welt – ohne die Gästebetten der Herberge (seit 3.2.6). */
    public List<BlockPos> beds() {
        return this.standingBeds != null ? this.standingBeds : this.plannedBeds();
    }

    private List<BlockPos> plannedBeds() {
        List<BlockPos> beds = new ArrayList<>();
        for (Building building : this.buildings) {
            if (building.type() == BuildingType.INN) {
                continue;
            }
            for (BlockPos bed : building.bedsLocal()) {
                beds.add(building.world(bed));
            }
        }
        return beds;
    }

    /** Wie viele Bewohner Platz haben: Betten in Gebäuden plus das Lager am Banner. */
    public int capacity() {
        return CAMP_BEDS + this.beds().size();
    }

    public int freeBeds() {
        return Math.max(0, this.capacity() - this.residents.size());
    }

    // ---------------------------------------------------------------- Gebäude und Baustellen

    public List<Building> buildings() {
        return List.copyOf(this.buildings);
    }

    public int count(BuildingType type) {
        int n = 0;
        for (Building b : this.buildings) {
            if (b.type() == type) {
                n++;
            }
        }
        return n;
    }

    /** Arbeitsplätze für einen Beruf (der Baumeister hat immer einen, solange die Siedlung steht). */
    public int jobs(Profession profession) {
        BuildingType workplace = profession.workplace();
        if (profession == Profession.BUILDER) {
            // Baumeister: einer im Lager und im Weiler, dann einer mehr je Stufe; eine Großbaustelle braucht vier mehr
            int jobs = Math.max(1, this.tier().ordinal());
            for (Project p : this.projects) {
                if (p.sectioned()) {
                    jobs += GREAT_SITE_BUILDERS;
                    break;
                }
            }
            return jobs;
        }
        if (workplace == null) {
            return this.tier().ordinal() >= TownTier.VILLAGE.ordinal() ? 2 : 1;
        }
        return this.count(workplace) * workplace.jobs();
    }

    public @Nullable Building building(BlockPos origin) {
        for (Building b : this.buildings) {
            if (b.origin().equals(origin)) {
                return b;
            }
        }
        return null;
    }

    /** Wie viele Bewohner in diesem Gebäude arbeiten. */
    public int workers(BlockPos origin) {
        int n = 0;
        for (Resident r : this.residents) {
            if (r.work().isPresent() && r.work().get().equals(origin)) {
                n++;
            }
        }
        return n;
    }

    /** Ist dieses Bett schon vergeben? */
    public boolean bedTaken(BlockPos bed) {
        for (Resident r : this.residents) {
            if (r.bed().isPresent() && r.bed().get().equals(bed)) {
                return true;
            }
        }
        return false;
    }

    /** Ein Gebäude gehört jetzt zur Siedlung (gebaut wird über {@link TownManager}; direkt nur für Tests). */
    public void addBuilding(Building building) {
        this.buildings.add(building);
        this.standingBeds = null;
    }

    /**
     * Ein Gebäude gehört nicht mehr zur Siedlung (abgerissen oder zerstört): Wer dort sein Bett oder seine Arbeit hatte, verliert sie –
     * {@link TownManager#assignHomes} verteilt dann neu.
     */
    void removeBuilding(Building building) {
        if (!this.buildings.remove(building)) {
            return;
        }
        this.standingBeds = null;
        java.util.Set<BlockPos> beds = new java.util.HashSet<>();
        for (BlockPos bed : building.bedsLocal()) {
            beds.add(building.world(bed));
        }
        BoundingBox house = building.bounds();
        for (Resident r : this.residents()) {
            Resident updated = r;
            if (r.bed().isPresent() && (beds.contains(r.bed().get()) || house.isInside(r.bed().get()))) {
                updated = updated.withBed(null);
            }
            if (r.work().isPresent() && r.work().get().equals(building.origin())) {
                updated = updated.withWork(null);
            }
            if (updated != r) {
                this.updateResident(updated);
            }
        }
    }

    /** Dasselbe Gebäude, neu aufgeschrieben (mit dem Fingerabdruck seines Bauplans). */
    void replaceBuilding(Building old, Building building) {
        int i = this.buildings.indexOf(old);
        if (i >= 0) {
            this.buildings.set(i, building);
        }
    }

    /** Die Baustelle an dieser Stelle ({@code null}: keine). */
    public @Nullable Project project(BlockPos origin) {
        for (Project p : this.projects) {
            if (p.origin.equals(origin)) {
                return p;
            }
        }
        return null;
    }

    /** Zieht eine Baustelle vor: Sie kommt als Erste dran. */
    boolean prefer(Project project) {
        if (this.projects.indexOf(project) <= 0) {
            return false;
        }
        this.projects.remove(project);
        this.projects.addFirst(project);
        TownLife.forgetNeeds(this);
        return true;
    }

    public List<Project> projects() {
        return this.projects;
    }

    void addProject(Project project) {
        this.projects.add(project);
        TownLife.forgetNeeds(this);
    }

    void removeProject(Project project) {
        this.projects.remove(project);
        TownLife.forgetNeeds(this);
    }

    /** Überschneidet sich ein Bereich mit einem Gebäude, einer Baustelle oder dem Banner? */
    public boolean overlaps(BoundingBox box) {
        return this.overlaps(box, false);
    }

    /**
     * Überschneidet sich ein Bauplatz mit einem Bau, einer Baustelle oder dem Banner? Zwischen zwei Bauten bleibt ein Block Platz
     * – nur Burgbausteine ({@code castle}) dürfen andere Burgbausteine berühren (Turm an Mauer an Turm).
     */
    public boolean overlaps(BoundingBox box, boolean castle) {
        BoundingBox inflated = box.inflatedBy(1);
        for (Building b : this.buildings) {
            if (b.bounds().intersects(castle && b.type() == BuildingType.CASTLE ? box : inflated)) {
                return true;
            }
        }
        for (Project p : this.projects) {
            if (p.bounds().intersects(castle && p.type == BuildingType.CASTLE ? box : inflated)) {
                return true;
            }
        }
        return this.hasBanner && inflated.isInside(this.banner);
    }
}
