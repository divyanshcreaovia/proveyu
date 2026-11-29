def generate(rng, h):
    letters = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    tests = [h.case("A", 1), h.case("A", 1000), h.case("AB", 1), h.case("AB", 2), h.case("ABC", 2), h.case("ABCD", 2),
             h.case("ABCDE", 4), h.case("ABCDEFG", 3), h.case("abcdefghijklmnopqrstuvwxyz", 5),
             h.case("abcdefghijklmnopqrstuvwxyz", 26), h.case("abcdefghijklmnopqrstuvwxyz", 25),
             h.case("PAYPALISHIRING", 1), h.case("PAYPALISHIRING", 14), h.case("PAYPALISHIRING", 13)]
    for _ in range(25):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, letters), rng.randint(1, n + 2)))
    for _ in range(12):
        n = rng.randint(50, 1000)
        tests.append(h.case(h.word(rng, n, letters), rng.choice([2, 3, rng.randint(1, 40), rng.randint(1, n)])))
    tests.append(h.stress(h.case(h.word(rng, 1000, letters), 1000)))
    tests.append(h.stress(h.case(h.word(rng, 1000, letters), 2)))
    tests.append(h.stress(h.case(h.word(rng, 1000, letters), 37)))
    return tests
