def generate(rng, h):
    def ops(n, alpha, lo, hi, p_insert=0.5):
        words, out = [], []
        while len(out) < n:
            if not words or rng.random() < p_insert:
                w = h.word(rng, rng.randint(lo, hi), alpha)
                words.append(w)
                out.append("i:" + w)
                continue
            r = rng.random()
            if r < 0.3:  # a stored word or one of its prefixes
                w = rng.choice(words)
                w = w[:rng.randint(1, len(w))]
            elif r < 0.45:  # a stored word extended by one letter
                w = rng.choice(words)[:hi - 1] + rng.choice(alpha)
            else:
                w = h.word(rng, rng.randint(lo, hi), alpha)
            out.append(rng.choice("sp") + ":" + w)
        if all(t[0] == "i" for t in out):
            out[-1] = "s:" + out[-1][2:]
        return out

    z = "z" * 20
    tests = [h.case(["s:a"]), h.case(["p:a"]), h.case(["i:a", "s:a", "p:a"]), h.case(["i:apple", "s:apple", "s:app", "p:app", "i:app", "s:app"]),
             h.case(["i:" + z, "s:" + z, "p:" + z, "s:" + z[:19], "p:z", "p:" + z[:19]]),
             h.case(["i:abc", "i:abc", "s:abc", "p:abcd", "s:ab", "p:ab"]), h.case(["i:b", "p:a", "s:a", "p:b", "s:bb"]),
             h.case(["i:abcdefghijklmnopqrst", "p:abcdefghijklmnopqrs", "s:abcdefghijklmnopqrs", "p:b"])]
    for _ in range(26):
        tests.append(h.case(ops(rng.randint(1, 10), rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"]), 1, rng.choice([3, 5, 20]))))
    for _ in range(12):
        tests.append(h.case(ops(rng.randint(100, 1000), rng.choice(["ab", "abcd", "abcdefghijklmnopqrstuvwxyz"]), 1, 20)))
    tests.append(h.stress(h.case(ops(2 * 10**4, "ab", 18, 20))))
    tests.append(h.stress(h.case(ops(2 * 10**4, "abcdefghijklmnopqrstuvwxyz", 20, 20))))
    tests.append(h.stress(h.case(ops(2 * 10**4, "abc", 1, 20, 0.2))))
    return tests
