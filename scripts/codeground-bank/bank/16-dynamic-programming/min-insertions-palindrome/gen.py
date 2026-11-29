def generate(rng, h):
    tests = [h.case(s) for s in ("a", "z", "ab", "aa", "abc", "aba", "abcd", "mbadm", "leetcode", "zzazz", "abcba",
                                 "abcdefghijklmnopqrstuvwxyz", "aab", "baa", "racecars", "q" * 500, "ab" * 250)]
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "abc", "abcde", "abcdefghijklmnopqrstuvwxyz"]))))
    for _ in range(10):
        n = rng.randint(30, 200)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "abcd", "abcdefghijklmnopqrstuvwxyz"]))))
    # the longest strings: the plain recursion branches on every mismatch
    half = h.word(rng, 250, "abc")
    noisy = list(half + half[::-1])
    for _ in range(60):
        noisy[rng.randrange(500)] = rng.choice("xyz")
    tests.append(h.stress(h.case(h.word(rng, 500))))
    tests.append(h.stress(h.case(h.word(rng, 500, "ab"))))
    tests.append(h.stress(h.case("".join(noisy))))
    return tests
