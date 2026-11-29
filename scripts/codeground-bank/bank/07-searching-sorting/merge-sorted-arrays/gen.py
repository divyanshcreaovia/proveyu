def generate(rng, h):
    B = 10**9
    tests = [h.case([1], []), h.case([], [1]), h.case([1], [2]), h.case([2], [1]), h.case([5, 5, 5], [5, 5]),
             h.case([1, 2, 3], [4, 5, 6]), h.case([-B, B], [-B, B]), h.case([1, 3, 5, 7], [2, 4, 6, 8]),
             h.case([], [-3, -2, -1]), h.case([0, 0, 1], []), h.case([-B], [B])]
    for _ in range(30):
        tests.append(h.case(h.sorted_ints(rng, rng.randint(0, 8), -10, 10), h.sorted_ints(rng, rng.randint(1, 8), -10, 10)))
    for _ in range(8):
        tests.append(h.case(h.sorted_ints(rng, rng.randint(0, 1500), -B, B), h.sorted_ints(rng, rng.randint(0, 1500), -B, B)))
    n = 2 * 10**4
    tests.append(h.stress(h.case(h.sorted_ints(rng, n, -B, B), h.sorted_ints(rng, n, -B, B))))
    tests.append(h.stress(h.case(h.sorted_ints(rng, n, -100, 100), h.sorted_ints(rng, n, -100, 100))))
    tests.append(h.stress(h.case([], h.sorted_ints(rng, n, -B, B))))
    return tests
