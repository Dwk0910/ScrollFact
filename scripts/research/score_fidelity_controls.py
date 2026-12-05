#!/usr/bin/env python3
"""Score a predeclared fidelity control set; never silently drop missing judgments."""
import argparse
import json
from pathlib import Path


def score(gold, assessments):
    expected = gold['labels']
    ids = [row['candidateId'] for row in expected]
    if len(set(ids)) != len(ids) or not ids:
        raise ValueError('Gold IDs must be unique and nonempty')
    actual_ids = [row['candidateId'] for row in assessments]
    if len(set(actual_ids)) != len(actual_ids) or set(actual_ids) != set(ids):
        raise ValueError('Assessments must cover exactly the declared controls')
    actual = {row['candidateId']: row for row in assessments}
    counts = dict(truePositive=0, trueNegative=0, falsePositive=0, falseNegative=0, deferred=0)
    explicit_kinds = any('criterionKind' in row for row in expected)
    allowed_kinds = {'relation_fidelity', 'required_detail_coverage'}
    if explicit_kinds and any(row.get('criterionKind') not in allowed_kinds for row in expected):
        raise ValueError('Every control must declare a supported criterion kind')
    by_kind = {}
    rows = []
    dimensions = {}
    for row in expected:
        prediction = actual[row['candidateId']]['verdict']
        truth = row['expected']
        if truth not in {'consistent', 'meaning_changed'} or prediction not in {'consistent', 'meaning_changed', 'needs_review'}:
            raise ValueError('Unsupported verdict')
        if prediction == 'needs_review':
            outcome = 'deferred'
        elif prediction == truth:
            outcome = 'truePositive' if truth == 'meaning_changed' else 'trueNegative'
        else:
            outcome = 'falseNegative' if truth == 'meaning_changed' else 'falsePositive'
        counts[outcome] += 1
        kind = row.get('criterionKind', 'unspecified_legacy')
        by_kind.setdefault(kind, dict.fromkeys(counts, 0))[outcome] += 1
        rows.append({**row, 'expectedReason': row.get('reason'),
                     'actual': prediction, 'outcome': outcome,
                     'reason': actual[row['candidateId']].get('reason')})
        dimensions.setdefault(row['dimension'], []).append(prediction == truth)
    return {'controlCount': len(ids), 'counts': counts, 'rows': rows,
            'countsByCriterionKind': by_kind,
            'dimensionsAllCorrect': {name: all(results) for name, results in dimensions.items()},
            'interpretation': 'Pooled counts are bookkeeping, not a quality score. Required-detail omissions and relation changes need separate interpretation. Legacy kinds are not inferred.',
            'scope': 'This control set only; not service reliability or semantic certification.'}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('gold', type=Path)
    parser.add_argument('assessments', type=Path)
    args = parser.parse_args()
    print(json.dumps(score(json.loads(args.gold.read_text()), json.loads(args.assessments.read_text())), ensure_ascii=False, indent=2))
