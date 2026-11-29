def generate(rng, h):
    B = 10**4
    tests = [h.case([0]), h.case([B]), h.case([1, 2]), h.case([2, 1]), h.case([5, 5, 5, 5]), h.case([1, 2, 3, 4, 5]),
             h.case([5, 4, 3, 2, 1]), h.case([7, 1, 5, 3, 6, 4]), h.case([0, B, 0, B, 0, B]), h.case([B, 0, B]),
             h.case([3, 3, 5, 0, 0, 3, 1, 4])]
    for _ in range(45):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([5, 20, B]))))
    for _ in range(8):
        n = rng.randint(200, 2000)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([10, 1000, B]))))
    N = 10**5
    tests.append(h.stress(h.case(h.ints(rng, N, 0, B))))
    tests.append(h.stress(h.case([0, B] * (N // 2))))
    tests.append(h.stress(h.case([i // 10 for i in range(N)])))
    return tests
