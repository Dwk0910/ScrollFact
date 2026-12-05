import unittest
from temperature_literals import extract, diagnose, audit
import copy


class TemperatureTests(unittest.TestCase):
    def fixture(self):
        return ({'passages': [{'id':'a','text':'Design 2600°F.'}, {'id':'b','text':'Expected 1800°F.'}]},
                {'readingUnits':[{'id':'u1','sourceIds':['a'], 'paragraphs':[{'sourceIds':['a'],'text':'Design 2600°C.'}]},
                                 {'id':'u2','sourceIds':['b'], 'paragraphs':[{'sourceIds':['b'],'text':'Expected 1800°F; reference 2600°F.'}]}]})

    def test_unrelated_paragraph_cannot_mask_unit_change(self):
        source, output=self.fixture(); original=copy.deepcopy((source,output))
        result=audit(source,output)
        self.assertEqual(len(result['hints']),1)
        self.assertEqual(result['hints'][0]['sourceId'],'a')
        self.assertEqual(result['hints'][0]['paragraphLocations'],[{'unitId':'u1','paragraphIndex':0}])
        self.assertEqual((source,output),original)

    def test_unlinked_source_is_not_a_success(self):
        source,output=self.fixture();output['readingUnits']=output['readingUnits'][1:]
        result=audit(source,output)
        self.assertEqual(result['unlinkedSourceIds'],['a'])
        self.assertFalse(result['semanticCompletenessCertified'])

    def test_invalid_ownership_and_duplicate_units_rejected(self):
        for mode in ('foreign','duplicate','outside_unit'):
            source,output=self.fixture()
            if mode=='foreign': output['readingUnits'][0]['sourceIds']=['unknown']
            elif mode=='duplicate': output['readingUnits'].append(copy.deepcopy(output['readingUnits'][0]))
            else: output['readingUnits'][0]['paragraphs'][0]['sourceIds']=['b']
            with self.assertRaises(ValueError): audit(source,output)

    def test_multiple_linked_paragraphs_can_preserve_source_values(self):
        source={'passages':[{'id':'a','text':'Design 2600°F; expected 1800°F.'}]}
        output={'readingUnits':[{'id':'u','sourceIds':['a'],'paragraphs':[
            {'sourceIds':['a'],'text':'Design 화씨 2600도.'},{'sourceIds':['a'],'text':'Expected 화씨 1800도.'}]}]}
        self.assertEqual(audit(source,output)['hints'],[])

    def test_english_korean_scale_and_offsets(self):
        rows=extract('1 million degrees Fahrenheit, 2,600 degrees Fahrenheit, 1,800 degrees Fahrenheit')
        self.assertEqual([r['value'] for r in rows], ['1000000','2600','1800'])
        self.assertEqual([r['unit'] for r in rows], ['F']*3)
        self.assertEqual(extract('화씨 100만 도')[0]['value'], '1000000')
        self.assertEqual(extract('섭씨 -40도')[0]['value'], '-40')
        self.assertEqual(diagnose('32°F', '섭씨 0도')['hints'], [])
        self.assertEqual(diagnose('-40°F', '-40℃')['hints'], [])

    def test_changed_unit_and_missing_unit_are_review_hints(self):
        result=diagnose('1 million degrees Fahrenheit, 2,600 degrees Fahrenheit, 1,800 degrees Fahrenheit',
                        '섭씨 100만도를 넘으며 방패는 2,600도 설계, 1,800도 예상이다.')
        self.assertEqual([r['kind'] for r in result['hints']], [
            'same_number_other_temperature_unit_requires_review',
            'temperature_value_or_explicit_unit_not_found',
            'temperature_value_or_explicit_unit_not_found'])
        self.assertFalse(result['semanticCompletenessCertified'])

    def test_correct_translations_do_not_trigger_numeric_scale_warnings(self):
        self.assertEqual(diagnose('1 million degrees Fahrenheit, 2,600 degrees Fahrenheit',
                                 '화씨 100만 도, 화씨 2,600도')['hints'], [])
        self.assertEqual(extract('430,000 miles per hour and 380만 마일'), [])

    def test_bare_degrees_do_not_inherit_neighbor_unit(self):
        self.assertEqual(len(extract('섭씨 100도, 방패는 2,600도')), 1)
        self.assertEqual(len(diagnose('2600°F','2600도')['hints']), 1)

    def test_delta_context_is_not_converted_as_absolute(self):
        result=diagnose('temperature increase of 10°F','온도가 섭씨 10도 상승')
        self.assertEqual(result['sourceTemperatures'][0]['interpretation'], 'unresolved_change_context')
        self.assertEqual(result['hints'][0]['kind'],'temperature_change_context_requires_review')

    def test_value_presence_is_not_role_validation(self):
        result=diagnose('Design 2600°F, expected 1800°F', 'Design 1800°F, expected 2600°F')
        self.assertEqual(result['hints'], [])
        self.assertFalse(result['semanticCompletenessCertified'])
        self.assertIn('role',result['limits'][0])


if __name__ == '__main__': unittest.main()
