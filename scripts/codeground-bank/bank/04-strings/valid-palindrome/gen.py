ALNUM = "abcdefghijklmnopqrstuvwxyz0123456789"
NOISE = " ,.:;!?'-_\"()[]@#"


def noisy(rng, core, p_noise):
    """Random case on letters and random non-alphanumeric characters between them."""
    out = []
    for c in core:
        while rng.random() < p_noise:
            out.append(rng.choice(NOISE))
        out.append(c.upper() if rng.random() < 0.5 else c)
    while rng.random() < p_noise:
        out.append(rng.choice(NOISE))
    s = "".join(out).strip()
    return s if s else "."


def pal(rng, h, n, alphabet=ALNUM):
    half = h.word(rng, n // 2, alphabet)
    mid = h.word(rng, n % 2, alphabet)
    return half + mid + half[::-1]


def broken(rng, h, n, alphabet=ALNUM):
    p = list(pal(rng, h, max(n, 2), alphabet))
    i = rng.randrange(len(p) // 2)
    p[i] = rng.choice([c for c in alphabet if c != p[len(p) - 1 - i]])
    return "".join(p)


def generate(rng, h):
    tests = ["a", "Z", "7", ".", "!!", "aA", "ab", "a1", "1a1", "0P0", "Aa", ",a,", "Was it a car or a cat I saw?", "Madam, I'm Adam",
             "12321", "12341", "ab@ba", "a b c b a", "abcCBA", "aB:Ba?", "race car", "x_y_x"]
    tests = [h.case(s) for s in tests]
    for _ in range(18):
        tests.append(h.case(noisy(rng, pal(rng, h, rng.randint(1, 8), "ab1"), 0.3)))
    for _ in range(14):
        tests.append(h.case(noisy(rng, broken(rng, h, rng.randint(2, 8), "ab1"), 0.3)))
    for _ in range(5):
        tests.append(h.case(noisy(rng, h.word(rng, rng.randint(1, 8), "ab"), 0.3)))
    for _ in range(5):
        tests.append(h.case(noisy(rng, pal(rng, h, rng.randint(100, 3000)), 0.2)))
    for _ in range(5):
        tests.append(h.case(noisy(rng, broken(rng, h, rng.randint(100, 3000)), 0.2)))
    tests.append(h.stress(h.case(noisy(rng, pal(rng, h, 160000), 0.1))))
    tests.append(h.stress(h.case("a" * 99999 + "b" + "a" * 100000)))
    tests.append(h.stress(h.case("Ab" * 49999 + "A" + "," * 100001)))
    return tests
