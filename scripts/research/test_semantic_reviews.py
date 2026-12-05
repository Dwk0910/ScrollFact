import copy
import json
import pathlib
import tempfile
import unittest
from semantic_reviews import collect, digest, write


class ReviewTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = pathlib.Path(self.temp.name)
        (self.root / 'input.json').write_text(json.dumps({'passages': [{'id': 'p1', 'text': 'source'}]}))
        (self.root / 'test-output.json').write_text(json.dumps({'text': 'answer'}))
        self.metrics = {'tasks': [dict(label='test', status='validated', model='model', caseSha256=digest(self.root / 'input.json'))],
                        'attempts': [dict(label='test', inputTokens=None), dict(label='test', inputTokens=0, outputTokens=5)]}
        self.bundle = dict(coverageScope='selected_requirements', rubricId='v1', rubric={'condition': 'Preserve condition'}, reviews=[dict(
            label='test', reviewerType='assistant_manual', inputFile='input.json', outputFile='test-output.json',
            inputSha256=digest(self.root / 'input.json'), outputSha256=digest(self.root / 'test-output.json'),
            criteria=[dict(id='condition', verdict='unassessed', sourceIds=['p1'], outputPointers=['/text'], note='Not reviewed')])])

    def test_exact_quotes_bind_both_sides_without_certifying_verdict(self):
        finding = self.bundle['reviews'][0]['criteria'][0]
        finding.update(sourceEvidence=[dict(sourceId='p1', quote='source')],
                       outputEvidence=[dict(pointer='/text', quote='answer')])
        row = collect(self.root, self.bundle, self.metrics)['criteria'][0]
        self.assertEqual(row['verdict'], 'unassessed')
        self.assertEqual(row['quoteProvenance'], 'exact_at_declared_locations_not_semantic_validation')

    def test_fabricated_cross_location_and_partial_quotes_rejected(self):
        for change in ('fake', 'wrong_location', 'missing_side', 'empty'):
            bundle = copy.deepcopy(self.bundle)
            finding = bundle['reviews'][0]['criteria'][0]
            finding.update(sourceEvidence=[dict(sourceId='p1', quote='source')],
                           outputEvidence=[dict(pointer='/text', quote='answer')])
            if change == 'fake': finding['sourceEvidence'][0]['quote'] = 'not the source'
            if change == 'wrong_location': finding['outputEvidence'][0]['pointer'] = '/elsewhere'
            if change == 'missing_side': del finding['outputEvidence']
            if change == 'empty': finding['outputEvidence'][0]['quote'] = ''
            with self.assertRaises(ValueError): collect(self.root, bundle, self.metrics)

    def test_axes_separate_supported_wording_from_missing_detail(self):
        self.bundle['rubric'] = {'support': 'No unsupported claim', 'net': 'Retain net qualifier'}
        self.bundle['rubricAxes'] = {'support': 'meaning_fidelity', 'net': 'detail_coverage'}
        template = self.bundle['reviews'][0]['criteria'][0]
        self.bundle['reviews'][0]['criteria'] = [dict(template, id='support', verdict='preserved'),
                                                dict(template, id='net', verdict='lost_or_changed')]
        report = collect(self.root, self.bundle, self.metrics)
        axes = {row['axis']: row for row in report['axes']}
        self.assertEqual(axes['meaning_fidelity']['preserved'], 1)
        self.assertEqual(axes['detail_coverage']['lost_or_changed'], 1)
        self.assertNotIn('qualityPass', report['tasks'][0])
        write(report, self.root / 'out')
        self.assertTrue((self.root / 'out/axes.csv').is_file())

    def test_partial_or_unknown_axis_mapping_rejected(self):
        for mapping in [{}, {'condition': 'quality'}, {'condition': 'detail_coverage', 'extra': 'readability'}]:
            self.bundle['rubricAxes'] = mapping
            with self.assertRaises(ValueError): collect(self.root, self.bundle, self.metrics)

    def test_legacy_axes_are_not_guessed(self):
        report = collect(self.root, self.bundle, self.metrics)
        self.assertEqual(report['criteria'][0]['axis'], 'unspecified_legacy')
        self.assertEqual(report['axes'][0]['unassessed'], 1)

    def test_unknown_and_reported_zero_remain_distinct(self):
        report = collect(self.root, self.bundle, self.metrics)
        row = report['tasks'][0]
        self.assertEqual(row['unassessed'], 1)
        self.assertEqual(row['preserved'], 0)
        self.assertEqual(row['inputTokensKnownSum'], 0)
        self.assertEqual(row['inputTokensReportedAttempts'], 1)
        self.assertIsNone(row['thinkingTokensKnownSum'])
        self.assertNotIn('inputTokensKnownSum', report['criteria'][0])
        write(report, self.root / 'out')
        self.assertTrue((self.root / 'out/tasks.csv').read_bytes().startswith(b'\xef\xbb\xbf'))

    def test_rejects_stale_output_or_source(self):
        for key in ('outputSha256', 'inputSha256'):
            bundle = copy.deepcopy(self.bundle)
            bundle['reviews'][0][key] = 'changed'
            with self.assertRaises(ValueError):
                collect(self.root, bundle, self.metrics)

    def test_rejects_missing_evidence_cherry_picking_and_failed_calls(self):
        for change in ('criterion', 'source', 'pointer', 'status'):
            bundle, metrics = copy.deepcopy(self.bundle), copy.deepcopy(self.metrics)
            if change == 'criterion': bundle['rubric']['extra'] = 'Another requirement'
            if change == 'source': bundle['reviews'][0]['criteria'][0]['sourceIds'] = ['unknown']
            if change == 'pointer': bundle['reviews'][0]['criteria'][0]['outputPointers'] = ['/absent']
            if change == 'status': metrics['tasks'][0]['status'] = 'failed'
            with self.assertRaises((ValueError, KeyError)):
                collect(self.root, bundle, metrics)

    def test_rejects_output_from_another_task_even_if_hash_matches(self):
        (self.root / 'other-output.json').write_bytes((self.root / 'test-output.json').read_bytes())
        self.bundle['reviews'][0]['outputFile'] = 'other-output.json'
        with self.assertRaises(ValueError):
            collect(self.root, self.bundle, self.metrics)


if __name__ == '__main__':
    unittest.main()
