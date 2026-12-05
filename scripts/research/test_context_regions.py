import copy
import unittest
from context_regions import project


class RegionTest(unittest.TestCase):
    def test_links_explicit_controls_without_mutating_passages(self):
        source = [{'id':'q','text':'입장 조건?'},{'id':'a','text':'예약자는 신분증을 보여요.'},{'id':'b','text':'날씨 소식'}]
        before = copy.deepcopy(source)
        html = '<button aria-controls="r">입장 조건?</button><div id="r" hidden><p>예약자는 <strong>신분증</strong>을 보여요.</p><script>날씨 소식</script></div>'
        out = project(html, source)
        self.assertEqual(out['groups'][0]['sourceIds'], ['a'])
        self.assertEqual(out['groups'][0]['controlSourceId'], 'q')
        self.assertEqual(source, before)

    def test_does_not_guess_duplicate_target_or_repeated_text(self):
        source = [{'id':'q','text':'Question'},{'id':'a','text':'Answer'}]
        html = '<button aria-controls="r">Question</button><div id="r">Answer</div><div id="r">Answer</div>'
        self.assertEqual(project(html, source)['groups'], [])
        html = '<button aria-controls="r">Question</button><div id="r">Answer</div><button aria-controls="s">Question</button><div id="s">Answer</div>'
        self.assertEqual(project(html, source)['groups'], [])

    def test_partial_words_and_numbers_do_not_become_region_members(self):
        source = [{'id':'q','text':'Question'}, {'id':'no','text':'No'},
                  {'id':'number','text':'12'}, {'id':'ko','text':'예약'},
                  {'id':'actual','text':'Nobody has 120 reservations; 예약자는 확인하세요.'}]
        html = '<button aria-controls="r">Question</button><div id="r"><p>Nobody has 120 reservations; 예약자는 확인하세요.</p></div>'
        self.assertEqual(project(html, source)['groups'][0]['sourceIds'], ['actual'])

    def test_complete_short_response_and_inline_markup_still_match(self):
        source = [{'id':'q','text':'Question'}, {'id':'a','text':'No.'}, {'id':'b','text':'Use ID 12.'}]
        html = '<button aria-controls="r">Question</button><div id="r"><p><b>No</b>.</p><p>Use ID <em>12</em>.</p></div>'
        self.assertEqual(project(html, source)['groups'][0]['sourceIds'], ['a', 'b'])

    def test_multiple_control_targets_and_duplicate_snapshot_ids_rejected(self):
        source = [{'id':'q','text':'Question'},{'id':'a','text':'Answer'}]
        html = '<button aria-controls="r s">Question</button><div id="r">Answer</div>'
        self.assertEqual(project(html, source)['groups'], [])
        with self.assertRaises(ValueError):
            project('', source + [source[0]])


if __name__ == '__main__':
    unittest.main()
