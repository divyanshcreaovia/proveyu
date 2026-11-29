def generate(rng, h):
    tests = [h.case([5]), h.case([-10]), h.case([0, 0]), h.case([10, -10]), h.case([1, 2, 3]), h.case([3, 2, 1]),
             h.case([7, 7, 7, 7, 7, 7, 7, 7]), h.case([-10, 10, -10]), h.case([4, 4, 4, 4, 2]), h.case([1, 1, 2, 2]),
             h.case([-1, -1, -1, -1, 0, 0, 0, 0]), h.case([10, 10, -10, -10, 0, 0])]
    for _ in range(26):
        n = rng.randint(1, 6)
        span = rng.choice([1, 2, 3, 10])
        tests.append(h.case(h.ints(rng, n, -span, span)))
    for _ in range(6):
        n = rng.choice([7, 8])
        tests.append(h.case(h.ints(rng, n, -2, 2)))
    tests.append(h.stress(h.case([3, -3, 1, 0, -2, 4, 2, -1])))     # 8 distinct values: 40320 rows
    tests.append(h.stress(h.case([5, -6, 0, 5, 9, -1, 2, 8])))      # one repeated value: 20160 rows
    tests.append(h.stress(h.case([2, 1, 2, 1, 3, 3, 4, 4])))        # four pairs: 2520 rows
    return tests
