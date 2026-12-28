"""
Adds the 0.10.0 Garage test functions to a world: gtest:build (a 5x5 Garage with a roller door, windows and
emitters next to spawn), gtest:cubs (eight cubs owned by the nearest player), gtest:broken (a broken golem item)
and gtest:visitor (a golem by the door, to watch it roll up).
Usage: python3 garage_world.py <world dir>
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from scenes import matched  # noqa: E402

world = sys.argv[1]
pack = os.path.join(world, "datapacks", "gtest")
fn = os.path.join(pack, "data", "gtest", "function")
os.makedirs(fn, exist_ok=True)
json.dump({"pack": {"pack_format": 48, "description": "garage tests"}}, open(os.path.join(pack, "pack.mcmeta"), "w"))


def write(name, lines):
    open(os.path.join(fn, name + ".mcfunction"), "w").write("\n".join(lines) + "\n")


write("build", [
    "fill 6 -61 -4 14 -55 4 air",
    "fill 7 -61 -3 13 -56 3 minecraft:stone_bricks hollow",
    "fill 8 -61 -2 12 -61 2 minecraft:smooth_stone",
    "setblock 7 -60 0 golemgarage:garage_controller[facing=east]",
    "setblock 9 -56 -1 golemgarage:laser_emitter",
    "setblock 11 -56 1 golemgarage:steel_emitter",
    "fill 13 -60 -1 13 -58 1 golemgarage:garage_door[facing=east]",
    "fill 9 -59 -3 11 -58 -3 golemgarage:garage_window",
    "fill 9 -59 3 11 -58 3 golemgarage:garage_window",
    "fill 7 -58 -2 7 -58 -1 golemgarage:garage_window",
    "fill 7 -58 1 7 -58 2 golemgarage:garage_window",
    "time set noon",
    "say garage built",
])
cubs = ["kill @e[type=golemgarage:cub]"]
for i in range(8):
    cubs.append('execute at @p run summon golemgarage:cub ~ ~ ~ {Tags:["t"],Color:%d,PersistenceRequired:1b}' % i)
cubs.append("execute as @e[type=golemgarage:cub,tag=t] run data modify entity @s Owner set from entity @p UUID")
cubs.append("say cubs placed")
write("cubs", cubs)
write("broken", [
    "give @p golemgarage:golem[custom_data={Broken:1b,Parts:%s}]" % matched("iron"),
    "say broken golem given",
])
write("visitor", [
    "kill @e[type=golemgarage:golem,tag=v]",
    'summon golemgarage:golem 16 -60 0 {Tags:["v"],PersistenceRequired:1b,Parts:%s,Rules:[{T:"ALWAYS",P:0,A:"WAIT",AP:5}]}'
    % matched("copper"),
    "say visitor placed",
])
write("away", ["tp @e[type=golemgarage:golem,tag=v] 22 -60 0", "say visitor moved"])

# Cheats on, so the functions can be run from chat.
try:
    import nbtlib
    level = nbtlib.load(os.path.join(world, "level.dat"))
    level["Data"]["allowCommands"] = nbtlib.Byte(1)
    level.save()
except ImportError:
    print("nbtlib missing: turn cheats on with Open to LAN")

os.makedirs(os.path.join(world, "serverconfig"), exist_ok=True)
with open(os.path.join(world, "serverconfig", "golemgarage-server.toml"), "w") as fh:
    fh.write("[garage]\n\trepairSeconds = 40\n")

# A golem owned by the nearest player, five blocks ahead (screens, shoulder rides).
write("ride", [
    'execute at @p run summon golemgarage:golem ^ ^ ^5 {PersistenceRequired:1b,Tags:["r"],Parts:{head:{Shape:"sentry_head",'
    'Material:"iron"},torso:{Shape:"plated_chest",Material:"iron"},arms:{Shape:"golem_fists",Material:"iron"},'
    'legs:{Shape:"stub_legs",Material:"iron"},core:{Shape:"redstone_core",Material:"iron"}}}',
    "execute as @e[tag=r] run data modify entity @s Owner set from entity @p UUID",
    'tellraw @p "ride placed"',
])

# Four named golem items for the Garage showcase.
write("trophies", open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "trophies.txt")).read().splitlines())

# The 0.26 jobs: fishing, beekeeping, a furnace and a villager to trade with.
write("jobs", open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "jobs.txt")).read().splitlines())

# Two owned golems around an Arena Bell.
write("arena", open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "arena.txt")).read().splitlines())

# An Interceptor with a golem aboard, and a map to send it scavenging.
write("trip", open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "trip.txt")).read().splitlines())

# 0.27 decorations, a burner and a rig with every gadget.
write("deco", open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "deco.txt")).read().splitlines())

# Rank capes (Veteran, Elite, Legend) and a worn golem.
write("ranks", open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "ranks.txt")).read().splitlines())

# Four rigs facing four ways, each with a golem on the deck, and a golem with a cub on each shoulder: every rider
# should sit in its seat whichever way the vehicle faces.
seats = ["kill @e[type=!player]", "difficulty peaceful", "time set noon"]
for i, yaw in enumerate((0, 60, 120, 210)):
    seats.append('summon golemgarage:rig %d -60 14 {Rotation:[%df,0f],Fuel:3000,Passengers:[{id:"golemgarage:golem",'
                 'PersistenceRequired:1b,Parts:%s}]}' % (-11 + i * 7, yaw, matched("iron")))
seats.append('summon golemgarage:golem 0 -60 7 {Rotation:[130f,0f],NoAI:1b,Parts:%s,Passengers:[{id:"golemgarage:cub",'
             'Color:6},{id:"golemgarage:cub",Color:3}]}' % matched("copper"))
seats.append("tp @p 0 -57 0 0 14")
write("seats", seats)

write("clear", ["kill @e[type=!player]", "difficulty normal", "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set noon", "weather clear", "gamemode creative @a", "clear @a"])

fight = ["function gtest:clear", "time set noon"]
for i, arms in enumerate(("golem_fists", "hammer_arms", "scythe_arms", "shield_arms")):
    p = matched("iron", ("sentry_head", "plated_chest", arms, "stub_legs", "redstone_core"))
    x = -9 + i * 6
    fight.append('summon golemgarage:golem %d -60 10 {PersistenceRequired:1b,Mode:"aggressive",Parts:%s,Memory:{Nick:"Bolt",Born:1,Scars:5,Counts:{kills:49,trips:3},Diary:[{D:1,K:"born",A:""},{D:2,K:"kills_first",A:""},{D:4,K:"scar",A:"@entity.minecraft.warden"},{D:5,K:"friend",A:"Sprocket"},{D:9,K:"rank",A:"@golemgarage.rank.veteran"}],Bonds:{"00000000-0000-0007-0000-000000000007":{N:44,Name:"Sprocket"},"00000000-0000-0007-0000-000000000008":{N:-31,Name:"Dozer"}}}}' % (x, p))
    fight.append("summon minecraft:ravager %d -60 13 {NoAI:1b,Health:100f}" % x)
fight.append("tp @p 0 -58.5 2 0 12")
write("fight", fight)

yard = ["function gtest:clear", "setblock 0 -60 12 golemgarage:crew_board[facing=north]", "setblock 1 -60 12 chest",
        "fill -8 -61 16 -2 -61 20 farmland[moisture=7]", "fill -8 -60 16 -2 -60 20 wheat[age=7]", "fill -10 -61 15 -1 -61 15 water"]
for i, arms in enumerate(("scythe_arms", "grabber_claws", "hammer_arms", "golem_fists")):
    yard.append('summon golemgarage:golem %d -60 9 {PersistenceRequired:1b,Group:1,Parts:%s}' % (-6 + i * 3, matched(("gold", "copper", "steel", "iron")[i], ("sentry_head", "plated_chest", arms, "stub_legs", "redstone_core"))))
for i in range(5):
    yard.append('summon item %d -60 %d {Item:{id:"minecraft:cobblestone",count:1}}' % (6 + i % 3, 14 + i))
yard += ["golemgarage owner @e[type=golemgarage:golem] Dev", "tp @p 0 -57 2 0 22", "give @p golemgarage:link_core", "give @p golemgarage:field_radio"]
write("yard", yard)
rivals = ["function gtest:clear", "time set noon", "setblock 0 -60 8 golemgarage:race_board[facing=north]", "setblock 3 -60 8 golemgarage:arena_bell",
          "setblock -2 -60 8 golemgarage:race_cup", "setblock -3 -60 8 golemgarage:arena_cup", "setblock -5 -60 8 golemgarage:race_flag",
          "setblock 6 -60 8 golemgarage:garage_radio",
          'summon golemgarage:golem 3 -60 12 {PersistenceRequired:1b,Parts:%s}' % matched("diamond", ("sentry_head", "plated_chest", "hammer_arms", "stub_legs", "redstone_core")),
          "golemgarage owner @e[type=golemgarage:golem] Dev", "give @p emerald 64", "give @p golemgarage:race_flag 16", "tp @p 0 -57 3 0 22"]
write("rivals", rivals)
write("styles", open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "styles.txt")).read().splitlines())
write("plots", ["function gtest:clear", "setblock 60 -60 10 golemgarage:garage_controller[facing=south]{Style:'bunker',PlanW:7,PlanD:7,PlanH:5,PlanVersion:2,Configured:1b}",
                "setblock 80 -60 10 golemgarage:garage_controller[facing=east]{Style:'barn',PlanW:5,PlanD:6,PlanH:4,PlanVersion:2,Configured:1b}",
                "setblock 100 -60 10 golemgarage:garage_controller[facing=north]{Style:'wasteland',PlanW:9,PlanD:9,PlanH:5,PlanVersion:2,Configured:1b}",
                "setblock 120 -60 10 golemgarage:garage_controller[facing=west]{Style:'showroom',PlanW:3,PlanD:3,PlanH:4,PlanVersion:2,Configured:1b}"])
