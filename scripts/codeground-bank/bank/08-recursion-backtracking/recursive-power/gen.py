def generate(rng, h):
    pairs = [(0, 0), (0, 1), (0, 15), (1, 0), (1, 7), (-1, 15), (-1, 14), (-1, 0), (10, 0), (10, 1), (-10, 1),
             (-10, 14), (2, 15), (-2, 15), (3, 15), (-3, 15), (9, 15), (-9, 14), (5, 0), (-3, 7), (2, 1), (0, 7)]
    seen = set(pairs)
    while len(pairs) < 70:
        p = (rng.randint(-10, 10), rng.randint(0, 15))
        if p not in seen:
            seen.add(p)
            pairs.append(p)
    tests = [h.case(a, b) for a, b in pairs]
    for a, b in ((10, 15), (-10, 15), (-9, 15)):
        tests.append(h.stress(h.case(a, b)))
    return tests
