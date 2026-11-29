def generate(rng, h):
    tests = [h.case([0], 0), h.case([0], 1), h.case([5], 0), h.case([5], 5), h.case([5], 1000), h.case([0, 0], 0),
             h.case([1, 2, 3], 3), h.case([1, 1, 1, 1], 2), h.case([2, 3, 5, 6, 8, 10], 10), h.case([1, 2, 3, 4, 5], 15),
             h.case([0, 0, 1], 1), h.case([100] * 10, 1000), h.case([100] * 10, 500), h.case([0] * 20, 0),
             h.case([0] * 20, 1), h.case([100] * 20, 1000), h.case([1] * 20, 10)]
    for _ in range(30):
        n = rng.randint(1, 10)
        nums = h.ints(rng, n, 0, rng.choice([3, 10, 100]))
        t = rng.randint(0, sum(nums) + 3) if rng.random() < 0.5 else sum(rng.sample(nums, rng.randint(0, n)))
        tests.append(h.case(nums, t))
    for _ in range(10):
        n = rng.randint(11, 20)
        nums = [0 if rng.random() < 0.15 else rng.randint(1, rng.choice([10, 100])) for _ in range(n)]
        tests.append(h.case(nums, min(1000, sum(rng.sample(nums, n // 2)))))
    # the largest sizes
    tests.append(h.stress(h.case([0] * 5 + [1] * 15, 7)))
    tests.append(h.stress(h.case(h.ints(rng, 20, 1, 100), 500)))
    tests.append(h.stress(h.case(list(range(1, 21)), 105)))
    return tests
