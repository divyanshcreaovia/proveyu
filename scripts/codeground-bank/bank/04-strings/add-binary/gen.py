def binary(rng, h, n):
    return "0" if n == 0 else "1" + h.word(rng, n - 1, "01")


def generate(rng, h):
    pairs = [("0", "0"), ("0", "1"), ("1", "0"), ("1", "1"), ("11", "1"), ("1", "111"), ("1010", "1011"), ("1111", "1111"),
             ("100", "100"), ("101", "0"), ("1", "11111111"), ("1000000", "1"), ("10", "10")]
    tests = [h.case(a, b) for a, b in pairs]
    for _ in range(38):
        tests.append(h.case(binary(rng, h, rng.randint(0, 10)), binary(rng, h, rng.randint(0, 10))))
    for _ in range(8):
        tests.append(h.case(binary(rng, h, rng.randint(50, 3000)), binary(rng, h, rng.randint(1, 3000))))
    n = 10 ** 4
    tests.append(h.stress(h.case("1" * n, "1")))
    tests.append(h.stress(h.case("1" * n, "1" * n)))
    tests.append(h.stress(h.case(binary(rng, h, n), binary(rng, h, n))))
    tests.append(h.stress(h.case("1", "1" + "0" * (n - 1))))
    return tests
