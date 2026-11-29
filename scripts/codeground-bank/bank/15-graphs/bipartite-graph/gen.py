def bip(rng, n, m):
    side = [rng.randint(0, 1) for _ in range(n)]
    a = [i for i in range(n) if side[i] == 0]
    b = [i for i in range(n) if side[i] == 1]
    m = min(m, len(a) * len(b))
    seen, e = set(), []
    while len(e) < m:
        u, v = rng.choice(a), rng.choice(b)
        if (u, v) not in seen:
            seen.add((u, v))
            e.append([u, v] if rng.random() < 0.5 else [v, u])
    return e


def cycle(rng, n, k):
    lab = rng.sample(range(n), k)
    e = [[lab[i], lab[(i + 1) % k]] for i in range(k)]
    rng.shuffle(e)
    return e


def generate(rng, h):
    R = h.rows
    tests = [h.case(3, R([[0, 1], [1, 2], [2, 0]])), h.case(4, R([[0, 1], [1, 2], [2, 3], [3, 0]])),
             h.case(4, R([[0, 1], [0, 2], [0, 3], [1, 2], [2, 3]])), h.case(5, R([[0, 1], [1, 2], [2, 3], [3, 4], [4, 0]])),
             h.case(6, R([[0, 1], [2, 3], [3, 4], [4, 2]])), h.case(6, R([[0, 3], [0, 4], [0, 5], [1, 3], [1, 4], [1, 5], [2, 3], [2, 4], [2, 5]]))]
    for i in range(34):
        n = rng.randint(2, 10) if i < 24 else rng.randint(20, 100)
        m = rng.randint(1, n * (n - 1) // 2) if i < 24 else rng.randint(n // 2, 3 * n)
        kind = rng.random()
        if kind < 0.45:
            e = bip(rng, n, m)
        elif kind < 0.7 and n >= 3:
            e = bip(rng, n, m)
            have = {(min(u, v), max(u, v)) for u, v in e}
            for _ in range(100):  # one extra edge, which may or may not break the bipartition
                u, v = rng.sample(range(n), 2)
                if (min(u, v), max(u, v)) not in have:
                    e.append([u, v])
                    break
        else:
            e = h.edges(rng, n, min(m, rng.randint(1, n)))
        rng.shuffle(e)
        tests.append(h.case(n, R(e)))
    for k in (7, 8, 31, 40):
        tests.append(h.case(60, R(cycle(rng, 60, k))))
    tests.append(h.stress(h.case(100, R(bip(rng, 100, 1000)))))
    tests.append(h.stress(h.case(100, R(cycle(rng, 100, 99)))))
    tests.append(h.stress(h.case(100, R(cycle(rng, 100, 100)))))
    return tests
