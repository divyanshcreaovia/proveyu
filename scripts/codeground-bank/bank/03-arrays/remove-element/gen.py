def generate(rng, h):
    t = [h.case([], 0), h.case([], 50), h.case([50], 50), h.case([0], 50), h.case([3, 3, 3], 3), h.case([1, 2, 3], 4),
         h.case([3, 1, 3, 2, 3], 3), h.case([1, 3, 3, 3, 2], 3), h.case([0, 0, 1], 0), h.case([1, 0, 0], 0)]
    for _ in range(36):
        n = rng.randint(0, 12)
        hi = rng.choice([3, 10, 50])
        t.append(h.case(h.ints(rng, n, 0, hi), rng.randint(0, hi)))
    for _ in range(8):
        n = rng.randint(13, 99)
        hi = rng.choice([5, 50])
        t.append(h.case(h.ints(rng, n, 0, hi), rng.randint(0, hi)))
    t.append(h.stress(h.case([7] * 100, 7)))
    t.append(h.stress(h.case(h.ints(rng, 100, 0, 49), 50)))
    t.append(h.stress(h.case([rng.choice([0, 50]) for _ in range(100)], 0)))
    return t
