"""Der Kampf der Herrscher und Truppen: übersetzt ihre Klassen aus der Java-Mod (javaleben.py), damit in Bedrock dieselben Regeln gelten – jede Attacke, jede Zahl, jede
Entscheidung. Ändert sich drüben etwas, gilt es nach dem nächsten Bau auch hier.

Von Hand geschrieben ist nur, worauf sie stehen: bp/scripts/war/reich/ (Wesen, Welt, Weg, Klang, Teilchen mit den Namen von Java) und was in Bedrock anders gehen muss
(Leiste, Urteil, Speichern). Die Tabelle `API` sagt dem Übersetzer, was es dort gibt."""
import json
import re

from . import bounty, chainleash
from .common import BEDROCK
from .reichskleider import save
from .javaleben import Leben

STEP = 59

J = "entity/realm/"
#: Klassen, die übersetzt werden (die Datei heißt wie die Klasse)
RULERS = ["ruler/RulerAttack", "ruler/RulerLook", "ruler/RealmLordEntity", "ruler/RulerOrders", "ruler/RulerArts", "ruler/LordArts", "ruler/RulerAttacks", "ruler/WarRavenEntity", "ruler/ThrownScytheEntity"]
TROOPS = ["troop/TroopOrder", "troop/TroopStyle", "troop/TroopAct", "troop/TroopArts", "troop/Engagement", "troop/TroopFighter", "troop/TroopWays", "troop/TroopCommand"]

API = """
class Object
  equals : boolean
  toString : String
class Vec3
  .x .y .z : double
  .ZERO : Vec3
  add subtract scale multiply normalize yRot lerp cross reverse with : Vec3
  dot length lengthSqr distanceTo distanceToSqr horizontalDistance horizontalDistanceSqr : double
  atCenterOf atBottomCenterOf : Vec3
class BlockPos
  getX getY getZ : int
  above below offset immutable mutable containing relative north south east west : BlockPos
  distSqr : double
  closerThan : boolean
  move : BlockPos
class MutableBlockPos < BlockPos
class AABB
  .minX .minY .minZ .maxX .maxY .maxZ : double
  inflate move expandTowards : AABB
  intersects contains : boolean
  getCenter : Vec3
  clip : Optional<Vec3>
class IntOpenHashSet
  add contains remove isEmpty : boolean
  clear : void
class RandomSource
  nextInt : int
  nextFloat : float
  nextDouble nextGaussian : double
  nextBoolean : boolean
class UUID
class Component
  withStyle append copy : Component
  translatable literal empty : Component
class ItemStack
  .EMPTY : ItemStack
  isEmpty is has : boolean
  getItem : Item
  get : BlocksAttacks
class Item
class BowItem < Item
class CrossbowItem < Item
class BlocksAttacks
  disable : void
class BlockState
  isAir isSolid is : boolean
  getCollisionShape : VoxelShape
  getBlock : Block
  getValue : Direction
class VoxelShape
  isEmpty : boolean
  max : double
class Block
  defaultBlockState : BlockState
  pick : Block
class StairBlock < Block
  .FACING : Property
class Property
class Direction
  .DOWN .UP .NORTH .SOUTH .EAST .WEST : Direction
  getStepX getStepY getStepZ : int
  toYRot : float
  getOpposite : Direction
class RemovalReason
  .KILLED .DISCARDED : RemovalReason
class Axis
  .X .Y .Z : Axis
class Rotation
  rotate : Direction
class SoundEvent
  value : SoundEvent
class SoundSource
  .HOSTILE .PLAYERS .NEUTRAL : SoundSource
class ParticleOptions
class BlockParticleOption < ParticleOptions
class MobEffectInstance
class MobEffect
class AttributeInstance
  getBaseValue getValue : double
  setBaseValue : void
class Attribute
class DamageSource
  getEntity getDirectEntity : Entity
  getSourcePosition : Vec3
  is : boolean
class DamageSources
  mobAttack playerAttack : DamageSource
class TagKey
class Class<T>
class Optional<T>
  orElse : T
  isPresent isEmpty : boolean
  get : T
  ifPresent(Consumer<T>) : void
class Iterator<T>
  hasNext : boolean
  next : T
  remove : void
class Entry<K, V>
  getKey : K
  getValue : V
class Supplier<T>
  get : T
class Holder<T>
  value : T

class EntityDataAccessor<T>
class SynchedEntityData
  defineId(_, EntityDataAccessor<Object>) : EntityDataAccessor<Object>
  get : A
  set : void
const EntityDataSerializers : Object
class ServerBossEvent
  setName setColor setProgress removeAllPlayers removePlayer addPlayer setVisible : void
class Entity
  .entityData : SynchedEntityData
  .xo .yo .zo : double
  .tickCount .id : int
  .random : RandomSource
  .horizontalCollision .needsSync .verticalCollision : boolean
  getX getY getZ getEyeY distanceToSqr distanceTo : double
  getYRot getXRot getBbWidth getBbHeight getEyeHeight : float
  setYRot setXRot setYBodyRot setYHeadRot setPos snapTo teleportTo push setDeltaMovement discard remove stopRiding igniteForSeconds igniteForTicks extinguishFire setNoGravity resetFallDistance setInvisible : void
  position getDeltaMovement getEyePosition getLookAngle getViewVector getForward : Vec3
  blockPosition : BlockPos
  getBoundingBox : AABB
  level : ServerLevel
  isAlive isRemoved isPassenger onGround isInWater isOnFire startRiding isInvisible isSilent isSpectator killedEntity : boolean
  getUUID : UUID
  getRandom : RandomSource
  getVehicle getFirstPassenger : Entity
  getSoundSource : SoundSource
  playSound tick setYBodyRot : void
  .noPhysics : boolean
  getId : int
  damageSources : DamageSources
  getBlockX getBlockY getBlockZ : int
class LivingEntity < Entity
  .deathTime .hurtTime .damageCooldownTime .xpReward : int
  getHealth getMaxHealth : float
  setHealth setLastHurtMob stopUsingItem setSprinting : void
  hurtServer addEffect isBlocking isUsingItem isDeadOrDying hasLineOfSight hasEffect removeAllEffects removeEffect doHurtTarget killedEntity : boolean
  heal knockback : void
  getSecondsToDisableBlocking : float
  getMainHandItem getItemBySlot getUseItem getItemBlockingWith : ItemStack
  getTicksUsingItem : int
  getAttribute : AttributeInstance
  getAttributeValue : double
  awardKillScore die dropAllDeathLoot : void
  canBeSeenAsEnemy : boolean
  getLastHurtByMob getLastHurtMob getKillCredit : LivingEntity
class ArmorStand < LivingEntity
class Player < LivingEntity
  isCreative isSpectator : boolean
  sendSystemMessage : void
class ServerPlayer < Player
class Mob < LivingEntity
  .navigation : PathNavigation
  .goalSelector .targetSelector : GoalSelector
  getTarget : LivingEntity
  setTarget setPersistenceRequired setAggressive setItemSlot finalizeSpawn : void
  getNavigation : PathNavigation
  getMoveControl : MoveControl
  getLookControl : LookControl
  getSensing : Sensing
  isLeashed : boolean
  setLeashedTo removeLeash dropLeash customServerAiStep : void
class Enemy
class OwnableEntity
  getOwnerReference : EntityReference
class EntityReference
  getUUID : UUID
class Projectile < Entity
  getOwner : Entity
  setOwner shoot : void
class AbstractArrow < Projectile
  .pickup : Pickup
  .yRotO .xRotO : float
  setBaseDamage : void
class Arrow < AbstractArrow
class Pickup
  .DISALLOWED : Pickup
class PathNavigation
  moveTo isDone isStuck : boolean
  stop setSpeedModifier : void
class MoveControl
  strafe setWantedPosition : void
class LookControl
  setLookAt : void
class Sensing
  hasLineOfSight : boolean
class GoalSelector
  addGoal : void

class Level < ServerLevel
class ServerLevel
  getGameTime : long
  getEntitiesOfClass(Class<C>, _, Predicate<C>) : List<C>
  players : List<ServerPlayer>
  getEntity : Entity
  getBlockState : BlockState
  sendParticles : int
  playSound : void
  canSeeSky addFreshEntity addFreshEntityWithPassengers noCollision containsAnyLiquid isClientSide : boolean
  getNearestPlayer(_, _, _, _, Predicate<Entity>) : Player
  getRandom : RandomSource
  getPlayerByUUID : Player
  getCurrentDifficultyAt : Object
  getDifficulty : Difficulty
  getFluidState : FluidState

static Mth
  clamp : num
  sin cos sqrt square abs wrapDegrees approachDegrees rotLerp rotateIfNecessary : float
  lerp atan2 : double
  floor ceil : int
  .DEG_TO_RAD .RAD_TO_DEG .TWO_PI .PI : float
static CommonHooks
  onLivingDeath : boolean

const SoundEvents : SoundEvent
const ModSounds : Supplier<SoundEvent>
const ParticleTypes : ParticleOptions
const MobEffects : MobEffect
const Blocks : Block
const Items : Item
const Attributes : Attribute
const DamageTypeTags : TagKey
const DamageTypes : TagKey
const DataComponents : Object
const EntitySpawnReason : Object
const InteractionHand : InteractionHand
const ChatFormatting : Object

class DyeColor
  .WHITE .ORANGE .MAGENTA .LIGHT_BLUE .YELLOW .LIME .PINK .GRAY .LIGHT_GRAY .CYAN .PURPLE .BLUE .BROWN .GREEN .RED .BLACK : DyeColor
  getName getSerializedName : String
class InteractionHand

class Realm
  id : String
  kind : Realm.Kind
  seat : Seat
  great femaleRuler has : boolean
  color ordinal : int
  field charge accent : DyeColor
  name fullName shortName ruler displayName : Component
  healthFactor aimFactor pauseFactor : double
  epithet : String
  barColor : Object
  byId : Realm
class Realm.Kind
  .BARONY .COUNTY .MARCH .PRINCIPALITY .DUCHY .KINGDOM : Realm.Kind
  id : String
class RulerHead
  .LAST : int
  realm : Realm
  reign : int
  great female : boolean
  look : RulerLook
  name : Component
  epithet key : String
  first : RulerHead
class RulerTimes
  of : Table
class Table
  get : Move
  has : boolean
  number : int
class Move
  name : String
  ticks stride step : float
  loop : boolean
  length : int
  at : float[]
class WarriorRole
  .FOOTMAN .ARCHER .CROSSBOWMAN .KNIGHT .CAPTAIN .LORD .PIKEMAN .GREATSWORD .HALBERDIER .BERSERKER .LONGBOWMAN .PAVISIER .FIREPOT .HEALER .DRUMMER .BANNERMAN .BATTLEMAGE .ASSASSIN .GUARD .DRAGONHUNTER .LANCER .HORSE_ARCHER .SCOUT .HOUND .CHARIOT : WarriorRole
  id : String
  values : WarriorRole[]
  attack health speed : double
  beast archer crossbow ranged support mounted patrols : boolean
class RealmWarriorEntity < Mob
  barColor : Object
  role : WarriorRole
  realm : Realm
  raid escortOf : UUID
  post castle : BlockPos
  setRealm setPost sound : void
  sidesWith isIntruder hasYielded holdsPost holdsGround : boolean
  customServerAiStep lordTick : void
  fighter : TroopFighter
  aboard mayReach hasPlanted shootsFire isLoaded isSneaking isAlert drives isSpying : boolean
  showAct setLoaded setSneaking setCharging plantPavise takePavise dismounted lightArrows : void
class RealmEnvoyEntity < Mob
class SoldierEntity < Mob
  getOwnerId : UUID
class DragonEntity < Mob
  isFlying : boolean
class GladiatorNetEntity < Projectile
  .SPEED : double
  loose : GladiatorNetEntity
  launch : void
static DefaultRandomPos
  getPosAway : Vec3
static SpellProjectile
  shoot : void
class SpellProjectile.Kind
  .FIREBOLT : SpellProjectile.Kind
class FluidState
  isEmpty : boolean
class Difficulty
  .PEACEFUL .EASY .NORMAL .HARD : Difficulty
class TroopTimes
  of : Table
static FirePotEntity
  toss : void
class RavenEntity < Mob
  setFlying flyTo : void
  isFlying : boolean
class ThrownWeaponEntity < AbstractArrow
class ThrowingWeaponItem.Kind
  .KNIFE .AXE .JAVELIN .BOLA : ThrowingWeaponItem.Kind
class SpellFxEntity < Entity
  create param end : SpellFxEntity
  onTick(Consumer<SpellFxEntity>) : SpellFxEntity
  onExpire(Consumer<SpellFxEntity>) : SpellFxEntity
  spawn : SpellFxEntity
  ringRadius : double
class SpellFxEntity.Kind
  .CIRCLE .QUAKE .FISSURE .RING .NOVA .CONE .BEAM .ARC .ECHO : SpellFxEntity.Kind
class RulerEntities
  .WAR_RAVEN : Supplier<EntityType<WarRavenEntity>>
  .THROWN_SCYTHE : Supplier<EntityType<ThrownScytheEntity>>
class EntityType<T>
  create : T
class RealmCastlePiece
  realm : Realm
  world : BlockPos
  plan : CastlePlan
  rotation : Rotation
class CastlePlan
  throne : BlockPos
static RealmWar
  castleAt : RealmCastlePiece
class ModEntities
  .REALM_WARRIORS : Map<WarriorRole, Supplier<WarriorType>>
class WarriorType
  create : RealmWarriorEntity
const Knights : Supplier<Item>
static Jail
  reseat : void
static Reign
  sabotage : float
static Dynasty
  victor : ServerPlayer
  slain beaten escaped ask : void
static BossBars
  near : boolean
  seen : void
static ModNetwork
  send : void
class ScreenShakePayload
"""


def sources(ctx, names) -> dict:
    root = ctx.main.parent / "java/io/github/sirschrolli/kingdomsatwar"
    return {name.split("/")[-1]: (root / f"{J}{name}.java").read_text(encoding="utf-8") for name in names}


#: Was von Hand geschrieben ist oder hier niemand braucht
SKIP = {
    "RealmLordEntity": {"createBodyControl", "defineSynchedData", "onSyncedDataUpdated", "FateGoal", "DATA_MOVE", "DATA_PHASE", "DATA_POISE", "DATA_REIGN", "DATA_FATE",
                        "addAdditionalSaveData", "readAdditionalSaveData", "interact", "getLeashOffset", "bar", "tickBar", "stopSeenByPlayer", "<init>", "travel", "moveTime", "dropLeash",
                        "canBeLeashed", "causeFallDamage"},
    "WarRavenEntity": {"createAttributes", "registerGoals", "mobInteract", "shouldBeSaved", "removeWhenFarAway"},
    "ThrownScytheEntity": {"defineSynchedData", "isPickable", "isPushable", "isAttackable", "shouldRenderAtSqrDistance", "addAdditionalSaveData", "readAdditionalSaveData"},
}
#: Woher die übersetzten Klassen ihre Umgebung haben (bp/scripts/war/reich/…)
PLACES = {
    "mc": "J Vec3 BlockPos AABB Direction Mth RandomSource Axis Component SoundSource MobEffectInstance BlockParticleOption ScreenShakePayload DamageTypeTags DamageTypes SynchedEntityData "
          "IntOpenHashSet Difficulty",
    "beings": "Entity LivingEntity Mob Player ServerPlayer SoldierEntity ArmorStand Enemy OwnableEntity Projectile AbstractArrow Arrow ItemStack BowItem CrossbowItem StairBlock SpellFxEntity "
              "SpellFxEntity_Kind ServerLevel ModNetwork Pickup RemovalReason",
    "realm": "Realm Realm_Kind DyeColor RulerHead RulerTimes TroopTimes",
    "ranks": "WarriorRole",
    "warrior": "RealmWarriorEntity RealmEnvoyEntity",
    "summon": "ModEntities RulerEntities RavenEntity ThrownWeaponEntity ThrowingWeaponItem_Kind Reign CommonHooks RealmWar GladiatorNetEntity SpellProjectile SpellProjectile_Kind DefaultRandomPos "
              "DragonEntity",
    "props": "FirePotEntity",
    "dynasty": "Dynasty Jail",
}


def constants(ctx, leben) -> str:
    """Klänge, Teilchen, Wirkungen, Blöcke: was die übersetzten Klassen davon nennen, mit den Namen von Java."""
    registry = (ctx.main.parent / "java/io/github/sirschrolli/kingdomsatwar/registry/ModSounds.java").read_text(encoding="utf-8")
    ours = dict(re.findall(r"SoundEvent> (\w+) = register\(\"([\w.]+)\"", registry))
    out = ['import { blockNamed } from "../beings.js";', "const sound = id => {", "  const own = { id };", "  own.value = () => own;", "  return own;", "};"]
    forms = {
        "SoundEvents": lambda n: f'sound("{n}")', "ParticleTypes": lambda n: f'{{ name: "{n.lower()}" }}', "MobEffects": lambda n: f'{{ id: "{n.lower()}" }}', "Blocks": lambda n: f'blockNamed("{n}")',
        "Items": lambda n: f'{{ id: "minecraft:{n.lower()}" }}', "Attributes": lambda n: f'{{ id: "{n}" }}', "Knights": lambda n: f'() => ({{ id: "kingdomsatwar:{n.lower()}" }})',
        "DataComponents": lambda n: f'{{ id: "{n}" }}', "EntitySpawnReason": lambda n: f'"{n}"',
    }
    by_hand = {name for names in PLACES.values() for name in names.split()}
    known = (BEDROCK / "bp/scripts/war/reich/mc.js").read_text(encoding="utf-8")
    for holder, names in sorted(leben.used.items()):
        if holder in by_hand:
            row = re.search(rf"^export const {holder} = \{{(.*)\}};$", known, re.M)
            if row and (missing := sorted(n for n in names if not re.search(rf"\b{n}:", row[1]))):
                raise ValueError(f"{holder} in mc.js fehlt: {missing}")
            continue
        if holder == "ModSounds":
            if missing := sorted(n for n in names if n not in ours):
                raise ValueError(f"Klänge unbekannt: {missing}")
            rows = [f'{n}: () => {n}$' for n in sorted(names)]
            out += [f'const {n}$ = sound("kingdomsatwar:{ours[n]}");' for n in sorted(names)]
        elif holder in forms:
            rows = [f"{n}: {forms[holder](n)}" for n in sorted(names)]
        else:
            raise ValueError(f"woher kommt {holder}? ({', '.join(sorted(names)[:5])})")
        out.append(f"export const {holder} = {{ {', '.join(rows)} }};")
    return "// Erzeugt von tools/kaw/reichskampf.py. Nicht von Hand ändern.\n" + "\n".join(out) + "\n"


def imports(body: str, places: dict, used) -> list:
    words = set(re.findall(r"(?<![.\w$])([A-Z]\w*)", body))
    lines = []
    for file, names in places.items():
        if wanted := [n for n in names.split() if n in words]:
            lines.append(f'import {{ {", ".join(wanted)} }} from "../{file}.js";')
    if wanted := sorted(n for n in used if n in words and not any(n in names.split() for names in places.values())):
        lines.append(f'import {{ {", ".join(wanted)} }} from "./names.js";')
    return lines


def fight(ctx) -> None:
    leben = Leben(sources(ctx, RULERS + TROOPS), API, skip=SKIP)
    for file, names in (("rulers", RULERS), ("troops", TROOPS)):
        body = leben.module([n.split("/")[-1] for n in names])
        head = f"// Erzeugt von tools/kaw/reichskampf.py aus der Java-Mod ({', '.join(n.split('/')[-1] for n in names)}). Nicht von Hand ändern.\n"
        ctx.write("bp", f"scripts/war/reich/generated/{file}.js", head + "\n".join(imports(body, PLACES, leben.used)) + "\n" + body + "\n")
    ctx.write("bp", "scripts/war/reich/generated/names.js", constants(ctx, leben))


def whole(low, high, default=0, sync=True) -> dict:
    return {"type": "int", "range": [low, high], "default": default, "client_sync": sync}


#: Schwebt (im Sprung, auf dem Thron) oder steht auf dem Boden: beings.js, setNoGravity
FLOATS = {"component_groups": {"kaw:luft": {"minecraft:physics": {"has_gravity": False}}, "kaw:boden": {"minecraft:physics": {}}},
          "events": {"kaw:luft": {"remove": {"component_groups": ["kaw:boden"]}, "add": {"component_groups": ["kaw:luft"]}},
                     "kaw:boden": {"remove": {"component_groups": ["kaw:luft"]}, "add": {"component_groups": ["kaw:boden"]}}}}


def lord(ctx) -> None:
    """Der Herrscher im Verhaltenspaket: Seine Eigenschaften liest das Ressourcenpaket (reiche.py), alles andere tut das Script."""
    file = ctx.bp / "entities/realm_lord.json"
    data = json.loads(file.read_text(encoding="utf-8"))
    own = data["minecraft:entity"]
    own["description"]["properties"] = {f"kingdomsatwar:{k}": v for k, v in {
        "gestalt": whole(0, 7), "zug": whole(0, 140), "bruch": whole(0, 1), "gang": whole(0, 3), "neck": whole(-75, 75), "gesicht": whole(0, 9), "haar": whole(0, 9), "bart": whole(0, 6),
        "helm": whole(0, 1), "rang": whole(0, 5), "satz": whole(0, 6), "wappen": whole(0, 19)}.items()}
    parts = own["components"]
    for name in ("minecraft:equipment", "minecraft:behavior.look_at_player", "minecraft:behavior.random_look_around", "minecraft:movement.basic", "minecraft:navigation.walk", "minecraft:jump.static"):
        parts.pop(name, None)
    parts |= {
        "minecraft:health": {"value": 3000, "max": 3000}, "minecraft:knockback_resistance": {"value": 0.95}, "minecraft:collision_box": {"width": 0.7, "height": 2.1},
        "minecraft:movement": {"value": 0.3},
        "minecraft:leashable": {"presets": [{"soft_distance": 3, "hard_distance": 5, "max_distance": 24}], "can_be_stolen": False}}
    # besiegt kniet er: Dann spricht man ihn an (reich/dynasty.js)
    own["component_groups"] = {**own.get("component_groups", {}), **FLOATS["component_groups"], "kaw:kniet": {"minecraft:interact": bounty.touchable("gui.kingdomsatwar.verdict.title")}}
    own["events"] = {**own.get("events", {}), **FLOATS["events"], "kaw:kniet": {"add": {"component_groups": ["kaw:kniet"]}}, "kaw:steht": {"remove": {"component_groups": ["kaw:kniet"]}}, "kaw:touch": {}}
    ctx.write("bp", "entities/realm_lord.json", data)
    chainleash.run(ctx, ["realm_lord"], "variable.look == 0 ? 1.2 : 1.08")


#: Bewegungen, zu denen es mehr zu sagen gibt: Kampfart -> Eigenschaften, die das Ressourcenpaket nur dort liest
MORE = {"xbow": ("geladen",), "knives": ("leise",), "rider": ("trab",), "riderbow": ("trab",)}


def forget(ctx) -> None:
    """Gestalt und Haltung der Krieger aus der Zeit vor 2.0 stehen noch in data/looks.js (entities.py nimmt sie aus der Aufzeichnung): Ihre Eigenschaften gibt es nicht mehr."""
    file = ctx.bp / "scripts/data/looks.js"

    def clean(line):
        kept = {name: value for name, value in json.loads(line[2]).items() if not name.startswith("realm_")}
        return f"export const {line[1]} = {json.dumps(kept, ensure_ascii=False, separators=(',', ':'))};"
    ctx.rewrite("bp", "scripts/data/looks.js", re.sub(r"^export const (LOOKS|POSES|CLIPS) = (\{.*\});$", clean, file.read_text(encoding="utf-8"), flags=re.M))


def troops(ctx) -> None:
    """Die Krieger aller Rollen: Zahlen aus der Java-Mod, Eigenschaften für das Ressourcenpaket (reiche.py). Wie sie kämpfen und gehen, tun die Scripts (reich/trooper.js)."""
    table = json.loads(re.search(r"export const ROLES = (\{.*?\});\n", (ctx.bp / "scripts/data/reiche.js").read_text(encoding="utf-8"), re.S)[1])
    base = json.loads((ctx.bp / "entities/realm_footman.json").read_text(encoding="utf-8"))
    for name in ("minecraft:equipment", "minecraft:behavior.look_at_player", "minecraft:behavior.random_look_around", "minecraft:movement.basic", "minecraft:navigation.walk", "minecraft:jump.static",
                 "minecraft:attack"):
        base["minecraft:entity"]["components"].pop(name, None)
    ranges = {"zug": (0, 140), "gang": (0, 3), "neck": (-75, 75), "wut": (0, 1), "wappen": (0, 19), "tracht": (0, 15), "kopf": (0, 629), "leute": (0, 11),
              "geladen": (0, 1), "gestellt": (0, 1), "leise": (0, 1), "trab": (0, 2), "lenkt": (0, 1)}
    described = lambda name, extra=(): {"identifier": f"kingdomsatwar:{name}", "is_spawnable": False, "is_summonable": True,  # noqa: E731
                                        "properties": {f"kingdomsatwar:{k}": whole(*ranges[k]) for k in [*list(ranges)[:8], *extra]}}
    # der Gesandte kämpft nicht: Er behält, was er konnte, und bekommt nur die neue Gestalt (reich/court.js)
    envoy = json.loads((ctx.bp / "entities/realm_envoy.json").read_text(encoding="utf-8"))
    envoy["minecraft:entity"]["description"] = {**envoy["minecraft:entity"]["description"], **described("realm_envoy")}
    for name in ("minecraft:equipment", "minecraft:behavior.look_at_player", "minecraft:behavior.random_look_around"):
        envoy["minecraft:entity"]["components"].pop(name, None)
    ctx.write("bp", "entities/realm_envoy.json", envoy)
    forget(ctx)
    beasts(ctx, table, base)
    eggs(ctx, table)
    for role, own in table.items():
        if "health" not in own or own["moves"] == "tier":
            continue
        name, data = f"realm_{role}", json.loads(json.dumps(base))
        entity, extra = data["minecraft:entity"], [*MORE.get(own["moves"], ())] + (["gestellt"] if role == "pavisier" else ["lenkt", "trab"] if role == "footman" else [])
        entity["description"] = described(name, extra)
        life = round(own["health"] * 2)
        entity["components"] |= {
            "minecraft:type_family": {"family": ["kaw", name, "kaw_realm", "mob"]}, "minecraft:health": {"value": life, "max": life}, "minecraft:movement": {"value": own["speed"]},
            "minecraft:knockback_resistance": {"value": own["stand"]}, "minecraft:loot": {"table": f"loot_tables/entities/{name}.json"},
            "minecraft:experience_reward": {"on_death": f"query.last_hit_by_player ? {int(own['xp'])} : 0"}}
        entity["component_groups"] = {**entity.get("component_groups", {}), **FLOATS["component_groups"]}
        entity["events"] = {**entity.get("events", {}), **FLOATS["events"]}
        ctx.write("bp", f"entities/{name}.json", data)
        ctx.text_from(f"entity.kingdomsatwar:{name}.name", f"entity.kingdomsatwar.{name}")


def eggs(ctx, table) -> None:
    """Ein Ei für jede Truppe im Kreativ-Inventar, mit dem Bild aus der Java-Mod (die alten von vor 2.0 standen in keinem Menü)."""
    for role in [*(r for r, own in table.items() if "health" in own), "lord"]:
        name = f"realm_{role}_spawn_egg"
        if not ctx.source(f"assets/kingdomsatwar/textures/item/{name}.png"):
            continue
        ctx.text_from(f"item.kingdomsatwar:{name}", f"item.kingdomsatwar.{name}")
        ctx.rewrite("bp", f"items/{name}.json", {"format_version": "1.26.70", "minecraft:item": {
            "description": {"identifier": f"kingdomsatwar:{name}", "menu_category": {"category": "nature", "group": "minecraft:itemGroup.name.mobEgg"}},
            "components": {"minecraft:display_name": {"value": f"item.kingdomsatwar:{name}"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(name, ctx.copy_texture(f"item/{name}", f"item/{name}"))}},
                           "minecraft:entity_placer": {"entity": f"kingdomsatwar:realm_{role}"}}}})


def beasts(ctx, table, base) -> None:
    """Der Kriegshund und der Streitwagen (reich/hound.js, reich/chariot.js; wie sie aussehen, schreibt reichstiere.py)."""
    seats = [{"position": [0.28, 0.96, -1.03], "min_rider_count": 0, "max_rider_count": 2}, {"position": [-0.28, 0.96, -1.36], "min_rider_count": 1, "max_rider_count": 2}]
    more = {"hound": ((0.85, 1.1), 6, {}), "chariot": ((2.5, 2.1), 2, {
        "minecraft:rideable": {"seat_count": 2, "family_types": ["kaw_realm"], "interact_text": "", "pull_in_entities": False, "seats": seats}, "minecraft:knockback_resistance": {"value": 1},
        "minecraft:variable_max_auto_step": {"base_value": 1.1, "controlled_value": 1.1, "jump_prevented_value": 1.1}, "minecraft:pushable_by_entity": None, "minecraft:pushable_by_block": None})}
    for role, (size, acts, extra) in more.items():
        own, name, data = table[role], f"realm_{role}", json.loads(json.dumps(base))
        entity, life = data["minecraft:entity"], round(own["health"] * 2)
        entity["description"] = {"identifier": f"kingdomsatwar:{name}", "is_spawnable": False, "is_summonable": True, "properties": {
            "kingdomsatwar:wappen": whole(0, 19), "kingdomsatwar:tracht": whole(0, 3), "kingdomsatwar:tat": whole(0, acts), "kingdomsatwar:wut": whole(0, 1)}}
        entity["components"] |= {
            "minecraft:type_family": {"family": ["kaw", name, "kaw_realm", "mob"]}, "minecraft:health": {"value": life, "max": life}, "minecraft:movement": {"value": own["speed"]},
            "minecraft:collision_box": {"width": size[0], "height": size[1]}, "minecraft:knockback_resistance": {"value": own["stand"]}, "minecraft:loot": {"table": f"loot_tables/entities/{name}.json"},
            "minecraft:experience_reward": {"on_death": f"query.last_hit_by_player ? {int(own['xp'])} : 0"}, **extra}
        entity["components"] = {key: value for key, value in entity["components"].items() if value is not None}
        ctx.write("bp", f"entities/{name}.json", data)
        ctx.text_from(f"entity.kingdomsatwar:{name}.name", f"entity.kingdomsatwar.{name}")


def prop(name, size, families=(), health=None, more=None, properties=None) -> dict:
    """Etwas, das nur Scripts bewegen: ohne Schwere, ohne Verstand, nie gespeichert."""
    return {"format_version": "1.26.50", "minecraft:entity": {
        "description": {"identifier": f"kingdomsatwar:{name}", "is_spawnable": False, "is_summonable": True, **({"properties": properties} if properties else {})},
        "components": {
            "minecraft:type_family": {"family": ["kaw", name, *families]}, "minecraft:collision_box": {"width": size[0], "height": size[1]}, "minecraft:physics": {"has_gravity": False},
            "minecraft:health": {"value": health or 1, "max": health or 1}, **({} if "minecraft:persistent" in (more or {}) else {"minecraft:transient": {}}),
            "minecraft:conditional_bandwidth_optimization": {}, **(more or {})}}}


#: Man kann es weder treffen noch verbrennen
UNTOUCHABLE = {"minecraft:damage_sensor": {"triggers": [{"cause": "all", "deals_damage": "no"}]}, "minecraft:fire_immune": {}}


def props(ctx) -> None:
    ctx.write("bp", "entities/war_raven.json", prop("war_raven", (0.5, 0.55), ("mob",), 4, {"minecraft:despawn": {"despawn_from_distance": {"min_distance": 64, "max_distance": 96}}}, {
        "kingdomsatwar:look": whole(0, 1), "kingdomsatwar:poses": whole(0, 3, 1)}))
    raven = json.loads((ctx.rp / "entity/raven.entity.json").read_text(encoding="utf-8"))
    look = raven["minecraft:client_entity"]["description"]
    look["identifier"] = "kingdomsatwar:war_raven"
    look.pop("spawn_egg", None)
    ctx.write("rp", "entity/war_raven.entity.json", raven)
    ctx.write("bp", "entities/thrown_scythe.json", prop("thrown_scythe", (0.4, 0.4), ("inanimate",), 1, UNTOUCHABLE))
    scythe(ctx)
    ctx.write("bp", "entities/pavise.json", prop("pavise", (0.9, 1.5), ("inanimate",), 36, {
        "minecraft:physics": {}, "minecraft:is_collidable": {}, "minecraft:knockback_resistance": {"value": 1}, "minecraft:persistent": {},
        "minecraft:damage_sensor": {"triggers": [{"cause": c, "deals_damage": "no"} for c in ("fall", "drowning", "suffocation", "freezing", "magic", "wither")]}}, {"kingdomsatwar:wappen": whole(0, 19)}))
    # (nach der Vorlage von Hand: Die erzeugte hat noch „remove_on_hit“, und dann ist der Topf schon fort, ehe das Spiel den Treffer meldet)
    pot = json.loads((BEDROCK / "bp/entities/monster_shot.json").read_text(encoding="utf-8"))
    pot["minecraft:entity"]["description"] = {"identifier": "kingdomsatwar:fire_pot", "is_spawnable": False, "is_summonable": True}
    flight = pot["minecraft:entity"]["components"]["minecraft:projectile"]
    flight["gravity"], flight["ignored_entities"] = 0.05, ["kingdomsatwar:fire_pot", *flight["ignored_entities"]]
    ctx.write("bp", "entities/fire_pot.json", pot)
    for name in ("war_raven", "thrown_scythe", "pavise", "fire_pot"):
        ctx.text_from(f"entity.kingdomsatwar:{name}.name", f"entity.kingdomsatwar.{name}")


def scythe(ctx) -> None:
    """Morwens geworfene Sense: dieselbe wie in ihrer Hand, flach gelegt, sie kreist um die Mitte ihres Schafts (ThrownScytheRenderer)."""
    model = json.loads((ctx.rp / "models/entity/reich_morwen.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    bones, scale = {b["name"]: b for b in model["bones"]}, 1.1
    below = lambda name: [name, *(x for b in bones.values() if b.get("parent") == name for x in below(b["name"]))]  # noqa: E731
    grip, middle = bones["weapon_r"]["pivot"], [0, 4.8 / scale, 0]
    move = [middle[0] - grip[0], middle[1] - 6.6 - grip[1], middle[2] + 5 - grip[2]]
    shifted = lambda at: [round(a + b, 4) for a, b in zip(at, move)]  # noqa: E731
    parts = [{"name": "kreist", "pivot": middle}, {"name": "liegt", "parent": "kreist", "pivot": middle, "rotation": [0, 0, 82]}]
    for name in below("weapon_r"):
        bone = {**bones[name], "pivot": shifted(bones[name]["pivot"])}
        bone["cubes"] = [{**c, "origin": shifted(c["origin"]), **({"pivot": shifted(c["pivot"])} if "pivot" in c else {})} for c in bone.get("cubes", [])]
        if name == "weapon_r":
            bone.pop("rotation", None)
            bone["parent"] = "liegt"
        parts.append(bone)
    size = {k: model["description"][k] for k in ("texture_width", "texture_height")}
    ctx.write("rp", "models/entity/thrown_scythe.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.kaw.thrown_scythe", **size, "visible_bounds_width": 4, "visible_bounds_height": 3, "visible_bounds_offset": [0, 0.5, 0]}, "bones": parts}]})
    ctx.write("rp", "animations/thrown_scythe.animation.json", {"format_version": "1.8.0", "animations": {"animation.kaw.thrown_scythe": {
        "loop": True, "bones": {"kreist": {"rotation": [0, "query.life_time * 1160", 0]}}}}})
    lord = json.loads((ctx.rp / "entity/realm_lord.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]
    glows = "Material.glow" in json.dumps(json.loads((ctx.rp / "render_controllers/reich.render_controllers.json").read_text(encoding="utf-8"))["render_controllers"]["controller.render.kaw.reich.morwen"])
    ctx.write("rp", "entity/thrown_scythe.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": "kingdomsatwar:thrown_scythe", "materials": {"default": lord["materials"]["glow" if glows else "default"]}, "textures": {"default": lord["textures"]["morwen_broken"]},
        "geometry": {"default": "geometry.kaw.thrown_scythe"}, "animations": {"kreist": "animation.kaw.thrown_scythe"}, "scripts": {"scale": str(scale), "animate": ["kreist"]},
        "render_controllers": ["controller.render.kaw.thrown_scythe"]}}})
    ctx.write("rp", "render_controllers/thrown_scythe.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {"controller.render.kaw.thrown_scythe": {
        "geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"]}}})


#: Wie die Herrscher in ihren Fenstern aussehen: Gestalt -> Eigenschaften (die vier großen; bei den kleineren irgendeiner ihrer Art)
RULERS_LOOKS = ("harald", "morwen", "kasimir", "ansgar", "knight", "brute", "fencer", "fox")
FACES = {"harald": {}, "morwen": {}, "kasimir": {}, "ansgar": {}, "knight": {"gesicht": 1, "haar": 0, "bart": 1, "rang": 2, "satz": 1, "wappen": 5}, "brute": {"gesicht": 1, "haar": 1, "bart": 2, "rang": 1, "satz": 3, "wappen": 8},
         "fencer": {"gesicht": 1, "haar": 3, "bart": 0, "rang": 3, "satz": 0, "wappen": 11}, "fox": {"gesicht": 0, "haar": 1, "bart": 1, "rang": 2, "satz": 2, "wappen": 14}}


def head_at(schau, device, model: dict):
    """Die Mitte seines Kopfes (acht Pixel im Würfel) und dessen Größe, in der Haltung von eben."""
    import numpy as np
    pose = device.pose()
    skull = {"origin": [-4, 24, -4], "size": [8, 8, 8], "uv": [0, 0]}
    bones = [{**bone, "cubes": [skull] if bone["name"] == "head" else []} for bone in model["bones"]]
    faces = schau.vorschau.quads({**model, "bones": bones}, {b["name"]: pose[b["name"].lower()] for b in bones if b["name"].lower() in pose})
    points = np.concatenate([q for q, _ in faces]) * device.size()
    return points.mean(0), np.linalg.norm(faces[0][0][1] - faces[0][0][0]) * np.max(device.size())


def portraits(ctx) -> None:
    """Zwei Bilder je Gestalt, gezeichnet wie auf dem Gerät: wie er kniet (Fenster des Urteils) und sein Gesicht (Kerkerbuch)."""
    import sys
    from pathlib import Path

    import numpy as np
    sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
    import wesen_schau as schau
    pack = schau.Pack(ctx.rp.parent)
    clips = json.loads(re.search(r"export const LORDS = (\{.*?\});\n", (ctx.bp / "scripts/data/reiche.js").read_text(encoding="utf-8"), re.S)[1])
    for number, (name, traits) in enumerate(FACES.items()):
        # (jeder von der Seite, von der man am meisten von seinem Gesicht sieht: Sie stützen sich auf ihre Waffen)
        kneels = shot(schau, pack, name, {"gestalt": number, "zug": clips[name]["clips"]["kniet"][0], **traits}, (296, 432), schau.camera({"harald": -10, "brute": 40, "morwen": 36}.get(name, 24), 8))
        save(ctx, f"textures/kaw/gui/bogen/figur/herrscher_{name}", kneels, 255)
        face = shot(schau, pack, name, {"gestalt": number, **traits}, (96, 96), schau.camera(18, 6), 2.05)
        for folder in ("wanted", "brett/gesicht"):                                         # (die schlichte Liste und das gemalte Kerkerbuch)
            save(ctx, f"textures/kaw/gui/{folder}/herrscher_{name}", face, 255)
    heads(ctx, schau, pack)


def shot(schau, pack, name, props, size, view, head=None):
    """Ein Bild des Herrschers in dieser Haltung, freigestellt; `head`: nur sein Kopf mit Helm und Bart, das Bild so viele Köpfe breit."""
    import numpy as np
    device = schau.Device(pack, "realm_lord", props)
    for _ in range(10):
        device.step()
    layers = device.layers()
    if head:
        geometry = {k.lower(): x for k, x in device.look["geometry"].items()}
        middle, wide = head_at(schau, device, pack.models[geometry.get(name) or geometry[f"{name}_rest"]])
        center, scale = (middle @ view.T)[:2] + [0, wide * 0.12], min(size) / (wide * head)
    else:
        low, high = schau.extent(layers, view)
        center, scale = (low + high) / 2, min(size[0] / (high[0] - low[0]), size[1] / (high[1] - low[1])) * 0.96
    shots = []
    for ground in ((0, 0, 0), (255, 255, 255)):                            # auf Schwarz und auf Weiß: Daraus folgt, was durchsichtig ist
        schau.GROUND = ground
        shots.append(np.asarray(schau.paint(layers, view, size, scale, center), dtype=np.float32)[..., :3])
    alpha = 1 - (shots[1] - shots[0]).mean(axis=-1) / 255
    color = np.where(alpha[..., None] > 0.02, shots[0] / np.maximum(alpha[..., None], 0.02), 0)
    return np.dstack([color.clip(0, 255), alpha.clip(0, 1) * 255]).round().astype(np.uint8)


def heads(ctx, schau, pack) -> None:
    """Die Köpfe auf den Leisten der kleineren Herrscher (lordbars.py): mit Rüstung und ohne, rund ausgeschnitten und dunkel umrandet wie in Java (LordPortrait)."""
    import os

    import numpy as np
    from PIL import Image

    from . import bossbars, lordbars
    if os.environ.get("KAW_SCHNELL"):                                      # (hundertsechzig Bilder, anderthalb Minuten: für Teilbauten entbehrlich)
        return
    n = bossbars.FACE[2]
    y, x = np.mgrid[0:n, 0:n] - (n - 1) / 2
    away = np.hypot(x, y) / (n / 2)
    for i, (bar, entry) in enumerate(bossbars.BARS.items()):
        path = ctx.rp / bossbars.FOLDER / f"b{i + 1:03}.png"
        if "entwurf" not in entry or not path.is_file():
            continue
        style, coat = entry["herrscher"], int(bar.rpartition("_")[2])
        sheet = Image.open(path).convert("RGBA")
        for broken, region in enumerate((bossbars.FACE, lordbars.FACE)):
            props = {"gestalt": RULERS_LOOKS.index(style), **FACES[style], "wappen": coat, "satz": lordbars.STYLES[style], "bruch": broken}
            face = np.array(shot(schau, pack, style, props, (n, n), schau.camera(18, 6), 2.05))
            solid = (face[..., 3] > 127) & (away <= 29.5 / 32)
            rim = ~solid & (away <= 31.5 / 32) & np.any([np.roll(solid, (a, b), (0, 1)) for a in range(-3, 4) for b in range(-3, 4) if abs(a) + abs(b) <= 3], axis=0)
            face[..., 3] = np.where(solid | rim, 255, 0)
            face[rim, :3] = (18, 15, 20)
            sheet.paste(Image.fromarray(face, "RGBA"), region[:2])
        ctx._make_room(path)
        sheet.save(path, optimize=True)


def run(ctx):
    fight(ctx)
    lord(ctx)
    troops(ctx)
    props(ctx)
    portraits(ctx)
