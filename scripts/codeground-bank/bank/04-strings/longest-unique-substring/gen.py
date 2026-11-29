ALNUM = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"


def generate(rng, h):
    tests = ["a", "aa", "ab", "aab", "abb", "aba", "abcabcd", "tmmzuxt", "aabaab", "abcdeafghij", "Aa", "a1A1a", "0123456789",
             "ABCDEFGHIJKLMNOPQRSTUVWXYZ", "zyxzyxwz", ALNUM, ALNUM + ALNUM]
    tests = [h.case(s) for s in tests]
    seen = set(tests)
    while len(tests) < 57:
        t = h.case(h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", "abcde", "abcdefghij", ALNUM])))
        if t not in seen:
            seen.add(t)
            tests.append(t)
    for _ in range(8):
        tests.append(h.case(h.word(rng, rng.randint(50, 200), rng.choice(["abcdefghij", "abcdefghijklmnopqrst", ALNUM]))))
    n = 5 * 10 ** 4
    tests.append(h.stress(h.case("a" * n)))
    tests.append(h.stress(h.case((ALNUM * (n // 62 + 1))[:n])))
    tests.append(h.stress(h.case(h.word(rng, n, ALNUM))))
    tests.append(h.stress(h.case("ab" * (n // 2))))
    return tests
