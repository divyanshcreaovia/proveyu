from collections import OrderedDict


def generate(rng, h):
    def ops_case(cap, ops):
        if not any(o[0] == 2 for o in ops):
            ops.append([2, ops[0][1] if ops else 1])
        return h.case([[cap]] + ops)

    def rand_ops(cap, m, keys, vmax):
        return [[1, rng.randint(0, keys), rng.randint(0, vmax)] if rng.random() < 0.5 else [2, rng.randint(0, keys)]
                for _ in range(m)]

    tests = [ops_case(1, [[2, 1]]), ops_case(1, [[1, 1, 1], [1, 2, 2], [2, 1], [2, 2]]),
             ops_case(2, [[1, 1, 1], [1, 2, 2], [2, 1], [1, 3, 3], [2, 2], [2, 3], [2, 1]]),
             ops_case(2, [[1, 1, 5], [1, 1, 6], [1, 2, 7], [1, 3, 8], [2, 1], [2, 2], [2, 3]]),
             ops_case(3, [[1, 0, 0], [2, 0], [1, 100000, 100000], [2, 100000], [2, 99999]]),
             ops_case(2, [[1, 1, 1], [1, 2, 2], [1, 1, 10], [1, 3, 3], [2, 1], [2, 2], [2, 3]])]
    for _ in range(38):
        cap = rng.randint(1, 4)
        tests.append(ops_case(cap, rand_ops(cap, rng.randint(1, 15), rng.randint(1, 6), 100)))
    for _ in range(12):
        cap = rng.randint(1, 200)
        tests.append(ops_case(cap, rand_ops(cap, rng.randint(100, 1500), rng.randint(cap // 2 + 1, 3 * cap), 100000)))
    # stress 1: fill a cache of 2 x 10^4 keys, then always read the least recently used key or store a new one
    cap = 20000
    keys = rng.sample(range(100001), 50000)
    ops, lru, nxt = [], OrderedDict(), 0
    for _ in range(cap):
        ops.append([1, keys[nxt], rng.randint(0, 999)])
        lru[keys[nxt]] = 1
        nxt += 1
    while len(ops) < 50000:
        if rng.random() < 0.5:
            k = next(iter(lru))
            lru.move_to_end(k)
            ops.append([2, k])
        else:
            ops.append([1, keys[nxt], rng.randint(0, 999)])
            lru[keys[nxt]] = 1
            lru.popitem(last=False)
            nxt += 1
    tests.append(h.stress(ops_case(cap, ops)))
    tests.append(h.stress(ops_case(1, rand_ops(1, 30000, 3, 999))))
    tests.append(h.stress(ops_case(cap, rand_ops(cap, 50000, 29999, 999))))
    return tests
