"""Build draft-only QA input from a source question plan; never certify question meaning.

Usage: prepare_question_probe.py ORIGINAL RESTORED_QUESTIONS COMPLETION
The result contains draft text and questions, not source answers or original quotes.
"""
import argparse
import json
from pathlib import Path


def prepare(original, questions, completion):
    sources = {}
    for p in original['passages']:
        if not isinstance(p['id'], str) or not p['id'] or p['id'] in sources:
            raise ValueError('Original IDs must be unique and nonempty')
        if not isinstance(p['text'], str) or not p['text'].strip():
            raise ValueError('Empty original')
        sources[p['id']] = p['text']
    blocks, owners, unit_ids, covered = [], {}, set(), set()
    for unit in completion['readingUnits']:
        uid = unit['id']
        if not isinstance(uid, str) or not uid or uid in unit_ids:
            raise ValueError('Duplicate or invalid unit')
        unit_ids.add(uid)
        refs = unit['sourceIds']
        if not refs or len(refs) != len(set(refs)) or not set(refs) <= sources.keys():
            raise ValueError('Invalid unit references')
        paragraph_coverage = set()
        for i, paragraph in enumerate(unit['paragraphs'], 1):
            ids, text = paragraph['sourceIds'], paragraph['text']
            if not ids or len(ids) != len(set(ids)) or not set(ids) <= set(refs):
                raise ValueError('Invalid paragraph references')
            if not isinstance(text, str) or not text.strip() or not isinstance(unit['title'], str):
                raise ValueError('Invalid draft text')
            block = f'{uid}:paragraph-{i}'
            if block in owners:
                raise ValueError('Duplicate draft block')
            blocks.append({'id': block, 'text': unit['title'] + '\n' + text})
            owners[block] = set(ids)
            paragraph_coverage.update(ids)
        if paragraph_coverage != set(refs):
            raise ValueError('Paragraph mapping omitted owned originals')
        covered.update(refs)
    if not sources or covered != set(sources):
        raise ValueError('Draft must cover all supplied originals')
    output, seen = [], set()
    for q in questions:
        if not isinstance(q['id'], str) or not q['id'] or q['id'] in seen:
            raise ValueError('Duplicate or invalid question')
        if not isinstance(q['text'], str) or not q['text'].strip() or not q['excerpts']:
            raise ValueError('Question text and original references required')
        seen.add(q['id'])
        refs = set()
        for e in q['excerpts']:
            sid, quote = e['blockId'], e['quote']
            if sid not in sources or not isinstance(quote, str) or not quote.strip() or quote not in sources[sid]:
                raise ValueError('Question evidence must match its original')
            refs.add(sid)
        mapped = [block for block, ids in owners.items() if ids & refs]
        output.append({'id': q['id'], 'text': q['text'], 'blockIds': mapped})
    if not output:
        raise ValueError('Empty question plan')
    return {'passages': blocks, 'questions': output}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ('original', 'questions', 'completion'):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    print(json.dumps(prepare(*(json.loads(p.read_text()) for p in
                              (args.original, args.questions, args.completion))), ensure_ascii=False, indent=2))
