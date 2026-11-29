def generate(rng, h):
    tests = [h.case(a, b) for a, b in ((1, 30000), (30000, 1), (6, 6), (4, 8), (8, 4), (17, 1), (2, 3), (1024, 768),
                                       (29999, 30000), (15015, 30030), (28561, 13), (12, 30000), (21, 6), (100, 75))]
    for _ in range(18):
        tests.append(h.case(rng.randint(1, 50), rng.randint(1, 50)))
    for _ in range(10):
        g = rng.randint(1, 200)
        tests.append(h.case(g * rng.randint(1, 30000 // g), g * rng.randint(1, 30000 // g)))
    for _ in range(10):
        tests.append(h.case(rng.randint(1, 30000), rng.randint(1, 30000)))
    tests.append(h.stress(h.case(29989, 29983)))  # coprime: lcm close to 9 x 10^8
    tests.append(h.stress(h.case(29997, 29998)))
    return tests
