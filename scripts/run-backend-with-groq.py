#!/usr/bin/env python3
"""Start the backend using an existing ignored .env.groq; never print credentials."""
import base64
import argparse
import os
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--jar', type=Path, help='Run a prebuilt server JAR instead of Gradle bootRun')
parser.add_argument('--java', default='java', help='Java executable for --jar')
parser.add_argument('--reply-provider', choices=['groq','nvidia'], default=os.environ.get('SCROLLFACT_REPLY_GUARD_PROVIDER','groq'))
args = parser.parse_args()
env = os.environ.copy()
key_file = root / '.env.groq'
if not env.get('GROQ_API_KEY') and key_file.is_file():
    for line in key_file.read_text().splitlines():
        if line.strip().startswith('GROQ_API_KEY='):
            env['GROQ_API_KEY'] = line.split('=', 1)[1].strip().strip('\"\'')
if not env.get('GROQ_API_KEY'):
    raise SystemExit('Groq 키를 찾지 못했습니다. 기존 .env.groq 또는 GROQ_API_KEY 환경변수를 확인하세요.')
env['SCROLLFACT_REPLY_GUARD_PROVIDER'] = args.reply_provider
if args.reply_provider == 'nvidia':
    if not env.get('NVIDIA_API_KEY') and sys.platform == 'darwin':
        stored = subprocess.run(['security', 'find-generic-password', '-s', 'org.scrollfact.nvidia-nim.api-key.v1', '-a', 'nvidia', '-w'], capture_output=True)
        if stored.returncode == 0:
            env['NVIDIA_API_KEY'] = base64.b64decode(stored.stdout.strip(), validate=True).decode()
    if not env.get('NVIDIA_API_KEY'):
        raise SystemExit('NVIDIA 키체인 또는 NVIDIA_API_KEY 환경변수가 필요합니다.')
    env['SCROLLFACT_REPLY_GUARD_MODEL'] = 'nvidia/nemotron-3.5-super-vl-120b-a12b'
if args.jar is not None:
    jar = args.jar.resolve()
    if not jar.is_file():
        raise SystemExit('서버 JAR 파일을 찾지 못했습니다.')
    # Keep the same default DB location as Gradle :backend:bootRun.
    raise SystemExit(subprocess.call([args.java, '-jar', str(jar)], cwd=root / 'backend/ScrollFact', env=env))
wrapper = str(root / ('gradlew.bat' if os.name == 'nt' else 'gradlew'))
raise SystemExit(subprocess.call([wrapper, ':backend:bootRun'], cwd=root, env=env))
