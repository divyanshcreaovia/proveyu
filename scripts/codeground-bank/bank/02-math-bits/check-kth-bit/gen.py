def generate(rng, h):
    M = h.INT_MAX
    tests = [h.case(0, 0), h.case(0, 30), h.case(1, 0), h.case(1, 1), h.case(M, 0), h.case(M, 15), h.case(2, 0), h.case(2, 1),
             h.case(3, 2), h.case(1 << 29, 29), h.case(1 << 29, 30), h.case(1 << 29, 28), h.case(1431655765, 0),
             h.case(1431655765, 1), h.case(715827882, 29), h.case(715827882, 30)]
    for k in (4, 9, 17, 23):
        tests.append(h.case(1 << k, k))
        tests.append(h.case((1 << k) - 1, k))
    for _ in range(14):
        tests.append(h.case(rng.randint(0, 255), rng.randint(0, 8)))
    for _ in range(16):
        tests.append(h.case(rng.randint(0, M), rng.randint(0, 30)))
    # the top bit, where 1 << 31 or a signed shift would go wrong
    for n in (M, 1 << 30, (1 << 30) - 1, M - (1 << 30)):
        tests.append(h.stress(h.case(n, 30 if n != M else 29)))
    return tests
