ARM = [1, 2, 3, 4, 7, 8, 9, 371, 1634, 8208, 92727, 93084, 548834, 1741725, 4210818, 9800817, 9926315, 24678050,
       24678051, 88593477, 146511208, 472335975, 534494836, 912985153]


def generate(rng, h):
    tests = [h.case(v) for v in ARM]
    # near misses, 10 digits, and 9 nines (9 x 9^9 is above 2^31)
    tests += [h.case(v) for v in (10, 100, 152, 1633, 24678052, 912985152, 1000000000, 999999999, 99, 11, 9475)]
    for _ in range(8):
        tests.append(h.case(rng.randint(10, 9999)))
    for _ in range(8):
        tests.append(h.case(rng.randint(10 ** 4, 10 ** 9)))
    tests.append(h.stress(h.case(999999998)))
    tests.append(h.stress(h.case(987654321)))
    return tests
