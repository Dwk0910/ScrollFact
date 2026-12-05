import copy
import unittest
from evaluate_span_repair import evaluate

class SpanRepairReviewTests(unittest.TestCase):
    def fixture(self):
        draft={'reading-unit-1':{'title':'조건','paragraphs':[{'sourceIds':['a'], 'text':'상장사의 일일 주문 한도예요.'}]}}
        return {'passages':[{'id':'a','text':'상장사의 일일 주문 한도'}], 'preparedUnits':[{'endSourceId':'a'}],'draft':draft}

    def test_loss_and_legitimate_rewording_both_require_review(self):
        case=self.fixture()
        for text in ['주문 한도예요.', '상장기업이 하루에 낼 수 있는 주문 한도예요.']:
            after=copy.deepcopy(case['draft']);after['reading-unit-1']['paragraphs'][0]['text']=text
            result=evaluate(case,after)
            self.assertTrue(result['removedSourcePhrases']['hints'])
            self.assertFalse(result['semanticCompletenessCertified'])
        self.assertEqual(evaluate(case,case['draft'])['changedParagraphCount'],0)

    def test_rejects_missing_original_unit_and_changed_title(self):
        case=self.fixture()
        with self.assertRaises(ValueError):evaluate(case,{})
        after=copy.deepcopy(case['draft']);after['reading-unit-1']['title']='새 제목'
        with self.assertRaises(ValueError):evaluate(case,after)
        case['passages'].append({'id':'b','text':'빠진 원문'})
        with self.assertRaises(ValueError):evaluate(case,case['draft'])

    def test_same_tokens_different_relation_are_not_certified(self):
        case=self.fixture();case['passages'][0]['text']='접수 다음 날 발표'
        case['draft']['reading-unit-1']['paragraphs'][0]['text']='접수 다음 날 발표했어요.'
        after=copy.deepcopy(case['draft']);after['reading-unit-1']['paragraphs'][0]['text']='발표 다음 날 접수했어요.'
        self.assertFalse(evaluate(case,after)['semanticCompletenessCertified'])
