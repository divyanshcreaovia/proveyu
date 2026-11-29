LIMIT = 2 ** 31


def count(s, t):
    m = len(t)
    where = {}
    for j in range(m - 1, -1, -1):
        where.setdefault(t[j], []).append(j)
    dp = [1] + [0] * m
    for c in s:
        for j in where.get(c, ()):
            dp[j + 1] += dp[j]
    return dp[m]


def subseq(rng, s, k):
    idx = sorted(rng.sample(range(len(s)), k))
    return "".join(s[i] for i in idx)


def generate(rng, h):
    tests = [h.case("a", "a"), h.case("a", "b"), h.case("a", "aa"), h.case("rabbbit", "rabbit"), h.case("babgbag", "bag"),
             h.case("aaaaa", "aa"), h.case("abc", "abc"), h.case("abc", "cba"), h.case("z" * 1000, "z" * 1000),
             h.case("a" * 1000, "a" * 997), h.case("a" * 33, "a" * 16), h.case("a" * 999, "a" * 1000),
             h.case("abcdefghijklmnopqrstuvwxyz" * 38, "zyx"), h.case("b" * 1000, "a")]
    # small random
    for _ in range(30):
        al = rng.choice(["ab", "abc"])
        s = h.word(rng, rng.randint(1, 12), al)
        t = h.word(rng, rng.randint(1, 4), al) if rng.random() < 0.5 else subseq(rng, s, rng.randint(1, min(4, len(s))))
        tests.append(h.case(s, t))
    # medium and large: random strings and subsequences whose count stays below 2^31
    shapes = [(rng.randint(30, 300), "ab", None) for _ in range(5)] + [(rng.randint(100, 600), "abc", None) for _ in range(5)]
    shapes += [(1000, "abcdefghijklmnopqrstuvwxyz", True), (1000, "abcd", True), (1000, "ab", True)]
    for n, al, big in shapes:
        while True:
            s = h.word(rng, n, al)
            k = rng.choice([rng.randint(1, 8), rng.randint(max(1, n - 8), n)])
            if big:
                k = {2: rng.randint(900, 1000), 4: rng.randint(700, 1000), 26: rng.randint(3, 15)}[len(al)]
            t = subseq(rng, s, min(k, n))
            if rng.random() < 0.2 and not big:
                t = h.word(rng, len(t), al)
            c = count(s, t)
            if c < LIMIT:
                break
        test = h.case(s, t)
        tests.append(h.stress(test) if big else test)
    # the worst case for plain recursion: many partial matches, no full match
    tests.append(h.stress(h.case("a" * 1000, "a" * 500 + "b")))
    return tests
