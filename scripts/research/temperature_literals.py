"""Bounded explicit EN/KO temperature diagnostics, not semantic validation.

Absolute F/C conversions use rational arithmetic. No inferred unit for bare 도,
no entity/role/bound/range matching, no rounded-conversion equivalence, no
relative temperature-change conversion. An empty hint list is never approval.
"""
import re
from fractions import Fraction

NUM = r'[+-]?\d+(?:,\d{3})*(?:\.\d+)?'
SCALE = r'(?:\s*(?:million|thousand|백만|천|만))?'
UNIT = r'(?:degrees?\s+(?:Fahrenheit|Celsius)|°\s*[FC]|℉|℃)'
PATTERN = re.compile(
    r'(?<![\w.])(?:(?P<ko>화씨|섭씨)\s*(?P<kn>'+NUM+SCALE+r')\s*도?'
    r'|(?P<en>'+NUM+SCALE+r')\s*(?P<unit>'+UNIT+r'))', re.I)
SCALES = {'million': 1000000, 'thousand': 1000, '백만': 1000000, '만': 10000, '천': 1000}


def _number(raw):
    text = raw.lower().replace(',', '').strip()
    for suffix, scale in SCALES.items():
        if text.endswith(suffix):
            return Fraction(text[:-len(suffix)].strip()) * scale
    return Fraction(text)


def extract(text):
    result = []
    for match in PATTERN.finditer(text):
        rawunit = (match['ko'] or match['unit']).lower().replace(' ', '')
        unit = 'F' if rawunit in ('화씨','℉','°f') or 'fahrenheit' in rawunit else 'C'
        value = _number(match['kn'] or match['en'])
        # A nearby change expression is deliberately unresolved; converting deltas
        # with the absolute Fahrenheit offset would give an incorrect result.
        around = text[max(0,match.start()-35):min(len(text),match.end()+20)].lower()
        relative = bool(re.search(r'\b(?:rise|rose|increase|decrease|drop|difference|delta)\b|온도차|차이|상승|하락|증가|감소', around))
        canonical = None if relative else value if unit == 'C' else (value-32)*Fraction(5,9)
        result.append({'literal':match.group(), 'value':str(value), 'unit':unit,
                       'absoluteCelsius':str(canonical) if canonical is not None else None,
                       'interpretation':'unresolved_change_context' if relative else 'explicit_absolute_candidate',
                       'startCodePoint':match.start(), 'endCodePoint':match.end()})
    return result


def diagnose(source, explanation):
    before, after = extract(source), extract(explanation)
    known = {item['absoluteCelsius'] for item in after if item['absoluteCelsius'] is not None}
    hints = []
    for item in before:
        if item['absoluteCelsius'] is None:
            kind = 'temperature_change_context_requires_review'
        elif item['absoluteCelsius'] in known:
            continue  # Value occurrence only; no entity/meaning/completeness approval.
        elif any(x['value']==item['value'] and x['unit']!=item['unit'] for x in after):
            kind = 'same_number_other_temperature_unit_requires_review'
        else:
            kind = 'temperature_value_or_explicit_unit_not_found'
        hints.append({**item, 'kind':kind})
    return {'assessment':'diagnostic_only', 'semanticCompletenessCertified':False,
            'sourceTemperatures':before, 'outputTemperatures':after, 'hints':hints,
            'limits':['Global value presence does not establish correct entity or design/expected role.',
                      'Bounds, ranges, approximate conversions and implicit units require manual review.',
                      'Unsupported or unresolved expressions are not silently converted or repaired.']}


def audit(source_case, completion):
    """Inspect only paragraphs linked to each source; never change either input.

    Expects normalized readingUnits [{id, sourceIds, paragraphs}]. Titles are not
    inspected. Multiple paragraphs citing one source are considered together;
    correct entity/role binding within those paragraphs is still unresolved.
    """
    sources = {}
    for row in source_case['passages']:
        key, text = row['id'], row['text']
        if not isinstance(key, str) or not key.strip() or key in sources or not isinstance(text, str):
            raise ValueError('Invalid original')
        sources[key] = text
    linked = {key: [] for key in sources}
    seen = set()
    for unit in completion['readingUnits']:
        key, refs = unit['id'], unit['sourceIds']
        if (not isinstance(key, str) or not key.strip() or key in seen or not isinstance(refs, list)
            or not refs or any(not isinstance(ref, str) or ref not in sources for ref in refs)
            or len(set(refs)) != len(refs)):
            raise ValueError('Invalid unit ownership')
        seen.add(key)
        if not isinstance(unit['paragraphs'], list):
            raise ValueError('Paragraph list required')
        for index, paragraph in enumerate(unit['paragraphs']):
            ids, text = paragraph['sourceIds'], paragraph['text']
            if (not isinstance(ids, list) or not ids or any(not isinstance(sid, str) or sid not in refs for sid in ids)
                or len(set(ids)) != len(ids) or not isinstance(text, str) or not text.strip()):
                raise ValueError('Invalid paragraph ownership')
            for sid in ids:
                linked[sid].append({'unitId': key, 'paragraphIndex': index, 'text': text})
    hints, analyzed = [], []
    for sid, source in sources.items():
        if not linked[sid]:
            continue
        result = diagnose(source, '\n'.join(p['text'] for p in linked[sid]))
        locations = [{k: p[k] for k in ('unitId', 'paragraphIndex')} for p in linked[sid]]
        analyzed.append({'sourceId': sid, 'sourceTemperatureCount': len(result['sourceTemperatures']),
                         'paragraphLocations': locations})
        for hint in result['hints']:
            hints.append({'sourceId': sid, 'paragraphLocations': locations, **hint})
    return {'assessment': 'linked_temperature_diagnostic_only', 'semanticCompletenessCertified': False,
            'unlinkedSourceIds': [key for key in sources if not linked[key]],
            'analyzedSources': analyzed, 'hints': hints,
            'limits': ['Only linked paragraph bodies inspected; titles are not inspected.',
                       'No hints is not proof of source coverage or correct temperature role.',
                       'Unlinked sources are reported separately, not treated as successful.']}
