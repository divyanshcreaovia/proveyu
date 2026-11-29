def generate(rng, h):
    tests = ["1", "2", "0", "9", "10", "13", "24680", "13579", "000", "001", "0010", "100", "2221", "35420", "80000000", "70",
             "0000007000"]
    tests = [h.case(s) for s in tests]
    seen = set(tests)
    while len(tests) < 52:
        alpha = rng.choice(["0123456789", "02468", "0246813", "01"])
        t = h.case(h.word(rng, rng.randint(1, 10), alpha))
        if t not in seen:
            seen.add(t)
            tests.append(t)
    for _ in range(8):
        tests.append(h.case(h.word(rng, rng.randint(100, 3000), rng.choice(["0123456789", "024681"]))))
    n = 10 ** 5
    tests.append(h.stress(h.case(h.word(rng, n - 1, "0123456789") + "7")))
    tests.append(h.stress(h.case(h.word(rng, n, "02468"))))
    tests.append(h.stress(h.case("3" + "0" * (n - 1))))
    tests.append(h.stress(h.case("0" * (n // 2) + h.word(rng, n // 2 - 1, "0123456789") + "5")))
    return tests
