def _rand(rng, n, m):
    return [rng.choice([-1, 1]) * rng.randint(1, m) for _ in range(n)]


def generate(rng, h):
    tests = [h.case(v) for v in [[1], [-1], [1000], [-1000], [1, -1], [-1, 1], [1, -2], [2, -1], [1, 2, 3, -3],
                                 [5, 5, -5], [-5, -5, 5, 5], [3, -3, 3, -3], [1000, -999, -1000], [1, 2, -3, 4, -4],
                                 [10, -1, -2, -3, 11, -20], [-1000, 1000]]]
    for _ in range(26):
        tests.append(h.case(_rand(rng, rng.randint(1, 10), rng.choice([3, 10, 1000]))))
    for _ in range(8):
        tests.append(h.case(_rand(rng, rng.randint(100, 3000), rng.choice([5, 1000]))))
    n = 10 ** 5
    half = n // 2
    # a long run of right-movers that is destroyed one by one from its end
    tests.append(h.stress(h.case([rng.randint(1, 9) for _ in range(half)] + [-rng.randint(10, 99) for _ in range(half)])))
    tests.append(h.stress(h.case([7] * half + [-7] * half)))
    tests.append(h.stress(h.case([rng.randint(1, 1000) for _ in range(half)] + [-1000] + [rng.randint(1, 1000) for _ in range(half - 1)])))
    tests.append(h.stress(h.case(_rand(rng, n, 1000))))
    return tests
