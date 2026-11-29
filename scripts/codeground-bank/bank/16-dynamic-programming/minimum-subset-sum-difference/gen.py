def generate(rng, h):
    tests = [h.case([0]), h.case([100]), h.case([0, 0]), h.case([1, 2]), h.case([1, 6, 11, 5]), h.case([1, 2, 3, 9]),
             h.case([3, 1, 4, 2, 2, 1]), h.case([100, 1]), h.case([100, 0, 0]), h.case([5, 5, 5]), h.case([1, 1, 1, 1]),
             h.case([0] * 100), h.case([100] * 100), h.case([100] * 99), h.case([100] * 99 + [1]), h.case([1] * 99),
             h.case([2, 4, 6, 8, 100])]
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([5, 20, 100]))))
    for _ in range(10):
        n = rng.randint(20, 100)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([10, 100]))))
    # 100 numbers: the "this group or that group" recursion tries all 2^100 splits
    tests.append(h.stress(h.case(h.ints(rng, 100, 0, 100))))
    tests.append(h.stress(h.case([2 * rng.randint(0, 50) for _ in range(99)] + [1])))
    tests.append(h.stress(h.case(h.ints(rng, 100, 90, 100))))
    return tests
