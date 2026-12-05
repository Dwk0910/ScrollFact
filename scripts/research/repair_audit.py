"""Research-only before/after repair diagnostics; never approve semantic quality.

Usage: repair_audit.py SOURCE_CASE BEFORE_COMPLETION AFTER_COMPLETION NEW_OUTPUT
Both completions must retain the exact unit, paragraph, title and source mapping.
"""
import hashlib
import json
import pathlib
import sys
from quantity_literals import audit


def identity(completion):
    return [(u['id'], u['title'], u['sourceIds'], [p['sourceIds'] for p in u['paragraphs']])
            for u in completion['readingUnits']]


def key(hint):
    return (hint['sourceId'], hint['startCodePoint'], hint['endCodePoint'],
            hint['literal'], hint['value'], hint['unit'], hint['bound'], hint['quantityRole'])


def compare(source, before, after):
    first, second = audit(source, before), audit(source, after)
    if identity(before) != identity(after):
        raise ValueError('Repair changed unit, title or source ownership')
    old, new = {key(h): h for h in first['hints']}, {key(h): h for h in second['hints']}
    items = []
    for k in dict.fromkeys([*old, *new]):
        state = 'remaining' if k in old and k in new else 'new' if k in new else 'literal_restored_needs_semantic_review'
        items.append({'state': state, 'hint': old[k] if k in old else new[k]})
    changed = []
    for left, right in zip(before['readingUnits'], after['readingUnits']):
        for i, (a, b) in enumerate(zip(left['paragraphs'], right['paragraphs'])):
            if a['text'] != b['text']:
                changed.append({'unitId': left['id'], 'paragraphIndex': i,
                                'sourceIds': a['sourceIds'], 'before': a['text'], 'after': b['text']})
    return {'assessment': 'repair_diagnostics_only', 'semanticCompletenessCertified': False,
            'textChanged': bool(changed), 'changedParagraphs': changed,
            'unlinkedSourceIds': second['unlinkedSourceIds'], 'items': items,
            'unresolvedQuantityHints': len(new),
            'semanticReviewRequired': True}


def main(args):
    if len(args) != 4:
        raise ValueError('Expected source, before, after, and new output')
    paths = [pathlib.Path(p) for p in args[:3]]
    result = compare(*(json.loads(p.read_text()) for p in paths))
    result['artifacts'] = [{'name': p.name, 'sha256': hashlib.sha256(p.read_bytes()).hexdigest()} for p in paths]
    with pathlib.Path(args[3]).open('x', encoding='utf-8') as stream:
        json.dump(result, stream, ensure_ascii=False, indent=2)
        stream.write('\n')


if __name__ == '__main__':
    main(sys.argv[1:])
