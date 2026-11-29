def mix(rng, n, lo, hi, order="random"):
    pos = [rng.randint(lo, hi) for _ in range(n // 2)]
    neg = [-rng.randint(lo, hi) for _ in range(n // 2)]
    if order == "neg-first":
        return neg + pos
    if order == "pos-first":
        return pos + neg
    a = pos + neg
    rng.shuffle(a)
    return a


def generate(rng, h):
    M = 10 ** 5
    tests = [h.case([1, -1]), h.case([-1, 1]), h.case([M, -M]), h.case([-M, M]), h.case([-1, -2, 3, 4]),
             h.case([5, 5, -5, -5]), h.case([1, -1, 2, -2, 3, -3]), h.case([-1, 1, -2, 2, -3, 3]),
             h.case([-3, -2, -1, 1, 2, 3]), h.case([3, 2, 1, -1, -2, -3]), h.case([7, -7, -7, 7])]
    for _ in range(34):
        n = 2 * rng.randint(1, 6)
        tests.append(h.case(mix(rng, n, 1, rng.choice([5, 20, M]))))
    for _ in range(10):
        n = 2 * rng.randint(25, 1500)
        tests.append(h.case(mix(rng, n, 1, M, rng.choice(["random", "neg-first", "pos-first"]))))
    n = 10 ** 5
    tests.append(h.stress(h.case(mix(rng, n, 1, 99))))
    tests.append(h.stress(h.case(mix(rng, n, 1, 99, "neg-first"))))
    return tests
