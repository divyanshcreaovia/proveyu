def generate(rng, h):
    al = "abcdefghijklmnopqrstuvwxyz"
    tests = [h.case("a"), h.case("aa"), h.case("ab"), h.case("ba"), h.case("aab"), h.case("abab"), h.case("abcba"),
             h.case(al), h.case(al + al), h.case(al + al[::-1] + "q"), h.case("zzzzy"), h.case("yzzzz")]
    for _ in range(36):
        n = rng.randint(1, 10)
        tests.append(h.case(h.word(rng, n, rng.choice(["ab", "abc", "abcd", al]))))
    for _ in range(10):
        n = rng.randint(100, 5000)
        s = list(h.word(rng, n, al[:rng.randint(1, 26)]) * 2)
        rng.shuffle(s)
        if rng.random() < 0.7:
            s.insert(rng.randrange(len(s) + 1), "z" if "z" not in s else "")
        tests.append(h.case("".join(s) or "z"))
    n = 100000
    s = list(h.word(rng, (n - 1) // 2, al[:25]) * 2)
    rng.shuffle(s)
    tests.append(h.stress(h.case("".join(s) + "z")))      # the only unique letter is the last one
    tests.append(h.stress(h.case("q" * n)))
    tests.append(h.stress(h.case(h.word(rng, n, al))))
    return tests
