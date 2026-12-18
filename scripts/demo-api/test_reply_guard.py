import json
import unittest
from reply_guard import review, digest, HERE

class ReplyDiffTest(unittest.TestCase):
    def request(self, spec):
        sources=[dict(id='section-1',kind='본문',text=spec['quote'])]
        return dict(requestId='diff-test',draft=spec['draft'],sources=sources,draftVersion=digest(spec['draft']),sourceVersion=digest(json.dumps(sources,ensure_ascii=False,separators=(',',':'))),deletionOnly=False)

    def test_intent_patch_preserves_demand_and_binds_original(self):
        spec=json.loads((HERE/'reply-guard.json').read_text())['cases'][0]
        request=self.request(spec);result=review(request)
        self.assertEqual(result['edits'][0]['operation'],'replace')
        self.assertEqual(result['edits'][0]['evidenceKind'],'logic')
        self.assertEqual(result['text'],'그 호텔에 행사가 몰리는 거 보니 좀 찜찜하네. 선정 근거부터 공개해야지.')
        self.assertEqual(result['edits'][0]['draftQuote'],'아는 사람 챙겨주려는 거네')
        request['deletionOnly']=True
        with self.assertRaises(ValueError):review(request)
        request=self.request(spec);request['sources'][0]['text']='다른 기사'
        request['sourceVersion']=digest(json.dumps(request['sources'],ensure_ascii=False,separators=(',',':')))
        with self.assertRaises(ValueError):review(request)

    def test_tabs_keep_the_demand_and_recheck_each_applied_patch(self):
        for spec in json.loads((HERE/'reply-guard.json').read_text())['cases']:
            if not (spec.get('edit') or spec.get('delete')):
                continue
            request = self.request(spec)
            answers = [review(dict(request, style=slot)) for slot in (0, 1, 2)]
            self.assertEqual(len({a['text'] for a in answers}), 3)
            self.assertEqual(len({a['reason'] for a in answers}), 3)
            for answer in answers:
                edit, = answer['edits']
                draft = spec['draft']
                self.assertEqual(draft[edit['start']:edit['end']], edit['draftQuote'])
                self.assertEqual(answer['text'], draft[:edit['start']] + edit['replacement'] + draft[edit['end']:])
                if spec['issue'] == '의도 추측':
                    self.assertTrue(answer['text'].endswith('선정 근거부터 공개해야지.'))
                    self.assertNotIn('아는 사람', answer['text'])
                    self.assertEqual(edit['operation'], 'replace')
                self.assertEqual(review(self.request(dict(spec, draft=answer['text'])))['status'], 'no_issue')
            for style in (3, -1, '1', True):
                with self.assertRaises(ValueError):
                    review(dict(request, style=style))

    def test_intent_phrase_matches_only_the_configured_span(self):
        spec, _, other, *_ = json.loads((HERE/'reply-guard.json').read_text())['cases']
        phrase = '아는 사람 챙겨주려는 거네'
        for draft in [phrase, '🤔 행사가 몰리는 걸 보니 '+phrase+'!\n왜 여기임?', phrase+'... '+phrase]:
            for slot in range(3):
                result = review(dict(self.request(dict(spec, draft=draft)), style=slot))
                variant = spec if slot == 0 else spec['styles'][str(slot)]
                self.assertEqual(result['text'], draft.replace(phrase, variant['edit']['replacement']))
                edit, = result['edits']
                self.assertEqual(draft.encode('utf-16-le')[2*edit['start']:2*edit['end']].decode('utf-16-le'), edit['draftQuote'])
                self.assertEqual(result['demo']['scope'], 'article_bound_phrase')
        for case, draft in [(spec, phrase[:-1]), (other, '진짜 '+other['draft'])]:
            with self.assertRaises(ValueError):
                review(self.request(dict(case, draft=draft)))

    def test_all_prepared_cases_have_exact_nonoverlapping_edit_result(self):
        for spec in json.loads((HERE/'reply-guard.json').read_text())['cases']:
            request=self.request(spec);result=review(request)
            self.assertEqual(result['needed'],bool(spec.get('edit') or spec.get('delete')))
            if result['edits']:
                edit=result['edits'][0]
                self.assertEqual(result['text'],spec['draft'].replace(edit['draftQuote'],edit['replacement'],1))
            else:self.assertEqual(result['text'],spec['draft'])

if __name__=='__main__':unittest.main()
