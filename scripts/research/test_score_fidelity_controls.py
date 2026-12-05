import unittest
import copy
from score_fidelity_controls import score


class FidelityControlsScoringTest(unittest.TestCase):
    gold = {'labels': [{'candidateId': 'a', 'expected': 'consistent', 'dimension': 'role'},
                       {'candidateId': 'b', 'expected': 'meaning_changed', 'dimension': 'role'}]}

    def test_false_acceptance_is_not_a_pass(self):
        result = score(self.gold, [{'candidateId': 'a', 'verdict': 'consistent'},
                                   {'candidateId': 'b', 'verdict': 'consistent'}])
        self.assertEqual(result['counts']['falseNegative'], 1)
        self.assertFalse(result['dimensionsAllCorrect']['role'])

    def test_missing_duplicate_and_extra_ids_are_rejected(self):
        for ids in [['a'], ['a', 'a'], ['a', 'b', 'c']]:
            with self.assertRaises(ValueError):
                score(self.gold, [{'candidateId': i, 'verdict': 'consistent'} for i in ids])

    def test_deferred_and_false_alarm_are_separate(self):
        result = score(self.gold, [{'candidateId': 'a', 'verdict': 'meaning_changed'},
                                   {'candidateId': 'b', 'verdict': 'needs_review'}])
        self.assertEqual(result['counts']['falsePositive'], 1)
        self.assertEqual(result['counts']['deferred'], 1)
        self.assertEqual(result['counts']['truePositive'], 0)

    def test_omission_is_not_hidden_by_success_on_relations(self):
        gold = {'labels': [
            dict(candidateId='a', expected='consistent', dimension='role', criterionKind='relation_fidelity'),
            dict(candidateId='b', expected='meaning_changed', dimension='period', criterionKind='required_detail_coverage')]}
        result = score(gold, [dict(candidateId='a', verdict='consistent'),
                              dict(candidateId='b', verdict='consistent')])
        self.assertEqual(result['countsByCriterionKind']['relation_fidelity']['trueNegative'], 1)
        self.assertEqual(result['countsByCriterionKind']['required_detail_coverage']['falseNegative'], 1)
        self.assertEqual(sum(sum(v.values()) for v in result['countsByCriterionKind'].values()), 2)

    def test_partial_or_unknown_criterion_kinds_are_rejected(self):
        for kind in ('relation_fidelity', 'quality'):
            gold = copy.deepcopy(self.gold)
            gold['labels'][0]['criterionKind'] = kind
            with self.assertRaises(ValueError):
                score(gold, [dict(candidateId='a', verdict='consistent'),
                             dict(candidateId='b', verdict='meaning_changed')])

    def test_legacy_kinds_are_not_guessed(self):
        result = score(self.gold, [dict(candidateId='a', verdict='consistent'),
                                   dict(candidateId='b', verdict='needs_review')])
        self.assertEqual(result['countsByCriterionKind']['unspecified_legacy']['deferred'], 1)

    def test_prediction_reason_does_not_erase_gold_explanation(self):
        gold = copy.deepcopy(self.gold)
        gold['labels'][1]['reason'] = 'The date belongs to a different event.'
        result = score(gold, [dict(candidateId='a', verdict='consistent'),
                             dict(candidateId='b', verdict='consistent', reason='Dates match.')])
        self.assertEqual(result['rows'][1]['expectedReason'], 'The date belongs to a different event.')
        self.assertEqual(result['rows'][1]['reason'], 'Dates match.')


if __name__ == '__main__':
    unittest.main()
