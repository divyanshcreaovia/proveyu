def generate(rng, h):
    B = 10**9
    tests = [h.case([], 5), h.case([3], 2), h.case([3], 4), h.case([1, 1, 2, 2, 3, 3], 1), h.case([1, 1, 2, 2, 3, 3], 3),
             h.case([1, 2, 2, 2, 3], 2), h.case([-B, -B, B, B], B), h.case([-B, -B, B, B], -B), h.case([-B, B], 0),
             h.case([1, 3, 5, 7], 4), h.case([1, 3, 5, 7], 8), h.case([1, 3, 5, 7], 0), h.case([4, 4, 4, 4, 4, 4, 4], 4)]
    for _ in range(30):
        n = rng.randint(0, 10)
        tests.append(h.case(h.sorted_ints(rng, n, -3, 3), rng.randint(-4, 4)))
    for _ in range(8):
        n = rng.randint(100, 3000)
        nums = h.sorted_ints(rng, n, -50, 50) if rng.random() < 0.5 else h.sorted_ints(rng, n, -B, B)
        x = rng.choice(nums) if rng.random() < 0.7 else rng.randint(-B, B)
        tests.append(h.case(nums, x))
    n = 5 * 10**4
    tests.append(h.stress(h.case([B] * n, B)))                                # the whole array
    nums = h.sorted_ints(rng, n - 20000, -B, B)
    nums = sorted([v for v in nums if v != 7] + [7] * 20000)
    tests.append(h.stress(h.case(nums, 7)))                                       # a long run in the middle
    nums = h.sorted_ints(rng, n, -B, B)
    tests.append(h.stress(h.case(nums, nums[-1] + 1 if nums[-1] < B else B - 1)))
    return tests
