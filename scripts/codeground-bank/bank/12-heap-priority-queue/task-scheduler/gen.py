import string


def generate(rng, h):
    U = string.ascii_uppercase
    tests = [h.case("A", 0), h.case("A", 100), h.case("AAABBB", 2), h.case("AAABBB", 0), h.case("AAAAAABCDEFG", 2),
             h.case("ABCDEFG", 100), h.case("AAAA", 3), h.case("ABABAB", 1), h.case("AAABBBCCC", 2), h.case(U, 25),
             h.case(U, 26), h.case("AAAB", 100)]
    for _ in range(26):
        m = rng.randint(1, 10)
        tests.append(h.case(h.word(rng, m, U[:rng.randint(1, 4)]), rng.randint(0, 5)))
    for _ in range(12):
        m = rng.randint(100, 3000)
        tests.append(h.case(h.word(rng, m, U[:rng.choice([2, 5, 26])]), rng.randint(0, 100)))
    tests.append(h.stress(h.case("A" * 10**4, 100)))
    tests.append(h.stress(h.case(h.word(rng, 10**4, U), 100)))
    tests.append(h.stress(h.case("".join(c * 384 for c in U)[:10**4], 30)))
    return tests
