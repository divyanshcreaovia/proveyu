def generate(rng, h):
    tests = [h.case(a, b) for a, b in [("a", "a"), ("a", "b"), ("abc", "abc"), ("abcde", "xbcdy"), ("abab", "baba"),
                                       ("xyzabc", "abcxyz"), ("aaaa", "aa"), ("ab", "ba"), ("abcdxyz", "xyzabcd"),
                                       ("zxabcdezy", "yzabcdezx"), ("a" * 1000, "a"), ("b", "ab" * 500)]]
    for _ in range(30):
        alpha = rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"])
        tests.append(h.case(h.word(rng, rng.randint(1, 12), alpha), h.word(rng, rng.randint(1, 12), alpha)))
    for _ in range(10):
        alpha = rng.choice(["ab", "abcd", "abcdefghijklmnopqrstuvwxyz"])
        a, b = h.word(rng, rng.randint(30, 200), alpha), h.word(rng, rng.randint(30, 200), alpha)
        if rng.random() < 0.5:  # plant a long common piece
            piece = h.word(rng, rng.randint(5, 25), alpha)
            i, j = rng.randrange(len(a)), rng.randrange(len(b))
            a, b = a[:i] + piece + a[i:], b[:j] + piece + b[j:]
        tests.append(h.case(a, b))
    # the longest strings: trying every substring of a against every position of b is far too slow
    tests.append(h.stress(h.case("a" * 999 + "b", "a" * 1000)))
    tests.append(h.stress(h.case(h.word(rng, 1000, "ab"), h.word(rng, 1000, "ab"))))
    piece = h.word(rng, 400, "abc")
    tests.append(h.stress(h.case(h.word(rng, 300, "abc") + piece + h.word(rng, 300, "abc"),
                                 h.word(rng, 550, "abc") + piece[:-1] + h.word(rng, 51, "abc"))))
    return tests
