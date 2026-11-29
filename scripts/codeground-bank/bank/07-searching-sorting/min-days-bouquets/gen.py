BIG = 10**9


def generate(rng, h):
    tests = [h.case([1], 1, 1), h.case([BIG], 1, 1), h.case([1, 10, 3, 10, 2], 3, 1), h.case([1, 10, 3, 10, 2], 3, 2),
             h.case([7, 7, 7, 7, 12, 7, 7], 2, 3), h.case([1000000000, 1000000000], 1, 1), h.case([1, 10, 2, 9, 3, 8, 4, 7, 5, 6], 4, 2),
             h.case([5, 5, 5], 1, 3), h.case([5, 5, 5], 3, 1), h.case([5, 5, 5], 2, 2), h.case([3, 1, 3], 1, 2),
             h.case([9, 1, 1, 9, 1, 1], 2, 2), h.case([9, 1, 1, 9, 1, 1], 2, 3), h.case([2, 1], 2, 2)]
    for _ in range(30):
        n = rng.randint(1, 10)
        k = rng.randint(1, n)
        m = rng.randint(1, max(1, n // k + (1 if rng.random() < 0.2 else 0)))
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([10, 100, BIG])), m, k))
    for _ in range(10):
        n = rng.randint(20, 200)
        k = rng.randint(1, 20)
        m = rng.randint(1, max(1, n // k))
        tests.append(h.case(h.ints(rng, n, 1, BIG), m, k))
    n = 5 * 10**4
    # the answer is the largest day: a naive scan over candidate days checks all of them
    tests.append(h.stress(h.case(h.ints(rng, n, 10**8, BIG), 1, n)))
    tests.append(h.stress(h.case(h.distinct(rng, n, 10**8, BIG), n // 2, 2)))
    tests.append(h.stress(h.case(h.ints(rng, n, 10**8, BIG), 250, 200)))
    tests.append(h.stress(h.case(h.ints(rng, n, 10**8, BIG), n, n)))
    return tests
