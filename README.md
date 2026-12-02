# Port-mod-1.21.11

NeoForge 1.21.11 port of the remapped Fapcraft/Jenny Mod 1.12.2 source
(<https://github.com/ReverseEngineeringEnthusiasts/Jenny-Mod-Fapcraft>, GPL-3.0 with section 7 terms:
credit **ReverseEngineeringEnthusiasts** and keep `banner.txt` intact). The entity/scene/render layer is adapted
from <https://github.com/wiarty/jenny-mod-26.3> (MIT). Original models, animations, textures and sounds belong to
their authors (Schnurri/trolmastercard and the voice actresses credited in the original mod).

**18+ only.**

Stack: NeoForge 21.11.48, GeckoLib 5.4.6, JDK 21.

```
./gradlew build                 # jar in build/libs
./gradlew runGameTestServer     # 80 headless behaviour tests
xvfb-run ./gradlew runClientTest   # dev-only: screenshots in run/screenshots (software GL)
                                   #   -PclienttestMode=wardrobe|hud|galath|companion|skin|preview|goblin|mang|pounce|models|reskin|wear|items|cum|agegate for the focused runs
```

Third-party code: the jar contains the classes of unrar5j (Apache 2.0, see `NOTICE.md`).

In game: `K` or `/reskins` opens the reskin pack browser, `/models` the archive downloader, the girl wand's wardrobe has
Parts, Body and Reskins pages, `/futa true|false` toggles Galath's futa bones.

See `PORTING.md` for what is ported, what was left out on purpose, and how each part was checked.
