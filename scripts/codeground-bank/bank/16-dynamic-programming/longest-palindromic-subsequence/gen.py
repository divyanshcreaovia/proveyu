def generate(rng, h):
    tests = [h.case(s) for s in ("a", "z", "ab", "aa", "aba", "abc", "abcd", "abba", "racecar", "bbbab", "cbbd",
                                 "abcdefghijklmnopqrstuvwxyz", "aaaaaaaaaa", "abcba" * 3, "xyzzyxab")]
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "abc", "abcde", "abcdefghijklmnopqrstuvwxyz"]))))
    for _ in range(10):
        n = rng.randint(30, 200)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "abcd", "abcdefghijklmnopqrstuvwxyz"]))))
    # the longest strings: the plain recursion branches on every mismatch and never finishes
    half = h.word(rng, 500, "abc")
    noisy = list(half + half[::-1])
    for _ in range(100):
        noisy[rng.randrange(1000)] = rng.choice("xyz")
    tests.append(h.stress(h.case(h.word(rng, 1000))))
    tests.append(h.stress(h.case(h.word(rng, 1000, "ab"))))
    tests.append(h.stress(h.case("".join(noisy))))
    tests.append(h.stress(h.case("q" * 1000)))
    return tests
