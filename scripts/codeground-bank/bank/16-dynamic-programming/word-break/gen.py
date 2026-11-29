def built(rng, words, max_len):
    s = ""
    while True:
        w = rng.choice(words)
        if len(s + w) > max_len:
            return s or w[:max_len]
        s += w


def generate(rng, h):
    tests = [h.case("a", ["a"]), h.case("a", ["b"]), h.case("ab", ["a", "b"]), h.case("ab", ["abc"]),
             h.case("leetcode", ["leet", "code"]), h.case("applepenapple", ["apple", "pen"]),
             h.case("catsandog", ["cats", "dog", "sand", "and", "cat"]), h.case("aaaaaaa", ["aaaa", "aaa"]),
             h.case("aaaaaaab", ["a", "aa", "aaa"]), h.case("cars", ["car", "ca", "rs"]), h.case("abcd", ["a", "abc", "b", "cd"]),
             h.case("goalspecial", ["go", "goal", "goals", "special"]), h.case("z" * 300, ["z" * 20, "z" * 7]),
             h.case("z" * 300, ["z" * 20, "z" * 14])]
    for _ in range(26):
        alpha = rng.choice(["ab", "abc"])
        words = [h.word(rng, rng.randint(1, 4), alpha) for _ in range(rng.randint(1, 5))]
        s = built(rng, words, rng.randint(1, 12))
        if rng.random() < 0.5:
            i = rng.randrange(len(s))
            s = s[:i] + rng.choice(alpha) + s[i + 1:]
        tests.append(h.case(s, words))
    for _ in range(10):
        alpha = rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"])
        words = [h.word(rng, rng.randint(1, 20), alpha) for _ in range(rng.randint(5, 100))]
        s = built(rng, words, rng.randint(30, 300))
        if rng.random() < 0.5:
            i = rng.randrange(len(s))
            s = s[:i] + rng.choice(alpha) + s[i + 1:]
        tests.append(h.case(s, words))
    # long runs of the same letter: a plain recursion tries every split before giving up
    tests.append(h.stress(h.case("a" * 299 + "b", ["a" * i for i in range(1, 21)])))
    tests.append(h.stress(h.case("a" * 150 + "b" + "a" * 149, ["a" * i for i in range(1, 21)] + ["ab" + "a" * 18])))
    words = list({h.word(rng, rng.randint(1, 20), "ab") for _ in range(1000)})[:1000]
    words = [w for w in words if "b" in w or len(w) < 3]
    tests.append(h.stress(h.case("a" * 298 + "bb", words[:998] + ["a", "aa"])))
    big = [h.word(rng, 20) for _ in range(1000)]
    tests.append(h.stress(h.case(built(rng, big, 299) + "q", big)))
    return tests
