def generate(rng, h):
    lo, hi = -10**9, 10**9
    tests = [h.case([lo]), h.case([hi]), h.case([5, 4, 3, 2, 1]), h.case([2, 2]), h.case([1, 2]), h.case([2, 1]),
             h.case([lo, hi]), h.case([hi, lo]), h.case([3, 5, 6, 2, 5, 4, 19, 5, 6, 7, 12]), h.case([1, 3, 2, 4, 3, 5]),
             h.case([0, 0, 1, 1, 2, 2]), h.case([5, 1, 6, 2, 7, 3, 8]), h.case([-2, -1]), h.case([hi, hi - 1, lo + 1, lo])]
    # small random (the O(n^2) brute force checks these)
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(h.ints(rng, n, -10, 10)))
    for _ in range(8):
        tests.append(h.case(h.ints(rng, rng.randint(13, 60), lo, hi)))
    # medium random
    for _ in range(6):
        tests.append(h.case(h.ints(rng, rng.randint(200, 1000), -1000, 1000)))
    for _ in range(3):
        n = rng.randint(200, 1000)
        tests.append(h.case([i * 3 + rng.randint(-50, 50) for i in range(n)]))
    # the largest arrays: the O(n^2) dynamic programming does not finish in time
    n = 5 * 10**4
    tests.append(h.stress(h.case(h.ints(rng, n, lo, hi))))
    tests.append(h.stress(h.case(list(range(n)))))
    tests.append(h.stress(h.case(h.ints(rng, n, -100, 100))))
    tests.append(h.stress(h.case([i * 10 + rng.randint(-200, 200) for i in range(n)])))
    return tests
