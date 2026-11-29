B = 10 ** 9


def _ops(rng, n, lo, hi, p_push=0.5):
    ops, size = [], 0
    while len(ops) < n:
        if size == 0 and rng.random() < 0.7 or rng.random() < p_push:
            ops.append([1, rng.randint(lo, hi)])
            size += 1
        else:
            k = rng.choice([2, 3, 4]) if size else 4
            ops.append([k])
            size -= k == 2
    if not any(op[0] != 1 for op in ops):
        ops.append([4])
    return ops


def generate(rng, h):
    tests = [
        h.case([[4]]), h.case([[1, B], [3]]), h.case([[1, -B], [2], [4]]), h.case([[1, 1], [1, 2], [2], [1, 3], [2], [2], [4]]),
        h.case([[1, 5], [1, 6], [3], [2], [3], [2], [4]]), h.case([[1, 7], [1, 7], [2], [3], [4], [2], [4]]),
        h.case([[1, 1], [1, 2], [1, 3], [3], [1, 4], [2], [2], [2], [3]]),
    ]
    for _ in range(26):
        tests.append(h.case(_ops(rng, rng.randint(1, 12), -10, 10)))
    for _ in range(10):
        tests.append(h.case(_ops(rng, rng.randint(100, 2000), -B, B, rng.uniform(0.4, 0.7))))
    n = 5 * 10 ** 4
    half = n // 2
    # fill, then alternate push / pop: a solution that moves everything back after each pop is O(n^2)
    ops = [[1, rng.randint(-B, B)] for _ in range(half)]
    for i in range(half):
        ops.append([2] if i % 2 == 0 else [1, rng.randint(-B, B)])
    tests.append(h.stress(h.case(ops)))
    tests.append(h.stress(h.case([[1, rng.randint(-B, B)] for _ in range(half)] + [[3]] * half)))
    tests.append(h.stress(h.case(_ops(rng, n, -B, B, 0.55))))
    return tests
