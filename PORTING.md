# Porting notes: Fapcraft / Jenny Mod 1.12.2 (Forge) -> 1.21.11 (NeoForge 21.11.48)

Source baseline: ReverseEngineeringEnthusiasts/Jenny-Mod-Fapcraft @ 5f52a45 (396 Java files, ~69k lines, GeckoLib 3).
Core entity/scene/render layer adapted from wiarty/jenny-mod-26.3 (MIT; assets are not covered by that licence).
Stack: NeoForge 21.11.48, ModDevGradle 2.0.149, GeckoLib 5.4.6, JDK 21.

This is a **re-implementation on the new APIs, not a line-by-line translation**: the original's 170-constant `Action` enum,
per-character player-form classes and ZKM-era networking are replaced by a data-driven scene engine (`GirlActions` +
animation JSON), one `GirlEntity`, and NeoForge payloads. Galath's behaviour lives in `galath/` (`GalathBrain`, `EnergyBall`,
`GalathEvents`) and `item/GalathCoinItem`.

## How things were checked

| Check | Command | What it proves |
|---|---|---|
| Build | `./gradlew build` | compiles, jar produced (no test code in the jar) |
| Server behaviour | `./gradlew runGameTestServer` | 68 headless game tests on a real server: scenes, payment, bedded scenes, companion AI (follow, fight, downed/revive, equipment, swing/bow clips, go-home pearl), save/load, Allie lamp flow, player-form request/accept/decline and own wardrobe, bee approach/consent/taming roll, slime lifecycle and hops, Luna fishing, houses + legacy template upgrade, loot tables, wardrobe validation and wand codes, the inert fire, Ellie sitting on a bed, and the Galath, kobold, goblin, Manglelie and custom-model tests listed below |
| Client runs | `xvfb-run ./gradlew runClientTest [-PclienttestMode=wardrobe\|hud\|galath\|companion\|skin\|preview\|goblin\|mang\|pounce\|models\|reskin\|wear\|items\|cum\|agegate]` | a real client under software GL creates a world and writes screenshots to `run/screenshots`: lineup of every character, menus, wardrobe (hide/copy/paste, wand left-click copy), armoured Jenny, every character's first partner scene in first and third person, meter and transition, the Allie lamp, potion transformation, generated houses; the `galath` mode walks the whole Galath arc (wild idle, fight, knockout, surrender, coin, menu, cowgirl and anal scenes, flight ride with boost and HUD, recall, summon, `/futa` toggle); `companion` shows the downed pose, the sword swing and the pearl throw, `skin` the local skin override, `preview` a row of any characters (`-PpreviewTypes=a,b`), `goblin` the goblin looks, pick-up, shoulder, throw, catch and menu, paizuri and nelson, a built lair with the queen and the whole breeding scene, `mang` the Manglelie on Galath's head, the threesome and the hug, `pounce` a wild Galath's hover, swoop, grab and the escape card, `models` a local texture pack replacing Jenny's skin and the reskin browser, `reskin` two zip packs applied, stacked, reordered and reverted in the browser (the winning pack is read from the resource manager) and a pack downloaded through the archive screen from a server on the same machine, `wear` three wear parts (hats from the original's flat cfg + geo + png zips) in the three lighting modes at night, the wardrobe's parts page and the body sliders changing a kobold, `items` the lamp, coin, egg and staff as animated 3D models in first and third person, in the inventory and on the ground (the staff with its crystal and a spark per tribe member) |
| Not checked | - | audio (no sound device in the build environment), real multiplayer with several clients, long play sessions |

## Coverage

Status words: `implemented`, `adapted` (works, but differently from the original), `omitted` (deliberately not ported).

| Source feature | Port | Status | Evidence / note |
|---|---|---|---|
| Characters Jenny, Ellie, Bia, Bee, Allie, Luna, Slime, Galath: models, animations, textures | `GirlType`, `client/GirlRenderer`, GeckoLib 5 | implemented | client screenshots; assets converted by `tools/convert_assets.py` |
| Scene system (partner scenes, solo scenes, clip chains, strip/dress) | `GirlEntity`, `GirlActions`, `AnimationIndex` | adapted | game tests + screenshots; loop intent for the clips the original code ends itself is kept in `ONE_SHOT` |
| Partner rig drawn with the player's skin, scene camera, hand hiding | `PartnerSkinLayer`, `SceneCamera`, mixins | adapted | screenshots (first and third person) |
| Action menu + payments (emerald/pearl/diamond/gold, fish) | `ActionScreen`, `GirlEntity.charge` | implemented | game tests, screenshot |
| Scene dialogue lines tied to animation cues | `CueDialogue` (generated) | implemented | seen in client chat |
| Sound events (647) and keyframe-bound cues, hurt/death/ambient voices | `ModSounds` (generated), `CueSounds` | implemented / audio unverified | registry loads; no audio device here |
| Horny meter HUD, jump-to-finish, black-screen transition | `HornyMeter`, `MeterCues` (generated), `TransitionOverlay` | adapted | G advances a looping clip, Jump finishes when the meter is full, Sneak leaves; screenshots |
| Bedded scenes (Jenny doggy, Bia anal and prone doggy, Luna sex): she walks to the nearest bed first | `GirlBeds`, `GirlEntity` | adapted | game tests; "no bed" / "bed blocked" lines from the original |
| Horny potion: effect, potion, brewing, tipped arrow, free scenes, 5 s picker | `ModEffects`, `PlayerForms` | implemented | game tests + client run |
| Player forms (transformation, per-character) | `PlayerForms` + proxy `GirlEntity` | **adapted** | one proxy-entity design replaces the 8 `*PlayerEntity` classes; owner is invisible, other players request scenes, owner accepts/declines (`/sexmod accept|decline|revert`); owner is frozen during a scene; flight for Allie/Bee/Galath; the owner edits the proxy's wardrobe with L |
| Companion layer (follow, fight with sword/bow, equipment, home, downed, heal, death drops) | `GirlEntity`, `CompanionGoals`, `GirlInventory` | implemented | game tests |
| Companion animations: sword swing cycle, bow draw, downed pose, run, Ellie crouching under low ceilings, pearl throw before going home | `GirlEntity.companionClip` | implemented | game tests + client run (the crouch is not exercised) |
| Companion armour/weapon visible on the model | `ArmorLayer`, `ArmorBones`, `ItemInHandGeoLayer` | implemented | screenshots |
| Allies lamp, Allie summon/wishes/sand phobia/make-me-rich, wishes-left tooltip | `AlliesLampItem`, `GirlEntity` Allie flow | implemented | game test + screenshots |
| Lamp injected into dungeon/mineshaft/pyramid/mansion loot | global loot modifiers | implemented | data loads in game test server |
| Luna's rod | plain fishing rod, 64 uses | adapted | custom cast model not ported |
| Luna fishing when unowned, creepers avoid Luna | `LunaFishing` goal, `LunaEvents` | adapted | game test; loot from the vanilla fishing table |
| Bee: flying, wild approach, taming, home, chest | `GirlEntity`, flying nav, `NpcRequests` | adapted | she approaches a free player and **asks** (`/sexmod accept|decline`) instead of starting by herself; after a scene her afterglow rolls whether she takes to you (50%, once tamed she stays tamed); only a tamed bee can follow, have a home and keep the 27-slot chest. Game tests |
| Slime girl: hopping, pregnancy, birth, friendly slime that grows up | `SlimeHop`, `WildSlime`, `GirlEntity` | adapted | the pregnant slime girl asks before a scene; game tests |
| Natural spawns (slime in swamps, bee in forests, Manglelie in the nether wastes at weight 5) | biome modifiers | implemented | data loads; a game test reads the nether wastes spawn list |
| Hitboxes and base stats (Bee 0.3 x 1.5 with 12 health, Kobold 69 health, Allie 0.5 x 1.0, the rest 0.6 x 1.8 or the original sizes) | `GirlType`, `GirlEntity.createAttributes` | implemented | game test |
| Girl houses (Jenny, Ellie, Bia, Luna) | `GirlHouseStructure/Piece`, structure sets | implemented | original 1.12 templates upgraded by the game's data fixer; verified by placing them (blocks and embedded girl present) |
| `config/sexmod.json` | `config/sexmod-common.toml` (+ `sexmod-client.toml` for `/futa`) | adapted | same three keys |
| Loot tables (Jenny, Ellie, Bia, Slime), guide book on first join | data, `GuideBook` | implemented / adapted | book pages trimmed to what exists |
| Girl wand: wardrobe screen, copy code on left click, copy/paste buttons, own wardrobe on L | `GirlWandItem`, `WardrobeScreen`, `WardrobeCode`, `SetBonesPayload` | **adapted** | the original edits a model code and curated parts; this hides/shows any bone of the model (searchable). The clipboard code is `character$bone,bone` as in the original's `code$parts`. Verified in client runs |
| `/futa true|false` (Galath's futa bones) | `ClientCommands`, `Config.FUTA` (client config), `GirlRenderer` | implemented | client run: toggling changes the render; ten dragon-breath wisps appear at the cock bone of every Galath in view, as in the original |
| Cum trails of Galath's scenes: `masterbateCumming` (90 droplets from the futa tip, `/futa` on), `creampie` (100 from the creampie spot thrown out behind her, then the futa stream), `creampieGalath` (130 from the futa tip), `doubleSemen0`/`doubleSemen` (10 from the threesome's semen emitter), wiped by `clearcum` | `client/CumTrails`, `CumParticle`, `Main.CUM_PARTICLE`, `GirlRenderer` (bone positions) | adapted | the original drew a ribbon through ballistic segments; here each segment is a droplet particle with the same physics (0.95 decay, 0.4905 pull, a twentieth of the momentum as its step, stops where it hits a block) and the original's `cummy.png` as its picture. 6 droplets a tick up to the stream's count. Client run `cum` |
| Local skin override: `sexmod/player_skin/steve.png` or `alex.png` replaces your skin on the character model during scenes (any square skin, scaled to 64x64) | `PlayerSkinOverride`, `GirlRenderer` | implemented | client run with a 128x128 test skin; read again on the next world join |
| Non-spreading fire block `sexmod:fire` | `InertFireBlock` | adapted | the flames set entities alight, never spread or burn blocks, and **burn out after 3-5 s** (the original's stayed); the energy ball leaves a few where it bursts. Game test + screenshot |
| Galath coin | `GalathCoinItem`, `ModComponents.GALATH_SOUL` | adapted | soul bound to her master with her health; the original's animated GeckoLib model (spins while idle, the summon animation while the coin is used) |
| **Galath** | see the table below | implemented / adapted | |
| **Kobold** (looks from DNA and colours, oral/anal for gold and a pickaxe, the master-only mating press and its egg, eggs that hatch, tribes with leader, home, beds, day/night and tasks, dragon staff, tribe egg, natural tribes in 0.4% of new chunks) | `kobold/`, `KoboldEggEntity`, `DragonStaffItem`, `TribeEggItem`, `StaffScreens`, `WorldGenEvents` | implemented | 5 game tests (menu and payment, egg and hatching, claim and beds, felling a tree, night rest and the leader fighting) + screenshots |
| **Goblin** (pick up, shoulder pad, throw, stand guard, gold thief and catch menu, paizuri, nelson, queen with throne, gold-theft cycle, breeding with two guards, pregnancy, kneeling guard reward, lairs beside caves, `/locatenearestgoblinlair`, DNA looks, player-form goblins carried by other players) | `goblin/`, `GoblinPadScreen`, `GoblinRender` | implemented / adapted | 6 game tests + the `goblin` client run; the original's first-person-only `1person` clips are not used (the `3person` clips with the carrier's head hidden give the same view) |
| **Manglelie** (flees players, runs to a free Galath, hug, rides her head, takes no damage of her own, coin remembers her, threesome, corruption arrow) | `galath/MangBrain`, `SecondBodyLayer`, `GirlGeoModel.CON_MANG` | implemented / adapted | 3 game tests + the `mang` client run; the threesome is played by Galath's entity on the combined model (the second body drawn with Manglelie's texture), the original split it over two entities |
| Custom models: local packs (folders with `assets/` under `sexmod/custom_models/` mounted as resource packs), `/whitelistserver [confirm]`, `/reloadcustommodels` (op), `/setmodelcode`, whitelist-gated server-pushed packs | `custom/`, `client/ModelPacks`, `ClientModels` | adapted | the original's `.cfg + .png + .geo.json` trios became resource-pack data; names, paths, extensions and sizes are checked on both sides; 2 game tests + the `models` client run (a pack replaced Jenny's skin) |
| Reskin browser: zip and RAR4/RAR5 packs found at any depth, applied as a stack (the top pack wins) per world or server, thumbnails, character filter and search, `K` / `/reskins` / the wardrobe's Reskins button; an in-memory resource pack serves only `assets/sexmod/geo\|textures\|animations` at this port's paths, decoy geometry dropped and old format versions pinned, `reskin_audit.log` | `reskin/` (no Minecraft classes), `client/ReskinManager`, `ReskinPackResources`, `ReskinBrowserScreen`, `NoModelsScreen` | adapted | the original overrode GeckoLib caches in memory; here a pack is a resource pack, so applying reloads the resources. Packs are mounted only when applied, not on sight. The old custom bone parts cleared on apply do not exist in this port. 4 game tests (zip planning, decoys, a hand-written RAR5 incl. a name that climbs out of its folder, index paths) + the `reskin` client run |
| GitHub archive index and selective downloader (`/models`): one cached API call, tick single packs or take all, one resumable download at a time (`.part` file, `Range` resume, pause, cancel), disk space check, https only, paths that leave the folder refused | `reskin/ArchiveIndex`, `ModelDownloadManager`, `client/ModelDownloadScreen` | implemented | 1 game test against a server on the same machine (pause, `Range` resume, identical bytes) + the `reskin` client run. The real GitHub archive was not reached from this environment |
| Wear parts: `.cfg` + `.geo.json` + `.png` (wear_type HEAD/FOOT_L/FOOT_R/HAND_L/HAND_R/CUSTOM_BONE, which_girls, which_lighting, bones_to_hide, enable_when_nude, author, gui scale), fastened to the character's anchor bones so they follow her animation; the worn list is synced and saved with her; the wardrobe's Parts page (one part per anchor spot); the clipboard code's third segment `jenny$bones$parts` | `wear/` (no Minecraft classes), `client/WearRegistry`, `WearLayer`, `WardrobeScreen`, `GirlEntity.applyWear`, `SetWearPayload` | adapted | the original's part entities and bone matrices became one render layer; parts come from applied packs (`assets/sexmod/wear/<name>.cfg`, or the original's flat trio in a zip or RAR) or from a folder pack. `enable_when_nude=yes` means the part also shows while she is nude, otherwise only while she is dressed. Missing `which_lighting` is DEFAULT instead of an error. 3 game tests + the `wear` client run |
| Lighting modes DEFAULT / SEXMOD / NONE per part: world light at her, the light of the spot in front of her (the original's look-vector lighting), fully bright | `wear/Lighting`, `WearLayer`, `GirlRenderer` | implemented | the `wear` client run shows the three side by side at night |
| Body sliders for kobolds (size, body and eye colour, eight genes) and goblins (ten genes): one slider per part with its name and option count, sent when let go and checked on the server (range, colour names, size, wand rules) | `client/BodySlidersScreen`, `kobold/KoboldGenes`, `GirlEntity.applyBody`, `SetBodyPayload` | adapted | opened from the wardrobe's Body button. The original's sliders for Jenny and Ellie had no parts behind them and are not carried over. 1 game test + the `wear` client run |
| Ellie sits down on a bed when nobody has her ("come to mommy") | `CompanionGoals.EllieSit` | adapted | game test; she settles on the bed after a bounded walk like the bed walk of the scenes |
| GeckoLib item models: the Allie's lamp (painted with the holder's own skin like the original, the rub animation while it is used), Galath's coin (idle spin, summon animation while used), the kobold egg (dyed in the egg's colour), the dragon staff (end crystal on its energy bone, one spark in the member's colour per tribe member, sent by the server while the staff is in hand) | `item/*Item` (GeoItem), `client/GeoItemRenderers`, `LampSkin`, `StaffLayer`, `StaffPayloads.Ring`, `assets/sexmod/items/*.json` | adapted | the original's geometry, textures and animation files; display transforms are tuned by eye. Not carried over: the staff's screen-space sway, the lamp hiding the player's arm in first person |
| Winchester | `Main.WINCHESTER` | implemented | the original is a placeholder without gameplay or art; this is the same |
| Debug windows, ZKM remnants, MCRepack tooling | - | omitted | not game features |

### Galath, mechanic by mechanic

| Original | Port | Status |
|---|---|---|
| Wild flight state machine: CHANGE_POSITION glide, SUMMON_SKELETON, ATTACK_SWORD (5 damage at ticks 36 and 40, knockback), target = nearest non-creative, non-spectator player within 20 blocks; 110 health, immune to fire/drowning/cactus/fall/walls; red boss bar | `GalathBrain` | implemented (game tests, screenshots) |
| Energy balls: two per cast, straight flight with dragon breath; a player's hit sends them back at her, arrows destroy them, a block hit near the target raises a wither skeleton guard (stone sword, at most two, dismissed when she falls or when they stray 15 blocks), else a 2.0 explosion | `EnergyBall` | implemented; the returned ball homes in on her (the original aims it); a few inert flames mark the impact |
| Knockout: her own ball returning, or running out of health, paralyses her (health 1, falls, 5.2 s knocked-out clip); if nobody takes her surrender in 60 s she stands up with a shockwave and carries on | `GalathBrain` | implemented |
| Taming: walk up, right-click, the **corrupt** scene (intro, slow, soft/hard, cum), then `GIVE_COIN` | `GalathBrain.surrender`: the `corrupt` scene runs through the generic engine and its end hands over the coin | implemented (game test, screenshots) |
| Tamed menu: cowgirl, anal, ride | cowgirl (the original's "rape" intro/cycle/cum clips under neutral names), anal (the corrupt clips), bed (the morning clips), ride | adapted: the scenes only start from the master's menu |
| Coin: 4 s summon window with particles, spawn, ownership; use on her to de-summon; dimension change or a master gone away removes her | `GalathCoinItem`, `GalathBrain` | implemented; she hops back into the coin if her master is offline or 100+ blocks away |
| Tamed follow and fight (hostile mobs near the master) | `Follow` goal + `GalathBrain` | implemented |
| Flight riding: look to steer, Jump = boost (3 charges, 3 s between uses, one back per 5 s, wind-up then a decaying burst), HUD pips | `GalathBrain.tickRide`, `FlightHud` | implemented (screenshots) |
| Morning scene on waking: she waits at the bedside | `GalathEvents.onWake` | **adapted**: she asks first (`/sexmod accept|decline`); declined, she goes back into the coin |
| Natural spawn: replaces wither skeleton / blaze spawns within 1000 blocks of a bee hive | `GalathEvents.replaceNaturalSpawn` | adapted: 1 in 25 natural spawns anywhere (the Nether in practice), never a second wild one within 96 blocks |
| Wings drawn as a mesh through 14 vertex bones | membrane panels added to the model (`add_wing_membrane` in the converter) with the bat-wing sprite from `galath.png` | adapted |
| Pounce: 48-tick hover, one-block-per-tick swoop, grab of a grounded player, held scene (intro, three cycling poses, cum), 1 HP per thrust that heals her 1.5, the escape minigame (WASD card, +0.08 / -0.04, -0.006 a tick), lethal climax 15 ticks in | `GalathBrain` (pounce, `onCue`), `EscapeHud`, `EscapePayload`, damage type `sexmod:succubus`, server-side animation cues (`AnimationIndex.Cue`) | implemented (game tests, screenshots); the thrust damage is driven by the server from the animation's own keyframes, not by client packets |
| Hug with Manglelie, threesome, `hug_mang` | see Manglelie above | implemented / adapted |
| Wild masturbation variant (one in ten) | `GalathBrain.startMasturbating`: she stays at it until a player comes within 8 blocks | adapted |
| Corruption beam / arrow at a nearby mob during the corrupt scene with a Manglelie | `GalathBrain.tickCorruption` | implemented |

## Deliberate omissions and gaps

| Source feature | Why |
|---|---|
| **Pyrocinical** filler mob (`BasicGirlEntity`, `textures/entity/pyrocinical/*`) | the textures are photographs of a real person (a YouTuber) with a mocking "fat" morph series; no fictional character to port |
| Art for the Winchester | the original never shipped a model or texture for it (its renderer points at files that are not in the repository), so it stays a flat item |
| Ellie's hug gate in front of her bed scenes | scenes are menu-driven; `hug` is its own menu entry and its dialogue lines come with it |
| Goblin `1person` clips | see the rows above |

## Known gaps and risks

- Audio is untested (no sound device in the build environment).
- Real multiplayer (several clients, latency) has not been exercised, including the server-pushed model download, the escape minigame and carrying a transformed player; they use standard payloads and server-side checks, and the pieces that can be run headless are covered by game tests.
- The proxy-entity player form replaces first-person girl hands/cameras of the original with the vanilla first-person arm.
- The flight ride seats the rider at a fixed spot on her back; the exact seat of the original was not recovered.
- The wild Galath's pounce keeps the original's lethal climax: a player who is held until one health point is drained dies (creative players are immune).
- Several goblin and kobold poses (hug-style carry, the breeding camera) were judged from screenshots only; they follow the original's clips but were not compared to the original in motion.

## Scope rule

Every character in this port is an adult, and the scenes are between adults in a game. The one thing left out for a reason other than size
is the pyrocinical mob above (real photographs of a real person).
