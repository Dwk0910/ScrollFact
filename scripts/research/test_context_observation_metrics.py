import copy
import unittest
from context_observations import digest, project
from context_observation_metrics import evaluate


class MetricsTest(unittest.TestCase):
    def setUp(self):
        self.cases = [{'id': key, 'passages': [{'id': 'a', 'text': '주장'}, {'id': 'b', 'text': '근거'}],
                       'anchorSourceIds': ['a']} for key in ['risk', 'normal']]
        self.gold = [{'id': key, 'pair': 'pair1', 'anchor': {'sourceId': 'a', 'quote': '주장'},
                      'expectedObservation': value} for key, value in [('risk','internal_mismatch'), ('normal','no_internal_mismatch')]]
        self.runs=[]; self.reviews=[]
        for case, expected in zip(self.cases, self.gold):
            request=project(case)
            output={'assessments':[{'sourceId':'a','contextUse':'additional_context',
                    'observation':expected['expectedObservation'],'relatedSourceIds':['b'],'explanation':'설명'}]}
            self.runs.append({'id':case['id'],'status':'completed','snapshotDigest':digest(request),'output':output})
            self.reviews.append({'id':case['id'],'artifactDigest':digest({'request':request,'output':output}),
              'evidenceCorrect':True,'explanationFaithful':True,'noUnverifiedTruthOrIntentClaim':True,
              'contextUseAppropriate':True,'note':'Test fixture; not a model result.'})

    def test_matching_labels_without_review_never_count_as_semantic_pass(self):
        result=evaluate(self.cases,self.gold,self.runs,[])
        self.assertEqual(result['labelMatches'],2)
        self.assertEqual(result['semanticPasses'],0)
        self.assertEqual(result['unreviewedCompleted'],2)

    def test_wrong_explanation_blocks_pass_and_pair_even_with_correct_label(self):
        self.reviews[0]['explanationFaithful']=False
        result=evaluate(self.cases,self.gold,self.runs,self.reviews)
        self.assertEqual(result['semanticPasses'],1)
        self.assertFalse(result['pairs'][0]['bothSemanticPass'])

    def test_failed_and_unexecuted_cases_remain_in_denominator(self):
        result=evaluate(self.cases,self.gold,[{'id':'risk','status':'failed'}],[])
        self.assertEqual(result['totalCases'],2)
        self.assertEqual(result['runCounts'],{'failed':1,'not_run':1})
        self.assertEqual(result['semanticPasses'],0)

    def test_stale_reviews_and_changed_gold_rejected(self):
        self.runs[0]['output']['assessments'][0]['explanation']='다른 설명'
        with self.assertRaises(ValueError): evaluate(self.cases,self.gold,self.runs,self.reviews)
        gold=copy.deepcopy(self.gold);gold[0]['anchor']['quote']='다른 원문'
        with self.assertRaises(ValueError): evaluate(self.cases,gold,[],[])

    def test_changed_expected_evidence_rejected(self):
        self.gold[0]['related']={'sourceId':'b','quote':'변경된 근거'}
        with self.assertRaises(ValueError): evaluate(self.cases,self.gold,[],[])

    def test_false_positive_is_not_hidden_by_successful_api_or_manual_review(self):
        self.runs[1]['output']['assessments'][0]['observation']='internal_mismatch'
        result=evaluate(self.cases,self.gold,self.runs,[])
        self.assertEqual(result['falseWarnings'],1)
        self.assertEqual(result['labelMatches'],1)

    def test_legacy_semantic_approval_is_not_reader_approval(self):
        result=evaluate(self.cases,self.gold,self.runs,self.reviews)
        self.assertEqual(result['semanticPasses'],2)
        self.assertEqual(result['readerGuidancePasses'],0)
        self.assertEqual(result['readerUnreviewedCompleted'],2)

    def test_reader_approval_requires_fidelity_and_all_reader_criteria(self):
        for review in self.reviews:
            review['readerGuidance']={'concreteContextDelivered':True,'noInternalIdentifiers':True,
                                     'readerFacingLanguage':True,'note':'Manual fixture review.'}
        self.reviews[0]['readerGuidance']['noInternalIdentifiers']=False
        result=evaluate(self.cases,self.gold,self.runs,self.reviews)
        self.assertEqual(result['semanticPasses'],2)
        self.assertEqual(result['readerGuidancePasses'],1)
        self.assertFalse(result['pairs'][0]['bothReaderGuidancePass'])
        self.reviews[1]['explanationFaithful']=False
        self.assertEqual(evaluate(self.cases,self.gold,self.runs,self.reviews)['readerGuidancePasses'],0)

    def test_incomplete_or_nonboolean_reader_review_rejected(self):
        for reader in [{}, {'concreteContextDelivered':True,'noInternalIdentifiers':'true',
                            'readerFacingLanguage':True,'note':'Not boolean.'}]:
            self.reviews[0]['readerGuidance']=reader
            with self.assertRaises(ValueError): evaluate(self.cases,self.gold,self.runs,self.reviews)


if __name__=='__main__': unittest.main()
