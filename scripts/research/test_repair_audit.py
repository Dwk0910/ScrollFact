import copy
import json
import pathlib
import tempfile
import unittest
from repair_audit import compare, main


class RepairAuditTest(unittest.TestCase):
    def setUp(self):
        self.source = {'passages': [{'id': 's', 'text': 'Wait at least two more releases.'}]}
        self.before = {'readingUnits': [{'id': 'u', 'title': 'Question', 'sourceIds': ['s'],
                        'paragraphs': [{'sourceIds': ['s'], 'text': '기간을 질문해요.'}]}]}

    def after(self, text):
        result = copy.deepcopy(self.before)
        result['readingUnits'][0]['paragraphs'][0]['text'] = text
        return result

    def test_unchanged_output_keeps_unresolved_hint(self):
        result = compare(self.source, self.before, self.before)
        self.assertFalse(result['textChanged'])
        self.assertEqual(result['items'][0]['state'], 'remaining')
        self.assertEqual(result['unresolvedQuantityHints'], 1)
        self.assertFalse(result['semanticCompletenessCertified'])

    def test_plain_duration_does_not_clear_additional_wait(self):
        result = compare(self.source, self.before, self.after('최소 두 릴리스 동안 유지해요.'))
        self.assertTrue(result['textChanged'])
        self.assertEqual(result['items'][0]['state'], 'remaining')

    def test_restoration_is_not_semantic_approval(self):
        result = compare(self.source, self.before, self.after('최소 두 릴리스를 더 기다려요.'))
        self.assertEqual(result['items'][0]['state'], 'literal_restored_needs_semantic_review')
        self.assertTrue(result['semanticReviewRequired'])
        self.assertFalse(result['semanticCompletenessCertified'])

    def test_new_loss_and_no_hints_never_certify(self):
        complete = self.after('최소 두 릴리스를 더 기다려요.')
        self.assertEqual(compare(self.source, complete, self.before)['items'][0]['state'], 'new')
        self.assertTrue(compare(self.source, complete, complete)['semanticReviewRequired'])

    def test_changed_ownership_or_structure_rejected(self):
        for field, value in [('id', 'other'), ('title', 'Changed'), ('paragraphs', [])]:
            after = copy.deepcopy(self.before)
            after['readingUnits'][0][field] = value
            with self.assertRaises(ValueError): compare(self.source, self.before, after)
        after = copy.deepcopy(self.before)
        after['readingUnits'][0]['paragraphs'][0]['sourceIds'] = ['unknown']
        with self.assertRaises(ValueError): compare(self.source, self.before, after)

    def test_cli_hashes_and_no_overwrite(self):
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            paths = [root / name for name in ['source.json', 'before.json', 'after.json']]
            for path, data in zip(paths, [self.source, self.before, self.before]):
                path.write_text(json.dumps(data))
            output = root / 'result.json'
            args = [str(p) for p in [*paths, output]]
            main(args)
            result = json.loads(output.read_text())
            self.assertEqual(len(result['artifacts']), 3)
            with self.assertRaises(FileExistsError): main(args)


if __name__ == '__main__': unittest.main()
