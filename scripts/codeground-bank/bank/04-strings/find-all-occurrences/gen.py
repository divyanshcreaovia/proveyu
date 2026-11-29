def generate(rng, h):
    hand = [("a", "a"), ("a", "b"), ("ab", "b"), ("ab", "ab"), ("ab", "ba"), ("aaa", "a"), ("aaa", "aaa"),
            ("abcabcabc", "abc"), ("abcabcabc", "cab"), ("aabaabaab", "aab"), ("ababababa", "ababa"),
            ("abcdefghijklmnopqrstuvwxyz", "z"), ("abcdefghijklmnopqrstuvwxyz", "a"), ("mississippi", "issi"),
            ("mississippi", "ssippi"), ("aaaaaaaaab", "aaab"), ("baaaaaaaaa", "baa")]
    tests = [h.case(t, p) for t, p in hand]
    for _ in range(25):
        alpha = rng.choice(["a", "ab", "abc"])
        n = rng.randint(1, 15)
        tests.append(h.case(h.word(rng, n, alpha), h.word(rng, rng.randint(1, min(n, 4)), alpha)))
    for _ in range(10):
        alpha = rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"])
        n = rng.randint(100, 2000)
        tests.append(h.case(h.word(rng, n, alpha), h.word(rng, rng.randint(1, 6), alpha)))
    for _ in range(4):  # periodic text, pattern = several periods
        per = h.word(rng, rng.randint(1, 5), "ab")
        text = (per * 1000)[:rng.randint(200, 3000)]
        tests.append(h.case(text, per * rng.randint(1, 8)))
    n = 2 * 10 ** 5
    tests.append(h.stress(h.case("a" * n, "a" * (n // 2 - 1) + "b")))
    tests.append(h.stress(h.case("ab" * (n // 2), "ab" * 60000 + "a")))
    tests.append(h.stress(h.case(h.word(rng, n, "ab"), h.word(rng, 10, "ab"))))
    tests.append(h.stress(h.case("a" * 50000, "a" * 25000)))
    return tests
