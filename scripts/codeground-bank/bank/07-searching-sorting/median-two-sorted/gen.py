V = 10**6


def generate(rng, h):
    tests = [h.case([], [-V]), h.case([V], []), h.case([1, 2], []), h.case([], [1, 2, 3, 4]), h.case([-1], [0]),
             h.case([-V, -V], [V, V]), h.case([1, 2, 3], [4, 5, 6]), h.case([4, 5, 6], [1, 2, 3]), h.case([1, 3, 5], [2, 4, 6]),
             h.case([5, 5, 5], [5, 5]), h.case([1], [2, 3, 4, 5, 6]), h.case([6], [1, 2, 3, 4, 5]), h.case([3], [1, 2, 4, 5]),
             h.case([-3, -1], [-2]), h.case([V - 1, V], [V]), h.case([-V], [-V + 1]), h.case([0, 0], [0, 1])]
    for _ in range(30):
        na, nb = rng.randint(0, 8), rng.randint(0, 8)
        if na + nb == 0:
            na = 1
        r = rng.choice([5, 100, V])
        tests.append(h.case(h.sorted_ints(rng, na, -r, r), h.sorted_ints(rng, nb, -r, r)))
    for _ in range(10):
        na, nb = rng.randint(0, 3000), rng.randint(1, 3000)
        r = rng.choice([50, V])
        tests.append(h.case(h.sorted_ints(rng, na, -r, r), h.sorted_ints(rng, nb, -r, r)))
    n = 3 * 10**4
    tests.append(h.stress(h.case(h.sorted_ints(rng, n, -V, V), h.sorted_ints(rng, n, -V, V))))
    tests.append(h.stress(h.case(h.sorted_ints(rng, n, -V, -1), h.sorted_ints(rng, n - 1, 0, V))))
    tests.append(h.stress(h.case([], h.sorted_ints(rng, n, -V, V))))
    tests.append(h.stress(h.case(h.sorted_ints(rng, 5, -V, V), h.sorted_ints(rng, n, -V, V))))
    return tests
