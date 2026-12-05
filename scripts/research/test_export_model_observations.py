import unittest
from export_model_observations import aggregate

class ModelObservationsTest(unittest.TestCase):
    def test_missing_usage_and_missing_attempts_are_not_filled_from_task_totals(self):
        rows,missing=aggregate('Gemini',[{'label':'a','model':'m','httpCalls':3,'usage':{'promptTokenCount':99999},'attempts':[
            {'http':200,'inputTokens':10,'outputTokens':0,'elapsedMs':80},
            {'http':503,'elapsedMs':1}]}])
        row=rows[0]
        self.assertEqual(missing,1)
        self.assertEqual(row['http2xxRateOverRecordedAttempts'],.5)
        self.assertEqual(row['tokens']['input'],{'knownSum':10,'reportedAttempts':1,'unreportedAttempts':1})
        self.assertEqual(row['tokens']['outputProviderNative']['knownSum'],0)
        self.assertIsNone(row['tokens']['reasoning']['knownSum'])
        self.assertEqual(row['successLatencyP50Ms'],80)
    def test_groq_completion_does_not_double_count_reasoning_and_actual_model_is_used(self):
        rows,_=aggregate('Groq',[{'label':'b','model':'requested','attempts':[{'model':'actual','http':200,
            'providerUsage':{'prompt_tokens':5,'completion_tokens':12,'reasoning_tokens':8}}]}])
        self.assertEqual(rows[0]['model'],'actual')
        self.assertEqual(rows[0]['tokens']['outputProviderNative']['knownSum'],12)
        self.assertEqual(rows[0]['tokens']['reasoning']['knownSum'],8)
        self.assertIsNone(rows[0]['semanticAccuracy'])
    def test_duplicate_task_labels_are_not_silently_counted_twice(self):
        with self.assertRaises(ValueError):aggregate('Gemini',[{'label':'a'},{'label':'a'}])

if __name__=='__main__':unittest.main()
