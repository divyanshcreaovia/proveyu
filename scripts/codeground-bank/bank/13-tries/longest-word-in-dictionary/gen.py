def generate(rng, h):
    def words(n, alpha, maxlen, keep):
        out = []
        while len(out) < n:
            w = h.word(rng, rng.randint(1, maxlen), alpha)
            for i in range(1, len(w) + 1):  # each prefix kept with probability keep: long chains appear
                if len(out) < n and (i == len(w) or rng.random() < keep):
                    out.append(w[:i])
        rng.shuffle(out)
        return out

    A = "abcdefghijklmnopqrstuvwxyz"
    chain = [A[:i] for i in range(1, 27)] + ["abcdefghijklmnopqrstuvwxyzabcd"[:i] for i in range(27, 31)]
    tests = [h.case(["a"]), h.case(["ab"]), h.case(["b", "a"]), h.case(["a", "ab", "abc", "abd"]),
             h.case(["w", "wo", "wor", "worl", "world"]), h.case(["a", "banana", "app", "appl", "ap", "apply", "apple"]),
             h.case(chain), h.case(chain[:-1] + ["z" * 30]), h.case(["z", "zz", "y", "yy", "x", "xx"]), h.case(["a", "a", "aa", "aa"]),
             h.case(["ba", "b", "abc", "ab"])]
    for _ in range(26):
        tests.append(h.case(words(rng.randint(1, 10), rng.choice(["ab", "abc", A]), rng.choice([3, 6]), rng.choice([0.5, 0.9]))))
    for _ in range(12):
        tests.append(h.case(words(rng.randint(50, 1000), rng.choice(["ab", "abcd", A]), rng.choice([10, 30]), rng.choice([0.7, 0.95]))))
    tests.append(h.stress(h.case(words(1000, A, 30, 0.97))))
    tests.append(h.stress(h.case(words(1000, "ab", 30, 0.9))))
    tests.append(h.stress(h.case(["".join(rng.choice("ab") for _ in range(30)) for _ in range(1000)])))
    return tests
