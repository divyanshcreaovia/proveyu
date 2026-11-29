def generate(rng, h):
    hand = ["aa", "ba", "abb", "aab", "abc", "abcba", "abba", "aabba", "racecar", "racecars", "abacabad", "zzzzz",
            "abcdefghijklmnopqrstuvwxyz", "aaaab", "baaaa", "abab"]
    tests = [h.case(s) for s in hand]
    for _ in range(25):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, rng.choice(["a", "ab", "abc"]))))
    for _ in range(6):  # a long palindromic prefix followed by noise
        half = h.word(rng, rng.randint(1, 60), "ab")
        tests.append(h.case(half + "c" + half[::-1] + h.word(rng, rng.randint(1, 40), "abc")))
    for _ in range(6):
        tests.append(h.case(h.word(rng, rng.randint(50, 300), rng.choice(["ab", "abcdefghijklmnopqrstuvwxyz"]))))
    n = 2 * 10 ** 5
    tests.append(h.stress(h.case("a" * (n // 2) + "b" + "a" * (n // 2 - 1))))
    tests.append(h.stress(h.case("a" * (n // 2) + "b" + "a" * (n // 2 - 2) + "c")))
    tests.append(h.stress(h.case("a" * n)))
    tests.append(h.stress(h.case(h.word(rng, 50000, "ab"))))
    return tests
