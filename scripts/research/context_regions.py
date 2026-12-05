"""Research projection of explicit HTML controls, not inferred semantic groups.

Links a button's aria-controls target to existing uniquely identifiable passages.
Does not execute HTML, invent source IDs, or change source text. In ambiguous cases
records diagnostics instead of guessing. Not a production HTML extraction engine.
"""
from html.parser import HTMLParser
from collections import Counter, defaultdict
import argparse
import json
import re
from pathlib import Path

VOID = {'area','base','br','col','embed','hr','img','input','link','meta','param','source','track','wbr'}
SKIP = {'script','style','template'}


class Node:
    def __init__(self, tag, attrs):
        self.tag, self.attrs, self.children = tag, dict(attrs), []


class Parser(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.root = Node('root', [])
        self.stack = [self.root]
        self.nodes = []

    def handle_starttag(self, tag, attrs):
        node = Node(tag, attrs)
        self.stack[-1].children.append(node)
        self.nodes.append(node)
        if tag not in VOID:
            self.stack.append(node)

    def handle_startendtag(self, tag, attrs):
        self.handle_starttag(tag, attrs)
        if tag not in VOID:
            self.handle_endtag(tag)

    def handle_endtag(self, tag):
        for i in range(len(self.stack)-1, 0, -1):
            if self.stack[i].tag == tag:
                self.stack = self.stack[:i]
                break

    def handle_data(self, data):
        self.stack[-1].children.append(data)


def normalize(text):
    return re.sub(r'\s+', ' ', text).strip()


def text(node):
    if isinstance(node, str):
        return node
    if node.tag in SKIP:
        return ''
    if node.tag == 'br':
        return ' '
    content = ''.join(text(child) for child in node.children)
    return ' ' + content + ' ' if node.tag in {'p','div','li','h1','h2','h3','h4','h5','h6','ul','ol','section'} else content


def contains_complete_text(body, value):
    # A snapshot fragment must not match inside another word or numeric value.
    # This is conservative text matching, not browser DOM range certification.
    return re.search(r"(?<!\w)" + re.escape(value) + r"(?!\w)", body) is not None


def project(html, passages):
    parser = Parser()
    parser.feed(html)
    ids = defaultdict(list)
    for node in parser.nodes:
        if node.attrs.get('id'):
            ids[node.attrs['id']].append(node)
    for passage in passages:
        if not isinstance(passage.get('id'), str) or not passage['id'].strip():
            raise ValueError('Invalid source ID')
        if not isinstance(passage.get('text'), str):
            raise ValueError('Invalid source text')
    source_ids = [p['id'] for p in passages]
    if len(set(source_ids)) != len(source_ids):
        raise ValueError('Duplicate source IDs')
    normalized = {p['id']: normalize(p['text']) for p in passages}
    if any(not value for value in normalized.values()):
        raise ValueError('Empty source text')
    duplicate_text = {value for value, count in Counter(normalized.values()).items() if count > 1}
    diagnostics, raw = [], []
    for control in parser.nodes:
        if control.tag != 'button' and control.attrs.get('role') != 'button':
            continue
        target = control.attrs.get('aria-controls', '')
        if not target:
            continue
        targets = target.split()
        if len(targets) != 1 or len(ids.get(target, [])) != 1:
            diagnostics.append({'target': target, 'reason': 'ambiguous_or_missing_target'})
            continue
        region = ids[target][0]
        label, body = normalize(text(control)), normalize(text(region))
        prompts = [pid for pid, value in normalized.items() if value == label and value not in duplicate_text]
        if len(prompts) != 1:
            diagnostics.append({'target': target, 'reason': 'unmapped_control_label'})
            continue
        raw.append({'controlSourceId': prompts[0], 'targetDomId': target,
                    'candidateIds': [pid for pid, value in normalized.items()
                                     if value not in duplicate_text and contains_complete_text(body, value) and pid != prompts[0]]})
    memberships = defaultdict(list)
    for i, region in enumerate(raw):
        for pid in region['candidateIds']:
            memberships[pid].append(i)
    groups = []
    for region in raw:
        members = [pid for pid in region['candidateIds'] if len(memberships[pid]) == 1]
        ambiguous = [pid for pid in region['candidateIds'] if len(memberships[pid]) != 1]
        if ambiguous:
            diagnostics.append({'target': region['targetDomId'], 'reason': 'multiple_region_membership', 'sourceIds': ambiguous})
        if members:
            groups.append({'kind': 'explicit_controlled_region', 'controlSourceId': region['controlSourceId'],
                           'targetDomId': region['targetDomId'], 'sourceIds': members})
    return {'kind': 'research_dom_structure_not_relations', 'groups': groups,
            'diagnostics': diagnostics, 'passages': passages}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('html', type=Path)
    parser.add_argument('snapshot', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    result = project(args.html.read_text(), json.loads(args.snapshot.read_text())['passages'])
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
