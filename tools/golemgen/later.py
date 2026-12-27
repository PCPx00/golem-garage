"""
Assets for 0.32 onwards: the Foundry story, crews, the Colossus, rival garages, races and leagues. Textures, models,
blockstates, loot, recipes, names and text. Called from gen.py after deco.py; item icons come last, from icons().
"""
import json
import os
import random

import paint
from blocks import metal_panel
from deco import _json, _save, el, GLOW, ROT, hazard, ALLF

MODID = "golemgarage"
NAMES, STRINGS, RECIPES, SELF_DROPS, ICONS = {}, {}, {}, [], {}
PICKAXE = ["foundry_press", "foundry_heart"]


def shaped(cat, pattern, key, result, count=1):
    k = {c: ({"tag": v[1:]} if v.startswith("#") else {"item": v}) for c, v in key.items()}
    return {"type": "minecraft:crafting_shaped", "category": cat, "pattern": pattern, "key": k,
            "result": {"id": result if ":" in result else MODID + ":" + result, "count": count}}


# ================================================================== 0.32: the story
NAMES.update({"block.%s.black_box": "Black Box", "block.%s.foundry_press": "Foundry Press",
              "block.%s.foundry_heart": "Foundry Heart", "item.%s.field_radio": "Field Radio",
              "entity.%s.foreman": "The Foreman"})
STRINGS.update({
    "golemgarage.story.smoke": "Smoke is rising to the %s. Something is burning out there.",
    "golemgarage.story.sign.1": "He still works.",
    "golemgarage.story.sign.2": "Dig him out.",
    "golemgarage.story.sign.3": "Be kind.",
    "golemgarage.story.digging": "You dig around the golem. %s to go (a shovel is faster).",
    "golemgarage.story.dug": "It's out! Its plating is in pieces. Use %s Scrap on it (there's some in the barrel).",
    "golemgarage.story.needs_scrap": "Hold at least %s Scrap and use it on the golem.",
    "golemgarage.story.patched": "It holds together. Its core is dead: use %s Redstone Dust on it.",
    "golemgarage.story.needs_dust": "Hold at least %s Redstone Dust and use it on the golem.",
    "golemgarage.story.awake": "He's yours now. Use an empty hand on him to see his parts and rules. He was holding a Field Radio: hold it to follow the signal.",
    "golemgarage.story.awake.title": "Rusty wakes up",
    "golemgarage.story.awake.sub": "A radio crackles in his hand",
    "golemgarage.story.rusty": "Rusty",
    "golemgarage.story.chapter": "Signal %s of 5",
    "golemgarage.story.site.1": "The Relay",
    "golemgarage.story.site.2": "The Lost Convoy",
    "golemgarage.story.site.3": "Mara's Lab",
    "golemgarage.story.site.4": "The Titan Graveyard",
    "golemgarage.story.site.5": "The Foundry",
    "golemgarage.story.goal.0": "Follow the smoke and find the buried golem.",
    "golemgarage.story.goal.1": "Hold the Field Radio and follow the first signal.",
    "golemgarage.story.goal.2": "New signal: a convoy that never arrived. Expect raiders.",
    "golemgarage.story.goal.3": "New signal: the lab of someone called Mara.",
    "golemgarage.story.goal.4": "New signal: a graveyard of Titans. One of them isn't dead. Bring golems.",
    "golemgarage.story.goal.5": "Last signal: the Foundry. Bring golems, armor and repair kits. Break the presses.",
    "golemgarage.story.goal.6": "The radio is quiet. The Foundry is closed for good.",
    "golemgarage.story.radio.tip": "Hold it to follow the signal.",
    "golemgarage.story.radio.tip2": "Use it to hear what comes next.",
    "golemgarage.story.radio.static": "Only static here. Try the Overworld.",
    "golemgarage.story.radio.quiet": "No signal.",
    "golemgarage.story.radio.here": "It's right here",
    "golemgarage.story.radio.signal": "%s, %s blocks",
    "golemgarage.story.jammed": "Raiders are jamming it. %s left nearby.",
    "golemgarage.story.tape": "Tape %s",
    "golemgarage.story.tape.1.1": "\"This is Mara at the relay. The Foundry stopped answering a week ago. Its Foreman was built to do one thing: make golems. Nobody told it to stop.\"",
    "golemgarage.story.tape.1.2": "\"I had to leave Rusty on the hill. If you hear this, he is a good golem. He likes music. I'm taking the convoy south. Follow us.\"",
    "golemgarage.story.tape.2.1": "\"They came out of the dust. Our own golems, wearing our own parts. The Foreman takes whatever breaks down and builds with it.\"",
    "golemgarage.story.tape.2.2": "\"It doesn't hate us. It's still on shift. I'm walking to my lab. There is something there I never dared to finish.\"",
    "golemgarage.story.tape.3.1": "\"One golem can't stand up to it. Three can, if they stand as one. The Link Core works. I tested it twice, and only fell off once.\"",
    "golemgarage.story.tape.3.2": "\"The plans are in the crate. I need to see where the Foreman's first try went wrong. That means the graveyard.\"",
    "golemgarage.story.tape.4.1": "\"It built these first. Too big, too heavy, all of them. But look at the welds: every piece comes from the same four presses.\"",
    "golemgarage.story.tape.4.2": "\"Break the presses and it can't build, and it can't mend its armor. I'm going in. If this is the last tape, finish it for me.\"",
    "golemgarage.story.tape.5.1": "\"I got as far as the gate. My hands are too old for this. So I went home and buried a radio with the best golem I ever made.\"",
    "golemgarage.story.tape.5.2": "\"If you're holding this, the Foreman's shift is over. Thank you. Look after Rusty. He'll look after you. - Mara\"",
    "golemgarage.story.end.title": "The shift is over",
    "golemgarage.story.end.sub": "The Foundry is closed",
    "golemgarage.foreman.wake": "\"You are not on the roster.\"",
    "golemgarage.foreman.hint": "The presses in the corners feed its armor and build its golems. Break them!",
    "golemgarage.foreman.press_down": "A press is down! %s left.",
    "golemgarage.foreman.no_presses": "All presses are down! The Foreman is reeling: hit it now!",
})
RECIPES["field_radio"] = shaped("tools", ["R  ", "CNC", "SDS"], {
    "R": "minecraft:lightning_rod", "C": "#c:ingots/copper", "N": "minecraft:note_block", "S": MODID + ":scrap",
    "D": "#c:dusts/redstone"}, "field_radio")
SELF_DROPS += ["foundry_heart"]


def blackbox_side():
    c, pal = metal_panel("#d8641c", 91)
    for x in range(1, 15):
        c.set(x, 7, (240, 236, 220)); c.set(x, 8, (240, 236, 220))
    return c.img


def blackbox_front():
    c, pal = metal_panel("#d8641c", 92)
    for cx in (4, 11):
        for y in range(4, 12):
            for x in range(cx - 3, cx + 4):
                r = ((x - cx) ** 2 + (y - 7.5) ** 2) ** 0.5
                if r < 3.4:
                    c.set(x, y, (28, 26, 30) if r > 1.2 else (210, 210, 214))
    c.set(8, 13, (90, 255, 120)); c.set(7, 13, (255, 70, 60))
    return c.img


def press_plate():
    c, pal = metal_panel("#4a4650", 93)
    for i in range(3, 13):
        for (x, y) in ((i, 3), (i, 12), (3, i), (12, i)):
            c.set(x, y, (255, 140, 40))
    return c.img


def ember(seed):
    rng = random.Random(seed)
    c = paint.Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            c.set(x, y, rng.choice([(255, 120, 24), (255, 160, 48), (232, 84, 16), (255, 200, 90)]))
    return c.img


def story_blocks(tex, models, bs):
    _save(blackbox_side(), os.path.join(tex, "black_box_side.png"))
    _save(blackbox_front(), os.path.join(tex, "black_box_front.png"))
    _save(press_plate(), os.path.join(tex, "foundry_press.png"))
    _save(ember(94), os.path.join(tex, "ember.png"))
    P = "golemgarage:block/"
    _json(os.path.join(models, "block/black_box.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": P + "black_box_side", "side": P + "black_box_side", "front": P + "black_box_front",
                     "metal": P + "emitter_side", "lamp": "minecraft:block/redstone_block"},
        "elements": [el([2, 0, 3], [14, 8, 13], "#side"), el([3, 1, 2.6], [13, 7, 3], "#front", faces=("north",), uv={"north": [0, 2, 16, 14]}),
                     el([3, 8, 7], [4, 10, 9], "#metal"), el([12, 8, 7], [13, 10, 9], "#metal"), el([3, 9.5, 7.5], [13, 10.2, 8.5], "#metal"),
                     dict(el([11, 8, 4], [12.5, 9, 5.5], "#lamp"), **GLOW), el([4, 8, 11], [4.5, 16, 11.5], "#metal")]})
    _json(os.path.join(bs, "black_box.json"), {"variants": {"": {"model": P + "black_box"}}})
    _json(os.path.join(models, "block/foundry_press.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": P + "foundry_press", "plate": P + "foundry_press", "haz": P + "hazard_paint", "ember": P + "ember",
                     "metal": P + "emitter_side"},
        "elements": [el([0, 0, 0], [16, 5, 16], "#haz", uv={d: [0, 0, 16, 5] for d in ("north", "south", "east", "west")}),
                     el([1, 5, 1], [15, 12, 15], "#metal"), el([0, 12, 0], [16, 15, 16], "#plate"),
                     dict(el([4, 15, 4], [12, 15.6, 12], "#ember"), **GLOW)]
                    + [dict(el(a, b, "#ember"), **GLOW) for a, b in (([0.8, 7, 5], [1, 10, 11]), ([15, 7, 5], [15.2, 10, 11]),
                                                                    ([5, 7, 0.8], [11, 10, 1]), ([5, 7, 15], [11, 10, 15.2]))]})
    _json(os.path.join(bs, "foundry_press.json"), {"variants": {"": {"model": P + "foundry_press"}}})
    _json(os.path.join(models, "block/foundry_heart.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": P + "ember", "ember": P + "ember", "metal": P + "titan_skin", "plinth": "minecraft:block/polished_blackstone"},
        "elements": [el([2, 0, 2], [14, 2, 14], "#plinth"), el([4, 2, 4], [12, 3, 12], "#metal"),
                     dict(el([5, 4, 5], [11, 12, 11], "#ember"), **GLOW)]
                    + [el([x, 3, z], [x + 1.6, 13, z + 1.6], "#metal") for x in (4, 10.4) for z in (4, 10.4)]
                    + [el([4, 12.5, 4], [12, 14, 12], "#metal"), el([7, 14, 7], [9, 15, 9], "#metal")]})
    _json(os.path.join(bs, "foundry_heart.json"), {"variants": {
        "facing=%s" % f: dict({"model": P + "foundry_heart"}, **({"y": r} if r else {})) for f, r in ROT}})
    _json(os.path.join(models, "item/foundry_heart.json"), {"parent": P + "foundry_heart"})


def icon_field_radio():
    from itemkit import Scene, Paint, Draw, Faces
    from icons2 import cyl
    sc = Scene(k=2)
    def front(f, r):
        for y in range(3, f.h // 2):
            if y % 2:
                f.hline(y, "#1c1e22", 3, f.w - 4)
        f.rect(4, f.h // 2 + 3, f.w - 5, f.h // 2 + 8, "#9be07a")
        f.p(6, f.h - 5, "#ff5040"); f.p(7, f.h - 5, "#ff5040")
        f.rect(f.w - 9, f.h - 7, f.w - 5, f.h - 4, "#e8c040")
    sc.box((-5.5, -7, -2), (11, 15, 4.5), Faces(Paint("#5e6b34"), front=Draw("#5e6b34", front)))
    sc.box((3, -16, -0.5), (1.2, 9, 1.2), Paint("#c8ccd2"))
    cyl(sc, (-3, -8, 0), 1.4, 2, Paint("#2a2a2e"))
    return sc.render(yaw=26, pitch=18)


ICONS["field_radio"] = icon_field_radio

BLOCKS = [story_blocks]

# ================================================================== 0.32: memories
STRINGS.update({
    "screen.golemgarage.golem.diary_tab": "Diary",
    "screen.golemgarage.diary.life": "Life so far",
    "screen.golemgarage.diary.friends": "Friends and rivals",
    "screen.golemgarage.diary.no_friends": "Nobody yet. Golems that spend time together grow close.",
    "screen.golemgarage.diary.empty": "Nothing written yet.",
    "screen.golemgarage.diary.day": "Day %s",
    "screen.golemgarage.diary.friend": "%s (friend)",
    "screen.golemgarage.diary.rival": "%s (rival)",
    "screen.golemgarage.diary.kills": "Monsters beaten: %s",
    "screen.golemgarage.diary.finishers": "Finishing moves: %s",
    "screen.golemgarage.diary.breakdowns": "Breakdowns: %s",
    "screen.golemgarage.diary.repairs": "Garage repairs: %s",
    "screen.golemgarage.diary.trips": "Road trips: %s",
    "screen.golemgarage.diary.scars": "Scars: %s",
    "golemgarage.diary.born": "My first day. Everything is bright.",
    "golemgarage.diary.woken": "%s dug me out and woke me up. I had been waiting a long time.",
    "golemgarage.diary.kills_first": "I beat my first monster.",
    "golemgarage.diary.kills": "That makes %s monsters.",
    "golemgarage.diary.finishers_first": "I finished a fight in style.",
    "golemgarage.diary.finishers": "%s finishing moves. I am getting good at this.",
    "golemgarage.diary.boss": "I brought down %s. I will be telling this one for years.",
    "golemgarage.diary.breakdowns_first": "Everything went dark. I broke down for the first time.",
    "golemgarage.diary.breakdowns": "I have broken down %s times and always come back.",
    "golemgarage.diary.repairs_first": "The Garage fixed me up. The lasers tickle.",
    "golemgarage.diary.repairs": "%s visits to the Garage. They know my name there.",
    "golemgarage.diary.trips_first": "My first road trip. I sat in the back.",
    "golemgarage.diary.trips": "%s road trips. I know the wasteland by now.",
    "golemgarage.diary.rank": "I made it to %s.",
    "golemgarage.diary.scar": "%s nearly had me. I kept the scar.",
    "golemgarage.diary.scar_alone": "That was close. I kept the scar.",
    "golemgarage.diary.friend": "%s is my friend. We look out for each other.",
    "golemgarage.diary.rival": "I can't stand %s. I will show them.",
    "golemgarage.diary.duel_won": "I beat %s in the arena.",
    "golemgarage.diary.duel_lost": "%s beat me in the arena. Next time.",
})

# ================================================================== 0.32: crews and the Colossus
NAMES.update({"block.%s.crew_board": "Crew Board", "item.%s.link_core": "Link Core", "entity.%s.colossus": "Colossus"})
STRINGS.update({
    "screen.golemgarage.crew.farm": "Farming: %s", "screen.golemgarage.crew.haul": "Hauling: %s",
    "screen.golemgarage.crew.guard": "Guarding: %s",
    "screen.golemgarage.crew.farm.tip": "Golems with Grabber Claws or Scythe Arms harvest ripe crops and replant them.",
    "screen.golemgarage.crew.haul.tip": "Golems pick up items in the yard and bring everything to the storage by the board.",
    "screen.golemgarage.crew.guard.tip": "The strongest patrol the yard. When monsters come, more of the crew joins the fight.",
    "screen.golemgarage.crew.group": "Group %s", "screen.golemgarage.crew.reach": "Reach %s",
    "screen.golemgarage.crew.help": "Set golems to group %s with a Golem Linker and they join.",
    "screen.golemgarage.crew.problem.no_store": "Put a chest or barrel within 4 blocks of the board.",
    "screen.golemgarage.crew.problem.no_golems": "No crew yet. Set golems to group %s with a Golem Linker.",
    "screen.golemgarage.crew.problem.no_harvester": "Crops are ripe, but nobody has harvesting arms.",
    "screen.golemgarage.crew.roster": "Crew: %s",
    "golemgarage.crew.role.farmer": "Farming", "golemgarage.crew.role.hauler": "Hauling",
    "golemgarage.crew.role.guard": "On guard", "golemgarage.crew.role.rest": "Resting",
    "golemgarage.colossus.need_three": "You need three of your golems within 10 blocks, each with at least four parts.",
    "golemgarage.colossus.no_room": "There isn't enough room here. It stands 7 blocks tall.",
    "golemgarage.colossus.controls": "Left click: punch. Right click: stomp. Rig harpoon key (Z): core beam. Sneak + use it to take it apart.",
    "golemgarage.colossus.status": "Colossus  %s/%s health  %s s of power",
    "golemgarage.colossus.tip1": "Use it with three of your golems nearby to join them into a Colossus.",
    "golemgarage.colossus.tip2": "Climb on and drive. It runs for 4 minutes of action.",
    "golemgarage.diary.colossus_first": "Three of us became one. I could see the whole world.",
    "golemgarage.diary.colossus": "I have been part of a Colossus %s times.",
})
RECIPES["crew_board"] = shaped("misc", ["PPP", "LRL", "S S"], {
    "P": "minecraft:paper", "L": "#minecraft:planks", "R": MODID + ":rule_card", "S": MODID + ":scrap"}, "crew_board")
RECIPES["link_core"] = shaped("equipment", ["SDS", "CEC", "SDS"], {
    "S": MODID + ":steel_ingot", "D": "#c:gems/diamond", "C": MODID + ":module_casing", "E": "minecraft:ender_eye"}, "link_core")
SELF_DROPS += ["crew_board"]


def crew_front():
    rng = random.Random(61)
    c = paint.Canvas(16, 16)
    cork = paint.ramp("#b08050")
    wood = paint.ramp("#6a4526")
    for y in range(16):
        for x in range(16):
            c.set(x, y, cork[3 + rng.choice([0, 0, 1, -1])] if 1 <= x <= 14 and 1 <= y <= 14 else wood[3])
    for (x0, y0, w, h, col) in ((2, 2, 5, 6, (236, 230, 210)), (8, 3, 6, 5, (250, 226, 140)), (3, 9, 6, 5, (190, 226, 240)), (10, 9, 4, 5, (244, 190, 180))):
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                c.set(x, y, col)
        for y in range(y0 + 2, y0 + h - 1, 2):
            for x in range(x0 + 1, x0 + w - 1):
                c.set(x, y, (90, 80, 76))
        c.set(x0 + w // 2, y0, (210, 40, 36))
    return c.img


def crew_blocks(tex, models, bs):
    _save(crew_front(), os.path.join(tex, "crew_board.png"))
    P = "golemgarage:block/"
    _json(os.path.join(models, "block/crew_board.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": "minecraft:block/spruce_planks", "wood": "minecraft:block/spruce_planks", "front": P + "crew_board",
                     "roof": P + "hazard_paint"},
        "elements": [el([1, 0, 7], [3, 15, 9], "#wood"), el([13, 0, 7], [15, 15, 9], "#wood"),
                     {"from": [0, 4, 6.4], "to": [16, 14, 9], "faces": {**{d: {"texture": "#wood"} for d in ("south", "east", "west", "up", "down")},
                                                                       "north": {"texture": "#front", "uv": [0, 0, 16, 16]}}},
                     el([-0.5, 14, 5.4], [16.5, 15.6, 9.6], "#roof", uv={d: [0, 0, 16, 2] for d in ("north", "south", "east", "west")})]})
    _json(os.path.join(bs, "crew_board.json"), {"variants": {
        "facing=%s" % f: dict({"model": P + "crew_board"}, **({"y": r} if r else {})) for f, r in ROT}})
    _json(os.path.join(models, "item/crew_board.json"), {"parent": P + "crew_board"})


BLOCKS.append(crew_blocks)


def icon_link_core():
    from itemkit import Scene, Paint
    from icons2 import cyl
    sc = Scene(k=2)
    for i, rot in enumerate(((0, 0, 0), (0, 60, 0), (0, 120, 0))):
        sc.box((-9, -1.4, -1.4), (18, 2.8, 2.8), Paint(("#9aa2ab", "#d0762c", "#e8b830")[i]), rot=rot)
    sc.box((-3.6, -3.6, -3.6), (7.2, 7.2, 7.2), Paint("#5fe8ff", grain=0.2), rot=(0, 30, 0), glow=True)
    for y in (-5, 4):
        cyl(sc, (0, y + 0.5, 0), 4.4, 1.4, Paint("#3a3d44"))
    return sc.render(yaw=18, pitch=30)


ICONS["link_core"] = icon_link_core


# ================================================================== 0.32: rival garages, races and cups
NAMES.update({"block.%s.race_board": "Race Board", "block.%s.race_flag": "Race Flag", "block.%s.race_cup": "Race Cup",
              "block.%s.arena_cup": "Arena Cup"})
STRINGS.update({
    "golemgarage.rival.vultures": "Rust Vultures", "golemgarage.rival.saints": "Chrome Saints", "golemgarage.rival.rats": "Dune Rats",
    "golemgarage.rival.vultures.boss": "Mother Ruin", "golemgarage.rival.saints.boss": "Deacon Shine", "golemgarage.rival.rats.boss": "Skitter",
    "golemgarage.rival.vultures.hello": "Nice yard. Shame if it got picked clean.",
    "golemgarage.rival.saints.hello": "Wipe your feet, stranger.",
    "golemgarage.rival.rats.hello": "Fast deals, faster wheels!",
    "golemgarage.rival.arrive": "The %s have parked up to the %s. Talk to the one in charge.",
    "golemgarage.rival.arrive.friend": "Your friends the %s have parked up to the %s.",
    "golemgarage.rival.arrive.foe": "The %s have parked up to the %s. They don't look friendly, but they'll talk.",
    "golemgarage.rival.ask_boss": "Talk to %s.",
    "golemgarage.rival.attacked": "You want a fight? You've got one!",
    "golemgarage.rival.insulted": "Say that again. Go on.",
    "golemgarage.rival.duel_on": "Your golem against me. Winner takes the pot!",
    "golemgarage.rival.race_on": "One lap, back to here. Follow the lights. Winner takes the pot!",
    "golemgarage.rival.draw": "Call it a draw. Here's your stake back.",
    "golemgarage.rival.you_won": "Fair's fair. %s emeralds, all yours.",
    "golemgarage.rival.you_lost": "Ha! Better luck next time.",
    "golemgarage.rival.no_golem": "Fight who? Bring one of your golems over here.",
    "golemgarage.rival.no_rig": "Race what? Bring a rig with fuel in it.",
    "golemgarage.rival.no_track": "There's no room to race around here.",
    "golemgarage.rival.no_stake": "Come back when you have %s emeralds to put up.",
    "golemgarage.rival.now_friends": "The %s respect you now. They'll send golems when raiders come.",
    "golemgarage.rival.help": "The %s sent golems to help you!",
    "golemgarage.rig.not_yours": "This rig isn't yours.",
    "screen.golemgarage.rival.trade": "Trade", "screen.golemgarage.rival.race": "Race for %s emeralds",
    "screen.golemgarage.rival.duel": "Duel for %s emeralds", "screen.golemgarage.rival.insult": "Pick a fight",
    "screen.golemgarage.rival.trade.tip": "Prices drop as they come to like you.",
    "screen.golemgarage.rival.race.tip": "Needs one of your rigs nearby, with fuel. You each put up %s emeralds.",
    "screen.golemgarage.rival.duel.tip": "Your nearest golem fights their boss. You each put up %s emeralds.",
    "screen.golemgarage.rival.insult.tip": "The whole crew attacks. They won't forget it.",
    "screen.golemgarage.rival.mood.foe": "Hates you", "screen.golemgarage.rival.mood.cold": "Wary",
    "screen.golemgarage.rival.mood.fair": "Neutral", "screen.golemgarage.rival.mood.friend": "Friend",
    "golemgarage.race.go": "GO!", "golemgarage.race.out": "You're out of the race.",
    "golemgarage.race.status": "Place %s/%s   Lap %s/%s   Flag %s/%s   %s blocks   %s",
    "golemgarage.race.finish": "%s finished in place %s, in %s.",
    "golemgarage.race.record": "New track record: %s!",
    "golemgarage.race.cup": "Won by %s in %s",
    "golemgarage.race.need_rig": "Sit in a rig near the board first.",
    "golemgarage.race.need_flags": "The track needs at least three flags. Use Race Flags on the board, then place them in order.",
    "golemgarage.race.need_stake": "Every racer needs %s emeralds for the stake.",
    "golemgarage.race.busy": "You're already in a race.",
    "golemgarage.race.bound": "Now place these flags in the order they should be driven.",
    "golemgarage.race.flag": "Flag %s placed.",
    "golemgarage.race.unbound": "This flag has no track. Use flags on a Race Board first.",
    "golemgarage.race.flag.tip": "Use on a Race Board, then place in driving order.",
    "golemgarage.race.flag.for": "For the board at %s",
    "screen.golemgarage.race.laps": "Laps: %s", "screen.golemgarage.race.rivals": "Rivals: %s", "screen.golemgarage.race.stake": "Stake: %s",
    "screen.golemgarage.race.start": "Start race", "screen.golemgarage.race.clear": "Clear track",
    "screen.golemgarage.race.help": "Use Race Flags on this board, then place at least three.",
    "screen.golemgarage.race.ready": "Sit in a rig nearby, then start.",
    "screen.golemgarage.race.best": "Best: %s by %s", "screen.golemgarage.race.no_best": "No best time yet",
    "golemgarage.arena.busy": "The arena is in use.",
    "golemgarage.arena.need_one": "Bring at least one golem within 16 blocks of the bell.",
    "golemgarage.cup.open": "A cup is starting with %s golems! Place your bets at the bell.",
    "golemgarage.cup.bout": "%s against %s!", "golemgarage.cup.round": "Round %s!", "golemgarage.cup.final": "The final!",
    "golemgarage.cup.champion": "%s wins the cup!", "golemgarage.cup.paid": "Your bet paid %s emeralds.",
    "golemgarage.cup.lore": "Won by %s", "golemgarage.cup.closed": "Betting is closed.",
    "golemgarage.cup.poor": "You don't have enough emeralds.",
    "screen.golemgarage.arena.spar": "Quick bout", "screen.golemgarage.arena.cup": "Start a cup",
    "screen.golemgarage.arena.begin": "Start now", "screen.golemgarage.arena.bet": "Bet %s",
    "screen.golemgarage.arena.starts": "Starts in %s s", "screen.golemgarage.arena.running": "Bouts under way",
    "screen.golemgarage.arena.table": "League",
    "screen.golemgarage.arena.help": "A quick bout is one fight between the two nearest golems. A cup takes up to eight golems within 16 blocks, "
                                     "and rival crews fill any gaps up to four. A win is 1 point and a cup is 3 more. "
                                     "Losers are repaired, not wrecked.",
    "golemgarage.diary.cups_first": "I won a cup. They cheered. For me!",
    "golemgarage.diary.cups": "I have won %s cups.",
})
RECIPES["race_board"] = shaped("misc", ["FFF", "PMP", "S S"], {
    "F": MODID + ":race_flag", "P": "#minecraft:planks", "M": "minecraft:map", "S": MODID + ":scrap"}, "race_board")
RECIPES["race_flag"] = shaped("misc", ["WB", "S ", "S "], {
    "W": "minecraft:white_wool", "B": "minecraft:black_wool", "S": "#c:rods/wooden"}, "race_flag", 6)
SELF_DROPS += ["race_board", "race_flag", "race_cup", "arena_cup"]


def checker():
    c = paint.Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            c.set(x, y, (238, 234, 224) if (x // 4 + y // 4) % 2 else (34, 32, 38))
    return c.img


def race_front():
    c, pal = metal_panel("#2c3038", 66)
    pts = [(4, 11), (3, 6), (6, 3), (11, 4), (13, 8), (10, 10), (8, 12)]
    for i, (x0, y0) in enumerate(pts):
        x1, y1 = pts[(i + 1) % len(pts)]
        for k in range(12):
            c.set(round(x0 + (x1 - x0) * k / 12), round(y0 + (y1 - y0) * k / 12), (240, 200, 80))
    for x, y in pts:
        c.set(x, y, (255, 110, 40))
    c.set(4, 11, (90, 255, 130))
    return c.img


def race_blocks(tex, models, bs):
    _save(checker(), os.path.join(tex, "race_checker.png"))
    _save(race_front(), os.path.join(tex, "race_board.png"))
    P = "golemgarage:block/"
    _json(os.path.join(models, "block/race_board.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": P + "emitter_side", "metal": P + "emitter_side", "front": P + "race_board", "check": P + "race_checker"},
        "elements": [el([1, 0, 7], [3, 16, 9], "#metal"), el([13, 0, 7], [15, 16, 9], "#metal"),
                     {"from": [0, 3, 6.4], "to": [16, 13, 9], "faces": {**{d: {"texture": "#metal"} for d in ("south", "east", "west", "up", "down")},
                                                                       "north": {"texture": "#front", "uv": [0, 0, 16, 16]}}},
                     el([-0.5, 13, 6], [16.5, 16, 9.4], "#check", uv={d: [0, 0, 16, 4] for d in ("north", "south", "east", "west")})]})
    _json(os.path.join(bs, "race_board.json"), {"variants": {
        "facing=%s" % f: dict({"model": P + "race_board"}, **({"y": r} if r else {})) for f, r in ROT}})
    _json(os.path.join(models, "item/race_board.json"), {"parent": P + "race_board"})
    # A pole with a checkered flag, blown a little out of line.
    _json(os.path.join(models, "block/race_flag.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": P + "race_checker", "check": P + "race_checker", "pole": "minecraft:block/stripped_oak_log", "orange": "minecraft:block/orange_concrete"},
        "elements": [el([7.4, 0, 7.4], [8.6, 27, 8.6], "#pole"), el([6, 0, 6], [10, 1, 10], "#orange"), el([7, 27, 7], [9, 28.5, 9], "#orange"),
                     el([8.6, 17, 7.8], [15, 26, 8.2], "#check", uv={"north": [0, 0, 8, 10], "south": [0, 0, 8, 10]}),
                     dict(el([15, 17, 7.8], [21, 26, 8.2], "#check", uv={"north": [8, 0, 15, 10], "south": [8, 0, 15, 10]}),
                          rotation={"origin": [15, 20, 8], "axis": "y", "angle": 22.5})]})
    _json(os.path.join(bs, "race_flag.json"), {"variants": {"": [{"model": P + "race_flag", "y": r} if r else {"model": P + "race_flag"} for r in (0, 90)]}})
    for cup, body, on in (("race_cup", "minecraft:block/gold_block", "#check"), ("arena_cup", "minecraft:block/gold_block", "#red")):
        _json(os.path.join(models, "block/%s.json" % cup), {
            "parent": "minecraft:block/block",
            "textures": {"particle": body, "gold": body, "check": P + "race_checker", "red": "minecraft:block/red_concrete",
                         "base": "minecraft:block/polished_blackstone"},
            "elements": [el([4, 0, 4], [12, 2, 12], "#base"), el([5, 2, 5], [11, 3.4, 11], on), el([7, 3.4, 7], [9, 6, 9], "#gold"),
                         el([5.6, 6, 5.6], [10.4, 7.4, 10.4], "#gold"), el([4.6, 7.4, 4.6], [11.4, 12.6, 11.4], "#gold"),
                         el([4, 12.6, 4], [12, 14, 12], "#gold")]
                        + [el(a, b, "#gold") for a, b in (([2.4, 8, 7.4], [3.4, 12, 8.6]), ([12.6, 8, 7.4], [13.6, 12, 8.6]),
                                                         ([3.4, 11, 7.4], [4.6, 12, 8.6]), ([11.4, 11, 7.4], [12.6, 12, 8.6]),
                                                         ([3.4, 8, 7.4], [4.6, 9, 8.6]), ([11.4, 8, 7.4], [12.6, 9, 8.6]))]
                        + ([el([7.2, 8.6, 4.2], [8.8, 11, 4.6], "#red")] if cup == "arena_cup" else [])})
        _json(os.path.join(bs, cup + ".json"), {"variants": {"": {"model": P + cup}}})
        _json(os.path.join(models, "item/%s.json" % cup), {"parent": P + cup})


BLOCKS.append(race_blocks)


def icon_race_flag():
    from itemkit import Scene, Paint, Draw, Faces
    sc = Scene(k=2)
    def check(f, r):
        for y in range(f.h):
            for x in range(f.w):
                f.p(x, y, "#f0ece0" if (x // 5 + y // 5) % 2 else "#24222a")
    sc.box((-7, -12, -0.7), (1.4, 24, 1.4), Paint("#b08a58"))
    sc.box((-7.4, 11, -1.1), (2.2, 2, 2.2), Paint("#f08020"))
    sc.box((-5.6, 0, -0.3), (14, 10, 0.6), Faces(Paint("#d8d4c8"), front=Draw("#f0ece0", check)))
    return sc.render(yaw=20, pitch=14)


ICONS["race_flag"] = icon_race_flag


# ================================================================== output
def generate(assets, data, lang):
    tex = os.path.join(assets, "textures/block")
    models = os.path.join(assets, "models")
    bs = os.path.join(assets, "blockstates")
    for fn in BLOCKS:
        fn(tex, models, bs)
    for iid in ICONS:
        _json(os.path.join(models, "item", iid + ".json"),
              {"parent": "minecraft:item/generated", "textures": {"layer0": "%s:item/%s" % (MODID, iid)}})
    for b in SELF_DROPS:
        _json(os.path.join(data, MODID, "loot_table/blocks", b + ".json"), {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": "%s:%s" % (MODID, b)}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    _json(os.path.join(data, MODID, "loot_table/blocks/foundry_press.json"), {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": MODID + ":scrap", "functions": [
            {"function": "minecraft:set_count", "count": {"min": 6, "max": 12}}]}]}]})
    tag = os.path.join(data, "minecraft/tags/block/mineable/pickaxe.json")
    with open(tag) as fh:
        t = json.load(fh)
    t["values"] += ["%s:%s" % (MODID, b) for b in PICKAXE if "%s:%s" % (MODID, b) not in t["values"]]
    _json(tag, t)
    for rid, recipe in RECIPES.items():
        _json(os.path.join(data, MODID, "recipe", rid + ".json"), recipe)
    for k, v in NAMES.items():
        lang[k % MODID] = v
    lang.update(STRINGS)


def icons(assets):
    for name, fn in ICONS.items():
        fn().save(os.path.join(assets, "textures/item", name + ".png"))
    print("later: %d item icons" % len(ICONS))
