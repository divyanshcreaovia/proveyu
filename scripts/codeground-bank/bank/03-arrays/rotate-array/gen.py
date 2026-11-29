def generate(rng, h):
    M, K = 1000, 10 ** 9
    t = [h.case([5], 0), h.case([5], K), h.case([1, 2], 1), h.case([1, 2], 2), h.case([1, 2], K - 1),
         h.case([1, 2, 3, 4, 5, 6], 6), h.case([1, 2, 3, 4, 5, 6], 7), h.case([1, 2, 3, 4, 5, 6], 5),
         h.case([-M, M, 0], K), h.case([7, 7, 7, 7], 3)]
    for _ in range(36):
        n = rng.randint(1, 10)
        k = rng.choice([rng.randint(0, 2 * n), rng.randint(0, K)])
        t.append(h.case(h.ints(rng, n, -M, M), k))
    for _ in range(5):
        n = rng.randint(100, 2000)
        t.append(h.case(h.ints(rng, n, -M, M), rng.randint(0, K)))
    N = 10 ** 5
    t.append(h.stress(h.case(h.ints(rng, N, -M, M), K - N // 2)))
    t.append(h.stress(h.case(h.ints(rng, N - 1, -M, M), K)))
    return t
