def generate(rng, h):
    def mixed(n, m, p_back):
        # mostly a DAG along a random order, with a few backward edges that create cycles
        order = h.perm(rng, n, 0)
        seen, out = set(), []
        m = min(m, n * (n - 1))
        while len(out) < m:
            a, b = rng.randrange(n), rng.randrange(n)
            if a == b:
                continue
            if (a > b) != (rng.random() < p_back):
                a, b = b, a
            k = (order[a], order[b])
            if k not in seen:
                seen.add(k)
                out.append(list(k))
        return out

    R = h.rows
    tests = [h.case(1, R([])), h.case(1, [[0, 0]]), h.case(2, [[0, 1]]), h.case(2, [[0, 1], [1, 1]]),
             h.case(3, [[0, 1], [1, 2], [2, 0]]), h.case(4, [[0, 1], [1, 2], [2, 1], [0, 3]]),
             h.case(7, [[0, 1], [0, 2], [1, 2], [1, 3], [3, 0], [2, 5], [4, 5]]),
             h.case(5, [[0, 1], [1, 2], [2, 3], [3, 4], [4, 4]]), h.case(5, [[0, 1], [0, 2], [0, 3], [0, 4], [4, 0]])]
    for _ in range(30):
        n = rng.randint(1, 9)
        m = rng.randint(0, min(n * (n - 1), 3 * n))
        tests.append(h.case(n, R(mixed(n, m, rng.choice([0.0, 0.05, 0.15, 0.4])))))
    for _ in range(6):
        n = rng.randint(1, 6)
        es = mixed(n, rng.randint(0, n), 0.1) + [[v, v] for v in rng.sample(range(n), rng.randint(1, n))]
        tests.append(h.case(n, es))
    for _ in range(10):
        n = rng.randint(20, 300)
        tests.append(h.case(n, R(mixed(n, rng.randint(n, 4 * n), rng.choice([0.0, 0.005, 0.02, 0.1])))))
    n = 5000
    chain = [[i, i + 1] for i in range(n - 1)]
    seen = {(i, i + 1) for i in range(n - 1)}
    fwd = list(chain)
    while len(fwd) < 40000:
        a, b = sorted(rng.sample(range(n), 2))
        if (a, b) not in seen:
            seen.add((a, b))
            fwd.append([a, b])
    rng.shuffle(fwd)
    tests.append(h.stress(h.case(n, fwd)))                       # every node is safe, long paths
    tests.append(h.stress(h.case(n, fwd[:39999] + [[n - 1, n - 1]])))  # everything leads to the self-loop at the end
    tests.append(h.stress(h.case(n, mixed(n, 40000, 0.0005))))
    return tests
