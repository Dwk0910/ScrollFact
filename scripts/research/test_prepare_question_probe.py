import copy
import unittest
from prepare_question_probe import prepare


class ProbePreparationTest(unittest.TestCase):
    def setUp(self):
        self.original = {'passages': [{'id': 's1', 'text': 'PRIVATE_ORIGINAL_A'},
                                      {'id': 's2', 'text': 'PRIVATE_ORIGINAL_B'}]}
        self.questions = [{'id': 'q1', 'text': '기간은?', 'sourceAnswer': 'PRIVATE_ANSWER',
                           'excerpts': [{'blockId': 's1', 'quote': 'PRIVATE_ORIGINAL_A'}]}]
        self.draft = {'readingUnits': [{'id': 'u', 'title': '제목', 'sourceIds': ['s1', 's2'],
                       'paragraphs': [{'sourceIds': ['s1'], 'text': '해설1'},
                                      {'sourceIds': ['s2'], 'text': '해설2'}]}]}

    def test_only_draft_and_questions_leave_the_boundary(self):
        before = copy.deepcopy((self.original, self.questions, self.draft))
        result = prepare(*before)
        self.assertNotIn('PRIVATE_', str(result))
        self.assertEqual(result['questions'][0]['blockIds'], ['u:paragraph-1'])
        self.assertEqual(len(result['passages']), 2)
        self.assertEqual(before, (self.original, self.questions, self.draft))

    def test_question_with_multiple_sources_maps_all_related_paragraphs(self):
        self.questions[0]['excerpts'].append({'blockId': 's2', 'quote': 'PRIVATE_ORIGINAL_B'})
        result = prepare(self.original, self.questions, self.draft)
        self.assertEqual(result['questions'][0]['blockIds'], ['u:paragraph-1', 'u:paragraph-2'])

    def test_forged_reference_or_quote_is_rejected(self):
        for field, value in [('blockId', 'unknown'), ('quote', 'invented')]:
            q = copy.deepcopy(self.questions)
            q[0]['excerpts'][0][field] = value
            with self.assertRaises(ValueError): prepare(self.original, q, self.draft)

    def test_incomplete_draft_or_duplicate_question_cannot_silently_shrink_check(self):
        self.draft['readingUnits'][0]['paragraphs'].pop()
        with self.assertRaises(ValueError): prepare(self.original, self.questions, self.draft)
        self.setUp()
        with self.assertRaises(ValueError): prepare(self.original, self.questions * 2, self.draft)

    def test_question_text_is_not_claimed_to_be_free_of_answer_leakage(self):
        self.questions[0]['text'] = '기간이 3일이라는 뜻인가요?'
        result = prepare(self.original, self.questions, self.draft)
        self.assertEqual(result['questions'][0]['text'], self.questions[0]['text'])
