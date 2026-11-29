def generate(rng, h):
    tests = [h.case("aab"), h.case("ab"), h.case("abc"), h.case("aba"), h.case("abba"), h.case("abcba"), h.case("racecar"),
             h.case("abacdc"), h.case("aaaabaaaa"), h.case("abcdefghij"), h.case("banana"), h.case("ababbbabbababa"),
             h.case("aaaaaaaaaaaaaaaaaaab")]
    # small random
    for _ in range(30):
        tests.append(h.case(h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc"]))))
    # medium random
    for _ in range(8):
        tests.append(h.case(h.word(rng, rng.randint(11, 300), rng.choice(["ab", "abc", "abcd"]))))
    # the largest strings: recursion over the first piece (no memo) never finishes
    tests.append(h.stress(h.case("a" * 2000)))
    tests.append(h.stress(h.case("abcdefghijklmnopqrstuvwxyz" * 76 + "abcd")))
    tests.append(h.stress(h.case(("a" * 999 + "b") * 2)))
    half = h.word(rng, 1000, "ab")
    tests.append(h.stress(h.case(half + half[::-1])))
    return tests
