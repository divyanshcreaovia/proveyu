def generate(rng, h):
    B = 10**9
    tests = [h.case([5], 5), h.case([5], 6), h.case([7, 7, 7, 7], 7), h.case([1, 2, 3, 4], 1), h.case([1, 2, 3, 4], 4),
             h.case([-B, B], B), h.case([-B, B], -B), h.case([B, B, -B], 0), h.case([3, 1, 3, 1], 1),
             h.case([-3, -2, -1], -2), h.case([0], 0), h.case([2, 2], 3)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, -5, 5), rng.randint(-6, 6)))
    for _ in range(10):
        n = rng.randint(50, 3000)
        nums = h.ints(rng, n, -B, B)
        x = rng.choice(nums) if rng.random() < 0.7 else rng.randint(-B, B)
        tests.append(h.case(nums, x))
    n = 5 * 10**4
    nums = h.ints(rng, n, -B, B)
    tests.append(h.stress(h.case([v if v != 123456789 else 0 for v in nums], 123456789)))  # not there: scan everything
    nums = h.ints(rng, n, -B, B - 1)
    nums[-1] = B
    tests.append(h.stress(h.case(nums, B)))                                                  # only at the last index
    tests.append(h.stress(h.case([B] * n, B)))
    return tests
