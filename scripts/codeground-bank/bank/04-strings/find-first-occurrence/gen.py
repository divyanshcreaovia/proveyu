def generate(rng, h):
    pairs = [("a", "a"), ("a", "b"), ("ab", "abc"), ("abc", "c"), ("abc", "a"), ("aaa", "aaaa"), ("mississippi", "issip"),
             ("mississippi", "issipi"), ("sadbutsad", "sad"), ("leetcode", "leeto"), ("aaaaab", "aab"), ("abababc", "ababc"),
             ("hello", "ll"), ("abc", "abc"), ("xyz", "zyx")]
    tests = [h.case(a, b) for a, b in pairs]
    for i in range(35):
        alpha = rng.choice(["ab", "abc", "a"]) if i % 5 else "abcdefghijklmnopqrstuvwxyz"
        hay = h.word(rng, rng.randint(1, 10), alpha)
        if i % 3 == 0:
            j = rng.randrange(len(hay))
            needle = hay[j:j + rng.randint(1, 4)]
        else:
            needle = h.word(rng, rng.randint(1, 4), alpha)
        tests.append(h.case(hay, needle))
    for i in range(8):
        hay = h.word(rng, rng.randint(100, 3000), "ab")
        j = rng.randrange(len(hay) - 20)
        needle = hay[j:j + rng.randint(5, 20)] if i % 2 == 0 else h.word(rng, rng.randint(10, 15), "ab")
        tests.append(h.case(hay, needle))
    n = 10 ** 4
    tests.append(h.stress(h.case("a" * (n - 1) + "b", "a" * 5000 + "b")))
    tests.append(h.stress(h.case("a" * n, "a" * 5000 + "b")))
    tests.append(h.stress(h.case("ab" * (n // 2), "ab" * 2500 + "b")))
    tests.append(h.stress(h.case("a" * n, "a" * n)))
    return tests
