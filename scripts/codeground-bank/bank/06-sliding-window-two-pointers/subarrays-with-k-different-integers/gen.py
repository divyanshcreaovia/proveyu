def generate(rng, h):
    N = 6 * 10 ** 4
    tests = [h.case([1], 1), h.case([1, 2], 2), h.case([1, 2], 1), h.case([1, 2, 1, 2, 3], 2), h.case([1, 2, 1, 3, 4], 3),
             h.case([2, 2, 2], 1), h.case([1, 2, 3], 3), h.case([1, 2, 3], 2), h.case([3, 3, 3, 3], 2), h.case([1, 1, 1, 2], 2),
             h.case([4, 3, 2, 1], 4), h.case([5, 5, 1, 5, 5], 2)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, min(n, rng.randint(1, 4))), rng.randint(1, n)))
    for _ in range(10):
        n = rng.randint(100, 400)
        hi = rng.randint(2, min(n, 30))
        tests.append(h.case(h.ints(rng, n, 1, hi), rng.randint(1, hi)))
    tests.append(h.stress(h.case([1] * N, 1)))                                  # the largest answer: N (N + 1) / 2
    tests.append(h.stress(h.case(h.ints(rng, N, 1, N), N // 2)))                # random values, a large k
    tests.append(h.stress(h.case(h.ints(rng, N, 1, 50), 25)))
    tests.append(h.stress(h.case(h.perm(rng, N), N)))                           # only the whole array has N different values
    return tests
