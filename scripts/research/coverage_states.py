"""Join source-grounding and draft-coverage judgments without certifying quality.

Usage: coverage_states.py SOURCE_CASE SOURCE_REVIEW DRAFT_CASE DRAFT_REVIEW OUTPUT
Reviews are the validated source-support maps, not raw provider responses.
"""
import hashlib
import json
import pathlib
import sys


def checked(case, review):
    if not isinstance(case, dict) or not isinstance(review, dict):
        raise ValueError('Case and review must be objects')
    passages = case.get('passages', [])
    sources = {}
    for row in passages:
        key, text = row.get('id'), row.get('text')
        if not isinstance(key, str) or not key.strip() or key in sources or not isinstance(text, str) or not text.strip():
            raise ValueError('Invalid or duplicate source')
        sources[key] = text
    candidates = {}
    for row in case.get('candidates', []):
        key, text, refs = row.get('id'), row.get('text'), row.get('sourceIds')
        if not isinstance(key, str) or not key.strip() or key in candidates or not isinstance(text, str) or not text.strip():
            raise ValueError('Invalid or duplicate candidate')
        if not isinstance(refs, list) or not refs or any(not isinstance(x, str) or x not in sources for x in refs) or len(set(refs)) != len(refs):
            raise ValueError('Invalid candidate ownership')
        candidates[key] = row
    if not candidates or set(review) != set(candidates):
        raise ValueError('Missing, extra or empty candidate review')
    for key, row in review.items():
        if not isinstance(row, dict) or set(row) != {'status', 'sourceIds', 'reason'}:
            raise ValueError('Invalid review shape')
        status, refs = row['status'], row['sourceIds']
        if status not in ('supported', 'contradicted', 'not_stated', 'unclear'):
            raise ValueError('Invalid review status')
        if not isinstance(row['reason'], str) or not row['reason'].strip():
            raise ValueError('Review reason required')
        if not isinstance(refs, list) or any(not isinstance(x, str) or x not in candidates[key]['sourceIds'] for x in refs) or len(set(refs)) != len(refs):
            raise ValueError('Borrowed or duplicate evidence')
        if status in ('supported', 'contradicted') and not refs:
            raise ValueError('Evidence required for assertion')
    return candidates


def combine(source_case, source_review, draft_case, draft_review):
    source = checked(source_case, source_review)
    draft = checked(draft_case, draft_review)
    if set(source) != set(draft) or any(source[k]['text'] != draft[k]['text'] for k in source):
        raise ValueError('Candidate identities and exact content must match')
    rows = []
    for key in source:
        grounded, covered = source_review[key]['status'], draft_review[key]['status']
        if grounded != 'supported':
            state = 'obligation_unresolved'
        elif covered != 'supported':
            state = 'possible_gap_needs_review'
        else:
            state = 'included_model_judgment'
        rows.append({'id': key, 'state': state, 'sourceVerdict': grounded, 'draftVerdict': covered})
    return {
        'assessment': 'diagnostic_only', 'semanticCompletenessCertified': False,
        'candidateCount': len(rows),
        'counts': {s: sum(r['state'] == s for r in rows) for s in
                   ('obligation_unresolved', 'possible_gap_needs_review', 'included_model_judgment')},
        'items': rows,
    }


def main(args):
    if len(args) != 5:
        raise ValueError('Expected four input files and a new output path')
    inputs = [pathlib.Path(p) for p in args[:4]]
    result = combine(*(json.loads(p.read_text()) for p in inputs))
    result['artifacts'] = [{'name': p.name, 'sha256': hashlib.sha256(p.read_bytes()).hexdigest()} for p in inputs]
    # Never overwrite either an input or an existing diagnostic.
    with pathlib.Path(args[4]).open('x', encoding='utf-8') as handle:
        json.dump(result, handle, ensure_ascii=False, indent=2)
        handle.write('\n')


if __name__ == '__main__':
    main(sys.argv[1:])
