"""Compare installed assets and ecology sources with the exact supplied source ZIP.
Run from any directory: python invariants.py --baseline-source INPUT.zip --source ROOT --output REPORT.json
No baseline contract is rewritten by this tool.
"""
from pathlib import Path
import argparse,hashlib,json,zipfile,collections
p=argparse.ArgumentParser();p.add_argument('--baseline-source',type=Path,required=True);p.add_argument('--source',type=Path,required=True);p.add_argument('--output',type=Path,required=True);args=p.parse_args()
r=args.source.resolve()
metadata={f'modules/{m}/src/main/resources/META-INF/neoforge.mods.toml' for m in ['anchorlib','anchorlib-environment','anchorlib-biology','taremon-shores']}
# Explicitly report every production change rather than accepting a broad directory exception.
changed=[];removed=[];added=[];assets_unchanged=0;all_resources_unchanged=0;categories=collections.Counter()
with zipfile.ZipFile(args.baseline_source) as archive:
 names=archive.namelist();prefix=next(n.split('/')[0]+'/' for n in names if n.endswith('/build.gradle') and n.count('/')==1)
 old={n[len(prefix):]:archive.read(n) for n in names if n.startswith(prefix) and not n.endswith('/') and not any(part.startswith('.') for part in Path(n).parts) and ('/src/main/java/' in n or '/src/main/resources/' in n)}
 actual={p.relative_to(r).as_posix():p.read_bytes() for p in (r/'modules').rglob('*') if p.is_file() and not any(part.startswith('.') for part in p.relative_to(r).parts) and ('/src/main/java/' in p.as_posix() or '/src/main/resources/' in p.as_posix())}
 for name,data in old.items():
  if name not in actual:removed.append(name);continue
  if actual[name]!=data:changed.append({'path':name,'before':hashlib.sha256(data).hexdigest(),'after':hashlib.sha256(actual[name]).hexdigest()})
  elif '/src/main/resources/' in name:
   all_resources_unchanged+=1
   if '/assets/' in name:assets_unchanged+=1;categories[Path(name).suffix]+=1
 added=sorted(set(actual)-set(old))
resource_changes=[v['path'] for v in changed if '/src/main/resources/' in v['path']]
report={'baseline_source_sha256':hashlib.file_digest(args.baseline_source.open('rb'),'sha256').hexdigest(),'unchanged_asset_files':assets_unchanged,'unchanged_resource_files':all_resources_unchanged,'unchanged_asset_types':dict(categories),'production_changes':changed,'added_production_files':added,'removed_production_files':removed,'unexpected_resource_changes':sorted(set(resource_changes)-metadata),'metadata_changes':sorted(set(resource_changes)&metadata),'note':'Behavioral navigation fixes are reported as fixes, not exact ecological performance equivalence. All untouched source files are byte-identical to the supplied source.'}
args.output.parent.mkdir(parents=True,exist_ok=True);args.output.write_text(json.dumps(report,indent=2)+'\n')
if removed or report['unexpected_resource_changes']:raise SystemExit('Unexpected removed production file or visual/balance resource change')
print(json.dumps({k:v for k,v in report.items() if k not in ['production_changes']},indent=2))
