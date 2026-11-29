def generate(rng, h):
    al = "abcdefghijklmnopqrstuvwxyz"

    def shuffled(s):
        t = list(s)
        rng.shuffle(t)
        return "".join(t)

    tests = [h.case(["a", "b"]), h.case(["ab", "ba"]), h.case(["abc"]), h.case(["a", "a", "a"]), h.case(["ab", "abb", "bab", "ba"]),
             h.case(["z" * 20, "z" * 19, "z" * 20]), h.case([al[:20], al[:20][::-1], al[1:21]]), h.case(["b", "a", "ab", "ba", "aa"])]
    for _ in range(36):
        n = rng.randint(1, 10)
        alpha = rng.choice(["ab", "abc", "abcd", al])
        tests.append(h.case([h.word(rng, rng.randint(1, 3), alpha) for _ in range(n)]))
    for _ in range(10):
        n = rng.randint(100, 500)
        bases = [h.word(rng, rng.randint(1, 20), al[:rng.randint(2, 26)]) for _ in range(rng.randint(1, n))]
        tests.append(h.case([shuffled(rng.choice(bases)) for _ in range(n)]))
    n = 10000
    tests.append(h.stress(h.case([shuffled(al[:20]) for _ in range(n)])))                  # one group of 10^4 words
    tests.append(h.stress(h.case([h.word(rng, 20, al) for _ in range(n)])))                # (almost) all alone
    bases = [h.word(rng, rng.randint(1, 20), al) for _ in range(800)]
    tests.append(h.stress(h.case([shuffled(rng.choice(bases)) for _ in range(n)])))
    return tests
