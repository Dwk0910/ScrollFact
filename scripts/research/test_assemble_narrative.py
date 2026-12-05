import copy
import json
import pathlib
import tempfile
import unittest
from assemble_narrative import assemble, digest


class AssembleNarrativeTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = pathlib.Path(self.temp.name)
        self.source = {'passages': [{'id': 's1', 'text': '첫 원문'}, {'id': 's2', 'text': '둘째 원문'}]}
        self.manifest, self.metrics = [], {'tasks': []}
        for index, passage in enumerate(self.source['passages'], 1):
            label = f'task-{index}'
            path = self.root / f'{label}.json'
            path.write_text(json.dumps({'passages': [passage], 'preparedUnits': [{'endSourceId': passage['id']}]}))
            self.manifest.append({'label': label, 'position': index, 'case': path.name, 'sourceIds': [passage['id']]})
            self.metrics['tasks'].append({'label': label, 'status': 'validated', 'contract': 'narrative', 'caseSha256': digest(path)})
            self.response(label, passage['id'])

    def response(self, label, ref):
        output = {'readingUnits': {'reading-unit-1': {'title': '제목', 'paragraphs': [{'sourceIds': [ref], 'text': '해설'}]}}}
        (self.root / (label + '-response.json')).write_text(json.dumps({'candidates': [{'content': {'parts': [{'thought': True, 'text': 'not output'}, {'text': json.dumps(output)}]}}]}))

    def run_case(self): return assemble(self.root, self.source, self.manifest, self.metrics)

    def test_complete_ordered_assembly_is_not_semantic_approval(self):
        result = self.run_case()
        self.assertEqual([u['sourceIds'] for u in result['readingUnits']], [['s1'], ['s2']])
        self.assertFalse(result['semanticCompletenessCertified'])
        self.assertEqual(len(result['assembly']['artifacts']), 2)

    def test_partial_failed_and_pending_are_not_assembled(self):
        for state in ['failed', None, 'running']:
            self.metrics['tasks'][1]['status'] = state
            with self.assertRaises(ValueError): self.run_case()

    def test_changed_case_and_changed_original_rejected(self):
        path = self.root / 'task-1.json'
        data = json.loads(path.read_text());data['passages'][0]['text'] = '변경 원문'
        path.write_text(json.dumps(data))
        with self.assertRaises(ValueError): self.run_case()
        self.metrics['tasks'][0]['caseSha256'] = digest(path)
        with self.assertRaises(ValueError): self.run_case()

    def test_duplicate_reordered_or_incomplete_manifest_rejected(self):
        original = copy.deepcopy(self.manifest)
        for manifest in [original[:1], [original[0], original[0]], list(reversed(original))]:
            self.manifest = manifest
            with self.assertRaises(ValueError): self.run_case()

    def test_borrowed_and_missing_response_rejected(self):
        self.response('task-1', 's2')
        with self.assertRaises(ValueError): self.run_case()
        (self.root / 'task-1-response.json').unlink()
        with self.assertRaises(ValueError): self.run_case()

    def test_missing_within_section_coverage_rejected(self):
        case = {'passages': self.source['passages'], 'preparedUnits': [{'endSourceId': 's2'}]}
        path = self.root / 'task-1.json';path.write_text(json.dumps(case))
        self.manifest = [dict(self.manifest[0], sourceIds=['s1', 's2'])]
        self.metrics['tasks'][0]['caseSha256'] = digest(path)
        with self.assertRaises(ValueError): self.run_case()


if __name__ == '__main__': unittest.main()
