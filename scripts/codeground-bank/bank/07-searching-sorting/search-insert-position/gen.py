def generate(rng, h):
    M = 10**5
    tests = [h.case([5], 5), h.case([5], 4), h.case([5], 6), h.case([1, 3, 5, 6], 5), h.case([1, 3, 5, 6], 2),
             h.case([1, 3, 5, 6], 7), h.case([1, 3, 5, 6], 0), h.case([-M, M], -M), h.case([-M, M], M), h.case([-M, M], 0),
             h.case([-M + 1], -M), h.case([M - 1], M)]
    for _ in range(30):
        n = rng.randint(1, 10)
        nums = h.sorted_ints(rng, n, -20, 20, unique=True)
        x = rng.choice(nums) if rng.random() < 0.4 else rng.randint(-22, 22)
        tests.append(h.case(nums, x))
    for _ in range(8):
        n = rng.randint(100, 10**4)
        nums = h.sorted_ints(rng, n, -M, M, unique=True)
        x = rng.choice(nums) if rng.random() < 0.4 else rng.randint(-M, M)
        tests.append(h.case(nums, x))
    n = 10**4
    nums = h.sorted_ints(rng, n, -M, M - 1, unique=True)
    tests.append(h.stress(h.case(nums, M)))                     # after the end
    nums = h.sorted_ints(rng, n, -M + 1, M, unique=True)
    tests.append(h.stress(h.case(nums, -M)))                    # before the start
    nums = [-M + 2 * i for i in range(n)]
    tests.append(h.stress(h.case(nums, nums[n // 2] + 1)))      # in the middle, between two values
    return tests
