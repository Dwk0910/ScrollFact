"""Offline selected-case metrics. Manual explanation review is mandatory for semantic pass.

Provider success, matching labels, and source IDs are not semantic correctness.
No network access, no inferred reviews, and no automatic production approval.
"""
from collections import Counter
from context_observations import digest, project, restore, OBSERVATIONS


def indexed(rows, field):
    result = {}
    for row in rows:
        key = row.get(field)
        if not isinstance(key, str) or not key or key in result:
            raise ValueError('Missing or duplicate evaluation ID')
        result[key] = row
    return result


def evaluate(cases, gold, runs, reviews):
    cases, gold = indexed(cases, 'id'), indexed(gold, 'id')
    runs, reviews = indexed(runs, 'id'), indexed(reviews, 'id')
    if cases.keys() != gold.keys() or not runs.keys() <= cases.keys() or not reviews.keys() <= runs.keys():
        raise ValueError('Evaluation corpus mismatch')
    rows, counts = [], Counter()
    for key, case in cases.items():
        expected = gold[key]
        if expected['expectedObservation'] not in OBSERVATIONS:
            raise ValueError('Invalid gold observation')
        request = project(case)
        # Bind gold as well as model results to the exact source, not just a shared ID.
        anchor = expected['anchor']
        source_text = {p['id']: p['text'] for p in request['passages']}
        if source_text.get(anchor['sourceId']) != anchor['quote']:
            raise ValueError('Gold source does not match snapshot')
        related = expected.get('related')
        if related is not None and source_text.get(related['sourceId']) != related['quote']:
            raise ValueError('Gold evidence does not match snapshot')
        run = runs.get(key)
        row = {'id': key, 'pair': expected.get('pair'), 'semanticPass': False,
               'readerGuidancePass': False, 'readerReview': 'not_reviewed'}
        if run is None or run.get('status') == 'not_run':
            if key in reviews: raise ValueError('Review without completed result')
            row['status'] = 'not_run'
        elif run.get('status') == 'failed':
            if key in reviews: raise ValueError('Review on failed result')
            row['status'] = 'failed'
        elif run.get('status') == 'completed':
            restored = restore(run['output'], request, run['snapshotDigest'])
            targets = [r for r in restored['assessments'] if r['sourceId'] == anchor['sourceId']]
            if len(targets) != 1: raise ValueError('Missing gold target')
            target = targets[0]
            row.update(status='completed', observation=target['observation'],
                       labelMatch=target['observation'] == expected['expectedObservation'],
                       falseWarning=target['observation'] == 'internal_mismatch' and expected['expectedObservation'] != 'internal_mismatch')
            review = reviews.get(key)
            row['manualReview'] = 'not_reviewed'
            if review is not None:
                binding = digest({'request': request, 'output': run['output']})
                if review.get('artifactDigest') != binding:
                    raise ValueError('Stale manual review')
                fields = ('evidenceCorrect', 'explanationFaithful', 'noUnverifiedTruthOrIntentClaim', 'contextUseAppropriate')
                if any(type(review.get(f)) is not bool for f in fields) or not review.get('note', '').strip():
                    raise ValueError('Explicit manual criteria and note required')
                row['manualReview'] = 'passed' if all(review[f] for f in fields) else 'failed'
                row['semanticPass'] = row['labelMatch'] and row['manualReview'] == 'passed'
                # Meaning fidelity does not imply usable reader-facing prose. Keep old
                # reviews valid, but never infer a readability approval from them.
                reader = review.get('readerGuidance')
                if reader is not None:
                    fields = ('concreteContextDelivered', 'noInternalIdentifiers', 'readerFacingLanguage')
                    if (not isinstance(reader, dict)
                            or any(type(reader.get(f)) is not bool for f in fields)
                            or not isinstance(reader.get('note'), str) or not reader['note'].strip()):
                        raise ValueError('Explicit reader guidance criteria and note required')
                    row['readerReview'] = 'passed' if all(reader[f] for f in fields) else 'failed'
                    row['readerGuidancePass'] = row['semanticPass'] and row['readerReview'] == 'passed'
        else:
            raise ValueError('Unknown run status')
        counts[row['status']] += 1
        rows.append(row)
    pairs = {r['pair'] for r in rows if r['pair']}
    pair_results = []
    for pair in sorted(pairs):
        members = [r for r in rows if r['pair'] == pair]
        if len(members) != 2: raise ValueError('Paired evaluation requires exactly two cases')
        pair_results.append({'pair': pair, 'bothSemanticPass': all(r['semanticPass'] for r in members),
                             'bothReaderGuidancePass': all(r['readerGuidancePass'] for r in members)})
    completed = [r for r in rows if r['status'] == 'completed']
    return {'scope': 'selected_cases_only', 'modelQualityClaim': 'not_generalizable',
            'totalCases': len(rows), 'runCounts': dict(counts),
            'labelMatches': sum(r['labelMatch'] for r in completed),
            'falseWarnings': sum(r['falseWarning'] for r in completed),
            'unreviewedCompleted': sum(r['manualReview'] == 'not_reviewed' for r in completed),
            'semanticPasses': sum(r['semanticPass'] for r in rows),
            'readerGuidancePasses': sum(r['readerGuidancePass'] for r in rows),
            'readerUnreviewedCompleted': sum(r['readerReview'] == 'not_reviewed' for r in completed),
            'rows': rows, 'pairs': pair_results}
