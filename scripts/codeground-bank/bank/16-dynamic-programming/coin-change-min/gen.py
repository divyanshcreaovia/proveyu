def generate(rng, h):
    tests = [h.case([1], 10000), h.case([10000], 10000), h.case([10000], 9999), h.case([5], 0), h.case([1, 3, 4], 6),
             h.case([2], 1), h.case([3, 5], 7), h.case([3, 5], 8), h.case([9, 6, 5, 1], 11), h.case([25, 10, 1], 30),
             h.case([2, 4, 6, 8], 9999), h.case([7, 7, 7], 21), h.case([1, 2, 5], 100)]
    for _ in range(30):
        n = rng.randint(1, 5)
        tests.append(h.case(h.distinct(rng, n, 1, 12), rng.randint(0, 30)))
    for _ in range(10):
        n = rng.randint(1, 12)
        tests.append(h.case(h.distinct(rng, n, 1, rng.choice([50, 1000, 10000])), rng.randint(0, 3000)))
    # the largest amount: a plain recursion over "which coin comes next" never finishes
    tests.append(h.stress(h.case(list(range(1, 13)), 10000)))
    tests.append(h.stress(h.case([2 * i for i in range(1, 13)], 9999)))
    tests.append(h.stress(h.case(h.distinct(rng, 12, 1, 10000), 10000)))
    tests.append(h.stress(h.case([9973, 9967, 9949, 9941, 9931, 9929, 9923, 9907, 9901, 9887, 3, 7], 10000)))
    return tests
