def generate(rng, h):
    tests = [h.case(w) for w in ["a", "z", "ab", "aba", "abba", "abc", "racecar", "abcdefghijkl", "aaaa", "abababababab",
                                 "aabbaabbaabb", "noonabbad", "zzzzzzzzzzzy", "xyzzyx"]]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "ab", "abc", "aab", "abcd"]))))
    for _ in range(8):
        tests.append(h.case(h.word(rng, rng.randint(11, 12), rng.choice(["ab", "abc", "aab"]))))
    tests.append(h.stress(h.case("aaaaaaaaaaaa")))   # 2048 splits, the most possible
    tests.append(h.stress(h.case("aaaaabaaaaab")))
    tests.append(h.stress(h.case("abaabaabaaba")))
    return tests
