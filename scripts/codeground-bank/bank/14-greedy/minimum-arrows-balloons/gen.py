def generate(rng, h):
    lo, hi = h.INT_MIN, h.INT_MAX
    tests = [h.case([[0, 0]]), h.case([[1, 2], [3, 4]]), h.case([[1, 2], [2, 3]]), h.case([[10, 16], [2, 8], [1, 6], [7, 12]]),
             h.case([[1, 2], [3, 4], [5, 6], [7, 8]]), h.case([[1, 2], [2, 3], [3, 4], [4, 5]]), h.case([[lo, hi]]),
             h.case([[lo, lo], [hi, hi]]), h.case([[lo, 0], [0, hi]]), h.case([[lo, hi], [lo, hi], [0, 0]]),
             h.case([[-2147483646, -2147483645], [2147483646, 2147483647]]), h.case([[1, 10], [2, 3], [4, 5], [6, 7]]),
             h.case([[5, 5], [5, 5], [5, 5]])]
    for _ in range(45):
        n = rng.randint(1, 10)
        r = rng.choice([5, 20, 100])
        rows = []
        for _ in range(n):
            a = rng.randint(-r, r)
            rows.append([a, min(r, a + rng.randint(0, r // 2))])
        tests.append(h.case(rows))
    for _ in range(8):
        n = rng.randint(200, 2000)
        rows = []
        for _ in range(n):
            if rng.random() < 0.5:
                a = rng.randint(lo, hi)
                rows.append([a, rng.randint(a, min(hi, a + 2**30))])
            else:
                a = rng.randint(-10**4, 10**4)
                rows.append([a, a + rng.randint(0, 50)])
        tests.append(h.case(rows))
    N = 5 * 10**4
    rows = [[i // 5, i // 5] for i in range(N)]  # 10^4 separate points, each hit five times
    rng.shuffle(rows)
    tests.append(h.stress(h.case(rows)))
    rows = []
    for _ in range(N):
        a = rng.randint(0, 9990)
        rows.append([a, a + rng.randint(0, 9)])
    tests.append(h.stress(h.case(rows)))
    rows = [[i % 9999, i % 9999 + 1] for i in range(N)]
    rows.reverse()
    tests.append(h.stress(h.case(rows)))
    return tests
