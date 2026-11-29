def chain(rng, n, cyclic):
    order = list(range(n))
    rng.shuffle(order)
    e = [[order[i + 1], order[i]] for i in range(n - 1)]  # order[i] before order[i + 1]
    if cyclic:
        e.append([order[0], order[-1]])
    rng.shuffle(e)
    return e


def dag(rng, h, n, m):
    return [[b, a] for a, b in h.dag_edges(rng, n, m)]


def with_cycle(rng, h, n, m):
    k = rng.randint(2, min(n, 6))
    e = dag(rng, h, n, max(0, m - k))
    nodes = rng.sample(range(n), k)
    seen = {(a, b) for a, b in e}
    for i in range(k):
        r = (nodes[(i + 1) % k], nodes[i])
        if r not in seen:
            seen.add(r)
            e.append(list(r))
    rng.shuffle(e)
    return e


def generate(rng, h):
    R = h.rows
    tests = [h.case(1, R([[0, 0]])), h.case(3, R([[1, 0], [2, 1], [0, 2]])), h.case(4, R([[1, 0], [2, 0], [3, 1], [3, 2]])),
             h.case(4, R([[0, 1], [1, 0], [2, 3]])), h.case(5, R([[0, 1], [1, 2], [2, 3], [3, 4]])), h.case(3, R([[2, 2]])),
             h.case(6, R([[1, 0], [2, 1], [3, 2], [4, 3], [5, 4], [1, 5]]))]
    for _ in range(26):
        n = rng.randint(2, 10)
        m = rng.randint(1, n * (n - 1) // 2)
        tests.append(h.case(n, R(with_cycle(rng, h, n, m) if rng.random() < 0.5 else dag(rng, h, n, m))))
    for _ in range(12):
        n = rng.randint(50, 600)
        m = rng.randint(n // 2, 3 * n)
        tests.append(h.case(n, R(with_cycle(rng, h, n, m) if rng.random() < 0.5 else dag(rng, h, n, m))))
    for _ in range(3):
        n = rng.randint(30, 300)
        tests.append(h.case(n, R(chain(rng, n, rng.random() < 0.5))))
    n = 40000
    tests.append(h.stress(h.case(n, R(chain(rng, n, False)))))
    tests.append(h.stress(h.case(n, R(chain(rng, n - 1, True)))))
    tests.append(h.stress(h.case(n, R(dag(rng, h, n, n)))))
    return tests
