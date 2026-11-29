def generate(rng, h):
    t = [h.case([0]), h.case([9]), h.case([1]), h.case([8]), h.case([1, 0]), h.case([1, 9]), h.case([9, 8]), h.case([9, 9, 9]),
         h.case([8, 9, 9]), h.case([1, 0, 0, 0]), h.case([1, 0, 9, 9]), h.case([5, 0, 0, 9])]
    for _ in range(30):
        n = rng.randint(1, 12)
        d = [rng.randint(1, 9)] + [rng.randint(0, 9) for _ in range(n - 1)]
        k = rng.randint(0, n - 1)                  # trailing 9s
        for i in range(n - k, n):
            d[i] = 9
        t.append(h.case(d))
    for _ in range(8):
        n = rng.randint(13, 99)
        d = [rng.randint(1, 9)] + [rng.choice([rng.randint(0, 9), 9]) for _ in range(n - 1)]
        t.append(h.case(d))
    t.append(h.stress(h.case([9] * 100)))
    t.append(h.stress(h.case([1] + [0] * 99)))
    t.append(h.stress(h.case([8] + [9] * 99)))
    t.append(h.stress(h.case([rng.randint(1, 9)] + [rng.randint(0, 9) for _ in range(99)])))
    return t
