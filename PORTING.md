# Porting plan: Fapcraft 1.12.2 (Forge) -> 1.21.11 (NeoForge 21.11.48)

Source baseline: ReverseEngineeringEnthusiasts/Jenny-Mod-Fapcraft @ 5f52a45
(396 Java files, ~69k lines, GeckoLib 3 / Forge 1.12.2).

| Stage | Scope | Status |
|---|---|---|
| 0 | Gradle/ModDevGradle scaffold, mods.toml, empty mod loads and builds | implemented, build verified |
| 1 | Registries (DeferredRegister): entities, items, blocks, sounds, potions, creative tab | not started |
| 2 | Core entity layer: BaseGirlEntity, SynchedEntityData, goals/AI, NBT -> ValueIO/codecs, Action enum | not started |
| 3 | GeckoLib 3 -> 5 models, renderers, animation controllers; geo/animation/texture assets | assets copied (geo, animations, textures, sounds, sounds.json: all 719 sound files resolve); lang converted to JSON; code not started; geo/animation format compatibility with GeckoLib 5 unverified |
| 4 | Networking: SimpleChannel packets -> CustomPacketPayload | not started |
| 5 | Items (data components replace NBT), blocks, worldgen (structures/features as data) | not started |
| 6 | GUI/screens, reskin system, commands (Brigadier) | not started |
| 7 | Client/server run verification, cleanup | not started |

Content rule for the port: any character depicted as a minor or childlike is excluded.
No such character was found in the docs reviewed so far; models are reviewed per stage.

Omitted by decision: HornyPotion's villager/animal hook (vanilla villager breeding AI + breeding mode; dead code in the source, no vanilla-entity scenes exist).
Deferred: models/item JSON, recipes, loot tables, blockstates, structure .nbt (1.12 formats need rewriting/datafixing).
Renamed lang files: en_id -> id_id, ne_be -> nl_be (valid 1.21 codes).
