"""Exact multi-token phrase removal diagnostics, not named-entity recognition.

No translation, entity/role inference, or semantic approval. A legitimate rewrite
can trigger a hint. Single tokens and translated-only mentions are not covered.
"""
import difflib
import re

TOKEN = re.compile(r"[^\W_]+(?:['’\-][^\W_]+)*", re.UNICODE)


def tokens(text):
    return [(m.group(), m.start(), m.end()) for m in TOKEN.finditer(text)]


def inspect(source, before, after, minimum_tokens=2):
    if not isinstance(minimum_tokens, int) or isinstance(minimum_tokens, bool) or minimum_tokens < 2:
        raise ValueError('Require at least two tokens; no single-word entity inference')
    if any(not isinstance(x, str) for x in (source, before, after)):
        raise ValueError('Text strings required')
    src, old, new = tokens(source), tokens(before), tokens(after)
    st, ot, nt = ([x[0] for x in rows] for rows in (src, old, new))
    hints = []
    for op, start, end, _, _ in difflib.SequenceMatcher(None, ot, nt, autojunk=False).get_opcodes():
        if op not in ('delete', 'replace'):
            continue
        removed = ot[start:end]
        for match in difflib.SequenceMatcher(None, st, removed, autojunk=False).get_matching_blocks():
            if match.size < minimum_tokens:
                continue
            phrase = removed[match.b:match.b+match.size]
            # Ignore relocation within this paragraph; role changes still need semantic review.
            if any(nt[i:i+len(phrase)] == phrase for i in range(len(nt)-len(phrase)+1)):
                continue
            a, b = start+match.b, start+match.b+match.size
            hints.append(dict(sourceQuote=source[src[match.a][1]:src[match.a+match.size-1][2]],
                              beforeQuote=before[old[a][1]:old[b-1][2]],
                              sourceStartCodePoint=src[match.a][1], sourceEndCodePoint=src[match.a+match.size-1][2],
                              beforeStartCodePoint=old[a][1], beforeEndCodePoint=old[b-1][2],
                              tokenCount=match.size, kind='source_backed_phrase_removed_requires_review'))
    return hints


def audit(source_case, before, after):
    # Reuse the existing ownership and identity checks before considering removals.
    from repair_audit import compare
    comparison = compare(source_case, before, after)
    sources = {p['id']: p['text'] for p in source_case['passages']}
    hints = []
    for change in comparison['changedParagraphs']:
        for sid in change['sourceIds']:
            for hint in inspect(sources[sid], change['before'], change['after']):
                hints.append(dict(unitId=change['unitId'], paragraphIndex=change['paragraphIndex'], sourceId=sid, **hint))
    return dict(assessment='source_phrase_removal_diagnostic_only', semanticCompletenessCertified=False,
                hints=hints, limits=['Exact case-sensitive multi-token matching only; no translation or entity identification.',
                'Single-token mentions are not covered. Punctuation is ignored for token matching.',
                'No hint is not approval; moving a phrase within a paragraph may still change its role.',
                'A hint does not make the edit wrong; legitimate compression needs manual review.'])
