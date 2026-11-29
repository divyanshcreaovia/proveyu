def subseq(rng, t, k):
    idx = sorted(rng.sample(range(len(t)), k))
    return "".join(t[i] for i in idx)


def generate(rng, h):
    pairs = [("", ""), ("a", ""), ("", "a"), ("a", "a"), ("a", "b"), ("abc", "ahbgdc"), ("axc", "ahbgdc"), ("ab", "ba"),
             ("aa", "a"), ("aaa", "aaaa"), ("abc", "abc"), ("abcd", "abc"), ("ace", "abcde"), ("aec", "abcde"), ("z", "abcdefghiz")]
    tests = [h.case(a, b) for a, b in pairs]
    for i in range(36):
        t = h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc"]))
        if i % 2 == 0:
            s = subseq(rng, t, rng.randint(1, len(t)))
        else:
            s = h.word(rng, rng.randint(1, 5), "abc")
        tests.append(h.case(s, t))
    for i in range(8):
        t = h.word(rng, rng.randint(200, 3000), "abc")
        s = subseq(rng, t, 100) if i % 2 == 0 else h.word(rng, rng.randint(50, 100), "abc")
        tests.append(h.case(s, t))
    n = 10 ** 4
    tests.append(h.stress(h.case("a" * 99 + "b", "a" * (n - 1) + "b")))
    tests.append(h.stress(h.case("b" * 100, "a" * (n - 99) + "b" * 99)))
    tests.append(h.stress(h.case("ab" * 50, "a" * (n // 2) + "b" * (n // 2))))
    return tests
