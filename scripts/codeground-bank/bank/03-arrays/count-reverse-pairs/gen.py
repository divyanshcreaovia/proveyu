def generate(rng, h):
    lo, hi = h.INT_MIN, h.INT_MAX
    tests = [h.case([1]), h.case([hi, lo]), h.case([lo, hi]), h.case([hi, hi // 2]), h.case([hi, hi // 2 + 1]),
             h.case([-1, -1]), h.case([0, 0]), h.case([1, 0]), h.case([-3, -2]), h.case([-4, -2]), h.case([5, 2, 1]),
             h.case([lo, lo, lo]), h.case([hi, hi, hi]), h.case([3, 1, 3, 1]), h.case([lo // 2, lo])]
    for _ in range(35):
        n = rng.randint(1, 12)
        tests.append(h.case(h.ints(rng, n, *rng.choice([(-5, 5), (-50, 50), (lo, hi)]))))
    for _ in range(10):
        n = rng.randint(100, 1000)
        tests.append(h.case(h.ints(rng, n, lo, hi) if rng.random() < 0.5 else h.ints(rng, n, -100, 100)))
    n = 10 ** 5
    tests.append(h.stress(h.case(h.ints(rng, n, -999, 999))))
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, -999, 999), reverse=True))))
    tests.append(h.stress(h.case(h.ints(rng, n // 2, lo, hi))))
    return tests
