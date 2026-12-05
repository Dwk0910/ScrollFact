"""Replay existing diagnostics over a research draft-map repair; never approve it.

Usage: evaluate_span_repair.py CASE EDITED_DRAFT
No model calls, source rewriting, or automatic repair decisions.
"""
import argparse
import json
from pathlib import Path
from repair_audit import compare
from removed_source_phrases import audit


def completion(case, draft):
    body = [p for p in case['passages'] if not p['id'].startswith(('comment-', 'image-'))]
    ids = [p['id'] for p in body]
    if len(ids) != len(set(ids)) or not ids:
        raise ValueError('Original IDs must be unique and nonempty')
    boundaries = case['preparedUnits']
    keys = [f'reading-unit-{i+1}' for i in range(len(boundaries))]
    if set(draft) != set(keys):
        raise ValueError('Draft must contain exactly the prepared units')
    units, start = [], 0
    for key, boundary in zip(keys, boundaries):
        end_id = boundary['endSourceId']
        if end_id not in ids[start:]:
            raise ValueError('Invalid sequential boundary')
        end = ids.index(end_id) + 1
        refs = ids[start:end]
        paragraphs = draft[key]['paragraphs']
        if not paragraphs or set(r for p in paragraphs for r in p['sourceIds']) != set(refs):
            raise ValueError('Paragraph references must cover the owned range')
        units.append(dict(id=key, title=draft[key]['title'], sourceIds=refs, paragraphs=paragraphs))
        start = end
    if start != len(ids):
        raise ValueError('Prepared boundaries omitted originals')
    return {'readingUnits': units}


def evaluate(case, edited):
    before, after = completion(case, case['draft']), completion(case, edited)
    comparison = compare(case, before, after)
    removal = audit(case, before, after)
    return dict(assessment='repair_review_required', semanticCompletenessCertified=False,
                repair=comparison, removedSourcePhrases=removal,
                changedParagraphCount=len(comparison['changedParagraphs']),
                limits=['Source-backed phrase deletion may be a faithful paraphrase.',
                        'Single tokens, translations, event roles and inferred intentions are not certified.',
                        'An empty hint list cannot approve a repair.',
                        'Research hints may be manual; this report does not establish automatic discovery.'])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('case', type=Path)
    parser.add_argument('edited', type=Path)
    args = parser.parse_args()
    print(json.dumps(evaluate(json.loads(args.case.read_text()), json.loads(args.edited.read_text())),
                     ensure_ascii=False, indent=2))
