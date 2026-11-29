def generate(rng, h):
    M = 10**6
    tests = [h.case([1], 1), h.case([M], 1), h.case([M], M), h.case([1, 2, 5, 9], 6), h.case([44, 22, 33, 11, 1], 5),
             h.case([21212, 10101, 12121], 1000000), h.case([2, 3, 5, 7, 11], 11), h.case([1, 1, 1, 1], 4),
             h.case([5, 5, 5, 5], 4), h.case([5, 5, 5, 5], 8), h.case([5, 5, 5, 5], 7), h.case([1, 1, 1, M], 4),
             h.case([M, M, M], 3), h.case([M, M, M], 6)]
    for _ in range(30):
        n = rng.randint(1, 10)
        nums = h.ints(rng, n, 1, rng.choice([10, 100, 1000]))
        tests.append(h.case(nums, rng.randint(n, min(M, max(n, sum(nums) + rng.randint(-5, 5))))))
    for _ in range(10):
        n = rng.randint(20, 300)
        nums = h.ints(rng, n, 1, 3000)
        tests.append(h.case(nums, rng.choice([n, n + 1, rng.randint(n, 3 * n), rng.randint(n, M)])))
    for _ in range(5):
        n = rng.randint(100, 2000)
        tests.append(h.case(h.ints(rng, n, 1, M), rng.randint(20 * n, M)))
    n = 5 * 10**4
    # the answer is about 10^6: counting d up from 1 is too slow, even when it stops a sum early
    tests.append(h.stress(h.case([1] * (n - 1) + [M], n)))
    tests.append(h.stress(h.case(h.ints(rng, n, 1, M), n)))
    tests.append(h.stress(h.case(h.ints(rng, n, 9 * 10**5, M), n + 3)))
    tests.append(h.stress(h.case(h.ints(rng, n, 1, M), M)))
    return tests
