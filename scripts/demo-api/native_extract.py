"""Use the production Java parser and its comment/image extraction unchanged."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
CACHE = ROOT / 'tmp/demo-api/native'
SOURCES = ROOT / 'backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis'

def prepare():
    jars = list((ROOT / 'tmp').glob('runtime-*/scrollfact.jar'))
    jar = max(jars, key=lambda p: p.stat().st_mtime)
    sources = [HERE / 'NativeExtract.java', SOURCES / 'HtmlParser.java', SOURCES / 'CommentExtractor.java']
    fingerprint = hashlib.sha256((str(jar)+str(jar.stat().st_mtime_ns)).encode()+b''.join(p.read_bytes() for p in sources)).hexdigest()
    marker = CACHE / 'fingerprint'
    java_home = subprocess.check_output(['/usr/libexec/java_home'], text=True).strip() if os.uname().sysname == 'Darwin' else os.environ['JAVA_HOME']
    cp = os.pathsep.join(str(CACHE / p) for p in ('bridge', 'BOOT-INF/classes', 'BOOT-INF/lib/*'))
    if not marker.exists() or marker.read_text() != fingerprint:
        CACHE.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(jar) as archive:
            for name in archive.namelist():
                if name.startswith(('BOOT-INF/classes/', 'BOOT-INF/lib/')):
                    archive.extract(name, CACHE)
        (CACHE / 'bridge').mkdir(exist_ok=True)
        subprocess.run([java_home+'/bin/javac', '-encoding', 'UTF-8', '-cp', cp, '-d', str(CACHE/'bridge'), *map(str,sources)], check=True, capture_output=True)
        marker.write_text(fingerprint)
        (CACHE/'provenance.json').write_text(json.dumps(dict(runtimeJar=str(jar), currentSources=list(map(str,sources)),fingerprint=fingerprint),indent=2))
    return java_home+'/bin/java', cp

def extract_native(html, url):
    java, cp = prepare()
    process = subprocess.run([java, '-cp', cp, 'NativeExtract', url], input=html, text=True, capture_output=True, timeout=25)
    if process.returncode:
        raise ValueError('네이티브 원문 추출 실패: '+process.stderr[-1500:])
    return json.loads(process.stdout)

if __name__ == '__main__':
    prepare()
    print('Native HtmlParser + CommentExtractor bridge ready')
