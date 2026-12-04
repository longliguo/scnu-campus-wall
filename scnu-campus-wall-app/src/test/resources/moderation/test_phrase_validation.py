"""Offline checks: python -B -m unittest discover -s this directory."""
import itertools
import json
from pathlib import Path
import unittest

import sys
sys.dont_write_bytecode = True
from phrase_validation import validate_no_containment


class PhraseValidationTest(unittest.TestCase):
    def test_middle_substring(self):
        with self.assertRaises(ValueError):
            validate_no_containment(['bc', 'abcd'])

    def test_duplicates(self):
        with self.assertRaises(ValueError):
            validate_no_containment(['ab', 'ab'])

    def test_no_containment(self):
        validate_no_containment(['ab', 'bc', 'cd'])

    def test_removing_longer_phrase_preserves_coverage(self):
        before = ['ab', 'cabc', 'bc']
        after = ['ab', 'bc']
        for size in range(7):
            for letters in itertools.product('abc', repeat=size):
                text = ''.join(letters)
                self.assertEqual(any(word in text for word in before),
                                 any(word in text for word in after))

    def test_approved_list(self):
        root = Path(__file__).resolve().parents[5]
        review = json.loads((root / 'docs/database/moderation/approved-phrases.json')
                            .read_text(encoding='utf-8'))
        validate_no_containment([row['word'] for row in review['phrases']])
        stats = review['containment_deduplication']
        self.assertEqual(stats['review_accepted_count'],
                         len(review['phrases']) + stats['containment_removed_count'])


if __name__ == '__main__':
    unittest.main()
