def generate(rng, h):
    tests = [h.case([0], 0), h.case([0], 1), h.case([1], 1), h.case([1], -1), h.case([1], 0), h.case([1000], -1000),
             h.case([1, 1, 1, 1, 1], 3), h.case([1, 2, 3], 0), h.case([0, 0, 0], 0), h.case([2, 3], 4),
             h.case([1000] * 20, 0), h.case([1000] * 20, 1000), h.case([1000] * 20, -1000), h.case([0] * 20, 0),
             h.case([1] * 20, 0), h.case([1] * 20, 1), h.case([1] * 20, -20), h.case([999, 1], 1000)]
    for _ in range(30):
        n = rng.randint(1, 10)
        nums = h.ints(rng, n, 0, rng.choice([3, 10, 1000]))
        t = sum(x if rng.random() < 0.5 else -x for x in nums) if rng.random() < 0.6 else rng.randint(-20, 20)
        tests.append(h.case(nums, max(-1000, min(1000, t))))
    for _ in range(10):
        n = rng.randint(11, 20)
        nums = [0 if rng.random() < 0.1 else rng.randint(1, rng.choice([10, 100])) for _ in range(n)]
        t = sum(x if rng.random() < 0.5 else -x for x in nums)
        tests.append(h.case(nums, max(-1000, min(1000, t))))
    # the largest sizes
    tests.append(h.stress(h.case([0] * 4 + [1] * 16, 0)))
    tests.append(h.stress(h.case(h.ints(rng, 20, 1, 1000), 2)))
    tests.append(h.stress(h.case(list(range(1, 21)), 10)))
    return tests
