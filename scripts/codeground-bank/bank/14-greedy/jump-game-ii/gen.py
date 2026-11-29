def generate(rng, h):
    tests = [h.case([1]), h.case([1000]), h.case([1, 1]), h.case([2, 1]), h.case([1, 1, 1, 1]), h.case([2, 3, 1, 1, 4]),
             h.case([3, 2, 1, 1, 1, 1]), h.case([1, 2, 1, 1, 1]), h.case([5, 1, 1, 1, 1, 1]),
             h.case([1, 1000, 1, 1, 1, 1]), h.case([3, 1, 1, 1, 3, 1, 1, 1])]
    for _ in range(45):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([1, 2, 3, 5, 10]))))
    for _ in range(8):
        n = rng.randint(100, 3000)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([3, 10, 1000]))))
    N = 10**5
    tests.append(h.stress(h.case([1] * N)))
    tests.append(h.stress(h.case(h.ints(rng, N, 1, 3))))
    tests.append(h.stress(h.case([2, 1] * (N // 2))))
    return tests
