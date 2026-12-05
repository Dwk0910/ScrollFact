import unittest
from source_spans import spans, windows


class SourceSpansTest(unittest.TestCase):
    def test_lossless_unicode_whitespace_and_line_endings(self):
        for text in ['', '😀 조건\r\n\r\n끝', 'a\rb\n', ' \n\t', '줄바꿈 없음']:
            rows = spans(text)
            self.assertEqual(''.join(x['focusText'] for x in rows), text)
            for row in rows:
                self.assertEqual(text[row['startCodePoint']:row['endCodePoint']], row['focusText'])
        self.assertEqual(spans('😀\nx')[0]['endCodePoint'], 2)

    def test_fences_preserve_comments_and_do_not_close_on_shorter_marker(self):
        text = '설명\n````ts\n// 정상 데이터\n```\ncall(data)\n````\n끝'
        rows = spans(text)
        self.assertEqual([r['unitKind'] for r in rows], ['physical_line', 'code_block', 'physical_line'])
        self.assertIn('// 정상 데이터', rows[1]['focusText'])

    def test_unclosed_and_mismatched_fences_do_not_drop_remainder(self):
        text = '~~~js\na()\n```\n설명'
        self.assertEqual(spans(text), [{'startCodePoint': 0, 'endCodePoint': len(text), 'focusText': text, 'unitKind': 'unclosed_code_block'}])

    def test_inline_backticks_are_not_fences(self):
        rows = spans('```not`fence\nnormal')
        self.assertEqual([r['unitKind'] for r in rows], ['physical_line', 'physical_line'])

    def test_windows_cover_every_character_without_rewriting(self):
        for text in ['  😀 하나 둘 셋 넷 다섯 여섯\r\n\n끝', 'one two three four five six seven', '']:
            for width, overlap in [(1, 0), (3, 0), (3, 2), (12, 4)]:
                covered = set()
                for row in windows(text, width, overlap):
                    start, end = row['startCodePoint'], row['endCodePoint']
                    self.assertEqual(text[start:end], row['focusText'])
                    covered.update(range(start, end))
                self.assertEqual(covered, set(range(len(text))))

    def test_windows_keep_code_intact_and_validate_limits(self):
        text = '```\nfirst second third fourth fifth\n```'
        self.assertEqual(windows(text, 2, 1), spans(text))
        for width, overlap in [(0, 0), (2, 2), (2, -1), (True, 0), (2.5, 1)]:
            with self.assertRaises(ValueError): windows('text', width, overlap)


if __name__ == '__main__': unittest.main()
