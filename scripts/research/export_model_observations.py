"""Offline descriptive snapshot of Gemini/Groq ledgers; never calls providers."""
import argparse
import hashlib
import html
import json
import math
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path


def aggregate(provider, records):
    if len({r['label'] for r in records}) != len(records):
        raise ValueError('Duplicate task labels: refuse to double count')
    models = defaultdict(lambda: {'http': Counter(), 'latencies': [], 'tokens': defaultdict(list), 'attempts': 0})
    missing = 0
    for task in records:
        attempts = task.get('attempts', [])
        missing += max(0, (task.get('httpCalls') or 0) - len(attempts))
        for attempt in attempts:
            row = models[attempt.get('model') or task['model']]
            row['attempts'] += 1
            status = attempt.get('http')
            row['http'][str(status) if status is not None else 'unreported'] += 1
            if status is not None and 200 <= status < 300 and isinstance(attempt.get('elapsedMs'), (int, float)):
                row['latencies'].append(attempt['elapsedMs'])
            usage = attempt.get('providerUsage') or {}
            values = ({'input': usage.get('prompt_tokens'), 'outputProviderNative': usage.get('completion_tokens'),
                       'reasoning': usage.get('reasoning_tokens')} if provider == 'Groq' else
                      {'input': attempt.get('inputTokens'), 'outputProviderNative': attempt.get('outputTokens'),
                       'reasoning': attempt.get('thinkingTokens')})
            for key, value in values.items():
                if isinstance(value, (int, float)) and not isinstance(value, bool):
                    row['tokens'][key].append(value)
    result = []
    for model, row in sorted(models.items()):
        n = row['attempts']
        success = sum(count for status, count in row['http'].items() if status.isdigit() and 200 <= int(status) < 300)
        latencies = sorted(row['latencies'])
        result.append({'provider': provider, 'model': model, 'recordedAttempts': n,
                       'http2xx': success, 'http2xxRateOverRecordedAttempts': success / n,
                       'httpStatusCounts': dict(row['http']),
                       'successLatencyP50Ms': latencies[math.ceil(len(latencies)*.5)-1] if latencies else None,
                       'successLatencyP95Ms': latencies[math.ceil(len(latencies)*.95)-1] if latencies else None,
                       'successLatencySamples': len(latencies),
                       'tokens': {key: {'knownSum': sum(row['tokens'][key]) if row['tokens'][key] else None,
                                        'reportedAttempts': len(row['tokens'][key]),
                                        'unreportedAttempts': n-len(row['tokens'][key])}
                                  for key in ['input','outputProviderNative','reasoning']},
                       'outputSemantics': 'completion includes reasoning; do not add reasoning again' if provider == 'Groq'
                                          else 'candidate output excludes separately reported thinking',
                       'semanticAccuracy': None})
    return result, missing


def export(ledger_dir, output_dir):
    all_rows=[]; provenance=[]
    for provider,name in [('Gemini','ledger.json'),('Groq','groq-ledger.json')]:
        raw=(ledger_dir/name).read_bytes(); records=json.loads(raw)
        rows,missing=aggregate(provider,records);all_rows.extend(rows)
        provenance.append({'file':name,'sha256':hashlib.sha256(raw).hexdigest(),'taskRecords':len(records),
                           'recordedAttempts':sum(row['recordedAttempts'] for row in rows),
                           'declaredCallsWithoutAttemptRecord':missing})
    notes=['Accumulated research observations, not a controlled model ranking or production SLA.',
           'HTTP success is not structural or semantic success. Semantic accuracy is not inferred.',
           'Token sums contain reported attempts only; missing is not zero. Task usage is not added.',
           'Gemini candidate output excludes separately reported thinking; Groq completion includes reasoning.',
           'Latency is per successful HTTP attempt, not time to complete an article or a multistage task.',
           'Model names are recorded historical request names, not a recommendation of current availability.',
           'This HTML/JSON is a snapshot. The research runners continue recording their own ledgers automatically.']
    output_dir.mkdir(parents=True,exist_ok=True)
    data={'generatedAtUtc':datetime.now(timezone.utc).isoformat(),'newApiCalls':0,'sources':provenance,'models':all_rows,'notes':notes}
    (output_dir/'model-observations.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')
    def number(v):return '미보고' if v is None else f'{v:,.0f}'
    rows=[]
    for row in all_rows:
        token_cells=[]
        for key in ['input','outputProviderNative','reasoning']:
            t=row['tokens'][key];token_cells.append(f"<td>{number(t['knownSum'])}<small>보고 {t['reportedAttempts']}/{row['recordedAttempts']}</small></td>")
        rows.append('<tr><th>'+html.escape(row['provider']+' / '+row['model'])+'</th><td>'+str(row['recordedAttempts'])+'</td><td>'+str(row['http2xx'])+f" ({row['http2xxRateOverRecordedAttempts']:.1%})</td><td>"+str(row['httpStatusCounts'].get('503',0))+'</td><td>'+number(row['successLatencyP50Ms'])+'</td>'+''.join(token_cells)+'</tr>')
    page='''<!doctype html><html lang="ko"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>ScrollFact 모델 관측 통계</title><style>body{font:16px/1.7 system-ui,sans-serif;margin:32px;color:#243044;background:#fafbfc}main{max-width:1400px;margin:auto}.table{overflow:auto}table{border-collapse:collapse;width:100%;background:white}th,td{padding:12px;text-align:left;border-bottom:1px solid #ddd;white-space:nowrap}small{display:block;color:#667085}aside{background:#fff4d8;padding:16px;margin:24px 0}h1{font-size:28px}a{color:#245bb3}</style><main><h1>모델별 연구 관측 통계</h1><p>동일 조건의 성능 순위가 아니에요. 서로 다른 원문·지침·출력 형식·시점의 누적 기록을 집계했어요.</p><aside><b>HTTP 성공 ≠ 답변 정확도</b><br>출력 토큰은 제공자 기준이에요. Gemini는 답변 토큰, Groq는 추론을 포함한 completion 토큰이므로 이 열을 그대로 비교하거나 추론을 다시 더하면 안 돼요. 보고되지 않은 사용량은 0으로 채우지 않았어요.</aside><div class="table"><table><thead><tr><th>제공자 / 요청 모델</th><th>기록된 호출</th><th>HTTP 2xx</th><th>503</th><th>성공 호출 중앙값(ms)</th><th>입력 토큰 합계</th><th>출력 토큰 합계(제공자 기준)</th><th>별도 보고된 추론</th></tr></thead><tbody>'''+''.join(rows)+'''</tbody></table></div><p><b>집계 범위:</b> '''+str(sum(r['recordedAttempts'] for r in all_rows))+'''건의 시도 상세가 있으며, 원장에 선언된 호출 중 상세 기록이 없는 '''+str(sum(r['declaredCallsWithoutAttemptRecord'] for r in provenance))+'''건은 성공률 분모에 임의로 보태지 않았어요.</p><p>전체 기사 분석 완료 시간·의미 정확도·서비스 성공률은 이 표에서 계산하지 않았어요. 요청 기록이 없는 호출은 JSON의 declaredCallsWithoutAttemptRecord에 별도로 남겼어요.</p><p><a href="latest-review.html">실제 답변과 원문 대조하기</a> · <a href="model-observations.json">집계 근거 JSON</a></p><small>오프라인 스냅샷 · 추가 API 호출 0회</small></main></html>'''
    (output_dir/'model-observations.html').write_text(page)
    return data

if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('ledger_dir',type=Path);parser.add_argument('output_dir',type=Path)
    args=parser.parse_args();data=export(args.ledger_dir,args.output_dir)
    print(json.dumps({'models':len(data['models']),'recordedAttempts':sum(r['recordedAttempts'] for r in data['models']),'newApiCalls':0}))
