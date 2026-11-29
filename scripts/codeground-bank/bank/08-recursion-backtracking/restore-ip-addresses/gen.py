def generate(rng, h):
    fixed = ["0", "1", "12", "123", "1234", "0000", "00000", "255255255255", "256256256256", "25525511135", "1111",
             "010010", "101023", "000256", "100100100100", "1921680", "99999999999999999999", "12345678901234567890",
             "2552552552555", "199199199199", "3000", "30000", "123456789012", "0100", "1000000"]
    tests = [h.case(s) for s in fixed]
    for _ in range(40):
        n = rng.choice([4, 5, 6, 7, 8, 9, 10, 11, 12, rng.randint(1, 20)])
        alphabet = rng.choice(["0123456789", "0125", "012", "1259"])
        tests.append(h.case(h.word(rng, n, alphabet)))
    tests.append(h.stress(h.case("111111111111")))
    tests.append(h.stress(h.case("11111111")))
    tests.append(h.stress(h.case("12212212212121212121")))
    return tests
