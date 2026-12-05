import copy
import unittest
from teaching_pack import compile_pack, MARKER


class TeachingPackTest(unittest.TestCase):
    def setUp(self):
        self.catalog = {'examples': [{'id': 'N1', 'task': 'narrative',
            'origin': 'assistant_authored_synthetic', 'source': ['예시 원문'],
            'exemplar': '좋은 설명', 'counterexample': '나쁜 설명', 'teachingPoint': '조건을 지웠다',
            'privateReview': 'EVALUATION ANSWER MUST NOT LEAK'}]}

    def build(self, **options):
        return compile_pack('기본 지침', self.catalog, ['N1'], 'narrative', ['평가 원문'], **options)

    def test_allowlist_projection_and_usage_honesty(self):
        prompt, manifest = self.build()
        self.assertNotIn('EVALUATION', prompt)
        self.assertNotIn('평가 원문', prompt)
        self.assertNotIn('나쁜 설명', prompt)
        self.assertIsNone(manifest['tokenUsage'])
        self.assertEqual(manifest['qualityStatus'], 'not_evaluated')
        self.assertGreater(manifest['addedCharacters'], 0)

    def test_contrastive_includes_reason_or_rejects(self):
        prompt, _ = self.build(contrastive=True)
        self.assertIn('나쁜 설명', prompt)
        self.assertIn('조건을 지웠다', prompt)
        del self.catalog['examples'][0]['teachingPoint']
        with self.assertRaises(ValueError): self.build(contrastive=True)

    def test_current_or_heldout_exact_reuse_rejected(self):
        with self.assertRaises(ValueError):
            compile_pack('기본', self.catalog, ['N1'], 'narrative', ['예시\n 원문'])

    def test_mixed_task_unknown_and_duplicate_ids_rejected(self):
        for ids, task in [(['N1'], 'opinion'), (['missing'], 'narrative'),
                          (['N1','N1'], 'narrative')]:
            with self.assertRaises(ValueError):
                compile_pack('기본', self.catalog, ids, task, ['평가'])
        self.catalog['examples'].append(copy.deepcopy(self.catalog['examples'][0]))
        with self.assertRaises(ValueError): self.build()

    def test_prevent_accumulation_and_preserve_input(self):
        before = copy.deepcopy(self.catalog)
        first, m1 = self.build(); second, m2 = self.build()
        self.assertEqual(first, second); self.assertEqual(m1, m2)
        self.assertEqual(before, self.catalog)
        self.assertEqual(first.count(MARKER), 1)
        with self.assertRaises(ValueError):
            compile_pack(first, self.catalog, ['N1'], 'narrative', ['평가'])


if __name__ == '__main__': unittest.main()
