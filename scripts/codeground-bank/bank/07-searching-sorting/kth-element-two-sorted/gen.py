B = 10**9


def generate(rng, h):
    tests = [h.case([1], [2], 1), h.case([1], [2], 2), h.case([2], [1], 1), h.case([5], [5], 2), h.case([-B], [B], 2),
             h.case([B], [-B], 1), h.case([1, 2, 3], [4, 5, 6], 3), h.case([1, 2, 3], [4, 5, 6], 4), h.case([4, 5, 6], [1, 2, 3], 6),
             h.case([2, 3, 6, 7, 9], [1, 4, 8, 10], 5), h.case([7, 7, 7], [7, 7], 4), h.case([1], [2, 3, 4, 5, 6], 6),
             h.case([10], [1, 2, 3, 4, 5], 6), h.case([3], [1, 2, 4, 5], 3), h.case([-B, -B, -B], [B], 4), h.case([0, 0], [0, 1], 4)]
    for _ in range(30):
        na, nb = rng.randint(1, 8), rng.randint(1, 8)
        r = rng.choice([5, 100, B])
        tests.append(h.case(h.sorted_ints(rng, na, -r, r), h.sorted_ints(rng, nb, -r, r), rng.randint(1, na + nb)))
    for _ in range(10):
        na, nb = rng.randint(1, 3000), rng.randint(1, 3000)
        r = rng.choice([50, B])
        tests.append(h.case(h.sorted_ints(rng, na, -r, r), h.sorted_ints(rng, nb, -r, r),
                            rng.choice([1, na, nb, na + nb, rng.randint(1, na + nb)])))
    n = 2 * 10**4
    tests.append(h.stress(h.case(h.sorted_ints(rng, n, -B, B), h.sorted_ints(rng, n, -B, B), n)))
    tests.append(h.stress(h.case(h.sorted_ints(rng, n, -B, 0), h.sorted_ints(rng, n, 1, B), 2 * n)))
    tests.append(h.stress(h.case(h.sorted_ints(rng, 3, -B, B), h.sorted_ints(rng, n, -B, B), n + 1)))
    return tests
