"""Audit source boundaries and the complete pre-cleanup runtime resource contract.
Run from any working directory. Does not start Minecraft or modify resources.
"""
from pathlib import Path
import hashlib,json,sys,zipfile
R=Path(__file__).resolve().parents[2]
errors=[]
def require(ok,msg):
    if not ok:errors.append(msg)
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
baseline=json.loads((R/'tests/fixtures/runtime-resource-contract.json').read_text())
actual={}
json_count=0
for m in (R/'modules').iterdir():
    if not m.is_dir():continue
    for p in (m/'src/main/resources').rglob('*'):
        if not p.is_file() or any(part.startswith(".") for part in p.relative_to(R).parts):continue
        rel=p.relative_to(R).as_posix();actual[rel]=digest(p)
        require(not rel.endswith('.nbt'),'Native test structure in production: '+rel)
        if p.suffix=='.json':
            json.loads(p.read_text());json_count+=1
    for p in (m/'src/main/java').rglob('*.java'):
        s=p.read_text()
        require('@GameTest' not in s,'GameTest in main: '+str(p))
        require('CellReadout' not in s and 'CELL_INSPECTOR' not in s,'Retired client feature in production: '+str(p))
for rel,h in baseline['unchanged'].items():require(actual.get(rel)==h,'Runtime resource changed or missing: '+rel)
for rel,h in baseline['modified'].items():require(actual.get(rel)==h,'Intentional resource contract differs: '+rel)
for rel,h in baseline.get('added',{}).items():require(actual.get(rel)==h,'New resource changed or missing: '+rel)
for rel in baseline['removed']:require(rel not in actual,'Retired resource remains: '+rel)
expected=set(baseline['unchanged'])|set(baseline['modified'])|set(baseline.get('added',{}))
require(set(actual)==expected,'Resource manifest differs: '+str(sorted(set(actual)^expected)))
# Resolve JSON model references across namespaces supplied by all modules.
asset_roots={}
for m in (R/'modules').iterdir():
    assets=m/'src/main/resources/assets'
    if assets.exists():
        for p in assets.iterdir():
            if p.is_dir():asset_roots.setdefault(p.name,[]).append(p)
refs=0

def exists(ref,folder,suffix):
    global refs
    if not isinstance(ref,str) or ':' not in ref or ref.startswith('#'):return
    namespace,path=ref.split(':',1)
    if namespace in ('minecraft','neoforge') or namespace not in asset_roots:return
    refs+=1
    require(any((p/folder/(path+suffix)).is_file() for p in asset_roots[namespace]),'Missing '+folder+' reference: '+ref)

def model_walk(v):
    if isinstance(v,dict):
        for key,value in v.items():
            if key in ('parent','model'):exists(value,'models','.json')
            if key=='textures' and isinstance(value,dict):
                for texture in value.values():exists(texture,'textures','.png')
            model_walk(value)
    elif isinstance(v,list):
        for value in v:model_walk(value)
for roots in asset_roots.values():
    for a in roots:
        for folder in ['models','blockstates','items']:
            for p in (a/folder).rglob('*.json'):model_walk(json.loads(p.read_text()))
        sound=a/'sounds.json'
        if sound.exists():
            for event in json.loads(sound.read_text()).values():
                for value in event.get('sounds',[]):
                    if isinstance(value,dict) and value.get('type')=='event':continue
                    name=value if isinstance(value,str) else value['name']
                    exists(name if ':' in name else a.name+':'+name,'sounds','.ogg')
# This manifest protects dynamically selected geo/texture/animation variants too;
# text search alone cannot prove them unused. Runtime enumeration lives in JUnit.
archives=[]
if '--archives' in sys.argv:
    for m in (R/'modules').iterdir():
        if not m.is_dir():continue
        jars=list((m/'build/libs').glob('*.jar'))
        require(len(jars)==1,'Expected one production JAR: '+m.name)
        if len(jars)!=1:continue
        with zipfile.ZipFile(jars[0]) as archive:
            names=set(archive.namelist())
            require(not any('/shores/test/' in n or '/anchorlib/validation/' in n or n.endswith('.nbt') for n in names),'Test content in production JAR: '+m.name)
            prefix='modules/'+m.name+'/src/main/resources/'
            for key,h in actual.items():
                if key.startswith(prefix):
                    name=key[len(prefix):]
                    if name == 'META-INF/MANIFEST.MF':
                        def headers(data):
                            out={};last=None
                            for line in data.decode().replace('\r','').splitlines():
                                if line.startswith(' ') and last:out[last]+=line[1:]
                                elif ': ' in line:last,value=line.split(': ',1);out[last]=value
                            return out
                        expected_headers=headers((R/key).read_bytes());packaged_headers=headers(archive.read(name))
                        require(all(packaged_headers.get(k)==v for k,v in expected_headers.items()),'Packaged manifest differs: '+key)
                    else:require(name in names and hashlib.sha256(archive.read(name)).hexdigest()==h,'Packaged resource differs: '+key)
            for key in baseline['removed']:
                if key.startswith(prefix):require(key[len(prefix):] not in names,'Deleted resource retained by build: '+key)
        archives.append(jars[0].name)
report={'ok':not errors,'runtime_resources':len(actual),'unchanged_runtime_resources':len(baseline['unchanged']),
        'removed_resources':len(baseline['removed']),'modified_resources':len(baseline['modified']),
        'added_resources':len(baseline.get('added',{})),'parsed_json':json_count,'resolved_model_texture_sound_references':refs,'production_archives_checked':archives,'errors':errors}
out=R/'build/reports/source-audit.json';out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps(report,indent=2));sys.exit(bool(errors))
