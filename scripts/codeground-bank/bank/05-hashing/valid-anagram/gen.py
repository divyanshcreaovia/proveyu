def generate(rng, h):
    al = "abcdefghijklmnopqrstuvwxyz"

    def shuffled(s):
        t = list(s)
        rng.shuffle(t)
        return "".join(t)

    def changed(s):
        i = rng.randrange(len(s))
        return s[:i] + rng.choice([c for c in al if c != s[i]]) + s[i + 1:]

    tests = [h.case("a", "b"), h.case("ab", "ba"), h.case("ab", "a"), h.case("a", "aa"), h.case("aab", "abb"),
             h.case(al, al[::-1]), h.case("zzzz", "zzzz"), h.case("abc", "abd"), h.case("aabbcc", "ccbbaa")]
    for _ in range(24):
        s = h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", al]))
        tests.append(h.case(s, shuffled(s)))
    for _ in range(14):
        s = h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", al]))
        t = rng.choice([changed(s), shuffled(changed(s)), s + rng.choice(al), shuffled(s)[1:] or "q"])
        tests.append(h.case(s, shuffled(t)))
    for _ in range(10):
        s = h.word(rng, rng.randint(100, 5000), al[:rng.randint(1, 26)])
        t = shuffled(s) if rng.random() < 0.5 else shuffled(changed(s))
        tests.append(h.case(s, t))
    n = 50000
    s = h.word(rng, n, al)
    tests.append(h.stress(h.case(s, shuffled(s))))
    tests.append(h.stress(h.case(s, shuffled(s)[:-1] + ("a" if s[-1] != "a" else "b"))))
    tests.append(h.stress(h.case("a" * n, "a" * (n - 1))))
    return tests
