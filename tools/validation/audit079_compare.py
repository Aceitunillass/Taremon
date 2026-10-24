"""Compare the original 0.7.8 runtime with current 0.7.9 microbenchmarks.
First run Gradle :taremon-shores:writeValidationClasspath with -PwithPsychology.
Requires JDK 21. Pass the original delivered SOURCE ZIP, never a world/save.
"""
from pathlib import Path
import argparse, json, os, shutil, statistics, subprocess, zipfile, re

ROOT = Path(__file__).resolve().parents[2]
p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--baseline-source', type=Path, required=True)
p.add_argument('--classpath', type=Path, required=True)
p.add_argument('--output', type=Path, required=True)
a = p.parse_args()
a.output.mkdir(parents=True, exist_ok=True)
cp = a.classpath.read_text().strip()
separator = os.pathsep
java_root = Path(os.environ['JAVA_HOME'])/'bin' if os.environ.get('JAVA_HOME') else None
java = str(java_root/'java') if java_root else shutil.which('java')
javac = str(java_root/'javac') if java_root else shutil.which('javac')
if not java or not javac:
    raise SystemExit('JDK 21 java and javac are required')
classes = [
 ('anchorlib','com/taremon/anchorlib/ai/'+name) for name in ['UtilityEngine','SpatialIndex']]
baseline = a.output/'baseline'; baseline.mkdir(exist_ok=True)
sources = []
with zipfile.ZipFile(a.baseline_source) as archive:
    for module, name in classes:
        suffix = '/modules/'+module+'/src/main/java/'+name+'.java'
        matches = [n for n in archive.namelist() if n.endswith(suffix)]
        if len(matches) != 1:
            raise SystemExit('Ambiguous/missing baseline class: '+name)
        target = baseline/(name+'.java'); target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(archive.read(matches[0])); sources.append(str(target))
old_classes = baseline/'classes'; old_classes.mkdir(exist_ok=True)
subprocess.run([javac,'-nowarn','-cp',cp,'-d',str(old_classes),*sources], check=True)
benchmark = a.output/'benchmark'; benchmark.mkdir(exist_ok=True)
source = ROOT/'modules/anchorlib/src/test/java/com/taremon/anchorlib/ai/Audit079Benchmark.java'
subprocess.run([javac,'-nowarn','-cp',cp,'-d',str(benchmark),str(source)], check=True)
results = {}
for version, prefix in [('0.7.8',str(old_classes)+separator),('0.7.9','')]:
    log = subprocess.check_output([java,'-Xms256m','-Xmx512m','-cp',prefix+str(benchmark)+separator+cp,'com.taremon.anchorlib.ai.Audit079Benchmark'], text=True)
    (a.output/(version+'.log')).write_text(log)
    data = {}
    for key, ns, allocation, checksum in re.findall(r'(\S+) ns=(\d+) allocated_bytes=(\d+) checksum=(\S+)',log):
        data.setdefault(key,[]).append(dict(ns=int(ns),allocated_bytes=int(allocation),checksum=checksum))
    results[version] = {k:dict(samples=v,median_ns=statistics.median(x['ns'] for x in v),median_allocated_bytes=statistics.median(x['allocated_bytes'] for x in v)) for k,v in data.items()}
(a.output/'comparison.json').write_text(json.dumps(dict(scope='Shared-VM microbenchmarks; not FPS or world-tick performance',results=results),indent=2)+'\n')
print(json.dumps(results,indent=2))
