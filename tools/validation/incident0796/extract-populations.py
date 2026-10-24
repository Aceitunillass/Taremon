import nbtlib,struct,collections,json,pathlib
import sys
root=pathlib.Path(sys.argv[1])
a=nbtlib.load(root/'save/El Kariba/data/taremon_shores_ecosystems.dat')['data']['Anchors'][0]
loci=['PRIMARY_VALUE','DEPRIVATION_TOLERANCE','CRISIS_PRIORITY','DRIVE_INTENSITY','ACTION_COST_SENSITIVITY','ACTION_THRESHOLD','PERSISTENCE','RISK_TOLERANCE','METABOLIC_EFFICIENCY','DEPRIVATION_RESILIENCE','RECOVERY_EFFICIENCY','OXYGEN_TOLERANCE','HABITAT_PLASTICITY','FERTILITY','MATURATION_RATE','LONGEVITY','PHENOTYPIC_VARIANT']
categories=[['RESOURCE','ENERGY','CONDITION','SAFETY','ENVIRONMENT','REPRODUCTION'],['RESOURCE_DEPRIVATION','LOW_ENERGY','LOW_CONDITION','THREAT_STRESS','POOR_ENVIRONMENT'],['ACQUIRE_RESOURCE','REST_RECOVER','SEEK_SAFETY','IMPROVE_ENVIRONMENT','REPRODUCE','CONTINUE_COMMITTED_ACTION']]
count=cohorts=0
with (root/'work/incident-populations.bin').open('wb') as f:
 cells=a['Biology']['Cells'];f.write(struct.pack('>i',len(cells)*2))
 for cell in cells:
  for field in ['PhytoGenetics','ZooGenetics']:
   p=cell[field]; cs=p['Cohorts'];f.write(struct.pack('>qqdi',int(cell['Seed']),int(p['Births']),float(p['DivisionMass']),len(cs)))
   for c in cs:
    g=c['Genome17'];v=[]
    for i,k in enumerate(loci):
     x=g[k];v.append(categories[i].index(str(x)) if i<3 else ord(str(x))-65 if i==16 else int(x))
    f.write(bytes(v));f.write(struct.pack('>d',float(c['Fraction'])))
   count+=1;cohorts+=len(cs)
print(json.dumps({'populations':count,'cohorts':cohorts,'cells':len(cells),'anonymous_fixture_bytes':(root/'work/incident-populations.bin').stat().st_size}))
