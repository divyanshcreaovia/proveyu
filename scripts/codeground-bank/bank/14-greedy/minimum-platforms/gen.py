def generate(rng, h):
    tests = [h.case([0], [0]), h.case([2359], [2359]), h.case([0], [2359]), h.case([900, 1000], [1000, 1100]),
             h.case([900, 1001], [1000, 1100]), h.case([900, 940, 950, 1100, 1500, 1800], [910, 1200, 1120, 1130, 1900, 2000]),
             h.case([5, 5, 5], [5, 5, 5]), h.case([0, 100, 200], [2359, 2359, 2359]), h.case([100, 0], [200, 99]),
             h.case([10, 20, 30, 40], [15, 25, 35, 45])]
    for _ in range(45):
        n = rng.randint(1, 10)
        hi = rng.choice([10, 50, 2359])
        a = h.ints(rng, n, 0, hi)
        d = [min(2359, x + rng.randint(0, max(1, hi // 4))) for x in a]
        tests.append(h.case(a, d))
    for _ in range(8):
        n = rng.randint(200, 4000)
        a = h.ints(rng, n, 0, 2359)
        d = [min(2359, x + rng.randint(0, 300)) for x in a]
        tests.append(h.case(a, d))
    N = 5 * 10**4
    a = h.ints(rng, N, 1000, 2359)
    tests.append(h.stress(h.case(a, [min(2359, x + rng.randint(0, 200)) for x in a])))
    tests.append(h.stress(h.case([1200] * N, [1200] * N)))
    a = h.ints(rng, N, 1000, 2000)
    tests.append(h.stress(h.case(a, [x + rng.randint(0, 359) for x in a])))
    return tests
