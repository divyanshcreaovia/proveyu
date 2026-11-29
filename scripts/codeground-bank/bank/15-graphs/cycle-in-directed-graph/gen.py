def with_cycle(rng, h, n, m):
    k = rng.randint(2, min(n, 6))
    e = h.dag_edges(rng, n, max(0, m - k))
    nodes = rng.sample(range(n), k)
    seen = {(a, b) for a, b in e}
    for i in range(k):
        r = (nodes[i], nodes[(i + 1) % k])
        if r not in seen:
            seen.add(r)
            e.append(list(r))
    rng.shuffle(e)
    return e


def chain(rng, n, cyclic):
    order = list(range(n))
    rng.shuffle(order)
    e = [[order[i], order[i + 1]] for i in range(n - 1)]
    rng.shuffle(e)
    if cyclic:
        e.append([order[-1], order[0]])
    return e


def generate(rng, h):
    R = h.rows
    tests = [h.case(2, R([[0, 1], [1, 0]])), h.case(3, R([[0, 1], [1, 2], [0, 2]])), h.case(3, R([[0, 1], [1, 2], [2, 0]])),
             h.case(4, R([[0, 1], [0, 2], [1, 3], [2, 3]])), h.case(4, R([[0, 1], [2, 3], [3, 2]])),
             h.case(5, R([[1, 0], [2, 1], [3, 2], [4, 3]])), h.case(5, R([[i, j] for i in range(5) for j in range(5) if i < j])),
             h.case(6, R([[0, 1], [1, 2], [2, 3], [3, 4], [4, 5], [5, 1]]))]
    for i in range(34):
        n = rng.randint(2, 10) if i < 26 else rng.randint(50, 600)
        m = rng.randint(1, n * (n - 1) // 2) if i < 26 else rng.randint(n // 2, 3 * n)
        tests.append(h.case(n, R(with_cycle(rng, h, n, m) if rng.random() < 0.5 else h.dag_edges(rng, n, m))))
    for _ in range(4):
        n = rng.randint(20, 300)
        tests.append(h.case(n, R(chain(rng, n, rng.random() < 0.5))))
    n = 40000
    tests.append(h.stress(h.case(n, R(chain(rng, n, False)))))
    tests.append(h.stress(h.case(n, R(chain(rng, n - 1, True)))))
    tests.append(h.stress(h.case(n, R(h.dag_edges(rng, n, n)))))
    return tests
