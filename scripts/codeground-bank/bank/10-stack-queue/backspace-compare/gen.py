def _typed(rng, n, alphabet, p_hash):
    return "".join("#" if rng.random() < p_hash else rng.choice(alphabet) for _ in range(n))


def _final(s):
    out = []
    for c in s:
        if c == "#":
            if out:
                out.pop()
        else:
            out.append(c)
    return "".join(out)


def _same_as(rng, target, n_extra, alphabet):
    # another way of typing the same final text: insert letters that are deleted again
    out = []
    for c in target:
        for _ in range(rng.randint(0, 1) if n_extra > 0 else 0):
            k = rng.randint(1, 3)
            out.append(rng.choice(alphabet) * k + "#" * k)
            n_extra -= 1
        out.append(c)
    if rng.random() < 0.5:
        out.insert(0, "#" * rng.randint(1, 3))
    return "".join(out)


def generate(rng, h):
    tests = [h.case(a, b) for a, b in [("a", "a"), ("a", "b"), ("#", "#"), ("#", "a#"), ("a#", "b"), ("ab", "ba"),
                                       ("abc#", "ab"), ("a#b#c#", "##"), ("y#fo##f", "y#f#o##f"), ("bxj##tw", "bxo#j##tw"),
                                       ("bbbextm", "bbb#extm"), ("a##b", "#b"), ("ab#", "a#b"), ("z" * 10, "z" * 11 + "#")]]
    for _ in range(26):
        n = rng.randint(1, 10)
        a = _typed(rng, n, "abc", rng.choice([0.2, 0.4]))
        if rng.random() < 0.5:
            b = _same_as(rng, _final(a), rng.randint(0, 3), "abc") or "#"
        else:
            b = _typed(rng, rng.randint(1, 10), "abc", 0.3)
        tests.append(h.case(a, b))
    for _ in range(8):
        a = _typed(rng, rng.randint(100, 3000), "ab", 0.3)
        b = _same_as(rng, _final(a), 50, "ab") if rng.random() < 0.6 else _typed(rng, len(a), "ab", 0.3)
        tests.append(h.case(a, b or "#"))
    n = 10 ** 5
    half = n // 2
    tests.append(h.stress(h.case("a" * half + "#" * half, "#" * n)))
    word = h.word(rng, half, "ab")
    tests.append(h.stress(h.case("a" * half + word, word + "b" * (half - 1) + "a")))
    s = "".join(c + "x#" for c in h.word(rng, n // 3, "ab"))
    tests.append(h.stress(h.case(s, _final(s)[:-1] + ("a" if _final(s)[-1] == "b" else "b"))))
    return tests
