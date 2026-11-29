WORDCHARS = "".join(chr(c) for c in range(33, 127))


def sentence(rng, h, total, maxw=8, alphabet="abcdefghijklmnopqrstuvwxyz"):
    words, size = [], 0
    while True:
        w = h.word(rng, rng.randint(1, maxw), alphabet)
        if size + len(w) + (1 if words else 0) > total:
            break
        size += len(w) + (1 if words else 0)
        words.append(w)
    return " ".join(words) if words else h.word(rng, total, alphabet)


def generate(rng, h):
    tests = ["a", "Z", "ab", "a a", "ab ba", "Hello, world!", "x y", "same same same", "1 22 333 4444", "first second third",
             "!@# $%^", "C++ is fun", "a bb a", "end. The"]
    tests = [h.case(s) for s in tests]
    for _ in range(30):
        tests.append(h.case(sentence(rng, h, rng.randint(1, 12), 4, rng.choice(["ab", "abcdefghijklmnopqrstuvwxyz", WORDCHARS]))))
    for _ in range(12):
        tests.append(h.case(sentence(rng, h, rng.randint(50, 2000), 10, WORDCHARS)))
    tests.append(h.stress(h.case(sentence(rng, h, 10 ** 5))))
    tests.append(h.stress(h.case(" ".join(str(i % 10) for i in range(50000)))))
    tests.append(h.stress(h.case(h.word(rng, 10 ** 5, WORDCHARS))))
    return tests
