"""Article-bound scripted drafts and opt-in phrase edits."""
import hashlib
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent

def digest(text):
    return hashlib.sha256(text.encode('utf-8')).hexdigest()

def select_case(fixtures, draft, style):
    if type(style) is not int or style not in (0, 1, 2):
        raise ValueError('준비하지 않은 검토 방식임')
    for case in fixtures:
        phrase = case['edit']['draftQuote'] if case.get('matchEditPhrase') else None
        if case['draft'] == draft or (phrase and phrase in draft):
            if not style or not (case.get('edit') or case.get('delete')):
                return case
            variant = case.get('styles', {}).get(str(style))
            if not variant:
                raise ValueError('준비하지 않은 탭임')
            return dict(variant, issue=case['issue'], quote=case['quote'], matchEditPhrase=bool(phrase))
    # Recheck only the exact result of applying a prepared patch.
    for case in fixtures:
        for variant in case.get('styles', {}).values():
            edit = variant['edit']
            part = edit['draftQuote']
            if case['draft'].count(part) == 1 and case['draft'].replace(part, edit['replacement'], 1) == draft:
                return dict(quote=case['quote'], reason=variant['recheck'])
    raise ValueError('준비된 시연 문장과 다름. 미검토 댓글을 정상으로 판정하지 않음')

def review(request):
    if not isinstance(request, dict):
        raise ValueError('답글 요청 형식 오류')
    draft, sources = request.get('draft'), request.get('sources')
    if not isinstance(draft, str) or not isinstance(sources, list) or not sources:
        raise ValueError('초안과 연결 원문이 필요함')
    if request.get('draftVersion') != digest(draft) or request.get('sourceVersion') != digest(json.dumps(sources,ensure_ascii=False,separators=(',',':'))):
        raise ValueError('초안 또는 원문 버전 불일치')
    if not isinstance(request.get('requestId'), str) or not 0 < len(request['requestId']) <= 80:
        raise ValueError('요청 식별자 필요')
    if request.get('userRequest', '').strip():
        raise ValueError('준비하지 않은 직접 수정 요청임')
    fixtures = json.loads((HERE/'reply-guard.json').read_text())['cases']
    spec = select_case(fixtures, draft, request.get('style', 0))
    source = next((s for s in sources if isinstance(s,dict) and isinstance(s.get('id'),str) and isinstance(s.get('text'),str) and spec['quote'] in s['text']), None)
    if source is None:
        raise ValueError('시연에 필요한 기사 원문이 전달되지 않음. 기사 분석 후 다시 확인해 주세요')
    edits=[]
    text=draft
    if spec.get('delete') or spec.get('edit'):
        part=spec.get('delete') or spec['edit']['draftQuote']
        replacement=spec.get('edit', {}).get('replacement', '')
        if replacement and request.get('deletionOnly'):
            raise ValueError('이 제안은 추가·삭제 diff 검토가 필요함')
        # The client requires an unambiguous patch anchor. Keep intervening text
        # byte-for-byte when the same phrase appears more than once.
        if spec.get('matchEditPhrase') and draft.count(part)>1:
            span=draft[draft.index(part):draft.rindex(part)+len(part)]
            replacement=span.replace(part,replacement)
            part=span
        if draft.count(part)!=1:
            raise ValueError('수정 구절이 유일하지 않음')
        index=draft.index(part)
        start=len(draft[:index].encode('utf-16-le'))//2
        end=start+len(part.encode('utf-16-le'))//2
        evidence_kind=spec.get('edit', {}).get('evidenceKind', 'source')
        edits=[dict(id='demo-edit-1',operation='replace' if replacement else 'delete',placement='',issue=spec['issue'],draftQuote=part,replacement=replacement,evidenceKind=evidence_kind,sourceId=source['id'] if evidence_kind=='source' else '',quote=spec['quote'] if evidence_kind=='source' else '',reason=spec['reason'],start=start,end=end)]
        text=draft[:index]+replacement+draft[index+len(part):]
    scope='article_bound_phrase' if spec.get('matchEditPhrase') else 'article_bound_exact_drafts'
    return dict(schemaVersion=2,requestId=request['requestId'],draftVersion=request['draftVersion'],sourceVersion=request['sourceVersion'],needed=bool(edits),status='suggestions_available' if edits else 'no_issue',applicationMode='atomic',text=text,reason=spec['reason'],edits=edits,findings=[],provider='Prepared demo',demo=dict(prepared=True,scope=scope,liveInference=False))
