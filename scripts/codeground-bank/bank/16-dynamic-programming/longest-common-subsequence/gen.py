def generate(rng, h):
    tests = [h.case("a", "b"), h.case("z", "z"), h.case("ab", "ba"), h.case("aaaa", "aa"), h.case("abc", "cba"),
             h.case("abcdefghijklmnopqrstuvwxyz", "zyxwvutsrqponmlkjihgfedcba"), h.case("aaaaa", "bbbbb"),
             h.case("abcabcabc", "cbacbacba"), h.case("x", "axbxc"), h.case("abazdc", "bacbad"),
             h.case("a" * 1000, "a" * 1000), h.case("a" * 1000, "b" * 1000), h.case("a" * 1000, "a")]
    for _ in range(30):
        alpha = rng.choice(["ab", "abc", "abcd", "abcdefghijklmnopqrstuvwxyz"])
        tests.append(h.case(h.word(rng, rng.randint(1, 10), alpha), h.word(rng, rng.randint(1, 10), alpha)))
    for _ in range(10):
        alpha = rng.choice(["ab", "abcd", "abcdefghijklmnopqrstuvwxyz"])
        tests.append(h.case(h.word(rng, rng.randint(20, 300), alpha), h.word(rng, rng.randint(20, 300), alpha)))
    n = 1000
    tests.append(h.stress(h.case(h.word(rng, n), h.word(rng, n))))
    tests.append(h.stress(h.case(h.word(rng, n, "ab"), h.word(rng, n, "ab"))))
    tests.append(h.stress(h.case(("ab" * n)[:n], ("ba" * n)[:n])))
    tests.append(h.stress(h.case(h.word(rng, n, "abc"), h.word(rng, n - 1, "abc") + "z")))
    return tests
