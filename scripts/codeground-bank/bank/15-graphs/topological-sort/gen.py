def chain(rng, n):
    order = list(range(n))
    rng.shuffle(order)
    e = [[order[i], order[i + 1]] for i in range(n - 1)]
    rng.shuffle(e)
    return e


def generate(rng, h):
    R = h.rows
    tests = [h.case(3, R([])), h.case(3, R([[2, 1], [1, 0]])), h.case(4, R([[3, 0], [1, 2]])), h.case(4, R([[0, 3], [2, 1]])),
             h.case(5, R([[4, 0], [3, 0], [2, 0], [1, 0]])), h.case(5, R([[0, 4], [0, 3], [0, 2], [0, 1]])),
             h.case(5, R([[i, j] for i in range(5) for j in range(5) if i > j])), h.case(6, R([[5, 1], [4, 0], [1, 0], [2, 3]]))]
    for i in range(34):
        n = rng.randint(2, 10) if i < 26 else rng.randint(30, 300)
        m = rng.randint(0, n * (n - 1) // 2) if i < 26 else rng.randint(n // 2, 2 * n)
        tests.append(h.case(n, R(h.dag_edges(rng, n, m))))
    for _ in range(3):
        n = rng.randint(20, 200)
        tests.append(h.case(n, R(chain(rng, n))))
    n = 40000
    tests.append(h.stress(h.case(n, R(chain(rng, n)))))
    tests.append(h.stress(h.case(n, R(h.dag_edges(rng, n, n)))))
    # every node waits for node n - 1 except a few: the heap stays large
    tests.append(h.stress(h.case(n, R([[n - 1, i] for i in range(0, n - 1, 2)]))))
    return tests
