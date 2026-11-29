def rot(a, r):
    r %= len(a)
    return a[r:] + a[:r]


def generate(rng, h):
    M = 10 ** 4
    t = [h.case([1]), h.case([M]), h.case([1, 1]), h.case([2, 1]), h.case([1, 2]), h.case([1, 2, 3]), h.case([3, 2, 1]),
         h.case([2, 3, 1]), h.case([3, 1, 2]), h.case([1, 3, 2]), h.case([2, 2, 1, 2]), h.case([2, 1, 2, 1]),
         h.case([1, 1, 2, 1, 1]), h.case([1, 2, 1, 2, 1]), h.case([M, 1, M]), h.case([1, M, 1])]
    for _ in range(36):
        n = rng.randint(2, 10)
        a = h.sorted_ints(rng, n, 1, rng.choice([3, M]))
        a = rot(a, rng.randrange(n))
        if rng.random() < 0.4:
            i, j = rng.randrange(n), rng.randrange(n)
            a[i], a[j] = a[j], a[i]
        t.append(h.case(a))
    for _ in range(6):
        n = rng.randint(100, 3000)
        a = rot(h.sorted_ints(rng, n, 1, M), rng.randrange(n))
        if rng.random() < 0.5:
            i = rng.randrange(n)
            a[i] = rng.randint(1, M)
        t.append(h.case(a))
    N = 10 ** 5
    base = sorted(h.ints(rng, N - 2, 2, M - 1)) + [1, M]
    base.sort()
    t.append(h.stress(h.case(rot(base, 3))))                 # true, the drop is near the end
    bad = rot(base, 3)
    bad[N // 2] = 1
    t.append(h.stress(h.case(bad)))                          # false, a second drop in the middle
    t.append(h.stress(h.case(rot(base, N // 2))))            # true
    t.append(h.stress(h.case([1] * (N // 2) + [2] * (N // 2 - 1) + [1])))  # true
    return t
