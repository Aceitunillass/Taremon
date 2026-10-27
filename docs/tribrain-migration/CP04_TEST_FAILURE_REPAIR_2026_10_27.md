# CP04 — current test failure repair, 2026-10-27

Continued from the external AI's latest code 6f453cdc and documentation 62a1f244, preserving the neutral subconscious, reef ownership, damage dispatch and barnacle donor changes. No main changes and no JAR delivery.

Exact 6f453cdc CI run 40542030000: normal job 122322658666 SUCCESS, graphics 122324857918 SUCCESS; integration job 122322659140 executed 632 cases, 596 passed, 36 failed. These are case observations, not a regression attribution. Existing source history shows varying names between full runs.

Checkpoint da2cbe074e7db0a5ca310fde335bd513ac949c48 establishes the canonical shell attachment transform immediately, using the same MorphFit offset and target yaw as AttachmentSync.follow. Previously the incomplete attachment could be observed before the server published/updated the prop. Manipulation now checks the proposed rotated native bounds rather than a translated copy of the previous yaw. Added a first-tick attachment boundary GameTest; finite movement/payment and rejected-transaction tests remain strict. Exact CI run 40550078563 was still running when this note was written.

Next repair separates manual shell introduction from autonomous contact. A newly introduced anemone cannot already be within 0.2 blocks of a shell surface before the chosen socket exists. Manual placement still checks exposed native mineral fragments, water, loaded geometry, occupancy and sessile clearance. Autonomous first() retains its existing contact requirement. The existing shellAttachmentPreservesHostAndReload and mobileAnemoneMustReachShellBeforeAttachment tests cover the two contracts.

Two D23 fixtures are corrected against pre-existing physiology: the aggregate starvation measurement clears the initial detritus food grant as well as phyto; the animal starvation test starts depleted reserve exposure just before the canonical species/day/resilience boundary instead of expecting days of survival to fit into 260 ticks. Fresh-deprivation controls must remain alive. Death, starvation history, exact biomass conservation and persistence assertions are retained; no biological rates or test timeouts changed. Exhausted-aggregate failure now includes real source state and transfer provenance to distinguish source movement from the independently healthy destination population.

Validation of these new candidates is pending. Migration and integration remain open.
