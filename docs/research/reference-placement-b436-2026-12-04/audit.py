"""Offline audit of B435 source placement; does not judge semantic fidelity."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
DATA = ROOT / 'tmp/quality-research-2026-12-03'
OUT = Path(__file__).resolve().parent

def audit(units, ids, final=False):
    position = {value: index for index, value in enumerate(ids)}
    seen = set()
    previous = -1
    rows = []
    for index, unit in enumerate(units):
        references = {ref for p in unit['paragraphs'] for ref in p['sourceIds']}
        end = unit['sourceIds'][-1] if final else unit['endSourceId']
        current = position.get(end)
        ordered = current is not None and current > previous
        expected = ids[previous+1:current+1] if ordered else None
        rows.append({'unit':index+1, 'endSourceId':end,
                     'boundaryAdvances':ordered,
                     'missingWithinRange': [x for x in expected if x not in references] if expected is not None else None,
                     'referencesOutsideRange':sorted(references-set(expected)) if expected is not None else None})
        seen.update(references)
        if current is not None:
            previous = current
    return {'globalMissingReferences':[x for x in ids if x not in seen],
            'unknownReferences':sorted(seen-set(ids)),
            'lastBoundaryIsFinalSource': previous == len(ids)-1,
            'units':rows,
            'semanticCompleteness':'not_proven_by_reference_coverage'}

report = {'experiment':'B436', 'method':'저장된 B435 초기·최종 응답의 원문 ID 배치를 오프라인 재계산', 'cases':{}}
for tag in ['without', 'with']:
    prefix = f'r2-b435-publication-{tag}'
    request = json.loads((DATA / f'{prefix}-initial-request.json').read_text())
    payload = json.loads(request['contents'][0]['parts'][0]['text'])
    ids = [p['id'] for p in payload['passages']]
    initial = json.loads((DATA / f'{prefix}-initial-output.json').read_text())['readingUnits']
    final = json.loads((DATA / f'{prefix}-completion.json').read_text())['readingUnits']
    result = {'initial':audit(initial,ids), 'final':audit(final,ids,True)}
    assert not result['initial']['globalMissingReferences']
    assert not result['initial']['unknownReferences']
    assert result['final']['lastBoundaryIsFinalSource']
    assert all(u['boundaryAdvances'] and not u['missingWithinRange'] and not u['referencesOutsideRange'] for u in result['final']['units'])
    report['cases'][tag] = result
report['findings'] = [
    '초기 응답 둘 다 16개 원문 ID를 전부 참조했다. 전역 ID 누락과 단위 내 누락은 다르다.',
    'without: section-2와 section-3을 뒤 단위로 이동시켜 첫 단위의 연속 범위에 구멍이 생겼다.',
    'with: section-16으로 끝낸 뒤 section-15로 되돌아가 경계 순서가 역전되었다.',
    '주제별 재배치가 관측되나 모델 내부 원인이나 지침 한 문장이 원인이라는 인과는 확정하지 않는다.',
    'ID를 자동 추가하거나 경계만 정렬하면 해설 내용과 원문 스크롤의 대응을 깨뜨릴 수 있다. 검증 완화나 자동 승인하지 않는다.',
    '양쪽 초기 응답의 전체 ID 완비는 수치·귀속·조건·확신 강도의 의미 보존을 증명하지 않는다.'
]
report['nextExperiment'] = {
    'proposal':'원문 전체를 읽은 뒤 연속 범위 계획을 먼저 확정하고, 해당 범위와 전체 맥락을 함께 사용해 해설 생성하는 기존 연구를 비교',
    'controls':['현재 단일 생성+복구와 동일 원문·모델 비교','전체 호출 시간·토큰 포함','짧은 문장 반복뿐 아니라 의견 왕복·긴 기술 안내 포함'],
    'qualityGates':['원문 ID 완비','원문 순서 연결','화자·조건·추정 강도 보존','자연스러운 서사','주제당 지나친 거대 단위 회피'],
    'caution':'기존 계획 분리 실험을 먼저 확인하며 단순히 호출을 늘리는 후보를 중복 실행하지 않는다.'
}
report['productionChange'] = False
(OUT/'experiment.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print(json.dumps(report['cases'],ensure_ascii=False,indent=2))
