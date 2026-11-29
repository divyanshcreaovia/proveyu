def generate(rng, h):
    def bank(n, length, alpha, prefix=""):
        free = length - len(prefix)
        n = min(n, len(alpha) ** free)
        words = set()
        while len(words) < n:
            words.add(prefix + h.word(rng, free, alpha))
        return sorted(words, key=lambda w: rng.random())

    def make(words, begin_in_list):
        end = rng.choice(words)
        if begin_in_list and len(words) > 1:
            return h.case(rng.choice([w for w in words if w != end]), end, words)
        have, letters = set(words), sorted(set("".join(words)) | {"a", "b"})
        for _ in range(50):  # usually one letter away from some word of the list, but not in it
            w = list(rng.choice(words))
            w[rng.randrange(len(w))] = rng.choice(letters)
            w = "".join(w)
            if w not in have:
                return h.case(w, end, words)
        begin = end
        while begin == end:
            begin = h.word(rng, len(end), "abcdefghijklmnopqrstuvwxyz")
        return h.case(begin, end, words)

    tests = [h.case("a", "c", ["a", "b", "c"]), h.case("a", "b", ["b"]), h.case("a", "b", ["c"]),
             h.case("hit", "cog", ["hot", "dot", "dog", "lot", "log", "cog"]),
             h.case("hit", "cog", ["hot", "dot", "dog", "lot", "log"]), h.case("ab", "ba", ["aa", "ba"]),
             h.case("ab", "ba", ["bb", "ba"]), h.case("abc", "xyz", ["xbc", "xyc", "xyz"]),
             h.case("abc", "xyz", ["xyz", "abz", "ayz"]), h.case("aaaaaaaaaa", "aaaaaaaaab", ["aaaaaaaaab"]),
             h.case("aaaaaaaaaa", "bbbbbbbbbb", ["baaaaaaaaa", "bbaaaaaaaa", "bbbaaaaaaa", "bbbbaaaaaa", "bbbbbaaaaa",
                                                 "bbbbbbaaaa", "bbbbbbbaaa", "bbbbbbbbaa", "bbbbbbbbba", "bbbbbbbbbb"])]
    for _ in range(30):
        length = rng.randint(1, 4)
        alpha = "abcdefghijklmnopqrstuvwxyz"[:rng.randint(2, 4)]
        tests.append(make(bank(rng.randint(1, 20), length, alpha), rng.random() < 0.4))
    for _ in range(10):
        length = rng.randint(3, 10)
        alpha = "abcdefghijklmnopqrstuvwxyz"[:rng.randint(2, 6)]
        tests.append(make(bank(rng.randint(50, 400), length, alpha, "q" * max(0, length - 5)), rng.random() < 0.5))
    tests.append(h.stress(make(bank(20000, 10, "abcdefghijklmnopqrstuvwxyz", "kkkkkk"), True)))
    tests.append(h.stress(make(bank(20000, 10, "abcdefghijklmnopqrstuvwxyz", "zzzzzz"), False)))
    tests.append(h.stress(make(bank(17576, 3, "abcdefghijklmnopqrstuvwxyz"), False)))
    return tests
