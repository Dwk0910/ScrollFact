"""Join explicit semantic reviews to exact research artifacts; never infer quality from HTTP.

Usage: python3 scripts/research/semantic_reviews.py ROOT REVIEWS_JSON OUTPUT_DIR
Reviews are manual annotations, not an automatic correctness checker.
"""
import csv
import hashlib
import json
import pathlib
import sys


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def artifact(root, name):
    path = (root / name).resolve()
    if not path.is_relative_to(root.resolve()) or not path.is_file():
        raise ValueError('Artifact must be an existing file inside research root')
    return path


def pointer(document, value):
    if not isinstance(value, str) or not value.startswith('/'):
        raise ValueError('Explicit output JSON pointer required')
    for token in value[1:].split('/'):
        token = token.replace('~1', '/').replace('~0', '~')
        if isinstance(document, list):
            if not token.isdigit():
                raise ValueError('Invalid array pointer')
            document = document[int(token)]
        else:
            document = document[token]
    return document


def quoted_evidence(finding, sources, output):
    """Verify quote provenance only; an exact quote never proves the verdict."""
    names = ('sourceEvidence', 'outputEvidence')
    if not any(name in finding for name in names):
        return dict(quoteProvenance='not_provided', sourceEvidence='', outputEvidence='')
    for name, key, allowed in [('sourceEvidence', 'sourceId', finding['sourceIds']),
                               ('outputEvidence', 'pointer', finding['outputPointers'])]:
        rows = finding.get(name)
        if not isinstance(rows, list) or not rows:
            raise ValueError('Both source and output quoted evidence required')
        refs = []
        for row in rows:
            if not isinstance(row, dict) or set(row) != {key, 'quote'}:
                raise ValueError('Invalid evidence fields')
            ref, quote = row[key], row['quote']
            if not isinstance(ref, str) or ref not in allowed or not isinstance(quote, str) or not quote.strip():
                raise ValueError('Invalid evidence reference or quote')
            text = sources[ref] if name == 'sourceEvidence' else pointer(output, ref)
            if not isinstance(text, str) or quote not in text:
                raise ValueError('Evidence quote absent from its own referenced text')
            refs.append(ref)
        if set(refs) != set(allowed):
            raise ValueError('Evidence must cover every declared location')
    return dict(quoteProvenance='exact_at_declared_locations_not_semantic_validation',
                sourceEvidence=json.dumps(finding['sourceEvidence'], ensure_ascii=False),
                outputEvidence=json.dumps(finding['outputEvidence'], ensure_ascii=False))


def collect(root, bundle, metrics):
    if bundle.get('coverageScope') != 'selected_requirements':
        raise ValueError('Must declare limited review coverage')
    rubric = bundle['rubric']
    if not isinstance(rubric, dict) or not rubric or any(not k or not v for k, v in rubric.items()):
        raise ValueError('Nonempty rubric required')
    axes = bundle.get('rubricAxes')
    if axes is None:
        axes = {key: 'unspecified_legacy' for key in rubric}
    elif (not isinstance(axes, dict) or set(axes) != set(rubric)
          or any(value not in ('meaning_fidelity', 'detail_coverage', 'readability')
                 for value in axes.values())):
        raise ValueError('Explicit axes must classify every criterion exactly once')
    axis_rows = []
    tasks = {t['label']: t for t in metrics['tasks']}
    if len(tasks) != len(metrics['tasks']):
        raise ValueError('Duplicate task labels')
    reviewed, criteria, seen = [], [], set()
    for review in bundle['reviews']:
        label = review['label']
        if label in seen:
            raise ValueError('Duplicate review; use a separate bundle for another reviewer')
        seen.add(label)
        task = tasks[label]
        if not (task['status'] == 'validated' or task['status'].endswith('_validated')):
            raise ValueError('Failed or pending calls are not semantic-quality samples')
        if review['reviewerType'] not in ('assistant_manual', 'human'):
            raise ValueError('Reviewer identity category required')
        source = artifact(root, review['inputFile'])
        output = artifact(root, review['outputFile'])
        if not output.name.startswith(label + '-') or output.suffix != '.json':
            raise ValueError('Output artifact must belong to the reviewed task label')
        if digest(source) != review['inputSha256'] or digest(source) != task.get('caseSha256'):
            raise ValueError('Stale source review')
        if digest(output) != review['outputSha256']:
            raise ValueError('Stale output review')
        source_texts = {p['id']: p['text'] for p in json.loads(source.read_text())['passages']}
        source_ids = set(source_texts)
        result = json.loads(output.read_text())
        findings = review['criteria']
        ids = [f['id'] for f in findings]
        if len(ids) != len(set(ids)) or set(ids) != set(rubric):
            raise ValueError('Every rubric criterion must be reviewed exactly once, including unknowns')
        counts = dict(preserved=0, lost_or_changed=0, unassessed=0)
        by_axis = {axis: dict(preserved=0, lost_or_changed=0, unassessed=0)
                   for axis in sorted(set(axes.values()))}
        for finding in findings:
            verdict = finding['verdict']
            if verdict not in counts:
                raise ValueError('Unknown verdict')
            if not finding['sourceIds'] or not set(finding['sourceIds']) <= source_ids:
                raise ValueError('Unknown or missing source references')
            if not finding['outputPointers'] or not finding['note'].strip():
                raise ValueError('Evidence location and explanation required')
            for ref in finding['outputPointers']:
                pointer(result, ref)
            evidence = quoted_evidence(finding, source_texts, result)
            counts[verdict] += 1
            by_axis[axes[finding['id']]][verdict] += 1
            criteria.append(dict(label=label, rubricId=bundle['rubricId'], criterion=finding['id'],
                definition=rubric[finding['id']], axis=axes[finding['id']], reviewerType=review['reviewerType'], verdict=verdict,
                sourceIds=' | '.join(finding['sourceIds']), outputPointers=' | '.join(finding['outputPointers']),
                note=finding['note'], inputSha256=review['inputSha256'], outputSha256=review['outputSha256'], **evidence))
        attempts = [a for a in metrics['attempts'] if a['label'] == label]
        row = {k: task.get(k) for k in ('label', 'model', 'contract', 'caseSha256', 'promptSha256', 'requestSha256', 'elapsedMs', 'httpCalls')}
        row.update(rubricId=bundle['rubricId'], reviewerType=review['reviewerType'], **counts,
                   coverageScope=bundle['coverageScope'], recordedAttempts=len(attempts))
        for field in ('inputTokens', 'outputTokens', 'thinkingTokens'):
            known = [a[field] for a in attempts if a.get(field) is not None]
            row[field + 'KnownSum'] = sum(known) if known else None
            row[field + 'ReportedAttempts'] = len(known)
        reviewed.append(row)
        for axis, axis_counts in by_axis.items():
            axis_rows.append(dict(label=label, rubricId=bundle['rubricId'], axis=axis,
                                  reviewerType=review['reviewerType'], **axis_counts,
                                  coverageScope=bundle['coverageScope']))
    return dict(tasks=reviewed, criteria=criteria, axes=axis_rows, notes=[
        'Meaning fidelity, detail coverage and readability are separate manual axes; none implies another.',
        'Legacy criteria remain unspecified; no retrospective axis is inferred. Task totals are not a quality score.',
        'Selected requirements only; all preserved is not whole-output correctness.',
        'Assistant review is not independent human evaluation. Unknown is not pass or fail.',
        'No ranking across different inputs, prompts, contracts or rubrics.',
        'Tokens are per reviewed task, not repeated on each criterion row. Missing usage is not zero.',
        'Hashes bind annotations to files; pointer existence does not validate semantic judgments.'
    ])


def write(report, directory):
    directory.mkdir(parents=True, exist_ok=True)
    for name in ('tasks', 'criteria', 'axes'):
        with (directory / (name + '.csv')).open('w', encoding='utf-8-sig', newline='') as stream:
            rows = report[name]
            if not rows:
                continue
            writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
            writer.writeheader()
            for row in rows:
                writer.writerow({k: "'" + v if isinstance(v, str) and v.lstrip().startswith(('=', '+', '-', '@')) else v for k, v in row.items()})
    (directory / 'semantic-reviews.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')


if __name__ == '__main__':
    root = pathlib.Path(sys.argv[1])
    bundle = json.loads(pathlib.Path(sys.argv[2]).read_text())
    metrics = json.loads((root / 'metrics/research-metrics.json').read_text())
    write(collect(root, bundle, metrics), pathlib.Path(sys.argv[3]))
