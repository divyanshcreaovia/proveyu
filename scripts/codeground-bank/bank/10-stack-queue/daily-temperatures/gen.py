def generate(rng, h):
    tests = [h.case([30]), h.case([100]), h.case([30, 100]), h.case([100, 30]), h.case([50, 50, 50]),
             h.case([73, 74, 75, 71, 69, 72, 76, 73]), h.case([30, 40, 50, 60]), h.case([90, 80, 70, 60]),
             h.case([30] * 5 + [100]), h.case([100] + [30] * 5), h.case([60, 50, 60, 50, 70])]
    for _ in range(30):
        n = rng.randint(1, 10)
        lo = rng.choice([30, 60, 95])
        tests.append(h.case(h.ints(rng, n, lo, min(100, lo + rng.choice([2, 10, 70])))))
    for _ in range(8):
        n = rng.randint(50, 2000)
        tests.append(h.case(h.ints(rng, n, 30, 100)))
    tests.append(h.case(sorted(h.ints(rng, 2000, 30, 100))))
    tests.append(h.case(sorted(h.ints(rng, 2000, 30, 100), reverse=True)))
    n = 10**5
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, 30, 99), reverse=True))))   # non-increasing: a naive scan never stops
    tests.append(h.stress(h.case(h.ints(rng, n, 30, 99))))
    tests.append(h.stress(h.case([99 - i * 60 // n if i % 2 == 0 else 30 for i in range(n - 1)] + [100])))
    return tests
