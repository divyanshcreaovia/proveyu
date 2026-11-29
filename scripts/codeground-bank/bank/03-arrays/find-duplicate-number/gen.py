def make(rng, n, d, c, tail=False):
    """n + 1 values in 1..n: d appears c times (c >= 2), n + 1 - c other distinct values. tail: d sits at the last two places."""
    others = [v for v in rng.sample(range(1, n + 1), min(n, n + 2 - c)) if v != d][:n + 1 - c]
    if tail:
        a = others + [d] * (c - 2)
        rng.shuffle(a)
        return a + [d, d]
    a = others + [d] * c
    rng.shuffle(a)
    return a


def generate(rng, h):
    tests = [h.case([1, 1]), h.case([1, 1, 2]), h.case([2, 1, 2]), h.case([2, 2, 2]), h.case([1, 2, 3, 4, 4]),
             h.case([4, 1, 2, 3, 4]), h.case([3, 3, 3, 3]), h.case([1, 4, 4, 2, 4]), h.case([5, 1, 2, 3, 4, 5]),
             h.case([1, 1, 2, 3, 4, 5])]
    for _ in range(36):
        n = rng.randint(1, 10)
        d = rng.randint(1, n)
        c = rng.randint(2, n + 1) if rng.random() < 0.4 else 2
        tests.append(h.case(make(rng, n, d, c)))
    for _ in range(10):
        n = rng.randint(50, 5000)
        d = rng.randint(1, n)
        tests.append(h.case(make(rng, n, d, rng.choice([2, 2, 3, n // 2, n + 1]))))
    n = 10 ** 5
    tests.append(h.stress(h.case(make(rng, n, rng.randint(1, n), 2, tail=True))))
    tests.append(h.stress(h.case(make(rng, n, n, 2, tail=True))))
    tests.append(h.stress(h.case(make(rng, n // 2, 1, 2))))
    return tests
