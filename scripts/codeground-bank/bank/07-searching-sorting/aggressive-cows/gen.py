B = 10**9


def generate(rng, h):
    tests = [h.case([0, B], 2), h.case([B, 0], 2), h.case([5, 6], 2), h.case([0, 1, 2, 3, 4], 5), h.case([0, 1, 2, 3, 4], 2),
             h.case([4, 3, 2, 1, 0], 3), h.case([0, 1, 100, 101, 200], 3), h.case([0, 1, 100, 101, 200], 4),
             h.case([1, 2, 3, 100], 2), h.case([1, 2, 3, 100], 3), h.case([0, 500000000, 999999999, 1000000000], 3),
             h.case([10, 20, 30, 40, 50, 60], 6), h.case([7, 1, 13, 4, 10], 5), h.case([0, 3, 6, 10, 12, 15], 4)]
    for _ in range(30):
        n = rng.randint(2, 10)
        r = rng.choice([20, 1000, B])
        tests.append(h.case(h.distinct(rng, n, 0, r), rng.randint(2, n)))
    for _ in range(10):
        n = rng.randint(11, 60)
        r = rng.choice([200, 10**6, B])
        tests.append(h.case(h.distinct(rng, n, 0, r), rng.choice([2, 3, rng.randint(2, n), n])))
    n = 5 * 10**4
    # k = 2: the answer is close to 10^9, so trying every distance one by one is far too slow
    tests.append(h.stress(h.case(h.distinct(rng, n, 0, B), 2)))
    tests.append(h.stress(h.case(h.distinct(rng, n, 0, B), 1000)))
    tests.append(h.stress(h.case(h.distinct(rng, n, 0, B), n)))
    tests.append(h.stress(h.case(sorted(h.distinct(rng, n, B - 10**6, B), reverse=True), 37)))
    return tests
