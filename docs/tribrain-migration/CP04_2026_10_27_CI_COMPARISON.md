# CP04 — live CI comparison, 2026-10-27

All figures below are **GitHub Actions run logs** for the stated code revisions, not claims about subsequent HEADs. These runs used the same 632-test GameTest workflow (inspect the actual fixture/TPS before causal comparisons); `required failed` is the server's own count. Failed cases existed before today's patches.

| Production commit | Run | Normal validation | Native graphics | GameTests |
| --- | --- | --- | --- | --- |
| `784971143f3eb8df4d99972f72bdaec8c83ed8fd` | [40538286564](https://github.com/Aceitunillass/Taremon/actions/runs/40538286564) | SUCCESS | SUCCESS | 632 / **34 failed** |
| `0f896eccb0972cb9abe5c61cd173560b9e019f67` | [40540448424](https://github.com/Aceitunillass/Taremon/actions/runs/40540448424) | SUCCESS | SUCCESS | 632 / **34 failed** |
| `42c29e617c97385099d9cec43a7c1c024f501ec0` | [40540761487](https://github.com/Aceitunillass/Taremon/actions/runs/40540761487) | SUCCESS | IN_PROGRESS at inspection | 632 / **39 failed** |

**Name-based comparison `0f896ecc` -> `42c29e61`:** the 34 failed names remain and the following five additional tests failed in the later suite:

- `actualsafegroomispaidboundedandthreatinterruptible`
- `attackedhagfishchoosesrefugeandcompletesburialduringrealentityticks`
- `hermitinspection`
- `actualstarvationtickinterruptsthefaunavisibly`
- `actualhypoxiatickinterruptsthefaunavisibly`

**Name-based comparison `78497114` -> `0f896ecc`:** both had 34 failed, but `whaleexploresatsurfaceduringordinaryserverticks` and `everynewanimalescapesarealattackwithoutanchor` entered the failing set while `attackedhagfishchoosesrefugeandcompletesburialduringrealentityticks` and `juvenilehermitphysicallyrunseveryinspectionphasebeforeownership` left it. Thus identical failure counts do **not** mean identical failures.

The added names do not by themselves identify a causal regression: these checks use other body owners and are known to vary across runs. Nor do they exonerate the source changes. Work must repeat exact failing scenarios in isolated 20-TPS controls on both production revisions, compare fixture and entity RNG, and check host/symbiont tests directly before attributing causes.

The barnacle code commits `1a3c2d50` and `6f453cdc` are additional source changes. Their exact-head results are **not** represented by these earlier run rows. No FPS, mutation-free save/reload, world/NBT transaction, or 100%-coverage claim follows from this report.
