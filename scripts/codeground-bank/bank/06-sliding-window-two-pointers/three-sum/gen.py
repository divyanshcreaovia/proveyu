def generate(rng, h):
    M = 10 ** 5
    tests = [h.case([0, 0, 0]), h.case([0, 0, 0, 0, 0]), h.case([1, 2, 3]), h.case([-1, 0, 1]), h.case([-1, 0, 1, 2, -1, -4]),
             h.case([-2, 0, 1, 1, 2]), h.case([-M, M, 0]), h.case([-M, -M, M]), h.case([M, M, M]), h.case([-M, -M, -M]),
             h.case([-2, 1, 1, 1, 1]), h.case([3, 0, -2, -1, 1, 2]), h.case([-4, -2, -2, -2, 0, 1, 2, 2, 2, 3, 3, 4, 4, 6, 6]),
             h.case([-M, M // 2, M // 2, -M // 2, -M // 2, M]), h.case([0, 0, 1])]
    for _ in range(25):
        n = rng.randint(3, 10)
        tests.append(h.case(h.ints(rng, n, -6, 6)))
    for _ in range(8):
        n = rng.randint(3, 10)
        tests.append(h.case(h.ints(rng, n, -M, M)))
    for _ in range(8):
        n = rng.randint(30, 150)
        tests.append(h.case(h.ints(rng, n, -50, 50)))
    for _ in range(4):
        n = rng.randint(150, 200)
        tests.append(h.case(h.ints(rng, n, -M, M)))
    N = 3000
    tests.append(h.stress(h.case(h.ints(rng, N, -M, M))))
    tests.append(h.stress(h.case([0] * N)))
    tests.append(h.stress(h.case(h.ints(rng, N, -3, 3))))
    tests.append(h.stress(h.case(h.ints(rng, N, 1, M))))
    return tests
