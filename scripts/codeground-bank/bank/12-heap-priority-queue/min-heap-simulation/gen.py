def ops_seq(rng, n, p_insert, lo, hi):
    ops, size, reports = [], 0, 0
    while len(ops) < n - 1:
        if size == 0 or rng.random() < p_insert:
            ops.append([1, rng.randint(lo, hi)])
            size += 1
        elif rng.random() < 0.5:
            ops.append([2])
            size -= 1
            reports += 1
        else:
            ops.append([3])
            reports += 1
    if size == 0:
        ops.append([1, rng.randint(lo, hi)])
        size += 1
    if size > 0 and (reports == 0 or len(ops) < n):
        ops.append([3])
    return ops


def generate(rng, h):
    M = 10**4
    tests = [h.case([[1, 5], [3]]), h.case([[1, 5], [2]]), h.case([[1, -M], [1, M], [2], [2], [1, 0], [3]]),
             h.case([[1, 7], [1, 7], [1, 7], [2], [2], [3]]), h.case([[1, M], [1, -M], [3], [2], [3], [2]]),
             h.case([[1, i] for i in range(10, 0, -1)] + [[2]] * 10),
             h.case([[1, i] for i in range(1, 11)] + [[2]] * 10),
             h.case([[1, 3], [2], [1, 2], [2], [1, 1], [2]])]
    for _ in range(28):
        tests.append(h.case(ops_seq(rng, rng.randint(2, 12), rng.choice([0.4, 0.6]), rng.choice([-10, -M]), rng.choice([10, M]))))
    for _ in range(12):
        tests.append(h.case(ops_seq(rng, rng.randint(100, 3000), rng.choice([0.5, 0.7]), -M, M)))
    a = [[1, rng.randint(-M, M)] for _ in range(60000)] + [[3] if i % 2 == 0 else [2] for i in range(40000)]
    tests.append(h.stress(h.case(a)))
    tests.append(h.stress(h.case(ops_seq(rng, 10**5, 0.55, -M, M))))
    c = [[1, M - 1 - i % M] for i in range(50000)] + [[2]] * 50000
    tests.append(h.stress(h.case(c)))
    return tests
