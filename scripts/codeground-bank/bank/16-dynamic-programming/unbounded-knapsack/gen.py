def generate(rng, h):
    tests = [h.case([1], [1], 1), h.case([2], [5], 1), h.case([1000], [10000], 1000), h.case([1], [10000], 1000),
             h.case([1000], [1], 999), h.case([3, 4], [4, 5], 7), h.case([3, 4], [4, 5], 6), h.case([5, 5, 5], [7, 9, 8], 15),
             h.case([2, 3, 5], [3, 5, 9], 10), h.case([6, 3], [13, 6], 9), h.case([4, 3], [10, 7], 6),
             h.case([1, 50], [1, 60], 100), h.case([7, 11], [9, 14], 1)]
    # small random
    for _ in range(30):
        n = rng.randint(1, 4)
        tests.append(h.case(h.ints(rng, n, 1, 12), h.ints(rng, n, 1, 50), rng.randint(1, 30)))
    for _ in range(10):
        n = rng.randint(1, 3)
        tests.append(h.case(h.ints(rng, n, 3, 20), h.ints(rng, n, 1, 10**4), rng.randint(20, 60)))
    # medium random
    for _ in range(8):
        n = rng.randint(10, 100)
        tests.append(h.case(h.ints(rng, n, 1, 1000), h.ints(rng, n, 1, 10**4), rng.randint(100, 500)))
    # the largest sizes: recursion over "which item goes in next" never finishes
    n = 1000
    tests.append(h.stress(h.case(h.ints(rng, n, 1, 1000), h.ints(rng, n, 1, 10**4), 1000)))
    tests.append(h.stress(h.case(h.perm(rng, n), h.ints(rng, n, 1, 10**4), 1000)))
    w = h.ints(rng, n, 1, 1000)
    tests.append(h.stress(h.case(w, [x * 10 - rng.randint(0, 9) for x in w], 1000)))
    tests.append(h.stress(h.case(h.ints(rng, n, 1, 30), h.ints(rng, n, 1, 10**4), 1000)))
    return tests
