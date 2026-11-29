def generate(rng, h):
    tests = [h.case([[1, 1]]), h.case([[1, 500]]), h.case([[1, 5], [1, 7]]), h.case([[2, 5], [1, 7], [1, 6]]),
             h.case([[4, 20], [1, 10], [1, 40], [1, 30]]), h.case([[2, 100], [1, 19], [2, 27], [1, 25], [1, 15]]),
             h.case([[3, 1], [3, 1], [3, 1], [3, 1]]), h.case([[10**5, 500], [10**5, 1]]), h.case([[5, 1], [4, 2], [3, 3], [2, 4], [1, 5]]),
             h.case([[1, 5], [2, 4], [3, 3], [4, 2], [5, 1]]), h.case([[2, 10], [2, 10], [2, 10], [1, 500]])]
    for _ in range(45):
        n = rng.randint(1, 8)
        dl = rng.choice([1, 3, 6, 10])
        tests.append(h.case([[rng.randint(1, dl), rng.randint(1, rng.choice([5, 50, 500]))] for _ in range(n)]))
    for _ in range(8):
        n = rng.randint(200, 3000)
        dl = rng.choice([10, n // 2, n, 10**5])
        tests.append(h.case([[rng.randint(1, dl), rng.randint(1, 500)] for _ in range(n)]))
    N = 5 * 10**4
    tests.append(h.stress(h.case([[N, rng.randint(1, 500)] for _ in range(N)])))
    tests.append(h.stress(h.case([[rng.randint(N // 2, N), rng.randint(1, 500)] for _ in range(N)])))
    tests.append(h.stress(h.case([[rng.randint(1, N), rng.randint(1, 500)] for _ in range(N)])))
    return tests
