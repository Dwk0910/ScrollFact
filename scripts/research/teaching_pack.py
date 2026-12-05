"""Offline teaching-pack projection; never reads credentials or invokes a model.

Only exact normalized source reuse is detected. This is not a semantic leakage
or paraphrase detector, and passing it says nothing about model answer quality.
"""
import hashlib
import json
import re

MARKER = '[SCROLLFACT_TEACHING_PACK_V1]'
TASKS = {'narrative', 'opinion', 'context_guard'}


def _text(value):
    if not isinstance(value, str) or not value.strip():
        raise ValueError('Expected nonempty text')
    return value


def _sources(values):
    if not isinstance(values, list) or not values:
        raise ValueError('Expected nonempty source list')
    return [_text(v) for v in values]


def _normalized(value):
    return re.sub(r'\s+', ' ', value).strip()


def _digest(value):
    return hashlib.sha256(json.dumps(value, ensure_ascii=False, sort_keys=True,
                                    separators=(',', ':')).encode()).hexdigest()


def compile_pack(base, catalog, selected_ids, task, reserved_sources, *, contrastive=False):
    """Return prompt and manifest separately, never emit evaluation/reference data.

    reserved_sources contains source text only from the current evaluation and
    held-out cases. The caller must supply every protected case; omission is not
    detectable here. Unknown catalog metadata is never copied to the prompt.
    """
    _text(base)
    if MARKER in base:
        raise ValueError('Supply the original base, not an already augmented prompt')
    if task not in TASKS or not isinstance(contrastive, bool):
        raise ValueError('Invalid task or contrastive flag')
    if not isinstance(selected_ids, list) or not 1 <= len(selected_ids) <= 3:
        raise ValueError('Select one to three examples explicitly')
    if any(not isinstance(i, str) for i in selected_ids) or len(set(selected_ids)) != len(selected_ids):
        raise ValueError('Invalid or duplicate selected IDs')
    rows = catalog.get('examples')
    if not isinstance(rows, list):
        raise ValueError('Catalog examples missing')
    by_id = {}
    for row in rows:
        key = _text(row.get('id'))
        if key in by_id:
            raise ValueError('Duplicate catalog ID')
        by_id[key] = row
    reserved = {_normalized(s) for s in _sources(reserved_sources)}
    projected = []
    for key in selected_ids:
        if key not in by_id:
            raise ValueError('Unknown example ID')
        row = by_id[key]
        if row.get('task') != task or row.get('origin') != 'assistant_authored_synthetic':
            raise ValueError('Task mismatch or non-teaching origin')
        source = _sources(row.get('source'))
        if any(_normalized(s) in reserved for s in source):
            raise ValueError('Example reuses protected evaluation source')
        answer = row.get('exemplar')
        if not isinstance(answer, (str, dict)) or not answer:
            raise ValueError('Example answer missing')
        item = {'source': source, 'correctAnswer': answer}
        if contrastive:
            item['wrongAnswer'] = _text(row.get('counterexample'))
            item['whyWrong'] = _text(row.get('teachingPoint'))
        projected.append(item)
    payload = json.dumps(projected, ensure_ascii=False, separators=(',', ':'))
    instruction = ('다음은 실제 분석 대상과 다른 교육용 예시다. 실제 출력은 요청 스키마를 따른다. '
                   '예시의 인물·사실을 대상 글에 옮기지 않는다. wrongAnswer는 잘못된 답이며 따라 쓰지 않는다. '
                   '예시가 외부 사실 확인이나 품질 검증 결과라는 뜻은 아니다.')
    prompt = base + '\n\n' + MARKER + '\n' + instruction + '\n' + payload
    manifest = {
        'task': task, 'selectedIds': selected_ids[:], 'contrastive': contrastive,
        'baseDigest': _digest(base), 'projectedExamplesDigest': _digest(projected),
        'protectedSourceDigest': _digest(sorted(reserved)), 'promptDigest': _digest(prompt),
        'addedCharacters': len(prompt)-len(base), 'addedUtf8Bytes': len(prompt.encode())-len(base.encode()),
        'tokenUsage': None, 'tokenUsageNote': 'Must measure provider usage; characters are not tokens',
        'qualityStatus': 'not_evaluated', 'leakageCheck': 'exact_whitespace_normalized_sources_only',
    }
    return prompt, manifest
