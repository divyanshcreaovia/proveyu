LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"


def spaced(rng, h, words, maxgap, lead, trail):
    out = " " * lead
    for i, w in enumerate(words):
        if i:
            out += " " * rng.randint(1, maxgap)
        out += w
    return out + " " * trail


def generate(rng, h):
    tests = ["a", "Z", "a ", " a", "  a  ", "ab cd", "ab c", "a bc", "abc   ", "x" * 30, " " * 20 + "y", "Hello World again",
             "one two three  ", "luffy is still joyboy"]
    tests = [h.case(s) for s in tests]
    for _ in range(36):
        words = [h.word(rng, rng.randint(1, 5), rng.choice(["ab", LETTERS])) for _ in range(rng.randint(1, 4))]
        tests.append(h.case(spaced(rng, h, words, 3, rng.randint(0, 2), rng.randint(0, 3))))
    for _ in range(8):
        words = [h.word(rng, rng.randint(1, 12), LETTERS) for _ in range(rng.randint(10, 500))]
        tests.append(h.case(spaced(rng, h, words, 4, rng.randint(0, 5), rng.randint(0, 50))))
    n = 10 ** 4
    tests.append(h.stress(h.case("a" + " " * (n - 1))))
    tests.append(h.stress(h.case(h.word(rng, n, LETTERS))))
    tests.append(h.stress(h.case(" " * (n - 1) + "b")))
    tests.append(h.stress(h.case(spaced(rng, h, ["ab"] * 3000, 2, 0, 0)[:n - 3].rstrip() + " " * 3)))
    return tests
