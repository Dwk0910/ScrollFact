"""Assemble only complete, validated per-section research outputs.

Never fill failed sections with another output or silently produce a partial article.
Usage: assemble_narrative.py ROOT ORIGINAL_CASE MANIFEST NEW_OUTPUT
"""
import copy
import hashlib
import json
import pathlib
import sys


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def file(root, name):
    path = (root / name).resolve()
    if not path.is_relative_to(root.resolve()) or not path.is_file():
        raise ValueError('Missing or outside-root artifact')
    return path


def assemble(root, original, manifest, metrics):
    root = pathlib.Path(root)
    passages = original['passages']
    source_ids = [p['id'] for p in passages]
    if not source_ids or len(set(source_ids)) != len(source_ids):
        raise ValueError('Invalid original ownership')
    source_map = {p['id']: p for p in passages}
    tasks = {t['label']: t for t in metrics['tasks']}
    if len(tasks) != len(metrics['tasks']):
        raise ValueError('Duplicate task labels')
    seen_labels, assigned, output, artifacts = set(), [], [], []
    for position, row in enumerate(manifest, 1):
        label = row['label']
        if row['position'] != position or label in seen_labels:
            raise ValueError('Invalid manifest order or duplicate task')
        seen_labels.add(label)
        task = tasks.get(label, {})
        if task.get('status') != 'validated' or task.get('contract') != 'narrative':
            raise ValueError('Section generation has not validated: ' + label)
        case_path = file(root, row['case'])
        if digest(case_path) != task.get('caseSha256'):
            raise ValueError('Stale input: ' + label)
        case = json.loads(case_path.read_text())
        refs = row['sourceIds']
        if not refs or len(set(refs)) != len(refs) or any(s not in source_map for s in refs):
            raise ValueError('Invalid section ownership')
        if case['passages'] != [source_map[s] for s in refs]:
            raise ValueError('Section original was changed')
        if case['preparedUnits'] != [{'endSourceId': refs[-1]}]:
            raise ValueError('Expected one whole section per task')
        response_path = file(root, label + '-response.json')
        response = json.loads(response_path.read_text())
        candidates = response['candidates']
        if len(candidates) != 1:
            raise ValueError('Ambiguous response')
        text = ''.join(p.get('text', '') for p in candidates[0]['content']['parts'] if not p.get('thought'))
        generated = json.loads(text)['readingUnits']
        if set(generated) != {'reading-unit-1'}:
            raise ValueError('Unexpected generated units')
        unit = generated['reading-unit-1']
        if not isinstance(unit['title'], str) or not unit['title'].strip() or not unit['paragraphs']:
            raise ValueError('Empty generated section')
        covered = set()
        for paragraph in unit['paragraphs']:
            local = paragraph['sourceIds']
            if not local or len(set(local)) != len(local) or not set(local) <= set(refs):
                raise ValueError('Borrowed paragraph evidence')
            if not isinstance(paragraph['text'], str) or not paragraph['text'].strip():
                raise ValueError('Empty explanation')
            covered.update(local)
        if covered != set(refs):
            raise ValueError('Missing paragraph source coverage')
        output.append(dict(copy.deepcopy(unit), id='reading-unit-' + str(position), sourceIds=refs))
        assigned.extend(refs)
        artifacts.append({'label': label, 'caseSha256': digest(case_path), 'responseSha256': digest(response_path)})
    if assigned != source_ids:
        raise ValueError('Incomplete or reordered document')
    return {'readingUnits': output, 'semanticCompletenessCertified': False,
            'assembly': {'mode': 'all_sections_required', 'artifacts': artifacts}}


def main(args):
    if len(args) != 4:
        raise ValueError('Expected root, original case, manifest, new output')
    root = pathlib.Path(args[0])
    original_path, manifest_path = file(root, args[1]), file(root, args[2])
    metrics_path = file(root, 'metrics/research-metrics.json')
    result = assemble(root, json.loads(original_path.read_text()), json.loads(manifest_path.read_text()), json.loads(metrics_path.read_text()))
    result['assembly']['inputs'] = [{'name': p.name, 'sha256': digest(p)} for p in [original_path, manifest_path, metrics_path]]
    with pathlib.Path(args[3]).open('x', encoding='utf-8') as stream:
        json.dump(result, stream, ensure_ascii=False, indent=2)
        stream.write('\n')


if __name__ == '__main__': main(sys.argv[1:])
