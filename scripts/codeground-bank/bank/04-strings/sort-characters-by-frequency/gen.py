def generate(rng, h):
    alnum = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    hand = ["tree", "cccaaa", "Aabb", "aA", "Aa", "zyxwvu", "0123456789", "9876543210", "aaaaaaaaaa", "ab" * 5,
            "zzzZZZ999", "abcabcabcd", alnum, alnum[::-1], "z" + "a" * 5 + "Z" * 5]
    tests = [h.case(s) for s in hand]
    for _ in range(25):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "aAbB", "abc123", alnum]))))
    for _ in range(12):
        n = rng.randint(50, 2000)
        tests.append(h.case(h.word(rng, n, rng.choice([alnum, "xyzXYZ", alnum[:rng.randint(1, 62)]]))))
    # skewed counts: character k appears about k times more often
    weights = "".join(c * (i + 1) for i, c in enumerate(alnum))
    tests.append(h.case(h.word(rng, 5000, weights)))
    tests.append(h.stress(h.case(h.word(rng, 500000, alnum))))
    tests.append(h.stress(h.case(h.word(rng, 200000, weights))))
    tests.append(h.stress(h.case("a" * 100000)))
    return tests
