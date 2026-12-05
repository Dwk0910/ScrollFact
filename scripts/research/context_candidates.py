"""Research-only lexical candidates, never semantic links or factual verification.

Input: JSON passages [{id,text}]. Output retains every original passage unchanged.
No external API or language-specific tokenizer. Scores rank candidates, not reliability.
"""
import argparse
import collections
import json
import math
import re
from pathlib import Path


def tokens(text):
    result = []
    for word in re.findall(r"[^\W_]+", text.casefold(), re.UNICODE):
        if any('\uac00' <= ch <= '\ud7a3' for ch in word):
            # Character bigrams keep shared Korean stems despite particles.
            result.extend(word[i:i + 2] for i in range(len(word) - 1))
            result.append(word)
        else:
            result.append(word)
    return result


def retrieve(passages, top_k=8, radius=2, query_radius=0, groups=None):
    if top_k < 0 or radius < 0 or query_radius < 0:
        raise ValueError('Candidate limits must be nonnegative')
    seen = set()
    for row in passages:
        if not isinstance(row.get('id'), str) or not row['id'].strip() or row['id'] in seen:
            raise ValueError('Passage IDs must be unique nonempty strings')
        if not isinstance(row.get('text'), str) or not row['text'].strip():
            raise ValueError('Passage text must be a nonempty string')
        seen.add(row['id'])
    positions = {row['id']: i for i, row in enumerate(passages)}
    group_members, control_for = {}, {}
    for group in groups or []:
        if group.get('kind') != 'explicit_controlled_region':
            raise ValueError('Only explicit controlled regions are supported')
        control = group.get('controlSourceId')
        members = group.get('sourceIds')
        if control not in positions or not isinstance(members, list) or not members:
            raise ValueError('Invalid controlled region')
        ids = [control] + members
        if any(pid not in positions for pid in ids) or len(set(ids)) != len(ids):
            raise ValueError('Unknown or duplicate region source')
        if any(pid in group_members for pid in ids):
            raise ValueError('Overlapping regions need explicit resolution')
        for pid in ids:
            group_members[pid] = set(ids) - {pid}
            control_for[pid] = control
    counts = [collections.Counter(tokens(row['text'])) for row in passages]
    df = collections.Counter(term for count in counts for term in count)
    lengths = [sum(count.values()) for count in counts]
    average = sum(lengths) / len(lengths) if lengths else 1
    average = average or 1
    result = []
    for i in range(len(counts)):
        query_indexes = set(range(max(0, i-query_radius), min(len(counts), i+query_radius+1)))
        pid = passages[i]['id']
        if pid in control_for:
            query_indexes.add(positions[control_for[pid]])
        query_indexes = sorted(query_indexes)
        query = set().union(*(counts[j].keys() for j in query_indexes))
        scores = {}
        for j, count in enumerate(counts):
            if i == j:
                continue
            score = 0.0
            for term in query & count.keys():
                weight = math.log(1 + (len(counts) - df[term] + .5) / (df[term] + .5))
                tf = count[term]
                score += weight * tf * 2.2 / (tf + 1.2 * (.25 + .75 * lengths[j] / average))
            if score > 0:
                scores[j] = score
        ranked = sorted(scores, key=lambda j: (-scores[j], j))[:top_k]
        neighbors = [j for j in range(max(0, i-radius), min(len(passages), i+radius+1)) if j != i]
        structural = {positions[pid] for pid in group_members.get(passages[i]['id'], set())}
        selected = sorted(set(ranked) | set(neighbors) | structural)
        result.append({'sourceId': passages[i]['id'],
                       'querySourceIds': [passages[j]['id'] for j in query_indexes], 'candidates': [
            {'sourceId': passages[j]['id'],
             'reasons': (['adjacent'] if j in neighbors else []) + (['lexical'] if j in ranked else []) + (['explicit_region'] if j in structural else []),
             'retrievalScore': round(scores.get(j, 0), 6)} for j in selected]})
    return {'kind': 'research_candidates_not_relations', 'verificationStatus': 'not_requested',
            'parameters': {'topK': top_k, 'adjacentRadius': radius, 'queryRadius': query_radius, 'explicitRegions': len(groups or [])},
            'passages': passages, 'anchors': result}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('input', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('--top-k', type=int, default=8)
    parser.add_argument('--radius', type=int, default=2)
    parser.add_argument('--query-radius', type=int, default=0)
    parser.add_argument('--regions', type=Path)
    args = parser.parse_args()
    data = json.loads(args.input.read_text())
    groups = None
    if args.regions:
        structure = json.loads(args.regions.read_text())
        if structure.get('passages') != data['passages']:
            raise ValueError('Region snapshot differs from source snapshot')
        groups = structure['groups']
    args.output.write_text(json.dumps(retrieve(data['passages'], args.top_k, args.radius, args.query_radius, groups), ensure_ascii=False, indent=2) + '\n')
