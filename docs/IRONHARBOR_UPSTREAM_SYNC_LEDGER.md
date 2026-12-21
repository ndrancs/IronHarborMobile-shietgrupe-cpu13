# Iron Harbor upstream sync ledger

Compared `android-development` at `b16e924335204e17f746cc9134fcf221a6db482e` with upstream `YuriPlanet/vera20k` at `5f7d51b886586df690c24532aa7819666aa1509b`, using merge base `a7edf68c5929a04da6c4b4b220a42e77aefad37a`. This is a selective review; no upstream merge or Android UI replacement was applied.

| Upstream commit | Area | Decision | Reason / next step |
| --- | --- | --- | --- |
| `5f7d51b886` — Fix a crash when placing buildings with an initial garrison | Simulation / Ares garrisons | Adapted | The fork already has `GameEntity::cached_spatial_threat` and the same threat-publication ordering. Initial garrison creation now refreshes only a published contribution; a focused visible/hidden placement regression checks the complete threat is published once. CI validation is pending. |
| `a8afccf874` — Share the Android engine with HD previews and compress offline fonts and translations | Android, rendering, packaging | Defer | The commit introduces `android/lib_main` and `android/lib_mappic` and changes the Android crate layout. This branch has a custom application/native bridge. A wholesale cherry-pick would replace that structure; evaluate preview/font changes separately after the build path is measured. |
| `db92c4d1c9` — Load HD map previews directly into a compact scene on desktop and Android | Map previews | Defer | Depends on the upstream compact-scene and shared Android engine path. The current mobile map catalog is custom and requires its behavior to remain intact. |

The garrison crash fix was adapted to the current threat lifecycle with a regression test. The inspected Android preview changes remain deferred because they depend on upstream architecture absent from this fork. Further engine sync waits for focused CI evidence; no wholesale upstream merge or Android UI replacement was applied.
