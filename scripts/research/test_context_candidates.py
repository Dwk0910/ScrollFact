import copy
import unittest
from context_candidates import retrieve


class CandidateTest(unittest.TestCase):
    def test_keeps_source_and_marks_retrieval_not_semantic_evidence(self):
        source = [{'id': 'a', 'text': 'campground permit'}, {'id': 'b', 'text': 'unrelated weather'},
                  {'id': 'c', 'text': 'campground permit exception'}]
        before = copy.deepcopy(source)
        result = retrieve(source, 1, 1)
        self.assertEqual(source, before)
        self.assertEqual(result['passages'], source)
        self.assertEqual(result['verificationStatus'], 'not_requested')
        self.assertEqual(result['anchors'][0]['candidates'][0]['reasons'], ['adjacent'])
        self.assertEqual(result['anchors'][0]['candidates'][1]['reasons'], ['lexical'])
        for anchor in result['anchors']:
            ids = [r['sourceId'] for r in anchor['candidates']]
            self.assertNotIn(anchor['sourceId'], ids)
            self.assertEqual(len(ids), len(set(ids)))

    def test_korean_particles_and_nonmatching_sources(self):
        source = [{'id': 'a', 'text': '예약자는 입장합니다'}, {'id': 'b', 'text': '예약자의 신분증'},
                  {'id': 'c', 'text': 'weather forecast'}]
        result = retrieve(source, 1, 0)
        self.assertEqual(result['anchors'][0]['candidates'][0]['sourceId'], 'b')
        self.assertEqual(result['anchors'][2]['candidates'], [])

    def test_query_context_is_explicit_and_does_not_change_source(self):
        source = [{'id': 'q', 'text': 'permit eligibility'}, {'id': 'a', 'text': 'Yes.'},
                  {'id': 'x', 'text': 'weather forecast'}, {'id': 'e', 'text': 'permit eligibility exception'}]
        before = copy.deepcopy(source)
        bare = retrieve(source, 3, 0)
        expanded = retrieve(source, 3, 0, 1)
        self.assertEqual(bare['anchors'][1]['candidates'], [])
        self.assertIn('e', [c['sourceId'] for c in expanded['anchors'][1]['candidates']])
        self.assertEqual(expanded['anchors'][1]['querySourceIds'], ['q', 'a', 'x'])
        self.assertEqual(source, before)
        self.assertEqual(expanded['passages'], before)
        self.assertEqual(retrieve(source), retrieve(source, query_radius=0))
        with self.assertRaises(ValueError):
            retrieve(source, query_radius=-1)

    def test_explicit_region_preserves_members_without_asserting_relation(self):
        source = [{'id': 'q', 'text': 'permit question'}, {'id': 'a', 'text': 'Yes'},
                  {'id': 'b', 'text': 'exception applies'}, {'id': 'u', 'text': 'weather'}]
        groups = [{'kind': 'explicit_controlled_region', 'controlSourceId': 'q', 'sourceIds': ['a', 'b']}]
        before = copy.deepcopy(groups)
        result = retrieve(source, 0, 0, groups=groups)
        self.assertEqual(result['anchors'][1]['querySourceIds'], ['q', 'a'])
        self.assertEqual([c['sourceId'] for c in result['anchors'][1]['candidates']], ['q', 'b'])
        self.assertTrue(all(c['reasons'] == ['explicit_region'] for c in result['anchors'][1]['candidates']))
        self.assertEqual(result['anchors'][3]['candidates'], [])
        self.assertEqual(groups, before)
        with self.assertRaises(ValueError):
            retrieve(source, groups=groups + groups)
        with self.assertRaises(ValueError):
            retrieve(source, groups=[{**groups[0], 'sourceIds': ['missing']}])

    def test_invalid_ids_and_empty_input(self):
        self.assertEqual(retrieve([])['anchors'], [])
        with self.assertRaises(ValueError):
            retrieve([{'id': 'a', 'text': 'one'}, {'id': 'a', 'text': 'two'}])
        with self.assertRaises(ValueError):
            retrieve([{'id': 'a', 'text': ' '}])
        with self.assertRaises(ValueError):
            retrieve([], -1)


if __name__ == '__main__':
    unittest.main()
