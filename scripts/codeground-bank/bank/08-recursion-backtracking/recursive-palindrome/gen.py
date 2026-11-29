def generate(rng, h):
    def pal(n, alphabet="abcdefghijklmnopqrstuvwxyz"):
        half = h.word(rng, n // 2, alphabet)
        mid = h.word(rng, n % 2, alphabet)
        return half + mid + half[::-1]

    def broken(s, i):
        c = "b" if s[i] == "a" else "a"
        return s[:i] + c + s[i + 1:]

    words = ["z", "aa", "aba", "abb", "baa", "abab", "racecar", "racecars", "noon", "nooon", "abcba", "abccba",
             "abcdba", "zzzzzzzzzz", "zzzzzyzzzz", "abcdefghijklmnopqrstuvwxyz"]
    for n in range(2, 12):
        s = pal(n, "ab")
        words.append(s)
        words.append(broken(s, rng.randrange(n)))
    for _ in range(12):
        words.append(h.word(rng, rng.randint(1, 10), "abc"))
    for _ in range(10):
        n = rng.randint(20, 1000)
        s = pal(n)
        words.append(s)
        words.append(broken(s, rng.choice([0, n - 1, n // 2, rng.randrange(n)])))
    big = pal(1000)
    words.append(broken(big, 0))
    tests = [h.case(w) for w in words]
    tests.append(h.stress(h.case("a" * 1000)))
    tests.append(h.stress(h.case(pal(1000))))
    tests.append(h.stress(h.case(broken("a" * 1000, 500))))
    tests.append(h.stress(h.case(pal(999))))
    return tests
