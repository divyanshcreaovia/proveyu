def generate(rng, h):
    B = 10 ** 9
    t = [h.case([0]), h.case([B]), h.case([0, 0]), h.case([0, B]), h.case([B, B - 1]), h.case([B, B, B]),
         h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]), h.case([2, 2, 1, 1]), h.case([1, 1, 2, 2]), h.case([0, 1]),
         h.case([7, 7, 7, 7, 8]), h.case([9, 1, 9, 1]), h.case([8, 7, 7, 7, 7]), h.case([B, 0, B, 0])]
    for _ in range(30):
        n = rng.randint(1, 10)
        t.append(h.case(h.ints(rng, n, 0, rng.choice([2, 20, B]))))
    for _ in range(6):
        t.append(h.case(h.ints(rng, rng.randint(100, 2000), 0, B)))
    N = 5 * 10 ** 4
    t.append(h.stress(h.case(h.ints(rng, N, 0, B))))
    t.append(h.stress(h.case([7] * N)))
    t.append(h.stress(h.case(sorted(h.ints(rng, N, 0, B)))))
    t.append(h.stress(h.case([B] * (N - 1) + [B - 1])))
    return t
