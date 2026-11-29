def generate(rng, h):
    al = "abcdefghijklmnopqrstuvwxyz"

    def vocab(k):
        out = set()
        while len(out) < k:
            out.add(h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", al])))
        return list(out)

    def matching(n, letters):
        p = h.word(rng, n, letters)
        words = dict(zip(sorted(set(p)), vocab(len(set(p)))))
        return p, [words[c] for c in p]

    tests = [h.case("a", ["a"]), h.case("ab", ["x", "x"]), h.case("aa", ["x", "y"]), h.case("ab", ["x", "y"]),
             h.case("aa", ["dog"]), h.case("a", ["dog", "dog"]), h.case("abba", ["dog", "cat", "cat", "dog"]),
             h.case("abba", ["dog", "dog", "dog", "dog"]), h.case("aaaa", ["dog", "cat", "cat", "dog"]),
             h.case("abc", ["b", "c", "a"]), h.case("abc", ["abcdefghij", "abcdefghij", "a"])]
    for _ in range(24):
        p, w = matching(rng.randint(1, 10), rng.choice(["ab", "abc", "abcde"]))
        tests.append(h.case(p, w))
    for _ in range(18):
        p, w = matching(rng.randint(2, 10), rng.choice(["ab", "abc", "abcde"]))
        kind = rng.randrange(4)
        if kind == 0:                      # one word replaced by another word of the list
            w[rng.randrange(len(w))] = rng.choice(w)
        elif kind == 1:                    # one letter replaced
            i = rng.randrange(len(p))
            p = p[:i] + rng.choice("abcde") + p[i + 1:]
        elif kind == 2:                    # lengths differ
            if rng.random() < 0.5:
                w.append(rng.choice(w))
            else:
                p += rng.choice(p)
        else:                              # a fresh word
            w[rng.randrange(len(w))] = "zzz"
        tests.append(h.case(p, w))
    for _ in range(6):
        p, w = matching(rng.randint(50, 300), al[:rng.randint(1, 26)])
        if rng.random() < 0.5:
            i, j = rng.sample(range(len(w)), 2)
            w[i] = w[j]
        tests.append(h.case(p, w))
    p, w = matching(300, al)
    tests.append(h.stress(h.case(p, w)))
    w2 = list(w)
    w2[-1] = next(x for x in w if x != w[-1])
    tests.append(h.stress(h.case(p, w2)))
    tests.append(h.stress(h.case("a" * 300, ["abcdefghij"] * 300)))
    return tests
