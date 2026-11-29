def make(rng, n, lo, hi, shape="shuffle"):
    m = rng.randint(lo, hi)
    c = rng.randint(n // 2 + 1, n)
    others = [rng.randint(lo, hi) for _ in range(n - c)]
    if shape == "front":
        return others + [m] * c
    a = others + [m] * c
    rng.shuffle(a)
    return a


def generate(rng, h):
    M = 10 ** 4
    t = [h.case([0]), h.case([M]), h.case([-M]), h.case([3, 3]), h.case([1, 2, 1]), h.case([2, 1, 1]), h.case([1, 1, 2]),
         h.case([5, 6, 5, 6, 5]), h.case([6, 6, 5, 5, 6]), h.case([-M, M, -M]), h.case([7, 7, 7, 7]),
         h.case([1, 2, 3, 4, 4, 4, 4])]
    for _ in range(34):
        n = rng.randint(1, 11)
        lo, hi = rng.choice([(-2, 2), (-M, M)])
        t.append(h.case(make(rng, n, lo, hi, rng.choice(["shuffle", "front"]))))
    for _ in range(6):
        t.append(h.case(make(rng, rng.randint(100, 3000), -M, M)))
    N = 10 ** 5
    m = 4321
    others = [x for x in (rng.randint(-M, M) for _ in range(N)) if x != m][:N // 2 - 1]
    t.append(h.stress(h.case(others + [m] * (N - len(others)))))   # majority only at the end, barely
    t.append(h.stress(h.case(make(rng, N, -M, M))))
    alt = [m if i % 2 == 0 else -i % M for i in range(N - 1)]
    t.append(h.stress(h.case(alt)))
    return t
