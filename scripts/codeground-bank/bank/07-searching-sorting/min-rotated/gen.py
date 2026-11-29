def rot(a, k):
    return a[k:] + a[:k]


def generate(rng, h):
    B = 10**9
    tests = [h.case([1, 2]), h.case([-B]), h.case([B, -B]), h.case([-B, B]), h.case([2, 3, 4, 5, 1]), h.case([5, 1, 2, 3, 4]),
             h.case([1, 2, 3, 4, 5]), h.case([0, B, -B]), h.case([-5, -3, -10, -8, -6]), h.case([10, 20, 30, 40, 5])]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(rot(h.sorted_ints(rng, n, -20, 20, unique=True), rng.randrange(n))))
    for _ in range(8):
        n = rng.randint(100, 3000)
        tests.append(h.case(rot(h.sorted_ints(rng, n, -B, B, unique=True), rng.randrange(n))))
    n = 5 * 10**4
    tests.append(h.stress(h.case(rot(h.sorted_ints(rng, n, -B, B, unique=True), 1))))
    tests.append(h.stress(h.case(rot(h.sorted_ints(rng, n, -B, B, unique=True), n - 1))))
    tests.append(h.stress(h.case(h.sorted_ints(rng, n, -B, B, unique=True))))     # not rotated
    return tests
