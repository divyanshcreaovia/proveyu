def _pal(rng, digits):
    half = [rng.randint(1, 9)] + [rng.randint(0, 9) for _ in range((digits + 1) // 2 - 1)]
    full = half + half[:digits // 2][::-1]
    return int("".join(map(str, full)))


def generate(rng, h):
    tests = [h.case(v) for v in (1, 9, 11, 22, 101, 1001, 1221, 123, 1000, 100001, 1000000001, 2147447412, 2147483647,
                                 -2147483648, -1, -11, 1999999991, 1234567899, 2000000002, 1200000021, 1000000002)]
    for d in range(2, 11):
        p = _pal(rng, d)
        if p <= h.INT_MAX:
            tests.append(h.case(p))
            tests.append(h.case(p + 10 ** (d // 2)))  # one middle digit changed (or carried): not a palindrome
    for _ in range(10):
        tests.append(h.case(rng.randint(0, 99999)))
    for _ in range(8):
        tests.append(h.case(rng.randint(h.INT_MIN, h.INT_MAX)))
    tests.append(h.stress(h.case(2147117412)))
    tests.append(h.stress(h.case(1987667891)))
    return tests
