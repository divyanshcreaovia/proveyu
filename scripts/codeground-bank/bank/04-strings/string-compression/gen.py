def generate(rng, h):
    def runs(k, lo, hi, alpha="abcdefghijklmnopqrstuvwxyz"):
        out, last = [], ""
        for _ in range(k):
            c = rng.choice(alpha)
            while c == last and len(alpha) > 1:
                c = rng.choice(alpha)
            out.append(c * rng.randint(lo, hi))
            last = c
        return "".join(out)

    hand = ["a", "aa", "ab", "aab", "abb", "abc", "aabcccccaaa", "a" * 9, "a" * 10, "a" * 11, "a" * 99 + "b" * 100,
            "zzzzzzzzzzzzzzzzzzzzy", "abababab", "aaabaaa", "z"]
    tests = [h.case(s) for s in hand]
    for _ in range(25):
        tests.append(h.case(runs(rng.randint(1, 6), 1, 4, rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"]))))
    for _ in range(15):
        tests.append(h.case(runs(rng.randint(20, 400), 1, rng.choice([2, 15, 150]))))
    tests.append(h.stress(h.case("a" * 100000)))
    tests.append(h.stress(h.case(h.word(rng, 100000, "ab"))))
    tests.append(h.stress(h.case(("xy" * 50000))))
    tests.append(h.stress(h.case(runs(9000, 1, 21)[:100000])))
    return tests
