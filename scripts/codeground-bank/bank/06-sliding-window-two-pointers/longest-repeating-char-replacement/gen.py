def generate(rng, h):
    N = 10 ** 5
    tests = [h.case("A", 1), h.case("B", 0), h.case("ABAB", 2), h.case("AABABBA", 1), h.case("ABCDE", 0), h.case("ABCDE", 5),
             h.case("AAAA", 0), h.case("AAAA", 4), h.case("ABBB", 0), h.case("BBBA", 1), h.case("ABCABCABC", 2),
             h.case("ZYXWVUTSRQPONMLKJIHGFEDCBA", 3), h.case("AB", 1)]
    for _ in range(30):
        n = rng.randint(1, 10)
        s = h.word(rng, n, "ABCD"[:rng.randint(1, 4)])
        tests.append(h.case(s, rng.randint(0, n)))
    for _ in range(10):
        n = rng.randint(100, 500)
        s = h.word(rng, n, "ABCDEFGHIJKLMNOPQRSTUVWXYZ"[:rng.randint(2, 26)])
        tests.append(h.case(s, rng.randint(0, n // 4)))
    tests.append(h.stress(h.case("A" * N, 0)))
    tests.append(h.stress(h.case(h.word(rng, N, "AB"), N // 3)))
    tests.append(h.stress(h.case(h.word(rng, N, "ABCDEFGHIJKLMNOPQRSTUVWXYZ"), 50)))
    tests.append(h.stress(h.case(h.word(rng, N, "ABCDEFGHIJKLMNOPQRSTUVWXYZ"), N)))
    return tests
