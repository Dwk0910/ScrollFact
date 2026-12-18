import json
import unittest

from server import HERE, compare_grant, research_result


class GrantTest(unittest.TestCase):
    def test_only_compare_on_request(self):
        data = json.loads((HERE/'research.json').read_text())
        record, = [r for r in data['records'] if r.get('onDemand') == 'grant']
        self.assertNotIn('status', record)
        quote = record['quote']
        paragraph = '투자보조금 30억 원을 지급했습니다. ' + quote
        job = dict(id='test', result=dict(passages=[dict(id='p', text=paragraph)], comments=[]))
        request = dict(sourceId='p', quote=quote)
        result = research_result(job, request)
        self.assertEqual(result['status'], 'supported')
        self.assertEqual(result['citations'][0]['quote'], data['sources']['grant']['quote'])
        for old in ['400억', '40명', '30억', '이상']:
            minutes = data['sources']['grant']
            altered = dict(minutes, quote=minutes['quote'].replace(old, '다름'))
            self.assertEqual(compare_grant(quote, paragraph, altered)['status'], 'uncertain')
        with self.assertRaises(ValueError):
            research_result(job, dict(request, sourceId='other'))
