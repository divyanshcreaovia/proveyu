def generate(rng, h):
    def ops(n, alpha, lo, hi, p_add=0.5, p_dot=0.25):
        words, out = [], []
        while len(out) < n:
            if not words or rng.random() < p_add:
                w = h.word(rng, rng.randint(lo, hi), alpha)
                words.append(w)
                out.append("a:" + w)
                continue
            if rng.random() < 0.5:
                w = list(rng.choice(words))  # a stored word, maybe with one letter changed
                if rng.random() < 0.4:
                    w[rng.randrange(len(w))] = rng.choice(alpha)
            else:
                w = list(h.word(rng, rng.randint(lo, hi), alpha))
            w = "".join("." if rng.random() < p_dot else c for c in w)
            out.append("s:" + w)
        if all(t[0] == "a" for t in out):
            out[-1] = "s:" + out[-1][2:]
        return out

    z = "z" * 25
    tests = [h.case(["s:a"]), h.case(["s:."]), h.case(["a:a", "s:a", "s:.", "s:..", "s:b"]),
             h.case(["a:bad", "a:dad", "a:mad", "s:pad", "s:bad", "s:.ad", "s:b..", "s:b.", "s:...."]),
             h.case(["a:" + z, "s:" + "." * 25, "s:" + "." * 24, "s:" + z[:24] + ".", "s:." + z[:24], "s:" + z[:24] + "y"]),
             h.case(["a:ab", "a:ba", "s:a.", "s:.a", "s:..", "s:.b", "s:b."]), h.case(["a:abc", "s:a.c", "s:a.d", "s:abc.", "s:ab"]),
             h.case(["a:x", "a:x", "s:x", "s:y", "s:."])]
    for _ in range(26):
        tests.append(h.case(ops(rng.randint(1, 10), rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"]), 1, rng.choice([3, 6, 25]))))
    for _ in range(12):
        tests.append(h.case(ops(rng.randint(100, 1000), rng.choice(["ab", "abcd", "abcdefghijklmnopqrstuvwxyz"]), 1, rng.choice([8, 25]))))
    n = 10**4
    tests.append(h.stress(h.case(ops(n, "ab", 10, 14, 0.5, 0.2))))
    tests.append(h.stress(h.case(ops(n, "abcdefghijklmnopqrstuvwxyz", 20, 25, 0.5, 0.3))))
    tests.append(h.stress(h.case(ops(n, "abc", 1, 25, 0.5, 0.15))))
    return tests
