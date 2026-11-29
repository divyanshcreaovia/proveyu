def mix(rng, a, b):
    out, i, j = [], 0, 0
    while i < len(a) or j < len(b):
        if j == len(b) or (i < len(a) and rng.random() < 0.5):
            out.append(a[i])
            i += 1
        else:
            out.append(b[j])
            j += 1
    return "".join(out)


def spoil(rng, s):
    s = list(s)
    if len(s) >= 2 and rng.random() < 0.7:
        k = rng.randrange(len(s) - 1)
        s[k], s[k + 1] = s[k + 1], s[k]
    elif s:
        k = rng.randrange(len(s))
        s[k] = "a" if s[k] != "a" else "b"
    return "".join(s)


def generate(rng, h):
    tests = [h.case(a, b, c) for a, b, c in [
        ("", "", ""), ("", "", "a"), ("a", "", "a"), ("", "b", "b"), ("a", "b", "ab"), ("a", "b", "ba"), ("a", "b", "aa"),
        ("aabcc", "dbbca", "aadbbcbcac"), ("aabcc", "dbbca", "aadbbbaccc"), ("abc", "def", "abcdef"),
        ("abc", "def", "abdecfx"), ("ab", "ab", "abab"), ("ab", "ab", "aabb"), ("ab", "ab", "abba"),
        ("a" * 100, "", "a" * 100), ("", "b" * 100, "b" * 100), ("a" * 100, "a" * 100, "a" * 200)]]
    for _ in range(30):
        alpha = rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"])
        a, b = h.word(rng, rng.randint(0, 7), alpha), h.word(rng, rng.randint(0, 7), alpha)
        c = mix(rng, a, b)
        r = rng.random()
        if r < 0.4:
            c = spoil(rng, c)
        elif r < 0.5:
            c = c[:-1] if c and rng.random() < 0.5 else c + rng.choice(alpha)
        tests.append(h.case(a, b, c))
    for _ in range(12):
        alpha = rng.choice(["ab", "abc"])
        a, b = h.word(rng, rng.randint(20, 100), alpha), h.word(rng, rng.randint(20, 100), alpha)
        c = mix(rng, a, b)
        if rng.random() < 0.5:
            c = spoil(rng, c)
        tests.append(h.case(a, b, c))
    # the longest strings with no interleaving: the plain recursion follows about C(200, 100) ways to split s3
    tests.append(h.stress(h.case("a" * 100, "a" * 100, "a" * 199 + "b")))
    tests.append(h.stress(h.case("ab" * 50, "ab" * 50, "ab" * 99 + "ba")))
    a, b = h.word(rng, 100, "ab"), h.word(rng, 100, "ab")
    tests.append(h.stress(h.case(a, b, spoil(rng, mix(rng, a, b)))))
    tests.append(h.stress(h.case(a, b, mix(rng, a, b))))
    return tests
