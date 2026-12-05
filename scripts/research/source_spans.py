"""Lossless review spans only; never semantic paragraphs or UI navigation units.

Offsets are Python Unicode code points, not browser UTF-16 offsets.
All whitespace is retained. Callers may mark blank spans as non-content but must
not count their omission as a successful semantic review.
"""
import re

FENCE = re.compile(r'^ {0,3}(`{3,}|~{3,})(.*)$')


def spans(text):
    if not isinstance(text, str):
        raise ValueError('Text must be a string')
    result = []
    offset = 0
    start = 0
    fence = None
    block = []
    for line in text.splitlines(keepends=True):
        body = line.rstrip('\r\n')
        match = FENCE.match(body)
        end = offset + len(line)
        if fence:
            block.append(line)
            if match and match[1][0] == fence[0] and len(match[1]) >= len(fence) and not match[2].strip():
                result.append({'startCodePoint': start, 'endCodePoint': end,
                               'focusText': ''.join(block), 'unitKind': 'code_block'})
                fence, block = None, []
        elif match and not (match[1][0] == '`' and '`' in match[2]):
            fence, block, start = match[1], [line], offset
        else:
            result.append({'startCodePoint': offset, 'endCodePoint': end,
                           'focusText': line, 'unitKind': 'blank' if not line.strip() else 'physical_line'})
        offset = end
    if block:
        result.append({'startCodePoint': start, 'endCodePoint': len(text),
                       'focusText': ''.join(block), 'unitKind': 'unclosed_code_block'})
    assert ''.join(row['focusText'] for row in result) == text
    assert all(text[row['startCodePoint']:row['endCodePoint']] == row['focusText'] for row in result)
    return result


def windows(text, width=12, overlap=4):
    """Overlapping whitespace-token windows; no linguistic selection or rewriting.

    Every code point is covered, including whitespace. Fenced code stays intact.
    A window may be an incomplete clause: source context is always necessary.
    """
    if type(width) is not int or type(overlap) is not int or width < 1 or not 0 <= overlap < width:
        raise ValueError('Require positive width and 0 <= overlap < width')
    result = []
    for row in spans(text):
        tokens = list(re.finditer(r'\S+', row['focusText']))
        if row['unitKind'] != 'physical_line' or len(tokens) <= width:
            result.append(row)
            continue
        raw, base = row['focusText'], row['startCodePoint']
        for index in range(0, len(tokens), width - overlap):
            stop = min(index + width, len(tokens))
            start = 0 if index == 0 else tokens[index].start()
            end = len(raw) if stop == len(tokens) else tokens[stop].start()
            result.append({'startCodePoint': base + start, 'endCodePoint': base + end,
                           'focusText': raw[start:end], 'unitKind': 'word_window'})
            if stop == len(tokens):
                break
    return result
