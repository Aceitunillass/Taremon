"""Rebuild the static CP01 catalogue. This is not runtime migration coverage."""
from pathlib import Path
import csv,re,json
ROOT=Path(__file__).resolve().parents[3]
OUT=Path(__file__).resolve().parents[1]
SRC=ROOT/'modules/taremon-shores/src/main/java/com/taremon/shores'
rows=[]
def add(ident,origin,line,family,selector,states,scope):
 rows.append(dict(id=ident,origin=str(origin.relative_to(ROOT)),line=line,family=family,current_selector=selector,states_to_verify=states,scope=scope,biological_capture='COMMON_INPUTS' if family in {'ArticulatedBody','MetabolicBody','ModularBody/ModularFeeding','FlightBody'} else 'PENDING',capture_validation='SHARED_REGISTRY_UNIT' if family in {'ArticulatedBody','MetabolicBody','ModularBody/ModularFeeding','FlightBody'} else 'PENDING',execution_lifecycle='COMMON_FEED_MOTOR' if family == 'PorousBody/PorousFilterFeeding' else 'COMMON_BODY_MOTOR' if family in {'ArticulatedBody','MetabolicBody','ModularBody/ModularFeeding','FlightBody'} else 'PENDING',execution_validation='SHARED_BODY_MATRIX' if family in {'ArticulatedBody','MetabolicBody','ModularBody/ModularFeeding','FlightBody','PorousBody/PorousFilterFeeding'} else 'PENDING',instinct='NOT_MIGRATED',deliberative='NOT_MIGRATED',subconscious='NOT_MIGRATED',arbiter='NOT_MIGRATED',verification='STATIC_ONLY'))
spec=[('ecology/ShoreMorph.java','ArticulatedBody','IntentRegistry.decide','BABY/ADULT; body action states','ANIMAL'),('fauna/FaunaMorph.java','MetabolicBody','IntentRegistry.decide','BABY/ADULT; locomotion and effector states','ANIMAL'),('ecology/CnidarianMorph.java','ModularBody/ModularFeeding','IntentRegistry.decide','PLANULA/POLYP/STROBILATING/MEDUSA; applicability to verify','ANIMAL'),('biology/PlanktonMorph.java','CellResources/SpatialEcosystem','PlanktonBehavior.select + PopulationGenetics.choose','IDLE/SEEK_LIGHT/SEEK_FOOD/FEED/REST/FLEE','AGGREGATE'),('reef/ReefSymbiontMorph.java','ReefSymbiontEntity','PopulationGenetics.choose','FREE/HOSTED; PlanktonBehavior','SHARED_PRODUCER'),('biology/AlgalMorph.java','SessileOrganism','derived activity; physiology','support/growth/respiration; not animal decisions','SHARED_PRODUCER')]
for file,fam,selector,states,scope in spec:
 p=SRC/file
 for n,line in enumerate(p.read_text().splitlines(),1):
  m=re.match(r'^  ([A-Z][A-Z_]+)\s*(?:\(|[,;]\s*$)',line)
  if m:
   ident='taremon_shores:'+m[1].lower()
   if m[1]=='PHYTOPLANKTON':scope='SHARED_PRODUCER'
   if m[1]=='ZOOPLANKTON':scope='AGGREGATE'
   per_type_states = {
    'ANEMONE': 'PLANULA/POLYP; attached/mobile; BABY/ADULT',
    'JELLYFISH': 'PLANULA/POLYP/STROBILATING/MEDUSA; BABY/ADULT',
    'BARNACLE_COLONY': 'PLANULA/POLYP; SettlementFilterFeeding; BABY/ADULT',
   }.get(m[1], states)
   add(ident,p,n,fam,selector,per_type_states,scope)
p=SRC/'ecology/ShoreGuilds.java'
for n,line in enumerate(p.read_text().splitlines(),1):
 m=re.search(r'return "taremon_shores:(gull|boring_sponge|branching_coral_prototype)";',line)
 if not m:continue
 key=m[1]
 fam,sel,states={'gull':('FlightBody','IntentRegistry.decide','BABY/ADULT; flight/parenting states'),'boring_sponge':('PorousBody/PorousFilterFeeding','IntentRegistry.select/execute','COLONY/PROPAGULE/HOSTED/COLLAPSE'),'branching_coral_prototype':('SessileOrganism','derived activity; physiology','support/feed/respiration; no individual AI currently')}[key]
 add('taremon_shores:'+key,p,n,fam,sel,states,'ANIMAL')
for key,file,states in [('egg_clutch','entity/EggClutchEntity.java','CARRIED/ATTACHED/PELAGIC; hatch physiology'),('fauna_larva','entity/EggClutchEntity.java','same shared brood representation'),('gull_nest','entity/GullNestEntity.java','incubation; parental actor lives in FlightBody'),('shell','entity/ShellEntity.java','resource/host; living hosts have separate controllers'),('carcass','entity/CarcassEntity.java','remains/resource')]:
 add('entity:'+key,SRC/file,1,'SUPPORT_ENTITY','lifecycle/physics; review no-op adapter',states,'SUPPORT_REVIEW')
assert len({r['id'] for r in rows})==len(rows)
with (OUT/'AI_COVERAGE.csv').open('w',newline='') as f:
 w=csv.DictWriter(f,rows[0].keys());w.writeheader();w.writerows(rows)
evidence=[]
pattern=re.compile(r'IntentRegistry|NormalizedUtility\.(choose|decide)|UtilityEngine\.select|genes\.choose|populationGenetics\(\)\.choose|AnimalBehavior\.pulse|private void select\(')
for p in sorted((ROOT/'modules').glob('*/src/main/java/**/*.java')):
 for n,line in enumerate(p.read_text().splitlines(),1):
  if pattern.search(line):evidence.append({'path':str(p.relative_to(ROOT)),'line':n,'source':line.strip()})
with (OUT/'AI_ENTRYPOINTS.csv').open('w',newline='') as f:
 w=csv.DictWriter(f,['path','line','source']);w.writeheader();w.writerows(evidence)
print(json.dumps({'catalogue_rows':len(rows),'morphs':len(rows)-5,'entrypoint_matches':len(evidence),'runtime_verified':0}))
