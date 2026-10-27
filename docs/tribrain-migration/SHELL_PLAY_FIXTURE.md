# Shell play fixture migration

The historical shellSnatchUsesSameShellAndPlayingCostsEnergy fixture loaded Chonky into SHELL_SNATCH and expected theft at 12 ticks and persistent play after 310. Production already uses finite SHELL_PLAY with sceneManipulate: it moves the occupied shell without changing its owner and pays one energy per manipulation step. No production balance is changed.

The fixture now starts the real scene, observes actual movement, verifies each payment is zero or one and cumulative cost equals the measured total (bounded by the existing 160-tick action interval including endpoints), checks shell UUID/quality/owner and occupant health on every tick, both actors release the scene, no replay after completion, and ownership survives real body NBT reload. The bounded 600-step helper budget and test timeout are unchanged. Validation pending; wrapper shellPlayPaysEnergy calls the same fixture.
