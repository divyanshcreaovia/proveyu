def generate(rng, h):
    A = "abcdefghijklmnopqrstuvwxyz"
    tests = [h.case("a"), h.case("z"), h.case("aa"), h.case("ab"), h.case("aaaa"), h.case("abab"), h.case("abcd"), h.case("abcabc"),
             h.case("banana"), h.case("aabaa"), h.case(A), h.case("a" * 100), h.case("ab" * 50), h.case("abc" * 33)]
    for _ in range(26):
        tests.append(h.case(h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", A]))))
    for _ in range(12):
        n = rng.randint(50, 300)
        tests.append(h.case(h.word(rng, n, rng.choice(["a", "ab", "abcd", A]))))
    tests.append(h.stress(h.case(h.word(rng, 1000, A))))
    tests.append(h.stress(h.case("a" * 1000)))
    tests.append(h.stress(h.case(h.word(rng, 1000, "ab"))))
    tests.append(h.stress(h.case(("abaab" * 200)[:1000])))
    return tests
