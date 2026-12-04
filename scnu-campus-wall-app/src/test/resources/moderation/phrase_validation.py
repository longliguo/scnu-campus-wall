"""Validate exact contiguous-substring constraints without semantic classification."""


def validate_no_containment(words):
    seen = set()
    for word in words:
        if word in seen:
            raise ValueError('Duplicate phrase')
        seen.add(word)
    for word in words:
        for start in range(len(word)):
            for end in range(start + 1, len(word) + 1):
                if end - start < len(word) and word[start:end] in seen:
                    raise ValueError('Phrase contains another approved phrase')
