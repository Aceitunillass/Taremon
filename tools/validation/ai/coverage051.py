"""Static architecture boundaries complement live registry coverage in Unified051GameTests."""
from pathlib import Path
import json
r=Path(__file__).resolve().parents[3];s=r/'modules/taremon-shores/src/main/java/com/taremon/shores';b=r/'modules/anchorlib-biology/src/main/java/com/taremon/anchorlib/biology/ai';errors=[]
rows={
 'ArticulatedBody':('entity/ArticulatedBody.java','intentRegistry.decide','AnimalBehavior.pulse'),
 'FlightBody':('entity/FlightBody.java','intentRegistry.decide','AnimalBehavior.pulse'),
 'MetabolicBody':('fauna/MetabolicBody.java','intents.decide','AnimalBehavior.pulse'),
 'ModularFeeding':('biology/ModularFeeding.java','intentRegistry.decide','AnimalBehavior.pulse'),
 'SettlementFilterFeeding':('biology/SettlementFilterFeeding.java','intentRegistry.decide','AnimalBehavior.pulse'),
 'PorousFilterFeeding':('ecology/PorousFilterFeeding.java','IntentRegistry.select','decisions.brain.pulse'),
}
for name,(path,selection,execution)in rows.items():
 text=(s/path).read_text()
 for token in [selection,execution]:
  if token not in text:errors.append(name+' missing '+token)
 if 'NormalizedUtility.decide('in text or 'new GoalExecution('in text:errors.append(name+' bypasses common architecture')
for p in (r/'modules').glob('*/src/main/java/**/*.java'):
 if p.name!='AnimalBrain.java' and ('new GoalExecution('in p.read_text()or'new com.taremon.anchorlib.biology.ai.GoalExecution('in p.read_text()):errors.append(str(p)+' owns a private executor')
assert 'if (shrimpBurrow.decide(this, a, now)) return;'not in(s/'entity/ArticulatedBody.java').read_text()
result={'ok':not errors,'architecture':'UTILITY_REACTIVE_051','animalAdapters':list(rows),'aggregateRepresentation':'Plancton conserva cohortes y el núcleo numérico Utility; no se crean cerebros ni entidades por partícula. ReefSymbiont es una microalga, no fauna.','errors':errors}
out=r/'build/reports/audit051/architecture-coverage.json';out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps(result,indent=2)+'\n');print(json.dumps(result,indent=2));raise SystemExit(bool(errors))
