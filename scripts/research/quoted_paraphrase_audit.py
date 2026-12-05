#!/usr/bin/env python3
"""Diagnostic only: double-quoted narrative spans must occur in linked originals.
A mismatch is not proof of semantic error; an exact match is not proof of fidelity.
This module never calls an API or changes a model result.
"""
import argparse
import json
import re
import unicodedata
from pathlib import Path

QUOTE = re.compile(r'“([^“”\n]{2,2000})”|"([^"\n]{2,2000})"')
CODE = re.compile(r'```[\s\S]*?```|`[^`\n]*`')


def normalize(text):
    return re.sub(r'\s+', ' ', unicodedata.normalize('NFC', text)).strip()


def audit(document, units):
    originals = {p['id']: p['text'] for p in document['passages']}
    findings = []
    for unit in units:
        for index, paragraph in enumerate(unit['paragraphs']):
            # Mask code without shifting offsets; quoted commands are a separate audit.
            text = CODE.sub(lambda m: ' ' * len(m.group()), paragraph['text'])
            ids = paragraph['sourceIds']
            for match in QUOTE.finditer(text):
                quote = match.group(1) or match.group(2)
                linked = [sid for sid in ids if sid in originals and normalize(quote) in normalize(originals[sid])]
                if not linked:
                    elsewhere = [sid for sid, source in originals.items() if normalize(quote) in normalize(source)]
                    findings.append({'unitId': unit['id'], 'paragraphIndex': index,
                                     'sourceIds': ids, 'quote': quote,
                                     'start': match.start(), 'end': match.end(),
                                     'kind': 'quote_outside_linked_sources' if elsewhere else 'quote_not_verbatim',
                                     'matchingOtherSourceIds': elsewhere,
                                     'semanticVerdict': 'not_assessed'})
    return findings


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('input', type=Path)
    parser.add_argument('units', type=Path)
    args = parser.parse_args()
    print(json.dumps(audit(json.loads(args.input.read_text()), json.loads(args.units.read_text())), ensure_ascii=False, indent=2))
