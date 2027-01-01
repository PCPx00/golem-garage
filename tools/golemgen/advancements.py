"""Golem Garage's own advancement tree.

Most milestones fire from game code through the golemgarage:golem_event
criterion (ModTriggers.award(player, "<event>")); a few use vanilla criteria.
"""
import json
import os

NS = "golemgarage"


def ev(event):
    return {"trigger": f"{NS}:golem_event", "conditions": {"event": event}}


def has_item(*items):
    return {"trigger": "minecraft:inventory_changed",
            "conditions": {"items": [{"items": list(items)}]}}


# id, parent, icon, frame, title, description, criterion, hidden
TREE = [
    ("root", None, "manual", "task", "Golem Garage",
     "Build, fit out and look after your own helper golems", has_item(f"{NS}:manual", f"{NS}:golem"), False),
    ("first_golem", "root", "golem", "task", "It's Alive!",
     "Place a golem down in the world", ev("place_golem"), False),
    ("fit_part", "first_golem", "steel_ingot", "task", "Spare Parts",
     "Fit a new part onto one of your golems", ev("fit_part"), False),
    ("matched_set", "fit_part", "repair_kit", "task", "Matching Outfit",
     "Give a golem a full set of parts made from one material", ev("matched_set"), False),
    ("endgame_part", "matched_set", "blueprint", "challenge", "Built to Last",
     "Fit a part made from Netherite or something even tougher", ev("endgame_part"), False),
    ("module", "fit_part", "module_casing", "task", "Plug and Play",
     "Install an upgrade module in a golem", ev("module"), False),
    ("two_modules", "module", "module_magnet", "goal", "Fully Loaded",
     "Fill both of a golem's module sockets", ev("two_modules"), False),
    ("rules", "first_golem", "manual", "task", "House Rules",
     "Give a golem a job", ev("rules_set"), False),
    ("linked", "rules", "golem_linker", "task", "Connected",
     "Show a golem a place to work, by pointing at it or with a Golem Linker", ev("linked"), False),
    ("paint", "first_golem", "minecraft:red_dye", "task", "Fresh Coat",
     "Paint a golem with a dye", ev("paint"), False),
    ("breakdown", "first_golem", "repair_kit", "task", "Out of Order",
     "Have one of your golems wear out and break down", ev("breakdown"), True),
    ("golem_kill", "first_golem", "minecraft:iron_sword", "task", "Bodyguard",
     "Have one of your golems defeat a monster", ev("golem_kill"), False),
    ("golem_kill_warden", "golem_kill", "minecraft:echo_shard", "challenge", "Heavy Metal",
     "Have one of your golems defeat a Warden", ev("golem_kill_warden"), True),
    ("garage_build", "root", "garage_controller", "task", "Open for Business",
     "Place a Garage Controller",
     {"trigger": "minecraft:placed_block",
      "conditions": {"location": [{"condition": "minecraft:block_state_property",
                                   "block": f"{NS}:garage_controller"}]}}, False),
    ("auto_build", "garage_build", "steel_emitter", "task", "Instant Garage",
     "Auto build a Garage from the Garage Planner", ev("auto_build"), False),
    ("garage_repair", "garage_build", "laser_emitter", "goal", "Good as New",
     "Have the Garage repair one of your golems", ev("garage_repair"), False),
    ("cub", "root", "cub", "task", "Little Helper",
     "Get a golem cub", has_item(f"{NS}:cub"), False),
    ("cub_dress", "cub", "outfit_cap", "task", "Dress Up",
     "Put an outfit piece on a cub", ev("cub_dress"), False),
    ("cub_full_set", "cub_dress", "outfit_witch_hat", "goal", "Fashion Icon",
     "Dress a cub in a full matching outfit", ev("cub_full_set"), False),
    ("cub_grow", "cub", "golem", "goal", "All Grown Up",
     "Watch a cub grow into a full golem", ev("cub_grow"), False),
    ("rig", "root", "rig", "task", "Road Warrior",
     "Build a War Rig", has_item(f"{NS}:rig"), False),
    ("rig_fleet", "rig", "rig_interceptor", "goal", "Motor Pool",
     "Build an Interceptor, a Juggernaut or a Swamp Skimmer",
     has_item(f"{NS}:rig_interceptor", f"{NS}:rig_juggernaut", f"{NS}:rig_skimmer"), False),
    ("power", "root", "solar_panel", "task", "Power Up",
     "Build a Solar Panel, Wind Turbine or Scrap Burner",
     has_item(f"{NS}:solar_panel", f"{NS}:wind_turbine", f"{NS}:burner_generator"), False),
    ("scavenge", "rig", "minecraft:filled_map", "task", "Road Trip",
     "Send a golem crew off scavenging in a rig", ev("scavenge"), False),
    ("arena_win", "golem_kill", "arena_bell", "goal", "Champion",
     "Have one of your golems win a bout in the arena", ev("arena_win"), False),
    ("scavenger", "rig", "scrap", "task", "Scavenger",
     "Find scrap out in the wasteland", has_item(f"{NS}:scrap"), False),
    ("raid_won", "rig", "rig_turret", "goal", "Hold the Line",
     "Beat back a raider convoy", ev("raid_won"), False),
    ("titan", "raid_won", "rig_plating", "challenge", "Titan Fall",
     "Bring down a Junk Titan", ev("titan_kill"), False),
    ("veteran", "golem_kill", "minecraft:iron_sword", "goal", "Old Rusty",
     "Have one of your golems reach Veteran rank", ev("veteran"), False),
    ("legend", "veteran", "minecraft:netherite_ingot", "challenge", "Living Legend",
     "Have one of your golems reach Legend rank", ev("legend"), False),
    ("war_horn", "golem_kill", "war_horn", "task", "Sound the Horn",
     "Rally your golems with a War Horn", ev("war_horn"), False),
    ("story_dig", "root", "minecraft:iron_shovel", "task", "Something in the Dirt",
     "Dig out the buried golem", ev("story_dig"), False),
    ("story_wake", "story_dig", "field_radio", "task", "Good Morning, Rusty",
     "Wake the buried golem", ev("story_wake"), False),
    ("story_1", "story_wake", "minecraft:lightning_rod", "task", "Is Anyone Out There?",
     "Play the tape at the Relay", ev("story_1"), False),
    ("story_2", "story_1", "tyre", "task", "The Lost Convoy",
     "Find out what happened to the convoy", ev("story_2"), False),
    ("story_3", "story_2", "fabricator", "task", "Stand as One",
     "Reach Mara's lab", ev("story_3"), False),
    ("story_4", "story_3", "titan_head", "goal", "Bigger Isn't Better",
     "Survive the Titan Graveyard", ev("story_4"), False),
    ("foreman", "story_4", "foundry_heart", "challenge", "End of Shift",
     "Shut down the Foreman", ev("foreman"), False),
    ("crew", "rules", "crew_board", "goal", "Many Hands",
     "Run a crew of three golems from a Crew Board", ev("crew"), False),
    ("colossus", "first_golem", "link_core", "challenge", "Three as One",
     "Join three golems into a Colossus", ev("colossus"), False),
    ("rival_met", "first_golem", "minecraft:emerald", "task", "The Neighbors",
     "Talk to the boss of a rival garage", ev("rival_met"), False),
    ("rival_beaten", "rival_met", "tyre", "goal", "Winner Takes the Pot",
     "Beat a rival garage in a race or a duel", ev("rival_beaten"), False),
    ("rival_friend", "rival_beaten", "legend_medal", "challenge", "Respect",
     "Make friends with a rival garage", ev("rival_friend"), False),
    ("race_won", "rival_met", "race_cup", "goal", "First Past the Flag",
     "Win a rig race", ev("race_won"), False),
    ("raceway", "rival_met", "race_flag", "goal", "Badlands Bound",
     "Take a rival's dare and go to the Badlands Raceway", ev("raceway"), False),
    ("car_built", "linked", "tyre", "goal", "Built, Not Bought",
     "Build a car piece by piece on a car lift", ev("car_built"), False),
    ("master_guard", "rules", "minecraft:iron_sword", "goal", "None Shall Pass", "Have a golem become a Master guard", ev("master_guard"), False),
    ("master_follow", "master_guard", "minecraft:lead", "goal", "Trusted Shadow", "Have a golem become a Master bodyguard", ev("master_follow"), False),
    ("master_farm", "rules", "minecraft:wheat", "goal", "Green Thumbs of Steel", "Have a golem become a Master farmer", ev("master_farm"), False),
    ("master_bees", "master_farm", "minecraft:honey_bottle", "goal", "The Bee's Knees", "Have a golem become a Master beekeeper", ev("master_bees"), False),
    ("master_fish", "rules", "minecraft:fishing_rod", "goal", "Reel Steel", "Have a golem become a Master fisher", ev("master_fish"), False),
    ("master_all", "master_fish", "legend_medal", "challenge", "Jack of All Trades, Master of All", "Legendary: have one golem master every single job", ev("master_all"), False),
    ("master_haul", "rules", "minecraft:chest", "goal", "Heavy Lifting", "Have a golem become a Master hauler", ev("master_haul"), False),
    ("master_trade", "master_haul", "minecraft:emerald", "goal", "Art of the Deal", "Have a golem become a Master trader", ev("master_trade"), False),
    ("master_medic", "rules", "repair_kit", "goal", "Doctor Bolt", "Have a golem become a Master medic", ev("master_medic"), False),
    ("cup", "arena_win", "arena_bell", "task", "Let the Games Begin",
     "Start a cup at an Arena Bell", ev("cup"), False),
    ("bet_won", "cup", "minecraft:emerald_block", "task", "Sure Thing",
     "Win a bet on a cup", ev("bet_won"), False),
    ("cup_won", "cup", "arena_cup", "challenge", "Undefeated",
     "Win a cup with one of your golems", ev("cup_won"), False),
    ("tablet", "first_golem", "golem_tablet", "task", "Eye in the Sky",
     "Watch one of your golems through a Golem Tablet", ev("tablet_camera"), False),
    ("spray", "paint", "spray_can_flames", "task", "Custom Job",
     "Give a golem a custom finish with a Spray Can", ev("spray"), False),
]

# Experience points for the big ones.
REWARDS = {"master_all": 2000}


def _icon(name):
    return name if ":" in name else f"{NS}:{name}"


def generate(DATA, lang):
    out = os.path.join(DATA, NS, "advancement")
    os.makedirs(out, exist_ok=True)
    for f in os.listdir(out):
        if f.endswith(".json"):
            os.remove(os.path.join(out, f))
    for aid, parent, icon, frame, title, desc, crit, hidden in TREE:
        display = {
            "icon": {"id": _icon(icon)},
            "title": {"translate": f"advancement.{NS}.{aid}"},
            "description": {"translate": f"advancement.{NS}.{aid}.desc"},
            "frame": frame,
            "show_toast": True,
            "announce_to_chat": aid != "root",
            "hidden": hidden,
        }
        if parent is None:
            display["background"] = "minecraft:textures/block/smooth_stone.png"
        adv = {"display": display, "criteria": {"done": crit}, "requirements": [["done"]]}
        if aid in REWARDS:
            adv["rewards"] = {"experience": REWARDS[aid]}
        if parent:
            adv["parent"] = f"{NS}:{parent}"
        with open(os.path.join(out, aid + ".json"), "w") as fh:
            json.dump(adv, fh, indent=2)
            fh.write("\n")
        lang[f"advancement.{NS}.{aid}"] = title
        lang[f"advancement.{NS}.{aid}.desc"] = desc
    print("advancements:", len(TREE))
