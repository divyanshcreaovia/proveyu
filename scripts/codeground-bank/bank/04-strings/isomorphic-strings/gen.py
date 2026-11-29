CHARS = "".join(chr(c) for c in range(33, 127))


def iso_pair(rng, h, n, k, kind):
    """kind: iso (true), merge (two characters of s map to one of t), split (one character of s maps to two of t)."""
    src = rng.sample(CHARS, k)
    s = [rng.choice(src) for _ in range(n)]
    image = dict(zip(src, rng.sample(CHARS, k)))
    t = [image[c] for c in s]
    if kind == "merge" and len(set(s)) >= 2:
        a, b = rng.sample(sorted(set(s)), 2)
        t = [image[a] if c == b else x for c, x in zip(s, t)]
    elif kind == "split":
        counts = {}
        for c in s:
            counts[c] = counts.get(c, 0) + 1
        positions = [i for i, c in enumerate(s) if counts[c] >= 2]
        if positions:
            i = rng.choice(positions)
            unused = [c for c in CHARS if c not in set(t)] or [c for c in CHARS if c != t[i]]
            t[i] = rng.choice(unused)
    return "".join(s), "".join(t)


def generate(rng, h):
    pairs = [("a", "b"), ("a", "a"), ("ab", "aa"), ("aa", "ab"), ("ab", "ba"), ("ab", "cd"), ("abab", "baba"), ("abc", "xyz"),
             ("aab", "xxy"), ("aab", "xyy"), ("abcabc", "xyzxyz"), ("abcabc", "xyzxyx"), ("13", "42"), ("!!?", "aab"),
             ("{}{}", "()()"), ("abba", "abab"), ("ccd", "ccd"), ("aZ", "Za")]
    tests = [h.case(s, t) for s, t in pairs]
    for kind in ("iso", "merge", "split") * 12:
        n = rng.randint(2, 10)
        tests.append(h.case(*iso_pair(rng, h, n, rng.randint(1, min(n, 4)), kind)))
    for kind in ("iso", "merge", "split") * 3:
        tests.append(h.case(*iso_pair(rng, h, rng.randint(100, 3000), rng.randint(5, 94), kind)))
    n = 5 * 10 ** 4
    s, t = iso_pair(rng, h, n, 94, "iso")
    tests.append(h.stress(h.case(s, t)))
    image = dict(zip(s, t))
    other = next(c for c in image if c != s[-1])
    tests.append(h.stress(h.case(s, t[:-1] + image[other])))  # the last character breaks the one-to-one rule
    tests.append(h.stress(h.case("ab" * (n // 2), "c" * n)))
    tests.append(h.stress(h.case("a" * n, "b" * n)))
    return tests
