import copy
import unittest
from coverage_states import combine


class CoverageStatesTest(unittest.TestCase):
    def inputs(self):
        source = {'passages': [{'id': 's', 'text': 'Original'}], 'candidates': [{'id': 'a', 'text': 'same field', 'sourceIds': ['s']}]}
        draft = {'passages': [{'id': 'd', 'text': 'Explanation'}], 'candidates': [{'id': 'a', 'text': 'same field', 'sourceIds': ['d']}]}
        return source, {'a': {'status': 'supported', 'reason': 'model judgment', 'sourceIds': ['s']}}, draft, {'a': {'status': 'supported', 'reason': 'model judgment', 'sourceIds': ['d']}}

    def test_all_status_pairs_preserve_unresolved_and_never_certify(self):
        for source in ('supported', 'contradicted', 'not_stated', 'unclear'):
            for draft in ('supported', 'contradicted', 'not_stated', 'unclear'):
                args = self.inputs(); args[1]['a']['status'] = source; args[3]['a']['status'] = draft
                before = copy.deepcopy(args); result = combine(*args)
                expected = 'obligation_unresolved' if source != 'supported' else 'possible_gap_needs_review' if draft != 'supported' else 'included_model_judgment'
                self.assertEqual(result['items'][0]['state'], expected)
                self.assertFalse(result['semanticCompletenessCertified'])
                self.assertEqual(sum(result['counts'].values()), 1)
                self.assertEqual(args, before)

    def test_rejects_missing_review_changed_candidate_and_borrowed_evidence(self):
        for alteration in ('missing', 'changed', 'borrowed', 'duplicate', 'empty'):
            args = self.inputs()
            if alteration == 'missing': args[3].clear()
            if alteration == 'changed': args[2]['candidates'][0]['text'] = 'changed field'
            if alteration == 'borrowed': args[3]['a']['sourceIds'] = ['s']
            if alteration == 'duplicate': args[2]['candidates'].append(copy.deepcopy(args[2]['candidates'][0]))
            if alteration == 'empty': args[1]['a']['sourceIds'] = []
            with self.assertRaises(ValueError): combine(*args)


if __name__ == '__main__': unittest.main()
