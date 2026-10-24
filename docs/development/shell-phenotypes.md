# Shell pigments and juvenile contact — 20261018-SHELLS

The existing inherited shell allele selects four patterns per morph (`A`–`D`,
repeating modulo four for later letters). It is stored on the shell itself:
growth, detachment and reuse by a hermit do not choose a new pigment.
The ordinary, baby and grown-baby render paths all use the same resolver.
This changes appearance, not ecological species, habitat or reproduction.

| Group | A | B | C | D |
| --- | --- | --- | --- | --- |
| Urchin | Existing purple | Olive-green with violet tips | Red-brown | Dark purple with pale tips |
| Clam | Existing palette | Cream with brown rays | Grey-brown chequers | Brown and mauve rays |
| Mussel | Existing palette | Blue | Amber-brown | Purple |
| Oyster | Existing palette | Cream with blue-grey growth bands | Chalk and brown | Grey-green |
| Razor | Existing palette | Cream with brown streaks | Grey and olive | Cream and pink-brown |

Each variant has native growth marks, local lights/shadows and a separate atlas.
It is not a uniform runtime colour filter. All use the same geometry and UVs.
The existing construction indices, material masks, juvenile limits, shell IDs
and legacy urchin migration remain unchanged. Native faces sample one texel per
model pixel; no model is resized.

The grown-baby oyster previously used a different legacy hinge. Its upper rear
edge now meets the lower edge at the adult hinge, without creating fragments.
The baby hermit uses its own native carry frame with a 1/16-model-pixel
placement clearance; the adult's tilt and offset are not applied to it. Its zero-thickness legs have placement clearance ahead
of the shell mouth, retaining their native dimensions and body attachment. Claw root faces receive
1/32-model-pixel placement clearance to stay joined without coincident surfaces;
the juvenile corpse uses the same corrected anatomy.

## Appearance references

These are visual inspirations, not newly introduced biological species.

- [Paracentrotus lividus](https://www.marlin.ac.uk/species/detail/1499): purple, brown and olive variation.
- [Sphaerechinus granularis, MNHN](https://www.mnhn.fr/fr/oursin-violet): purple or red-brown, with pale spine tips.
- [Psammechinus miliaris](https://www.marlin.ac.uk/species/detail/1189): green test and purple spine tips.
- [Ruditapes decussatus](https://www.marlin.ac.uk/species/detail/2202): cream/yellow-brown with darker markings.
- [Mytilus edulis](https://www.marlin.ac.uk/species/detail/1421): blue/purple and brown shells.
- [Ostrea edulis](https://www.marlin.ac.uk/species/detail/1146): cream with brown/bluish growth bands.
- [Ensis siliqua, Amgueddfa Cymru](https://naturalhistory.museumwales.ac.uk/BritishBivalves/Browserecord.php?-recid=54): cream/grey with reddish-brown banding.

## Brood rendering

The previous URCHIN patch replaced only the three texture atlases. Attached
clutches retained their old voxel geometry; carried hermit eggs still used
flat sheets. A flat atlas preview did not represent the actual clutch model.

This revision renders native voxel membranes, raised yolks and developing
embryo markings. Carried eggs use compact geometry; substrate clutches use
wider, individually outlined eggs. Both are volumetric. Hagfish retain their
elongated capsules and filaments. Existing larvae, offspring counts, reserves,
parent attachment, fertilization and hatching data are unchanged.
Only exposed voxel faces are baked. The renderer caches geometry by clutch
kind/count, four development phases, identity and carry mode, with a limit of
128 entries. No random geometry generation runs every frame for a cached mesh.

`ReproductionVisual.eggs` remains a compatibility sampling API for old fixtures;
the production renderer uses `EggClutchMesh.faces`. The new preview fixture is
exported directly by its JUnit integration test, including actual vertices and
UVs, then rendered headlessly with the vanilla entity shader.

## SHELLS2 focused correction
Clam A restores the exact pre-SHELLS shell-growth JSON, UVs and source pigment
for adult, baby and grown-baby routes. Alternate palettes use that original UV.
Eggs retain their geometry, with stronger directional pigment shading and highlights.
Baby mantis and turban snail geometry, textures and runtime transparency are unchanged.
LARVAL_BABIES shows the actual larvae and their translucent materials, not hermit carriers.
This correction runs focused visual/mesh checks and compilation, not the full prior suite.

SHELLS3: run `python tools/assets/shell_variant_detail.py` after `shell_phenotypes.py`.
Variants B-D use dedicated visual JSON with native UV pitch; A remains exact.
Construction indices, hinges and canonical fragment positions are preserved.
