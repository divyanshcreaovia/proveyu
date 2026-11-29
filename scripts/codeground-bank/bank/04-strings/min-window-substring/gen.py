def generate(rng, h):
    L = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    hand = [("a", "b"), ("ab", "b"), ("ab", "a"), ("ab", "ba"), ("aa", "aa"), ("aA", "a"), ("aA", "A"), ("Aa", "aA"),
            ("abc", "d"), ("abcabc", "cba"), ("aaabbbccc", "abc"), ("cabwefgewcwaefgcf", "cae"), ("abcdef", "f"),
            ("abcdef", "a"), ("xyzxyz", "zzz"), ("bdab", "ab"), ("ab", "abc"), ("AbCdEfG", "GfE")]
    tests = [h.case(s, t) for s, t in hand]
    for _ in range(25):
        alpha = rng.choice(["ab", "abc", "aAbB", "abcd"])
        tests.append(h.case(h.word(rng, rng.randint(1, 12), alpha), h.word(rng, rng.randint(1, 4), alpha)))
    for _ in range(10):
        alpha = rng.choice(["abc", "abcdef", L])
        tests.append(h.case(h.word(rng, rng.randint(50, 200), alpha), h.word(rng, rng.randint(1, 15), alpha)))
    n = 10 ** 5
    tests.append(h.stress(h.case("a" * (n - 1) + "b", "ab")))
    tests.append(h.stress(h.case(h.word(rng, n, L), L)))
    tests.append(h.stress(h.case(h.word(rng, n, "ab"), "a" * 30000 + "b" * 30000)))
    tests.append(h.stress(h.case("b" + "a" * (n - 1), "a" * (n - 1) + "c")))
    return tests
