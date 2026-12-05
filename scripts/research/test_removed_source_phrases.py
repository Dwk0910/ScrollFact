import unittest
from removed_source_phrases import inspect, audit

class RemovalTests(unittest.TestCase):
    def test_removed_name_with_source_spans(self):
        source='Mina Park directs the archive.';before='미나 박(Mina Park)은 기록관을 맡아요.'
        rows=inspect(source,before,'기록관 담당자가 말했어요.')
        self.assertEqual([x['sourceQuote'] for x in rows],['Mina Park'])
        for x in rows:
            self.assertEqual(source[x['sourceStartCodePoint']:x['sourceEndCodePoint']],x['sourceQuote'])
            self.assertEqual(before[x['beforeStartCodePoint']:x['beforeEndCodePoint']],x['beforeQuote'])

    def test_not_a_semantic_or_translation_checker(self):
        self.assertEqual(inspect('Mina Park','미나 박은 말했어요.','담당자는 말했어요.'),[])
        self.assertEqual(inspect('Mina Park spoke','Mina Park spoke','spoke Mina Park'),[])
        self.assertEqual(inspect('Mina','Mina spoke','Someone spoke'),[])
        self.assertTrue(inspect('at this moment','at this moment the work begins','the work begins'))

    def test_ownership_prevents_unrelated_source_evidence(self):
        source={'passages':[{'id':'a','text':'Local team'},{'id':'b','text':'Mina Park'}]}
        def completion(text,refs=['a']):
            return {'readingUnits':[{'id':'u','title':'제목','sourceIds':refs,'paragraphs':[{'sourceIds':refs,'text':text}]}]}
        self.assertEqual(audit(source,completion('Mina Park'),completion('Team'))['hints'],[])
        result=audit(source,completion('Mina Park',['b']),completion('Team',['b']))
        self.assertEqual(len(result['hints']),1)
        self.assertFalse(result['semanticCompletenessCertified'])
        with self.assertRaises(ValueError):audit(source,completion('Mina Park'),completion('Team',['b']))

    def test_parameters_and_punctuation(self):
        with self.assertRaises(ValueError):inspect('x','x','y',1)
        self.assertEqual(inspect('Mina Park','Mina Park','Mina, Park'),[])

if __name__=='__main__':unittest.main()
