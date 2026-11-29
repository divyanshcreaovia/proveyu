def _prime(n):
    if n < 2:
        return False
    i = 2
    while i * i <= n:
        if n % i == 0:
            return False
        i += 1
    return True


def _prime_near(n):
    while not _prime(n):
        n += 1
    return n


def generate(rng, h):
    tests = [h.case(v) for v in (3, 4, 8, 9, 10, 30, 49, 64, 210, 1024, 9699690, 536870912, 387420489, 999999999,
                                 223092870, 735134400, 31607 * 31627, 2 * 499999993, 46327 * 21557, 999983 * 997)]
    small = [p for p in range(2, 200) if _prime(p)]
    for _ in range(14):
        tests.append(h.case(rng.randint(2, 500)))
    for _ in range(12):  # many small factors
        n = 1
        while True:
            p = rng.choice(small)
            if n * p > 10 ** 9:
                break
            n *= p
            if rng.random() < 0.08:
                break
        tests.append(h.case(max(n, 2)))
    for _ in range(8):
        tests.append(h.case(rng.randint(2, 10 ** 9)))
    for _ in range(4):
        p = _prime_near(rng.randint(10 ** 4, 31622))
        tests.append(h.case(p * p))
    # a large prime factor: dividing by every i up to it (instead of up to sqrt) takes ~10^9 steps
    tests.append(h.stress(h.case(_prime_near(999990000))))
    tests.append(h.stress(h.case(2 * _prime_near(499990000))))
    tests.append(h.stress(h.case(_prime_near(31600) * _prime_near(31400))))
    tests.append(h.stress(h.case(_prime_near(998000000))))
    return tests
