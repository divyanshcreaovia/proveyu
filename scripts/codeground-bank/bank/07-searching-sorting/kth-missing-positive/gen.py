def generate(rng, h):
    full = list(range(1, 1001))
    tests = [h.case([1], 1), h.case([2], 1), h.case([1, 2, 3, 4], 2), h.case([2, 3, 4, 7, 11], 5), h.case([1000], 1),
             h.case([1000], 999), h.case([1000], 1000), h.case([1, 1000], 998), h.case([1, 1000], 999),
             h.case(full, 1), h.case([5, 6, 7], 4), h.case([5, 6, 7], 5)]
    for _ in range(30):
        n = rng.randint(1, 10)
        top = rng.choice([15, 30, 1000])
        tests.append(h.case(h.sorted_ints(rng, n, 1, top, unique=True), rng.randint(1, rng.choice([5, 20, 1000]))))
    for _ in range(8):
        n = rng.randint(50, 999)
        tests.append(h.case(h.sorted_ints(rng, n, 1, 1000, unique=True), rng.randint(1, 1000)))
    tests.append(h.stress(h.case(full, 1000)))
    tests.append(h.stress(h.case(full[:500] + full[501:], 1000)))
    tests.append(h.stress(h.case(h.sorted_ints(rng, 1000, 1, 1000, unique=True)[1:], 1)))
    return tests
