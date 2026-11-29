def generate(rng, h):
    pairs = [(2, 1), (2, 3), (2, 17), (2, 18), (9, 45), (9, 44), (9, 46), (9, 60), (8, 36), (8, 44), (8, 45),
             (3, 6), (3, 24), (3, 25), (3, 7), (3, 9), (5, 15), (5, 35), (5, 36), (6, 21), (6, 39), (2, 10), (3, 15)]
    seen = set(pairs)
    while len(pairs) < 70:
        k = rng.randint(2, 9)
        lo, hi = k * (k + 1) // 2, 45 - (9 - k) * (10 - k) // 2
        n = rng.randint(lo, hi) if rng.random() < 0.8 else rng.randint(1, 60)
        if (k, n) not in seen:
            seen.add((k, n))
            pairs.append((k, n))
    tests = [h.case(k, n) for k, n in pairs]
    # the most combinations: 4 or 5 numbers adding up to the middle of their range
    for k, n in ((4, 20), (5, 25), (4, 19)):
        tests.append(h.stress(h.case(k, n)))
    return tests
