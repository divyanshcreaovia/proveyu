def generate(rng, h):
    tests = [h.case([1]), h.case([1, 1]), h.case([1, 2]), h.case([2, 1]), h.case([5, 5, 5]), h.case([2, 3, 1]),
             h.case([1, 1, 2, 2]), h.case([2, 2, 1, 1]), h.case([100, 0]), h.case([0, 100]), h.case([1, 5, 5, 4, 2]),
             h.case([0, 0, 100, 100, 100]), h.case([3, 1, 1]), h.case([4, 3, 2, 1, 5]), h.case([1, 2, 3, 4, 5, 6, 7, 8])]
    for _ in range(36):
        n = rng.randint(1, 9)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([2, 4, 9, 100]))))
    for _ in range(8):
        n = rng.randint(50, 2000)
        tests.append(h.case(h.ints(rng, n, 0, 100)))
    for _ in range(4):
        n = rng.randint(50, 2000)
        a = sorted(h.ints(rng, n, 0, 100), reverse=True)
        if rng.random() < 0.5:
            a = [rng.randint(0, 100)] + a[1:]
        tests.append(h.case(a))
    n = 10 ** 4
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, 0, 100), reverse=True))))
    tests.append(h.stress(h.case([0] + sorted(h.ints(rng, n - 1, 0, 100), reverse=True))))
    tests.append(h.stress(h.case([7] * n)))
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 100))))
    return tests
