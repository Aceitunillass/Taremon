# Taremon Shores 0.7.9.7 OPT — 22 October 2026

Base: the user's `Taremon_0.7.9.6_OPT_TESTFIX_SOURCE(1).zip`, merged with the persisted 0.7.9.7 recovery overlay. This is a new build, not a link to an older binary. Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.

## Installation

Back up the world. Close Minecraft and replace the old Taremon/AnchorLib JARs with the files in `mods/`; do not install two versions of any module. The archive includes GeckoLib 4.8.4 and the optional Psychology module. Other mods are not included. Biology's new save-local genome dictionary is backward-readable by this build; an older build is not guaranteed to read a world resaved by this one. Restore the backup to roll back.

## Preserved user optimizations

The OPT_TESTFIX candidate index, geometry signature cache, interpolation fast paths (including signed zero), attached-colony invalidation, aggregate UUID cache, rigid-box union cache, early skeleton collision exit, outline queue flag, rendering instrumentation and repaired test expectations are retained. Models, textures, animations, recipes and ecological parameter resources match the uploaded base byte for byte. Only two module metadata resources and the client Mixin configuration change.

## Transparent rendering

`TranslucentCreaturePass` previously called a complete `BufferSource.endBatch()` after every deferred organism. Minecraft 1.21.1 first finishes the shared layer, then traverses every fixed render type, including inactive ones. The new boundary completes the same shared draw, checks the actual pending builder map through a read-only client Mixin accessor, and skips the fixed-buffer traversal only if no buffers remain. When fixed layers remain, vanilla finishes them in its original order. Third-party subclasses retain their complete `endBatch()` contract. No reflection or copying of vertex buffers is added to frame rendering.

The queue is sorted once until a new draw is submitted, rather than sorting the unchanged queue again between outline and normal stages. Outline submission timing and per-organism draw boundaries are retained.

This removes redundant CPU bookkeeping; it does not merge all translucent animals into one GPU draw. Removing boundaries indiscriminately would break depth order, internal organs and overlapping alpha. No measured laptop FPS improvement is claimed. Large costs in actual mesh drawing/uploading may remain. Optional `-Dtaremon.render.profile=true` logs `transparentDraws`, full `endBatches`, `scopedFinishes`, drawing time, pass time, reef modules and peak queue size every 240 frames. A scoped finish still uploads/draws a pending shared mesh; it is not a skipped GPU draw.

## Recovered pending fixes

- Anchor-owned weak canonicalization shares only immutable genomes and derived genetic profiles. Cohort fractions, population state, identity and behavior remain separate. Save dictionaries store each identical genome once per save and preserve all cohorts; no population culling.
- Empty zooplankton snapshots no longer initialize baseline genomes solely for rendering. Negative ghost-cell aliases are recovered once into canonical cells with resource conservation.
- Settlement steering accounts for current drift when choosing the animal's own stroke, while currents can still carry animals. Invalid next cells are rejected before allocation.
- Small moving aerial targets no longer reset the stuck timer continuously; actual target changes and resets still reset it.
- Grazing/scavenging validates a real digestion cell before consuming prey, independently of a delayed environment sensor. Removed carcasses and skeletons cannot be consumed again.
- Buried shrimp hatching finds a bounded outlet through granular substrate, refuses rock/unloaded chunks, and defers a blocked hatch without debiting the brood. This does not implement every proposed parental burrow/laying decision.

## Validation and limits

All 117 required GameTests passed in a fresh headless Minecraft server. These cover the selected movement, food, hatching, shell, algae and recovery regressions; this is not a full ecological year or the user world. The validation evidence and exact totals are in `docs/validation/0797-opt/results.json`. 1,219 unique unit/native tests passed (153 Biology, 1,057 ordinary Shores, 9 native graphics). Ordinary unit tests and native graphics tests are reported separately. The ordinary suite marks those same 9 native tests disabled; all nine are run successfully in the isolated task. Native EGL fixtures run one class per JVM because Minecraft caches GL object IDs globally; reusing IDs after destroying a context can cause an invalid-context draw or native driver crash. The new `nativeGraphicsTest` task isolates those fixtures.

Native rendering checks compare real Minecraft BufferSource output with the old boundary, including overlapping opaque organs, translucent skins, fixed-layer order, actual nonempty framebuffers and exact pixel equality. Fixtures that bypass network ingestion now maintain the same candidate index as a real packet. The 26 barnacle face fixture entries were updated to the already authored hotfix-6 models, which are also protected by the unchanged resource hash contract; no barnacle model is redesigned here.

Commands with a standard Java 21/Gradle environment:

```
./gradlew -PwithPsychology :anchorlib-biology:test :taremon-shores:test :taremon-shores:nativeGraphicsTest
./gradlew -PwithPsychology :anchorlib:jar :anchorlib-environment:jar :anchorlib-biology:jar :taremon-shores:jar :anchorlib-psychology:jar
python3 tools/validation/source_audit.py --archives
```

Native fixtures also need EGL/OpenGL and Minecraft client resource assets; pass `-PclientResources=/absolute/path/to/client-resources.jar` when not using their historical default path. This environment's build agents/proxy setup are build-only and are not inside the install JARs.

No interactive client, annual simulation or supplied-world performance benchmark was run for this OPT integration. The remaining long-term feeding, balance, burrowing, settlement and rendering reports are not declared universally solved by this checkpoint. The historical recovery work's save-size measurements are not presented as new measurements or proof of a particular out-of-memory cause.
