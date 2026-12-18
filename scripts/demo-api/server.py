#!/usr/bin/env python3
"""Local, article-scoped replay API. No AI calls, credentials, or upstream proxy.

Run: python3 scripts/demo-api/server.py --port 8088
Existing extension: Settings > Advanced > server http://127.0.0.1:8088.
Only the requested KBS article is accepted. Existing frontend remains unchanged.
"""
import argparse
import copy
import gzip
import json
import re
import threading
import time
import uuid
from datetime import datetime, timezone
from native_extract import extract_native
from reply_guard import review as review_reply
from email.parser import BytesParser
from email.policy import default
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit

HERE = Path(__file__).resolve().parent
TARGET = '/article/056/0012310537'
JOBS = {}
LOCK = threading.Lock()
PROFILE = dict(id='ScrollFact-demo', hasKey=False, provider='demo', model='네이티브 수집 · Codex 해석 · 가상 SSE', follow=True, mode='reader')

def compare_grant(quote, paragraph, minutes):
    """Compare the article's thresholds and amount only on an explicit request."""
    def thresholds(text):
        return re.search(r'총투자(?:금액)?\s*(\d+)억(?:\s*원)?\s*이상(?:이고|,)\s*상시\s*고용(?:\s*인원이)?\s*(\d+)명\s*이상', text)

    claim, evidence = thresholds(quote), thresholds(minutes['quote'])
    payment = re.search(r'투자보조금\s*(\d+)억\s*원', paragraph)
    grant = re.search(r'(\d+)억(?:\s*원)?을\s*지원', minutes['quote'])
    matches = (claim and evidence and claim.groups() == evidence.groups()
               and payment and grant and payment[1] == grant[1])
    if matches:
        explanation = (f"도의회 회의록의 투자 {evidence[1]}억 원 이상, 상시 고용 {evidence[2]}명 이상, "
                       f"지원액 {grant[1]}억 원이 기사와 일치해요. 현재 고용 인원과 환수 여부는 별도로 확인해야 해요.")
    else:
        explanation = "회의록에서 기사의 투자·고용 조건과 지원액이 모두 일치하는지 확인하지 못했어요."
    return dict(quote=quote, status='supported' if matches else 'uncertain', explanation=explanation,
                citations=[dict(minutes, relation='supports' if matches else 'context')],
                perspectives=[], readPageCount=1)

def research_result(job, request):
    source_id, quote = request.get('sourceId'), request.get('quote')
    result = job['result']
    source = next((p for p in result['passages'] + result['comments'] if p['id'] == source_id), None)
    if not source or not isinstance(quote, str) or not quote.strip() or quote not in source['text']:
        raise ValueError('요청한 구절이 이 분석의 원문에 없음')
    prepared = json.loads((HERE / 'research.json').read_text())
    record = next((r for r in prepared['records'] if r['quote'] == quote), None)
    if record is None:
        raise ValueError('이 구절을 뒷받침할 근거를 확인하지 못했어요.')
    if record.get('onDemand') == 'grant':
        record = compare_grant(quote, source['text'], prepared['sources']['grant'])
    return dict(copy.deepcopy(record), analysisId=job['id'], sourceId=source_id,
                verificationScope='retrieved_excerpts', completedAt=datetime.now(timezone.utc).isoformat(),
                demo=dict(prepared=True, researchedAt=prepared['reviewedAt'], liveSearch=False))

def apply_opinions(result):
    result['context'] = result.get('context') or result.get('documentContext') or {}
    apply_verified(result)
    path = HERE / 'opinions.json'
    prepared = json.loads(path.read_text()) if path.exists() else {'groups': {}, 'comments': []}
    by_text = {c['text']: c for c in prepared['comments']}
    originals = {c['id']: c['text'] for c in result['comments']}
    parents = result['context'].get('commentParents', {})
    groups, interpretations = {}, []
    for comment in result['comments']:
        spec = by_text.get(comment['text'])
        if spec is None:
            continue
        parent_text = originals.get(parents.get(comment['id']))
        if parent_text:
            spec = next((dict(spec, **variant) for variant in spec.get('repliesTo', []) if variant['parentText'] == parent_text), spec)
        key = spec['group']
        if key not in groups:
            groups[key] = dict(prepared['groups'][key], entries=[])
        groups[key]['entries'].append(dict(blockId=comment['id'], quote=comment['text'], reason=spec['position']))
        interpretations.append(dict(blockId=comment['id'], target=prepared['target'], position=spec['position'], reason=spec.get('reason', ''), qualification=spec.get('qualification', '')))
    result['perspectives'] = list(groups.values())
    result['commentInterpretations'] = interpretations
    total, done = len(result['comments']), len(interpretations)
    result['opinionStatus'] = 'no_comments' if not total else 'analyzed' if total == done else 'partial' if done else 'not_analyzed'
    result['demo'].update(scope='native_article_and_comments', interpretedComments=done, pendingComments=total-done)
    result['issues'] = [] if done == total else [dict(stage='opinions',code='prepared_interpretation_pending',message=f'수집 댓글 {total}개 중 {total-done}개 해설 작성 대기')]
    output = HERE.parent.parent / 'tmp/demo-api'
    output.mkdir(parents=True, exist_ok=True)
    (output/'latest-result.json').write_text(json.dumps(result,ensure_ascii=False,indent=2))
    return result

def apply_verified(result):
    prepared = json.loads((HERE / 'research.json').read_text())
    opinions = {r['quote']: r['explanation'] for r in prepared['records'] if r.get('opinion')}
    for block in result['sourceBlocks']:
        passage = next((p for p in result['passages'] if p['id'] == block['id']), None)
        if not passage:
            continue
        block['checks'] = [dict(quote=r['quote'], status='supported', reason=r['explanation'],
            evidence=[{k:c[k] for k in ('url','quote','title','sourceType')} for c in r['citations']])
            for r in prepared['records'] if not r.get('onDemand') and r['status']=='supported' and r['quote'] in passage['text']]
        block['checks'].extend(dict(quote=q, status='opinion', reason=reason, evidence=[])
                               for q, reason in opinions.items() if q in passage['text'])
    verified = sum(bool(c['evidence']) for b in result['sourceBlocks'] for c in b['checks'])
    result['verificationStatus'] = 'partial' if verified else 'not_requested'
    result['demo']['verifiedClaims'] = verified
    def ref(text):
        p = next(p for p in result['passages'] if text in p['text'])
        return dict(sourceId=p['id'],quote=text)
    cards = []
    for i, spec in enumerate(json.loads((HERE/'article.json').read_text())['cards']):
        card = {k:spec[k] for k in ('kind','heading','explanation','boundary')}
        card.update(id=f'demo-context-{i+1}',anchor=ref(spec['anchor']),related=[ref(q) for q in spec['related']])
        if 'comparison' in spec:
            card['layout'] = dict(comparison=[dict(label=p['label'],text=p['text'],sourceId=ref(p['quote'])['sourceId']) for p in spec['comparison']],conditions=[])
        cards.append(card)
    result['contextGuard']['cards'] = cards

def make_result(meta, html, job_id):
    fixture = json.loads((HERE / 'article.json').read_text())
    page = extract_native(html, meta['url'])
    passages, comments = page['passages'], page['comments']
    output = HERE.parent.parent / 'tmp/demo-api'
    output.mkdir(parents=True, exist_ok=True)
    (output/'native-page.json').write_text(json.dumps(page,ensure_ascii=False,indent=2))
    def quote(text):
        matches = [p for p in passages if text in p['text']]
        if not matches:
            raise ValueError('분석 대상과 기사 본문이 달라졌어요: ' + text[:30])
        return dict(sourceId=matches[0]['id'], quote=text)
    cards = []
    for i, spec in enumerate(fixture['cards']):
        card = {k: spec[k] for k in ('kind', 'heading', 'explanation', 'boundary')}
        card.update(id=f'demo-context-{i+1}', anchor=quote(spec['anchor']), related=[quote(q) for q in spec['related']])
        if 'comparison' in spec:
            card['layout'] = dict(comparison=[dict(label=p['label'], text=p['text'], sourceId=quote(p['quote'])['sourceId']) for p in spec['comparison']], conditions=[])
        cards.append(card)
    result = dict(schemaVersion='1.0', kind='original', analysisId=job_id, snapshotId=meta['snapshotId'],
        document=dict(url=meta['url'], title=meta['title']), htmlBytes=len(html.encode()), passages=passages,
        comments=comments, images=[dict(**image,included=False,failure='이미지 픽셀은 분석하지 않았어요. 원문 캡션을 표시해요.') for image in page['images']], commentAreaDetected=page['commentAreaDetected'],
        sourceBlocks=[dict(id=p['id'], kind='body', title='', summary=p['text'], checks=[]) for p in passages] + [dict(id=c['id'],kind='opinion',title='',summary=c['text'],checks=[]) for c in comments] + [dict(id=i['id'],kind='body',title='',summary=i['caption'],checks=[]) for i in page['images']],
        overview=fixture['overview'], readingUnits=[], readingMode='selective', perspectives=[],
        opinionStatus='no_comments', commentInterpretations=[], verificationStatus='not_requested',
        contextGuard=dict(status='completed', cards=cards, rejected=0),
        stages=[dict(stage='context', model='네이티브 수집 · Codex 작성 해석 · 준비 응답 재생', inputTokens=0, outputTokens=0)],
        inputTokens=0, outputTokens=0, issues=[],
        demo=dict(prepared=True, scope='native_article_and_comments', simulatedDurationSeconds=8.4), context=page.get('context'), linkedSourceUrls=page['sourceUrls'])
    return apply_opinions(result)

def state(job):
    elapsed = time.monotonic() - job['started']
    if job.get('cancelled'):
        return dict(analysisId=job['id'], snapshotId=job['result']['snapshotId'], status='failed', error='분석을 중단했어요.')
    identity = dict(analysisId=job['id'], snapshotId=job['result']['snapshotId'])
    if elapsed >= 8.4:
        return dict(**identity, status='completed')
    return dict(**identity, status='running', phase='extracting' if elapsed < .8 else 'summarizing',
        progress=dict(stage='reading_body' if elapsed < 3.0 else 'reading_context', operation='reading_body' if elapsed < 3.0 else 'reading_context',
        paragraphs=len(job['result']['passages']), comments=len(job['result']['comments']), images=len(job['result']['images']), imagesCompleted=0, imagesFailed=0,
        commentAreaDetected=job['result']['commentAreaDetected'], attempt=1, maxAttempts=1, retryAt=0))

def event(job):
    elapsed = time.monotonic() - job['started']
    r = job['result']
    count = min(len(r['contextGuard']['cards']), max(0, int((elapsed-2.4)/.8)))
    preview = None
    if elapsed >= 3.2:
        report = copy.deepcopy(r['contextGuard'])
        report['cards'] = report['cards'][:count]
        report['status'] = 'completed' if count == len(r['contextGuard']['cards']) else 'partial'
        preview = dict(revision=count+1, document=r['document'], passages=r['passages'], overview=r['overview'], readingUnits=[], contextGuard=report)
    draft = dict(revision=1, text=r['overview'][:max(0,int((elapsed-.8)*75))]) if .8 <= elapsed < 3.2 else None
    return dict(job=state(job), preview=preview, draft=draft, contextDraft=None)

class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        print(time.strftime('%H:%M:%S'), fmt % args, flush=True)

    def headers_out(self, status, content_type='application/json; charset=utf-8', length=None):
        self.send_response(status)
        origin = self.headers.get('Origin', '')
        if origin.startswith(('chrome-extension://', 'whale-extension://', 'http://127.0.0.1:', 'http://localhost:')):
            self.send_header('Access-Control-Allow-Origin', origin)
        self.send_header('Vary', 'Origin')
        self.send_header('Access-Control-Allow-Headers', 'Content-Type, Idempotency-Key, Last-Event-ID, X-Reply-Session')
        self.send_header('Access-Control-Allow-Methods', 'GET, POST, DELETE, OPTIONS')
        self.send_header('Access-Control-Allow-Private-Network', 'true')
        self.send_header('Access-Control-Expose-Headers', 'X-ScrollFact-Events, X-ScrollFact-Demo')
        self.send_header('X-ScrollFact-Events', '1')
        self.send_header('X-ScrollFact-Demo', 'prepared-response')
        self.send_header('Content-Type', content_type)
        self.send_header('Cache-Control', 'no-store')
        if length is not None:
            self.send_header('Content-Length', str(length))
        self.end_headers()

    def reply(self, status, data):
        raw = json.dumps(data, ensure_ascii=False).encode()
        self.headers_out(status, length=len(raw))
        self.wfile.write(raw)

    def do_OPTIONS(self):
        self.headers_out(204, length=0)

    def do_POST(self):
        retry = re.fullmatch(r'/v1/analyses/([a-f0-9-]+)/retry', self.path)
        if retry:
            job = JOBS.get(retry[1])
            return self.reply(200, apply_opinions(job['result'])) if job else self.reply(404, dict(detail='분석 작업을 찾지 못했어요.'))
        size = int(self.headers.get('Content-Length', '0'))
        if not 0 < size <= 6*1024*1024:
            return self.reply(413, dict(detail='요청 크기를 초과했어요.'))
        raw = self.rfile.read(size)
        if self.path in ('/v1/reader/reply-guard', '/v1/reader/reply-guard/stream'):
            try:
                review_input = json.loads(raw)
                answer = review_reply(review_input)
            except (ValueError, KeyError, TypeError, OSError) as exc:
                return self.reply(422, dict(detail=str(exc)))
            switching = review_input.get('style', 0) in (1, 2)
            if not self.path.endswith('/stream'):
                if not switching:
                    time.sleep(4.0)
                return self.reply(200, answer)
            self.headers_out(200, 'text/event-stream; charset=utf-8')
            def send(name, data):
                self.wfile.write(('event: '+name+'\ndata: '+json.dumps(data,ensure_ascii=False)+'\n\n').encode())
                self.wfile.flush()
            try:
                send('status', dict(stage='reviewing',attempt=1,provider='Prepared demo'))
                if switching:
                    send('result', answer)
                    return
                time.sleep(1.8)
                chunks = list(range(24, len(answer['reason'])+24, 24))
                for end in chunks:
                    send('draft',dict(text=answer['reason'][:end],attempt=1))
                    time.sleep(2.2 / len(chunks))
                send('result',answer)
            except (BrokenPipeError, ConnectionResetError):
                pass
            return
        research = re.fullmatch(r'/v1/analyses/([a-f0-9-]+)/research', self.path)
        if research:
            job = JOBS.get(research[1])
            if not job or job.get('cancelled'):
                return self.reply(404, dict(detail='사용 가능한 분석이 없어요.'))
            if state(job)['status'] != 'completed':
                return self.reply(409, dict(detail='본문 분석 완료 후 리서치를 실행해 주세요'))
            try:
                request = json.loads(raw)
                if not isinstance(request, dict):
                    raise ValueError('리서치 요청은 객체여야 함')
                result = research_result(job, request)
            except (ValueError, KeyError, OSError) as exc:
                return self.reply(422, dict(detail=str(exc)))
            self.headers_out(200, 'text/event-stream; charset=utf-8')
            try:
                for message in ['연결된 근거 자료를 확인하고 있어요.', '선택한 원문과 출처·확인 범위를 대조하고 있어요.']:
                    self.wfile.write(('event: progress\ndata: '+json.dumps(dict(message=message),ensure_ascii=False)+'\n\n').encode())
                    self.wfile.flush()
                    time.sleep(.6)
                self.wfile.write(('event: result\ndata: '+json.dumps(result,ensure_ascii=False)+'\n\n').encode())
                self.wfile.flush()
            except (BrokenPipeError, ConnectionResetError):
                pass
            return
        if self.path == '/v1/reader/profile/preferences':
            data = json.loads(raw)
            PROFILE.update(follow=bool(data.get('follow', True)), mode=data.get('mode', 'reader'))
            return self.reply(200, PROFILE)
        if self.path != '/v1/analyses':
            return self.reply(422, dict(detail='지원하지 않는 요청이에요.'))
        try:
            message = BytesParser(policy=default).parsebytes(('Content-Type: '+self.headers.get('Content-Type','')+'\r\n\r\n').encode()+raw)
            parts = {p.get_param('name', header='content-disposition'): p.get_payload(decode=True) for p in message.iter_parts()}
            meta = json.loads(parts['metadata'])
            url = urlsplit(meta['url'])
            if url.scheme != 'https' or url.hostname != 'n.news.naver.com' or url.path != TARGET or meta.get('mode') != 'original':
                return self.reply(422, dict(detail='분석 대상 기사 주소가 일치하지 않아요.'))
            with gzip.GzipFile(fileobj=__import__('io').BytesIO(parts['document'])) as z:
                payload = z.read(20*1024*1024+1)
            if len(payload) > 20*1024*1024:
                raise ValueError('압축 해제 크기 초과')
            job_id = str(uuid.uuid4())
            result = make_result(meta, payload.decode(), job_id)
            job = dict(id=job_id, started=time.monotonic(), result=result)
            with LOCK:
                # Bound memory and preserve idempotency for in-flight/recent requests.
                for old in list(JOBS):
                    if time.monotonic()-JOBS[old]['started'] > 1800:
                        del JOBS[old]
                previous = next((j for j in JOBS.values() if j['result']['snapshotId']==meta['snapshotId']), None)
                if previous:
                    job = previous
                elif len(JOBS) >= 32:
                    return self.reply(429, dict(detail='진행 중인 작업이 많아요.'))
                else:
                    JOBS[job_id] = job
            # Store only prepared result and article text for local contract verification.
            output = HERE.parent.parent / 'tmp/demo-api'
            output.mkdir(parents=True, exist_ok=True)
            (output/'latest-result.json').write_text(json.dumps(job['result'], ensure_ascii=False, indent=2))
            self.reply(202, state(job))
        except (ValueError, KeyError, OSError) as exc:
            self.reply(422, dict(detail=str(exc)))

    def do_GET(self):
        if self.path == '/v1/reader/profile':
            return self.reply(200, PROFILE)
        if self.path == '/v1/reader/status':
            return self.reply(200, dict(configured=True, provider='Prepared demo', model=PROFILE['model'], demo=True))
        match = re.fullmatch(r'/v1/analyses/([a-f0-9-]+)(/events|/result)?', self.path)
        job = JOBS.get(match[1]) if match else None
        if not job:
            return self.reply(404, dict(detail='분석 작업을 찾지 못했어요.'))
        suffix = match[2]
        if suffix == '/events':
            self.headers_out(200, 'text/event-stream; charset=utf-8')
            try:
                while True:
                    data = event(job)
                    self.wfile.write(('event: analysis\ndata: '+json.dumps(data,ensure_ascii=False)+'\n\n').encode())
                    self.wfile.flush()
                    if data['job']['status'] in ('completed','failed'):
                        break
                    time.sleep(.12)
            except (BrokenPipeError, ConnectionResetError):
                pass
        elif suffix == '/result':
            self.reply(200, job['result']) if state(job)['status']=='completed' else self.reply(409, dict(detail='분석 결과를 전송하고 있어요.'))
        else:
            self.reply(200, state(job))

    def do_DELETE(self):
        job = JOBS.get(self.path.rsplit('/',1)[-1])
        if job:
            job['cancelled'] = True
        self.headers_out(204, length=0)

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--port', type=int, default=8088)
    args = parser.parse_args()
    # Preserve the latest public article session across a local replay-server restart.
    saved = HERE.parent.parent / 'tmp/demo-api/latest-result.json'
    if saved.exists():
        previous = json.loads(saved.read_text())
        url = urlsplit(previous['document']['url'])
        if previous.get('demo', {}).get('prepared') and url.hostname == 'n.news.naver.com' and url.path == TARGET:
            JOBS[previous['analysisId']] = dict(id=previous['analysisId'], started=time.monotonic()-9, result=apply_opinions(previous))
    print(f'Prepared-response demo ONLY: http://127.0.0.1:{args.port}; no AI requests', flush=True)
    ThreadingHTTPServer(('127.0.0.1', args.port), Handler).serve_forever()
