def generate(rng, h):
    def num(n, digits="0123456789"):
        if n == 1:
            return rng.choice(digits)
        return rng.choice(digits.replace("0", "") or "1") + h.word(rng, n - 1, digits)

    tests = [h.case("0", 0), h.case("0", 1), h.case("9", 0), h.case("1432219", 3), h.case("10200", 1), h.case("10", 2),
             h.case("10", 1), h.case("100000", 1), h.case("123456789", 3), h.case("987654321", 3), h.case("11111", 2),
             h.case("112", 1), h.case("1000020", 2), h.case("21", 1), h.case("12345", 5), h.case("54321", 0)]
    for _ in range(34):
        n = rng.randint(1, 10)
        tests.append(h.case(num(n, rng.choice(["0123456789", "019", "01", "56789"])), rng.randint(0, n)))
    for _ in range(8):
        n = rng.randint(100, 3000)
        tests.append(h.case(num(n, rng.choice(["0123456789", "09"])), rng.randint(0, n)))
    n = 10**5
    tests.append(h.stress(h.case("".join(sorted(num(n, "123456789"))), n // 2)))   # non-decreasing: nothing to pop until the end
    tests.append(h.stress(h.case(num(n), n // 3)))
    tests.append(h.stress(h.case("1" + "0" * (n - 2) + "9", 1)))
    tests.append(h.stress(h.case("".join(sorted(num(n, "123456789"), reverse=True)), n - 1)))
    return tests
