def generate(rng, h):
    N = 6 * 10 ** 4
    tests = [h.case([0], 0), h.case([1], 0), h.case([0], 1), h.case([1, 0, 1, 0, 1], 2), h.case([0, 0, 0, 0, 0], 0),
             h.case([0, 0, 0, 0, 0], 1), h.case([1, 1, 1, 1], 4), h.case([1, 1, 1, 1], 2), h.case([1, 1, 1, 1], 0),
             h.case([0, 1, 0], 1), h.case([1, 0, 0, 0, 1], 2), h.case([0, 0, 1, 0, 0], 1)]
    for _ in range(30):
        n = rng.randint(1, 10)
        nums = h.ints(rng, n, 0, 1)
        tests.append(h.case(nums, rng.randint(0, min(n, sum(nums) + 1))))
    for _ in range(10):
        n = rng.randint(100, 400)
        p = rng.random()
        nums = [1 if rng.random() < p else 0 for _ in range(n)]
        tests.append(h.case(nums, rng.randint(0, min(n, sum(nums)))))
    tests.append(h.stress(h.case([0] * N, 0)))                       # the largest answer: N (N + 1) / 2
    tests.append(h.stress(h.case([1] * N, N // 2)))
    tests.append(h.stress(h.case([1 if rng.random() < 0.01 else 0 for _ in range(N)], 3)))
    tests.append(h.stress(h.case(h.ints(rng, N, 0, 1), N // 3)))
    return tests
