def generate(rng, h):
    N = 10 ** 5
    tests = [h.case("a", "a"), h.case("a", "b"), h.case("ab", "eidbaooo"), h.case("ab", "eidboaoo"), h.case("abc", "ab"),
             h.case("adc", "dcda"), h.case("hello", "ooolleoooleh"), h.case("abc", "cba"), h.case("aab", "abab"),
             h.case("zz", "zaz"), h.case("xyz", "zyxw"), h.case("abcd", "dddabc"), h.case("a", "zzzzzzzza")]
    for _ in range(30):
        m, n = rng.randint(1, 5), rng.randint(1, 12)
        alpha = "abc"[:rng.randint(1, 3)]
        s2 = h.word(rng, n, alpha)
        if rng.random() < 0.4 and m <= n:
            i = rng.randint(0, n - m)
            s1 = list(s2[i:i + m])
            rng.shuffle(s1)
            s1 = "".join(s1)
        else:
            s1 = h.word(rng, m, alpha)
        tests.append(h.case(s1, s2))
    for _ in range(10):
        n = rng.randint(200, 3000)
        m = rng.randint(1, 30)
        s2 = h.word(rng, n, "abcdefghijklmnopqrstuvwxyz"[:rng.randint(2, 6)])
        if rng.random() < 0.5:
            i = rng.randint(0, n - m)
            s1 = list(s2[i:i + m])
            rng.shuffle(s1)
            s1 = "".join(s1)
        else:
            s1 = h.word(rng, m, "abcdefghijklmnopqrstuvwxyz"[:6])
        tests.append(h.case(s1, s2))
    half = N // 2
    tests.append(h.stress(h.case("b" + "a" * (half - 1), "a" * N)))                          # no match
    s2 = h.word(rng, N - half, "abcdefghijklmnopqrstuvwxyz") + "a" * half
    tests.append(h.stress(h.case("a" * (half - 1) + "z", s2)))                                 # needs one z among the a
    s1 = h.word(rng, half, "abcdefghijklmnopqrstuvwxyz")
    t = list(s1)
    rng.shuffle(t)
    tests.append(h.stress(h.case(s1, h.word(rng, N - half, "abcdefghijklmnopqrstuvwxyz") + "".join(t))))  # match at the very end
    tests.append(h.stress(h.case(h.word(rng, N, "ab"), h.word(rng, N - 1, "ab"))))              # s1 longer than s2
    return tests
