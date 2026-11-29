def _prime(n):
    if n < 2:
        return False
    i = 2
    while i * i <= n:
        if n % i == 0:
            return False
        i += 1
    return True


def _prime_near(n, step):
    while not _prime(n):
        n += step
    return n


def generate(rng, h):
    mx = h.INT_MAX
    tests = [h.case(v) for v in (3, 5, 6, 9, 11, 25, 27, 121, 561, 1105, 7919, 7917, 65537, 65536, 2147483646,
                                  2147483629, 2147483587, 46337 * 46337, 46337 * 46327, 2147483647 - 2, 1 << 30)]
    for _ in range(14):
        tests.append(h.case(rng.randint(1, 200)))
    for _ in range(10):
        tests.append(h.case(rng.randint(1, mx)))
    for _ in range(8):
        tests.append(h.case(_prime_near(rng.randint(10 ** 6, 10 ** 9), 1)))
    for _ in range(6):
        p, q = _prime_near(rng.randint(30000, 46000), 1), _prime_near(rng.randint(30000, 46000), 1)
        tests.append(h.case(p * q))
    # large primes: a loop to n (instead of sqrt(n)) runs ~2 * 10^9 steps on each
    for _ in range(3):
        tests.append(h.stress(h.case(_prime_near(rng.randint(2 * 10 ** 9, 2140000000), 1))))
    tests.append(h.stress(h.case(2147483629)))
    return tests
