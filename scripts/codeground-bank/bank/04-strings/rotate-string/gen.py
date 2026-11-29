def rot(s, k):
    return s[k:] + s[:k]


def generate(rng, h):
    pairs = [("a", "a"), ("ab", "ba"), ("ab", "ab"), ("abc", "cab"), ("abc", "acb"), ("abcde", "cdeab"), ("abcde", "abced"),
             ("aab", "aba"), ("aab", "abb"), ("abc", "ab"), ("ab", "abc"), ("aa", "a"), ("abab", "baba"), ("abcd", "dcba")]
    tests = [h.case(s, g) for s, g in pairs]
    for i in range(40):
        n = rng.randint(1, 10)
        s = h.word(rng, n, rng.choice(["ab", "abc"]))
        if i % 4 == 3:
            g = h.word(rng, rng.randint(1, 10), "ab")
        else:
            g = rot(s, rng.randrange(n))
            if i % 4 == 2:
                j = rng.randrange(n)
                g = g[:j] + ("a" if g[j] != "a" else "b") + g[j + 1:]
        tests.append(h.case(s, g))
    for i in range(6):
        s = h.word(rng, rng.randint(30, 100), "abcdefghijklmnopqrstuvwxyz")
        tests.append(h.case(s, rot(s, rng.randrange(len(s))) if i % 2 == 0 else rot(s, rng.randrange(len(s)))[::-1]))
    tests.append(h.stress(h.case("a" * 99 + "b", "b" + "a" * 99)))
    tests.append(h.stress(h.case("a" * 99 + "b", "a" * 100)))
    tests.append(h.stress(h.case("ab" * 50, "ba" * 50)))
    tests.append(h.stress(h.case("a" * 50 + "b" * 50, "a" * 49 + "b" * 50 + "c")))
    return tests
