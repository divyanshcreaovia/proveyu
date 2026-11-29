def generate(rng, h):
    def ops(n, alpha, lo, hi, mix=(0.45, 0.15, 0.2)):
        stored, out = [], []  # stored: one entry per copy
        while len(out) < n:
            r = rng.random()
            if not stored or r < mix[0]:
                w = rng.choice(stored) if stored and rng.random() < 0.3 else h.word(rng, rng.randint(lo, hi), alpha)
                stored.append(w)
                out.append("i:" + w)
            elif r < mix[0] + mix[1]:
                k = rng.randrange(len(stored))
                stored[k], stored[-1] = stored[-1], stored[k]
                out.append("d:" + stored.pop())
            else:
                kind = "e" if r < mix[0] + mix[1] + mix[2] else "p"
                if stored and rng.random() < 0.6:
                    w = rng.choice(stored)
                    if kind == "p" or rng.random() < 0.3:
                        w = w[:rng.randint(1, len(w))]
                else:
                    w = h.word(rng, rng.randint(1 if kind == "p" else lo, hi), alpha)
                out.append(kind + ":" + w)
        if all(t[0] in "id" for t in out):
            out.append("p:" + alpha[0])
        return out

    z = "z" * 20
    tests = [h.case(["e:a"]), h.case(["p:a"]), h.case(["i:a", "e:a", "p:a", "d:a", "e:a", "p:a"]),
             h.case(["i:apple", "i:apple", "e:apple", "p:app", "d:apple", "e:apple", "p:app", "p:apple", "p:apples"]),
             h.case(["i:" + z] * 5 + ["e:" + z, "p:z", "p:" + z, "e:" + z[:19], "d:" + z, "p:zz"]),
             h.case(["i:ab", "i:abc", "i:abd", "i:b", "p:a", "p:ab", "p:abc", "e:ab", "p:b", "p:c"]),
             h.case(["i:x", "d:x", "i:x", "e:x", "d:x", "e:x", "p:x"])]
    for _ in range(26):
        n = rng.randint(1, 10)
        tests.append(h.case(ops(n, rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"]), 1, rng.choice([3, 5, 20]))[:n + 1]))
    for _ in range(12):
        tests.append(h.case(ops(rng.randint(100, 1000), rng.choice(["ab", "abcd", "abcdefghijklmnopqrstuvwxyz"]), 1, 20)))
    n = 2 * 10**4
    tests.append(h.stress(h.case(ops(n, "ab", 18, 20))))
    tests.append(h.stress(h.case(ops(n, "abcdefghijklmnopqrstuvwxyz", 19, 20, (0.6, 0.1, 0.1)))))
    tests.append(h.stress(h.case(ops(n, "a", 1, 20, (0.4, 0.2, 0.2)))))
    return tests
