import copy
import unittest
from context_observations import digest, project, restore, schema, single_anchor_schema


class ContextObservationsTest(unittest.TestCase):
    def setUp(self):
        self.case = {'passages': [{'id': 'a', 'text': '예약하면 입장할 수 있다.'},
                                 {'id': 'b', 'text': '입장은 오후 1시부터다.'}],
                     'anchorSourceIds': ['a'], 'expected': 'do not forward'}
        self.request = project(self.case)
        self.output = {'assessments': [{'sourceId': 'a', 'contextUse': 'additional_context',
            'observation': 'no_internal_mismatch', 'relatedSourceIds': ['b'],
            'explanation': '입장 시간도 함께 확인하세요.'}]}

    def run_restore(self, output=None, request=None):
        return restore(output or self.output, request or self.request, digest(self.request))

    def test_single_anchor_schema_excludes_self_without_altering_original(self):
        before = copy.deepcopy(self.case)
        wire = single_anchor_schema(self.case)
        fields = wire['properties']['assessments']['items']['properties']
        self.assertEqual(fields['sourceId']['enum'], ['a'])
        self.assertEqual(fields['relatedSourceIds']['items']['enum'], ['b'])
        self.assertNotIn('enum', schema()['properties']['assessments']['items']['properties']['sourceId'])
        self.assertEqual(self.case, before)

    def test_single_anchor_schema_handles_no_candidates_and_rejects_multi_anchor(self):
        only = {'passages': [self.case['passages'][0]], 'anchorSourceIds': ['a']}
        related = single_anchor_schema(only)['properties']['assessments']['items']['properties']['relatedSourceIds']
        self.assertEqual(related['maxItems'], 0)
        self.assertNotIn('enum', related['items'])
        with self.assertRaises(ValueError):
            single_anchor_schema(dict(self.case, anchorSourceIds=['a', 'b']))

    def test_useful_context_does_not_become_mismatch_or_verified(self):
        before = copy.deepcopy(self.output)
        result = self.run_restore()
        self.assertNotIn('expected', self.request)
        self.assertEqual(result['verificationStatus'], 'not_requested')
        self.assertEqual(result['semanticQuality'], 'not_assessed')
        self.assertEqual(result['assessments'][0]['observation'], 'no_internal_mismatch')
        self.assertEqual(result['assessments'][0]['related'][0]['quote'], self.case['passages'][1]['text'])
        self.assertEqual(self.output, before)

    def test_changed_original_and_changed_anchor_selection_rejected(self):
        for change in ['text', 'selection']:
            request = copy.deepcopy(self.request)
            if change == 'text': request['passages'][1]['text'] = '오후 2시부터다.'
            else: request['anchorSourceIds'] = ['b']
            with self.assertRaises(ValueError): self.run_restore(request=request)

    def test_missing_duplicate_unknown_assessments_rejected(self):
        for rows in [[], self.output['assessments']*2,
                     [dict(self.output['assessments'][0], sourceId='unknown')]]:
            with self.assertRaises(ValueError): self.run_restore({'assessments': rows})

    def test_fake_or_missing_evidence_and_added_truth_claim_field_rejected(self):
        for changes in [{'relatedSourceIds': ['missing']}, {'relatedSourceIds': ['a']},
                        {'relatedSourceIds': ['b', 'b']}, {'relatedSourceIds': []},
                        {'truth': 'false'}, {'observation': 'gaslighting'}]:
            row = dict(self.output['assessments'][0], **changes)
            with self.assertRaises(ValueError): self.run_restore({'assessments': [row]})

    def test_no_link_and_insufficient_context_are_not_missing_results(self):
        row = dict(self.output['assessments'][0], contextUse='unclear',
                   observation='insufficient_internal_context', relatedSourceIds=[])
        result = self.run_restore({'assessments': [row]})
        self.assertEqual(result['assessments'][0]['related'], [])
        self.assertEqual(result['verificationStatus'], 'not_requested')
        row['observation'] = 'internal_mismatch'
        with self.assertRaises(ValueError): self.run_restore({'assessments': [row]})

    def test_all_selected_anchors_return_in_original_selection_order(self):
        request = dict(self.request, anchorSourceIds=['b', 'a'])
        other = dict(self.output['assessments'][0], sourceId='b', relatedSourceIds=['a'])
        result = restore({'assessments': self.output['assessments']+[other]}, request, digest(request))
        self.assertEqual([r['sourceId'] for r in result['assessments']], ['b', 'a'])


if __name__ == '__main__':
    unittest.main()
