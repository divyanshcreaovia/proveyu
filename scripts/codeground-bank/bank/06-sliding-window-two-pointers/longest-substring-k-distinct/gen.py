def generate(rng, h):
    N = 10 ** 5
    A = "abcdefghijklmnopqrstuvwxyz"
    tests = [h.case("a", 1), h.case("eceba", 2), h.case("aa", 1), h.case("abc", 1), h.case("abc", 26), h.case(A, 26), h.case(A, 25),
             h.case("aabbcc", 1), h.case("aabbcc", 2), h.case("aabbcc", 3), h.case("abaccc", 2), h.case("zzzzz", 3), h.case("abacabad", 3)]
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, A[:rng.randint(1, 5)]), rng.randint(1, 5)))
    for _ in range(10):
        n = rng.randint(100, 300)
        tests.append(h.case(h.word(rng, n, A[:rng.randint(2, 26)]), rng.randint(1, 26)))
    tests.append(h.stress(h.case(h.word(rng, N, A), 26)))
    tests.append(h.stress(h.case("a" * N, 1)))
    tests.append(h.stress(h.case(h.word(rng, N, A[:13]), 12)))
    tests.append(h.stress(h.case("".join(rng.choice("ab") * rng.randint(1, 50) for _ in range(5000))[:N - 1] + "c", 2)))
    return tests
