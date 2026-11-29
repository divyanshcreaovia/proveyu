B = 10 ** 9


def _ops(rng, n, lo, hi, p_push=0.5):
    ops, size = [], 0
    while len(ops) < n:
        if size == 0 or rng.random() < p_push:
            ops.append([1, rng.randint(lo, hi)])
            size += 1
        else:
            k = rng.choice([2, 3, 4, 4])
            ops.append([k])
            size -= k == 2
    if not any(op[0] in (3, 4) for op in ops):
        ops.append([4] if size else [1, lo])
        if len(ops[-1]) == 2:
            ops.append([4])
    return ops


def generate(rng, h):
    tests = [
        h.case([[1, 0], [4]]), h.case([[1, -B], [3]]), h.case([[1, B], [1, -B], [4], [3], [2], [4], [3]]),
        h.case([[1, 5], [1, 5], [1, 5], [4], [2], [4], [2], [4]]),
        h.case([[1, 1], [1, 2], [1, 3], [4], [2], [4], [2], [4], [3]]),
        h.case([[1, 3], [1, 2], [1, 1], [4], [2], [4], [2], [4], [3]]),
        h.case([[1, 2], [2], [1, 7], [4], [3]]),
        h.case([[1, 4], [1, 1], [1, 3], [2], [4], [2], [4], [1, -1], [4]]),
    ]
    for _ in range(24):
        tests.append(h.case(_ops(rng, rng.randint(1, 12), -10, 10)))
    for _ in range(10):
        tests.append(h.case(_ops(rng, rng.randint(100, 2000), -B, B, rng.uniform(0.4, 0.7))))
    n = 5 * 10 ** 4
    half = n // 2
    # decreasing pushes then many reports: the minimum changes with every pop
    vals = sorted(h.ints(rng, half, -B, B), reverse=True)
    ops = [[1, v] for v in vals]
    for i in range(half):
        ops.append([4] if i % 2 == 0 else [2])
    tests.append(h.stress(h.case(ops)))
    tests.append(h.stress(h.case([[1, rng.randint(-B, B)] for _ in range(half)] + [[4]] * half)))
    tests.append(h.stress(h.case(_ops(rng, n, -B, B, 0.55))))
    return tests
