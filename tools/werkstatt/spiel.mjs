// spiel.mjs PAKET PROBE.mjs – eine kleine Welt in Node, um Scripts des Pakets ohne Server auszuprobieren (Sekunden statt Viertelstunden).
//
// Nachgebaut ist nur, was Kämpfe brauchen: flacher Boden (oben auf y = 120), Wesen mit Ort, Schwung, Leben, Eigenschaften und Ereignissen (gegen das Verhaltenspaket geprüft: Eine
// Eigenschaft, die es nicht gibt, ein Wert außerhalb, eine Zahl, die keine ist, wirft wie im Spiel), Schaden mit seinen Ereignissen, Zeitgeber. Alles andere ist eine Attrappe,
// die alles mit sich machen lässt. Die Probe bekommt: { tick(n), dimension, player(at), spawn(id, at), load(modul), system, world, errors }
import fs from "node:fs"; import path from "node:path"; import { pathToFileURL } from "node:url"; import { register } from "node:module";
const pack = path.resolve(process.argv[2]), root = path.join(pack, "bp/scripts"), names = {};
(function walk(d) { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const p = path.join(d, e.name); if (e.isDirectory()) walk(p); else if (p.endsWith(".js")) {
  for (const m of fs.readFileSync(p, "utf8").matchAll(/import\s*\{([^}]*)\}\s*from\s*"(@minecraft\/[\w-]+)"/g)) for (const n of m[1].split(",")) { const w = n.trim().split(/\s+as\s+/)[0]; if (w) (names[m[2]] ??= new Set()).add(w); } } } })(root);

// ------------------------------------------------------------------------------------------------ Attrappe
const dummy = name => new Proxy(function () {}, {
  get: (_, k) => (k === Symbol.toPrimitive ? () => name : k === Symbol.iterator ? function* () {} : k === "then" ? undefined : k === "length" ? 0 : k === "toString" ? () => name : k === "prototype" ? {} : dummy(`${name}.${String(k)}`)),
  apply: () => dummy(`${name}()`), construct: () => dummy(`new ${name}`), has: () => true, ownKeys: () => ["prototype"],
});
const sane = (v, what) => { for (const k of ["x", "y", "z"]) if (typeof v?.[k] !== "number" || !Number.isFinite(v[k])) throw new TypeError(`${what}: ${k} ist ${v?.[k]}`); return v; };

// ------------------------------------------------------------------------------------------------ Zeit
const timers = new Map(), sun = { off: 6000 }; let number = 0;
const system = {
  currentTick: 1000,
  runInterval(fn, every = 1) { timers.set(++number, { fn, every, at: system.currentTick + every }); return number; },
  runTimeout(fn, after = 1) { timers.set(++number, { fn, at: system.currentTick + Math.max(1, after) }); return number; },
  run(fn) { return system.runTimeout(fn, 1); },
  runJob(gen) { const step = () => { for (let i = 0; i < 200; i++) if (gen.next().done) return; system.runTimeout(step, 1); }; system.runTimeout(step, 1); return ++number; },
  clearRun(id) { timers.delete(id); }, clearJob() {}, waitTicks: n => new Promise(done => system.runTimeout(done, n)), afterEvents: dummy("system.afterEvents"), beforeEvents: dummy("system.beforeEvents"), sendScriptEvent() {}, serverSystemInfo: { memoryTier: 4 },
};
// ------------------------------------------------------------------------------------------------ Ereignisse
let locked = 0;
const signal = () => { const subs = []; return { subs, subscribe: fn => (subs.push(fn), fn), unsubscribe: fn => { const i = subs.indexOf(fn); if (i >= 0) subs.splice(i, 1); }, fire: e => subs.forEach(fn => fn(e)) }; };
const events = side => { const made = {}; return new Proxy({}, { get: (_, k) => made[k] ??= signal() }); };
const after = events(), before = events(), later = [];
const free = what => { if (locked) throw new Error(`Hier darf nichts geändert werden (vor dem Schaden): ${what}`); };
// ------------------------------------------------------------------------------------------------ Wesen
class Bag {
  constructor(size) { this.size = size; this.slots = Array(size).fill(undefined); } get emptySlotsCount() { return this.slots.filter(x => !x).length; }
  getItem(i) { return this.slots[i]?.clone(); } setItem(i, stack) { free("Rucksack"); this.slots[i] = stack?.clone(); }
  addItem(stack) { free("Rucksack"); let left = stack.amount; for (const x of this.slots) if (x?.typeId === stack.typeId && x.amount < 64) { const n = Math.min(left, 64 - x.amount); x.amount += n; left -= n; } for (let i = 0; i < this.size && left > 0; i++) if (!this.slots[i]) { const x = stack.clone(); x.amount = Math.min(64, left); this.slots[i] = x; left -= x.amount; } if (left <= 0) return undefined; const rest = stack.clone(); rest.amount = left; return rest; }
  getSlot(i) { const bag = this; return { hasItem: () => !!bag.slots[i], getItem: () => bag.getItem(i), setItem: s => bag.setItem(i, s), get typeId() { return bag.slots[i]?.typeId; }, get amount() { return bag.slots[i]?.amount ?? 0; } }; }
  contains(s) { return this.slots.some(x => x?.typeId === s.typeId); } clearAll() { this.slots.fill(undefined); }
}
const minds = {};
const mindOf = id => { if (!(id in minds)) { const f = path.join(pack, "bp/entities", `${id.split(":")[1]}.json`); minds[id] = fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, "utf8"))["minecraft:entity"] : undefined; } return minds[id]; };
const all = new Map(); let next = 1;
class Being {
  constructor(typeId, at, dimension) {
    const mind = mindOf(typeId), parts = mind?.components ?? {}, box = parts["minecraft:collision_box"] ?? { width: 0.6, height: 1.8 }, life = parts["minecraft:health"]?.max ?? 20;
    Object.assign(this, { typeId, id: String(-4294967296 + next++), location: { ...sane(at, "spawnEntity") }, v: { x: 0, y: 0, z: 0 }, dimension, isValid: true, mind, box, props: {}, dynamic: {}, rot: { x: 0, y: 0 }, tags: new Set(), effects: new Map(), nameTag: "", isSneaking: false, gravity: parts["minecraft:physics"]?.has_gravity !== false });
    this.life = { currentValue: life, effectiveMax: life, setCurrentValue: n => { free("Leben"); if (!Number.isFinite(n)) throw new TypeError("Leben NaN"); this.life.currentValue = Math.min(this.life.effectiveMax, n); if (n <= 0) this.die({ cause: "none" }); }, resetToMaxValue: () => (this.life.currentValue = this.life.effectiveMax) };
    for (const [k, p] of Object.entries(mind?.description.properties ?? {})) this.props[k] = typeof p.default === "string" ? 0 : p.default;
    all.set(this.id, this);
  }
  need(what) { if (!this.isValid) throw new Error(`Wesen fort: ${what}`); }
  get isOnGround() { return this.location.y <= 120.001; } get isInWater() { return false; } get isSprinting() { return false; } get isGliding() { return false; } get target() { return undefined; }
  getComponent(name) {
    name = name.replace("minecraft:", "");
    if (name === "health") return this.life;
    if (name === "type_family") { const family = this.typeId === "minecraft:player" ? ["player"] : this.mind?.components["minecraft:type_family"]?.family ?? []; return { getTypeFamilies: () => family, hasTypeFamily: f => family.includes(f) }; }
    if (name === "equippable") return { getEquipment: slot => this.gear?.[slot], setEquipment: (slot, item) => ((this.gear ??= {})[slot] = item), getEquipmentSlot: () => ({ hasItem: () => false }) };
    if (name === "projectile" && (this.mind?.components["minecraft:projectile"] || this.typeId === "minecraft:arrow")) return this.shot ??= { owner: undefined, shoot: v => (free("Schuss"), (this.v = { ...sane(v, "shoot") })) };
    if (name === "riding") return this.under?.isValid ? { entityRidingOn: this.under } : undefined;
    if (name === "rideable") return this.mind?.components["minecraft:rideable"] || Object.values(this.mind?.component_groups ?? {}).some(g => g["minecraft:rideable"]) ? { getRiders: () => (this.on ??= []).filter(e => e.isValid), addRider: e => (free("addRider"), (this.on ??= []).push(e), (e.under = this), true), ejectRider: e => (this.on = (this.on ?? []).filter(x => x !== e), (e.under = undefined)), ejectRiders: () => ((this.on ?? []).forEach(e => (e.under = undefined)), (this.on = [])) } : undefined;
    if (name === "inventory") return { container: this.bag ??= new Bag(this.typeId === "minecraft:player" ? 36 : 27) };
    if (name === "item") return this.stack && { itemStack: this.stack };
    if (name === "movement") return { currentValue: 0.3, setCurrentValue() {} };
    return undefined;
  }
  hasComponent(name) { return !!this.getComponent(name); }
  getAABB() { const { width: w, height: h } = this.box, { x, y, z } = this.location; return { center: { x, y: y + h / 2, z }, extent: { x: w / 2, y: h / 2, z: w / 2 } }; }
  getHeadLocation() { return { ...this.location, y: this.location.y + this.box.height * 0.85 }; }
  getVelocity() { return { ...this.v }; }
  clearVelocity() { free("clearVelocity"); this.need("clearVelocity"); this.v = { x: 0, y: 0, z: 0 }; }
  applyImpulse(v) { free("applyImpulse"); this.need("applyImpulse"); sane(v, "applyImpulse"); for (const k of ["x", "y", "z"]) this.v[k] += v[k]; }
  applyKnockback(h, y) { free("applyKnockback"); this.v = { x: h.x * 0.4, y, z: h.z * 0.4 }; }
  teleport(at, { rotation, dimension } = {}) { free("teleport"); this.need("teleport"); this.location = { x: at.x, y: at.y, z: at.z }; sane(this.location, "teleport"); if (rotation) this.rot = { ...rotation }; if (dimension) this.dimension = dimension; this.v = { x: 0, y: 0, z: 0 }; }
  getRotation() { return { ...this.rot }; }
  setRotation(r) { free("setRotation"); if (!Number.isFinite(r.x) || !Number.isFinite(r.y)) throw new TypeError(`setRotation: ${JSON.stringify(r)}`); this.rot = { ...r }; }
  getViewDirection() { const a = this.rot.y * Math.PI / 180, p = this.rot.x * Math.PI / 180; return { x: -Math.sin(a) * Math.cos(p), y: -Math.sin(p), z: Math.cos(a) * Math.cos(p) }; }
  getProperty(k) { this.need("getProperty"); return this.props[k]; }
  setProperty(k, value) {
    free("setProperty"); this.need("setProperty");
    const p = this.mind?.description.properties?.[k];
    if (!p) throw new Error(`Eigenschaft ${k} gibt es an ${this.typeId} nicht`);
    if (p.type === "int" || p.type === "float") { if (typeof value !== "number" || !Number.isFinite(value) || p.type === "int" && !Number.isInteger(value)) throw new TypeError(`${k} = ${value}`); if (value < p.range[0] || value > p.range[1]) throw new RangeError(`${k} = ${value} liegt nicht in ${p.range}`); }
    this.props[k] = value;
  }
  triggerEvent(name) { free("triggerEvent"); const e = this.mind?.events?.[name]; if (this.mind && !e) throw new Error(`Ereignis ${name} gibt es an ${this.typeId} nicht`);
    for (const g of e?.add?.component_groups ?? []) { const parts = this.mind.component_groups?.[g]; if (!parts) throw new Error(`Gruppe ${g} fehlt`); if (parts["minecraft:physics"]) this.gravity = parts["minecraft:physics"].has_gravity !== false; } }
  getDynamicProperty(k) { return this.dynamic[k]; } setDynamicProperty(k, v) { free("setDynamicProperty"); if (v === undefined) delete this.dynamic[k]; else this.dynamic[k] = v; } getDynamicPropertyIds() { return Object.keys(this.dynamic); }
  addTag(t) { this.tags.add(t); } hasTag(t) { return this.tags.has(t); } removeTag(t) { this.tags.delete(t); } getTags() { return [...this.tags]; }
  addEffect(id, ticks, o = {}) { free("addEffect"); this.effects.set(id.replace("minecraft:", ""), { typeId: id, amplifier: o.amplifier ?? 0, duration: ticks }); } getEffect(id) { return this.effects.get(id.replace("minecraft:", "")); } getEffects() { return [...this.effects.values()]; } removeEffect(id) { this.effects.delete(id.replace("minecraft:", "")); }
  runCommand() { free("runCommand"); return { successCount: 1 }; } playAnimation() {} setOnFire() { free("setOnFire"); } extinguishFire() {} matches() { return true; } addItem() {} addExperience(n) { this.xp = (this.xp ?? 0) + n; } getItemCooldown() { return 0; } startItemCooldown() {} kill() { this.applyDamage(1e9, { cause: "selfDestruct" }); return true; }
  remove() { free("remove"); if (!this.isValid) return; this.isValid = false; all.delete(this.id); later.push(() => after.entityRemove.fire({ removedEntityId: this.id, typeId: this.typeId })); }
  die(damageSource) { if (this.dead) return; this.dead = true; this.life.currentValue = 0; later.push(() => after.entityDie.fire({ deadEntity: this, damageSource })); system.runTimeout(() => this.isValid && this.typeId !== "minecraft:player" && this.remove(), 20); }
  applyDamage(amount, { cause = "none", damagingEntity, damagingProjectile } = {}) {
    free("applyDamage"); this.need("applyDamage");
    if (!Number.isFinite(amount)) throw new TypeError(`applyDamage(${amount})`);
    if (this.dead || this.life.currentValue <= 0) return false;
    if (this.typeId === "minecraft:player" && this.mode === "Creative") return false;
    const damageSource = { cause, damagingEntity, damagingProjectile }, event = { hurtEntity: this, damage: amount, damageSource, cancel: false };
    this.life.currentValue -= amount;                                       // (wie im Spiel: Vor dem Ereignis ist der Schaden schon abgezogen)
    locked++; try { before.entityHurt.fire(event); } finally { locked--; }
    this.life.currentValue += amount;
    if (event.cancel) return false;
    this.life.currentValue -= event.damage;
    const damage = event.damage;
    later.push(() => after.entityHurt.fire({ hurtEntity: this, damage, damageSource }));
    if (this.life.currentValue <= 0) this.die(damageSource);
    return true;
  }
  getGameMode() { return this.mode ?? "Survival"; } setGameMode(m) { this.mode = m; } sendMessage(m) { (this.told ??= []).push(m); } playSound() { return dummy("klang"); } spawnParticle() {}
  get onScreenDisplay() { return this.screen ??= { setTitle() {}, setActionBar() {}, updateSubtitle() {}, isValid: true }; } get camera() { return dummy("kamera"); } get inputInfo() { return { getMovementVector: () => ({ x: 0, y: 0 }), getButtonState: () => "Released", lastInputModeUsed: "KeyboardAndMouse" }; } get clientSystemInfo() { return { platformType: "Desktop", locale: "de_DE" }; }
}
// ------------------------------------------------------------------------------------------------ Welt
const FLOOR = 120, walls = new Map(), cell = (x, y, z) => `${x},${y},${z}`;
const KNOWN = new Map(), META = "/home/claude/mojang/bedrock-samples/metadata/vanilladata_modules/mojang-blocks.json";
if (fs.existsSync(META)) { const { data_items, block_properties } = JSON.parse(fs.readFileSync(META, "utf8")), values = Object.fromEntries(block_properties.map(p => [p.name, p.values.map(v => v.value)])); for (const b of data_items) KNOWN.set(b.name, Object.fromEntries(b.properties.map(p => [p.name, values[p.name]]))); }
for (const f of fs.existsSync(path.join(pack, "bp/blocks")) ? fs.readdirSync(path.join(pack, "bp/blocks")) : []) { const { description: d } = JSON.parse(fs.readFileSync(path.join(pack, "bp/blocks", f), "utf8"))["minecraft:block"], states = {}; for (const [k, v] of Object.entries(d.states ?? {})) states[k] = Array.isArray(v) ? v : Array.from({ length: v.values.max - v.values.min + 1 }, (_, i) => i + v.values.min);
  for (const [k, v] of Object.entries(d.traits ?? {})) for (const one of v.enabled_states ?? []) states[one] = /direction|facing/.test(one) ? ["north", "south", "east", "west", "up", "down"] : undefined; if (d.traits?.["minecraft:multi_block"]) states["minecraft:multi_block_part"] = [0, 1, 2, 3]; KNOWN.set(d.identifier, states); }
/** Ein Block mit seinen Zuständen – geprüft wie im Spiel: Was es nicht gibt, wirft. */
class Permutation {
  constructor(id, states = {}) { this.id = id.includes(":") ? id : `minecraft:${id}`; const own = KNOWN.get(this.id); if (KNOWN.size && !own) throw new Error(`Block ${this.id} gibt es nicht`);
    for (const [k, v] of Object.entries(states)) { if (own && !(k in own)) throw new Error(`Block ${this.id}: Zustand ${k} gibt es nicht (${Object.keys(own)})`); if (own?.[k] && !own[k].includes(v)) throw new Error(`Block ${this.id}: ${k} = ${v} gibt es nicht (${own[k]})`); }
    this.states = { ...Object.fromEntries(Object.entries(own ?? {}).map(([k, v]) => [k, v?.[0]])), ...states }; }
  static resolve(id, states) { return new Permutation(id, states); }
  get type() { return { id: this.id }; } getState(k) { return this.states[k]; } getAllStates() { return { ...this.states }; } withState(k, v) { return new Permutation(this.id, { ...this.states, [k]: v }); } matches(id, states = {}) { return this.id === id && Object.entries(states).every(([k, v]) => this.states[k] === v); }
}
const STONE = new Permutation("minecraft:stone"), AIR = new Permutation("minecraft:air"), GRASS = new Permutation("minecraft:grass_block"), chests = new Map();
const block = (x, y, z, dimension) => ({ x, y, z, location: { x, y, z }, dimension, isValid: true, isLiquid: false, isWaterlogged: false, get permutation() { return walls.get(cell(x, y, z)) ?? (y < FLOOR - 1 ? STONE : y < FLOOR ? GRASS : AIR); }, get typeId() { return this.permutation.id; }, get type() { return this.permutation.type; }, get isAir() { return this.typeId === "minecraft:air"; },
  setPermutation(p) { free("setPermutation"); if (!(p instanceof Permutation)) throw new TypeError("setPermutation"); walls.set(cell(x, y, z), p); chests.delete(cell(x, y, z)); }, setType(id) { this.setPermutation(new Permutation(id)); }, center: () => ({ x: x + 0.5, y: y + 0.5, z: z + 0.5 }), bottomCenter: () => ({ x: x + 0.5, y, z: z + 0.5 }),
  getComponent(name) { if (!/inventory$/.test(name) || !/chest$|barrel$/.test(this.typeId)) return undefined; const k = cell(x, y, z); if (!chests.has(k)) chests.set(k, new Bag(27)); return { container: chests.get(k) }; }, getItemStack: () => new ItemStack(walls.get(cell(x, y, z))?.id ?? "minecraft:stone"), below: (n = 1) => block(x, y - n, z, dimension), above: (n = 1) => block(x, y + n, z, dimension),
  offset: d => block(x + d.x, y + d.y, z + d.z, dimension), north: (n = 1) => block(x, y, z - n, dimension), south: (n = 1) => block(x, y, z + n, dimension), east: (n = 1) => block(x + n, y, z, dimension), west: (n = 1) => block(x - n, y, z, dimension) });
class Dimension {
  constructor(id) { this.id = id; this.heightRange = { min: -64, max: 320 }; this.sounds = []; }
  getBlock(p) { sane(p, "getBlock"); return block(Math.floor(p.x), Math.floor(p.y), Math.floor(p.z), this); }
  getBlockFromRay(from, dir, { maxDistance = 64 } = {}) {
    sane(from, "getBlockFromRay"); sane(dir, "getBlockFromRay (Richtung)");
    let last;
    for (let d = 0; d <= maxDistance; d += 0.05) { const p = { x: from.x + dir.x * d, y: from.y + dir.y * d, z: from.z + dir.z * d }, b = this.getBlock(p); if (!b.isAir) { const q = last ?? p; const face = last && Math.floor(q.y) !== b.y ? (dir.y < 0 ? "Up" : "Down") : Math.floor(q.x) !== b.x ? (dir.x < 0 ? "East" : "West") : dir.z < 0 ? "South" : "North"; const f = { x: p.x - b.x, y: p.y - b.y, z: p.z - b.z }; if (face === "Up") f.y = 0; return { block: b, face, faceLocation: f }; } last = p; }
    return undefined;
  }
  getBlockBelow(p) { return this.getBlock({ ...p, y: Math.min(p.y, FLOOR) - 1 }); } getTopmostBlock({ x, z }, from = FLOOR + 60) { let y = Math.min(from, FLOOR + 60); while (y > FLOOR - 1 && this.getBlock({ x, y, z }).isAir) y--; return this.getBlock({ x, y, z }); } isChunkLoaded() { return true; } getSkyLightLevel() { return 15; } getLightLevel() { return 15; }
  setBlockType(p, id) { this.getBlock(p).setType(id); } setBlockPermutation(p, permutation) { this.getBlock(p).setPermutation(permutation); }
  getEntities({ location, maxDistance = Infinity, minDistance = 0, type, families, excludeTypes = [], excludeFamilies = [] } = {}) {
    if (location) sane(location, "getEntities");
    return [...all.values()].filter(e => e.dimension === this && e.isValid && !(e.dead && e.typeId === "minecraft:player") && (!type || e.typeId === type || `minecraft:${type}` === e.typeId) && !excludeTypes.includes(e.typeId) && !(location && (d => d > maxDistance || d < minDistance)(Math.hypot(e.location.x - location.x, e.location.y - location.y, e.location.z - location.z))) && (families ?? []).every(f => e.getComponent("type_family").hasTypeFamily(f)) && !excludeFamilies.some(f => e.getComponent("type_family").hasTypeFamily(f)));
  }
  getPlayers(q) { return this.getEntities({ ...q, type: "minecraft:player" }); }
  spawnEntity(id, at, o = {}) { free("spawnEntity"); const full = String(id).split("<")[0]; if (full.startsWith("kingdomsatwar:") && !mindOf(full)) throw new Error(`Wesen ${full} gibt es nicht`); const e = new Being(full, at, this); if (typeof o.initialRotation === "number") e.rot.y = o.initialRotation; later.push(() => after.entitySpawn.fire({ entity: e, cause: "Spawned" })); return e; }
  spawnItem(stack, at) { free("spawnItem"); return Object.assign(new Being("minecraft:item", at, this), { stack }); }
  spawnParticle(id, at) { free(`spawnParticle ${id}`); sane(at, `Teilchen ${id}`); if (typeof id !== "string") throw new TypeError(`Teilchen ${id}`); }
  playSound(id, at, o) { free("playSound"); sane(at, `Klang ${id}`); if (typeof id !== "string" || !id) throw new TypeError(`Klang ${id}`); this.sounds.push(id); } runCommand(text) { free("runCommand"); const loot = /^loot insert (\S+) (\S+) (\S+) loot "(.*)"$/.exec(text); if (!loot) return { successCount: 0 };
    const bag = this.getBlock({ x: +loot[1], y: +loot[2], z: +loot[3] }).getComponent("inventory")?.container; if (!bag) throw new Error(`Keine Truhe: ${text}`); if (!fs.existsSync(path.join(pack, "bp/loot_tables", `${loot[4]}.json`))) throw new Error(`Beutetabelle ${loot[4]} gibt es nicht`); bag.addItem(new ItemStack("minecraft:bread", 3)); return { successCount: 1 }; } getWeather() { return "Clear"; } getBiome() { return { id: "minecraft:plains" }; }
}
const dimensions = new Map(["minecraft:overworld", "minecraft:nether", "minecraft:the_end"].map(id => [id, new Dimension(id)])), saved = {};
const world = new Proxy({
  afterEvents: after, beforeEvents: before, getDimension: id => dimensions.get(id.includes(":") ? id : `minecraft:${id}`) ?? (dimensions.set(id, new Dimension(id)), dimensions.get(id)), getPlayers: () => [...all.values()].filter(e => e.typeId === "minecraft:player"), getAllPlayers: () => [...all.values()].filter(e => e.typeId === "minecraft:player"),
  tickingAreaManager: { chunkCount: 0, maxChunkCount: 300, hasCapacity: () => true, hasTickingArea: () => false, createTickingArea: async () => {}, removeTickingArea() {}, getAllTickingAreas: () => [] },
  getEntity: id => { const e = all.get(id); return e?.isValid ? e : undefined; }, getDynamicProperty: k => saved[k], setDynamicProperty: (k, v) => { if (v === undefined) delete saved[k]; else saved[k] = v; }, getDynamicPropertyIds: () => Object.keys(saved), getDynamicPropertyTotalByteCount: () => 0, getAbsoluteTime: () => system.currentTick + sun.off, setAbsoluteTime: t => void (sun.off = t - system.currentTick), setTimeOfDay: t => { const day = Math.floor((system.currentTick + sun.off) / 24000); sun.off = day * 24000 + t - system.currentTick; if (system.currentTick + sun.off < 0) sun.off += 24000; }, getTimeOfDay: () => ((system.currentTick + sun.off) % 24000 + 24000) % 24000, getDay: () => 1, getDifficulty: () => "Hard", seed: "7", isHardcore: false, sendMessage() {}, scoreboard: dummy("scoreboard"), gameRules: {}, structureManager: dummy("structureManager"), getLootTableManager: () => dummy("loot"), getMoonPhase: () => 0,
}, { get: (o, k) => (k in o ? o[k] : dummy(`world.${String(k)}`)) });

function physics() {
  for (const e of all.values()) {
    if (e.under?.isValid) {
      e.location = { x: e.under.location.x, y: e.under.location.y + 1.2, z: e.under.location.z };
      e.v = { x: 0, y: 0, z: 0 };
      continue;
    }
    const v = e.v, ground = e.location.y <= FLOOR + 0.001 && v.y <= 0;
    e.location = { x: e.location.x + v.x, y: Math.max(e.gravity || e.location.y >= FLOOR ? FLOOR : -99, e.location.y + v.y), z: e.location.z + v.z };
    if (e.typeId === "minecraft:arrow" && e.location.y <= FLOOR) { v.x = v.z = v.y = 0; continue; }
    const drag = ground ? 0.546 : 0.91; v.x *= drag; v.z *= drag; v.y = e.gravity ? (e.location.y <= FLOOR ? 0 : (v.y - 0.08) * 0.98) : v.y * 0.98;
    for (const [id, x] of e.effects) if (--x.duration <= 0) e.effects.delete(id);
  }
}
async function tick(n = 1) {
  for (let i = 0; i < n; i++) {
    system.currentTick++;
    for (const [id, t] of [...timers]) if (t.at <= system.currentTick && timers.has(id)) { if (t.every) t.at = system.currentTick + t.every; else timers.delete(id); try { t.fn(); } catch (error) { note(error); } }
    while (later.length) { const fn = later.shift(); try { fn(); } catch (error) { note(error); } }
    physics();
    await null;
  }
}
const errors = new Map();
const note = text => { const line = String(text?.stack ?? text); errors.set(line, (errors.get(line) ?? 0) + 1); };
const loud = console.error; console.error = (...a) => note(a.join(" "));
const enums = { Difficulty: { Peaceful: "Peaceful", Easy: "Easy", Normal: "Normal", Hard: "Hard" }, GameMode: { Survival: "Survival", Creative: "Creative", Spectator: "Spectator", Adventure: "Adventure" }, EntityDamageCause: new Proxy({}, { get: (_, k) => k }), EquipmentSlot: new Proxy({}, { get: (_, k) => k }) };
class ItemStack { constructor(typeId, amount = 1) { this.typeId = typeId; this.amount = amount; } getComponent(name) { return /durability/.test(name) ? (this.wear ??= { maxDurability: 500, damage: 0 }) : /enchantable/.test(name) ? { getEnchantment: () => undefined, getEnchantments: () => [], addEnchantment() {}, addEnchantments() {} } : /book/.test(name) && /book$/.test(this.typeId) ? (this.pages ??= { setContents(pages) { if (!Array.isArray(pages) || pages.length > 50) throw new TypeError("Buch"); this.contents = pages; }, signBook(title, author) { if (typeof title !== "string" || title.length > 16) throw new RangeError(`Titel ${title}`); this.title = title; this.author = author; } }) : undefined; } hasComponent() { return false; } getDynamicProperty() {} setDynamicProperty() {} getLore() { return []; } setLore() {} clone() { return new ItemStack(this.typeId, this.amount); } }
class MolangVariableMap { setFloat(k, v) { if (!Number.isFinite(v)) throw new TypeError(`Teilchen ${k} = ${v}`); } setVector3(k, v) { sane(v, k); } setColorRGB() {} setColorRGBA() {} setSpeedAndDirection() {} }
globalThis.__game = { system, world, ...enums, ItemStack, MolangVariableMap, BlockPermutation: Permutation }; globalThis.__dummy = dummy;
fs.mkdirSync("/tmp/vs/laden", { recursive: true });
fs.writeFileSync("/tmp/vs/laden/spiel_names.json", JSON.stringify(Object.fromEntries(Object.entries(names).map(([k, v]) => [k, [...v]]))));
const hook = `import fs from "node:fs";const N=JSON.parse(fs.readFileSync("/tmp/vs/laden/spiel_names.json"));
export async function resolve(s,c,n){return s.startsWith("@minecraft/")?{url:"mc:"+s,shortCircuit:true}:n(s,c)}
export async function load(u,c,n){if(u.startsWith("mc:")){const k=u.slice(3);return{format:"module",shortCircuit:true,source:(N[k]??[]).map(x=>"export const "+x+"=globalThis.__game["+JSON.stringify(x)+"]??globalThis.__dummy("+JSON.stringify(x)+");").join("\\n")+"\\nexport default {};"}}
 if(u.endsWith(".js"))return{format:"module",shortCircuit:true,source:fs.readFileSync(new URL(u),"utf8")};return n(u,c)}`;
register("data:text/javascript," + encodeURIComponent(hook));
process.on("unhandledRejection", note);
const dimension = world.getDimension("overworld");
const player = (at, name = "Probe") => { const p = new Being("minecraft:player", at, dimension); p.name = name; p.life.effectiveMax = p.life.currentValue = 20; later.push(() => after.playerSpawn.fire({ player: p, initialSpawn: true })); return p; };
const probe = (await import(pathToFileURL(path.resolve(process.argv[3])).href)).default;
try { await probe({ tick, dimension, player, spawn: (id, at) => dimension.spawnEntity(id, at), load: file => import(pathToFileURL(path.join(root, file)).href), system, world, errors, all, wall: (x, y, z, id = "minecraft:stone") => walls.set(cell(x, y, z), new Permutation(id)), blocks: walls, args: process.argv.slice(4), loaded: () => after.worldLoad.fire({}) }); } catch (error) { note(error); }
const shown = [...errors].sort((a, b) => b[1] - a[1]).slice(0, Number(process.env.MOST ?? 14));
for (const [text, n] of shown) console.log(`FEHLER ×${n}: ${text.split("\n").slice(0, Number(process.env.TIEF ?? 6)).join("\n   ").replaceAll(`file://${root}/`, "").slice(0, 900)}`);
process.exit(errors.size ? 1 : 0);
