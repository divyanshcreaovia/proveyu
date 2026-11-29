LIM = 2 ** 31 - 1


def make(rng, n, zeros=0, big=10, budget=LIM):
    """Mostly +-1, up to `big` values with |v| in 2..30 while the product of all |values| stays <= budget, plus zeros."""
    a = [rng.choice([1, -1]) for _ in range(n)]
    prod = 1
    for _ in range(big):
        v = rng.randint(2, 30)
        if prod * v > budget:
            break
        prod *= v
        a[rng.randrange(n)] = v * rng.choice([1, -1])
    for _ in range(zeros):
        a[rng.randrange(n)] = 0
    return a


def small(rng, n):
    a, prod = [], 1
    for _ in range(n):
        v = rng.randint(-30, 30)
        while v != 0 and prod * abs(v) > LIM:
            v = rng.randint(-1, 1)
        if v:
            prod *= abs(v)
        a.append(v)
    return a


def generate(rng, h):
    t = [h.case([0, 0]), h.case([1, 1]), h.case([-1, 1]), h.case([30, -30]), h.case([0, 30]), h.case([-30, 0]),
         h.case([0, 0, 0]), h.case([2, 3, 0, 4]), h.case([0, 2, 3, 4]), h.case([2, 3, 4, 0]), h.case([-1, -1, -1, -1]),
         h.case([30, 30, 30, 30, 30, 30]), h.case([-30, 30, -30, 30, -30, 30]),
         h.case([2] * 30 + [1]), h.case([-2] * 31), h.case([-2] * 30 + [-1])]
    for _ in range(34):
        t.append(h.case(small(rng, rng.randint(2, 10))))
    for _ in range(6):
        n = rng.randint(100, 3000)
        t.append(h.case(make(rng, n, rng.choice([0, 0, 1, 2]), 15)))
    N = 10 ** 5
    t.append(h.stress(h.case(make(rng, N, 0, 0))))
    t.append(h.stress(h.case(make(rng, N, 2, 40))))
    t.append(h.stress(h.case(make(rng, N, 1, 40))))
    t.append(h.stress(h.case(make(rng, 2 * 10 ** 4, 0, 40))))
    return t
