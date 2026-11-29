def generate(rng, h):
    hand = ["aa", "ab", "aba", "abcab", "abcabc", "aabaaab", "aabaabaa", "abacabab", "abcdabcabcd", "z" * 7,
            "abababa", "abcdefghijklmnopqrstuvwxyz", "aaab", "baaa", "abaab"]
    tests = [h.case(s) for s in hand]
    for _ in range(22):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, rng.choice(["a", "ab", "abc"]))))
    for _ in range(8):  # periodic strings with a long border
        p = h.word(rng, rng.randint(1, 6), "abc")
        s = (p * 50)[:rng.randint(len(p) + 1, 300)]
        tests.append(h.case(s))
    for _ in range(8):
        n = rng.randint(50, 300)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"]))))
    n = 10 ** 5
    tests.append(h.stress(h.case("a" * (n - 1) + "b")))
    tests.append(h.stress(h.case("a" * n)))
    tests.append(h.stress(h.case(("a" * 999 + "b") * 99 + "a" * 999 + "c")))
    tests.append(h.stress(h.case(h.word(rng, n, "ab"))))
    return tests
