# Golem Garage: Player Guide

Version 0.38.0 for Minecraft 1.21.1 (NeoForge). By xTrip.

Build golems from parts. Every golem has five slots (head, torso, arms, legs and core), and every
part is a **shape** made from a **material**. Iron arms look like iron and gold legs look like gold, and each
material changes how strong, fast and tough that part is. Golems never die: they break down into an
item you can repair in a Garage you build yourself, where lasers fix them while you watch.

## The in-game manual

Every player gets a **Golem Engineer's Manual** the first time they join (craft another from a book and an iron
ingot). It has everything in this guide and more: a page for every part shape and every material with its exact
numbers, live 3D golems that turn on the page, crafting grids read from the game's own recipes, Garage diagrams,
and a search box. Hover any item to see it; items with a "Click to read" line open their own entry.

## Getting started (about 10 minutes)

1. **Craft a Golem Frame.** Cobblestone in a ring with redstone in the middle and the bottom-middle left empty:
   `CCC / CRC / C C`. Place it. You get a bare metal skeleton that follows you.
2. **Craft some parts.** The cheapest are stone. For example, Stub Legs are `MRM / M M` with M = cobblestone,
   R = redstone. Right-click the frame with a part to fit it. The part appears on the golem at once.
3. **Give it a core.** A Redstone Core (`·M· / MRM / ·M·`, R = redstone block) powers the golem. Without a core it
   works, but slowly.
4. **Right-click it with an empty hand** to open its panel. The Job tab is where you tell it what to do;
   the Body tab shows every part, its health and power.
5. **Upgrade.** Swap any part for a better shape or material at any time; the old part comes back to you with its
   wear intact.

Press **G** while looking at a golem or cub (or shift + right-click a golem with an empty hand) to pick it up as an
item, with everything it carries. The key can be changed in Controls.

## How a golem is put together

| Slot | What it decides |
|---|---|
| Head | How far it sees (and spots enemies), plus a little health. Shapes add light, sealing, or long sight. |
| Torso | Most of its health and how many stacks it carries. Shapes add smelting or sealing. |
| Arms | Damage and work speed. Shapes decide what jobs it can do (harvesting needs Scythes or Claws). |
| Legs | Speed, step height and knockback resistance. Shapes add climbing, wheels or treads. |
| Core | Power capacity and how it recharges. Its color is the color its eyes and core window glow. |

An empty slot shows a bare frame and works poorly (no legs: 30% slower; no arms: weak hits).
All five parts in one material is a **matched set**: +10% speed, 10% less wear, and Garage repairs 20% faster.


## Part shapes

Every shape can be made from any material. Numbers are for the shape itself; the material scales them.


### Head

| Shape | Stats | What it does | Recipe |
|---|---|---|---|
| Sentry Head | sight 16, health +4 | A sturdy all-round head. Good sight in every direction. | `MMM` / `MRM` / `·M·` (M = material, R = redstone) |
| Scope Head | sight 32, health +3 | A telescopic eye. Doubles sight range and spots hostiles early. | `MMM` / `MSM` / `·M·` (M = material, S = spyglass) |
| Lantern Head | sight 12, health +4 | Carries its own lantern. Lights up the ground around it as it walks. | `·L·` / `MMM` / `MRM` (M = material, L = lantern, R = redstone) |
| Visor Head | sight 14, health +6 | A sealed helmet. Rain and desert sand can't wear it down. | `MMM` / `MGM` / `·M·` (M = material, G = glass pane) |
| Turret Head | sight 18, health +4 | A head with a twin-barrel turret on top. Fires bolts at hostile mobs within 16 blocks. | `·C·` / `MMM` / `MRM` (M = material, C = crossbow, R = redstone) |

### Torso

| Shape | Stats | What it does | Recipe |
|---|---|---|---|
| Plated Chest | health +40, carries 9 | Heavy armor plating. The most health of any torso. | `M·M` / `MRM` / `MMM` (M = material, R = redstone) |
| Cargo Barrel | health +26, carries 27 | A banded barrel body. Carries 27 stacks. | `MMM` / `MBM` / `MMM` (M = material, B = barrel) |
| Sealed Hold | health +32, carries 18 | A pressurized tank with a porthole. Carries 18 stacks and keeps rain out. | `MMM` / `MKM` / `MMM` (M = material, K = bucket) |
| Furnace Chest | health +30, carries 9 | A working furnace. Smelts ores and food in its inventory using any fuel it carries. | `MMM` / `MFM` / `MMM` (M = material, F = furnace) |

### Arms

| Shape | Stats | What it does | Recipe |
|---|---|---|---|
| Golem Fists | damage 8, work 80% | Big block fists. Hit hard and knock enemies back. | `M·M` / `M·M` / `MRM` (M = material, R = redstone) |
| Grabber Claws | damage 5, work 120% | Three-fingered claws. Best at picking up items and hauling. | `M·M` / `MCM` / `M·M` (M = material, C = chain) |
| Hammer Arms | damage 12, work 70% | Heavy hammers. The strongest hits, and they strike every enemy nearby. | `MMM` / `MMM` / `R·R` (M = material, R = redstone) |
| Scythe Arms | damage 9, work 150% | Curved blades. Harvest crops three times faster and slice through groups. | `MMM` / `·RM` / `··M` (M = material, R = redstone) |
| Shield Arms | damage 5, work 70% | Arms with a riveted tower shield. Takes a third less damage and stops most arrows. | `MMM` / `MSM` / `·M·` (M = material, S = shield) |

### Legs

| Shape | Stats | What it does | Recipe |
|---|---|---|---|
| Stub Legs | speed 80%, knockback resist 60% | Short, wide legs. Slow, but very hard to knock back. | `MRM` / `M·M` (M = material, R = redstone) |
| Strider Legs | speed 110%, knockback resist 10% | Long piston legs. Fast, and step straight up full blocks. | `MPM` / `M·M` / `M·M` (M = material, P = piston) |
| Tread Legs | speed 92%, knockback resist 100% | Tank treads. Can't be knocked back, take no fall damage, and cross sand and mud. | `MMM` / `D·D` / `MMM` (M = material, D = dried kelp block) |
| Wheel Legs | speed 135%, knockback resist 20% | Big rubber wheels. The fastest legs on flat ground, but they can't jump. | `·M·` / `MDM` / `·M·` (M = material, D = dried kelp block) |
| Spider Legs | speed 100%, knockback resist 30% | Four jointed legs. Climbs straight up walls. | `M·M` / `MSM` / `M·M` (M = material, S = string) |

### Core

| Shape | Stats | What it does | Recipe |
|---|---|---|---|
| Redstone Core | power 150 | A redstone battery. Recharges at redstone blocks and burns redstone dust it carries. | `·M·` / `MRM` / `·M·` (M = material, R = redstone block) |
| Furnace Core | power 200 | Burns coal, charcoal or any fuel it carries to recharge. | `·M·` / `MCM` / `·M·` (M = material, C = coals) |
| Lightning Core | power 250 | Charges in rain and thunderstorms. A lightning strike fills it instantly. | `·M·` / `MLM` / `·M·` (M = material, L = lightning rod) |
| Solar Core | power 120 | A solar panel. Recharges in daylight under open sky. | `·M·` / `MDM` / `·M·` (M = material, D = daylight detector) |
| Medic Core | power 160 | A field medic's battery. Recharges at redstone blocks and slowly heals your golems and cubs nearby. | `·M·` / `MGM` / `·M·` (M = material, G = golden apple) |
| Soul Core | power 220 | A bound soul flame. Slowly recharges anywhere and mends the golem over time. | `·M·` / `MSM` / `·M·` (M = material, S = soul lantern) |

## Materials

Materials are matched by ingot tag, so any mod that adds the ingot works. A material only appears (in recipes and the Parts tab) when some installed mod provides it.

| Material | Tier | Ingredient | Usually from | Special |
|---|---|---|---|---|
| Stone | 0 | `#c:cobblestones` | Minecraft | durability x0.8, speed x0.9, power x0.8, work x0.9 |
| Copper | 1 | `#c:ingots/copper` | Minecraft | durability x0.9, Oxidizes, Conductive |
| Iron | 2 | `#c:ingots/iron` | Minecraft | - |
| Gold | 2 | `#c:ingots/gold` | Minecraft | durability x0.6, speed x1.08, power x1.5, work x1.3 |
| Steel | 3 | `#c:ingots/steel` | Golem Garage | durability x1.3 |
| Diamond | 4 | `#c:gems/diamond` | Minecraft | durability x1.5, Hardened |
| Netherite | 5 | `#c:ingots/netherite` | Minecraft | durability x1.4, speed x0.95, Fireproof, Hardened |
| Aluminum | 1 | `#c:ingots/aluminum` | All The Ores | durability x0.8, speed x1.1 |
| Tin | 1 | `#c:ingots/tin` | All The Ores | durability x0.85 |
| Zinc | 1 | `#c:ingots/zinc` | All The Ores | durability x0.85 |
| Lead | 2 | `#c:ingots/lead` | All The Ores | speed x0.9, Heavy |
| Nickel | 2 | `#c:ingots/nickel` | All The Ores | - |
| Silver | 2 | `#c:ingots/silver` | All The Ores | Smite |
| Bronze | 2 | `#c:ingots/bronze` | All The Ores / Silent Gear | durability x1.1 |
| Brass | 2 | `#c:ingots/brass` | All The Ores | work x1.1 |
| Constantan | 2 | `#c:ingots/constantan` | All The Ores | power x1.2 |
| Electrum | 2 | `#c:ingots/electrum` | All The Ores | power x1.4, Conductive |
| Invar | 3 | `#c:ingots/invar` | All The Ores | durability x1.25 |
| Platinum | 3 | `#c:ingots/platinum` | All The Ores | power x1.2 |
| Osmium | 3 | `#c:ingots/osmium` | All The Ores | durability x1.2, Heavy |
| Uranium | 3 | `#c:ingots/uranium` | All The Ores | Luminous |
| Signalum | 4 | `#c:ingots/signalum` | All The Ores | power x1.5, Conductive |
| Lumium | 4 | `#c:ingots/lumium` | All The Ores | Luminous |
| Iridium | 5 | `#c:ingots/iridium` | All The Ores | durability x1.3, Hardened |
| Enderium | 5 | `#c:ingots/enderium` | All The Ores | Ender |
| Allthemodium | 6 | `#c:ingots/allthemodium` | Allthemodium | durability x1.3, Fireproof |
| Vibranium | 7 | `#c:ingots/vibranium` | Allthemodium | durability x1.4, speed x1.1, Thorns |
| Unobtainium | 8 | `#c:ingots/unobtainium` | Allthemodium | durability x1.6, speed x1.15, power x1.3, Featherweight |
| Vibranium-Allthemodium Alloy | 8 | `#c:ingots/vibranium_allthemodium_alloy` | Allthemodium | durability x1.6, speed x1.1, Fireproof, Thorns |
| Unobtainium-Allthemodium Alloy | 9 | `#c:ingots/unobtainium_allthemodium_alloy` | Allthemodium | durability x1.8, speed x1.15, power x1.4, Fireproof, Featherweight |
| Unobtainium-Vibranium Alloy | 9 | `#c:ingots/unobtainium_vibranium_alloy` | Allthemodium | durability x1.8, speed x1.2, power x1.4, Thorns, Featherweight |
| Crimson Iron | 3 | `#c:ingots/crimson_iron` | Silent Gear | durability x1.1 |
| Crimson Steel | 4 | `#c:ingots/crimson_steel` | Silent Gear | durability x1.35, Fireproof |
| Azure Silver | 3 | `#c:ingots/azure_silver` | Silent Gear | Smite |
| Azure Electrum | 4 | `#c:ingots/azure_electrum` | Silent Gear | power x1.4, Conductive |
| Tyrian Steel | 5 | `#c:ingots/tyrian_steel` | Silent Gear | durability x1.5, Hardened |
| Blaze Gold | 3 | `#c:ingots/blaze_gold` | Silent Gear | power x1.3, work x1.2, Fireproof |

### Material traits

| Trait | Effect |
|---|---|
| Oxidizes | Slowly oxidizes (3% slower per stage). Wax with honeycomb; scrape with an axe. |
| Conductive | Each part adds 15% power capacity; recharging is 25% faster. |
| Hardened | 30% chance to ignore wear. |
| Fireproof | Three or more of these parts make the golem immune to fire and lava. |
| Heavy | +15% knockback resistance per part. |
| Smite | Arms of this material deal 50% more damage to undead. |
| Luminous | The golem gives off light. |
| Ender | Teleports to its owner when left more than 24 blocks behind while following. |
| Thorns | Reflects 8% of melee damage per part (up to 40%). |
| Featherweight | Legs walk on water (and lava if fireproof); no fall damage. |

### How tier scales a part

- Durability: (60 + 40 x tier) x material durability x slot (head 0.8, torso 1.2, arms 1.0, legs 1.0, core 0.9).
- Health from a part: shape health x (1 + 0.3 x tier).
- Armor: 0.8 x tier per part.
- Arm damage: shape damage + 1.5 x tier.
- Core power: shape power x (1 + 0.25 x tier) x material power.
- Head sight: shape sight + 2 x tier.

### Set bonuses

| Set | Needs | Bonus |
|---|---|---|
| Matched set | All five parts the same material | +10% speed, 10% less wear, Garage repair 20% faster |
| Garage kit | Three or more steel-family parts (Steel, Crimson Steel, Tyrian Steel) | Garage repair 20% faster |
| Desert kit | Visor Head + Sealed Hold + Tread Legs | Immune to all rain and sand wear |

## Wear, breaking and repair

Each part wears on its own. The golem's panel shows a durability bar per part, and cracks appear on
the part itself as it wears down.

- **What wears parts:** taking hits (a random part), landing hits (arms), walking (legs, 1 per 48 blocks),
  working (arms), using power (core), and being outdoors in rain or a desert (every part that isn't sealed).
- **Broken parts** stay fitted but look dark and spark. A broken head sees only 4 blocks, broken arms hit and
  work at 30%, broken legs move at half speed, a broken torso holds 9 stacks, and a broken core holds a quarter
  of its power.
- **Breakdown:** at zero health the golem breaks down into a Broken Golem item that goes to your inventory.
  Nothing is lost: parts, rules, inventory and links are all kept.

### Repairing

| How | What it does |
|---|---|
| Repair Kit (2 iron ingots + slime ball = 2 kits) | Right-click the golem: every part gets back a quarter of its durability, plus a quarter of health. |
| Repair Self rule | The golem uses Repair Kits from its own inventory. |
| Anvil | A loose part item repairs with its own material, like a tool. |
| Garage | Full repair of every part, all health, full power, and copper polished back to new. |

### Copper

Copper parts slowly turn exposed, weathered and oxidized, and get 3% slower per stage. Right-click
the golem with **honeycomb** to wax every copper part (no more aging), or with an **axe** to scrape one stage
off. A Garage repair polishes copper back to new.

## The Garage

A Garage is a sealed room you build from your own blocks, with a Garage Controller in one wall and
Laser Emitters in the ceiling. Put a broken golem in and the lasers repair it in about 2 minutes.

### Rules for the room

- **Inside:** 3 to 9 blocks wide and deep, 4 to 8 tall, fully enclosed.
- **Walls:** any planks, stone, stone bricks, bricks, copper block or deepslate bricks.
- **Floor and ceiling:** any solid block. Glowing blocks like sea lanterns in the ceiling are fine.
- **Controller:** in a side wall, touching the inside of the room.
- **Emitters:** 2 to 4 Laser or Steel Emitters set into the ceiling, above the room's air.

**Hold a Garage Controller** to see a see-through build plan: white for walls, blue-gray for floor and
ceiling, cyan for emitters, yellow for the controller, and red for anything in the way. Blocks disappear
from the plan as you place them, and a checklist in the corner counts what's left. Sneak + scroll changes
the room size (3x3, 5x5, 7x7 or 9x9). Place the controller first; the room extends the way you face.

Right-click the controller with an empty hand to check the room. It tells you what's wrong, or how
many emitters it found.

```
Top view, 5 x 5 inside:          Side view:
 W W W W W W W                     E     E     <- emitters in the ceiling
 W . . . . . W                  ================  ceiling
 C . . . . . W                    .  .  .  .  .   air, 4-8 tall
 W . . . . . W                    .  .  .  .  .
 W W W W W W W                  ================  floor
 C = controller, W = wall block
```

### Recipes

| Block | Recipe |
|---|---|
| Garage Controller | `ILI / ·R· / I·I` (I = iron ingot, L = lever, R = redstone) |
| Laser Emitter | glass pane + 2 iron ingots + redstone torch (shapeless) |
| Steel Emitter | Laser Emitter + steel ingot (shapeless). One in the ceiling repairs 20% faster. |
| Steel Ingot | 2 iron ingots + coal (shapeless) |

### Starting a repair

- **Set it down inside:** put a worn or broken golem in the middle of the Garage.
- **Repair slots:** right-click the controller and put up to four golems in. They go up one at a time.
- **On its own:** a golem on a job walks to your Garage when it's badly worn, if the Garage is within 48 blocks. Turn
  it off with "Go to the Garage when hurt" under **More options**.

**Cost:** one unit of each damaged part's own material. Iron parts need iron ingots, gold parts need gold
ingots, a stone part needs cobblestone, and so on. 3 Scrap stand in for any one that's missing. Put them in the row under
the repair slots, or in any chest within 6 blocks of the controller. The screen says what's still missing.

**What you see:** the golem rides a lift platform up to the middle of the room and turns slowly while
every emitter fires a pulsing beam that sweeps up and down it. Sparks fly and a scanning ring climbs
its body. Then it lowers and steps off fully repaired, at full power. Breaking a wall pauses the
repair until you fix it. Breaking the controller drops the golem back as an item.

## Power

The core sets how much power the golem holds. It uses a little standing still, more while moving, and
one point per hit or task. At zero power it moves at 40% speed and its eyes dim and flicker.

**To charge any golem, do either of these. No rules needed:**

- **Right-click it** with redstone, coal or charcoal. Four fill it; so does one redstone or coal block. It only takes
  what it needs.
- **Put a redstone block near it.** Golems within 4 blocks charge by themselves, empty to full in 20 seconds, and one
  below 20% walks to a redstone block within 12 blocks. The block isn't used up.

Cores also charge in their own way:

| Core | Also charges by |
|---|---|
| Redstone Core, Medic Core | Redstone it carries (each is a quarter; a block fills it). |
| Furnace Core | Any fuel it carries (coal = 80). |
| Lightning Core | Rain and storms; a lightning strike fills it completely and doesn't hurt the golem. |
| Solar Core | Daylight under open sky, 2 a second. |
| Soul Core | Slowly, anywhere. It mends the golem's health too. |

## Jobs: telling a golem what to do

Right-click your golem with an empty hand. The **Job** tab opens with nine pictures. Click one and it starts:

| Job | What it does |
|---|---|
| Follow me | stays by your side (every new golem starts like this) |
| Guard | holds a spot and fights monsters that come near |
| Stay | stands in one spot and waits |
| Farm | harvests ripe crops, replants them, puts the harvest in a chest (needs Scythe Arms or Grabber Claws) |
| Haul | carries things to a chest: from another chest, or whatever lies on the ground |
| Fish | fishes at the nearest water and puts the catch in a chest |
| Bees | takes glass bottles or shears from a chest nearby and empties full hives; takes combs out of modded hives |
| Trade | takes what the villagers around it buy from a chest, sells it, and brings back emeralds |
| Medic | fixes your other golems with Repair Kits, which it fetches from a chest |

It works where it's standing when you pick the job, and uses the nearest chest. You don't have to set anything else.
On a job it also charges itself, uses a Repair Kit it carries when it's badly worn, and empties its pockets.

### Pointing

Look at a golem and press **O** (or click **Point at something** on the Job tab), then right-click:

| Right-click | It will |
|---|---|
| a field | farm there |
| a chest, barrel or other storage | put things there |
| water | fish there |
| a beehive, bee nest or modded hive | look after those bees |
| the ground | guard that spot (a golem with a job moves its work there) |
| a Golem Dock | sleep there at night |
| a Garage Controller | come there when a part breaks |
| anything, while sneaking | follow you |

**Modded beehives.** Beekeepers work on Productive Bees hives: point at the hive or its expansion box. They bring the combs and
anything else the bees made to a chest, no tools needed, and fill honey bottles too if they have glass bottles. Bottles, sponges
and bee cages you put in the hive stay there. Hives from other mods work if they count as beehives in the game's own block tag;
pack makers can add the rest to the `golemgarage:beehives` block tag.

The words under the crosshair say what it will do before you click. It works up to 32 blocks away. Left-click cancels.

On the Job tab, **Show it** next to a place does the same for just that place, such as the chest to take from. The x
forgets it, and the golem goes back to the nearest chest.

### Switches and area

- **Protect me** (Follow me): fights whatever attacks you. With Fight monsters off too, it never fights at all.
- **Fight monsters**: attacks monsters that come near.
- **Pick up items**: collects items lying around.
- **Go home at night**: sleeps on the Golem Dock in its area, or waits at its spot if there's none.
- **Walk around** (Guard): patrols instead of standing still.
- **Stay with me** (Medic): follows you and fixes golems near you. Off, it works around one spot.
- **Area**: small, medium or large; 6, 12 or 20 blocks from its spot.

Pick a golem up and put it down more than 64 blocks away, and it starts its job again at the new place. A
**Rule Card** copies a job from one golem to another, and `/golemgarage job <golem> <job>` sets one from the chat.

### If something's wrong

The Job tab says so in plain words at the bottom right, such as "Stuck: no chest or storage nearby". It tries again
every few seconds, so put the chest down and it carries on.

## Getting better at a job

A golem gets better at whatever it does. Every job has its own experience and five levels: Beginner, Apprentice, Skilled, Expert
and Master. Each level makes it 12% faster at that job and adds to its reward:

| Job | Each level | Later |
|---|---|---|
| Follow me (Bodyguard) | 5% more damage, takes 4% less | Master: you take less damage while it fights beside you |
| Guard | 6% more damage, sees 2 blocks further | Master: heals itself between fights |
| Farm | 8% chance of an extra crop | Skilled: harvests all around. Expert: helps crops grow. Master: reaches further with scythes |
| Haul | one more stack at a time | Expert: draws in items within 6 blocks |
| Fish | 10% chance of two catches, better luck | Master: no more junk |
| Bees | one more honeycomb, 15% chance to save the bottle | Master: honey and honeycomb from the same hive |
| Trade | 8% chance of an extra emerald | Master: villagers run out of trades less often |
| Medic | Repair Kits do 25% more, 12% chance to keep the kit | Master: patches up every golem within reach |

One golem can master every job, and it never forgets one. The marks on each job button show its level; point at the bar beside
the job's name for the details. There's an advancement for the first Master of each job, and a legendary one for a single golem
that masters all eight. `jobXpPercent` in the server settings makes it faster or slower.

## Writing your own rules

Nobody needs this for the jobs above. Click **More options** on the Job tab, then **Edit its rules**. Each one reads like
a sentence: "When **its power is below 20%** -> **recharge at a redstone block**, unless **...**". Click any colored
part to choose from a list with explanations; click a yellow number to raise it, right-click to lower it, or scroll.
Arrows move rules up and down, x deletes, and Undo puts back your last change. **Examples** load a ready-made set.
Rules are checked top to bottom twice a second; the first one that's true runs. If none apply, the golem follows you.

The list starts with the steps of the job it has now, and it keeps that job: you only change how it does it. "Undo
changes" puts the normal job back. Rules use places marked with the Golem Linker.

### Triggers

| Trigger | True when |
|---|---|
| always | always |
| health below % / power below % | the golem is low |
| a part below % / a part is broken | any part is worn or broken |
| owner within / owner beyond | you are closer or farther than N blocks |
| owner attacked | something hurt you in the last 10 seconds |
| hostile within | a hostile mob is within N blocks (and within sight) |
| away from post | it is more than N blocks from its post |
| crop ready within | a ripe crop is within N blocks |
| chest A has / chest A below | linked chest A holds at least / fewer than N items |
| chest B full | linked chest B has no room |
| inventory full / inventory empty | the golem's own inventory |
| day / sunset / night, raining, thunderstorm | the time and weather |
| redstone on / redstone off | a redstone signal at the golem or its post |
| outside its area | it has left the work area marked with the Linker |
| items on the ground | there is an item nearby it can pick up |
| a golem is damaged | one of your golems within 16 blocks is below 70% health or has a part below 50% |

### Actions

| Action | Does |
|---|---|
| follow owner | walks with you |
| go to post | walks to its post and stays |
| wait N s | stands still for N seconds (a more important rule can interrupt it) |
| stroll | wanders around its post |
| attack hostile / defend owner | fights the nearest hostile, or whatever hurt you |
| take from chest A / deposit to chest B | moves items between its linked chests |
| take from chest / deposit to chest | the same with the nearest storage block within 8 blocks |
| pick up items | collects dropped items (Grabber Claws reach twice as far) |
| harvest crops | harvests ripe wheat, carrots, potatoes, beetroot, nether wart, pumpkins and melons and replants them; needs Scythe Arms (3x3 at a time) or Grabber Claws |
| recharge | walks to a redstone block and charges |
| repair self | uses a Repair Kit from its inventory |
| repair other golems | walks to a damaged golem of yours and uses a Repair Kit it carries |
| go to Garage | walks into its linked Garage for a full repair |
| emit redstone | powers a Golem Signal Plate it stands on |
| give to a golem | hands its items to the nearest of your golems with room (within 12 blocks) |
| patrol its area | walks between random spots inside its work area |
| rest at its dock | walks onto its Golem Dock and rests there, slowly recharging and healing |

### Examples

| Example | Rules |
|---|---|
| Follower | defend owner when attacked; otherwise follow |
| Guard | attack hostiles within 10; defend owner; return to post; otherwise wait |
| Hauler | recharge when low; full: deposit to chest B; chest A has items: take from A; empty: go to post; otherwise deposit to B |
| Harvester | recharge when low; full: deposit to nearest chest; crops ready: harvest; otherwise pick up items |
| Medic | broken part or health below 50: go to Garage; worn part: repair self; otherwise follow |
| Night guard | recharge when low; attack hostiles within 8; at night go to post; otherwise follow |

### When a rule can't run

If an action can't run, the panel says why ("Stuck: no path to chest B", "chest A is empty",
"needs Scythe Arms or Grabber Claws to harvest"). If the same rule fails five times in a row, the golem stops
running rules, follows you, and says it's taking a break. It tries again after 30 seconds, or at once when you edit its rules. The panel also keeps
a log of its last ten activities. Repeated work has a short pause built in, shorter for faster arms.

## Golem Linker

The Linker (`··A / ·S· / S··`, A = amethyst shard, S = stick) tells golems where things are when you write your own rules. Jobs don't need it:
point at places instead.

1. **Shift + right-click the air** to choose a mode: Post, Chest A, Chest B, Garage, Area corner 1, Area corner 2,
   Home or Group.
2. **Right-click a block** to mark it. Any block that stores items works for Chest A and Chest B; Garage needs a
   Garage Controller; Post and the area corners mark the spot you click.
3. **Right-click a golem** to give it every mark on the Linker. Shift + right-click a golem with the Linker clears
   its links.

**Right-click the air** to open the controller's screen. Your golems nearby are on the left and the links of the one you
pick are on the right. The x beside a link clears that one; **Clear all links** clears them all. The colored keys choose what
to mark next, and Forget drops the marks the Linker holds.

While you hold a Linker, every golem's links and work
areas show as colored outlines, along with the marks the Linker is holding.

## Golem Dock and groups

- **Golem Dock** (`CRC / III`, C = copper ingot, R = redstone block, I = iron ingot): a charging pad that gives a golem
  a home. Put it in a golem's work area and turn on **Go home at night**, or point the golem at it. (With your own
  rules: link it with the Linker in Home mode and use "rest at its dock"). On the dock it slowly recharges and heals, and the pad lights up.
- **Groups:** put the Linker in Group mode, shift + scroll to pick a group from 1 to 9, and right-click golems to add
  them (shift + right-click takes one out). In a grouped golem's own rules, "Copy to group" saves its rules and gives a
  copy to every one of your golems in that group.

## Work areas, teamwork and storage

- **Work areas:** mark two corners with the Linker (Area corner 1 and 2) and link the golem. It then only strolls,
  fights, picks up items and harvests inside that area. Pair "outside its area" with "patrol its area" to bring it
  back if it wanders.
- **Teamwork:** "give to a golem" walks to the nearest of your golems with room and hands over its items, a stack at
  a time. A harvester that never leaves its field can feed a hauler that does the walking. Golems that are giving
  items themselves are skipped, so items never bounce back and forth.
- **Any storage:** chest actions use the standard item storage of whatever block they point at: chests, barrels,
  shulker boxes, hoppers, drawers, crates, Create vaults, and storage-system interfaces from other mods.

## Upgrade modules

Every golem has **two module sockets**. Craft a Module Casing (`ICI / CRC / ICI`, I = iron ingot, C = copper ingot,
R = redstone; makes 2), then combine it with the items below. Right-click a golem with a module to install it; take
it out again from the Modules row of the golem's Body tab. A golem can't hold two of the same module, and modules
stay in the golem when you pick it up.

| Module | Casing plus | Effect |
|---|---|---|
| Magnet | compass, redstone | pulls dropped items within 6 blocks into its inventory |
| Lamp | glowstone | lights up everything around it |
| Speed | sugar, feather | moves 20% faster |
| Storage | chest | carries 9 more stacks (up to 36) |
| Plating | iron block | +6 armor, +10% knockback resistance |
| Regeneration | glistering melon slice | heals 1 health every 4 seconds |
| Self-Repair | Repair Kit, diamond | slowly mends worn parts, a little every 30 seconds |

## Golem Signal Plate

`IRI` (iron ingot, redstone, iron ingot). A plate that outputs a redstone signal while a golem
running "emit redstone" stands on it. Golems can open doors, ring bells, or tell your machines a job is done.

## Blueprints

Book + redstone + paper. Use an empty blueprint on a golem to record its five parts (shape and material) and
its rules. Use the written blueprint on any golem to rebuild it: matching parts are taken from your inventory and
fitted, the replaced parts come back to you, and the rules are copied.

## Other things you can do to a golem

| Hold | Right-click the golem to |
|---|---|
| A part | fit it (the old part comes back) |
| Repair Kit | repair a quarter of every part |
| Honeycomb / Axe | wax copper parts / scrape oxidation |
| Vines / Shears | drape it in vines like the iron golems of old / trim them |
| Name tag | name it (the name is kept when picked up and shown in its panel) |
| Golem Linker | link it to its post, chests, Garage and work area |
| Dye | paint its trim that color |
| Water bucket | wash the paint off |
| A module | install it in a free socket |
| Blueprint | record or rebuild its build |

## Cubs

Cubs are tiny chibi golems: big head, big eyes, a little leaf sprout. They follow you and carry
things, and they can't be hurt. They come with you through teleports, portals and dimension changes, and so do golems
that are following you.

- **Craft:** slime ball + chest + redstone (shapeless). Comes in pink; dye it any of 16 colors by right-clicking
  with a dye.
- **Stay:** right-click with an empty hand and it sits and stays, like a cat or dog. Again, and it follows. A staying cub
  isn't brought along when you teleport; `/golemgarage cubs` calls every cub to you.
- **Storage and wardrobe:** sneak + right-click with an empty hand to open its wardrobe and 9 pocket slots, or right-click
  while holding an item to hand it over.
- **Outfits:** right-click a cub with an outfit piece to put it on, or use the wardrobe's head, body and accessory
  slots. Three pieces of one style make a matching set, and the cub shows it off with its own sparkles. Outfits go
  back to you if the cub grows into a golem.
- **Item magnet:** it picks up items dropped within 3 blocks of it. Right-click with a feather to turn this off or on.
- **Personality:** it hops along behind you, blinks, tilts its head, sits when you crouch next to it, dozes off
  with little "z"s when you stand still for a while, and jumps around with hearts when you come back after being away.
- **Pick up:** look at it and press G. It keeps its items and name.
- **Growing up:** feed it three golem parts for different slots and it grows into a full golem with those parts,
  your ownership and its storage.

### Outfits

| Style | Pieces |
|---|---|
| Cool | Backwards Cap, Headphones, Cool Shades, Leather Jacket, Cozy Hoodie, Tiny Backpack |
| Goth | Witch Hat, Lace Dress, Spiked Collar, Vampire Cape, Bat Wings |
| Cute | Bunny Ears, Big Bow, Frog Hat, Flower Crown, Strawberry Dress, Bee Costume, Angel Wings, Cozy Scarf |
| Fancy | Royal Crown, Space Helmet, Dapper Tuxedo, Gold Monocle, Rocket Jetpack |

Every piece is crafted from a few everyday items (wool, leather, dyes, feathers and so on); JEI and the manual show
each recipe.

## The Foundry story

On your first day in a world, smoke rises near you. Follow it, dig out the buried golem, patch him with scrap and
redstone, and Rusty is yours. He holds a **Field Radio** that points to five signals, one after another: the Relay, a
lost convoy, Mara's lab, a graveyard of Titans and the Foundry. Play the Black Box at each.

The Foundry's **Foreman** builds golems while you fight it. The four presses in the corners feed its armor (it takes
40% of normal damage while any still stand) and make its golems. Break all four, then hit it while it reels.

## Fighting

Golems wind up before they swing and can block; Shield Arms block half of what comes from the front. When a target has
a hit or two left they use a finishing move:

| Arms | Finisher |
|---|---|
| Golem Fists | Uppercut that launches the target |
| Grabber Claws | Grabs the target and throws it |
| Hammer Arms | Ground slam that hurts everything close |
| Scythe Arms | Full spin with both blades |
| Shield Arms | Shield bash that dazes |

## Diaries, scars and friends

The **Diary** tab in a golem's panel lists what it has been through, its friends and its rivals. A golem that nearly
breaks down keeps a scar. Friends and rivals both hit 10% harder when the other is within 12 blocks.

## Crews

Set golems to a group with the Golem Linker, then choose that group on a **Crew Board**. The board gives each of them
a role (farmer, hauler, guard or resting) and changes roles as work comes up. Put a chest or barrel within 4 blocks of
the board. Golems that leave the group go back to their own rules.

## The Colossus

Use a **Link Core** with three of your golems within 10 blocks (four or more parts each) and they join into a giant you
ride: left click punches, right click stomps, Z fires a beam. It has 4 minutes of power. Sneak + use takes it apart.

## The car lift

A finished Garage at least 5 x 5 inside can hold cars. Right-click the controller, open **Cars** and install the lift
(12 iron, 2 pistons, 4 redstone).

1. Choose one of the four rigs.
2. Build it piece by piece: frame, engine, wheels, body. It stands on the lift as you go, and whatever is missing is
   missing there too.
3. Roll it out through the door, or park it. Up to three stay inside.

Engines are stock, V8 (faster, thirstier) or nitro (fastest, thirstiest). Wheels are stock, slicks (quicker), off-road (climbs higher
steps) or spiked (rams harder). Rigs you already have can go on the lift to swap parts, bolt on gadgets or get painted:
**Paint** has every color for free, for all four rigs. Parts
come from the supply row, chests within 6 blocks and your inventory, and the x gives a part back.

## The Parts Fabricator

Right-click it, pick a part, a material and how many, and press **Make**. It uses material from its slots and your
inventory, and you can take material back out at any time. **Nonstop** keeps making the part while a hopper or golem feeds it.

## The Scrap Run

Some mornings a rival crew dares you to join the Scrap Run, an unofficial race across a wasteland in a world of its own.
Click **Race** in the chat to go, or **No thanks**. You can also go from a rival garage's boss or a Race Board.

- There's no road. Follow the red smoke from one flare to the next, any way you like, twice round.
- Wrecks, bones and junk lie about everywhere. Steer round them.
- All three crews race you. Hold jump for nitro if your rig has it. Nobody gets hurt there.
- Your rig comes along if it's within 16 blocks. If not, you get a loaner.
- First place takes 16 emeralds and a Race Cup, second 6, third 2, once a day.
- Afterwards you and your rig go back to where you were. `/golemgarage scraprun leave` takes you home early.
- Server owners can turn the morning invitations off with `racewayInvites`.

## Rival garages

The **Rust Vultures**, **Chrome Saints** and **Dune Rats** visit some mornings once you have two golems. Talk to the
boss (the one with the name) to trade, race or duel for 8 emeralds each. Winning, losing with grace and trading raise
your standing. At 40 they are friends: they send two golems each when you're raided and sell Link Cores. Insulting or
hitting them lowers it. At -30 they become your raiders.

## Races and cups

- **Race Board and Race Flags:** use flags on the board, place three or more in driving order, sit in a rig and start.
  Up to 9 laps, 3 rivals and a stake of 32 emeralds each. Rivals out of sight keep racing.
- **Arena cups:** right-click an Arena Bell. Up to eight golems enter, rivals fill the draw to four, and you can bet for
  30 seconds. Losing golems are repaired. Sneak + right-click still rings a quick bout.

## Multiplayer

Golems and cubs belong to the player who placed them. Other players can't open, edit, link, paint or pick them up
unless the server allows it (`othersCanEdit`, `othersCanPickUp`); operators can always edit. The server can also cap
how many golems each player has out.

## Commands

`/golemgarage` (or `/gg`). Name a golem by its name, its number in the list, or `all`.

| Command | Who | What it does |
|---|---|---|
| list | everyone | your golems: where they are, health, power and what they're doing |
| find &lt;golem&gt; | everyone | where it is, how far and which way; loaded golems glow for 10 seconds |
| cubs | everyone | brings all your cubs to you and searches the world for lost ones (shares the recall cooldown) |
| recall &lt;golem&gt; | everyone | brings it to you, even from unloaded areas or another dimension (60 s cooldown) |
| rename &lt;golem&gt; &lt;name&gt; | everyone | renames it |
| job &lt;golem&gt; &lt;job&gt; | everyone | follow, guard, stay, farm, haul, fish, bees, trade, medic or custom (its own rules) |
| stop / resume &lt;golem&gt; | everyone | pauses its jobs / starts them again |
| give &lt;players&gt; golem &lt;material&gt; [preset] | operators | a ready-built golem; presets: standard, guard, hauler, harvester, medic, night_guard |
| give &lt;players&gt; cub [color] | operators | a cub in any dye color |
| repair &lt;golems&gt; | operators | full repair, health and power |
| owner &lt;golems&gt; &lt;player&gt; | operators | hands golems to another player |
| story &lt;0-6&gt; | operators | jumps your Foundry story to a chapter |
| rival &lt;1-3&gt; | operators | calls a rival garage: 1 Vultures, 2 Saints, 3 Rats |
| count | operators | golems on the server, by owner |
| purge &lt;player&gt; | operators | removes all of a player's golems, even unloaded ones |
| debug &lt;golem&gt; | operators | parts, links, rules and recent activity |

## Settings

`golemgarage-server.toml` (per world, in `serverconfig`):

| Setting | Default | What it does |
|---|---|---|
| repairSeconds | 120 | how long a Garage repair takes |
| costPerPart | 1 | material the Garage charges per damaged part (0 = free) |
| wearMultiplier | 1.0 | part wear (0 turns wear off) |
| weatherWear | true | rain and desert sand wear unsealed parts |
| copperAging | true | copper parts oxidize |
| powerDrainMultiplier | 1.0 | how fast golems use power (0 = never run out) |
| maxGolemsPerPlayer | 0 | golems one player can have out (0 = no limit) |
| maxGolemsPerChunk | 0 | golems allowed in one chunk (0 = no limit) |
| workRangeFromOwner | 0 | jobs pause while the owner is offline or further away than this (0 = always work) |
| othersCanPickUp | false | other players may pick up your golems and cubs |
| othersCanEdit | false | other players may open, edit and link your golems |
| playerDamage | PVP | whether golems fight players: NEVER, PVP (only when PvP is on) or ALWAYS; never their owner |
| killsCountAsOwner | false | monsters killed by a golem drop XP and player-only loot as if the owner killed them |
| harvestNeedsMobGriefing | false | harvesting follows the mobGriefing game rule |
| itemDespawnMinutes | 0 | minutes a dropped golem or cub item lasts (0 = forever) |
| disabledActions | [] | jobs golems can't use, such as `harvest_crops` |
| disabledModules | [] | modules that can't be installed (installed ones stop working) |
| disabledShapes | [] | part shapes that can't be fitted |
| blockedMaterials | [] | materials whose parts can't be fitted |
| materialStats | [] | per-material multipliers, e.g. `"diamond;durability=2;speed=0.9"` (health, durability, speed, power, work, damage) |
| magnetRange | 3 | how far a cub's item magnet reaches (0 = off) |
| maxCubsPerPlayer | 0 | cubs one player can have out (0 = no limit) |
| giveManualOnJoin | true | new players get the manual |
| story | true | the Foundry story: the buried golem and the radio signals |
| rivals | true | rival garages visit |
| companionsTeleport | true | cubs and following golems teleport and change dimension with their owner |
| playerCommands | true | players can use the /golemgarage player commands |
| recallCooldownSeconds | 60 | wait between recalls (operators skip it) |

`golemgarage-client.toml`: `showGaragePlan` (the Garage build plan), `showStatusIcons` (icons over golems that are
stopped, stuck, out of power or have a broken part) and `golemVolume` (0 to 100: golem and cub sound volume, on top of
the Friendly Creatures slider).

## For modpack makers

- **Datapack materials:** a file at `data/<pack>/golem_material/<id>.json` adds a golem material: an item tag, a tier,
  a built-in material to borrow the look from, a tint color, and optional stat multipliers and traits. Every part shape
  can then be crafted from it with the usual patterns, and the Garage repairs it with the same item. See
  `docs/examples/mythril_pack` for a working example.
- **Item tags:** `golemgarage:golem_parts` (and `golem_parts/head`, `torso`, `arms`, `legs`, `core`), `modules`,
  `outfits` (and `outfits/cool`, `goth`, `cute`, `fancy`), `golems`, `cubs`, `garage_blocks` and `tools`.
- **Quest rewards:** `/golemgarage give <player> golem <material> <preset>` hands out a ready-built golem.

## Sounds, advancements and helper mods

- **Sounds:** soft footsteps (feet, wheels or treads), a quiet whirr while working, gentle beeps, and hurt, attack and
  breakdown sounds; the Garage hums, zaps and chimes; cubs chirp. Golem sounds fade out within 12 blocks and get
  quieter when many golems are close together, so a busy base stays calm. All have subtitles.
- **Advancements:** a Golem Garage tab with 60 goals, from placing your first golem to dressing a cub in a matching
  set and having a golem take down a Warden.
- **JEI:** part materials, golem builds and cub colors each show separately, every item has an info page, and the
  Garage Controller shows Garage Repair recipes.
- **Jade:** look at a golem for its power, what it's doing and its most worn part; look at a cub for its color and
  outfit. All of them show their owner.

## Optional mods

Nothing extra is needed. When these are installed, their metals become golem materials automatically:

- **All The Ores** (and any mod with the same ingot tags): aluminum, tin, zinc, lead, nickel, silver, bronze, brass,
  constantan, electrum, invar, platinum, osmium, uranium, signalum, lumium, iridium, enderium.
- **Allthemodium:** allthemodium, vibranium, unobtainium and their three alloys, the strongest materials.
- **Silent Gear:** crimson iron, crimson steel, azure silver, azure electrum, tyrian steel, blaze gold, bronze.

A golem with parts from a mod that is later removed keeps them; they work as iron until the mod returns.

## Messages you may see

| Message | Meaning |
|---|---|
| Your golem broke down. Repair it in a Garage. | It reached zero health. |
| Your golem's ... broke. | One part reached zero durability. |
| The Garage needs 2 more Iron Ingot | Bring those materials (inventory, adjacent chest or the golem's inventory). |
| This golem belongs to someone else. | Only its owner (or an operator) can change or pick it up. |
| You already have N golems out | The server limits golems per player; pick one up first. |
| The Garage isn't built correctly. | Right-click the controller empty-handed to see what's wrong. |
| Stuck: ... / Stopped: ... | A rule can't run; the reason follows. |
| Cub is growing: 2 / 3 | Feed it one more part for a different slot. |

