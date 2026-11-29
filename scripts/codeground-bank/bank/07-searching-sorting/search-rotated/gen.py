def rot(a, k):
    return a[k:] + a[:k]


def generate(rng, h):
    B = 10**9
    tests = [h.case([1], 1), h.case([1, 3], 1), h.case([3, 1], 3), h.case([3, 1], 2), h.case([1, 2, 3, 4, 5], 5),
             h.case([2, 3, 4, 5, 1], 1), h.case([5, 1, 2, 3, 4], 4), h.case([B, -B], -B), h.case([B, -B], B),
             h.case([0, B, -B], 1), h.case([4, 5, 6, 7, 8, 1, 2], 8), h.case([7, 8, 1, 2, 3, 4, 5, 6], 7)]
    for _ in range(30):
        n = rng.randint(1, 10)
        a = rot(h.sorted_ints(rng, n, -20, 20, unique=True), rng.randrange(n))
        x = rng.choice(a) if rng.random() < 0.6 else rng.randint(-22, 22)
        tests.append(h.case(a, x))
    for _ in range(8):
        n = rng.randint(100, 3000)
        a = rot(h.sorted_ints(rng, n, -B, B, unique=True), rng.randrange(n))
        x = rng.choice(a) if rng.random() < 0.6 else rng.randint(-B, B)
        tests.append(h.case(a, x))
    n = 5 * 10**4
    a = rot(h.sorted_ints(rng, n, -B, B, unique=True), 1)
    tests.append(h.stress(h.case(a, a[-1])))                      # the smallest value moved to the end
    a = rot(h.sorted_ints(rng, n, -B, B, unique=True), n // 3)
    tests.append(h.stress(h.case(a, a[n // 2])))
    a = rot([2 * i - B for i in range(n)], n - 7)
    tests.append(h.stress(h.case(a, a[3] + 1)))                    # not there
    return tests
