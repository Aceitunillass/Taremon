"""All committed Gecko geometry: structural/UV findings, never an automatic redesign."""
from pathlib import Path
import json,math,collections
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/audit030';O.mkdir(parents=True,exist_ok=True)
findings=[];models=bones=cubes=0
for p in sorted((A/'geo').rglob('*.json')):
 d=json.loads(p.read_text())
 for g in d.get('minecraft:geometry',[]):
  models+=1;desc=g['description'];w,h=desc['texture_width'],desc['texture_height'];bs=g['bones'];names=[b['name']for b in bs];lookup={b['name']:b for b in bs}
  def flag(code,part):findings.append({'file':str(p.relative_to(A)),'code':code,'part':part})
  if len(names)!=len(set(names)):flag('duplicate_bone_names','')
  for b in bs:
   bones+=1;seen=set();anc=set();parent=b.get('parent')
   while parent:
    if parent not in lookup:flag('missing_parent',b['name']);break
    if parent in anc:flag('parent_cycle',b['name']);break
    anc.add(parent);parent=lookup[parent].get('parent')
   for i,c in enumerate(b.get('cubes',[])):
    cubes+=1;where=b['name']+':'+str(i);sig=json.dumps(c,sort_keys=True)
    if sig in seen:flag('identical_cube_in_bone',where)
    seen.add(sig);sz=c['size']
    if any(v<0 for v in sz)or any(not math.isfinite(v)for v in sz+c['origin']):flag('invalid_geometry',where)
    if sum(v==0 for v in sz)>1:flag('zero_area_cube',where)
    if isinstance(c['uv'],dict):
     for face,u in c['uv'].items():
      x,y=u['uv'];du,dv=u['uv_size'];axis=2 if face in ['west','east']else 0;vertical=2 if face in ['up','down']else 1
      if min(x,x+du)<0 or max(x,x+du)>w or min(y,y+dv)<0 or max(y,y+dv)>h:flag('uv_outside_atlas',where+'/'+face)
      if sz[axis]>0 and sz[vertical]>0 and (du==0 or dv==0):flag('zero_uv_visible_face',where+'/'+face)
report={'geometries':models,'bones':bones,'cubes':cubes,'counts':dict(collections.Counter(f['code']for f in findings)),'findings':findings}
(O/'model-audit.json').write_text(json.dumps(report,indent=2));print(json.dumps({k:v for k,v in report.items()if k!='findings'},indent=2));print(json.dumps(findings[:18],indent=2))
