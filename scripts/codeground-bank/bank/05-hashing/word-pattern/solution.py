def solve(pattern, words):
    if len(pattern) != len(words):
        return False
    to_word, to_letter = {}, {}
    for c, w in zip(pattern, words):
        if to_word.setdefault(c, w) != w or to_letter.setdefault(w, c) != c:
            return False
    return True
