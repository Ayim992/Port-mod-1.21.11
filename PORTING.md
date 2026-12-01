# Porting notes: Fapcraft / Jenny Mod 1.12.2 (Forge) -> 1.21.11 (NeoForge 21.11.48)

Source baseline: ReverseEngineeringEnthusiasts/Jenny-Mod-Fapcraft @ 5f52a45 (396 Java files, ~69k lines, GeckoLib 3).
Core entity/scene/render layer adapted from wiarty/jenny-mod-26.3 (MIT; assets are not covered by that licence).
Stack: NeoForge 21.11.48, ModDevGradle 2.0.149, GeckoLib 5.4.6, JDK 21.

This is a **re-implementation on the new APIs, not a line-by-line translation**: the original's 170-constant `Action` enum,
per-character player-form classes and ZKM-era networking are replaced by a data-driven scene engine (`GirlActions` +
animation JSON), one `GirlEntity`, and NeoForge payloads.

## How things were checked

| Check | Command | What it proves |
|---|---|---|
| Build | `./gradlew build` | compiles, jar produced (gametest code is not in the jar) |
| Server behaviour | `./gradlew runGameTestServer` | 22 headless game tests on a real server (scenes, payment, companion AI, downed/revive, equipment, save/load, Allie lamp flow, player-form request/accept, bee, slime, Luna fishing, houses + legacy template upgrade, loot tables, wardrobe validation) |
| Client run | `xvfb-run ./gradlew runClientTest` | real client under software GL creates a world, spawns every character, runs scenes/menus/lamp/potion/houses and writes screenshots to `run/screenshots` (rendering, menus, camera, partner rig, transformation and generated houses were inspected) |
| Not checked | - | audio (no sound device in the build environment), real multiplayer, long play sessions |

## Coverage

Status words: `implemented`, `adapted`, `omitted` (deliberately not ported), `blocked`, `unverified`.

| Source feature | Port | Status | Evidence / note |
|---|---|---|---|
| Characters Jenny, Ellie, Bia, Bee, Allie, Luna, Slime, Galath: models, animations, textures | `GirlType`, `client/GirlRenderer`, GeckoLib 5 | implemented | client screenshots; assets converted by `tools/convert_assets.py` |
| Scene system (partner scenes, solo scenes, clip chains, strip/dress) | `GirlEntity`, `GirlActions`, `AnimationIndex` | adapted | game tests + screenshots; loop intent for 31 clips taken from the original code (`ONE_SHOT`) |
| Partner rig drawn with the player's skin, scene camera, hand hiding | `PartnerSkinLayer`, `SceneCamera`, mixins | adapted | screenshots (first and third person) |
| Action menu + payments (emerald/pearl/diamond/gold, fish) | `ActionScreen`, `GirlEntity.charge` | implemented | game tests, screenshot |
| Scene dialogue lines tied to animation cues | `CueDialogue` (generated) | implemented | seen in client chat |
| Sound events (647) and keyframe-bound cues | `ModSounds` (generated), `CueSounds` | implemented / unverified in-game audio | registry loads; no audio device here |
| Horny potion: effect, potion, brewing, tipped arrow, free scenes, 5 s picker | `ModEffects`, `PlayerForms` | implemented | game tests + client run |
| Player forms (transformation, per-character) | `PlayerForms` + proxy `GirlEntity` | **adapted** | one proxy-entity design replaces the 8 `*PlayerEntity` classes; owner is invisible, other players request scenes, owner accepts/declines (`/sexmod accept|decline|revert`); owner is frozen during a scene; flight for Allie/Bee/Galath |
| Companion layer (follow, fight with sword/bow, equipment, home, downed, heal, death drops) | `GirlEntity`, `CompanionGoals`, `GirlInventory` | implemented | game tests |
| Companion armour/weapon visible on the model | - | omitted | equipment works mechanically, not drawn |
| Allies lamp, Allie summon/wishes/sand phobia/make-me-rich | `AlliesLampItem`, `GirlEntity` Allie flow | implemented | game test + screenshots |
| Lamp injected into dungeon/mineshaft/pyramid/mansion loot | global loot modifiers | implemented | data loads in game test server |
| Luna's rod | plain fishing rod, 64 uses | adapted | custom cast model not ported |
| Luna fishing when unowned | `LunaFishing` goal | adapted | game test; loot from the vanilla fishing table |
| Creepers avoid Luna | `LunaEvents` | implemented | |
| Bee: flying, follows owner, chest | `GirlEntity`, flying nav | adapted | game test; wild "approach and lock the player" behaviour omitted |
| Slime girl hopping | `SlimeHop` goal | adapted | game test; pregnancy lifecycle omitted |
| Natural spawns (slime in swamps, bee in forests) | biome modifiers | implemented | data loads |
| Girl houses (Jenny, Ellie, Bia, Luna) | `GirlHouseStructure/Piece`, structure sets | implemented | original 1.12 templates upgraded by the game's data fixer; verified by placing them (blocks and embedded girl present) |
| `config/sexmod.json` | `config/sexmod-common.toml` | adapted | same three keys |
| Loot tables (Jenny, Ellie, Bia, Slime) | data | implemented | |
| Guide book on first join | `GuideBook` | adapted | pages trimmed to what exists |
| Bed pathing for "beddable" scenes (Jenny/Bia/Luna) | - | omitted | scenes play in place |
| Horny meter HUD, black-screen transition | - | omitted | G advances, Shift ends |
| Girl wand | `GirlWandItem`, `WardrobeScreen`, `SetBonesPayload` | **adapted** | right-click a character to list her model's bones (searchable) and hide/show any of them; the list is synced and saved with the entity. Verified in a client run (hiding the main bones removes the model) |
| Clothing/part editor with curated parts and model codes, copy-code on attack, reskin browser/packs, custom-model download/upload, `/models`, `/reloadcustommodels`, `/whitelistserver`, `/futa` | - | omitted | large UI/network subsystems, several of which belong to the remap rather than the original mod |
| Dragon staff, tribe/kobold eggs, kobold tribes, `/locatenearestgoblinlair` | - | **omitted on purpose** | tied to the Kobold and Goblin |
| **Kobold, Goblin** (models, animations, sounds, textures, scenes) | - | **omitted on purpose** | their models are child-height (hitbox 0.5 x 0.99) |
| **Manglelie** and the Galath/Manglelie threesome clips | - | **omitted on purpose** | the source frames her as Galath's adopted "mommy" companion; no clear evidence she is an adult |
| Galath wild/hostile phase, paralysis -> "corrupt" taming, rape_* clips, escape minigame, coin binding | - | **omitted on purpose** | non-consensual content |
| Galath tamed flight/combat/riding, energy balls, skeleton guards, boss bar | - | omitted | depends on the omitted taming loop |
| Galath menu | bed, anal | adapted | the corrupt_* clips are offered as the tamed "anal" scene only |
| Non-spreading fire block, Winchester, pyrocinical filler girl | - | omitted | only used by omitted Galath effects / no logic / unknown filler |
| Debug windows, ZKM remnants, MCRepack tooling | - | omitted | not game features |

## Known gaps and risks

- Audio is untested (no sound device in the build environment).
- The proxy-entity player form replaces first-person girl hands/cameras of the original with the vanilla first-person arm.
- Scenes that expect a bed (see above) look best on flat ground.
- Real multiplayer (several clients, latency) has not been exercised.

## Scope rule

Anything that depicts a minor or childlike character, or sexual content without consent, is not ported.
