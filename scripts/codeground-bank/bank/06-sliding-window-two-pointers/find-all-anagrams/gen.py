def shuffled(rng, s):
    t = list(s)
    rng.shuffle(t)
    return "".join(t)


def generate(rng, h):
    N = 10 ** 5
    A = "abcdefghijklmnopqrstuvwxyz"
    tests = [h.case("a", "a"), h.case("a", "b"), h.case("cbaebabacd", "abc"), h.case("abab", "ab"), h.case("ab", "abc"),
             h.case("aaaaa", "aa"), h.case("abcabc", "cab"), h.case("zyxwv", "vwxyz"), h.case("baa", "aa"),
             h.case("abcd", "dcba"), h.case("aabbaabb", "ab"), h.case("xyz", "q")]
    for _ in range(30):
        n, m = rng.randint(1, 12), rng.randint(1, 4)
        alpha = "abc"[:rng.randint(1, 3)]
        s = h.word(rng, n, alpha)
        if rng.random() < 0.5 and m <= n:
            i = rng.randint(0, n - m)
            p = shuffled(rng, s[i:i + m])
        else:
            p = h.word(rng, m, alpha)
        tests.append(h.case(s, p))
    for _ in range(10):
        n, m = rng.randint(200, 3000), rng.randint(1, 20)
        alpha = A[:rng.randint(2, 5)]
        s = h.word(rng, n, alpha)
        i = rng.randint(0, n - m)
        tests.append(h.case(s, shuffled(rng, s[i:i + m])))
    half = N // 2
    tests.append(h.stress(h.case("a" * N, "a" * (half - 1) + "b")))                                   # no anagram at all
    tests.append(h.stress(h.case(h.word(rng, N, "ab"), h.word(rng, half, "ab"))))                      # many matches
    p = h.word(rng, half, A)
    tests.append(h.stress(h.case(h.word(rng, N - half, A) + shuffled(rng, p), p)))                     # one at the end
    tests.append(h.stress(h.case(h.word(rng, N - 1, A), h.word(rng, N, A))))                           # p longer than s
    return tests
