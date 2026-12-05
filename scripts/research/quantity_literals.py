"""Bounded EN/KO quantity hints for research, never semantic approval.

Recognizes digits and zero-to-ten words with an explicit supported unit.
Recognizes explicit local more/더 markers, not inferred relative increments.
Does not resolve entity attachment, ranges, or idioms.
An empty hint list is not proof of completeness. Source text is never changed.
"""
import re
import json
import hashlib
import pathlib
import sys
from decimal import Decimal

EN = dict(zip('zero one two three four five six seven eight nine ten'.split(), range(11)))
KO = dict(zip('영 한 두 세 네 다섯 여섯 일곱 여덟 아홉 열'.split(), range(11)))
UNITS = {
    'release': ('releases', 'release', '릴리스'),
    'day': ('days', 'day', '일'), 'week': ('weeks', 'week', '주'),
    'month': ('months', 'month', '개월'), 'year': ('years', 'year', '년'),
    'hour': ('hours', 'hour', '시간'), 'minute': ('minutes', 'minute', '분'),
    'second': ('seconds', 'second', '초'),
    'person': ('people', 'persons', 'person', '명'),
}
CANONICAL = {name: key for key, names in UNITS.items() for name in names}
NUMBER = r'(?:\d+(?:,\d{3})*(?:\.\d+)?|' + '|'.join(sorted((*EN, *KO), key=len, reverse=True)) + ')'
UNIT = '|'.join(sorted(CANONICAL, key=len, reverse=True))
PATTERN = re.compile(
    r'(?<![\w.\-])(?:(?P<prefix>at least|at most|more than|less than|exactly|최소|최대|정확히)\s*)?'
    r'(?P<number>' + NUMBER + r')\s*(?:(?P<more>more)\s+|(?:개|번)(?:의)?\s*)?'
    r'(?P<unit>' + UNIT + r')'
    r'(?![A-Za-z])(?=$|\W|(?:이상|이하|미만|초과|을|를|이|가|은|는|에|의|동안|후|전|더))'
    r'(?:\s*(?P<suffix>이상|이하|미만|초과))?'
    r'(?P<extra>[ \t]*(?:을|를)?[ \t]*더(?=$|[ \t.,!?]))?', re.IGNORECASE)
BOUNDS = {'at least': 'ge', '최소': 'ge', '이상': 'ge',
          'at most': 'le', '최대': 'le', '이하': 'le',
          'more than': 'gt', '초과': 'gt', 'less than': 'lt', '미만': 'lt',
          'exactly': 'eq', '정확히': 'eq'}


def extract(text):
    result = []
    for match in PATTERN.finditer(text):
        previous = re.search(r'([A-Za-z]+)\s+$', text[:match.start()])
        if previous and previous[1].lower() in {'twenty', 'thirty', 'forty', 'fifty', 'sixty', 'seventy', 'eighty', 'ninety', 'hundred', 'thousand', 'million', 'billion'}:
            continue  # Unsupported compound words must not silently become smaller counts.
        word = match['number'].lower()
        value = str(Decimal(str(EN.get(word, KO.get(word, word.replace(',', ''))))).normalize())
        prefix = BOUNDS.get((match['prefix'] or '').lower())
        suffix = BOUNDS.get(match['suffix'] or '')
        # Conflicting bounds must not be normalized into an apparently valid quantity.
        bound = 'unresolved' if prefix and suffix and prefix != suffix else prefix or suffix or 'eq'
        result.append({'literal': match.group(), 'value': value,
                       'unit': CANONICAL[match['unit'].lower()], 'bound': bound,
                       'quantityRole': 'additional' if match['more'] or match['extra'] else 'unspecified',
                       'startCodePoint': match.start(), 'endCodePoint': match.end()})
    return result


def missing(source, explanation):
    output = {(x['value'], x['unit'], x['bound'], x['quantityRole']) for x in extract(explanation) if x['bound'] != 'unresolved'}
    return [dict(x, assessment='quantity_requires_review') for x in extract(source)
            if x['bound'] == 'unresolved' or (x['value'], x['unit'], x['bound'], x['quantityRole']) not in output]


def audit(source_case, completion):
    sources = {}
    for row in source_case['passages']:
        key, text = row['id'], row['text']
        if not isinstance(key, str) or not key or key in sources or not isinstance(text, str):
            raise ValueError('Invalid or duplicate original')
        sources[key] = text
    linked = {key: [] for key in sources}
    unit_ids = set()
    for unit in completion['readingUnits']:
        key, refs = unit['id'], unit['sourceIds']
        if key in unit_ids or not refs or len(set(refs)) != len(refs) or not set(refs) <= sources.keys():
            raise ValueError('Invalid unit ownership')
        unit_ids.add(key)
        for para in unit['paragraphs']:
            ids, text = para['sourceIds'], para['text']
            if not ids or len(set(ids)) != len(ids) or not set(ids) <= set(refs) or not isinstance(text, str):
                raise ValueError('Invalid paragraph ownership')
            for sid in ids:
                linked[sid].append(text)
    results = []
    for sid, original in sources.items():
        if linked[sid]:
            for hint in missing(original, '\n'.join(linked[sid])):
                results.append({'sourceId': sid, **hint})
    return {'assessment': 'bounded_quantity_hints_only', 'semanticCompletenessCertified': False,
            'unlinkedSourceIds': [sid for sid in sources if not linked[sid]], 'hints': results}


if __name__ == '__main__':
    if len(sys.argv) != 4:
        raise SystemExit('Usage: quantity_literals.py SOURCE_CASE COMPLETION NEW_OUTPUT')
    inputs = [pathlib.Path(p) for p in sys.argv[1:3]]
    result = audit(*(json.loads(p.read_text()) for p in inputs))
    result['artifacts'] = [{'name': p.name, 'sha256': hashlib.sha256(p.read_bytes()).hexdigest()} for p in inputs]
    with pathlib.Path(sys.argv[3]).open('x', encoding='utf-8') as handle:
        json.dump(result, handle, ensure_ascii=False, indent=2)
        handle.write('\n')
