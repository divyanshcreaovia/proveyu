def generate(rng, h):
    def num(n):
        if n == 1:
            return str(rng.randint(0, 9))
        return str(rng.randint(1, 9)) + h.word(rng, n - 1, "0123456789")

    hand = [("0", "0"), ("0", "12345"), ("1", "1"), ("1", "987654321"), ("9", "9"), ("99", "99"), ("10", "10"),
            ("100", "1000"), ("123", "456"), ("999999999", "999999999"), ("2147483647", "2147483647"),
            ("5", "2"), ("25", "4"), ("101", "0")]
    tests = [h.case(a, b) for a, b in hand]
    for _ in range(25):
        tests.append(h.case(num(rng.randint(1, 8)), num(rng.randint(1, 8))))
    for _ in range(14):
        tests.append(h.case(num(rng.randint(10, 200)), num(rng.randint(1, 200))))
    tests.append(h.case("1" + "0" * 199, "1" + "0" * 199))
    tests.append(h.stress(h.case("9" * 200, "9" * 200)))
    tests.append(h.stress(h.case(num(200), num(200))))
    tests.append(h.stress(h.case("9" * 200, "0")))
    return tests
