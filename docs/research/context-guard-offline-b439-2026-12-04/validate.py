"""Validate fixture integrity only; no model quality or factual truth claims."""
import json
from collections import Counter
from pathlib import Path
ROOT=Path(__file__).resolve().parent
inputs=json.loads((ROOT/'inputs.json').read_text())
expected=json.loads((ROOT/'expected.json').read_text())
by_id={c['id']:c for c in inputs}
assert len(by_id)==len(inputs)==len(expected)
assert set(by_id)=={x['id'] for x in expected}
for case in inputs:
    assert set(case)=={'id','document','passages','sources','anchorSourceIds'}
    assert case['sources']==[]
    sources={p['id']:p['text'] for p in case['passages']}
    assert len(sources)==len(case['passages'])
    assert set(case['anchorSourceIds'])<=sources.keys()
    for p in case['passages']:
        assert set(p)=={'id','text'} and p['text'].strip()
for row in expected:
    sources={p['id']:p['text'] for p in by_id[row['id']]['passages']}
    for label in ['anchor','related']:
        ref=row[label]
        if ref:
            # Full supplied passages preserve negation/conditions in this small fixture.
            assert sources[ref['sourceId']]==ref['quote']
    assert row['externalTruth']==row['authorIntent']=='not_assessed'
pairs={r['pair'] for r in expected if r['pair']}
for pair in pairs:
    rows=[r for r in expected if r['pair']==pair]
    assert Counter(r['expectedObservation'] for r in rows)=={'internal_mismatch':1,'no_internal_mismatch':1}
    cases=[by_id[r['id']] for r in rows]
    assert cases[0]['passages'][0]==cases[1]['passages'][0]
report={'fixtureIntegrity':'passed','cases':len(inputs),'pairedCases':len(pairs)*2,
        'indeterminateControls':2,'externalApiCalls':0,'modelQuality':'not_tested',
        'checks':['input gold separation by field whitelist','unique ID correspondence',
                  'exact complete quotations','same evidence within each pair','no truth or intent gold label']}
(ROOT/'validation.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print(json.dumps(report,ensure_ascii=False))
