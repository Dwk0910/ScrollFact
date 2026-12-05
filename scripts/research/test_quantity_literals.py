import unittest
from quantity_literals import extract, missing, audit


class QuantityLiteralsTest(unittest.TestCase):
    def test_spelled_quantity_and_bound_survive_translation(self):
        self.assertEqual(missing('wait at least two more releases', '최소 두 번의 릴리스를 더 기다려요.'), [])
        self.assertEqual(missing('at most three days', '3일 이하'), [])
        self.assertEqual(missing('one release', '1개 릴리스'), [])

    def test_explicit_additional_quantity_is_not_plain_duration(self):
        source = 'wait at least two more releases'
        self.assertEqual(len(missing(source, '최소 2개 릴리스 동안 경고를 유지해요.')), 1)
        self.assertEqual(missing(source, '최소 두 번의 릴리스를 더 기다려요.'), [])
        self.assertEqual(extract('two releases, more caution')[0]['quantityRole'], 'unspecified')
        self.assertEqual(extract('두 릴리스. 더 확인한다.')[0]['quantityRole'], 'unspecified')
        self.assertEqual(extract('두 릴리스를 더불어')[0]['quantityRole'], 'unspecified')
        self.assertEqual(extract('두 릴리스\n더 기다린다')[0]['quantityRole'], 'unspecified')
        text = '😀 최소 두 릴리스를 더 기다린다'
        row = extract(text)[0]
        self.assertEqual(text[row['startCodePoint']:row['endCodePoint']], row['literal'])
        self.assertEqual(row['quantityRole'], 'additional')

    def test_topic_or_wrong_unit_cannot_supply_missing_quantity(self):
        for draft in ['릴리스 유지 기간을 질문했어요.', '최소 두 번의 날짜를 기다려요.', 'at least two days']:
            hints = missing('at least two releases', draft)
            self.assertEqual(len(hints), 1)
            self.assertEqual(hints[0]['bound'], 'ge')
        self.assertEqual(len(missing('at least two releases', '두 릴리스')), 1)

    def test_offsets_digits_decimal_and_no_bare_version(self):
        text = '😀 **at least two releases** then 1,200 people and 2.5 hours'
        rows = extract(text)
        self.assertEqual(len(rows), 3)
        for row in rows:
            self.assertEqual(text[row['startCodePoint']:row['endCodePoint']], row['literal'])
        self.assertEqual(extract('Python 3.10 and one example; someone released it.'), [])

    def test_conflict_is_unresolved_not_an_equivalence(self):
        self.assertEqual(extract('최소 두 릴리스 이하')[0]['bound'], 'unresolved')
        self.assertEqual(len(missing('최소 두 릴리스 이하', '최소 두 릴리스 이하')), 1)

    def test_literal_match_does_not_verify_entity_or_condition(self):
        self.assertEqual(missing('Team A waits two days.', 'Team B waits two days.'), [])
        self.assertEqual(missing('If approved, wait two days.', 'Wait two days.'), [])
        # These need separate semantic review; no success/certification is returned.

    def test_unsupported_compound_words_are_not_truncated(self):
        self.assertEqual(extract('twenty-one releases and twenty one days'), [])

    def test_audit_does_not_borrow_other_source_quantities(self):
        original = {'passages': [{'id': 'p1', 'text': 'at least two releases'}, {'id': 'p2', 'text': 'other'}, {'id': 'p3', 'text': 'one day'}]}
        completion = {'readingUnits': [{'id': 'u', 'sourceIds': ['p1', 'p2'], 'paragraphs': [
            {'sourceIds': ['p1'], 'text': '릴리스 유지 기간을 논의해요.'},
            {'sourceIds': ['p2'], 'text': '최소 두 릴리스'}]}]}
        result = audit(original, completion)
        self.assertEqual([x['sourceId'] for x in result['hints']], ['p1'])
        self.assertEqual(result['unlinkedSourceIds'], ['p3'])
        self.assertFalse(result['semanticCompletenessCertified'])
        completion['readingUnits'][0]['paragraphs'][0]['sourceIds'] = ['p3']
        with self.assertRaises(ValueError): audit(original, completion)


if __name__ == '__main__': unittest.main()
