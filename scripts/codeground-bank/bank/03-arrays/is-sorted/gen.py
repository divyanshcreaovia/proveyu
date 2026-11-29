def generate(rng, h):
    M = 10 ** 4
    t = [h.case([0]), h.case([M]), h.case([-M]), h.case([1, 1]), h.case([2, 1]), h.case([-M, M]), h.case([M, -M]),
         h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]), h.case([2, 1, 3, 4, 5]), h.case([1, 2, 3, 5, 4]),
         h.case([0, 0, 0, 0]), h.case([-3, -2, -2, -1]), h.case([1, 3, 2, 4]), h.case([-1, -2])]
    for _ in range(36):
        n = rng.randint(1, 10)
        a = h.ints(rng, n, rng.choice([-5, -M]), rng.choice([5, M]))
        r = rng.random()
        if r < 0.4:
            a.sort()
        elif r < 0.7 and n >= 2:
            a.sort()
            i = rng.randrange(n - 1)
            if a[i] != a[i + 1]:
                a[i], a[i + 1] = a[i + 1], a[i]
        t.append(h.case(a))
    for _ in range(6):
        a = h.sorted_ints(rng, rng.randint(100, 3000), -M, M)
        if rng.random() < 0.5:
            i = rng.randrange(len(a))
            a[i] = M if i < len(a) - 1 else -M
        t.append(h.case(a))
    N = 10 ** 5
    a = h.sorted_ints(rng, N, -M, M)
    t.append(h.stress(h.case(a)))
    b = a[:]
    b[-1], b[-2] = -M, M
    t.append(h.stress(h.case(b)))
    t.append(h.stress(h.case([5] * N)))
    return t
