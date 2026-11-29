LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"


def sentence(rng, h, total, maxw=8, alphabet=LETTERS):
    words, size = [], 0
    while True:
        w = h.word(rng, rng.randint(1, maxw), alphabet)
        if size + len(w) + (1 if words else 0) > total:
            break
        size += len(w) + (1 if words else 0)
        words.append(w)
    return " ".join(words) if words else h.word(rng, total, alphabet)


def generate(rng, h):
    tests = ["a", "A", "Z", "ab", "AB", "aB", "Ab", "a b", "A B", "ABC DEF", "hello", "HeLLo WoRLD", "i am here", "x y z w",
             "already Title Case", "ALLCAPS"]
    tests = [h.case(s) for s in tests]
    for _ in range(35):
        tests.append(h.case(sentence(rng, h, rng.randint(1, 12), 4)))
    for _ in range(12):
        tests.append(h.case(sentence(rng, h, rng.randint(50, 2000))))
    tests.append(h.stress(h.case(sentence(rng, h, 10 ** 5))))
    tests.append(h.stress(h.case(" ".join(["a"] * 50000))))
    tests.append(h.stress(h.case(h.word(rng, 10 ** 5, LETTERS))))
    return tests
