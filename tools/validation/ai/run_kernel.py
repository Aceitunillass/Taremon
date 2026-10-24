"""Run the AI ordering-kernel benchmark outside Minecraft; Java 21 is required.
Usage: python run_kernel.py CLASSPATH_FILE detailed|preview OUTPUT_JSON
Use detailed with the baseline 0.4 build and preview with 0.5, in independent JVMs.
"""
from pathlib import Path
import json,os,shutil,subprocess,sys,tempfile
cp=Path(sys.argv[1]).read_text().strip();kernel=sys.argv[2];out=Path(sys.argv[3])
assert kernel in ('detailed','preview')
javac=shutil.which('javac');java=shutil.which('java')
with tempfile.TemporaryDirectory(prefix='taremon-ai-kernel-') as d:
 subprocess.run([javac,'-proc:none','-cp',cp,'-d',d,str(Path(__file__).with_name('AiKernelBenchmark.java'))],check=True)
 result=subprocess.check_output([java,'-Xms256m','-Xmx512m','-cp',d+os.pathsep+cp,'AiKernelBenchmark',kernel],text=True)
 data=json.loads(result.strip().splitlines()[-1]);out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps(data,indent=2));print(json.dumps(data))
