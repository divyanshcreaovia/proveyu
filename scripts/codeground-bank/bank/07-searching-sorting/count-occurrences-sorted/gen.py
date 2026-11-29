def generate(rng, h):
    B = 10**9
    tests = [h.case([5], 5), h.case([5], 4), h.case([2, 2, 2, 2, 2], 2), h.case([2, 2, 2, 2, 2], 3),
             h.case([1, 1, 2, 3, 3, 3], 1), h.case([1, 1, 2, 3, 3, 3], 3), h.case([-B, -B, B], -B), h.case([-B, B, B], B),
             h.case([1, 3, 5], 4), h.case([1, 3, 5], 6), h.case([1, 3, 5], 0)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.sorted_ints(rng, n, -3, 3), rng.randint(-4, 4)))
    for _ in range(8):
        n = rng.randint(100, 3000)
        nums = h.sorted_ints(rng, n, -40, 40) if rng.random() < 0.5 else h.sorted_ints(rng, n, -B, B)
        x = rng.choice(nums) if rng.random() < 0.7 else rng.randint(-B, B)
        tests.append(h.case(nums, x))
    n = 5 * 10**4
    tests.append(h.stress(h.case([B] * n, B)))
    nums = sorted([v for v in h.ints(rng, n - 30000, -B, B) if v != -5] + [-5] * 30000)
    tests.append(h.stress(h.case(nums, -5)))
    nums = h.sorted_ints(rng, n, -B, B)
    tests.append(h.stress(h.case(nums, nums[n // 2])))
    return tests
