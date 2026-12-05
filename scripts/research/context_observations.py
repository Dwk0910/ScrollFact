"""Research-only Context Guard contract. No API calls or semantic approval.

Context usefulness and internal consistency are independent model judgments.
Full source paragraphs are restored server-side, never generated as evidence.
"""
import copy
import hashlib
import json

GUIDANCE = ('additional_context', 'different_subject_comparison', 'none', 'unclear')
OBSERVATIONS = ('internal_mismatch', 'no_internal_mismatch', 'insufficient_internal_context')


def _text(value):
    return isinstance(value, str) and bool(value.strip())


def digest(request):
    raw = json.dumps(request, ensure_ascii=False, sort_keys=True, separators=(',', ':'))
    return hashlib.sha256(raw.encode()).hexdigest()


def project(case):
    """Whitelist original fields: never forward expected outcomes or annotations."""
    passages = case.get('passages')
    anchors = case.get('anchorSourceIds')
    if not isinstance(passages, list) or not passages or not isinstance(anchors, list) or not anchors:
        raise ValueError('Original passages and selected anchors required')
    clean, ids = [], set()
    for p in passages:
        if not isinstance(p, dict) or not _text(p.get('id')) or p['id'] in ids or not _text(p.get('text')):
            raise ValueError('Invalid or duplicate source')
        ids.add(p['id'])
        clean.append({'id': p['id'], 'text': p['text']})
    if any(not _text(a) or a not in ids for a in anchors) or len(set(anchors)) != len(anchors):
        raise ValueError('Invalid or duplicate selected anchor')
    return {'passages': clean, 'anchorSourceIds': list(anchors)}


def schema():
    def obj(fields):
        return {'type': 'object', 'properties': fields, 'required': list(fields), 'additionalProperties': False}
    row = obj({'sourceId': {'type': 'string'},
               'contextUse': {'type': 'string', 'enum': list(GUIDANCE)},
               'observation': {'type': 'string', 'enum': list(OBSERVATIONS)},
               'relatedSourceIds': {'type': 'array', 'items': {'type': 'string'}},
               'explanation': {'type': 'string'}})
    return obj({'assessments': {'type': 'array', 'items': row}})


def single_anchor_schema(case):
    """Opt-in wire constraint; multiple-anchor requests retain the original contract."""
    request = project(case)
    if len(request['anchorSourceIds']) != 1:
        raise ValueError('Single-anchor schema requires exactly one selected anchor')
    anchor = request['anchorSourceIds'][0]
    candidates = [p['id'] for p in request['passages'] if p['id'] != anchor]
    result = schema()
    assessments = result['properties']['assessments']
    # Cardinality stays server-validated; only documented enum constraints are
    # needed to prevent the observed self-reference in nonempty candidate sets.
    properties = assessments['items']['properties']
    properties['sourceId']['enum'] = [anchor]
    related = properties['relatedSourceIds']
    if candidates:
        related['items']['enum'] = candidates
    else:
        related['maxItems'] = 0
    return result


def restore(output, request, expected_digest):
    """Structure checks only. Text may still be wrong; never auto-publish as verified."""
    if digest(request) != expected_digest:
        raise ValueError('Original snapshot changed')
    clean = project(request)
    if clean != request:
        raise ValueError('Unexpected request fields')
    if not isinstance(output, dict) or set(output) != {'assessments'} or not isinstance(output['assessments'], list):
        raise ValueError('Invalid response shape')
    sources = {p['id']: p['text'] for p in clean['passages']}
    selected = set(clean['anchorSourceIds'])
    seen, rows = set(), {}
    fields = set(schema()['properties']['assessments']['items']['properties'])
    for row in output['assessments']:
        if not isinstance(row, dict) or set(row) != fields:
            raise ValueError('Unexpected assessment fields')
        sid = row['sourceId']
        if not _text(sid) or sid not in selected or sid in seen:
            raise ValueError('Unknown or duplicate assessment')
        if row['contextUse'] not in GUIDANCE or row['observation'] not in OBSERVATIONS or not _text(row['explanation']):
            raise ValueError('Invalid judgment or explanation')
        refs = row['relatedSourceIds']
        if not isinstance(refs, list) or any(not _text(r) or r not in sources or r == sid for r in refs) or len(set(refs)) != len(refs):
            raise ValueError('Invalid related source')
        # Current contract compares distinct paragraphs only. Same-paragraph claims
        # need a future span contract; never fabricate another source to pass this.
        if (row['observation'] == 'internal_mismatch' or row['contextUse'] in GUIDANCE[:2]) and not refs:
            raise ValueError('Paired judgment requires original evidence')
        result = copy.deepcopy(row)
        result['anchor'] = {'sourceId': sid, 'quote': sources[sid]}
        result['related'] = [{'sourceId': r, 'quote': sources[r]} for r in refs]
        result['classificationBasis'] = 'model_interpretation_not_verified'
        rows[sid] = result
        seen.add(sid)
    if seen != selected:
        raise ValueError('Selected anchor coverage incomplete')
    return {'snapshotDigest': expected_digest,
            'verificationStatus': 'not_requested',
            'semanticQuality': 'not_assessed',
            'assessments': [rows[sid] for sid in clean['anchorSourceIds']]}
