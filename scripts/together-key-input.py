#!/usr/bin/env python3
"""Local macOS Together/NVIDIA key entry. Keychain only; never calls inference."""
import base64
import json
import secrets
import subprocess
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

SERVICES = {'together': 'org.scrollfact.together.api-key.v1', 'nvidia': 'org.scrollfact.nvidia-nim.api-key.v1'}
TOKEN = secrets.token_urlsafe(32)
PAGE = '''<!doctype html><html lang="ko"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>ScrollFact · AI 키 저장</title>
<style>body{font:16px system-ui;background:#f6f7fa;color:#172033;display:grid;place-items:center;min-height:95vh}main{background:white;border:1px solid #e4e7ec;border-radius:24px;padding:36px;width:min(440px,80vw)}h1{font-size:24px}p{line-height:1.7;color:#667085}input,button{box-sizing:border-box;width:100%;padding:14px;border-radius:12px;margin-top:12px;font:inherit}input{border:1px solid #cdd3dc}button{border:0;background:#2463eb;color:white;cursor:pointer}small{color:#667085}</style>
<main><small>ScrollFact · 로컬 보안 설정</small><h1>AI 키 저장</h1><p>키는 이 Mac의 키체인에 저장합니다.<br>기존 Groq 설정은 유지됩니다.</p><form><label for="provider">제공자</label><select id="provider" style="padding:12px;width:100%;margin:12px 0;font:inherit"><option value="together">Together AI</option><option value="nvidia">NVIDIA NIM</option></select><label for="key">API 키</label><input id="key" type="password" autocomplete="off" spellcheck="false" required placeholder="발급받은 키를 붙여 넣으세요"><button>안전하게 저장</button></form><p role="status" id="status"></p><small>저장만 하며 AI 생성 호출이나 결제는 실행하지 않습니다. 두 제공자의 키는 각각 따로 보관합니다. 실제 AI 연결은 별도로 진행합니다.</small></main>
<script>const token=location.hash.slice(1);history.replaceState(null,'',location.pathname);document.querySelector('form').onsubmit=async e=>{e.preventDefault();const field=document.querySelector('input'),button=document.querySelector('button'),status=document.querySelector('#status');button.disabled=true;try{const r=await fetch('/save',{method:'POST',headers:{'Content-Type':'application/json','X-Setup-Token':token},body:JSON.stringify({key:field.value,provider:document.querySelector('select').value})});const d=await r.json();status.textContent=d.message;if(r.ok){field.value='';button.textContent='다른 키도 저장';button.disabled=false;}else button.disabled=false;}catch{status.textContent='저장 서버에 연결하지 못했습니다.';button.disabled=false;}};</script></html>'''


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def respond(self, code, value, content_type='application/json'):
        data = value.encode() if isinstance(value, str) else json.dumps(value, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header('Content-Type', content_type + '; charset=utf-8')
        self.send_header('Cache-Control', 'no-store')
        self.send_header('X-Content-Type-Options', 'nosniff')
        self.send_header('Content-Security-Policy', "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; form-action 'none'")
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.headers.get('Host') != f'127.0.0.1:{self.server.server_port}' or self.path != '/':
            return self.respond(404, {})
        self.respond(200, PAGE, 'text/html')

    def do_POST(self):
        origin = f'http://127.0.0.1:{self.server.server_port}'
        if (self.path != '/save' or self.headers.get('Origin') != origin
                or self.headers.get('Host') != origin[7:]
                or not secrets.compare_digest(self.headers.get('X-Setup-Token', ''), TOKEN)):
            return self.respond(403, {'message': '이 입력창에서 다시 저장해 주세요.'})
        try:
            size = int(self.headers.get('Content-Length', '0'))
            if not 0 < size <= 8192:
                raise ValueError()
            data = json.loads(self.rfile.read(size))
            provider = data.get('provider')
            service = SERVICES[provider]
            key = data['key'].strip()
            if not isinstance(key, str) or not 12 <= len(key) <= 4096 or any(c.isspace() for c in key):
                raise ValueError()
            # Base64 keeps security's interactive grammar safe; stdin avoids process arguments.
            encoded = base64.b64encode(key.encode()).decode()
            command = f'add-generic-password -U -s {service} -a {provider} -w {encoded}\nquit\n'
            subprocess.run(['/usr/bin/security', '-i'], input=command.encode(), capture_output=True, timeout=30, check=True)
            verify = subprocess.run(['/usr/bin/security', 'find-generic-password', '-s', service, '-a', provider, '-w'], capture_output=True, timeout=30, check=True)
            if not secrets.compare_digest(verify.stdout.strip(), encoded.encode()):
                raise ValueError()
            print(provider + ' credential saved in macOS Keychain (value hidden).', flush=True)
            self.respond(200, {'message': ('Together AI' if provider == 'together' else 'NVIDIA NIM') + ' 키를 저장했습니다. 다른 제공자를 선택해 다음 키도 저장할 수 있습니다.'})
        except Exception:
            self.respond(400, {'message': '키 형식 또는 키체인 접근을 확인해 주세요. 평문 파일에는 저장하지 않았습니다.'})


if __name__ == '__main__':
    server = ThreadingHTTPServer(('127.0.0.1', 0), Handler)
    print(f'http://127.0.0.1:{server.server_port}/#{TOKEN}', flush=True)
    server.serve_forever()
