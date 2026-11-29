def generate(rng, h):
    lo, hi = h.INT_MIN, h.INT_MAX
    tests = [h.case([1]), h.case([2]), h.case([0]), h.case([-1]), h.case([hi]), h.case([lo]), h.case([1, 1]),
             h.case([2, 1]), h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]), h.case([2, 3, 4, 5]), h.case([1, 2, 4, 5]),
             h.case([0, -1, -2]), h.case([lo, hi, 2, 1]), h.case([3, 3, 3, 1]), h.case([6, 5, 4, 3, 2, 1]),
             h.case([1, 1000, 2, 999])]
    for _ in range(34):
        n = rng.randint(1, 12)
        a = h.ints(rng, n, -3, n + 2)
        if rng.random() < 0.2:
            a[rng.randrange(n)] = rng.choice([lo, hi])
        tests.append(h.case(a))
    for _ in range(10):
        n = rng.randint(100, 5000)
        a = h.perm(rng, n)
        for _ in range(rng.randint(0, 3)):
            a[rng.randrange(n)] = rng.choice([lo, hi, 0, -5, rng.randint(1, n)])
        tests.append(h.case(a))
    n = 10 ** 5
    tests.append(h.stress(h.case(h.perm(rng, n))))
    a = h.perm(rng, n)
    a[a.index(n - 3)] = -1
    tests.append(h.stress(h.case(a)))
    a = list(range(n, 0, -1))
    a[0] = lo
    tests.append(h.stress(h.case(a)))
    return tests
