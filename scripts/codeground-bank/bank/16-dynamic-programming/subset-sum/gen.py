def generate(rng, h):
    tests = [h.case([0], 0), h.case([5], 0), h.case([5], 5), h.case([5], 4), h.case([0], 1), h.case([100], 100),
             h.case([1, 2, 3], 6), h.case([1, 2, 3], 7), h.case([2, 4, 6], 5), h.case([3, 34, 4, 12, 5, 2], 9),
             h.case([3, 34, 4, 12, 5, 2], 30), h.case([0, 0, 0], 0), h.case([7, 7, 7, 7], 14), h.case([7, 7, 7, 7], 35),
             h.case([100] * 100, 10000), h.case([100] * 100, 9900), h.case([100] * 99, 10000),
             h.case([1] * 200, 200), h.case([1] * 200, 201)]
    for _ in range(30):
        n = rng.randint(1, 12)
        nums = h.ints(rng, n, 0, rng.choice([10, 30, 100]))
        t = rng.randint(0, sum(nums) + 5) if rng.random() < 0.6 else sum(rng.sample(nums, rng.randint(0, n)))
        tests.append(h.case(nums, t))
    for _ in range(10):
        n = rng.randint(20, 200)
        nums = h.ints(rng, n, 0, 100)
        tests.append(h.case(nums, rng.randint(0, min(10 ** 4, sum(nums) + 50))))
    # the largest sizes with no answer: the plain include / exclude recursion tries all 2^200 subsets
    tests.append(h.stress(h.case([2 * rng.randint(1, 50) for _ in range(200)], 9999)))
    tests.append(h.stress(h.case([rng.randint(0, 100) for _ in range(199)] + [3], 10 ** 4)))
    tests.append(h.stress(h.case([97] * 200, 9999)))
    tests.append(h.stress(h.case(h.ints(rng, 200, 1, 100), 7777)))
    return tests
