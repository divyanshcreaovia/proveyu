def generate(rng, h):
    hand = ["aa", "ab", "aba", "abba", "abcba", "abacaba", "zz", "abcdefghijklmnopqrstuvwxyz", "aaaaab", "baaaaa",
            "abcddcbaxyz", "abaxcdc", "xabaycdc", "abcbdefed", "zyxwvutsrqponmlkjihgfedcba", "aabbaa", "aab", "baa",
            "racecar", "noonracecar"]
    tests = [h.case(s) for s in hand]
    for _ in range(25):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "abc", "abcd"]))))
    for _ in range(12):
        n = rng.randint(50, 200)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"]))))
    tests.append(h.stress(h.case("a" * 1000)))
    tests.append(h.stress(h.case("ab" * 500)))
    tests.append(h.stress(h.case("a" * 499 + "b" + "a" * 500)))
    tests.append(h.stress(h.case(h.word(rng, 1000, "ab"))))
    return tests
