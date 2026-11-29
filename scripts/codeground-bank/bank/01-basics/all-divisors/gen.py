def _prime(n):
    if n < 2:
        return False
    i = 2
    while i * i <= n:
        if n % i == 0:
            return False
        i += 1
    return True


def generate(rng, h):
    tests = [h.case(v) for v in (2, 4, 6, 9, 16, 30, 49, 64, 97, 360, 1024, 5040, 65536, 999950884, 735134400,
                                  536870912, 999999999, 999983 * 2, 31607 * 31627)]
    for _ in range(14):
        tests.append(h.case(rng.randint(1, 300)))
    for _ in range(10):
        tests.append(h.case(rng.randint(1000, 10 ** 6)))
    for _ in range(10):
        tests.append(h.case(rng.randint(1, 10 ** 9)))
    sq = rng.randint(20000, 31622)
    tests.append(h.case(sq * sq))
    big = 999999000
    while not _prime(big):
        big += 1
    half = 499999000
    while not _prime(half):
        half += 1
    # a loop over 1..n takes ~10^9 steps on each of these
    tests.append(h.stress(h.case(big)))
    tests.append(h.stress(h.case(2 * half)))
    tests.append(h.stress(h.case(997920000)))
    return tests
