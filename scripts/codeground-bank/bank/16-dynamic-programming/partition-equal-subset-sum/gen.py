def generate(rng, h):
    tests = [h.case([1]), h.case([100]), h.case([1, 1]), h.case([1, 2]), h.case([1, 5, 11, 5]), h.case([1, 2, 3, 5]),
             h.case([2, 2, 3, 5]), h.case([3, 3, 3, 4, 5]), h.case([100, 100]), h.case([1, 1, 1, 1, 1, 1, 1, 1]),
             h.case([99, 1]), h.case([1] * 200), h.case([100] * 200), h.case([100] * 199 + [1]), h.case([2, 4, 6, 8, 10, 12])]
    for _ in range(30):
        n = rng.randint(1, 12)
        nums = h.ints(rng, n, 1, rng.choice([5, 20, 100]))
        if rng.random() < 0.5 and n >= 2:  # build a yes-instance
            nums[-1] = 0
            a = sum(nums[i] for i in range(n - 1) if rng.random() < 0.5)
            b = sum(nums[:-1]) - a
            if a != b:
                nums[-1] = abs(a - b)
            if nums[-1] > 100 or nums[-1] == 0:
                nums[-1] = rng.randint(1, 100)
        tests.append(h.case(nums))
    for _ in range(10):
        n = rng.randint(20, 200)
        nums = h.ints(rng, n, 1, 100)
        if sum(nums) % 2:
            nums[0] = nums[0] + 1 if nums[0] < 100 else 99
        tests.append(h.case(nums))
    # the largest sizes with an even total and no answer: the sign-choice recursion tries all 2^200 splits
    tests.append(h.stress(h.case([2] * 199 + [100])))  # half = 249 is odd, every number is even
    tests.append(h.stress(h.case([2 * rng.randint(1, 50) for _ in range(199)] + [rng.choice([2, 6, 10])])))
    tests.append(h.stress(h.case([4 * rng.randint(1, 25) for _ in range(198)] + [2, 4])))
    tests.append(h.stress(h.case(h.ints(rng, 200, 1, 100))))
    return tests
