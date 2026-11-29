def generate(rng, h):
    N = 6 * 10 ** 4
    tests = [h.case("abc"), h.case("aaa"), h.case("abcabc"), h.case("aaacb"), h.case("cba"), h.case("aab"), h.case("ccccbbbba"),
             h.case("abcabcabc"), h.case("acbbbbbbb"), h.case("bbbbbbacb"), h.case("ababab"), h.case("abccba")]
    for _ in range(30):
        tests.append(h.case(h.word(rng, rng.randint(3, 10), "abc")))
    for _ in range(10):
        n = rng.randint(100, 400)
        w = [rng.random() for _ in range(3)]
        tests.append(h.case("".join(rng.choices("abc", weights=w, k=n))))
    tests.append(h.stress(h.case(h.word(rng, N, "abc"))))                  # the answer is close to N^2 / 2
    tests.append(h.stress(h.case("a" * (N - 2) + "bc")))                     # each start must look all the way to the end
    tests.append(h.stress(h.case("ab" * (N // 2 - 1) + "cc")))
    tests.append(h.stress(h.case("abc" * (N // 3))))
    return tests
