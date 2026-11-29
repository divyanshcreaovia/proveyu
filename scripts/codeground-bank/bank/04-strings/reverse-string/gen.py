PRINTABLE = "".join(chr(c) for c in range(32, 127))


def text(rng, h, n, alphabet=PRINTABLE):
    s = h.word(rng, n, alphabet)
    if s[0] == " ":
        s = "x" + s[1:]
    if s[-1] == " ":
        s = s[:-1] + "y"
    return s


def generate(rng, h):
    tests = ["Z", "!", "ab", "aa", "a b", "abc", "abba", "Hello, World!", "  lead", "12 34 56", "~`!@#$%^&*()_+-=[]{}|;':\",./<>?\\",
             "A man a plan", "x" * 50, "ab" * 25]
    tests = [h.case(s) for s in tests]
    for _ in range(35):
        tests.append(h.case(text(rng, h, rng.randint(1, 10))))
    for _ in range(12):
        tests.append(h.case(text(rng, h, rng.randint(50, 2000))))
    tests.append(h.stress(h.case(text(rng, h, 10 ** 5))))
    tests.append(h.stress(h.case(h.word(rng, 10 ** 5, "ab"))))
    tests.append(h.stress(h.case(text(rng, h, 10 ** 5, "abcdefghij  "))))
    return tests
