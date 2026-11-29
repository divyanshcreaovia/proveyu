PRINTABLE = "".join(chr(c) for c in range(32, 127))


def text(rng, h, n, alphabet=PRINTABLE):
    s = h.word(rng, n, alphabet)
    if s[0] == " ":
        s = "x" + s[1:]
    if s[-1] == " ":
        s = s[:-1] + "y"
    return s


def generate(rng, h):
    tests = ["a", "E", "z", "aeiou", "AEIOUaeiou", "bcdfg", "yYyY", "The quick brown fox jumps over the lazy dog", "12345!",
             "uOiEa", "Queue", "a e i o u", "AbCdEfGhIjKlMnOpQrStUvWxYz", "?"]
    tests = [h.case(s) for s in tests]
    for _ in range(35):
        tests.append(h.case(text(rng, h, rng.randint(1, 10), rng.choice([PRINTABLE, "aeiouAEIOUbcxyz ", "abcdeE"]))))
    for _ in range(12):
        tests.append(h.case(text(rng, h, rng.randint(50, 2000))))
    tests.append(h.stress(h.case(text(rng, h, 10 ** 5))))
    tests.append(h.stress(h.case("aEiOu" * (2 * 10 ** 4))))
    tests.append(h.stress(h.case(text(rng, h, 10 ** 5, "bcdfghjklmnpqrstvwxyzBCDFG0123456789"))))
    return tests
