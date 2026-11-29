def make(vals, single_at):
    out = []
    for i, v in enumerate(vals):
        out += [v] if i == single_at else [v, v]
    return out


def generate(rng, h):
    B = 10**9
    tests = [h.case([B]), h.case([-B]), h.case([1, 2, 2]), h.case([1, 1, 2]), h.case([-B, -B, B]), h.case([-B, B, B]),
             h.case([1, 1, 2, 3, 3]), h.case([0, 0, 1, 1, 2, 2, 3]), h.case([0, 1, 1, 2, 2, 3, 3]), h.case([-3, -3, -2])]
    for _ in range(30):
        m = rng.randint(1, 6)
        vals = h.sorted_ints(rng, m, -20, 20, unique=True)
        tests.append(h.case(make(vals, rng.randrange(m))))
    for _ in range(8):
        m = rng.randint(50, 1500)
        vals = h.sorted_ints(rng, m, -B, B, unique=True)
        tests.append(h.case(make(vals, rng.randrange(m))))
    m = 24999                                   # n = 49999
    tests.append(h.stress(h.case(make(h.sorted_ints(rng, m, -B, B, unique=True), 0))))
    tests.append(h.stress(h.case(make(h.sorted_ints(rng, m, -B, B, unique=True), m - 1))))
    tests.append(h.stress(h.case(make(h.sorted_ints(rng, m, -B, B, unique=True), m // 2 + 1))))
    return tests
