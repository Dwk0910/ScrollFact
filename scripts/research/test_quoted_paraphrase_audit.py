import unittest
from quoted_paraphrase_audit import audit


class QuotedParaphraseAuditTest(unittest.TestCase):
    def run_audit(self, text, ids=None):
        return audit({'passages': [{'id': 's1', 'text': '원하지 않는 문서는 뺄 수 있어야 한다.'},
                                    {'id': 's2', 'text': '시행하지 않았다.'}]},
                     [{'id': 'u1', 'paragraphs': [{'sourceIds': ids or ['s1'], 'text': text}]}])

    def test_changed_modal_in_quotes_is_flagged(self):
        rows = self.run_audit('수빈은 “원하지 않는 문서는 뺄 수 있다”라고 했다.')
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]['kind'], 'quote_not_verbatim')
        self.assertEqual(rows[0]['semanticVerdict'], 'not_assessed')

    def test_exact_span_and_whitespace_are_allowed(self):
        self.assertEqual(self.run_audit('“원하지 않는   문서는 뺄 수 있어야 한다”라고 했어요.'), [])

    def test_other_source_does_not_validate_wrong_anchor(self):
        rows = self.run_audit('“시행하지 않았다”라고 했어요.')
        self.assertEqual(rows[0]['kind'], 'quote_outside_linked_sources')
        self.assertEqual(rows[0]['matchingOtherSourceIds'], ['s2'])

    def test_unquoted_paraphrase_is_not_claimed_as_checked(self):
        self.assertEqual(self.run_audit('문서를 뺄 수 있다고 했어요.'), [])
        self.assertEqual(self.run_audit('`"some code"`'), [])


if __name__ == '__main__':
    unittest.main()
