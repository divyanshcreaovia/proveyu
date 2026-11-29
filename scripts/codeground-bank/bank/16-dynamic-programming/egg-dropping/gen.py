def generate(rng, h):
    tests = [h.case(k, n) for k, n in [(1, 1), (2, 1), (100, 1), (1, 2), (2, 2), (2, 3), (3, 3), (2, 10), (2, 100), (2, 105),
                                       (2, 106), (3, 14), (3, 15), (4, 15), (4, 16), (7, 127), (7, 128), (1, 50), (100, 100)]]
    # small random (the classic O(k n^2) table checks these)
    for _ in range(30):
        tests.append(h.case(rng.randint(1, 6), rng.randint(1, 60)))
    for _ in range(6):
        tests.append(h.case(rng.randint(1, 10), rng.randint(60, 120)))
    # the largest sizes: the O(k n^2) table needs about 10^10 steps; one egg needs 10^4 drops
    for k, n in [(100, 10000), (1, 10000), (2, 10000), (14, 9999)]:
        tests.append(h.stress(h.case(k, n)))
    return tests
