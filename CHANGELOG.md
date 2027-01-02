# Changelog

Golem Garage for Minecraft 1.21.1 (NeoForge). By xTrip.

## 0.38.0

### New: modded beehives
- **Beekeeper golems work on Productive Bees hives.** Point a golem at a hive or its expansion box and it takes the combs, and
  anything else the bees made, to a chest. It doesn't need any tools for that.
- It still fills honey bottles or shears honeycomb when a hive is full, if it has glass bottles or shears.
- Glass bottles, sponges and bee cages you put in a hive stay there.
- Golems wait for a few items before they walk over, so they don't run back and forth for every comb.
- Hives from other mods work too if they use the game's own beehive tag. Pack makers can add any others to the
  `golemgarage:beehives` block tag.

### Fixed
- Golems no longer mistake a modded hive for a chest when they look for somewhere to put things.

## 0.37.0

### New: the Scrap Run
- **The race is now an unofficial run across open wasteland.** There's no road. Follow the red smoke from flare to flare, any way
  you like, twice round.
- It's a new place to race in: dusty skies, flats and mesas, old wheel ruts, truck wrecks, junk heaps, burning drums, pikes, giant
  ribcages, rock arches, a camp for the crowd, and a gate of scrap with a horned skull on it.
- Rivals pick their way across it too, and there's far more room to overtake.
- The loaner is a beaten-up Interceptor.
- The command is `/golemgarage scraprun`. The old `raceway` one still works.

### New: paint shop
- **Every vehicle can be recolored in the Garage.** Put it on the car lift, press **Paint** and pick any color. It's free, and you
  can go back to factory paint whenever you like.
- The color wears like real paint, with rust and bare metal showing through. It stays on when you pack or park the rig.
- Packed rigs show their paint in your inventory.

### Changed: cars
- **All four rigs look like they've been through it.** Faded paint, rust, dust, panels that don't match, and repairs on top of repairs.
- **The Interceptor is black now**: sooty paint, rusted-out sills and the last of an old red stripe. Its body takes black dye instead of red.
- Each one has its own extras: horned skulls, tusks, spikes, chains, bolted plates, roll cages, scaffolding, fuel drums, spare
  tyres, pikes and torn flags.
- Inside there's a skull for a gear knob, a patched dash, loose wires and bars on the windows.
- Race numbers are painted on by hand.
- Wheels throw up dust in the colour of the ground.

### Changed: buildings
- **All four garage styles are rougher.** Patched walls, spikes, chains, stakes, flags and a skull over the front. Each style also
  has its own details, like a lookout and truck exhausts on the Wasteland garage and a scrap rampart on the Showroom.
- Ruined garages are built out of scrap and timber, and scrapyards have pikes, burning drums and sometimes old bones. This goes
  for newly explored land.
- The places in the story got the same treatment.

## 0.36.0

### New: cars you really sit in
- **All four rigs are rebuilt from scratch**, inside and out: round wheels, sloping bonnets, glass, mirrors, lamps, exhausts and
  a lot of small detail. They're bigger too, so a person fits.
- **You sit behind the wheel** with your hands on it, in a proper seat with a roof over you. The steering wheel turns, your arms
  follow it, and the dials show your real speed and fuel. There's a small golem on the dash that nods along.
- A second player or a cub rides beside you. Golems ride on the back, two side by side.
- Each engine and set of wheels looks different on the car.
- Spray paint covers the whole car now, with flames licking back from the nose.

### New: driving
- Cars gather speed, coast and brake instead of starting and stopping at once. Steering eases over and springs back, and they
  turn tighter when slow. The Juggernaut can turn on the spot.
- The body leans in corners, dips when you brake and follows the slope of the ground. Front wheels steer and brake lights work.
- Your view turns with the car and opens up a little with speed. The camera sits further back from outside. The FOV Effects and
  Distortion Effects settings turn the camera movement down.
- You get out beside your door.

### New: golems get better at their jobs
- Every job has its own experience, from **Beginner** to **Master**. Each level makes a golem 12% faster at that job and adds to
  its reward:
  - Fishers land two catches at once and get better luck. Masters never reel in junk.
  - Farmers bring in extra crops, harvest whole patches at once, and help young crops grow.
  - Haulers move more stacks at a time and draw in items around them.
  - Beekeepers get more honeycomb and use fewer bottles.
  - Traders talk villagers into extra emeralds.
  - Medics get more out of each Repair Kit and sometimes keep it.
  - Guards and bodyguards hit harder. Master guards heal between fights, and a Master bodyguard protects you.
- **One golem can master every job**, and it never forgets one.
- The Job tab shows its level in each job. Point at the bar to see what it can do.
- **Nine new advancements:** one for the first Master of each job, and a legendary one for a golem that masters them all.
- `jobXpPercent` in the server settings makes learning faster or slower.

### Changed
- Fishing is quicker from the start.

## 0.35.0

### New: the repair bay
- Right-click a finished Garage's controller and put up to **four worn golems** in the slots. They go up on the lift one at a
  time and are fixed by themselves.
- Or just set a golem down in the middle of the Garage.
- Pay with ingots or **Scrap**: 3 Scrap stand in for any ingot that's missing. Put them in the row below the slots or in any
  chest within 6 blocks. The screen says what's still missing.
- Golems on a job walk to your Garage on their own when they're badly worn. You can switch that off for each golem.

### New: build cars
- Add a **car lift** to any Garage at least 5 x 5 inside, for 12 iron, 2 pistons and 4 redstone.
- Build any of the four rigs piece by piece: frame, engine, wheels, body. The car stands on the lift as you work, and a missing
  wheel, engine or body is missing there too.
- New parts: V8 and nitro engines, and slick, off-road and spiked wheels.
- Put a rig you already have on the lift to swap its parts, add gadgets or paint it. Park up to three more inside.

### New: the Badlands Raceway
- Some mornings a rival crew dares you to a race. Accept, and you're taken to a badlands circuit in a world of its own, with
  your rig if it's close by or a loaner if it isn't.
- Two laps against all three crews. First place takes 16 emeralds and a Race Cup, once a day. Then you're brought back to
  where you were.
- You can also go from a rival garage's boss or a Race Board. `/golemgarage raceway leave` takes you home early, and
  `racewayInvites` in the config turns the morning dares off.

### New: the Golem Linker is a controller
- It's a handheld controller now, and you see it in your hand.
- Right-click the air to open its screen: pick a golem, see its links, clear one with the x or all of them at once.

### New: Parts Fabricator screen
- Pick the part, the material and how many, then press Make. It no longer starts on a sentry head by itself.
- Material can be taken back out at any time.

### New: cubs can stay
- Right-click a cub with an empty hand and it sits and stays, like a cat or dog. Again, and it follows.
- Its pockets and wardrobe are now on sneak + right-click. Press G to pick it up.

### Changed
- Look at a golem, cub or rig to see its owner's name.
- **Advanced is now More options**: a few plain switches, and a button to edit the steps of the golem's job. Golems can have up
  to 12 rules.
- Rigs being driven no longer get stuck on each other.

### Fixed
- Editing a golem's rules made it drop its job and follow you. It keeps its job now.
- Grass, flowers and other small things on the floor no longer stop a Garage from working.
- Right-clicking a chest with the Golem Linker marks it instead of opening it.
- The Garage Radio went quiet after a few songs. It keeps playing until you switch it off.

## 0.34.1

### Fixed
- **Auto Build no longer refuses to start because of a flower.** Flowers, tall flowers, saplings, mushrooms and snow are
  cleared like grass, and drop as items. Planted crops still stop it, so it never flattens a farm.

## 0.34.0

Telling a golem what to do is simple now. Pick a job, point at a place, done.

### New: jobs instead of rules
- Right-click a golem and pick from nine pictures: **Follow me, Guard, Stay, Farm, Haul, Fish, Bees, Trade, Medic**.
- One click is enough. It works where it's standing and uses the nearest chest.
- On a job, a golem charges itself, uses a Repair Kit it carries when it's worn, and empties its own pockets.
- **Medic** is new: it fixes your other golems with Repair Kits, and gets the kits from a chest.
- Beekeepers get their own glass bottles or shears from a chest. Traders take only what the villagers want and bring
  back the emeralds. Haulers empty everything in one trip.
- The panel says what's wrong in plain words, like "no chest or storage nearby".

### New: point and click
- Look at a golem, press **O**, and right-click a field, chest, water, beehive, dock or the ground. It gets to work there.
- The words under the crosshair tell you what it will do. Sneak + right-click means "follow me". Works up to 32 blocks away.
- "Show it" buttons on the Job tab do the same for one place, such as the chest to take from.

### New: a few switches
- Protect me, Fight monsters, Pick up items, Go home at night, Walk around, Stay with me, and a small, medium or large area.

### Changed
- The rule editor is behind the **Advanced** button. **Golems with rules you wrote keep running them.**
- The Aggressive, Peaceful and Guard modes are gone. Golems using them now have the Follow me job with matching switches.
- `/golemgarage mode` is now `/golemgarage job`.
- Rule Cards, blueprints and "Copy to group" copy the job too.
- The Status tab is called Body. The Golem Linker is only needed for your own rules.
- The manual and guide are rewritten around jobs.

## 0.33.1

Cubs and golems don't get lost any more.

### Fixed
- **Cubs come with you through /rtp, /home, portals and dimension changes.** They used to be left behind.
- **Golems that are following you come too.** Golems with a job, a post or a crew stay where they are.
- A cub or following golem that gets left behind anyway, for example when you fly off on an elytra, is brought back,
  even from an area that isn't loaded.

### New
- **Cubs you already lost come back.** The first time a world loads with this version, it searches the world for them.
- `/golemgarage cubs` calls all your cubs and searches again (60 second cooldown, shared with recall).
- Server setting `companionsTeleport` (on by default).

## 0.33.0

New buildings and a new screen for the Golem Garage.

### New: garages look like real buildings
- Every style has a proper shape now: corner posts, a foundation, and frames around windows and doors.
- **Wasteland:** patched scrap iron under a sloping roof, with a water tank, tyres, spikes and a string of bulbs.
- **Showroom:** white cladding, a deep roof edge with light strips, and an entrance canopy.
- **Bunker:** buttresses, battlements, sandbags, a blast hood, searchlights and a turning radar.
- **Barn:** a shingled barn roof with a hayloft, a cupola and a golem weather vane that swings in the wind.
- Each style has its own sign colors. Finished garages in your world change by themselves; nothing needs rebuilding.
- If something is built right on top of a Wasteland or Barn garage, it keeps a flat roof.

### New: the Garage screen
- A 3D model of your garage that you can drag to turn. It changes as you change the size or style.
- Styles are picked from little buildings, and **you can restyle a finished garage** with one click.
- Size sliders, and a bar for each kind of block showing what you have and what's short.
- A Garage page: the golem being repaired and the time left, repair speed, power, and showcase golems.

### Changed
- Auto Build fits Garage Doors in the doorway if you carry a full set (always in creative). Otherwise it's walled up as
  before.

## 0.32.1

Charging golems now just works.

### Easier
- **Right-click any golem with redstone, coal or charcoal to charge it.** Four fill it, or one block. It only takes
  what it needs.
- **Any golem within 4 blocks of a redstone block charges by itself**, empty to full in 20 seconds, with no rule.
- A golem below 20% power walks to a redstone block within 12 blocks on its own, in every mode.
- When a golem runs out of power, it tells you what to do.

### Fixed
- **Solar and Soul Cores didn't charge on most golems.** Only about 1 in 20 ever did. Solar is also twice as fast now.
- Bigger golems stopped just out of reach of redstone blocks, docks and chests and stood there.
- The recharge rule did nothing unless the golem was in Rules mode. Golems now charge in every mode.

## 0.32.0

The biggest update so far: a story, better fights, golems with memories, crews, a giant you can drive, rival garages,
races, arena cups and music.

### New: the Foundry story
- Smoke rises near you on your first day, or the first time you load an existing world. Dig out the buried golem, fix him, and Rusty is yours.
- His Field Radio leads to five places, each with a tape to play, and ends at the Foundry.
- The Foreman boss builds golems during the fight. Break its four presses to stop it.

### New: fighting with weight
- Golems wind up, swing, block and lean into it. Each kind of arms has its own finishing move.
- Rogue golems lose arms and plating as you hit them, and the pieces fly off.

### New: golems remember
- Every golem has a name and a Diary tab: first day, big fights, breakdowns, road trips and ranks.
- Close calls leave scars you can see. Golems make friends and rivals, and fight harder near them.

### New: crews and the Colossus
- Crew Board: a group of golems shares farming, hauling and guarding with no rules to write.
- Link Core: three golems lock together into a Colossus 7 blocks tall that you drive. It punches, stomps and
  fires a beam.

### New: rival garages
- The Rust Vultures, Chrome Saints and Dune Rats visit to trade, race and duel.
- They remember how you treat them. Friends send help against raiders; enemies are the raiders.

### New: races and arena cups
- Race Board and Race Flags: lay out your own track, set laps, rivals and stake, and win a Race Cup.
- The Arena Bell now opens a menu. Cups take up to eight golems, with betting, a league table and an Arena Cup for
  the winner. Sneak + right-click still rings a quick bout.

### New: sound
- Four tapes for the Garage Radio, and a theme for the Foreman fight.
- Golems talk, with a different voice for each personality.

### Fixed
- **Rigs could launch or kill nearby mobs when they loaded in**, and sometimes crash the game.
- Golems picking up items could stop just short of one and stand there. They now take the last step, and skip items
  they can't get to.
- Golems nearby no longer join in someone else's arena bout.
- Boss health bars show for everyone near the fight, whenever they arrive.
- Rank chevrons no longer cover a golem's name.
- Fake players from other mods no longer cause an error when they log in.

### Also
- 33 automatic in-game tests (18 before). New manual pages and advancements for everything above.
- Spanish, German and Chinese texts for all of it. The in-game manual itself is still in English.

## 0.31.0

A full check of the mod's code, with every fix below covered by an automatic in-game test or checked in the game.

### Fixed: golems
- **Rank and personality bonuses kept stacking.** They were added again every second, so a Brave Elite golem's
  attack went from 10 to 66 in seven seconds, and health and speed drifted too, until its next repair or wear reset
  them. Each bonus now counts once. High-rank golems will feel weaker than before: this is their intended strength.
- **Armor was ignored for the final hit.** A golem broke down if the raw hit was bigger than its health, even when
  its armor would have stopped most of it.
- The golem panel shows the real attack and speed, with rank, personality and modules counted.
- The panel called every veteran "Tireless", even fighters that had earned "Brawler".
- **Stopped golems try again** every 30 seconds instead of staying stopped until you edit their rules. Golems with
  linked places wait there instead of wandering off to follow you.
- Selling to villagers used up two of the villager's stock per trade. It now uses one.
- Golems no longer load a blast furnace with food or a smoker with ore, which jammed it. They pick a furnace that
  can cook what they carry.
- Golems fishing, beekeeping and smelting stay within their carry limit, and skip spots they can't walk to.
- Named golems and cubs show their name as items, and names from an anvil stick when you place them.
- Feeding a cub a second part for the same slot gives the first one back instead of destroying it.
- Cubs sit on a golem's shoulders whichever way it faces.

### Fixed: rigs
- **Riders sit in their seats whichever way the rig faces.** Seats didn't turn with the rig, so everyone aboard
  slid off to the side in a corner.
- **Other players can't take your rig.** Anyone with a map could send your rig scavenging, and it came back as
  theirs. Sending it off, parking it and packing it up now need you, a trusted friend or an operator.
- **Scavenging trips come back where they left**, not on the roof, and the salvage barrel only goes in an empty
  space. It used to replace whatever block was beside the rig.
- Fuelling a rig with a lava bucket gives the bucket back. Rigs keep their name when packed or sent on a trip.
- Recalling a golem that's aboard a rig works.

### Fixed: worlds and servers
- **Raids no longer start over and over when the clock is stopped at night** (daylight cycle off).
- **Dust storms and duels don't carry over into the next world you open.** A storm could blow for hours in a new
  world. The recall cooldown could also lock for hours after a restart.
- Walking away from a raid no longer counts as winning it, and leftover raiders despawn once you're far away
  instead of staying in the world forever.
- Duels end at a quarter of the loser's real health, with armor counted.
- Less server load: golems with no hives, water or furnaces in range searched thousands of blocks every tick, and
  rallied armies found a new path every tick.

## 0.30.0

### Changed
- **The Garage build outline is off by default.** It shows while you hold a Garage Controller nearby; to keep it
  up while you build, switch it on in the Garage Planner (Plan: Shown). Controllers you place start with it off.
- **Ruined garages no longer show an outline** while you explore. This includes ones already in your world:
  every controller from before 0.30 starts with its outline hidden (switch it back on in the Planner if you
  want it).

## 0.29.0

### Changed
- **Every hand-made item icon redone** as a small 3D model at 32x32, in the same 3/4 view, light and outline as
  the part and golem icons: the steel ingot, scrap, tyre, repair kit, both blueprints, the rule card, Golem
  Linker, manual, Golem Tablet, all eight modules (bigger, clearer symbols), the war horn (now copper, to match
  its recipe), jerry can, both medals, solar panel, Cub Charger, the seven rig upgrades and gadgets, the garage
  door and all six spray cans. The old 16x16 drawings are gone.

## 0.28.0

### Added
- **Rank capes**: Veteran golems wear a short olive cape, Elite a long red one with a chevron, and Legends a
  purple cape with gold trim and a crest. Capes flap out behind when the golem moves.
- **Visible wear**: worn parts now show dents, and badly worn parts show bare-metal scrapes, on top of the cracks.
- **Garage style props**: the Showroom's car sits on a two-post lift that slowly raises it, with a red tool
  cabinet and pegboard in a corner; the Barn gets stacked crates and swinging lanterns from the rafters; the
  Bunker gets two searchlights sweeping the yard from its roof.
- **JEI pages** for the Parts Fabricator (every shape in every material, with the cost) and the Scrap Burner
  (every fuel, its total FE, rate and burn time, plus lava).
- **Translations**: Spanish, German and Simplified Chinese for every name, message and screen. (The manual's
  pages are still in English.)
- Drawn inventory icons for the Solar Panel and Cub Charger.

### Tested
- A dedicated server with two players: both see each other's golems, capes and rigs; rig gadget keys (harpoon,
  spikes, headlights) work from a remote client; dust storms reach both clients.

## 0.27.0

### Added
- **Rig gadgets**, fitted by using them on a rig and worked with keys while you drive (change them in Controls):
  - **Harpoon** (Z): fires where you look, up to 24 blocks, and drags the first mob it hits back to the rig.
  - **Smoke Dispenser** (V): a thick cloud behind the rig that blinds and slows mobs and makes them lose you.
  - **Spike Dropper** (B): a row of spike strips across the road behind you. Mobs and raiders' rigs that cross
    them are slowed and hurt; you, your golems, Cubs and your own rigs roll over safely. They rust away after
    30 seconds.
  - **Roof Rack** (R): nine slots of storage that anyone aboard can open. The load stays when you pack the rig up.
  - **Headlights** (H): switch the lights and their new beams on or off.
- **Jerry Can**: fill it at a Scrap Burner from the lava tank or the fuel slot, then pour it into a rig. A full
  can fills a rig from empty.
- **Garage decorations**: tyre stacks (add or take tyres one at a time), oil drums in red, blue and rust (light
  one for a burn barrel), the Garage Workbench (a crafting table), a Chain Hoist, and glowing neon signs (Open,
  Garage, Scrap) that switch on and off.
- **Trophies**: Junk Titans drop their head for your wall. A golem that reaches Legend earns a **Legend Medal**,
  and every fifth arena win earns an **Arena Medal**, both engraved with the golem's name.

## 0.26.0

### Added
- **Golem Arena**: place an **Arena Bell** and ring it with two golems within 6 blocks. They spar under two boss
  bars until one drops to a quarter of its health. Nobody breaks down. The winner earns 40 experience and an
  arena win (shown on its stats), and the loser still earns 15. A bout with no winner after a minute is a draw.
- **Garage Blueprint**: sneak + use it on a Garage Controller to copy that Garage's size and style. Use it on
  another controller to give it the same plan, or on the ground to place a controller from your inventory
  and start building straight away.
- **Scavenging trips**: use a map on a rig with golems aboard. It drives off into the wasteland and comes back
  a couple of minutes later where it left, with a worn crew, some experience and a barrel of salvage. More
  crew means a bigger haul; a Juggernaut brings back more and an Interceptor comes back sooner.
- **Paintable rigs**: six spray cans (flames, hazard, rust, camo, chrome, tiger). A water bucket washes the
  paint off.
- **Dust storms**: some clear days, a storm blows through deserts, badlands and savannas. It brings tan fog
  and blowing sand, pushes rigs around, and wears out golems three times as fast. Turn them off with the
  `dustStorms` setting, or start one with `/gg storm <seconds>`.
- **New golem jobs**: fish, collect honey from full hives, smelt at a furnace, and trade with villagers.

### Fixed
- Maps, spray cans and water buckets reach a rig even when a golem riding it is in the way.

## 0.25.0

### Added
- **Power runs things now**:
  - The **Garage** takes FE into its controller and repairs at **double speed** while powered (40 FE/t).
  - The **Parts Fabricator** welds twice as fast with power (20 FE/t).
  - **Scrap Battery**: stores 1,000,000 FE, takes power on every side and sends it out of its front plug at up to
    4,000 FE/t. A five-bar gauge on its sides shows the charge, a comparator reads it, and it keeps its charge
    when broken.
  - **Cub Charger**: a powered pad that heals Cubs within 5 blocks and gives them the treat bonus.
- **Golem drivers**: put a golem in a rig and get out. The golem drives and follows you a few car lengths back,
  so several rigs make a convoy. Sneak + right-click the rig with an empty hand to park it or send it on again.
  A golem gunner makes the Juggernaut's cannon reload much faster.
- **Rig sounds**: an engine start, a V8 burble that rises with speed (deep for the Juggernaut, high for the
  Interceptor), the Skimmer's fan, a nitro whoosh, a cannon boom and a horn.
- **Showcase stats**: look at a golem on a showcase shelf to see its name, rank, experience, personality and
  parts.

### Changed
- Showcase golems are smaller so they fit their shelves.

### Fixed
- The Wind Turbine's mast is solid: it needs three clear blocks above it, and breaking any part removes it all.

## 0.24.0

### Added
- **Garage Showcase**: in the Garage Planner, open the showcase and put golem items in its slots. Each golem
  stands on a trophy shelf down the side walls of the finished Garage, in miniature under a warm spotlight,
  turning gently, with its name (and rank chevrons) on the shelf edge. Slots scale with the room: 1 in a
  3 x 3 Garage, 2 at 5 x 5, 4 at 7 x 7 and 6 at 9 x 9. Locked slots show a padlock. Breaking the controller
  drops the golems.
- **Garage styles**, picked in the Planner before building:
  - **Wasteland**: the classic rusty iron, no windows.
  - **Showroom**: clean painted steel and a checkered floor, with big windows on every wall and a glass roof so
    you can see in.
  - **Bunker**: blast concrete, dark riveted steel and sandbags, with slit windows under the roof.
  - **Barn**: red boards with white trim and plank floors, with two windows down each side.
  Each style plans its own windows (light blue in the plan), the Planner counts the glass it needs, auto build
  places it, and the transformed Garage takes that style's look. Creative builds use each style's own blocks.
- New controllers start in the style you last picked.

## 0.23.0

### Added
- **Garage Planner**: right-click a Garage Controller to open it.
  - Set the room's inside **width** (3 to 9), **depth** (3 to 9) and **height** (4 to 8). The plan in the world
    redraws at the new size straight away.
  - Shows what the Garage will be (Scrap Shack, Workshop or Industrial Bay) and how many wall blocks, floor and
    roof blocks and emitters it still needs, against what you carry.
  - **Auto Build**: when you carry everything and nothing is in the way, the controller builds the room itself.
    Beams of light shoot out to each new block with sparks and rising building sounds: floor first, then the walls
    course by course, the roof, and the emitters last, finishing with a burst of fireworks as the Garage
    transforms. It uses the blocks you carry most of (garage wall blocks for walls, any solid block for floor and
    roof, steel emitters first). Grass and flowers in the room are cleared; anything else in the way has to be
    moved first. Free in creative. Breaking the controller mid-build gives back the unused blocks.
  - **Plan: Shown / Hidden** toggle.
- 5-wide plans now include a third emitter, so a 5 x 5 room is a Workshop.
- Advancement: Instant Garage.

### Changed
- The build plan **stays in the world** after you place the controller, without holding anything, until you
  hide it in the Planner or the Garage is finished.
- A controller takes the size you previewed (sneak + scroll) when you place it.
- Sneak + right-click the controller with an empty hand checks the room in chat (plain right-click opens the
  Planner).

## 0.22.0

### Added
- **Power generators**, all making Forge Energy (FE):
  - **Solar Panel**: up to 40 FE/t under open sky, following the sun. Less in rain, nothing at night.
  - **Wind Turbine**: a scrap windmill on a lattice mast whose rotor spins up with the wind. 6 FE/t near sea level
    up to 70 FE/t high up, more in rain and storms. Blocks around the rotor steal its wind.
  - **Scrap Burner**: burns any furnace fuel (60 FE/t) or lava (120 FE/t), with its own screen showing the fuel
    slot, an animated lava tank and an energy gauge. Lava buckets can be poured in by hand.
- **Pipe and cable support**: every generator pushes power into whatever it touches, and pipes can pull energy
  from any side. The Scrap Burner also takes fuel and lava from pipes and gives back empty buckets. Tested with
  Grim Pipe Industries energy pipes (set the pipe end at the generator to Input with the Reaper Wrench).
- **Three new rigs**, each with its own model, handling and recipe:
  - **Interceptor**: low, red and fast, with a blower and a rear wing. Hold jump to charge the **nitro**, let go
    to fire it.
  - **Juggernaut**: a tracked tank with thick armour, a heavy ram, tracks that climb 1.5 blocks and a **cannon**
    that shells hostile mobs while anyone rides it.
  - **Swamp Skimmer**: a hovercraft with a caged fan that runs over water as easily as land.
- Rig items are now little 3D models of the rig in your inventory and hand.
- Raiders sometimes come in Interceptors, and a Junk Titan's convoy brings a Juggernaut. Scrapyard wrecks can be
  any of the four rigs.
- Jade shows what a generator is making and holding.
- Advancements: Power Up and Motor Pool.
- Manual pages for the generators and the new rigs.

### Changed
- The War Rig looks better: an open-top cab with a mesh windscreen guard (you can see out while driving), wheel
  arches, chrome hubcaps, a roof light bar, wing mirrors, a bull bar and tail lights. Wheels on every rig now
  have hubcaps.
- The original rig is now called the War Rig.
- Golem screen: the rank and traits no longer run under the Mode button, and the link buttons fit their labels.
- Golem Tablet: taller rows so the status line isn't clipped, a scroll bar for long lists, "1 golem" instead of
  "1 golems", and clearer radar markers (you in cyan with a facing tick, the selected golem ringed in white).
- Manual: long entry titles are squeezed to fit the list instead of being cut off, and several pages were
  tightened so they no longer spill a line or two onto the next page.
- The Golem Dock's readout uses readable numbers (45.2k FE).

### Fixed
- Raider rigs' turrets could pick the raiders' own golems as targets.

## 0.21.0

### Added
- **Fast-charging docks:** the Golem Dock now takes Forge Energy from other mods' cables and generators and stores
  up to 100,000 FE. A golem resting on a charged dock charges five times as fast and heals four times as fast.
  Right-click the dock to see how much it holds.
- **Garage Radio:** a battered boombox that plays the music disc songs on shuffle. Right-click to switch it on or
  off, sneak + right-click to skip. Cubs dance to it.
- **Golem personalities:** every golem is born Cheerful, Grumpy, Lazy, Brave or Curious. Each shows in little idle
  moments and nudges one stat. Shown on the Status tab and in Jade.
- **Trusted players:** `/gg trust <player>` lets a friend open, edit, link and pick up your golems and cubs.
  `/gg untrust <player>` takes it back, and `/gg trust` lists who you trust.
- **In-game settings:** Mods, Golem Garage, Config opens a settings screen for every option.
- **Tips for new players:** a one-time tip at key moments: the first part, first golem, first breakdown, first Cub
  and first raid. Server owners can turn them off with `hints`.
- **FTB Quests chapter** for modpacks, with 16 quests, in `docs/compat/ftbquests`.

### Changed
- Performance: golems and Cubs spread their periodic work across ticks, and following golems keep their path
  instead of re-pathing every half second. With 200 golems following one player, the slowest ticks were cut in half.

## 0.20.0

### Added
- **Seasonal outfits:** three new Cub sets. **Spooky** (glowing pumpkin head, ghost sheet, candy bag), **Winter**
  (Santa hat, snowflake sweater, earmuffs) and **Summer** (straw sun hat, swim ring, heart shades). A full set gives
  off its own particles: soul flames, snowflakes or splashes.
- **Shoulder rides:** idle Cubs now and then climb onto one of your golems and ride on its shoulder, two per golem.
  Crouch near them to call them down.
- **Treats:** give a Cub a cookie, berries or a honey bottle for a happy spin, hearts, and 2 extra blocks of magnet
  reach for 5 minutes.
- **Emotes:** Cubs wave when you look straight at them and dance next to a playing jukebox.
- **Cub Bed:** craft one from wool and wooden slabs. At night Cubs walk to a free bed within 16 blocks and sleep
  there until morning.
- New manual pages for all of it.

## 0.19.0

### Added
- **Garage tiers:** Scrap Shack, **Workshop** (5 x 5 inside and 3 emitters, repairs a quarter faster) and
  **Industrial Bay** (7 x 7 inside, 4 emitters with 2 steel, repairs half again as fast). The neon sign shows the
  tier, and the controller tells you what the next tier needs.
- **Parts Fabricator:** a workbench with an animated robot arm that welds golem parts from one material. Pick the
  part with sneak + right-click (it hovers as a hologram), feed it by hand, hopper or golem, and take the part out
  by hand or with a hopper underneath.
- **Spray Cans:** six custom finishes for golems: flames, hazard stripes, rust, camo, chrome and tiger stripes. A
  water bucket washes them off.
- **Golem Tablet:** a radar map and list of all your golems with health, rank and status. Recall, stop or restart
  any of them, or watch through a nearby golem's eyes (sneak to stop).
- Advancements: Custom Job and Eye in the Sky.

## 0.18.0

### Added
- **Veterancy:** golems earn experience from work and fights and rise through five ranks (Rookie, Seasoned,
  Veteran, Elite, Legend), gaining 5% health and damage per rank. At Veteran they gain a trait from how they've
  spent their life: **Brawler** (+15% damage) for fighters, **Tireless** (a third less power) for workers. Legends
  are **Unbreakable** (parts wear half as fast). Experience stays with the golem through pick-up and repairs.
- Rank chevrons float over ranked golems' heads up close (red for Legends). Rank, progress and traits show on the
  Status tab and in Jade, and the owner hears about every promotion.
- **War Horn:** command every golem within 48 blocks: **Rally** to you, **Hold** a spot, or **Charge** what you're
  looking at. Sneak + use changes the call.
- **New parts:** **Turret Head** (fires bolts at hostiles within 16 blocks), **Shield Arms** (a third less damage
  and stops most arrows) and **Medic Core** (heals your golems and cubs nearby, recharges at redstone).
- No friendly fire: your golems, turrets and rigs never hurt you, each other or your cubs.
- Advancements: Old Rusty, Living Legend and Sound the Horn.

## 0.17.0

### Added
- **Raider convoys:** once you have 3 golems, rogue golems may raid you at nightfall. A horn and a title warn
  you which way they're coming from. A rusted rig drives them in, drops them off, and they march on your base
  to attack your golems, cubs, villagers and you. A bar counts them down; stragglers leave at dawn.
- Raids grow with your base, up to 12 raiders. From 12 golems, a raid can bring a **Junk Titan**: a giant rogue
  boss with a health bar and a big hoard of loot.
- Rogues drop scrap and parts. An empty raiders' rig can be claimed by right-clicking it.
- Your golems, turrets and rams treat rogue golems as hostile.
- Advancements: Road Warrior, Scavenger, Hold the Line and Titan Fall.
- Settings: `raids`, `raidChance`, `raidMinGolems`, `titanMinGolems`. Command: `/golemgarage raid <player> [titan]`.

## 0.16.0

### Added
- **Scrapyards** in plains, savannas, deserts, badlands and taigas: churned ground, junk heaps, a battered anvil,
  tyre stacks and a salvage barrel. Sometimes there's a wrecked rig you can refuel and repair.
- **Abandoned garages:** ruined Garages with a stuck roller door, their controller and one emitter. Their crates
  always hold a broken golem. Patch the walls and roof, add an emitter, and the Garage works again.
- Salvage crates hold scrap, tyres, loose parts (sometimes rare materials), broken golems, rig upgrades, rule
  cards, coal and repair kits.
- **Rule Cards:** punch a golem's rules onto a card and load them into other golems. Copy a card by crafting it
  with blank cards. Sneak + use in the air to wipe it.
- **generateWastelandFinds** server setting, and the `golemgarage:has_wasteland_finds` biome tag for packs.

## 0.15.0

### Added
- **Wasteland Rig:** a drivable wasteland car built from scrap, the same car that idles in the Garage.
  - W/S drive, A/D steer. A second player rides shotgun, and a golem or cub rides on the back deck.
  - Runs on any furnace fuel and only crawls when the tank is empty. The engine shakes the body, the wheels roll,
    the stacks smoke and it kicks up dust at speed.
  - Upgrades, fitted by right-clicking: **Spiked Ram** (hits mobs hard at speed), **Rig Plating** (armour) and
    **Rig Turret** (fires at hostile mobs while a golem rides along).
  - Use a Golem Linker on it to load or unload your golems and cubs.
  - Repair it with iron, scrap or repair kits, or park it in a finished Garage.
  - Sneak + right-click with an empty hand packs it into an item that keeps its fuel, damage and upgrades.
- **Scrap** and **Tyres**, the rig's building materials.
- A new **Wasteland** chapter in the manual.

## 0.14.0

### Added
- **A wasteland car** in every transformed Garage that's 5 x 5 or bigger, parked against a side wall facing
  the door. It has a spiked ram, a supercharger with a spinning belt pulley, a roll cage, side pipes, twin
  smoke stacks, a spare tyre and a jerry can. It idles: the body shakes on its springs, the headlights flicker,
  the stacks puff smoke, and every few seconds it backfires flames out of its side pipes.
- **Moving parts:**
  - A hoist trolley rolls back and forth along the roof beam, wheels turning and hook swinging. During a repair
    it parks over the lift.
  - Three meshing gears turn high on the wall, next to a pressure gauge with a twitching needle.
  - An exhaust fan spins on the controller wall.
  - A bench grinder on the workbench spins up every few seconds and throws sparks, with sound.

### Changed
- **Much rustier:** walls, plates and pillars are rusted and streaked again, and the floor is stained with oil
  and tyre marks.
- Glows (lasers, lanterns, headlights) no longer blank out windows behind them at night.

## 0.13.0

### Changed
- **The transformed Garage is bright inside, day or night.** It hangs invisible light blocks under the roof
  by the lanterns and over the lift, so the room, the golems and you are all properly lit. They're taken down
  again if the room is broken or the controller removed.
- **Cleaner, planned look inside and out:**
  - Steel pillars at the ends of every wall and every third block.
  - Inside walls: a hazard kick plate along the floor, ribbed steel sheet, a brick band and bolted plates
    with vents under the roof.
  - Sealed concrete floor with a drain grate in each corner, and rafters across the plank roof.
  - Outside: rusty corner pillars, warm weathered sheet metal and a hazard band at the base.
  - Window and door openings get clean steel frames.
- Lanterns glow with a soft, flickering warm halo.

## 0.12.0

### Added
- **The Garage transforms when it's complete**, like a formed multiblock. Rusty panels sweep across every wall,
  floor and ceiling face, starting at the controller, and the blocks you built with disappear behind a
  wasteland workshop:
  - Inside: rusty corrugated sheets, grimy brick and bolted plates, a hazard-striped kick plate, a dark plank
    roof with a hoist beam over the lift, and an oily concrete floor with drain grates.
  - Outside: a weathered metal shell with hazard bands, a rusty roof lined with spikes, and a smoking exhaust
    stack (it smokes harder during a repair).
  - Props: a workbench with a vice, torch and lantern, a stack of tyres, oil drums, jerry cans and loose chains.
  - Sparks and smoke while it transforms, and the clank of it being bolted together.
  - Windows, doors, emitters and the controller keep their own look. Break any block of the room and it goes
    straight back to how you built it.
- The outside sign is now fire-orange neon on a rusty scrap-metal board.

## 0.11.0

### Changed
- **New Garage repair show:** the emitters now fire crackling, forking laser bolts in short bursts, taking turns,
  each in its own colour (red-orange, electric blue, hot pink, amber). Steel Emitters fire fatter bolts.
  - The lens glows as it charges, and each hit flashes, with sparks, crits and glowing embers spraying off.
  - Smoke drifts up off the golem, which shudders with every shot.
  - The golem hangs from two hoist chains while it's on the lift.
  - Each emitter makes its laser sound when it fires.
- A finished Garage has four lanterns hanging on chains from the roof, gently swaying.

## 0.10.0

### Added
- **The Garage looks like a real garage once it's complete:**
  - A neon **GOLEM GARAGE** sign flickers on outside, above the controller. It shows OPEN, or the repair's
    progress while it works.
  - A status panel inside, above the controller, shows READY or a progress bar.
  - Yellow bay lines on the floor and a hazard-striped ring around the lift pad.
  - The emitters glow brighter.
  - Amber warning lights spin inside and on the sign during a repair.
- **Garage Door:** a roller door. Place several side by side and stacked to make one big door that opens and
  closes together. It rolls up by itself for golems and cubs, with redstone, or when you right-click it
  (right-click again to let it close). It counts as Garage wall, open or shut. Iron, an iron trapdoor and
  redstone make 4.
- **Garage Window:** steel-framed glass so you can watch the repairs. Four glass and an iron nugget make 4.
- Any glass block or pane now works in Garage walls, and glass works in the roof for a skylight. Concrete,
  smooth stone, polished andesite and iron blocks also work as walls now.
- The build plan marks a doorway in the back wall (orange) for a Garage Door.

### Fixed
- Cubs no longer bunch up in one spot. Each cub keeps its own spot around you, wanders a little when you
  stand still, and bumps into other cubs instead of passing through them. When they teleport to catch up,
  they land on a free spot near you instead of all on top of you. They still never push players.

## 0.9.0

### Added
- **Simple modes** for when you don't want to write rules. Click **Mode** on the golem's Status tab, or use
  `/golemgarage mode <golem> <mode>`:
  - **Aggressive:** follows you and attacks every hostile mob within 12 blocks.
  - **Peaceful:** follows you and never attacks anything, even if it's hit.
  - **Guard:** follows you and only fights mobs that attack you.
  - **Rules:** runs its rules (the default).
  Any mode but Rules overrides the rules completely; switch back and they run again. The mode shows in Jade.
- **golemVolume** client setting (0 to 100) to turn golem and cub sounds down further.

### Changed
- **Softer, calmer golem sounds:** gentle thuds instead of clanks, rounder beeps, a quiet whirr while working, and
  lower volumes overall. Golem sounds now fade out within 12 blocks.
- **Crowds stay quiet:** when lots of golems are close together, each sound plays quieter, and repeats are skipped
  once a few nearby golems have just made the same kind of sound. Ambient beeps come less often.

## 0.8.0

### Added
- **Commands:** `/golemgarage` (or `/gg`). Pick a golem by its name, its number in the list, or `all`.
  - For everyone: `list` (where your golems are, their health, power and what they're doing), `find` (distance
    and direction; the golem glows for 10 seconds), `recall` (brings a golem to you, even from unloaded areas
    or another dimension), `rename`, `stop` and `resume`.
  - For operators: `give` (ready-built golems by material and preset, cubs by color), `repair`, `owner` (hand
    golems to another player), `count`, `purge` (remove a player's golems, even unloaded ones) and `debug`.
- **Golem Dock:** a craftable charging pad. Link it with the Golem Linker's new Home mode and use the new
  "rest at its dock" job: the golem walks home, slowly recharges and heals, and the pad lights up.
- **Groups:** the Linker's new Group mode. Shift + scroll picks a group from 1 to 9, and right-clicking golems
  adds them. "Copy to group" in the Rules tab gives every golem in the group the same rules. The group shows
  in the golem's panel, in Jade and in `/golemgarage list`.
- **Custom materials from datapacks:** a small file adds a new golem material with its own tint, stats and
  traits. Every part can be crafted from it and the Garage repairs it. An example pack is included.
- **Item tags** for parts (and each part slot), modules, outfits (and each style), golems, cubs, Garage blocks
  and tools, for modpack recipes and quests.
- **New settings:**
  - Most golems per chunk.
  - Golems pause their jobs while their owner is offline or far away.
  - Whether golems fight players: never, only with PvP on, or always. They never fight their owner.
  - Golem kills can drop XP and player-only loot as if the owner got the kill.
  - How long dropped golems and cubs last on the ground (forever by default).
  - Turn off individual jobs, modules or part shapes.
  - Block materials, or change health, durability, speed, power, work speed and damage per material.
  - Cub magnet range and most cubs per player.
  - Turn the player commands on or off, and set the recall cooldown.

### Changed
- Farms run faster: golems look for crops, chests and redstone blocks less often, which cut server time by
  about a fifth in a test with 60 golems.
- The manual has new pages for commands, the dock, groups, modpack support and every new setting.

## 0.7.0

### Changed
- **Renamed to Golem Garage** (it was Modular Golems). Golems and items from older worlds don't carry over.

### Added
- **Cub outfits:** 24 craftable pieces in four styles (cool, goth, cute and fancy) for the head, body and
  accessory slots. Right-click a cub with a piece or use its new wardrobe screen. Three pieces of one style make
  a matching set with its own sparkles.
- **Upgrade modules:** Magnet, Lamp, Speed, Storage, Plating, Regeneration and Self-Repair, with two sockets per
  golem. Take them out from the golem's panel.
- **Work areas:** mark two corners with the Linker and golems stay inside them. New "outside its area" rule and
  "patrol its area" job.
- **Teamwork:** the "give to a golem" job passes items to another of your golems.
- **Modded storage:** chest jobs and Garage payments work with any storage block, including drawers, crates and
  storage-system interfaces.
- **Paint:** right-click a golem with a dye; a water bucket washes it off.
- **Animations:** idle fidgets, a reach when working, and a slump before breaking down.
- **Status icons** over golems that are stopped, stuck, out of power, low on power or have a broken part.
- **Sounds** with subtitles: footsteps by leg type, work, hurt, attack, breakdown, the Garage, and cubs.
- **Advancements:** a Golem Garage tab with 19 goals.
- **Settings files** for servers and players.
- **JEI and Jade support** (both optional): Garage Repair recipes, info pages, and golem and cub details.
- Holding a Linker shows every golem's links and areas as outlines.
- Everything on screen can now be translated.

### Fixed
- In multiplayer, other players could paint, link and fit parts on your golems. Now only the owner can, unless
  the server allows it.

## 0.6.0

### Added
- **Pick-up hotkey:** press G while looking at a golem or cub to pick it up (rebindable in Controls).
- **Garage build plan:** holding a Garage Controller shows a see-through plan of the room and a checklist of
  what's left. Sneak + scroll picks the room size.

### Changed
- **Friendlier Rules tab:** each rule reads like a sentence. Click a part to pick from a described list, move
  or delete rules, add new ones in two steps, load Quick jobs, and undo changes.
- **New item art:** every part, golem and cub icon is a small 3D render of the real model.
- Picking up a golem or cub only works on your own, or on ones nobody owns.

## 0.5.0

### Added
- **Golem Engineer's Manual:** a craftable in-game guide book, given to every player on their first join. It
  covers every part, material, job and block, with 3D golem previews, crafting grids and a search box.

## 0.4.0

### Added
- Parts look like what they're made of: 22 part shapes in 37 materials, each with its own look.
- Shapes change the body: spider legs, wheels, treads, scythes, claws, hammers, lanterns, furnaces and more.
- Per-part wear with cracks, copper aging (wax it with honeycomb), and vines.
- Rules: up to 8 "when / do / unless" rules per golem, with 6 ready-made jobs.
- The Golem Linker, harvesting and replanting, smelting, recharging, self-repair, walking to the Garage, and
  the Golem Signal Plate.
- Cubs: 16 colors, an item magnet, 9 slots, and they grow into a golem after three parts.
- Extra materials from All The Ores, Allthemodium and Silent Gear when those mods are installed.
