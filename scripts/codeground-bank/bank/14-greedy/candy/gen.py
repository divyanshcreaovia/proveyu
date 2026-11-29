def generate(rng, h):
    R = 2 * 10**4
    tests = [h.case([0]), h.case([R]), h.case([1, 0, 2]), h.case([1, 2, 2]), h.case([1, 3, 2, 2, 1]), h.case([1, 2, 87, 87, 87, 2, 1]),
             h.case([5, 5, 5, 5]), h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]), h.case([1, 2, 3, 2, 1]), h.case([3, 2, 1, 2, 3]),
             h.case([0, R]), h.case([R, 0])]
    for _ in range(45):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([2, 5, 20, R]))))
    for _ in range(8):
        n = rng.randint(100, 2000)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([3, 100, R]))))
    N = 10**5
    down = list(range(R, -1, -1))
    tests.append(h.stress(h.case(down + h.ints(rng, N - len(down), 0, 9))))
    mountain = list(range(0, R)) + list(range(R, -1, -1))
    tests.append(h.stress(h.case(h.ints(rng, N - len(mountain), 0, 9) + mountain)))
    tests.append(h.stress(h.case(h.ints(rng, N, 0, 9))))
    return tests
