"""Emit SQL from the explicitly reviewed phrase list; no automatic semantic classification."""
import json
import unicodedata
from collections import Counter
from pathlib import Path
import sys
sys.dont_write_bytecode = True
from phrase_validation import validate_no_containment

root = Path(__file__).resolve().parents[5]
out = root / 'docs/database/moderation'
review = json.loads((out / 'approved-phrases.json').read_text(encoding='utf-8'))
phrases = review['phrases']
validate_no_containment([row['word'] for row in phrases])
seen = set()
for row in phrases:
    word = row['word']
    if not 2 <= len(word) <= 255 or word != unicodedata.normalize('NFKC', word).strip().lower():
        raise ValueError('Reviewed phrase must be normalized and within the database limit')
    if word in seen or any(ord(character) < 32 or character in "\\@" for character in word):
        raise ValueError('Duplicate phrase or unsupported identifier/control character')
    seen.add(word)

def quote(value):
    return "'" + value.replace("'", "''") + "'"

sql = ['-- Only explicitly reviewed, definitive rejection phrases. No REVIEW rows.',
       '-- Reimport preserves existing rows and their enabled state.',
       'SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;', "SET time_zone = '+00:00';", 'START TRANSACTION;']
for start in range(0, len(phrases), 250):
    rows = []
    for row in phrases[start:start + 250]:
        values = [row['word'], row['category'], row['source']]
        rows.append('(' + ','.join(quote(value) for value in values)
                    + ',1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))')
    sql.append('INSERT INTO audit_prohibited_phrase '
               '(phrase,category,source,is_enabled,create_time,update_time) VALUES\n'
               + ',\n'.join(rows) + '\nON DUPLICATE KEY UPDATE id=id;')
sql.append('COMMIT;')
(out / 'seed.sql').write_text('\n'.join(sql) + '\n', encoding='utf-8')
manifest = {'sources': review['sources'], 'review': review['review'],
            'containment_deduplication': review['containment_deduplication'],
            'unique_rules': len(phrases), 'actions': {'REJECT': len(phrases)},
            'categories': dict(Counter(row['category'] for row in phrases))}
(out / 'manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
print(json.dumps({key: value for key, value in manifest.items() if key != 'sources'}, ensure_ascii=True))
