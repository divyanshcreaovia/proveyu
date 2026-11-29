def generate(rng, h):
    al = "abcdefghijklmnopqrstuvwxyz"

    def shuffled(s):
        t = list(s)
        rng.shuffle(t)
        return "".join(t)

    tests = [h.case("a", "a"), h.case("a", "b"), h.case("aa", "a"), h.case("a", "aa"), h.case("abc", "cba"), h.case(al, al[::-1]),
             h.case("zz", "zaz"), h.case("zzz", "zaz")]
    for _ in range(24):
        m = h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", al]))
        k = rng.randint(1, len(m))
        tests.append(h.case(shuffled(m)[:k], m))
    for _ in range(14):
        tests.append(h.case(h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", al])),
                            h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", al]))))
    for _ in range(10):
        m = h.word(rng, rng.randint(100, 5000), al[:rng.randint(1, 26)])
        note = shuffled(m)[:rng.randint(1, len(m))]
        if rng.random() < 0.5:
            note += rng.choice(al)
        tests.append(h.case(note, m))
    n = 100000
    m = h.word(rng, n, al)
    tests.append(h.stress(h.case(shuffled(m), m)))
    t = shuffled(m)
    tests.append(h.stress(h.case(t[:-1] + ("a" if t[-1] != "a" else "b"), m)))   # one letter too many, found at the end
    tests.append(h.stress(h.case("b" * n, "a" * n)))
    return tests
