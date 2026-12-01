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
| Server behaviour | `./gradlew runGameTestServer` | 46 headless game tests on a real server: scenes, payment, bedded scenes, companion AI (follow, fight, downed/revive, equipment, swing/bow clips, go-home pearl), save/load, Allie lamp flow, player-form request/accept/decline and own wardrobe, bee approach/consent/taming roll, slime lifecycle and hops, Luna fishing, houses + legacy template upgrade, loot tables, wardrobe validation and wand codes, the inert fire, and twelve Galath tests (fight, knockout, surrender, guards, energy ball return, coin summon/recall, master scenes, flight ride and boost, authority, master-gone, morning prompt, natural spawn replacement, save, standing up again) |
| Client runs | `xvfb-run ./gradlew runClientTest [-PclienttestMode=wardrobe\|hud\|galath\|companion\|skin\|agegate]` | a real client under software GL creates a world and writes screenshots to `run/screenshots`: lineup of every character, menus, wardrobe (hide/copy/paste, wand left-click copy), armoured Jenny, every character's first partner scene in first and third person, meter and transition, the Allie lamp, potion transformation, generated houses; the `galath` mode walks the whole Galath arc (wild idle, fight, knockout, surrender, coin, menu, cowgirl and anal scenes, flight ride with boost and HUD, recall, summon, `/futa` toggle); `companion` shows the downed pose, the sword swing and the pearl throw, `skin` the local skin override |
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
| Natural spawns (slime in swamps, bee in forests) | biome modifiers | implemented | data loads |
| Girl houses (Jenny, Ellie, Bia, Luna) | `GirlHouseStructure/Piece`, structure sets | implemented | original 1.12 templates upgraded by the game's data fixer; verified by placing them (blocks and embedded girl present) |
| `config/sexmod.json` | `config/sexmod-common.toml` (+ `sexmod-client.toml` for `/futa`) | adapted | same three keys |
| Loot tables (Jenny, Ellie, Bia, Slime), guide book on first join | data, `GuideBook` | implemented / adapted | book pages trimmed to what exists |
| Girl wand: wardrobe screen, copy code on left click, copy/paste buttons, own wardrobe on L | `GirlWandItem`, `WardrobeScreen`, `WardrobeCode`, `SetBonesPayload` | **adapted** | the original edits a model code and curated parts; this hides/shows any bone of the model (searchable). The clipboard code is `character$bone,bone` as in the original's `code$parts`. Verified in client runs |
| `/futa true|false` (Galath's futa bones) | `ClientCommands`, `Config.FUTA` (client config), `GirlRenderer` | implemented | client run: toggling changes the render; the original's dragon-breath particles at the cock bone are not drawn |
| Local skin override: `sexmod/player_skin/steve.png` or `alex.png` replaces your skin on the character model during scenes (any square skin, scaled to 64x64) | `PlayerSkinOverride`, `GirlRenderer` | implemented | client run with a 128x128 test skin; read again on the next world join |
| Non-spreading fire block `sexmod:fire` | `InertFireBlock` | adapted | the flames set entities alight, never spread or burn blocks, and **burn out after 3-5 s** (the original's stayed); the energy ball leaves a few where it bursts. Game test + screenshot |
| Galath coin | `GalathCoinItem`, `ModComponents.GALATH_SOUL` | adapted | soul bound to her master with her health; plain item model (no GeckoLib item rendering) |
| **Galath** | see the table below | adapted | |
| Debug windows, ZKM remnants, MCRepack tooling | - | omitted | not game features |

### Galath, mechanic by mechanic

| Original | Port | Status |
|---|---|---|
| Wild flight state machine: CHANGE_POSITION glide, SUMMON_SKELETON, ATTACK_SWORD (5 damage at ticks 36 and 40, knockback), target = nearest non-creative, non-spectator player within 20 blocks; 110 health, immune to fire/drowning/cactus/fall/walls; red boss bar | `GalathBrain` | implemented (game tests, screenshots) |
| Energy balls: two per cast, straight flight with dragon breath; a player's hit sends them back at her, arrows destroy them, a block hit near the target raises a wither skeleton guard (stone sword, at most two, dismissed when she falls or when they stray 15 blocks), else a 2.0 explosion | `EnergyBall` | implemented; the returned ball homes in on her (the original aims it); a few inert flames mark the impact |
| Knockout: her own ball returning, or running out of health, paralyses her (health 1, falls, 5.2 s knocked-out clip); if nobody takes her surrender in 60 s she stands up with a shockwave and carries on | `GalathBrain` | implemented |
| Taming: walk up, right-click, the **corrupt** sex scene, then `GIVE_COIN` | right-click -> the `give_coin` clip -> the coin | **adapted**: the paralysis and the coin are kept, the non-consensual corrupt scene is not |
| Tamed menu: cowgirl, anal, ride | cowgirl (the original's "rape" intro/cycle/cum clips under neutral names), anal (the corrupt clips), bed (the morning clips), ride | adapted: the scenes only start from the master's menu |
| Coin: 4 s summon window with particles, spawn, ownership; use on her to de-summon; dimension change or a master gone away removes her | `GalathCoinItem`, `GalathBrain` | implemented; she hops back into the coin if her master is offline or 100+ blocks away |
| Tamed follow and fight (hostile mobs near the master) | `Follow` goal + `GalathBrain` | implemented |
| Flight riding: look to steer, Jump = boost (3 charges, 3 s between uses, one back per 5 s, wind-up then a decaying burst), HUD pips | `GalathBrain.tickRide`, `FlightHud` | implemented (screenshots) |
| Morning scene on waking: she waits at the bedside | `GalathEvents.onWake` | **adapted**: she asks first (`/sexmod accept|decline`); declined, she goes back into the coin |
| Natural spawn: replaces wither skeleton / blaze spawns within 1000 blocks of a bee hive | `GalathEvents.replaceNaturalSpawn` | adapted: 1 in 25 natural spawns anywhere (the Nether in practice), never a second wild one within 96 blocks |
| Wings drawn as a mesh through 14 vertex bones | membrane panels added to the model (`add_wing_membrane` in the converter) with the bat-wing sprite from `galath.png` | adapted |
| Pounce attack (`rape_prepare`, `rape_charge`), the grab, the escape minigame HUD, the lethal ending | - | **omitted on purpose** (non-consensual) |
| Hug with Manglelie, threesome, `hug_mang`, wild masturbation variant, futa cum trails | - | omitted on purpose / not ported |

## Deliberate omissions

| Source feature | Why |
|---|---|
| **Kobold, Goblin** (models, animations, sounds, textures, scenes), dragon staff, tribe/kobold eggs, tribes, `/locatenearestgoblinlair` | their models are child-height (hitbox 0.5 x 0.99); the staff, eggs and tribes exist only for them |
| **Manglelie** and everything that needs her | the source frames her as Galath's adopted "mommy" companion; no clear evidence she is an adult |
| Galath's non-consensual content (pounce, grab, corrupt taming scene, escape minigame) | scope rule below; taming is a consensual surrender instead |
| Reskin browser, custom-model download/upload, `/models`, `/reloadcustommodels`, `/whitelistserver`, `/setmodelcode` | large network subsystems that pull third-party archives; the wardrobe and wand codes cover local customisation |
| Winchester (no gameplay logic), pyrocinical filler girl | nothing to port / unknown filler |
| Ellie's ambient sit-down/bed-seeking state machine and the hug gate in front of her bed scenes | scenes are menu-driven; `hug` is its own menu entry and the dialogue lines come with it |
| GeckoLib item rendering for the lamp and coin (spin-up, glow) | plain item models |

## Known gaps and risks

- Audio is untested (no sound device in the build environment).
- The proxy-entity player form replaces first-person girl hands/cameras of the original with the vanilla first-person arm.
- Real multiplayer (several clients, latency) has not been exercised; the boss bar, the consent prompts and the flight ride use standard server-side mechanisms.
- The flight ride seats the rider at a fixed spot on her back; the exact seat of the original was not recovered.

## Scope rule

Anything that depicts a minor or childlike character, or sexual content without consent, is not ported.
