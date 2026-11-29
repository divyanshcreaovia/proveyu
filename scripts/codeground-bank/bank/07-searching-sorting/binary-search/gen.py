def generate(rng, h):
    B = 10**9
    tests = [h.case([5], 4), h.case([5], 6), h.case([-B, B], -B), h.case([-B, B], B), h.case([-B, B], 0),
             h.case([1, 2, 3, 4, 5, 6, 7, 8], 1), h.case([1, 2, 3, 4, 5, 6, 7, 8], 8), h.case([1, 2, 3, 4, 5, 6, 7, 8], 9),
             h.case([-9, -5, -2], -5), h.case([-B], -B), h.case([B - 1, B], B), h.case([0, 2, 4, 6, 8], 5)]
    for _ in range(30):
        n = rng.randint(1, 10)
        nums = h.sorted_ints(rng, n, -20, 20, unique=True)
        x = rng.choice(nums) if rng.random() < 0.6 else rng.randint(-22, 22)
        tests.append(h.case(nums, x))
    for _ in range(8):
        n = rng.randint(100, 3000)
        nums = h.sorted_ints(rng, n, -B, B, unique=True)
        x = rng.choice(nums) if rng.random() < 0.6 else rng.randint(-B, B)
        tests.append(h.case(nums, x))
    n = 5 * 10**4
    nums = h.sorted_ints(rng, n, -B, B, unique=True)
    tests.append(h.stress(h.case(nums, nums[-1])))
    nums = h.sorted_ints(rng, n, -B, B, unique=True)
    tests.append(h.stress(h.case(nums, nums[0])))
    nums = [2 * i - B for i in range(n)]
    tests.append(h.stress(h.case(nums, nums[n // 3] + 1)))   # between two values: not there
    return tests
