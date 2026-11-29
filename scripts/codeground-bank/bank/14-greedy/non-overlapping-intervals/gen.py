def generate(rng, h):
    L = 5 * 10**4
    tests = [h.case([[1, 2]]), h.case([[1, 2], [2, 3]]), h.case([[1, 2], [1, 2], [1, 2]]), h.case([[1, 2], [2, 3], [3, 4], [1, 3]]),
             h.case([[1, 100], [11, 22], [1, 11], [2, 12]]), h.case([[-L, L], [-L, 0], [0, L]]), h.case([[-L, L], [-L, L]]),
             h.case([[0, 10], [1, 2], [3, 4], [5, 6]]), h.case([[-5, -1], [-3, 2], [1, 4]]), h.case([[1, 3], [2, 4], [3, 5], [4, 6]])]
    for _ in range(45):
        n = rng.randint(1, 10)
        hi = rng.choice([6, 20, 100])
        rows = []
        for _ in range(n):
            s = rng.randint(-hi, hi - 1)
            rows.append([s, rng.randint(s + 1, min(hi, s + hi // 2 + 1))])
        tests.append(h.case(rows))
    for _ in range(8):
        n = rng.randint(200, 2000)
        rows = []
        for _ in range(n):
            s = rng.randint(-L, L - 1)
            rows.append([s, min(L, s + rng.randint(1, 500))])
        tests.append(h.case(rows))
    N = 5 * 10**4
    rows = []
    for _ in range(N):
        s = rng.randint(0, 9900)
        rows.append([s, s + rng.randint(1, 99)])
    tests.append(h.stress(h.case(rows)))
    rows = [[i % 9999, i % 9999 + 1] for i in range(N)]
    rng.shuffle(rows)
    tests.append(h.stress(h.case(rows)))
    rows = [[i // 5, i // 5 + 3] for i in range(N)]
    rows.reverse()
    tests.append(h.stress(h.case(rows)))
    return tests
